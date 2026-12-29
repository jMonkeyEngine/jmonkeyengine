import Binds from "./WebBindsHub.js";
let pointerLock = false;
const SOFT_KEYBOARD_ID = "jmeSoftKeyboardInput";

function supportsNativeSoftKeyboard() {
    const nav = typeof navigator !== "undefined" ? navigator : {};
    const touchCapable =
        Number(nav.maxTouchPoints || 0) > 0 ||
        (typeof matchMedia === "function" && matchMedia("(pointer: coarse)").matches);
    return touchCapable && typeof document !== "undefined";
}

function bindSoftKeyboard(canvas) {
    let requested = false;
    let pendingTap = false;
    let touchActive = false;
    let focusOnTouchEnd = false;
    let trigger = null;
    let input = null;
    const sentinel = "\u200b";

    const fieldTextWithoutSentinel = value => String(value).replace(sentinel, "");

    const ensureInput = () => {
        if (input) return input;
        input = document.createElement("textarea");
        input.id = SOFT_KEYBOARD_ID;
        input.setAttribute("aria-hidden", "true");
        input.setAttribute("autocomplete", "off");
        input.setAttribute("autocapitalize", "off");
        input.setAttribute("autocorrect", "off");
        input.setAttribute("spellcheck", "false");
        input.inputMode = "text";
        input.value = sentinel;
        input.style.cssText = [
            "position:fixed",
            "left:0",
            "bottom:0",
            "width:1px",
            "height:1px",
            "padding:0",
            "border:0",
            "opacity:0.01",
            "pointer-events:none",
            "z-index:-1",
        ].join(";");

        const resetValue = () => {
            input.value = sentinel;
            input.setSelectionRange(input.value.length, input.value.length);
        };
        input.addEventListener("focus", resetValue);
        const forwardedCodes = new Set();
        const emitKey = event =>
            Binds.fireEvent(event.type, {
                type: event.type,
                key: event.key,
                code: event.code,
                repeat: Boolean(event.repeat),
                ctrlKey: Boolean(event.ctrlKey),
                shiftKey: Boolean(event.shiftKey),
                altKey: Boolean(event.altKey),
                metaKey: Boolean(event.metaKey),
            });
        input.addEventListener("keydown", event => {
            const modified = event.ctrlKey || event.metaKey || event.altKey;
            const textKey =
                !modified &&
                (String(event.key || "").length === 1 ||
                    event.code === "Backspace" ||
                    event.code === "Delete" ||
                    event.code === "Enter");
            if (!textKey) {
                event.preventDefault();
                forwardedCodes.add(event.code);
                emitKey(event);
            }
        });
        input.addEventListener("keyup", event => {
            if (forwardedCodes.delete(event.code)) emitKey(event);
        });
        input.addEventListener("input", event => {
            if (!requested) {
                resetValue();
                return;
            }
            const inputType = String(event.inputType || "");
            let data = event.data == null ? "" : String(event.data);
            if (!data && inputType.startsWith("insert")) {
                data = fieldTextWithoutSentinel(input.value);
            }
            if (inputType === "insertLineBreak" || inputType === "insertParagraph") {
                data = "\n";
            }
            Binds.fireEvent("textinput", {
                type: "textinput",
                inputType,
                data,
            });
            resetValue();
        });
        document.body.appendChild(input);
        return input;
    };

    let nativeEditor = null;

    const removeEditor = () => {
        if (!nativeEditor) return;
        const { bar, field } = nativeEditor;
        nativeEditor.last = null;
        nativeEditor = null;
        field.value = ""; // especially important for password fields
        if (document.activeElement === field) field.blur();
        bar.remove();
    };

    const positionEditor = () => {
        if (!nativeEditor) return;
        const { bar, field } = nativeEditor;
        const vv = window.visualViewport;
        const left = Math.max(0, vv?.offsetLeft || 0);
        const top = Math.max(0, vv?.offsetTop || 0);
        const width = Math.max(0, vv?.width ?? window.innerWidth);
        const height = Math.max(0, vv?.height ?? window.innerHeight);
        const layoutWidth = document.documentElement.clientWidth || window.innerWidth;
        const layoutHeight = document.documentElement.clientHeight || window.innerHeight;
        const right = left + width;
        const bottom = top + height;
        const gutter = width < 100 || height < 55 ? 2 : 5;
        const idealHeight = field.tagName === "TEXTAREA" ? 57 : 34;
        // Fixed coordinates refer to the layout viewport. Center within the
        // visible part, allowing for Safari's horizontal and vertical pan.
        // The safe area only reduces the usable interval when it intersects it.
        const firstX = `max(${left}px, env(safe-area-inset-left, 0px))`;
        const lastX = `min(${right}px, calc(${layoutWidth}px - env(safe-area-inset-right, 0px)))`;
        const firstY = `max(${top}px, env(safe-area-inset-top, 0px))`;
        const lastY = `min(${bottom}px, calc(${layoutHeight}px - env(safe-area-inset-bottom, 0px)))`;
        const usableWidth = `calc(${lastX} - ${firstX} - ${2 * gutter}px)`;
        const usableHeight = `calc(${lastY} - ${firstY} - ${2 * gutter}px)`;
        const editorWidth = `max(0px, min(520px, ${usableWidth}))`;
        const editorHeight = `max(0px, min(${idealHeight}px, ${usableHeight}))`;

        bar.style.left = `calc(${firstX} + (${lastX} - ${firstX} - ${editorWidth}) / 2)`;
        bar.style.top = `calc(${lastY} - ${editorHeight} - ${gutter}px)`;
        bar.style.width = editorWidth;
        bar.style.height = editorHeight;
        bar.style.padding = height < 38 ? "0 1px" : "2px";
        bar.style.gap = width < 125 ? "2px" : "4px";
        nativeEditor.done.style.maxWidth = width < 125 ? "42%" : "";
    };

    const setEditorValue = (editor, value, start, end) => {
        const { field } = editor;
        if (field.value !== value) field.value = value;
        const from = Math.min(start, end);
        const to = Math.max(start, end);
        const direction = start > end ? "backward" : "forward";
        if (
            field.selectionStart !== from ||
            field.selectionEnd !== to ||
            (from !== to && field.selectionDirection !== direction)
        ) {
            field.setSelectionRange(from, to, direction);
        }
        editor.last = [field.value, start, end];
    };

    const createEditor = (id, value, start, end, secret, multiline) => {
        removeEditor();
        // A legacy boolean request may have made its own hidden bridge.
        // Leave exactly one element holding this input ID.
        if (input) {
            input.value = "";
            input.remove();
            input = null;
        }
        // Keep the editable control in the actual page, independent of the
        // canvas (which can be rotated or obscured by the native keyboard).
        const bar = document.createElement("form");
        bar.id = "jmeSoftKeyboardEditor";
        bar.style.cssText =
            "position:fixed;display:none;align-items:stretch;gap:4px;padding:2px;margin:0;box-sizing:border-box;z-index:2147483647;color:#fff4d6;background:#102124;border:1px solid #d28538;border-radius:6px;font:16px system-ui;user-select:text";
        const field = document.createElement(multiline && !secret ? "textarea" : "input");
        if (field.tagName === "INPUT") field.type = secret ? "password" : "text";
        else field.rows = 2;
        field.id = SOFT_KEYBOARD_ID;
        field.setAttribute(
            "aria-label",
            /^it\b/i.test(document.documentElement.lang || navigator.language || "")
                ? "Testo del gioco"
                : "Game text"
        );
        field.autocomplete = "off";
        field.autocapitalize = "off";
        field.setAttribute("autocorrect", "off");
        field.spellcheck = false;
        field.setAttribute("enterkeyhint", multiline && !secret ? "enter" : "done");
        field.style.cssText =
            "flex:1 1 0;min-width:0;min-height:0;box-sizing:border-box;padding:0 6px;margin:0;border:1px solid #d28538;border-radius:4px;color:#fff4d6;background:#182e31;font:16px/1.1 system-ui;user-select:text;-webkit-user-select:text;resize:none;outline-offset:-1px";
        const done = document.createElement("button");
        done.type = "submit";
        done.textContent = /^it\b/i.test(document.documentElement.lang || navigator.language || "")
            ? "Fine"
            : "Done";
        done.style.cssText =
            "flex:0 0 auto;min-width:0;min-height:0;overflow:hidden;padding:0 7px;margin:0;border:1px solid #d28538;border-radius:4px;background:#ffca62;color:#211809;font:600 16px/1.05 system-ui;touch-action:manipulation;outline-offset:-1px";
        bar.append(field, done);
        const editor = { id, bar, field, done, last: null, composing: false };
        const publishEdit = (finish = false) => {
            if (editor !== nativeEditor || (editor.composing && !finish)) return;
            let anchor = field.selectionStart;
            let caret = field.selectionEnd;
            if (field.selectionDirection === "backward") [anchor, caret] = [caret, anchor];
            const next = [field.value, anchor, caret];
            if (!finish && editor.last && next.every((value, i) => value === editor.last[i])) return;
            editor.last = next;
            Binds.notify("nativeTextEdit", id, ...next, finish);
        };
        // Input/selection events come from the browser, including paste,
        // word selection, caret gestures and IME. Do not replay key codes.
        field.addEventListener("input", () => publishEdit());
        field.addEventListener("select", () => publishEdit());
        field.addEventListener("compositionstart", () => {
            editor.composing = true;
        });
        field.addEventListener("compositionend", () => {
            editor.composing = false;
            publishEdit();
        });
        field.addEventListener("keydown", event => {
            if (event.key === "Escape" && !event.isComposing) {
                event.preventDefault();
                publishEdit(true);
            }
        });
        bar.addEventListener("submit", event => {
            event.preventDefault();
            publishEdit(true);
        });
        for (const type of ["mousemove", "wheel", "mousedown", "mouseup", "keydown", "keyup", "keypress"]) {
            bar.addEventListener(type, event => event.stopPropagation());
        }
        // Avoid ever attaching a clear-text secret as an HTML attribute.
        document.body.appendChild(bar);
        nativeEditor = editor;
        setEditorValue(editor, value, start, end);
        return editor;
    };

    window.addEventListener("resize", positionEditor, { passive: true });
    if (window.visualViewport) {
        window.visualViewport.addEventListener("resize", positionEditor, { passive: true });
        window.visualViewport.addEventListener("scroll", positionEditor, { passive: true });
    }

    const focusInput = () => {
        if (!requested || !supportsNativeSoftKeyboard()) return false;
        const field = nativeEditor ? nativeEditor.field : ensureInput();
        try {
            if (nativeEditor) {
                nativeEditor.bar.style.display = "flex";
                positionEditor();
            }
            field.focus({ preventScroll: true });
            if (nativeEditor) {
                // Safari can finish moving the visual viewport a frame after focus.
                window.requestAnimationFrame(positionEditor);
            } else {
                field.setSelectionRange(field.value.length, field.value.length);
            }
            if (navigator.virtualKeyboard && typeof navigator.virtualKeyboard.show === "function") {
                const result = navigator.virtualKeyboard.show();
                if (result && typeof result.catch === "function") result.catch(() => {});
            }
            return document.activeElement === field;
        } catch (error) {
            console.warn("jME web: native virtual keyboard could not be opened.", error);
            return false;
        }
    };

    const showTrigger = show => {
        if (show && !trigger) {
            trigger = document.createElement("button");
            trigger.type = "button";
            trigger.textContent = "⌨";
            trigger.title = /^it\b/i.test(document.documentElement.lang || navigator.language || "")
                ? "Apri tastiera"
                : "Open keyboard";
            trigger.setAttribute("aria-label", trigger.title);
            trigger.style.cssText =
                "position:fixed;top:max(8px,env(safe-area-inset-top));right:max(12px,env(safe-area-inset-right));z-index:2147483647;min-width:48px;min-height:44px;background:#1a2534;color:white;border:1px solid #6d8aac;border-radius:8px;font:24px system-ui;touch-action:manipulation";
            for (const event of ["mousedown", "mouseup"]) {
                trigger.addEventListener(event, e => e.stopPropagation());
            }
            trigger.addEventListener("click", event => {
                event.stopPropagation();
                focusFromGesture();
            });
            document.body.appendChild(trigger);
        }
        if (trigger) trigger.hidden = !show;
    };

    const focusFromGesture = () => {
        if (!requested) return;
        // A preceding asynchronous focus could set activeElement without opening
        // the iOS keyboard. Refocus inside this trusted gesture.
        if (input && document.activeElement === input) input.blur();
        if (focusInput()) {
            pendingTap = false;
            showTrigger(false);
        }
    };
    canvas.addEventListener(
        "touchstart",
        () => {
            touchActive = true;
        },
        { passive: true }
    );
    canvas.addEventListener(
        "touchcancel",
        () => {
            touchActive = false;
            focusOnTouchEnd = false;
        },
        { passive: true }
    );
    canvas.addEventListener(
        "touchend",
        () => {
            touchActive = false;
            if (pendingTap && focusOnTouchEnd) focusFromGesture();
            focusOnTouchEnd = false;
        },
        { passive: true }
    );

    Binds.addEventListener("nativeTextEditor", (operation, session, value, start, end, secret, multiline) => {
        if (operation === "open") {
            if (!supportsNativeSoftKeyboard()) return;
            createEditor(session, value, start, end, secret, multiline);
            requested = true;
            pendingTap = true;
            focusOnTouchEnd = touchActive;
            showTrigger(true);
        } else if (nativeEditor?.id === session) {
            if (operation === "sync" && !nativeEditor.composing) {
                setEditorValue(nativeEditor, value, start, end);
            } else if (operation === "close") {
                removeEditor();
                requested = false;
                pendingTap = false;
                focusOnTouchEnd = false;
                showTrigger(false);
            }
        }
    });

    Binds.addEventListener("showSoftKeyboard", show => {
        requested = Boolean(show);
        if (!requested) {
            pendingTap = false;
            focusOnTouchEnd = false;
            showTrigger(false);
            removeEditor();
            if (input && document.activeElement === input) input.blur();
            if (navigator.virtualKeyboard && typeof navigator.virtualKeyboard.hide === "function") {
                const result = navigator.virtualKeyboard.hide();
                if (result && typeof result.catch === "function") result.catch(() => {});
            }
            return true;
        }
        if (!supportsNativeSoftKeyboard()) return false;
        // The game processes touch on its next frame. Its request can arrive after
        // touchend; provide a real browser button for a fresh activation in that case.
        pendingTap = true;
        focusOnTouchEnd = touchActive;
        showTrigger(true);
        return true;
    });
}

