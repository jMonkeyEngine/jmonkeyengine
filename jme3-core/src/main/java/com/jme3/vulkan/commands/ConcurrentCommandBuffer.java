package com.jme3.vulkan.commands;

import com.jme3.scene.Mesh;
import com.jme3.vulkan.buffer.tracking.BufferTracker;
import com.jme3.vulkan.buffer.BufferCopy;
import com.jme3.vulkan.buffer.GpuBuffer;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.descriptors.DescriptorSet;
import com.jme3.vulkan.material.shader.ShaderStage;
import com.jme3.vulkan.pipeline.PipelineStage;
import com.jme3.vulkan.shadergen.PushConstants;
import com.jme3.vulkan.shadergen.vars.StructVar;
import com.jme3.vulkan.sync.Fence;
import com.jme3.vulkan.sync.Semaphore;
import com.jme3.vulkan.sync.TimelineSemaphore;
import com.jme3.vulkan.util.Flag;

import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Interesting idea, but not really all that useful. Better I think to use normal unsynchronized command buffers.
 */
@Deprecated
public class ConcurrentCommandBuffer implements CommandBuffer {

    private final CommandAllocator allocator;
    private final Map<Thread, CommandBuffer> buffers = new ConcurrentHashMap<>();
    private final Deque<CommandBuffer> submissions = new ArrayDeque<>();

    public ConcurrentCommandBuffer(CommandAllocator allocator) {
        this.allocator = allocator;
    }

    protected CommandBuffer getCurrent() {
        return buffers.computeIfAbsent(Thread.currentThread(), t -> allocator.allocate(Level.Primary));
    }

    @Override
    public OpLocation cmdCopy(GpuBuffer src, GpuBuffer dst, BufferCopy copy, OpLocation location) {
        return getCurrent().cmdCopy(src, dst, copy, location);
    }

    @Override
    public void cmdStreamToRemote(ByteBuffer src, GpuBuffer dst, BufferTracker regions) {
        getCurrent().cmdStreamToRemote(src, dst, regions);
    }

    @Override
    public void cmdStreamFromRemote(GpuBuffer src, ByteBuffer dst, Runnable callback) {
        getCurrent().cmdStreamFromRemote(src, dst, callback);
    }

    @Override
    public void cmdBindDescriptors(DescriptorSet... sets) {
        getCurrent().cmdBindDescriptors(sets);
    }

    @Override
    public <T extends StructVar> void cmdPushConstants(PushConstants<T> constants) {
        getCurrent().cmdPushConstants(constants);
    }

    @Override
    public <T extends StructVar> void cmdPushConstants(PushConstants<T> constants, T values) {
        getCurrent().cmdPushConstants(constants, values);
    }

    @Override
    public void cmdPushConstants(Flag<ShaderStage> stages, int offset, ByteBuffer data) {
        getCurrent().cmdPushConstants(stages, offset, data);
    }

    @Override
    public void cmdBindVertices(Mesh mesh, Function<String, Integer> attributeLocation) {
        getCurrent().cmdBindVertices(mesh, attributeLocation);
    }

    @Override
    public void cmdBindVertices(Mesh mesh, Function<String, Integer> attributeLocation, Map<Integer, Format> nullFormats, GpuBuffer nullBuffer) {
        getCurrent().cmdBindVertices(mesh, attributeLocation, nullFormats, nullBuffer);
    }

    @Override
    public void cmdDraw(Mesh mesh) {
        getCurrent().cmdDraw(mesh);
    }

    @Override
    public void beginRecording() {
        getCurrent().beginRecording();
    }

    @Override
    public void endRecording() {
        getCurrent().endRecording();
    }

    @Override
    public void addResource(Object resource) {
        getCurrent().addResource(resource);
    }

    @Override
    public void addListener(CommandCycleListener listener) {
        getCurrent().addListener(listener);
    }

    @Override
    public void submit(Fence fence) {
        CommandBuffer cur = getCurrent();
        synchronized (submissions) {
            CommandBuffer prev = submissions.peek();
            if (prev != null) {
                cur.await(prev.getCompletionSignal());
            }
            submissions.push(cur);
        }
        cur.submit(fence);
    }

    @Override
    public void reset() {
        getCurrent().reset();
    }

    @Override
    public void signal(Semaphore s) {
        getCurrent().signal(s);
    }

    @Override
    public void await(Semaphore s, Flag<PipelineStage> stageMask) {
        getCurrent().await(s, stageMask);
    }

    @Override
    public TimelineSemaphore getCompletionSignal() {
        return null;
    }

    @Override
    public boolean isRecording() {
        return getCurrent().isRecording();
    }

    @Override
    public boolean isExecuting() {
        return getCurrent().isExecuting();
    }

}
