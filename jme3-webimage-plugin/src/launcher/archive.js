// The build records offsets in the ZIP so the browser never has to scan its directory.
// Only compressed pages are shared. Skipping preload must not abort a page needed by Wasm.
const MiB = 1024 * 1024;
const partSignature = 0x4a4d4533; // JME3

const crcTable = Uint32Array.from({ length: 256 }, (_, value) => {
    for (let bit = 0; bit < 8; ++bit) value = (value >>> 1) ^ (value & 1 ? 0xedb88320 : 0);
    return value;
});

function updateCrc(crc, bytes) {
    for (let i = 0; i < bytes.length; i++) crc = (crc >>> 8) ^ crcTable[(crc ^ bytes[i]) & 255];
    return crc;
}

export function openArchive(index) {
    const parts = index.bundleParts;
    const size = index.bundleSize;
    const pageSize = parts ? parts.payloadBytes : MiB;
    const pages = new Map();
    const pending = new Map();
    let whole;
    if (
        !Number.isSafeInteger(size) ||
        size <= 0 ||
        !Number.isSafeInteger(pageSize) ||
        pageSize <= 0 ||
        (parts && parts.version !== 1)
    )
        throw new Error("Invalid bundle index");

    async function readPage(i) {
        const start = i * pageSize;
        const length = Math.min(pageSize, size - start);
        let bytes;
        if (parts) {
            const response = await fetch(parts.directory + i + ".bin?bytes=" + pageSize, {
                cache: "force-cache",
            });
            if (!response.ok) throw new Error("Missing bundle part " + i);
            const data = await response.arrayBuffer();
            const header = new DataView(data);
            if (
                data.byteLength !== length + 16 ||
                header.getUint32(0) !== partSignature ||
                header.getUint32(4) !== 1 ||
                header.getUint32(8) !== i ||
                header.getUint32(12) !== length
            )
                throw new Error("Invalid bundle part " + i);
            bytes = new Uint8Array(data, 16);
        } else {
            const range = start + "-" + (start + length - 1);
            const response = await fetch(index.bundle + "?v=" + index.bundleHash, {
                headers: { Range: "bytes=" + range },
            });
            if (response.status === 200) {
                // Ordinary static hosts may ignore Range. Share this one download across readers.
                const data = await response.arrayBuffer();
                if (data.byteLength !== size) throw new Error("Incomplete bundle");
                whole = new Uint8Array(data);
                return whole.subarray(start, start + length);
            }
            if (
                response.status !== 206 ||
                response.headers.get("Content-Range") !== "bytes " + range + "/" + size
            )
                throw new Error("Invalid bundle range " + range);
            bytes = new Uint8Array(await response.arrayBuffer());
            if (bytes.length !== length) throw new Error("Incomplete bundle range " + range);
        }
        pages.set(i, bytes);
        if (pages.size > 1 && pages.size * pageSize > 16 * MiB) pages.delete(pages.keys().next().value);
        return bytes;
    }

    function page(i) {
        if (whole) return whole.subarray(i * pageSize, (i + 1) * pageSize);
        if (pages.has(i)) return pages.get(i);
        if (!pending.has(i))
            pending.set(
                i,
                readPage(i).finally(() => pending.delete(i))
            );
        return pending.get(i);
    }

    // Delay the range probe until a cache miss. An offline launch should never touch the archive.
    let probe;
    return function stream([name, length, offset, compressed, crc, method]) {
        if (offset < 0 || compressed < 0 || offset + compressed > size || ![0, 8].includes(method))
            throw new Error("Invalid archive entry " + name);
        const end = Math.ceil((offset + compressed) / pageSize);
        let cursor = Math.floor(offset / pageSize);
        let received = 0;
        let checksum = -1;
        const raw = new ReadableStream({
            async pull(controller) {
                if (!parts && !whole) {
                    // Servers that ignore Range must only download the full ZIP once.
                    probe ??= page(0).catch(error => {
                        probe = null;
                        throw error;
                    });
                    await probe;
                }
                const batch = await Promise.all(
                    Array.from({ length: Math.min(4, end - cursor) }, (_, n) => page(cursor + n))
                );
                for (const bytes of batch) {
                    const base = cursor++ * pageSize;
                    controller.enqueue(
                        bytes.subarray(Math.max(0, offset - base), offset + compressed - base)
                    );
                }
                if (cursor === end) controller.close();
            },
        });
        const decoded = method === 0 ? raw : raw.pipeThrough(new DecompressionStream("deflate-raw"));
        return decoded.pipeThrough(
            new TransformStream({
                transform(chunk, controller) {
                    received += chunk.length;
                    checksum = updateCrc(checksum, chunk);
                    controller.enqueue(chunk);
                },
                flush() {
                    if (received !== length || (checksum ^ -1) >>> 0 !== crc)
                        throw new Error("Corrupt " + name);
                },
            })
        );
    };
}
