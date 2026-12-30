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
 * "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED
 * TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR
 * PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR
 * CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 * EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; OR BUSINESS INTERRUPTION)
 * HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT
 * LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY
 * OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH
 * DAMAGE.
 */
package com.jme3.post;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.material.MaterialDef;
import com.jme3.math.Matrix4f;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.Renderer;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Geometry;
import com.jme3.system.NullRenderer;
import com.jme3.texture.FrameBuffer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

class FilterPostProcessorTest {

    @Test
    void processingCameraCopiesSceneStateWithoutMutatingIt() {
        RenderManager renderManager = new RenderManager(new NullRenderer());
        Camera sceneCamera = new Camera(320, 240);
        sceneCamera.setParallelProjection(true);
        sceneCamera.setFrustum(-5f, 40f, -7f, 9f, 6f, -4f);
        sceneCamera.setLocation(new Vector3f(3f, 7f, 11f));
        sceneCamera.setRotation(new Quaternion().fromAngles(0.2f, -0.4f, 0.1f));

        ViewPort viewPort = renderManager.createMainView("main", sceneCamera);
        FilterPostProcessor processor = new FilterPostProcessor(null);
        viewPort.addProcessor(processor);
        renderManager.notifyReshape(320, 240, 640, 480);

        Matrix4f sceneView = sceneCamera.getViewMatrix().clone();
        Matrix4f sceneProjection = sceneCamera.getProjectionMatrix().clone();
        Camera processingCamera = processor.prepareProcessingCamera(320, 240, 0f, 1f, 0f, 1f);

        assertNotSame(sceneCamera, processingCamera);
        assertEquals(sceneCamera.getLocation(), processingCamera.getLocation());
        assertEquals(sceneCamera.getRotation(), processingCamera.getRotation());
        assertEquals(sceneView, processingCamera.getViewMatrix());
        assertEquals(sceneProjection, processingCamera.getProjectionMatrix());
        assertEquals(sceneCamera.getFrustumNear(), processingCamera.getFrustumNear());
        assertEquals(sceneCamera.getFrustumFar(), processingCamera.getFrustumFar());
        assertEquals(sceneCamera.isParallelProjection(), processingCamera.isParallelProjection());
        assertEquals(320, processingCamera.getWidth());
        assertEquals(240, processingCamera.getHeight());
        assertEquals(320, sceneCamera.getWidth());
        assertEquals(240, sceneCamera.getHeight());
        assertEquals(sceneView, sceneCamera.getViewMatrix());
        assertEquals(sceneProjection, sceneCamera.getProjectionMatrix());
    }

    @Test
    void lateCreatedMultiViewFppInheritsPhysicalDefaultFramebufferSize() {
        RenderManager renderManager = new RenderManager(new NullRenderer());
        renderManager.notifyReshape(320, 240, 640, 480);

        Camera sceneCamera = new Camera(320, 240);
        sceneCamera.setViewPort(0.5f, 1f, 0f, 1f);
        ViewPort lateView = renderManager.createMainView("late right", sceneCamera);
        RecordingFilter filter = new RecordingFilter();
        FilterPostProcessor processor = new FilterPostProcessor(null);
        processor.addFilter(filter);

        processor.initialize(renderManager, lateView);

        assertEquals(320, filter.width);
        assertEquals(480, filter.height);
        assertEquals(320, filter.cameraWidthDuringInit);
        assertEquals(240, filter.cameraHeightDuringInit);
        assertEquals(320, sceneCamera.getWidth());
        assertEquals(240, sceneCamera.getHeight());
    }

