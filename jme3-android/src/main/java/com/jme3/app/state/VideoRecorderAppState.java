/*
 * Copyright (c) 2009-2021 jMonkeyEngine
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
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 * LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING
 * NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.app.state;

import android.graphics.Bitmap;
import com.jme3.app.Application;
import com.jme3.post.SceneProcessor;
import com.jme3.profile.AppProfiler;
import com.jme3.renderer.Camera;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.Renderer;
import com.jme3.renderer.ViewPort;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.system.JmeSystem;
import com.jme3.system.Timer;
import com.jme3.texture.FrameBuffer;
import com.jme3.util.BufferUtils;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * A Video recording AppState that records the screen output into an AVI file with
 * M-JPEG content. The file should be playable on any OS in any video player.<br>
 * The video recording starts when the state is attached and stops when it is detached
 * or the application is quit. You can set the fileName of the file to be written when the
 * state is detached, else the old file will be overwritten. If you specify no file
 * the AppState will attempt to write a file into the user home directory, made unique
 * by a timestamp.
 * @author normenhansen, Robert McIntyre, entrusC
 */
public class VideoRecorderAppState extends AbstractAppState {
    private static final Logger logger = Logger.getLogger(VideoRecorderAppState.class.getName());

    private int numFrames = 0;
    private int framerate = 30;
    private VideoProcessor processor;
    private File file;
    private Application app;
    private ExecutorService executor = Executors.newCachedThreadPool(new ThreadFactory() {

        @Override
        public Thread newThread(Runnable r) {
            Thread th = new Thread(r);
            th.setName("jME3 Video Processor");
            th.setDaemon(true);
            return th;
        }
    });
    private int numCpus = Runtime.getRuntime().availableProcessors();
    private ViewPort lastViewPort;
    private float quality;
    private Timer oldTimer;

    /**
     * Using this constructor the video files will be written sequentially to the user's home directory with
     * a quality of 0.8 and a framerate of 30fps.
     */
    public VideoRecorderAppState() {
        this(null, 0.8f);
    }

    /**
     * Using this constructor the video files will be written sequentially to the user's home directory.
     * @param quality the quality of the jpegs in the video stream (0.0 smallest file - 1.0 largest file)
     */
    public VideoRecorderAppState(float quality) {
        this(null, quality);
    }

    /**
     * Using this constructor the video files will be written sequentially to the user's home directory.
     * @param quality the quality of the jpegs in the video stream (0.0 smallest file - 1.0 largest file)
     * @param framerate the frame rate of the resulting video, the application will be locked to this framerate
     */
    public VideoRecorderAppState(float quality, int framerate) {
        this(null, quality, framerate);
    }

    /**
     * This constructor allows you to specify the output file of the video. The quality is set
     * to 0.8 and framerate to 30 fps.
     * @param file the video file
     */
    public VideoRecorderAppState(File file) {
        this(file, 0.8f);
    }

    /**
     * This constructor allows you to specify the output file of the video as well as the quality
     * @param file the video file
     * @param quality the quality of the jpegs in the video stream (0.0 smallest file - 1.0 largest file)
     */
    public VideoRecorderAppState(File file, float quality) {
        this.file = file;
        this.quality = quality;
        Logger.getLogger(this.getClass().getName()).log(Level.FINE, "JME3 VideoRecorder running on {0} CPU's", numCpus);
    }

    /**
     * This constructor allows you to specify the output file of the video as
     * well as the quality.
     *
     * @param file the video file
     * @param quality the quality of the jpegs in the video stream (0.0 smallest
     * file - 1.0 largest file)
     * @param framerate the frame rate of the resulting video, the application
     * will be locked to this framerate
     */
    public VideoRecorderAppState(File file, float quality, int framerate) {
        this.file = file;
        this.quality = quality;
        this.framerate = framerate;
        Logger.getLogger(this.getClass().getName()).log(Level.FINE, "JME3 VideoRecorder running on {0} CPU's", numCpus);
    }

    public File getFile() {
        return file;
    }

    public void setFile(File file) {
        if (isInitialized()) {
            throw new IllegalStateException("Cannot set file while attached!");
        }
        this.file = file;
    }

    /**
     * Get the quality used to compress the video images.
     * @return the quality of the jpegs in the video stream (0.0 smallest file - 1.0 largest file)
     */
    public float getQuality() {
        return quality;
    }

