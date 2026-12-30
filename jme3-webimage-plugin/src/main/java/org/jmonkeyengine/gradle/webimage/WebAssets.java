package org.jmonkeyengine.gradle.webimage;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.CRC32;
import java.util.zip.CheckedOutputStream;
import java.util.zip.GZIPOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Generates the browser resource index and static releases.
 */
final class WebAssets {
    private static final int PART_SIGNATURE = 0x4a4d4533; // JME3

    private WebAssets() {
    }

    private static MessageDigest sha256() throws NoSuchAlgorithmException {
        return MessageDigest.getInstance("SHA-256");
    }

    private static String hash(Path file) throws IOException, NoSuchAlgorithmException {
        MessageDigest digest = sha256();
        Files.copy(file, new DigestOutputStream(OutputStream.nullOutputStream(), digest));
        return HexFormat.of().formatHex(digest.digest());
    }

    static Map<String, Object> inventory(Path output) throws IOException, NoSuchAlgorithmException {
        Path root = output.resolve("assets");
        Files.createDirectories(root);
        List<List<?>> entries = new ArrayList<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : files.filter(Files::isRegularFile).sorted().toList()) {
                String name = root.relativize(file).toString().replace('\\', '/');
                entries.add(List.of(name, Files.size(file), hash(file)));
            }
        }
        Map<String, Object> index = new LinkedHashMap<>();
        index.put("mode", "files");
        index.put("wasmHash", hash(output.resolve("webapp.wasm")));
        index.put("entries", entries);
        return index;
    }

    static String buildId(Path output, List<String> launcher) throws IOException, NoSuchAlgorithmException {
        MessageDigest digest = sha256();
        try (Stream<Path> files = Files.walk(output)) {
            for (Path file : files.filter(Files::isRegularFile).sorted().toList()) {
                // assets.json already covers the module and every asset.
                if (file.startsWith(output.resolve("assets")) || file.equals(output.resolve("webapp.wasm"))) {
                    continue;
                }
                String name = output.relativize(file).toString().replace('\\', '/');
                if (!name.equals("assets.json") && !name.equals("sw.js")) {
                    launcher.add(name);
                }
                digest.update(name.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                digest.update(hash(file).getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            }
        }
        return HexFormat.of().formatHex(digest.digest(), 0, 5);
    }

    static void gzip(Path module, Path output) throws IOException {
        try (GZIPOutputStream gzip = new GZIPOutputStream(
                Files.newOutputStream(output.resolve("webapp.wasm.gz")))) {
            Files.copy(module, gzip);
        }
    }

    static void bundle(Path source, Path output, Map<String, Object> index, List<List<?>> entries,
            Set<String> loose) throws IOException, NoSuchAlgorithmException {
        Path archive = output.resolve("bundle.zip");
        MessageDigest hash = sha256();
        List<List<?>> bundled = new ArrayList<>();
        try (FileOutputStream sink = new FileOutputStream(archive.toFile());
                ZipOutputStream zip = new ZipOutputStream(new DigestOutputStream(sink, hash))) {
            // Place Wasm first so compilation can overlap the asset downloads.
            index.put("wasm", append(zip, sink, source, "webapp.wasm", "webapp.wasm",
                    (String) index.get("wasmHash")));
            for (List<?> row : entries) {
                String name = (String) row.get(0);
                if (loose.contains(name)) {
                    Path target = output.resolve("assets").resolve(name);
                    Files.createDirectories(target.getParent());
                    Files.copy(source.resolve("assets").resolve(name), target,
                            StandardCopyOption.REPLACE_EXISTING);
                    bundled.add(row);
                } else {
                    bundled.add(append(zip, sink, source, "assets/" + name, name, (String) row.get(2)));
                }
            }
        }
        index.put("entries", bundled);
        index.put("mode", "bundle");
        index.put("bundleHash", HexFormat.of().formatHex(hash.digest()));
        index.put("bundleSize", Files.size(archive));
        index.put("bundle", "bundle.zip");
    }

    private static List<?> append(ZipOutputStream zip, FileOutputStream sink, Path source, String path,
            String name, String hash) throws IOException {
        Path file = source.resolve(path);
        ZipEntry entry = new ZipEntry(path);
        entry.setTimeLocal(LocalDateTime.of(2000, 1, 1, 0, 0));
        if (name.toLowerCase(Locale.ROOT).matches(".*\\.(ogg|jpg|jpeg|webp|png|m4a|mp3|ktx2)")) {
            CRC32 crc = new CRC32();
            Files.copy(file, new CheckedOutputStream(OutputStream.nullOutputStream(), crc));
            entry.setMethod(ZipEntry.STORED);
            entry.setSize(Files.size(file));
            entry.setCrc(crc.getValue());
        }
        zip.putNextEntry(entry);
        long offset = sink.getChannel().position();
        Files.copy(file, zip);
        zip.closeEntry();
        return List.of(name, entry.getSize(), offset, entry.getCompressedSize(), entry.getCrc(),
                entry.getMethod(), hash);
    }

    // Each part starts with four big-endian integers: signature, version, index and payload length.
    static void split(Path archive, Path output, Map<String, Object> index, int partBytes)
            throws IOException, NoSuchAlgorithmException {
        if (partBytes < 1) {
            throw new IllegalArgumentException("partBytes must be positive");
        }
        String expected = (String) index.get("bundleHash");
        Path directory = output.resolve("bundle-" + expected);
        Files.createDirectories(directory);
        MessageDigest digest = sha256();
        byte[] buffer = new byte[Math.min(65536, partBytes)];
        try (DataInputStream input = new DataInputStream(
                new DigestInputStream(Files.newInputStream(archive), digest))) {
            long remaining = Files.size(archive);
            for (int i = 0; remaining > 0; i++) {
                int n = (int) Math.min(partBytes, remaining);
                try (DataOutputStream out = new DataOutputStream(
                        Files.newOutputStream(directory.resolve(i + ".bin")))) {
                    out.writeInt(PART_SIGNATURE);
                    out.writeInt(1);
                    out.writeInt(i);
                    out.writeInt(n);
                    for (int left = n; left > 0;) {
                        int count = Math.min(buffer.length, left);
                        input.readFully(buffer, 0, count);
                        out.write(buffer, 0, count);
                        left -= count;
                    }
                }
                remaining -= n;
            }
        }
        if (!HexFormat.of().formatHex(digest.digest()).equals(expected)) {
            throw new IOException("Bundle hash mismatch");
        }
        index.remove("bundle");
        index.put("mode", "parts");
        index.put("bundleParts",
                Map.of("version", 1, "directory", directory.getFileName() + "/", "payloadBytes", partBytes));
    }
}
