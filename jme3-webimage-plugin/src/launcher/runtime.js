import "./webapp.wasm-runtime.js";
import { AssetResolver, assetURL, manifest, moduleURL, root } from "./asset-resolver.js";

let assets;
let worker;
const ready = new Map();
let available = 32 * 1024 * 1024;

async function connect() {
    let timer;
    const controller = new AbortController();
    try {
        const service = navigator.serviceWorker;
        if (!service) return;
        const script = new URL("sw.js", root).href;
        const controlled = new Promise(resolve => {
            const check = () => {
                if (service.controller?.scriptURL === script) resolve(service.controller);
            };
            service.addEventListener("controllerchange", check, { signal: controller.signal });
            check();
        });
        const registration = service.register(script, {
            scope: root.href,
            type: "module",
            updateViaCache: "none",
        });
        return await Promise.race([
            registration.then(result => result && controlled),
            new Promise(resolve => {
                timer = setTimeout(resolve, 5000);
            }),
        ]);
    } catch (error) {
        console.warn("Using direct asset access", error);
    } finally {
        clearTimeout(timer);
        controller.abort();
    }
}

globalThis.jmeCachedAsset = url => {
    const bytes = ready.get(url);
    // Shaders import the same small libraries repeatedly across material variants.
    if (!bytes || bytes.byteLength <= 65536) return bytes;
    ready.delete(url);
    available += bytes.byteLength;
    return bytes;
};

globalThis.jmeReadAsset = async url => {
    const cached = globalThis.jmeCachedAsset(url);
    if (cached) return cached;
    if (worker) {
        const response = await fetch(url + "?v=" + assets.version(url));
        if (response.ok) return response.arrayBuffer();
        throw new Error(response.status + " " + url);
    }
    return (await assets.read(url)).arrayBuffer();
};

export async function indexAssets() {
    worker = await connect();
    const response = await fetch(manifest, { cache: "no-cache" });
    if (!response.ok) throw new Error("Cannot load the asset index (" + response.status + ")");
    const index = await response.json();
    assets = new AssetResolver(index);
    globalThis.jmeAssets = new Map(index.entries.map(([name]) => [name, assetURL(name)]));
    return assets.preloadURLs;
}

function requestPreload(signal, report) {
    return new Promise((resolve, reject) => {
        const { port1, port2 } = new MessageChannel();
        let timer;
        function close(error) {
            clearTimeout(timer);
            signal.removeEventListener("abort", stop);
            port1.close();
            if (error) reject(error);
            else resolve();
        }
        function stop() {
            port1.postMessage("stop-preload");
            close();
        }
        function deadline() {
            clearTimeout(timer);
            timer = setTimeout(() => close(new Error("Service worker stopped responding")), 30000);
        }
        signal.addEventListener("abort", stop, { once: true });
        port1.onmessage = ({ data }) => {
            if (data.failed) close(new Error("Service worker preload failed"));
            else if (data.done) close();
            else {
                deadline();
                report(data);
            }
        };
        deadline();
        try {
            worker.postMessage({ type: "start-preload" }, [port2]);
        } catch (error) {
            close(error);
        }
    });
}

export async function preload(urls, signal, progress) {
    if (signal.aborted || !urls.length) return;
    const copies = [];
    function report({ url, blob, finished, total }) {
        if (blob && !ready.has(url) && blob.size <= available) {
            available -= blob.size;
            copies.push(blob.arrayBuffer().then(buffer => ready.set(url, buffer)));
        }
        progress(finished, total);
    }
    if (worker) {
        try {
            await requestPreload(signal, report);
        } catch (error) {
            console.warn("Retrying preload directly", error);
            await assets.preload(signal, report);
        }
    } else await assets.preload(signal, report);
    await Promise.all(copies);
}

export async function loadRuntime() {
    const source = worker
        ? moduleURL + "?v=" + assets.version(moduleURL)
        : await (await assets.response(moduleURL)).arrayBuffer();
    const instance = await globalThis.TeaVM.wasmGC.load(source, {
        scheduler: { timeSliceMillis: 4 },
    });
    return { main: args => instance.exports.main(args) };
}