function bindGamepads() {
    const previous = new Map();
    let active = false;
    let pollSequence = 0;
    const snapshot = (gamepad, seenSequence) => ({
        id: String(gamepad.id || `Gamepad ${gamepad.index}`),
        mapping: String(gamepad.mapping || ""),
        axes: Array.from(gamepad.axes || [], value => Number(value) || 0),
        buttons: Array.from(gamepad.buttons || [], button => Number(button?.value) || 0),
        pressed: Array.from(gamepad.buttons || [], button => Boolean(button?.pressed)),
        seenSequence,
    });

    const changed = (before, gamepad) => {
        const axes = gamepad.axes || [];
        const buttons = gamepad.buttons || [];
        if (
            !before ||
            before.id !== String(gamepad.id || `Gamepad ${gamepad.index}`) ||
            before.mapping !== String(gamepad.mapping || "") ||
            before.axes.length !== axes.length ||
            before.buttons.length !== buttons.length
        )
            return true;
        for (let i = 0; i < axes.length; i++) {
            if (Math.abs((Number(axes[i]) || 0) - before.axes[i]) > 0.0001) return true;
        }
        for (let i = 0; i < buttons.length; i++) {
            const button = buttons[i];
            if (
                Math.abs((Number(button && button.value) || 0) - before.buttons[i]) > 0.0001 ||
                Boolean(button && button.pressed) !== before.pressed[i]
            )
                return true;
        }
        return false;
    };

    const poll = force => {
        if (!active || typeof navigator.getGamepads !== "function") return;
        const gamepads = navigator.getGamepads() || [];
        const sequence = ++pollSequence;
        for (const gamepad of gamepads) {
            if (!gamepad || !gamepad.connected) continue;
            const index = Number(gamepad.index);
            const prior = previous.get(index);
            if (!prior) {
                Binds.fireEvent("gamepadconnected", {
                    type: "gamepadconnected",
                    index,
                    id: String(gamepad.id || `Gamepad ${index}`),
                    mapping: String(gamepad.mapping || ""),
                    axisCount: (gamepad.axes || []).length,
                    buttonCount: (gamepad.buttons || []).length,
                });
            }
            if (force || changed(prior, gamepad)) {
                const next = snapshot(gamepad, sequence);
                Binds.fireEvent("gamepadstate", {
                    type: "gamepadstate",
                    index,
                    id: next.id,
                    mapping: next.mapping,
                    axes: next.axes,
                    buttons: next.buttons,
                    pressed: next.pressed,
                    timestamp: Number(gamepad.timestamp) || 0,
                });
                previous.set(index, next);
            } else {
                prior.seenSequence = sequence;
            }
        }
        for (const [index, state] of previous) {
            if (state.seenSequence !== sequence) {
                previous.delete(index);
                Binds.fireEvent("gamepaddisconnected", {
                    type: "gamepaddisconnected",
                    index,
                });
            }
        }
    };

    Binds.addEventListener("pollGamepads", () => {
        if (typeof navigator.getGamepads !== "function") return false;
        if (!active) {
            active = true;
            const onFrame = () => {
                poll(false);
                window.requestAnimationFrame(onFrame);
            };
            window.requestAnimationFrame(onFrame);
        }
        poll(true);
        return true;
    });
    Binds.addEventListener("setGamepadRumble", (index, amountHigh, amountLow, durationMillis) => {
        if (typeof navigator.getGamepads !== "function") return false;
        const gamepad = (navigator.getGamepads() || [])[Number(index)];
        if (!gamepad) return false;
        const actuator = gamepad.vibrationActuator || (gamepad.hapticActuators && gamepad.hapticActuators[0]);
        if (!actuator) return false;
        const duration = Math.max(0, Math.min(Number(durationMillis) || 0, 60_000));
        if (duration === 0 && typeof actuator.reset === "function") return actuator.reset();
        if (typeof actuator.playEffect !== "function") return false;
        return actuator.playEffect("dual-rumble", {
            duration,
            startDelay: 0,
            strongMagnitude: Math.max(0, Math.min(1, Number(amountLow) || 0)),
            weakMagnitude: Math.max(0, Math.min(1, Number(amountHigh) || 0)),
        });
    });
}