    @Test
    void multiViewRightHalfAtTwoXDisplayScaleUsesLogicalCameraAndPhysicalFppTarget() {
        RecordingRenderer renderer = new RecordingRenderer();
        RenderManager renderManager = new RenderManager(renderer);
        Camera sceneCamera = new Camera(320, 240);
        sceneCamera.setViewPort(0.5f, 1f, 0f, 1f);

        ViewPort viewPort = renderManager.createMainView("right", sceneCamera);
        RecordingFilter filter = new RecordingFilter();
        FilterPostProcessor processor = new FilterPostProcessor(null);
        processor.addFilter(filter);
        viewPort.addProcessor(processor);

        renderManager.notifyReshape(320, 240, 640, 480);

        Matrix4f sceneProjection = sceneCamera.getProjectionMatrix().clone();
        processor.preFrame(0f);

        Camera renderCamera = viewPort.getCamera();
        assertNotSame(sceneCamera, renderCamera);
        assertEquals(160, renderCamera.getWidth());
        assertEquals(240, renderCamera.getHeight());
        assertEquals(0f, renderCamera.getViewPortLeft());
        assertEquals(1f, renderCamera.getViewPortRight());
        assertEquals(0f, renderCamera.getViewPortBottom());
        assertEquals(1f, renderCamera.getViewPortTop());
        assertEquals(sceneProjection, renderCamera.getProjectionMatrix());

        assertEquals(320, sceneCamera.getWidth());
        assertEquals(240, sceneCamera.getHeight());
        assertEquals(0.5f, sceneCamera.getViewPortLeft());
        assertEquals(1f, sceneCamera.getViewPortRight());
        assertEquals(sceneProjection, sceneCamera.getProjectionMatrix());
        assertEquals(320, filter.width);
        assertEquals(480, filter.height);
        assertEquals(320, viewPort.getRenderTargetWidth());
        assertEquals(480, viewPort.getRenderTargetHeight());

        renderManager.applyViewPort(viewPort);
        assertEquals(0, renderer.viewPortX);
        assertEquals(0, renderer.viewPortY);
        assertEquals(320, renderer.viewPortWidth);
        assertEquals(480, renderer.viewPortHeight);

        // Avoid rendering the test filter's null material, then exercise the
        // normal post-frame restoration used before the translucent bucket.
        filter.setEnabled(false);
        processor.postFrame(null);

        assertSame(sceneCamera, viewPort.getCamera());
        assertEquals(320, renderer.viewPortX);
        assertEquals(0, renderer.viewPortY);
        assertEquals(320, renderer.viewPortWidth);
        assertEquals(480, renderer.viewPortHeight);
        assertEquals(320, sceneCamera.getWidth());
        assertEquals(240, sceneCamera.getHeight());
        assertEquals(0.5f, sceneCamera.getViewPortLeft());
        assertEquals(1f, sceneCamera.getViewPortRight());
        assertEquals(sceneProjection, sceneCamera.getProjectionMatrix());
    }

    @Test
    void windowResizeDuringSplitPassUpdatesTheSceneCamera() {
        RenderManager manager = outputRenderManager();
        Camera camera = new Camera(320, 240);
        camera.setViewPort(0.5f, 1f, 0f, 1f);
        ViewPort view = manager.createMainView("right", camera);
        final FilterPostProcessor processor = beginFilteredFrame(manager, view);

        // The new window happens to be the size of the old half-view.
        manager.notifyReshape(160, 240, 480, 720);

        assertEquals(80, view.getCamera().getWidth());
        assertEquals(240, view.getCamera().getHeight());
        assertEquals(240, view.getRenderTargetWidth());
        assertEquals(720, view.getRenderTargetHeight());
        processor.postFrame(null);
        assertSame(camera, view.getCamera());
        assertEquals(160, camera.getWidth());
        assertEquals(240, camera.getHeight());
        assertEquals(0.5f, camera.getViewPortLeft());
        processor.cleanup();
    }

    @Test
    void reshapingOnlyTheFilterPreservesTheLogicalWindowSize() {
        RenderManager manager = outputRenderManager();
        Camera camera = new Camera(320, 240);
        camera.setViewPort(0.5f, 1f, 0f, 1f);
        ViewPort view = manager.createMainView("right", camera);
        final FilterPostProcessor processor = beginFilteredFrame(manager, view);

        processor.reshape(view, 960, 720);

        assertEquals(160, view.getCamera().getWidth());
        assertEquals(480, view.getRenderTargetWidth());
        processor.postFrame(null);
        assertSame(camera, view.getCamera());
        assertEquals(320, camera.getWidth());
        processor.cleanup();
    }

