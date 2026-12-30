// One database per deployment directory, independent of the asset cache and build number.
export async function openFileStore() {
    const directory = new URL("./", document.baseURI).pathname;
    const db = await new Promise((resolve, reject) => {
        const request = indexedDB.open("jme-files:" + directory, 1);
        request.onupgradeneeded = () => request.result.createObjectStore("files", { keyPath: "path" });
        request.onsuccess = () => resolve(request.result);
        request.onerror = () => reject(request.error);
    });
    db.onversionchange = () => db.close();

    function transaction(mode, action) {
        return new Promise((resolve, reject) => {
            const tx = db.transaction("files", mode);
            tx.onabort = () => reject(tx.error || new Error("File transaction aborted"));
            try {
                const request = action(tx.objectStore("files"));
                // Requests may succeed even if committing the transaction later fails.
                tx.oncomplete = () => resolve(request?.result);
            } catch (error) {
                tx.abort();
                reject(error);
            }
        });
    }

    return {
        load() {
            return transaction("readonly", files => files.getAll());
        },
        commit(changes, deleted) {
            return transaction("readwrite", files => {
                for (const path of deleted) files.delete(path);
                for (const entry of changes) files.put(entry);
            });
        }
    };
}
