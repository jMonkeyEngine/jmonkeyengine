package org.jmonkeyengine.gradle.webimage

import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.artifacts.Configuration
import org.gradle.api.artifacts.ConfigurationContainer
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.Directory
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.DuplicatesStrategy
import org.gradle.api.file.FileTree
import org.gradle.api.file.RegularFile
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.Sync
import org.gradle.api.tasks.TaskProvider
import org.teavm.gradle.api.OptimizationLevel
import org.teavm.gradle.api.TeaVMWasmGCConfiguration
import org.teavm.gradle.api.WasmDebugInfoLocation
import org.teavm.gradle.tasks.CopyWasmGCRuntimeTask
import org.teavm.gradle.tasks.GenerateWasmGCTask

/**
 * Configures compilation, the launcher and the selected browser distribution.
 */
abstract class WebImageExtension {
    abstract Property<String> getMainClass()
    abstract Property<String> getTitle()
    abstract RegularFileProperty getLogo()
    abstract Property<Boolean> getShowEngineLogo()
    abstract Property<String> getPackaging()
    abstract DirectoryProperty getOutputDirectory()
    abstract Property<Integer> getPartBytes()
    abstract ListProperty<String> getLooseFiles()
    abstract ListProperty<String> getExcludeAssets()
    abstract ListProperty<String> getPreloadIgnore()
    abstract Property<String> getBuildNumber()
    abstract Property<Boolean> getDebug()
    abstract ListProperty<String> getArguments()
    abstract ListProperty<String> getReflectionClasses()
    abstract ConfigurableFileCollection getAssets()
    abstract RegularFileProperty getClassLibrary()
}

/**
 * Registers the Web Image build and its three distribution formats.
 */
