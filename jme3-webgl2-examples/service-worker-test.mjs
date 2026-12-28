import assert from "node:assert/strict";
import { chromium } from "playwright-core";

// Serve the examples build directory on loopback with all three exports side by side.
const base = new URL(process.argv[2] || "http://127.0.0.1:8080/");
const browser = await chromium.launch({ channel: "chrome", args: ["--enable-unsafe-swiftshader"] });
const errors = [];

async function open(path, session) {
    const page = await session.newPage();
    await page.goto(new URL(path + "/", base).href);
    await page.getByRole("searchbox").waitFor();
    await page.evaluate(async () => {
        const runtime = await import("./runtime.js");
        window.urls = await runtime.indexAssets();
        window.runtime = runtime;
    });
    return page;
}

async function check(path, context) {
    const page = await open(path, context);
    assert.equal(
        await page.evaluate(() => navigator.serviceWorker.controller?.scriptURL),
        new URL(path + "/sw.js", base).href
    );
    const result = await page.evaluate(async () => {
        const { openCache, moduleURL, manifest } = await import("./asset-resolver.js");
        const cache = await openCache();
        const controller = new AbortController();
        let skipped = 0;
        await runtime.preload(urls, controller.signal, n => {
            skipped = n;
            controller.abort();
        });

        const url = urls[0];
        await cache.put(url, new Response("outdated", { headers: { "X-JME-Hash": "old" } }));
        const bytes = await (await fetch(url)).arrayBuffer();
        const digest = new Uint8Array(await crypto.subtle.digest("SHA-256", bytes));
        const hash = Array.from(digest, byte => byte.toString(16).padStart(2, "0")).join("");
        let finished = 0;
        await Promise.all([
            runtime.preload(urls, new AbortController().signal, n => {
                finished = n;
            }),
            runtime.loadRuntime(),
        ]);
        const index = await (await cache.match(manifest)).json();
        const wasm = await cache.match(moduleURL);
        return {
            skipped,
            hash,
            expected: index.entries[0].at(-1),
            finished,
            total: urls.length,
            wasm: wasm?.headers.get("X-JME-Hash"),
            expectedWasm: index.wasmHash,
        };
    });
    assert.equal(result.skipped, 1);
    assert.equal(result.hash, result.expected);
    assert.equal(result.finished, result.total);
    assert.equal(result.wasm, result.expectedWasm);
    await page.close();

    await context.setOffline(true);
    try {
        const offline = await open(path, context);
        await offline.evaluate(async () => {
            await runtime.loadRuntime();
            for (const url of urls) await window.jmeReadAsset(url);
        });
        await offline.close();
    } finally {
        await context.setOffline(false);
    }
    const direct = await browser.newContext();
    try {
        await direct.addInitScript(() => {
            Object.defineProperty(navigator, "serviceWorker", { value: undefined });
            Object.defineProperty(window, "caches", { value: undefined });
        });
        const fallback = await open(path, direct);
        await fallback.evaluate(async () => {
            await runtime.loadRuntime();
            await window.jmeReadAsset(urls[0]);
        });
    } finally {
        await direct.close();
    }
    console.log(path, result.total, "assets, skip, invalidation, offline reload and direct launch passed");
}

try {
    // Each export includes the entire example data set. Give each a fresh storage quota.
    for (const path of ["web-parts", "web-zip", "web"]) {
        const context = await browser.newContext();
        context.on("weberror", error => errors.push(error.error().message));
        try {
            await check(path, context);
        } finally {
            await context.close();
        }
    }
    assert.deepEqual(errors, []);
} finally {
    await browser.close();
}
