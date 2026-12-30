import launch, { reveal } from "./launcher.js";
import { indexAssets, loadRuntime, preload } from "./runtime.js";

const splash = document.querySelector("#splash");
const play = document.querySelector("#play");
const failure = document.querySelector("#failure");

function fail(error) {
    failure.textContent = "Could not start the game.\n" + (error?.message || error);
    failure.hidden = false;
    console.error(error);
}

function progress(current, total) {
    const percent = Math.floor((100 * current) / total);
    document.querySelector("progress").value = percent;
    document.querySelector("#percent").textContent = percent + "%";
}

async function start() {
    const response = await fetch("./game.json");
    if (!response.ok) throw new Error("Missing game.json");
    const config = await response.json();
    document.title = config.title;
    document.querySelector("h1").textContent = config.title;
    const logo = document.querySelector("#logo");
    logo.onerror = () => {
        logo.onerror = null;
        logo.src = "./jme-icon.png";
    };
    logo.src = "./" + config.logo;
    document.querySelector('link[rel="icon"]').href = logo.src;

    if (config.showEngineLogo !== false) {
        const brand = document.querySelector(".brand");
        brand.querySelector("img").src = "./jme-logo.png";
        brand.hidden = false;
    }

    const controller = new AbortController();
    const urls = indexAssets();
    const runtime = urls.then(loadRuntime);
    let launched = false;
    const optional = urls.then(files =>
        preload(files, controller.signal, (finished, total) => progress(finished * 80, total * 100))
    );
    splash.hidden = false;
    play.addEventListener(
        "click",
        async () => {
            controller.abort();
            play.disabled = true;
            play.textContent = "Starting…";
            // Resume an existing audio context within the gesture, before awaiting anything.
            if (launched) {
                splash.hidden = true;
                reveal();
                return;
            }
            try {
                const game = await runtime;
                splash.hidden = true;
                await launch(config, game);
            } catch (error) {
                fail(error);
            }
        },
        { once: true }
    );

    const [game] = await Promise.all([runtime, optional]);
    if (controller.signal.aborted) return;
    document.querySelector("#status span").textContent = "Preparing scene";
    // Let the browser paint the last preload update before compiling shaders.
    await new Promise(resolve => requestAnimationFrame(resolve));
    if (controller.signal.aborted) return;
    launched = true;
    await new Promise((resolve, reject) => launch(config, game, resolve).catch(reject));
    if (controller.signal.aborted) return;
    progress(1, 1);
    document.querySelector("#status span").textContent = "Ready";
    play.textContent = "Play";
}

start().catch(fail);