class JmeWebImagePlugin implements Plugin<Project> {
    @Override
    void apply(Project project) {
        project.pluginManager.apply('java')
        // PluginManager.apply is idempotent and preserves an existing jmeNativeImage configuration.
        project.pluginManager.apply('org.jmonkeyengine.nativeimage')
        project.pluginManager.apply('org.ngengine.mokavm')
        // MokaVM's compiler class library targets Java 17. Keep it off the game's
        // Java 11 compile classpath while retaining it on the Wasm compiler path.
        ConfigurationContainer configs = project.configurations
        configs.compileOnly.setExtendsFrom(configs.compileOnly.extendsFrom - [configs.teavm])
        WebImageExtension ext = project.extensions.create('jmeWebImage', WebImageExtension)
        ext.title.convention(project.name)
        ext.classLibrary.convention(project.layout.file(project.providers.gradleProperty('mokaClasslib')
                .map { String path -> project.file(path) }))
        ext.showEngineLogo.convention(project.providers.gradleProperty('showEngineLogo')
                .map { String value -> value.toBoolean() }.orElse(true))
        ext.packaging.convention(project.providers.gradleProperty('webPackaging').orElse('parts'))
        ext.partBytes.convention(project.providers.gradleProperty('webPartBytes')
                .map { String value -> value.toInteger() }.orElse(1024 * 1024))
        ext.looseFiles.convention(['icons/', 'launcher/'])
        ext.excludeAssets.convention([])
        ext.preloadIgnore.convention([])
        ext.buildNumber.convention(project.providers.gradleProperty('webBuildNumber').orElse(''))
        ext.debug.convention(false)
        ext.arguments.convention([])
        ext.reflectionClasses.convention([])
        project.pluginManager.withPlugin('application') {
            ext.mainClass.convention(project.application.mainClass)
        }
        Provider<Directory> working = project.layout.buildDirectory.dir('webImage')
        Provider<Directory> prepared = working.map { Directory dir -> dir.dir('prepared') }
        TaskProvider<PrepareWebImage> prepare = project.tasks.register('prepareWebImage', PrepareWebImage) {
            runtime.from(project.sourceSets.main.runtimeClasspath)
            mainClass.set(ext.mainClass)
            reflectionClasses.set(ext.reflectionClasses)
            output.set(prepared)
        }
        project.sourceSets.teavm.java.srcDir(prepared.map { Directory dir -> dir.dir('java') })
        project.tasks.named('compileTeavmJava') { dependsOn prepare }
        Provider<Directory> web = prepared.map { Directory dir -> dir.dir('app') }
        Provider<Directory> wasm = working.map { Directory dir -> dir.dir('wasm') }
        Provider<Directory> runtimeJs = working.map { Directory dir -> dir.dir('runtime') }
        Configuration compiler = project.configurations.create('webCompiler') {
            canBeConsumed = false
        }
        project.dependencies.add(compiler.name, 'com.google.code.gson:gson:2.15.0')
        Provider<String> roots = project.providers.fileContents(
                prepared.map { Directory dir -> dir.file('roots') }).asText
        TeaVMWasmGCConfiguration target = project.teavm.wasmGC
        target.mainClass.set('JmeBrowserMain')
        target.outputDir.set(working)
        target.relativePathInOutputDir.set('wasm')
        target.targetFileName.set('webapp.wasm')
        target.copyRuntime.set(true)
        target.modularRuntime.set(false)
        target.sharedBuffer.set(false)
        // Browser event overlays do not have global JavaScript constructors.
        target.strict.set(false)
        target.debugInformation.set(ext.debug)
        target.debugInfoLocation.set(WasmDebugInfoLocation.EMBEDDED)
        target.obfuscated.set(ext.debug.map { Boolean debug -> !debug })
        target.optimization.set(ext.debug.map { Boolean debug ->
            debug ? OptimizationLevel.NONE : OptimizationLevel.BALANCED
        })
        target.outOfProcess.set(true)
        target.processMemory.set(2048)
        target.preservedClasses.addAll(roots.map { String text -> text.readLines() })

        TaskProvider<GenerateWasmGCTask> generate = project.tasks.named(
                'generateWasmGC', GenerateWasmGCTask) {
            dependsOn prepare
            // MokaVM supplies its class library on the TeaVM runtime classpath.
            // Only an explicit local override takes precedence over that release.
            Provider<List<File>> overrideJar = ext.classLibrary
                    .map { RegularFile jar -> [jar.asFile] }.orElse([])
            classpath.setFrom(overrideJar, prepared.map { Directory dir -> dir.file('web-compiler.jar') },
                    prepared.map { Directory dir -> dir.dir('reflection') }, compiler,
                    project.sourceSets.teavm.runtimeClasspath)
            // We don't emit source maps or need to download sources for every game dependency.
            sourceFiles.setFrom([])
        }
        TaskProvider<CopyWasmGCRuntimeTask> copyRuntime = project.tasks.named(
                'copyWasmGCRuntime', CopyWasmGCRuntimeTask) {
            outputFile.set(runtimeJs.map { Directory dir -> dir.file('webapp.wasm-runtime.js') })
            deobfuscatorOutputFile.set(runtimeJs.map { Directory dir ->
                dir.file('webapp.wasm-deobfuscator.wasm')
            })
        }
        TaskProvider<Task> compile = project.tasks.register('compileWebImage') {
            group = 'build'
            description = 'Compile the browser bootstrap and game with MokaVM Wasm GC.'
            dependsOn generate, copyRuntime
        }
        Provider<Directory> filesDir = working.map { Directory dir -> dir.dir('files') }
        Provider<Directory> zipDir = project.layout.buildDirectory.dir('web-zip')
        TaskProvider<Sync> files = project.tasks.register('stageWebApp', Sync) {
            description = 'Collect the launcher, Wasm and indexed resources for the web exports.'
            dependsOn compile
            into filesDir
            includeEmptyDirs = false
            duplicatesStrategy = DuplicatesStrategy.EXCLUDE
            // Explicit game assets take precedence over resources from the classpath.
            ConfigurableFileCollection resources = project.files(ext.assets,
                    web.map { Directory dir -> dir.dir('assets') })
            dependsOn ext.assets
            from(ext.excludeAssets.map { List<String> patterns ->
                resources.asFileTree.matching {
                    exclude patterns
                    exclude '**/*.psd', '**/*.psb', '**/*.cpp', '**/*.o', '**/*.c', '**/*.h', '**/*.js.map',
                            '**/*.tiled-project', '**/*.tiled-session', '**/*.kotlin_builtins'
                }
            }) { into 'assets' }
            from(web) { exclude 'assets/**' }
            from(wasm) { include 'webapp.wasm' }
            from(runtimeJs) { include 'webapp.wasm-runtime.js' }
            from(ext.debug.map { Boolean debug ->
                debug ? [runtimeJs.get().file('webapp.wasm-deobfuscator.wasm')] : []
            })
            inputs.property('excludeAssets', ext.excludeAssets)
            inputs.property('preloadIgnore', ext.preloadIgnore)
            inputs.property('title', ext.title)
            inputs.property('showEngineLogo', ext.showEngineLogo)
            inputs.property('arguments', ext.arguments)
            inputs.property('buildNumber', ext.buildNumber)
            from(ext.logo.map { RegularFile logo -> [logo] }.orElse([])) {
                rename { String name -> "game-logo." + name.tokenize('.').last() }
            }
            doLast {
                Map<String, Object> index = WebAssets.inventory(destinationDir.toPath())
                index.preloadIgnore = matchingAssets(project, destinationDir, 'preload-ignore.txt',
                        ext.preloadIgnore.get())
                saveIndex(destinationDir, index)
                Map<String, Object> config = [title: ext.title.get(), args: ext.arguments.get(),
                        showEngineLogo: ext.showEngineLogo.get(),
                        logo: ext.logo.present
                                ? 'game-logo.' + ext.logo.get().asFile.name.tokenize('.').last()
                                : 'jme-icon.png']
                File game = new File(destinationDir, 'game.json')
                game.setText(JsonOutput.toJson(config), 'UTF-8')
                List<String> launcher = []
                String id = WebAssets.buildId(destinationDir.toPath(), launcher)
                index.launcher = launcher
                index.buildId = id
                saveIndex(destinationDir, index)
                config.webBuild = ext.buildNumber.get() ? ext.buildNumber.get() + ' · ' + id : id
                game.setText(JsonOutput.toJson(config), 'UTF-8')
            }
        }
        TaskProvider<Sync> unpacked = project.tasks.register('buildUnpackedWebApp', Sync) {
            group = 'distribution'
            description = 'Export individual files with a gzip-compressed Wasm module.'
            from(files) { exclude 'webapp.wasm' }
            into project.layout.buildDirectory.dir('web')
            doLast {
                WebAssets.gzip(filesDir.get().file('webapp.wasm').asFile.toPath(), destinationDir.toPath())
                Map<String, Object> index = readIndex(destinationDir)
                index.wasmCompression = 'gzip'
                saveIndex(destinationDir, index)
            }
        }
        TaskProvider<Sync> zip = project.tasks.register('buildWebApp', Sync) {
            group = 'distribution'
            description = 'Export one indexed ZIP with external launcher files.'
            from(files) { exclude 'assets/**', 'webapp.wasm' }
            inputs.property('looseFiles', ext.looseFiles)
            into zipDir
            doLast {
                File source = filesDir.get().asFile
                Map<String, Object> index = readIndex(destinationDir)
                Set<String> external = matchingAssets(project, source, 'bundle-ignore.txt',
                        ext.looseFiles.get())
                WebAssets.bundle(source.toPath(), destinationDir.toPath(), index, index.entries, external)
                saveIndex(destinationDir, index)
            }
        }
        TaskProvider<Sync> parts = project.tasks.register('buildWebBundle', Sync) {
            group = 'distribution'
            description = 'Split the same ZIP into numbered parts for static hosting.'
            from(zip) { exclude 'bundle.zip' }
            inputs.property('partBytes', ext.partBytes)
            into project.layout.buildDirectory.dir('web-parts')
            doLast {
                Map<String, Object> index = readIndex(destinationDir)
                WebAssets.split(zipDir.get().file('bundle.zip').asFile.toPath(), destinationDir.toPath(),
                        index, ext.partBytes.get())
                saveIndex(destinationDir, index)
            }
        }

        Map<String, TaskProvider<Sync>> variants = [files: unpacked, bundle: zip, parts: parts]
        Provider<Sync> selected = ext.packaging.flatMap { String name ->
            if (!variants.containsKey(name)) {
                throw new GradleException("Expected files, bundle or parts. Got $name")
            }
            variants[name]
        }
        ext.outputDirectory.set(project.layout.dir(selected.map { Sync task -> task.destinationDir }))
        ext.outputDirectory.disallowChanges()
        project.tasks.register('webImage') {
            group = 'distribution'
            description = 'Build the selected web format. Defaults to a split bundle.'
            dependsOn selected
            doLast {
                logger.lifecycle("Web Image written to ${ext.outputDirectory.get().asFile}")
            }
        }
    }

    private static Set<String> matchingAssets(Project project, File source, String filename,
            List<String> patterns) {
        File root = new File(source, 'assets')
        File ignore = new File(root, filename)
        List<String> rules = patterns.toList()
        if (ignore.isFile()) {
            ignore.eachLine('UTF-8') { String line ->
                String rule = line.trim()
                if (rule && !rule.startsWith('//')) {
                    rules.add(rule)
                }
            }
        }
        if (!rules) {
            return Collections.emptySet()
        }
        FileTree tree = project.fileTree(root) {
            include rules.collect { String rule -> rule.endsWith('/') ? rule + '**' : rule }
        }
        Set<String> matches = new TreeSet<>()
        for (File file : tree.files) {
            matches.add(root.toPath().relativize(file.toPath()).toString().replace('\\', '/'))
        }
        return matches
    }

    private static Map<String, Object> readIndex(File dir) {
        new JsonSlurper().parse(new File(dir, 'assets.json'), 'UTF-8') as Map<String, Object>
    }

    private static void saveIndex(File dir, Map<String, Object> index) {
        new File(dir, 'assets.json').setText(JsonOutput.toJson(index), 'UTF-8')
    }
}
