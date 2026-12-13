/*
 * Copyright (c) 2017-2021 jMonkeyEngine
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
package com.jme3.app;

import java.util.*;

/**
 * Measures the CPU time of named, nestable sections of each frame, and averages each section
 * over the last {@value #MAX_FRAMES} frames it was measured in.
 * <p>
 * A section is measured from {@link #start(String)} to the matching {@link #end()}. Sections
 * started while another is open are nested in it, and are identified by their path: the names
 * of the open sections joined by {@code '/'}, e.g. {@code "Render/Main Viewport/Opaque"}. A
 * section measured more than once in a frame adds up its times for that frame.
 * <pre>{@code
 * profiler.start("Render");
 * profiler.start("Main Viewport");
 * viewPort.render(cmd);
 * profiler.end(); // Main Viewport
 * profiler.end(); // Render
 * }</pre>
 * Frames are divided by {@link DetailedProfilerState}, which closes each frame when it is
 * updated.
 * <p>
 * Only CPU time is measured. Measuring a section's GPU time needs timestamp queries recorded
 * into the command buffer, which the Vulkan backend does not support yet.
 *
 * Created by Nehon on 25/01/2017.
 */
public class DetailedProfiler {

    /**
     * Number of frames each section is averaged over.
     */
    public static final int MAX_FRAMES = 100;

    private final Map<String, StatLine> data = new LinkedHashMap<>();
    private final Deque<Section> open = new ArrayDeque<>();
    private final StatLine frameTime = new StatLine();
    private long frameStart = -1;

    /**
     * Starts measuring the section {@code name}, nested in the most recently started section
     * that has not ended, if any.
     *
     * @param name name of the section; must not contain {@code '/'}
     * @throws IllegalArgumentException if {@code name} contains {@code '/'}
     */
    public void start(String name) {
        if (name.indexOf('/') >= 0) {
            throw new IllegalArgumentException("Section names cannot contain '/': " + name);
        }
        Section parent = open.peek();
        String path = parent == null ? name : parent.path + "/" + name;
        open.push(new Section(path, System.nanoTime()));
    }

    /**
     * Ends the most recently started section that has not ended, and adds the time since it
     * was {@link #start(String) started} to its time this frame.
     *
     * @return nanoseconds since the section was started
     * @throws IllegalStateException if no section is open
     */
    public long end() {
        long now = System.nanoTime();
        Section s = open.poll();
        if (s == null) {
            throw new IllegalStateException("No section to end: end() was called more times than start().");
        }
        long elapsed = now - s.start;
        data.computeIfAbsent(s.path, k -> new StatLine()).frameValue += elapsed;
        return elapsed;
    }

    /**
     * Closes the current frame: records each section's time this frame in its average, and
     * records the time since the last frame was closed as the frame time. Sections still open
     * are recorded in the frame they end in. Sections not measured for {@value #MAX_FRAMES}
     * frames are forgotten.
     */
    void closeFrame() {
        long now = System.nanoTime();
        if (frameStart >= 0) {
            frameTime.frameValue = now - frameStart;
            frameTime.closeFrame();
        }
        frameStart = now;
        for (Iterator<StatLine> it = data.values().iterator(); it.hasNext();) {
            StatLine line = it.next();
            line.closeFrame();
            if (line.idleFrames >= MAX_FRAMES) {
                it.remove();
            }
        }
    }

    /**
     * Gets the sections measured in the last {@value #MAX_FRAMES} frames, by path, in the
     * order they were first measured.
     *
     * @return unmodifiable view of the sections
     */
    public Map<String, StatLine> getStats() {
        return Collections.unmodifiableMap(data);
    }

    /**
     * @return average time between closed frames, in nanoseconds
     */
    public double getAverageFrameTime() {
        return frameTime.getAverageCpu();
    }

    private static final class Section {

        final String path;
        final long start;

        Section(String path, long start) {
            this.path = path;
            this.start = start;
        }

    }

    /**
     * Times of one section over the last {@value #MAX_FRAMES} frames.
     */
    public static class StatLine {

        private final long[] cpuTimes = new long[MAX_FRAMES];
        private int cursor = 0;
        private int frames = 0;
        private long cpuSum = 0;
        private long frameValue = 0;
        private int idleFrames = 0;

        private StatLine() {}

        private void closeFrame() {
            idleFrames = frameValue == 0 ? idleFrames + 1 : 0;
            cpuSum += frameValue - cpuTimes[cursor];
            cpuTimes[cursor] = frameValue;
            cursor = (cursor + 1) % MAX_FRAMES;
            frames = Math.min(frames + 1, MAX_FRAMES);
            frameValue = 0;
        }

        /**
         * @return average time per frame over the recorded frames, in nanoseconds; frames the
         *         section was not measured in count as zero
         */
        public double getAverageCpu() {
            return frames == 0 ? 0 : cpuSum / (double)frames;
        }

    }

}