    @Test
    void displayResizeDoesNotCropTheOffscreenBufferTwice() {
        RenderManager manager = outputRenderManager();
        Camera camera = new Camera(320, 240);
        camera.setViewPort(0.5f, 1f, 0f, 1f);
        ViewPort view = manager.createMainView("right", camera);
        FrameBuffer output = new FrameBuffer(641, 480, 1);
        view.setOutputFrameBuffer(output);
        final FilterPostProcessor processor = beginFilteredFrame(manager, view);

        manager.notifyReshape(400, 300, 1200, 900);

        assertEquals(321, view.getRenderTargetWidth());
        assertEquals(480, view.getRenderTargetHeight());
        assertEquals(160, view.getCamera().getWidth());
        processor.postFrame(null);
        assertSame(output, view.getOutputFrameBuffer());
        assertSame(camera, view.getCamera());
        assertEquals(320, camera.getWidth());
        processor.cleanup();
    }

    @Test
    void fullViewAtDisplayScaleUsesPhysicalFppTargetAndLogicalCamera() {
        RecordingRenderer renderer = new RecordingRenderer();
        RenderManager renderManager = new RenderManager(renderer);
        Camera camera = new Camera(320, 240);
        ViewPort viewPort = renderManager.createMainView("main", camera);
        renderManager.notifyReshape(320, 240, 640, 480);

        RecordingFilter filter = new RecordingFilter();
        FilterPostProcessor processor = new FilterPostProcessor(null);
        processor.addFilter(filter);
        viewPort.addProcessor(processor);

        renderManager.notifyReshape(320, 240, 640, 480);

        assertEquals(640, filter.width);
        assertEquals(480, filter.height);
        assertEquals(320, filter.cameraWidthDuringInit);
        assertEquals(240, filter.cameraHeightDuringInit);
        assertSame(camera, viewPort.getCamera());
        assertEquals(320, camera.getWidth());
        assertEquals(240, camera.getHeight());
        assertEquals(640, viewPort.getRenderTargetWidth());
        assertEquals(480, viewPort.getRenderTargetHeight());

        renderManager.applyViewPort(viewPort);
        assertEquals(640, renderer.viewPortWidth);
        assertEquals(480, renderer.viewPortHeight);

        renderManager.notifyReshape(320, 240, 800, 600);

        assertEquals(800, filter.width);
        assertEquals(600, filter.height);
        assertEquals(320, filter.cameraWidthDuringInit);
        assertEquals(240, filter.cameraHeightDuringInit);
        assertEquals(320, camera.getWidth());
        assertEquals(240, camera.getHeight());
        assertEquals(1, filter.cleanupCount);

        filter.setEnabled(false);
        processor.postFrame(null);

        assertEquals(320, camera.getWidth());
        assertEquals(240, camera.getHeight());
        assertEquals(800, renderer.viewPortWidth);
        assertEquals(600, renderer.viewPortHeight);
    }

    @Test
    void finalPassUsesTheSplitViewportAfterBindingTheOutput() {
        RecordingRenderer recording = new RecordingRenderer() {
            @Override
            public void setFrameBuffer(FrameBuffer buffer) {
                if (buffer != null) {
                    // GLRenderer resets the viewport when it binds an offscreen framebuffer.
                    setViewPort(0, 0, buffer.getWidth(), buffer.getHeight());
                }
            }
        };
        RenderManager manager = new RenderManager(recording) {
            @Override
            public void renderGeometry(Geometry geometry) {
                assertEquals(320, recording.viewPortX);
                assertEquals(0, recording.viewPortY);
                assertEquals(321, recording.viewPortWidth);
                assertEquals(480, recording.viewPortHeight);
            }
        };
        Camera camera = new Camera(320, 240);
        camera.setViewPort(0.5f, 1f, 0f, 1f);
        ViewPort view = manager.createMainView("right", camera);
        FrameBuffer output = new FrameBuffer(641, 480, 1);
        view.setOutputFrameBuffer(output);
        FilterPostProcessor processor = new FilterPostProcessor(null);
        OutputFilter filter = new OutputFilter();
        processor.addFilter(filter);
        processor.initialize(manager, view);
        processor.preFrame(0f);
        assertEquals(321, view.getRenderTargetWidth());
        processor.postFrame(null);

        assertSame(output, view.getOutputFrameBuffer());
        assertSame(output, filter.output);
        assertEquals(1, filter.rendered);
        processor.cleanup();
    }

