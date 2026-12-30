package org.jmonkeyengine.gradle.webimage;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.inject.Inject;
import javax.lang.model.SourceVersion;
import org.gradle.api.DefaultTask;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.FileSystemOperations;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Classpath;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.OutputDirectory;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

/**
 * Prepares game resources and compiler inputs.
 */
@DisableCachingByDefault(because = "Staging local assets is cheaper than a cache transfer")
public abstract class PrepareWebImage extends DefaultTask {
    @Classpath
    public abstract ConfigurableFileCollection getRuntime();

    @Input
    public abstract Property<String> getMainClass();

    @Input
    public abstract ListProperty<String> getReflectionClasses();

    @OutputDirectory
    public abstract DirectoryProperty getOutput();

    @Inject
    protected abstract FileSystemOperations getFiles();

    @TaskAction
    void prepare() throws IOException {
        String main = getMainClass().get();
        if (!SourceVersion.isName(main)) {
            throw new IllegalArgumentException("Invalid main class: " + main);
        }
        Path output = getOutput().get().getAsFile().toPath();
        getFiles().delete(spec -> spec.delete(output));
        Path java = Files.createDirectories(output.resolve("java"));
        Files.writeString(java.resolve("JmeBrowserMain.java"), """
                public final class JmeBrowserMain {
                    private JmeBrowserMain() {
                    }

                    public static void main(String[] args) {
                        new Thread(() -> {
                            com.jme3.system.JmeSystem.setSystemDelegate(new com.jme3.web.context.WebSystem());
                            %s.main(args);
                        }, "jME bootstrap").start();
                    }
                }
                """.formatted(main));

        Path app = output.resolve("app");
        Path metadata = Files.createDirectories(output.resolve("reflection/META-INF/jme-reflection"));
        List<URL> urls = new ArrayList<>();
        List<String> profiles = new ArrayList<>();
        for (File entry : getRuntime()) {
            urls.add(entry.toURI().toURL());
            if (entry.isDirectory()) {
                collect(entry.toPath(), app, metadata, profiles);
            } else if (entry.getName().endsWith(".jar")) {
                try (FileSystem jar = FileSystems.newFileSystem(entry.toPath())) {
                    collect(jar.getPath("/"), app, metadata, profiles);
                }
            }
        }
        // Keep all registrations local to this application, including when a Gradle daemon is reused.
        try (URLClassLoader loader = new URLClassLoader(urls.toArray(URL[]::new), null)) {
            Set<String> roots = loaderClasses(app, loader);
            Files.write(metadata.resolve("loaders"), roots);
            Files.write(metadata.resolve("profiles"), profiles);
            Files.write(metadata.resolve("extra"), getReflectionClasses().get());
            roots.addAll(getReflectionClasses().get());
            Files.write(output.resolve("roots"), roots);
        }
        try (InputStream input = resource("web-compiler.jar")) {
            Files.copy(input, output.resolve("web-compiler.jar"));
        }
        try (ZipInputStream zip = new ZipInputStream(resource("web-launcher.zip"))) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                if (!entry.isDirectory()) {
                    Path target = resolve(app, entry.getName());
                    if (!Files.exists(target)) {
                        Files.createDirectories(target.getParent());
                        Files.copy(zip, target);
                    }
                }
            }
        }
    }

    private static InputStream resource(String name) throws IOException {
        InputStream stream = PrepareWebImage.class.getResourceAsStream("/" + name);
        if (stream == null) {
            throw new IOException("Missing Web Image plugin resource: " + name);
        }
        return stream;
    }

    private static void collect(Path root, Path app, Path metadata, List<String> profiles)
            throws IOException {
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : (Iterable<Path>) files.filter(Files::isRegularFile)::iterator) {
                String name = root.relativize(file).toString().replace('\\', '/');
                if (name.startsWith("META-INF/native-image/") && (name.endsWith("/reachability-metadata.json")
                        || name.endsWith("/reflect-config.json"))) {
                    String profile = profiles.size() + ".json";
                    Files.copy(file, metadata.resolve(profile));
                    profiles.add(profile);
                } else if (name.startsWith("META-INF/jme-web/")) {
                    copy(file, resolve(app, name.substring("META-INF/jme-web/".length())));
                } else if (!name.startsWith("META-INF/") && !name.endsWith(".class")
                        && !name.startsWith("org/teavm/") && !name.startsWith("natives/")
                        && !name.matches(".*\\.(dll|dylib|so|jnilib|a|exe|jar|java|groovy)$")) {
                    copy(file, resolve(app.resolve("assets"), name));
                }
            }
        }
    }

    private static Path resolve(Path root, String name) throws IOException {
        Path target = root.resolve(name).normalize();
        if (!target.startsWith(root)) {
            throw new IOException("Invalid resource path " + name);
        }
        return target;
    }

    private static void copy(Path source, Path target) throws IOException {
        if (!Files.exists(target)) {
            Files.createDirectories(target.getParent());
            Files.copy(source, target);
        }
    }

    private static Set<String> loaderClasses(Path app, ClassLoader loader) throws IOException {
        Set<String> roots = new TreeSet<>();
        for (String config : List.of("General", "Web")) {
            Path file = app.resolve("assets/com/jme3/asset/" + config + ".cfg");
            if (!Files.isRegularFile(file)) {
                throw new IOException(
                        "Missing " + config + ".cfg. Add jme3-webgl2 to the game dependencies.");
            }
            List<String> lines = Files.readAllLines(file);
            // The deprecated Ogre importers need a SAX runtime unavailable on the web.
            if (lines.removeIf((String line) -> line.trim().matches(
                    "LOADER\\s+com\\.jme3\\.scene\\.plugins\\.ogre\\..*"))) {
                Files.write(file, lines);
            }
            for (String line : lines) {
                String[] words = line.trim().split("\\s+");
                if (words[0].equals("LOADER") || words[0].equals("LOCATOR")) {
                    String type = words[words[0].equals("LOADER") ? 1 : 2];
                    if (loader.getResource(type.replace('.', '/') + ".class") != null) {
                        roots.add(type);
                    }
                }
            }
        }
        String parser = "com.jme3.plugins.gson.GsonParser";
        if (loader.getResource(parser.replace('.', '/') + ".class") != null) {
            roots.add(parser);
        }
        return roots;
    }
}