    /**
     * Set the video image quality from 0(worst/smallest) to 1(best/largest).
     * @param quality the quality of the jpegs in the video stream (0.0 smallest file - 1.0 largest file)
     */
    public void setQuality(float quality) {
        this.quality = quality;
    }

    @Override
    public void initialize(AppStateManager stateManager, Application app) {
        super.initialize(stateManager, app);
        this.app = app;
        this.oldTimer = app.getTimer();
        app.setTimer(new IsoTimer(framerate));
        if (file == null) {
            String filename = JmeSystem.getStorageFolder(JmeSystem.StorageFolderType.External) + File.separator + "jMonkey-" + System.currentTimeMillis() / 1000 + ".avi";
            logger.log(Level.INFO, "fileName: {0}", filename);
            file = new File(filename);
        }
        processor = new VideoProcessor();
        List<ViewPort> vps = app.getRenderManager().getPostViews();

        for (int i = vps.size() - 1; i >= 0; i-- ) {
            lastViewPort = vps.get(i);
            if (lastViewPort.isEnabled()) {
                break;
            }
        }
        lastViewPort.addProcessor(processor);
    }

    @Override
    public void cleanup() {
        logger.log(Level.INFO, "removing processor");
        lastViewPort.removeProcessor(processor);
        app.setTimer(oldTimer);
        initialized = false;
        file = null;
        super.cleanup();
    }

    private static final class WorkItem {
        private ByteBuffer buffer;
        private Bitmap image;
        private int[] pixels;
        private int width;
        private int height;

        private void prepare(int width, int height, int outputWidth, int outputHeight) {
            this.width = width;
            this.height = height;
            int bytes = Math.multiplyExact(Math.multiplyExact(width, height), Integer.BYTES);
            if (buffer == null || buffer.capacity() < bytes) {
                buffer = BufferUtils.createByteBuffer(bytes);
            }
            buffer.clear();
            buffer.limit(bytes);
            if (image == null) {
                image = Bitmap.createBitmap(outputWidth, outputHeight, Bitmap.Config.RGB_565);
                pixels = new int[Math.multiplyExact(outputWidth, outputHeight)];
            }
        }

        /**
         * Flips the OpenGL image and samples it at the fixed AVI resolution.
         * Reading RGBA as a big-endian integer leaves RGB in the upper 24 bits.
         */
        private void convertPixels(int outputWidth, int outputHeight) {
            buffer.rewind();
            IntBuffer source = buffer.order(ByteOrder.BIG_ENDIAN).asIntBuffer();
            double scaleX = (double) width / outputWidth;
            double scaleY = (double) height / outputHeight;
            for (int y = 0; y < outputHeight; y++) {
                int row = (height - 1 - (int) ((y + 0.5) * scaleY)) * width;
                int offset = y * outputWidth;
                for (int x = 0; x < outputWidth; x++) {
                    int rgba = source.get(row + (int) ((x + 0.5) * scaleX));
                    pixels[offset + x] = 0xff000000 | (rgba >>> 8);
                }
            }
            image.setPixels(pixels, 0, outputWidth, 0, 0, outputWidth, outputHeight);
        }
    }

    private class VideoProcessor implements SceneProcessor {

        private int width;
        private int height;
        private RenderManager renderManager;
        private boolean isInitialized = false;
        private final LinkedBlockingDeque<WorkItem> freeItems = new LinkedBlockingDeque<>();
        private final LinkedBlockingQueue<WorkItem> usedItems = new LinkedBlockingQueue<>();
        private MjpegFileWriter writer;

        private void addImage(Renderer renderer, FrameBuffer out) {
            final WorkItem item;
            try {
                item = freeItems.take();
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return;
            }

            try {
                // Earlier frames can still be encoding at the previous display scale.
                renderer.setFrameBuffer(out);
                FrameBuffer target = out != null ? out : renderer.getCurrentFrameBuffer();
                int captureWidth = target == null ? width : target.getWidth();
                int captureHeight = target == null ? height : target.getHeight();
                item.prepare(captureWidth, captureHeight, writer.width, writer.height);
                capture(renderer, out, item);
                usedItems.add(item);
                executor.execute(() -> encode(item));
            } catch (RuntimeException | Error failure) {
                usedItems.remove(item);
                freeItems.addFirst(item);
                throw failure;
            }
        }

