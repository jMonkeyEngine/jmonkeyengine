package org.jmonkeyengine.gradle.webimage

import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.testfixtures.ProjectBuilder
import org.jmonkeyengine.gradle.nativeimage.JmeNativeImageExtension
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.teavm.gradle.api.OptimizationLevel
import org.teavm.gradle.api.TeaVMWasmGCConfiguration

import static org.junit.jupiter.api.Assertions.assertThrows

class JmeWebImagePluginTest {
    @Test
    void configuresTheWasmBuildWithOnePlugin() {
        Project game = ProjectBuilder.builder().withName('sample-game').build()
        game.pluginManager.apply('org.jmonkeyengine.webimage')
        game.jmeWebImage.mainClass.set('game.Main')

        assert game.plugins.hasPlugin('org.jmonkeyengine.nativeimage')
        assert game.plugins.hasPlugin('org.ngengine.mokavm')
        assert game.jmeWebImage.title.get() == 'sample-game'
        assert game.jmeWebImage.arguments.get().empty
        assert game.jmeWebImage.showEngineLogo.get()
        assert game.tasks.prepareWebImage.mainClass.get() == 'game.Main'
        assert game.tasks.names.containsAll(['webImage', 'buildUnpackedWebApp', 'buildWebApp',
                'buildWebBundle', 'generateWasmGC', 'copyWasmGCRuntime'])

        TeaVMWasmGCConfiguration wasm = game.teavm.wasmGC
        assert wasm.targetFileName.get() == 'webapp.wasm'
        assert wasm.mainClass.get() == 'JmeBrowserMain'
        assert wasm.optimization.get() == OptimizationLevel.BALANCED
        assert wasm.obfuscated.get()
        game.jmeWebImage.debug.set(true)
        assert !wasm.obfuscated.get()
        assert wasm.debugInformation.get()
        assert wasm.optimization.get() == OptimizationLevel.NONE
    }

    @Test
    void buildsTheSplitBundleByDefault() {
        Project game = ProjectBuilder.builder().build()
        game.pluginManager.apply('org.jmonkeyengine.webimage')

        Task image = game.tasks.webImage
        assert game.jmeWebImage.packaging.get() == 'parts'
        assert image.taskDependencies.getDependencies(image)*.name == ['buildWebBundle']
        assert game.jmeWebImage.outputDirectory.get().asFile == game.file('build/web-parts')
    }

    @Test
    void selectsOneDistributionWithoutCopyingIt() {
        Map<String, List<String>> variants = [
                files: ['buildUnpackedWebApp', 'web'],
                bundle: ['buildWebApp', 'web-zip'],
                parts: ['buildWebBundle', 'web-parts']
        ]
        variants.each { String mode, List<String> expected ->
            Project game = ProjectBuilder.builder().build()
            game.pluginManager.apply('org.jmonkeyengine.webimage')
            game.jmeWebImage.packaging.set(mode)
            Task image = game.tasks.webImage
            assert image.taskDependencies.getDependencies(image)*.name == [expected[0]]
            assert game.jmeWebImage.outputDirectory.get().asFile == game.file('build/' + expected[1])
            assert game.tasks.names.disjoint(['web', 'webBundle', 'buildLooseWebApp', 'buildBundledWebApp'])
        }
    }

    @Test
    void rejectsUnknownPackaging() {
        Project game = ProjectBuilder.builder().build()
        game.pluginManager.apply('org.jmonkeyengine.webimage')
        game.jmeWebImage.packaging.set('invalid')
        RuntimeException failure = assertThrows(RuntimeException) { game.jmeWebImage.outputDirectory.get() }
        Throwable reason = failure.cause ?: failure
        assert reason instanceof GradleException
        assert reason.message.contains('Expected files, bundle or parts. Got invalid')
    }

    @Test
    void stagesOnlyTheCompilerExtensionAlongsideTheLauncher(@TempDir File projectDir) {
        Project game = ProjectBuilder.builder().withProjectDir(projectDir).build()
        game.pluginManager.apply('org.jmonkeyengine.webimage')
        game.jmeWebImage.mainClass.set('game.Main')
        File resources = game.file('resources')
        File config = new File(resources, 'com/jme3/asset')
        config.mkdirs()
        ['General.cfg', 'Web.cfg'].each { String name -> new File(config, name).createNewFile() }

        PrepareWebImage prepare = game.tasks.prepareWebImage
        prepare.runtime.setFrom(resources)
        prepare.prepare()

        File output = prepare.output.get().asFile
        assert output.list().findAll { String name -> name.endsWith('.jar') } == ['web-compiler.jar']
        assert new File(output, 'app/index.html').isFile()
    }

    @Test
    void retainsExistingNativeMetadataAndTheApplicationEntryPoint() {
        Project game = ProjectBuilder.builder().build()
        game.pluginManager.apply('application')
        game.pluginManager.apply('org.jmonkeyengine.nativeimage')
        game.pluginManager.apply('org.ngengine.mokavm')
        JmeNativeImageExtension existing = game.jmeNativeImage
        existing.targetType('game.Preserved')
        game.application.mainClass.set('game.Main')

        game.pluginManager.apply('org.jmonkeyengine.webimage')
        assert game.jmeNativeImage.is(existing)
        assert existing.additionalTargetTypes.get() == ['game.Preserved']
        assert game.jmeWebImage.mainClass.get() == 'game.Main'
    }
}