function bind(canvas) {
    let reloadRequested = false;
    Binds.addEventListener("reloadPage", () => {
        if (reloadRequested) return;
        reloadRequested = true;
        window.location.reload();
    });

    Binds.addEventListener("getRenderTarget", () => {
        return canvas;
    });

    Binds.addEventListener("setPageTitle", title => {
        if (typeof title !== "string") return;
        if (window.document) {
            window.document.title = title;
        }
        window.name = title;
    });

    Binds.addEventListener("togglePointerLock", v => {
        pointerLock = Boolean(v);
        if (!pointerLock && document.pointerLockElement === canvas) {
            document.exitPointerLock();
        }
    });

    canvas.addEventListener("click", e => {
        if (pointerLock && document.pointerLockElement !== canvas) {
            const request = canvas.requestPointerLock();
            if (request && typeof request.catch === "function") {
                request.catch(() => {});
            }
        }
    });

    bindSoftKeyboard(canvas);
    bindGamepads();
}

const canvasLayouts = new WeakMap();

// Keep the camera dimensions across CSS layout changes until the engine reshapes.
export function setCanvasInputSize(canvas, inputWidth, inputHeight) {
    canvasLayouts.set(canvas, { ...canvasLayouts.get(canvas), inputWidth, inputHeight });
}

