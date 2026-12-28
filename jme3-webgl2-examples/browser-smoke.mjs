import assert from "node:assert/strict";
import { chromium } from "playwright-core";

// Run against ./gradlew runWebGL2Examples. Pass another localhost URL for a custom port.
const base = new URL(process.argv[2] || "http://localhost:8080/");
const browser = await chromium.launch({
    channel: "chrome",
    headless: true,
    args: ["--enable-webgl", "--enable-unsafe-swiftshader", "--use-angle=swiftshader"],
});

async function checkExample(name, useBackLink) {
    // Release the previous WebGL context and Wasm heap between samples.
    const page = await browser.newPage({ viewport: { width: 740, height: 480 } });
    const errors = [];
    page.on("pageerror", error => errors.push(error.message));
    page.on("response", response => {
        if (response.status() >= 400) errors.push(response.status() + " " + response.url());
    });
    page.on("console", message => {
        if (message.type() === "error" || /Exception|SEVERE/.test(message.text()))
            errors.push(message.text());
    });
    // Count frames that actually draw, even when the application has no stats overlay.
    await page.addInitScript(() => {
        window.responses = [];
        const createConvolver = AudioContext.prototype.createConvolver;
        AudioContext.prototype.createConvolver = function () {
            const node = createConvolver.call(this);
            window.responses.push(node);
            return node;
        };
        let pending = false;
        window.drawnFrames = 0;
        const getContext = HTMLCanvasElement.prototype.getContext;
        HTMLCanvasElement.prototype.getContext = function (type, options) {
            if (type === "webgl2" && this.id === "jme" && !("powerHint" in window)) {
                window.powerHint = options?.powerPreference;
            }
            return getContext.apply(this, arguments);
        };
        const gl = WebGL2RenderingContext.prototype;
        const draw = gl.drawElements;
        gl.drawElements = function (...args) {
            if (!pending) {
                pending = true;
                requestAnimationFrame(() => {
                    pending = false;
                    window.drawnFrames++;
                });
            }
            return draw.apply(this, args);
        };
    });
    try {
        await page.goto(base.href);
        await page.locator('#examples a[title="' + name + '"]').click();
        await page.waitForURL(url => url.searchParams.get("example") === name);
        await page.waitForFunction(
            () => window.drawnFrames >= 4 && !document.querySelector("#jmeLoading"),
            null,
            { timeout: 60000 }
        );
        assert.ok(await page.locator("#jme").isVisible());
        assert.equal(await page.evaluate(() => window.powerHint), "high-performance");
        if (name === "jme3test.audio.TestReverb") {
            for (let i = 1; i < 5; i++) {
                await page.keyboard.press("n");
                await page.waitForFunction(count => window.responses.length > count, i, { timeout: 5000 });
            }
            const lengths = await page.evaluate(() => window.responses.map(node => node.buffer.length));
            assert.equal(new Set(lengths).size, 5);
        }
        if (name === "jme3test.audio.TestAmbient") {
            assert.equal(await page.evaluate(() => window.responses[0].buffer.numberOfChannels), 2);
        }
        if (name === "jme3test.tools.TestSaveGame") {
            const saved = await page.evaluate(async () => {
                const { openFileStore } = await import("./com/jme3/web/FileStore.js");
                const store = await openFileStore();
                const files = await store.load();
                return files.some(file => file.path.endsWith("/mycompany/mygame/savegame_001")
                    && file.data?.length > 0);
            });
            assert.ok(saved, "SaveGame did not commit the player data to IndexedDB");
        }
        assert.deepEqual(errors, []);
        if (useBackLink) await page.locator("#back").click();
        else await page.keyboard.press("Escape");
        await page.getByRole("searchbox").waitFor();
        console.log(name + " rendered and returned to the menu");
    } catch (error) {
        throw new Error(name + " failed. " + errors.join("\n"), { cause: error });
    } finally {
        await page.close();
    }
}

try {
    const page = await browser.newPage({ viewport: { width: 390, height: 844 } });
    await page.goto(base.href);
    const search = page.getByRole("searchbox");
    await search.fill("HelloLoop");
    const links = page.locator("#examples a");
    assert.equal(await page.locator("#examples a:visible").count(), 1);
    await search.clear();
    const names = await links.evaluateAll(items => items.map(link => link.title));
    assert.ok(names.includes("jme3test.helloworld.HelloLoop"));
    await page.close();
    for (const [i, name] of names.entries()) {
        await checkExample(name, i % 2 === 1);
    }
} finally {
    await browser.close();
}
