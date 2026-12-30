/*
 * Copyright (c) 2026 jMonkeyEngine
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are
 * met:
 *
 * * Redistributions of source code must retain the above copyright
 *   notice, this list of conditions and the following disclaimer.
 *
 * * Redistributions in binary form must reproduce the above copyright
 *   notice, this list of conditions and the following disclaimer in the
 *   documentation and/or other materials provided with the distribution.
 *
 * * Neither the name of 'jMonkeyEngine' nor the names of its contributors
 *   may be used to endorse or promote products derived from this software
 *   without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
 * "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT
 * LIMITED TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A
 * PARTICULAR PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER
 * OR CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 * EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 * LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING
 * NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package org.jmonkeyengine.screenshottests.scenarios.post;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.light.DirectionalLight;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.post.FilterPostProcessor;
import com.jme3.post.filters.TranslucentBucketFilter;
import com.jme3.renderer.Camera;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.shape.Box;
import com.jme3.shadow.DirectionalLightShadowRenderer;
import org.jmonkeyengine.screenshottests.testframework.Scenario;
import org.jmonkeyengine.screenshottests.testframework.ScreenshotTest;
import org.jmonkeyengine.screenshottests.testframework.TestResolution;

/**
 * Compares equivalent render passes at emulated display scales. The markers cast
 * shadows but never receive them, so a shadow pass must leave the image unchanged.
 */
public final class ScenarioHiDpi extends BaseAppState {

    private final Bucket bucket;
    private final boolean filtered;
    private FilterPostProcessor processor;

    private ScenarioHiDpi(Bucket bucket, boolean filtered) {
        this.bucket = bucket;
        this.filtered = filtered;
    }

    public static ScreenshotTest testShadowMap() {
        return new ScreenshotTest(
                new Scenario("Direct", new ScenarioHiDpi(Bucket.Opaque, false)),
                new Scenario("ShadowMap", shadowPass(), new ScenarioHiDpi(Bucket.Opaque, false)))
                .setTestResolution(new TestResolution(240, 180))
                .setDisplayScaleMode(3f)
                .setFramesToTakeScreenshotsOn(2);
    }

    public static ScreenshotTest testTranslucentBucket() {
        // With opaque markers, moving the draw into the filter must preserve every pixel.
        return new ScreenshotTest(
                new Scenario("Opaque", new ScenarioHiDpi(Bucket.Opaque, true)),
                new Scenario("Translucent", new ScenarioHiDpi(Bucket.Translucent, true)))
                .setTestResolution(new TestResolution(320, 240))
                .setDisplayScaleMode(1.5f)
                .setFramesToTakeScreenshotsOn(2);
    }

    static BaseAppState shadowPass() {
        return new BaseAppState() {
            private DirectionalLightShadowRenderer shadows;

            @Override
            protected void initialize(Application app) {
                shadows = new DirectionalLightShadowRenderer(app.getAssetManager(), 128, 1);
                shadows.setLight(new DirectionalLight(new Vector3f(-1, -2, -3).normalizeLocal()));
                app.getViewPort().addProcessor(shadows);
            }

            @Override
            protected void cleanup(Application app) {
                app.getViewPort().removeProcessor(shadows);
            }

            @Override
            protected void onEnable() {
            }

            @Override
            protected void onDisable() {
            }
        };
    }

    @Override
    protected void initialize(Application application) {
        SimpleApplication app = (SimpleApplication) application;
        Camera camera = app.getCamera();
        camera.setFrustumPerspective(45f, 4f / 3f, 1f, 20f);
        camera.setLocation(new Vector3f(0f, 0f, 8f));
        camera.lookAt(Vector3f.ZERO, Vector3f.UNIT_Y);

        // A viewport reset to the logical size displaces the markers towards the lower left.
        addMarker(app, -3f, -2f, ColorRGBA.Red);
        addMarker(app, 3f, -2f, ColorRGBA.Green);
        addMarker(app, -3f, 2f, ColorRGBA.Blue);
        addMarker(app, 3f, 2f, ColorRGBA.Yellow);

        if (filtered) {
            processor = new FilterPostProcessor(app.getAssetManager());
            processor.addFilter(new TranslucentBucketFilter());
            app.getViewPort().addProcessor(processor);
        }
    }

    private void addMarker(SimpleApplication app, float x, float y, ColorRGBA color) {
        Material material = new Material(app.getAssetManager(), "Common/MatDefs/Misc/Unshaded.j3md");
        material.setColor("Color", color);
        Geometry marker = new Geometry("marker", new Box(0.5f, 0.5f, 0.5f));
        marker.setMaterial(material);
        marker.setLocalTranslation(x, y, 0f);
        marker.setQueueBucket(bucket);
        marker.setShadowMode(ShadowMode.Cast);
        app.getRootNode().attachChild(marker);
    }

    @Override
    protected void cleanup(Application app) {
        if (processor != null) {
            app.getViewPort().removeProcessor(processor);
        }
    }

    @Override
    protected void onEnable() {
    }

    @Override
    protected void onDisable() {
    }
}
