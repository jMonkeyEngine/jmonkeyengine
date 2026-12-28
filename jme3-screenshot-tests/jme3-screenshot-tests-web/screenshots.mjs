import assert from "node:assert/strict";
import { once } from "node:events";
import { mkdir, readFile, readdir, rm, writeFile } from "node:fs/promises";
import { createServer } from "node:http";
import { extname, join, resolve, sep } from "node:path";
import { chromium } from "playwright-core";
import { PNG } from "pngjs";

const [, , mode, web, reference, output] = process.argv;
const generating = mode === "generate";
const complete = join(reference, "reference-run-complete.txt");
const changed = join(output, "changed-images");
const report = join(output, "report");
const tests = (await readFile(join(web, "screenshots.txt"), "utf8")).trim().split(/\r?\n/);
assert.ok(tests[0] && tests.every(name => /^[a-zA-Z0-9_]+$/.test(name)), "Invalid screenshot catalog");
assert.equal(new Set(tests).size, tests.length, "Duplicate screenshot case");

// Serve the actual distribution on a fresh origin, including its service worker.
const types = {
    ".js": "text/javascript",
    ".json": "application/json",
    ".html": "text/html",
    ".wasm": "application/wasm",
};
const server = createServer(async (request, response) => {
    try {
        const path = decodeURIComponent(new URL(request.url, "http://localhost").pathname);
        const file = resolve(web, path === "/" ? "index.html" : path.slice(1));
        assert.ok(file.startsWith(resolve(web) + sep));
        const data = await readFile(file);
        response.setHeader("Content-Type", types[extname(file)] || "application/octet-stream");
        response.end(data);
    } catch {
        response.writeHead(404).end();
    }
});

async function capture(context, name, scenario) {
    const page = await context.newPage();
    // Only the test canvas needs its previous completed blit across animation callbacks.
    await page.addInitScript(() => {
        const getContext = HTMLCanvasElement.prototype.getContext;
        HTMLCanvasElement.prototype.getContext = function (type, options) {
            if (type === "webgl2" && this.id === "jme") {
                return getContext.call(this, type, { ...options, preserveDrawingBuffer: true });
            }
            return getContext.apply(this, arguments);
        };
    });
    const errors = [];
    page.on("pageerror", error => errors.push(error.message));
    page.on("console", message => {
        if (message.type() === "error" || /SEVERE/.test(message.text())) errors.push(message.text());
    });
    try {
        await page.goto(
            "http://127.0.0.1:" + server.address().port + "/?test=" + name + "&scenario=" + scenario
        );
        // Complete a cold preload once. Remaining cases exercise the skip path.
        if (name === tests[0]) {
            await page.getByRole("button", { name: "Play", exact: true }).click({ timeout: 60000 });
        } else {
            await page.locator("#play").click();
        }
        await page.waitForFunction(
            () =>
                window.captures?.count === Object.keys(window.captures?.frames ?? {}).length ||
                !document.querySelector("#failure").hidden,
            null,
            { timeout: 60000 }
        );
        const data = await page.evaluate(() => window.captures);
        assert.ok(data?.count, "No frames captured");
        assert.deepEqual(errors, []);
        return data;
    } catch (error) {
        throw new Error(name + " failed: " + errors.join("\n"), { cause: error });
    } finally {
        await page.close();
    }
}

// Use the same channel and pixel tolerances as the shared ImageDifference test.
function compare(expected, actual) {
    const a = PNG.sync.read(expected);
    const b = PNG.sync.read(actual);
    if (a.width !== b.width || a.height !== b.height) return { status: "Resized" };
    const delta = new PNG({ width: a.width, height: a.height });
    let count = 0;
    for (let i = 0; i < a.data.length; i += 4) {
        for (let channel = i; channel < i + 4; channel++) {
            if (Math.abs(a.data[channel] - b.data[channel]) > 3) {
                count++;
                delta.data[i] = 255;
                delta.data[i + 3] = 255;
                break;
            }
        }
    }
    const allowed = Math.max(10, Math.floor(a.width * a.height * 0.0002));
    return count > allowed ? { status: count + " changed pixels", delta } : null;
}

