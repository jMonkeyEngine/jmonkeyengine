// Dispatch browser callbacks locally. Queries return the first listener result.
const listeners = new Map();

function addEventListener(name, listener) {
    if (!listeners.has(name)) listeners.set(name, new Set());
    listeners.get(name).add(listener);
}

function removeEventListener(name, listener) {
    listeners.get(name)?.delete(listener);
}

async function fireEvent(name, ...args) {
    const handlers = listeners.get(name);
    if (!handlers?.size) return null;
    return Promise.race(Array.from(handlers, handler => handler(...args)));
}

function notify(name, ...args) {
    const handlers = listeners.get(name);
    if (!handlers) return;
    for (const handler of handlers) {
        try {
            const result = handler(...args);
            result?.catch?.(error => console.error(name, error));
        } catch (error) {
            console.error(name, error);
        }
    }
}

export default { addEventListener, removeEventListener, fireEvent, notify };
