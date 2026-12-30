import assert from "node:assert/strict";
import { chromium } from "playwright-core";

// Run against ./gradlew runWebGL2Examples. Pass another localhost URL for a custom port.
const base = new URL(process.argv[2] || "http://localhost:8080/");
const browser = await chromium.launch({
    channel: "chrome",
    headless: true,
    args: ["--enable-webgl", "--enable-unsafe-swiftshader", "--use-angle=swiftshader"],
});

async function checkCanvasInput(page) {
    const positions = await page.evaluate(async () => {
        const { default: hooks, setCanvasInputSize } = await import("./com/jme3/web/Window.js");
        const { default: binds } = await import("./com/jme3/web/WebBindsHub.js");
        const canvas = document.body.appendChild(document.createElement("canvas"));
        canvas.style.cssText = "position:fixed;left:0;top:0";
        const view = { innerWidth: 390, innerHeight: 844, navigator: { userAgent: "iPhone" } };
        hooks.layoutCanvas(canvas, {}, view);
        hooks.bindListeners(canvas);
        const points = [];
        binds.addEventListener("mousemove", e => points.push([e.clientX, e.clientY]));
        binds.addEventListener("touchend", e => {
            const touch = e.changedTouches[0];
            points.push([touch.clientX, touch.clientY]);
        });
        const point = { clientX: 100, clientY: 200 };
        const move = () => document.dispatchEvent(new MouseEvent("mousemove", point));
        canvas.width = 1170;
        canvas.height = 2532;
        setCanvasInputSize(canvas, 390, 844);
        hooks.layoutCanvas(canvas, {}, view);
        move();
        const touch = new Touch({ identifier: 1, target: canvas, ...point });
        canvas.dispatchEvent(new TouchEvent("touchend", { changedTouches: [touch] }));
        setCanvasInputSize(canvas, canvas.width, canvas.height);
        move();
        hooks.layoutCanvas(canvas, { ScreenOrientation: "landscape" }, view);
        setCanvasInputSize(canvas, 844, 390);
        move();
        return points;
    });
    assert.deepEqual(positions, [[100, 644], [100, 644], [300, 1932], [200, 100]]);
}

async function checkPlaybackTime(page) {
    const result = await page.evaluate(async () => {
        const { default: renderer } = await import("./com/jme3/web/AudioRenderer.js");
        const audio = await import("./com/jme3/web/WebBinds.js");
        renderer.bind();

        // Suspend at exact render boundaries. Each sample encodes its position in seconds.
        const rate = 16384;
        const ctx = new OfflineAudioContext(1, 3 * rate, rate);
        const original = window.AudioContext;
        window.AudioContext = function () { return ctx; };
        audio.createAudioContext(rate, 1);
        window.AudioContext = original;
        const ramp = Float32Array.from({ length: rate }, (_, i) => i / rate);
        audio.createAudioBuffer(1, 2, [ramp], rate, rate);
        audio.createAudioSource(1, 3, false);
        audio.setAudioBuffer(1, 3, 2);
        audio.setAudioLoop(1, 3, true);
        audio.playAudioSource(1, 3);
        const time = () => audio.getAudioPlaybackTime(1, 3);
        const positions = [time()];
        let rendered;
        async function renderTo(seconds) {
            const suspended = ctx.suspend(seconds);
            if (rendered) await ctx.resume();
            else rendered = ctx.startRendering();
            await suspended;
        }

        await renderTo(0.125);
        positions.push(time());
        await renderTo(0.25);
        audio.setAudioPitch(1, 3, 2);
        await renderTo(0.5);
        audio.pauseAudioSource(1, 3);
        positions.push(time());
        await renderTo(0.75);
        positions.push(time());
        audio.playAudioSource(1, 3);
        await renderTo(1);
        audio.setAudioLoop(1, 3, false);
        positions.push(time());
        await renderTo(1.125);
        audio.pauseAudioSource(1, 3);
        positions.push(time());

        // Stream four quarter-second chunks at a different sample rate from the context.
        const streamRate = 32000;
        const chunk = [new Float32Array(streamRate / 4)];
        let completed = 0;
        audio.addAudioChunkListener((context, source, frames) => completed += frames);
        const streamFrames = () => Math.round(completed + audio.getPlayedFramesInQueue(1, 4));
        audio.createAudioSource(1, 4, true);
        audio.playAudioSource(1, 4);
        for (let i = 0; i < 3; i++) audio.queueAudioChunk(1, 4, chunk, streamRate);
        await renderTo(1.25);
        const frames = [streamFrames()];
        audio.queueAudioChunk(1, 4, chunk, streamRate);
        frames.push(streamFrames());
        await renderTo(1.375);
        frames.push(streamFrames());
        audio.pauseAudioSource(1, 4);
        await renderTo(1.5);
        frames.push(streamFrames());
        audio.playAudioSource(1, 4);
        await renderTo(1.75);
        frames.push(streamFrames());
        audio.setAudioPitch(1, 4, 2);
        await renderTo(1.875);
        frames.push(streamFrames());
        await renderTo(2.5);
        frames.push(streamFrames());
        await ctx.resume();
        const samples = (await rendered).getChannelData(0);
        return { positions, resumedSample: samples[0.75 * rate], frames };
    });
    assert.deepEqual(result.positions, [0, 0.125, 0.75, 0.75, 0.25, 0.5]);
    assert.equal(result.resumedSample, 0.75);
    // Each start, resume or pitch change schedules playback 15 ms ahead.
    assert.deepEqual(result.frames, [0, 0, 3520, 3520, 11040, 18080, 32000]);
}

async function checkExample(context, name, useBackLink) {
    // Release the previous WebGL context and Wasm heap between samples.
    const page = await context.newPage();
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
        for (const method of ["drawElements", "drawArrays", "drawElementsInstanced", "drawArraysInstanced"]) {
            const draw = gl[method];
            gl[method] = function (...args) {
                if (!pending) {
                    pending = true;
                    requestAnimationFrame(() => {
                        pending = false;
                        window.drawnFrames++;
                    });
                }
                return draw.apply(this, args);
            };
        }
    });
    try {
        await page.goto(base.href);
        await page.locator('#examples a[title="' + name + '"]').click();
        await page.waitForURL(url => url.searchParams.get("example") === name);
        await page.waitForFunction(
            () => (window.drawnFrames >= 4 && !document.querySelector("#jmeLoading"))
                || !document.querySelector("#failure").hidden || !location.search,
            null,
            { timeout: 60000 }
        );
        if (!new URL(page.url()).search) {
            await page.getByRole("searchbox").waitFor();
            assert.deepEqual(errors, []);
            console.log(name + " completed during initialization and returned to the menu");
            return;
        }
        assert.ok(await page.locator("#failure").isHidden());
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
    await checkPlaybackTime(page);
    await checkCanvasInput(page);
    await page.close();
    // Keep the asset cache between examples and report the entire catalog in one run.
    const context = await browser.newContext({ viewport: { width: 740, height: 480 } });
    const failures = [];
    for (const [i, name] of names.entries()) {
        try {
            await checkExample(context, name, i % 2 === 1);
        } catch (error) {
            console.error(error);
            failures.push(name);
        }
    }
    await context.close();
    assert.deepEqual(failures, [], "Examples that failed: " + failures.join(", "));
} finally {
    await browser.close();
}
