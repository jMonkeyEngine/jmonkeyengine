import { openArchive } from "./archive.js";

export const root = new URL("./", import.meta.url);
export const manifest = new URL("assets.json", root).href;
export const moduleURL = new URL("webapp.wasm", root).href;

// Keep applications installed under different paths on the same origin independent.
let storage;
export function openCache() {
    return (storage ??= Promise.resolve()
        .then(() => caches.open("jme-web:" + root.href))
        .catch(() => null));
}

export async function saved(url) {
    try {
        return await (await openCache())?.match(url);
    } catch {
        return undefined;
    }
}

export function assetURL(name) {
    return new URL("assets/" + name.split("/").map(encodeURIComponent).join("/"), root).href;
}

async function fetchFile(url) {
    const response = await fetch(url, { cache: "force-cache" });
    if (!response.ok) throw new Error(response.status + " " + url);
    return response;
}

async function wasmStream(hash) {
    const response = await fetchFile(new URL("webapp.wasm.gz?v=" + hash, root));
    // Some hosts set Content-Encoding: gzip. Inspect the first bytes after HTTP decoding.
    const reader = response.body.getReader();
    const prefix = [];
    let size = 0;
    while (size < 2) {
        const { done, value } = await reader.read();
        if (done) throw new Error("Truncated Wasm module");
        prefix.push(value);
        size += value.length;
    }
    const bytes = new ReadableStream({
        start(controller) {
            for (const chunk of prefix) controller.enqueue(chunk);
        },
        async pull(controller) {
            const { done, value } = await reader.read();
            if (done) controller.close();
            else controller.enqueue(value);
        },
        cancel(reason) {
            return reader.cancel(reason);
        },
    });
    const gzip = prefix[0][0] === 0x1f && (prefix[0][1] ?? prefix[1]?.[0]) === 0x8b;
    return gzip ? bytes.pipeThrough(new DecompressionStream("gzip")) : bytes;
}

export class AssetResolver {
    constructor(index) {
        this.index = index;
        this.archive = index.wasm && openArchive(index);
        this.entries = new Map(index.entries.map(entry => [assetURL(entry[0]), entry]));
        const ignore = new Set(index.preloadIgnore);
        this.preloadURLs = index.entries
            .filter(([name]) => !ignore.has(name))
            .map(([name]) => assetURL(name));
        this.pending = new Map();
    }

    version(url) {
        if (url === moduleURL) return this.index.wasmHash;
        const entry = this.entries.get(url);
        return entry && (entry.length === 3 ? entry[2] : entry[6]);
    }

    async response(url, keepAlive) {
        const version = this.version(url);
        if (!version) throw new Error("Unknown asset " + url);
        const cached = await saved(url);
        if (cached?.headers.get("X-JME-Hash") === version) return cached;

        const wasm = url === moduleURL;
        const entry = wasm ? this.index.wasm : this.entries.get(url);
        let body;
        if (entry?.length > 3) body = this.archive(entry);
        else if (wasm) body = await wasmStream(version);
        else body = (await fetchFile(url + "?v=" + version)).body;

        const headers = {
            "Content-Type": wasm ? "application/wasm" : "application/octet-stream",
            "X-JME-Hash": version,
        };
        // Let Wasm compile as the archive inflates. Only commit complete responses to storage.
        const response = new Response(body, { headers });
        const cache = await openCache();
        if (cache) {
            const write = cache.put(url, response.clone()).catch(error => {
                console.warn("Could not cache " + url, error);
            });
            if (keepAlive) keepAlive(write);
            else await write;
        }
        return response;
    }

    // Consumers sharing a request must each receive an independently readable body.
    async read(url, keepAlive) {
        if (!this.pending.has(url)) {
            const job = this.response(url, keepAlive).then(response => response.blob());
            this.pending.set(
                url,
                job.finally(() => this.pending.delete(url))
            );
        }
        return this.pending.get(url);
    }

    async preload(signal, report) {
        let next = 0;
        let finished = 0;
        const urls = this.preloadURLs;
        const consume = async () => {
            while (!signal.aborted && next < urls.length) {
                const url = urls[next++];
                let blob;
                try {
                    blob = await this.read(url);
                } catch (error) {
                    // A missing optional asset can be retried if the application requests it.
                    console.warn("Could not preload " + url, error);
                }
                if (!signal.aborted) await report({ url, blob, finished: ++finished, total: urls.length });
            }
        };
        // Leave capacity for the startup module and foreground requests. Stopping preload
        // only cancels queued work so that an active request shared by the game can finish.
        await Promise.all(Array.from({ length: Math.min(3, urls.length) }, consume));
    }
}
