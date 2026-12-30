# jMonkeyEngine Web Image Gradle plugin

1. Apply `org.jmonkeyengine.webimage`
2. Add `jme3-webgl2` to the browser module alongside your game code.
3. Configure the browser module in `build.gradle`.

```groovy
plugins {
    id 'org.jmonkeyengine.webimage' version "$jmeVersion"
}

repositories {
    mavenCentral()
}

dependencies {
    implementation "org.jmonkeyengine:jme3-webgl2:$jmeVersion"
}

jmeWebImage {
    mainClass = 'example.Game'
    title = 'Example Game'
    // logo = file('art/icon.png')
    // showEngineLogo = false
    // debug = true
    // packaging = 'parts'
}
```

4. Debug with `./gradlew webImage`
5. Build with: `./gradlew buildWebBundle`

Other supported tasks:

| Task | Output | Description | Options |
| --- | --- | --- | --- |
| `webImage` | - | Build and debug with a local web server | Change packaging task with `-PwebPackaging` |
| `buildWebApp` | `build/web-zip` | Build deployable webapp with resources bundles in a zip file | - |
| `buildWebBundle` | `build/web-parts` | Build deployable webapp with resources bundled as multiple `.bin` fragments. Best for some web deployments | Change fragment size with `-PwebPartBytes` |
| `buildUnpackedWebApp` | `build/web` | Build webapp with unpacked resources and gzip-compressed Wasm | - |

Serve the export over HTTPS or on localhost to enable the service worker.
It caches the launcher, Wasm and assets under the application path. Once preload
finishes, cached resources can be used offline while the browser retains them.
Skipping preload leaves uncached files to load on demand. When service workers
are unavailable the launcher reads the same export directly.


## Reflection

Web Image applies `org.jmonkeyengine.nativeimage` automatically and reuses
existing reflection metadata. Annotate classes with `@PreserveReflection` or
register them in `build.gradle`.

```groovy
jmeNativeImage {
    targetType 'example.CustomAssetLoader'
    targetAnnotation 'example.ReflectiveEntryPoint'
}
```

For browser-only registrations, use
```groovy
jmeWebImage { reflectionClasses.add('example.Menu') }
```

See the [Native Image plugin](../jme3-nativeimage-plugin/README.md#reflection-metadata)
for more options.