// A browser may refuse orientation locks outside fullscreen. Rotate the game
// surface instead; the browser chrome and the device orientation stay untouched.
function layoutCanvas(canvas, config, view) {
    const nav = view.navigator || {};
    const mobile =
        typeof nav.userAgentData?.mobile === "boolean"
            ? nav.userAgentData.mobile
            : /Android|iPhone|iPad|iPod|IEMobile|Opera Mini|Mobile/i.test(nav.userAgent || "") ||
              (nav.platform === "MacIntel" && nav.maxTouchPoints > 1);
    const requested = String(config.ScreenOrientation || "").toLowerCase();
    const w = Math.max(1, Math.round(view.innerWidth));
    const h = Math.max(1, Math.round(view.innerHeight));
    const rotated = mobile && ((requested === "landscape" && w < h) || (requested === "portrait" && w > h));
    const width = rotated ? h : w;
    const height = rotated ? w : h;
    const previous = canvasLayouts.get(canvas);
    if (previous && previous.rotated !== rotated) Binds.fireEvent("inputreset");
    canvas.style.width = width + "px";
    canvas.style.height = height + "px";
    canvas.style.transformOrigin = rotated ? "0 0" : "";
    canvas.style.transform = rotated ? "translateX(" + w + "px) rotate(90deg)" : "";
    const layout = { ...previous, width, height, rotated };
    canvasLayouts.set(canvas, layout);
    return layout;
}

