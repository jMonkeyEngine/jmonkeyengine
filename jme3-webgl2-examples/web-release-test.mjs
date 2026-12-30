import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import { readFile, readdir } from "node:fs/promises";
import { gunzipSync } from "node:zlib";

// Run after buildUnpackedWebApp, buildWebApp and buildWebBundle.
const directories = { files: "build/web", bundle: "build/web-zip", parts: "build/web-parts" };
const file = (variant, path) => readFile(directories[variant] + "/" + path);
const index = async variant => JSON.parse(await file(variant, "assets.json"));
const digest = data => createHash("sha256").update(new Uint8Array(data)).digest("hex");
const zip = await file("bundle", "bundle.zip");
const bundle = await index("bundle");
const parts = await index("parts");
const files = await index("files");
const resources = new Set(files.entries.map(([name]) => name));
assert.ok(resources.has("Common/MatDefs/Blit/Blit.j3md"));
assert.ok(![...resources].some(name => /WebGLBlit|META-INF\/native-image|\.(class|jar)$/.test(name)));
assert.equal(
    (await file("files", "assets/com/jme3/asset/Web.cfg")).toString().trim(),
    "INCLUDE com/jme3/asset/General.cfg"
);
assert.ok(![...resources].some(name => name.startsWith("com/jme3/web/impulse/")));
const catalog = await file("files", "examples.txt");
const examples = catalog.toString().trim().split(/\r?\n/);
assert.deepEqual(examples, [...new Set(examples)].sort());
assert.ok(examples.includes("jme3test.helloworld.HelloLoop"));
assert.ok(examples.includes("jme3test.bullet.TestLocalPhysics"));
for (const variant of Object.keys(directories)) {
    assert.deepEqual(await file(variant, "examples.txt"), catalog);
    for (const resource of [
        "index.html",
        "launcher.js",
        "runtime.js",
        "archive.js",
        "sw.js",
        "asset-resolver.js",
        "start.js",
        "webapp.wasm-runtime.js",
        "jme-logo.png",
        "com/jme3/web/WebBinds.js",
    ]) {
        assert.ok((await file(variant, resource)).length > 0, variant + "/" + resource);
    }
}
assert.equal(files.mode, "files");
assert.equal(files.wasmCompression, "gzip");
assert.equal(digest(gunzipSync(await file("files", "webapp.wasm.gz"))), files.wasmHash);
assert.equal(bundle.mode, "bundle");
assert.equal(parts.mode, "parts");
for (const variant of Object.keys(directories)) {
    const names = await readdir(directories[variant]);
    assert.equal(names.includes("bundle.zip"), variant === "bundle");
    assert.equal(names.includes("webapp.wasm.gz"), variant === "files");
    assert.ok(!names.includes("webapp.wasm"));
}
assert.equal(bundle.bundleHash, digest(zip));
assert.equal(parts.bundleHash, bundle.bundleHash);
assert.equal(parts.bundleSize, zip.length);
assert.deepEqual(bundle.entries, parts.entries);
assert.equal(files.entries.length, bundle.entries.length);
assert.equal(parts.bundleParts.version, 1);
const { directory, payloadBytes } = parts.bundleParts;
const partFiles = await readdir(directories.parts + "/" + directory);
assert.equal(partFiles.length, Math.ceil(zip.length / payloadBytes));
assert.ok(partFiles.every(name => /^\d+\.bin$/.test(name)));
for (let offset = 0, i = 0; offset < zip.length; offset += payloadBytes, i++) {
    const bytes = await file("parts", directory + i + ".bin");
    assert.equal(bytes.toString("ascii", 0, 4), "JME3");
    assert.equal(bytes.readUInt32BE(4), 1);
    assert.equal(bytes.readUInt32BE(8), i);
    assert.equal(bytes.readUInt32BE(12), bytes.length - 16);
    assert.deepEqual(bytes.subarray(16), zip.subarray(offset, offset + payloadBytes));
}

const moduleText = await file("bundle", "archive.js");
const { openArchive } = await import("data:text/javascript;base64," + moduleText.toString("base64"));
const nativeFetch = globalThis.fetch;
try {
    for (const transport of ["range", "whole", "parts"]) {
        const requested = new Set();
        globalThis.fetch = async (url, options) => {
            if (transport === "parts") return new Response(await file("parts", url.split("?")[0]));
            const range = options.headers.Range;
            requested.add(range);
            if (transport === "whole") return new Response(zip);
            const [start, end] = range.slice(6).split("-").map(Number);
            return new Response(zip.subarray(start, end + 1), {
                status: 206,
                headers: { "Content-Range": "bytes " + start + "-" + end + "/" + zip.length },
            });
        };
        const stream = openArchive(transport === "parts" ? parts : bundle);
        const unpack = entry => new Response(stream(entry)).arrayBuffer();
        assert.equal(digest(await unpack(bundle.wasm)), files.wasmHash);
        for (const [i, entry] of bundle.entries.entries()) {
            const [name, length, hash] = files.entries[i];
            assert.equal(entry[0], name);
            assert.equal(entry[1], length);
            assert.equal(entry.at(-1), hash);
            const data = entry.length === 3 ? await file("bundle", "assets/" + name) : await unpack(entry);
            assert.equal(digest(data), hash, name);
        }
        if (transport === "whole") assert.equal(requested.size, 1);
        console.log(transport + " verified " + files.entries.length + " resources and Wasm");
    }
    globalThis.fetch = async url => {
        const data = await file("parts", url.split("?")[0]);
        data.writeUInt32BE(7, 4);
        return new Response(data);
    };
    await assert.rejects(new Response(openArchive(parts)(parts.wasm)).arrayBuffer(), /Invalid bundle part/);
} finally {
    globalThis.fetch = nativeFetch;
}
