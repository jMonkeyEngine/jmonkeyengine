package com.jme3.app;

import com.jme3.asset.AssetKey;
import com.jme3.asset.AssetManager;
import com.jme3.font.BitmapFont;
import com.jme3.font.BitmapText;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.scene.Scene;
import com.jme3.window.App;
import com.jme3.window.AppRunner;

import java.util.concurrent.CompletableFuture;

public class FrameRateAppState implements App {

    private BitmapText text;
    private final CompletableFuture<Void> load;

    public FrameRateAppState(MemoryAllocator allocator, AssetManager assetManager, Scene guiScene) {
         load = assetManager.loadImmutableAsync(new AssetKey<BitmapFont>("Interface/Fonts/Console.j3o"))
                .thenAccept(f -> createText(allocator, guiScene, f));
    }

    private void createText(MemoryAllocator allocator, Scene guiScene, BitmapFont font) {
        text = guiScene.createNode(new BitmapText(font, allocator));
        text.getNode().makeRoot();
        text.getNode().setTranslation(50f, 50f, 0f);
    }

    @Override
    public void initialize(AppRunner runner) {

    }

    @Override
    public void update(AppRunner runner) {
        if (load.isDone()) {
            text.setText(runner.getTimer().getFrameRate() + " FPS");
        }
    }

    @Override
    public void requestClose(AppRunner runner) {}

    @Override
    public void destroy(AppRunner runner) {
        load.join();
        text.getNode().destroyTree();
    }

    @Override
    public void handleAppError(AppRunner runner, Thread thread, Throwable error) {}

}