async function frame(name, bytes) {
    const { data } = PNG.sync.read(bytes);
    assert.ok(
        data.some((value, i) => value !== data[i % 4]),
        "Blank frame: " + name
    );
    await writeFile(join(report, name), bytes);
    if (generating) {
        await writeFile(join(reference, name), bytes);
        return `<section><h2>${name}</h2><img alt="Captured" src="${name}"></section>`;
    }
    const before = await readFile(join(reference, name)).catch(error => {
        if (error.code !== "ENOENT") throw error;
    });
    const result = before ? compare(before, bytes) : { status: "New" };
    if (result) await writeFile(join(changed, name), bytes);
    if (before) await writeFile(join(report, "before-" + name), before);
    if (result?.delta) await writeFile(join(report, "diff-" + name), PNG.sync.write(result.delta));
    const images = [];
    if (before) images.push(`<img alt="Reference" src="before-${name}">`);
    images.push(`<img alt="Current" src="${name}">`);
    if (result?.delta) images.push(`<img alt="Difference" src="diff-${name}">`);
    return `<section><h2>${name} · ${result?.status || "Unchanged"}</h2>${images.join("")}</section>`;
}

async function run(context) {
    const rows = [];
    let mismatched = false;
    for (const test of tests) {
        const first = await capture(context, test, 0);
        const frames = new Map();
        for (const [number, url] of Object.entries(first.frames)) {
            const name = test + "_f" + number + "_web.png";
            const bytes = Buffer.from(url.split(",")[1], "base64");
            frames.set(number, bytes);
            rows.push(await frame(name, bytes));
        }
        console.log(test, "frames", [...frames.keys()].join(", "), "scenarios", first.scenarios);
        for (let scenario = 1; scenario < first.scenarios; scenario++) {
            const other = await capture(context, test, scenario);
            for (const [number, expected] of frames) {
                const actual = Buffer.from(other.frames[number].split(",")[1], "base64");
                if (compare(expected, actual)) {
                    const name = test + "_f" + number + "_" + scenario + "_scenario-mismatch.png";
                    await writeFile(join(changed, name), actual);
                    await writeFile(join(report, name), actual);
                    rows.push(`<section><h2>Scenario mismatch · ${name}</h2><img src="${name}"></section>`);
                    mismatched = true;
                }
            }
        }
    }
    const description = generating
        ? "Captured frames"
        : "Reference, current frame and differences in red. New scenes have a single image.";
    await writeFile(
        join(report, "index.html"),
        `<!doctype html>
        <meta charset="utf-8"><title>WebGL2 screenshots</title>
        <style>body{font:16px sans-serif;background:#141820;color:white}img{max-width:33%}</style>
        <h1>WebGL2 screenshots</h1><p>${description}</p>${rows.join("\n")}`
    );
    assert.ok(!mismatched, "Equivalent scenarios rendered differently");
    if (generating) await writeFile(complete, "done\n");
}

assert.ok(["generate", "compare"].includes(mode));
if (generating) {
    await mkdir(reference, { recursive: true });
    await rm(complete, { force: true });
    for (const file of await readdir(reference)) {
        if (file.endsWith("_web.png")) await rm(join(reference, file));
    }
} else {
    assert.equal((await readFile(complete, "utf8")).trim(), "done", "Incomplete reference run");
}
for (const dir of [report, changed]) {
    await rm(dir, { recursive: true, force: true });
    await mkdir(dir, { recursive: true });
}
const browser = await chromium.launch({
    channel: "chrome",
    args: ["--enable-webgl", "--enable-unsafe-swiftshader", "--use-angle=swiftshader"],
});
try {
    server.listen(0, "127.0.0.1");
    await once(server, "listening");
    await run(await browser.newContext({ viewport: { width: 500, height: 400 }, deviceScaleFactor: 1 }));
} finally {
    await browser.close();
    server.close();
}