        private void capture(Renderer renderer, FrameBuffer out, WorkItem item) {
            int w = item.width;
            int h = item.height;
            Camera camera = lastViewPort.getCamera();
            renderer.setViewPort(0, 0, w, h);
            try {
                renderer.readFrameBuffer(out, item.buffer);
            } finally {
                int x = (int) (camera.getViewPortLeft() * w);
                int y = (int) (camera.getViewPortBottom() * h);
                renderer.setViewPort(x, y, (int) (camera.getViewPortRight() * w) - x,
                        (int) (camera.getViewPortTop() * h) - y);
            }
        }

        private void encode(WorkItem item) {
            try {
                item.convertPixels(writer.width, writer.height);
                byte[] data = writer.writeImageToBytes(item.image, quality);
                while (usedItems.peek() != item) {
                    Thread.sleep(1);
                }
                writer.addImage(data);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            } catch (Exception ex) {
                logger.log(Level.SEVERE, "Error encoding video frame", ex);
            } finally {
                usedItems.remove(item);
                // Reuse allocated buffers before allocating one for every CPU.
                freeItems.addFirst(item);
            }
        }

        @Override
        public void initialize(RenderManager rm, ViewPort viewPort) {
            logger.log(Level.INFO, "initialize in VideoProcessor");
            reshape(viewPort, viewPort.getRenderTargetWidth(), viewPort.getRenderTargetHeight());
            this.renderManager = rm;
            if (!isInitialized) {
                for (int i = 0; i < numCpus; i++) {
                    freeItems.add(new WorkItem());
                }
                isInitialized = true;
            }
        }

        @Override
        public void reshape(ViewPort vp, int w, int h) {
            width = w;
            height = h;
        }

        @Override
        public boolean isInitialized() {
            return this.isInitialized;
        }

        @Override
        public void preFrame(float tpf) {
            if (null == writer) {
                try {
                    writer = new MjpegFileWriter(file, width, height, framerate);
                } catch (Exception ex) {
                    Logger.getLogger(VideoRecorderAppState.class.getName()).log(Level.SEVERE, "Error creating file writer: {0}", ex);
                }
            }
        }

        @Override
        public void postQueue(RenderQueue rq) {
        }

        @Override
        public void postFrame(FrameBuffer out) {
            if (writer != null) {
                numFrames++;
                addImage(renderManager.getRenderer(), out);
            }
        }

        @Override
        public void cleanup() {
            if (!isInitialized) {
                return;
            }
            logger.log(Level.INFO, "cleanup in VideoProcessor");
            logger.log(Level.INFO, "VideoProcessor numFrames: {0}", numFrames);
            try {
                while (freeItems.size() < numCpus) {
                    Thread.sleep(10);
                }
                logger.log(Level.INFO, "finishAVI in VideoProcessor");
                if (writer != null) {
                    writer.finishAVI();
                }
            } catch (Exception ex) {
                Logger.getLogger(VideoRecorderAppState.class.getName()).log(Level.SEVERE, "Error closing video: {0}", ex);
            }
            writer = null;
            freeItems.clear();
            isInitialized = false;
        }

        @Override
        public void setProfiler(AppProfiler profiler) {
            // not implemented
        }
    }

    public static final class IsoTimer extends com.jme3.system.Timer {

        private float framerate;
        private int ticks;
        private long lastTime = 0;

        public IsoTimer(float framerate) {
            this.framerate = framerate;
            this.ticks = 0;
        }

        @Override
        public long getTime() {
            return (long) (this.ticks * (1.0f / this.framerate) * 1000f);
        }

        @Override
        public long getResolution() {
            return 1000L;
        }

        @Override
        public float getFrameRate() {
            return this.framerate;
        }

        @Override
        public float getTimePerFrame() {
            return 1.0f / this.framerate;
        }

        @Override
        public void update() {
            long time = System.currentTimeMillis();
            long difference = time - lastTime;
            lastTime = time;
            if (difference < (1.0f / this.framerate) * 1000.0f) {
                try {
                    Thread.sleep(difference);
                } catch (InterruptedException ex) {
                }
            } else if (logger.isLoggable(Level.INFO)) {
                logger.log(Level.INFO, "actual tpf(ms): {0}, 1/framerate(ms): {1}",
                        new Object[]{difference, (1.0f / this.framerate) * 1000.0f});
            }
            this.ticks++;
        }

        @Override
        public void reset() {
            this.ticks = 0;
        }
    }
}
