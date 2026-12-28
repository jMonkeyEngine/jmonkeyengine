const back = document.querySelector("#back");
const loading = document.querySelector("#loading");
const search = document.querySelector("input");
const list = document.querySelector("#examples");

function showMenu(examples) {
    for (const name of examples) {
        const link = document.createElement("a");
        link.href = "?example=" + encodeURIComponent(name);
        link.textContent = name.split(".").pop();
        link.title = name;
        const caption = document.createElement("small");
        caption.textContent = name.split(".").slice(1, -1).join(" / ");
        link.append(caption);
        list.append(link);
    }
    function filter() {
        const query = search.value.trim().toLowerCase();
        for (const link of list.children) {
            link.hidden = !(link.title + " " + link.textContent).toLowerCase().includes(query);
        }
        document.querySelector("#empty").hidden = !!list.querySelector("a:not([hidden])");
    }
    search.addEventListener("input", filter);
    window.addEventListener("pageshow", filter);
    filter();
    loading.hidden = true;
    document.querySelector("main").hidden = false;
}

async function start() {
    const response = await fetch("./examples.txt");
    if (!response.ok) throw new Error("Cannot load examples");
    const examples = (await response.text()).trim().split(/\r?\n/);
    const name = new URLSearchParams(location.search).get("example");
    if (!name) return showMenu(examples);

    // Each example gets a fresh application, WebGL context and input listeners.
    back.hidden = false;
    window.addEventListener(
        "keydown",
        event => {
            if (event.key === "Escape") {
                event.stopImmediatePropagation();
                location.replace(back.href);
            }
        },
        true
    );
    if (!examples.includes(name)) throw new Error("Unknown example " + name);

    const title = name.split(".").pop();
    document.title = title + " · jMonkeyEngine";
    document.querySelector("canvas").setAttribute("aria-label", title);
    loading.textContent = "Starting " + title + "…";
    const [{ default: launch }, { indexAssets, loadRuntime }, { default: binds }] = await Promise.all([
        import("./launcher.js"),
        import("./runtime.js"),
        import("./com/jme3/web/WebBindsHub.js"),
    ]);
    // Some regression examples call stop() during initialization. Reload the chooser
    // instead of running the same test indefinitely. Later restarts keep their URL.
    let started = false;
    binds.addEventListener("ping", () => { started = true; });
    binds.addEventListener("reloadPage", () => {
        if (!started) history.replaceState(null, "", back.href);
    });
    await indexAssets();
    const runtime = await loadRuntime();
    loading.hidden = true;
    await launch({ args: [name] }, runtime);
}

start().catch(error => {
    const failure = document.querySelector("#failure");
    failure.textContent = error.message;
    failure.hidden = false;
    console.error(error);
});