    @Test
    void initializationUsesCurrentFilterFlagsForFinalOutputIncludingReuse() {
        RenderManager manager = outputRenderManager();
        Camera camera = new Camera(320, 240);
        camera.setViewPort(0.5f, 1f, 0f, 1f);
        ViewPort view = manager.createMainView("main", camera);
        FrameBuffer output = new FrameBuffer(320, 240, 1);
        view.setOutputFrameBuffer(output);
        FilterPostProcessor processor = new FilterPostProcessor(null);
        OutputFilter leading = new OutputFilter();
        leading.setEnabled(false);
        OutputFilter trailing = new OutputFilter();
        processor.addFilter(leading);
        processor.addFilter(trailing);
        leading.setEnabled(true);
        trailing.setEnabled(false);
        processor.initialize(manager, view);
        processor.preFrame(0f);
        processor.postFrame(null);

        assertSame(output, leading.output, "the enabled filter must reach the final target");
        assertEquals(1, leading.rendered);
        assertEquals(0, trailing.rendered);
        assertEquals(0.5f, camera.getViewPortLeft());
        processor.cleanup();

        leading.setEnabled(false);
        trailing.setEnabled(true);
        processor.initialize(manager, view);
        processor.preFrame(0f);
        processor.postFrame(null);
        assertSame(output, trailing.output, "detached flag changes must also work on reuse");
        assertEquals(1, leading.rendered);
        assertEquals(1, trailing.rendered);
        processor.cleanup();
    }

    @Test
    void allFiltersDisabledBeforeInitializationKeepOriginalOutput() {
        RenderManager manager = outputRenderManager();
        ViewPort view = manager.createMainView("main", new Camera(320, 240));
        FrameBuffer output = new FrameBuffer(320, 240, 1);
        view.setOutputFrameBuffer(output);
        FilterPostProcessor processor = new FilterPostProcessor(null);
        OutputFilter filter = new OutputFilter();
        processor.addFilter(filter);
        filter.setEnabled(false);
        processor.initialize(manager, view);

        assertSame(output, view.getOutputFrameBuffer());
        processor.preFrame(0f);
        assertSame(output, view.getOutputFrameBuffer());
        processor.reshape(view, 640, 480);
        assertSame(output, view.getOutputFrameBuffer());

        filter.setEnabled(true);
        assertNotSame(output, view.getOutputFrameBuffer());
        processor.preFrame(0f);
        processor.postFrame(null);
        assertSame(output, filter.output);
        processor.cleanup();
    }

    private static FilterPostProcessor beginFilteredFrame(RenderManager manager, ViewPort view) {
        FilterPostProcessor processor = new FilterPostProcessor(null);
        processor.addFilter(new OutputFilter());
        view.addProcessor(processor);
        manager.notifyReshape(320, 240, 640, 480);
        processor.preFrame(0f);
        return processor;
    }

    private static RenderManager outputRenderManager() {
        return new RenderManager(new NullRenderer()) {
            @Override
            public void renderGeometry(Geometry geometry) {
                // Exercise pass routing without compiling a shader or creating a graphics context.
            }
        };
    }

    private static class OutputFilter extends Filter {
        private final Material material = new Material(new MaterialDef(null, "output-test"));
        private FrameBuffer output;
        private int rendered;

        @Override
        protected void initFilter(AssetManager assets, RenderManager manager, ViewPort view, int w, int h) {
        }

        @Override
        protected Material getMaterial() {
            return material;
        }

        @Override
        protected boolean isRequiresSceneTexture() {
            return false;
        }

        @Override
        protected void postFilter(Renderer renderer, FrameBuffer buffer) {
            output = buffer;
            rendered++;
        }
    }

    private static class RecordingRenderer extends NullRenderer {
        private int viewPortX;
        private int viewPortY;
        private int viewPortWidth;
        private int viewPortHeight;

        @Override
        public void setViewPort(int x, int y, int width, int height) {
            viewPortX = x;
            viewPortY = y;
            viewPortWidth = width;
            viewPortHeight = height;
        }
    }

    private static class RecordingFilter extends Filter {
        private int width;
        private int height;
        private int cameraWidthDuringInit;
        private int cameraHeightDuringInit;
        private int cleanupCount;

        @Override
        protected void initFilter(AssetManager manager, RenderManager renderManager, ViewPort vp, int w, int h) {
            width = w;
            height = h;
            cameraWidthDuringInit = vp.getCamera().getWidth();
            cameraHeightDuringInit = vp.getCamera().getHeight();
        }

        @Override
        protected Material getMaterial() {
            return null;
        }

        @Override
        protected void cleanUpFilter(Renderer r) {
            cleanupCount++;
        }
    }
}
