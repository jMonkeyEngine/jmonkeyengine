import Binds from "./com/jme3/web/WebBindsHub.js";
import AudioRenderer from "./com/jme3/web/AudioRenderer.js";
import WindowHooks from "./com/jme3/web/Window.js";
let loadingAnimationTimer = null;
let loadingAnimation = null;
let fullscreenRequested = false;
let fullscreenWarningIssued = false;

function renderLoadingAnimation() {
    if (loadingAnimation) return;
    const el = document.createElement("div");
    el.setAttribute("id", "jmeLoading");
    el.innerHTML = '<span class="jmeLoader"></span>';
    document.body.appendChild(el);
    loadingAnimation = el;
}

function bind(canvas) {
    AudioRenderer.bind();
    WindowHooks.bind(canvas);
    if (!Binds.firstFrame) WindowHooks.bindListeners(canvas);
    Binds.addEventListener("ping", () => {
        if (loadingAnimation) {
            loadingAnimation.remove();
            loadingAnimation = null;
        }

        if (loadingAnimationTimer) clearTimeout(loadingAnimationTimer);

        loadingAnimationTimer = setTimeout(() => {
            renderLoadingAnimation();
        }, 10000);
    });
}

function requestAppFullscreen(canvas, explicit = false) {
    const target = document.documentElement || canvas;
    if (!explicit && !fullscreenRequested) return;
    if (document.fullscreenElement === target) {
        if (explicit) document.exitFullscreen().catch(() => {});
        return;
    }
    if (!document.fullscreenEnabled || typeof target.requestFullscreen !== "function") {
        if (explicit && /iPhone|iPod/.test(navigator.userAgent) && !navigator.standalone) {
            window.alert(
                navigator.language?.startsWith("it")
                    ? "Per giocare senza barre, in Safari scegli Condividi → Aggiungi alla schermata Home, poi apri il gioco dalla nuova icona."
                    : "To play without browser bars in Safari, choose Share → Add to Home Screen, then launch the game from its icon."
            );
        }
        if (!fullscreenWarningIssued) {
            fullscreenWarningIssued = true;
            console.warn("jME web: fullscreen was requested, but the Fullscreen API is unavailable.");
        }
        return;
    }
    const request = target.requestFullscreen();
    if (request && typeof request.catch === "function") {
        request.catch(error => {
            console.warn("jME web: fullscreen request was rejected by the browser.", error);
        });
    }
}

function showFullscreenButton(config, canvas, show) {
    const requested = Boolean(show);
    if (fullscreenRequested !== requested) {
        fullscreenRequested = requested;
        fullscreenWarningIssued = false;
        if (!requested && document.fullscreenElement && document.exitFullscreen) {
            const exit = document.exitFullscreen();
            if (exit && typeof exit.catch === "function") exit.catch(() => {});
        }
    }

    const button = document.querySelector("#jmeFullscreenButton");
    if (
        !config.showFullScreenButton ||
        navigator.standalone ||
        window.matchMedia?.("(display-mode: standalone)").matches
    ) {
        if (button) button.remove();
        return;
    }
    const visible = requested || config.offerFullscreen === true;
    if (visible && !button) {
        const el = document.createElement("button");
        el.type = "button";
        el.setAttribute("aria-label", navigator.language?.startsWith("it") ? "Schermo intero" : "Fullscreen");
        el.setAttribute("id", "jmeFullscreenButton");
        el.innerHTML = '<span class="jmeFullscreenIcon"></span>';
        document.body.appendChild(el);
        el.addEventListener("click", e => {
            e.stopPropagation();
            requestAppFullscreen(canvas, true);
        });
    } else if (!visible && button) {
        button.remove();
    }
}

let releaseFrame;
let firstFrameReady = false;

export function reveal() {
    const canvas = document.querySelector("canvas#jme");
    if (Binds.firstFrame) {
        delete Binds.firstFrame;
        WindowHooks.bindListeners(canvas);
        AudioRenderer.restoreAudio();
        releaseFrame();
    }
    canvas.style.visibility = "visible";
    canvas.focus();
    if (!firstFrameReady) renderLoadingAnimation();
}

export default async function launch(config, runtime, onReady) {
    config = { canvasSelector: "canvas#jme", showFullScreenButton: true, ...config };
    const args = config.args || [];
    const canvas = document.querySelector(config.canvasSelector);
    if (config.offerFullscreen) showFullscreenButton(config, canvas, false);
    Binds.addEventListener("toggleFullscreen", v => {
        showFullscreenButton(config, canvas, v);
    });
    Binds.addEventListener("requestFullscreenToggle", () => requestAppFullscreen(canvas, true));
    // Browsers only allow requestFullscreen() while handling a user gesture.
    // Remember the application preference and honor it on the next canvas click.
    canvas.addEventListener("click", () => requestAppFullscreen(canvas), true);
    canvas.addEventListener("touchend", () => requestAppFullscreen(canvas), { capture: true, passive: true });

    // make canvas always full screen
    let resizeTimeout = null;
    function resize() {
        if (resizeTimeout) {
            clearTimeout(resizeTimeout);
        }
        resizeTimeout = setTimeout(() => {
            const { width, height } = WindowHooks.layoutCanvas(canvas, config, window);
            const pixelRatio =
                Number.isFinite(window.devicePixelRatio) && window.devicePixelRatio > 0
                    ? window.devicePixelRatio
                    : 1;
            Binds.fireEvent("resizeRenderTarget", width, height, pixelRatio);
            resizeTimeout = null;
        }, 100);
    }
    window.addEventListener("resize", resize);
    window.visualViewport?.addEventListener("resize", resize);
    WindowHooks.layoutCanvas(canvas, config, window);
    canvas.addEventListener("resize", resize);

    // listen to loss of webgl context
    canvas.addEventListener("webglcontextlost", event => {
        event.preventDefault();
        console.warn("WebGL context lost");
        Binds.fireEvent("webglcontextlost");
    });

    canvas.addEventListener("webglcontextrestored", event => {
        console.info("WebGL context restored");
        Binds.fireEvent("webglcontextrestored");
    });

    if (onReady) {
        const play = new Promise(resolve => {
            releaseFrame = resolve;
        });
        Binds.firstFrame = () => {
            firstFrameReady = true;
            onReady();
            return play;
        };
    }
    bind(canvas);

    // resize canvas the first time the backend comes alive
    let firstPing = true;
    Binds.addEventListener("ping", () => {
        if (!firstPing) return;
        resize();
        firstPing = false;
    });

    if (!onReady) reveal();
    await runtime.main(args);
    resize();
}