function bindListeners(canvas) {
    canvas.style.touchAction = "none";
    document.documentElement.style.overscrollBehavior = "none";
    let PIXELS_PER_LINE = null;
    const prepareEvent = inputEvent => {
        const event = {};
        const keys = [
            "type",
            "clientX",
            "clientY",
            "screenX",
            "screenY",
            "button",
            "buttons",
            "ctrlKey",
            "shiftKey",
            "altKey",
            "metaKey",
            "deltaY",
            "deltaMode",
            "key",
            "code",
            "repeat",
            "pointerId",
            "pointerType",
            "movementX",
            "movementY",
        ];
        for (const key of keys) {
            if (inputEvent[key] !== undefined) event[key] = inputEvent[key];
        }

        // All pointers, including changedTouches on release, use the same
        // inverse transform and bottom-left origin as the game camera.
        const layout = canvasLayouts.get(canvas);
        const rotated = layout?.rotated;
        const rect = canvas.getBoundingClientRect();
        const width = layout?.inputWidth ?? canvas.width;
        const height = layout?.inputHeight ?? canvas.height;
        const sx = width / Math.max(1, rotated ? rect.height : rect.width);
        const sy = height / Math.max(1, rotated ? rect.width : rect.height);
        const mapX = p => Math.round((rotated ? p.clientY - rect.top : p.clientX - rect.left) * sx);
        const mapY = p =>
            Math.round(rotated ? (p.clientX - rect.left) * sy : height - (p.clientY - rect.top) * sy);
        const makeTouchesClonable = tx => {
            const touches = [];
            for (let i = 0; i < tx.length; i++) {
                const t = tx[i];
                touches.push({
                    identifier: t.identifier,
                    clientX: mapX(t),
                    clientY: mapY(t),
                    screenX: t.screenX,
                    screenY: t.screenY,
                    force: t.force,
                });
            }
            return touches;
        };
        event.touches = inputEvent.touches ? makeTouchesClonable(inputEvent.touches) : [];
        event.targetTouches = inputEvent.targetTouches ? makeTouchesClonable(inputEvent.targetTouches) : [];
        event.changedTouches = inputEvent.changedTouches
            ? makeTouchesClonable(inputEvent.changedTouches)
            : [];

        if (event.movementX !== undefined || event.movementY !== undefined) {
            const dx = event.movementX || 0,
                dy = event.movementY || 0;
            event.movementX = (rotated ? dy : dx) * sx;
            event.movementY = (rotated ? dx : -dy) * sy;
        }
        if (event.clientX !== undefined && event.clientY !== undefined) {
            event.clientX = mapX(inputEvent);
            event.clientY = mapY(inputEvent);
        }
        if (event.deltaY !== undefined && event.deltaMode !== undefined) {
            const doc = window.document;
            let deltaValue = event.deltaY;
            let deltaMode = event.deltaMode; // 0=pixel, 1=line, 2=page

            let pixelsPerLine = PIXELS_PER_LINE;
            if (!pixelsPerLine) {
                if (!doc || !doc.body) {
                    pixelsPerLine = 16; // fallback when no DOM
                } else {
                    const el = doc.createElement("span");
                    el.style.cssText =
                        "position:absolute;visibility:hidden;font-size:16px;line-height:1.2;margin:0;padding:0;border:0;";
                    el.textContent = "X";
                    doc.body.appendChild(el);
                    const cs = window.getComputedStyle ? window.getComputedStyle(el) : null;
                    const lh =
                        cs && cs.lineHeight && cs.lineHeight.endsWith("px")
                            ? parseFloat(cs.lineHeight)
                            : el.offsetHeight || 16;
                    doc.body.removeChild(el);
                    pixelsPerLine = lh || 16;
                }
                PIXELS_PER_LINE = pixelsPerLine;
            }

            if (deltaMode === 0) {
                event.deltaY = deltaValue; // pixels
            } else if (deltaMode === 1) {
                event.deltaY = deltaValue * pixelsPerLine; // lines -> pixels
            } else {
                // pages -> pixels
                const viewportHeight =
                    doc && doc.documentElement
                        ? Math.max(doc.documentElement.clientHeight, window.innerHeight || 0)
                        : 800;
                const estimatedLinesPerPage = Math.max(1, Math.floor(viewportHeight / pixelsPerLine));
                event.deltaY = deltaValue * pixelsPerLine * estimatedLinesPerPage;
            }
        }
        return event;
    };

    window.document.addEventListener(
        "mousemove",
        event => {
            event = prepareEvent(event);
            Binds.fireEvent("mousemove", event);
        },
        false
    );

    window.document.addEventListener(
        "wheel",
        event => {
            event = prepareEvent(event);
            Binds.fireEvent("wheel", event);
        },
        false
    );

    // Cancel the browser menu on the game surface, without swallowing button events.
    canvas.addEventListener("contextmenu", event => event.preventDefault());

    window.document.addEventListener(
        "mousedown",
        event => {
            event = prepareEvent(event);
            Binds.fireEvent("mousedown", event);
        },
        false
    );

    window.document.addEventListener(
        "mouseup",
        event => {
            event = prepareEvent(event);
            Binds.fireEvent("mouseup", event);
        },
        false
    );

    canvas.addEventListener(
        "touchstart",
        event => {
            if (event.cancelable) event.preventDefault();
            event = prepareEvent(event);
            Binds.fireEvent("touchstart", event);
        },
        { capture: true, passive: false }
    );

    canvas.addEventListener(
        "touchmove",
        event => {
            if (event.cancelable) event.preventDefault();
            event = prepareEvent(event);
            Binds.fireEvent("touchmove", event);
        },
        { capture: true, passive: false }
    );

    canvas.addEventListener(
        "touchcancel",
        event => {
            if (event.cancelable) event.preventDefault();
            event = prepareEvent(event);
            Binds.fireEvent("touchcancel", event);
        },
        { capture: true, passive: false }
    );

    canvas.addEventListener(
        "touchend",
        event => {
            if (event.cancelable) event.preventDefault();
            event = prepareEvent(event);
            Binds.fireEvent("touchend", event);
        },
        { capture: true, passive: false }
    );

    window.document.addEventListener(
        "keydown",
        event => {
            if (event.target && event.target.id === SOFT_KEYBOARD_ID) return;
            // Tab is a regular game key.  Without cancelling the browser default,
            // Chrome and Firefox move DOM focus in addition to dispatching KEY_TAB
            // to the engine, which makes the in-game action unreliable.
            if (event.key === "Tab" && event.cancelable) event.preventDefault();
            event = prepareEvent(event);
            Binds.fireEvent("keydown", event);
        },
        false
    );

    window.document.addEventListener(
        "keyup",
        event => {
            if (event.target && event.target.id === SOFT_KEYBOARD_ID) return;
            event = prepareEvent(event);
            Binds.fireEvent("keyup", event);
        },
        false
    );

    window.document.addEventListener(
        "keypress",
        event => {
            if (event.target && event.target.id === SOFT_KEYBOARD_ID) return;
            event = prepareEvent(event);
            Binds.fireEvent("keypress", event);
        },
        false
    );

    window.document.addEventListener(
        "pointerlockchange",
        event => {
            event = prepareEvent(event);
            Binds.fireEvent("pointerlockchange", event);
        },
        false
    );

    window.document.addEventListener(
        "fullscreenchange",
        event => {
            event = prepareEvent(event);
            Binds.fireEvent("fullscreenchange", event);
        },
        false
    );

    const resetInput = () => Binds.fireEvent("inputreset", { type: "inputreset" });
    window.addEventListener("blur", resetInput, false);
    window.document.addEventListener(
        "visibilitychange",
        () => {
            if (window.document.hidden) resetInput();
        },
        false
    );
}

export default { bind, bindListeners, layoutCanvas };
