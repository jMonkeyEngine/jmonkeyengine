import { AssetResolver, manifest, moduleURL, openCache, root, saved } from "./asset-resolver.js";

let current;

async function restore() {
    const snapshot = await saved(manifest);
    if (!snapshot) throw new Error("No saved asset index");
    return new AssetResolver(await snapshot.json());
}

function resolver() {
    return (current ??= restore());
}

async function saveLauncher(assets) {
    const { index } = assets;
    const cache = await openCache();
    if (!cache) return;
    const previous = await (await saved(manifest))?.json();
    // A project may switch between unpacked, ZIP and split exports without changing the game.
    if (
        previous?.buildId === index.buildId &&
        previous.mode === index.mode &&
        previous.bundleHash === index.bundleHash &&
        previous.bundleParts?.payloadBytes === index.bundleParts?.payloadBytes
    )
        return;
    const requests = index.launcher.map(path => new Request(new URL(path, root), { cache: "no-cache" }));
    // Only advance the offline index once the complete bootstrap is available.
    await cache.addAll(requests);
    await cache.put(manifest, Response.json(index));
    if (previous) {
        const keep = new Set([
            manifest,
            moduleURL,
            ...requests.map(request => request.url),
            ...assets.entries.keys(),
        ]);
        for (const request of await cache.keys()) {
            if (!keep.has(request.url)) await cache.delete(request);
        }
    }
}

async function refresh(event) {
    let index;
    try {
        const response = await fetch(event.request, { cache: "no-cache" });
        if (!response.ok) throw new Error("Asset index HTTP " + response.status);
        index = await response.json();
    } catch (error) {
        const snapshot = await saved(manifest);
        if (!snapshot) throw error;
        index = await snapshot.json();
    }
    const assets = new AssetResolver(index);
    current = Promise.resolve(assets);
    event.waitUntil(saveLauncher(assets).catch(error => console.warn("Offline launch unavailable", error)));
    return Response.json(index);
}

async function serve(event, url) {
    const path = url.href.split("?")[0];
    if (path === manifest) return refresh(event);
    if (path === moduleURL || path.startsWith(root.href + "assets/")) {
        const assets = await resolver();
        const version = assets.version(path);
        if (version && (!url.search || url.searchParams.get("v") === version)) {
            if (path === moduleURL) return assets.response(path, write => event.waitUntil(write));
            return new Response(await assets.read(path, write => event.waitUntil(write)), {
                headers: { "X-JME-Hash": version },
            });
        }
    }

    // Only fall back to files in the application launcher. A navigation may include a query.
    try {
        return await fetch(event.request);
    } catch (error) {
        const key = path === root.href ? root.href + "index.html" : path;
        const cached = await saved(key);
        if (cached && !cached.headers.has("X-JME-Hash")) return cached;
        throw error;
    }
}

self.addEventListener("fetch", event => {
    const request = event.request;
    if (
        request.method !== "GET" ||
        !request.url.startsWith(root.href) ||
        request.headers.has("Range") ||
        request.headers.has("Authorization")
    )
        return;
    const url = new URL(request.url);
    if (url.pathname === root.pathname + "sw.js") return;
    event.respondWith(serve(event, url));
});

self.addEventListener("message", event => {
    const [port] = event.ports;
    if (!port || event.source?.type !== "window" || event.data?.type !== "start-preload") return;
    const controller = new AbortController();
    port.onmessage = message => {
        if (message.data === "stop-preload") controller.abort();
    };
    event.waitUntil(
        resolver()
            .then(assets => assets.preload(controller.signal, progress => port.postMessage(progress)))
            .then(
                () => port.postMessage({ done: true }),
                () => port.postMessage({ failed: true })
            )
            .finally(() => port.close())
    );
});

self.addEventListener("install", event => event.waitUntil(self.skipWaiting()));
self.addEventListener("activate", event => event.waitUntil(self.clients.claim()));
