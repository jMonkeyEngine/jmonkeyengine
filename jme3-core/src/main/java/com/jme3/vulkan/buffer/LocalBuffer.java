package com.jme3.vulkan.buffer;

import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.MemoryProp;
import com.jme3.vulkan.alloc.BufferType;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.buffer.tracking.BufferTracker;
import com.jme3.vulkan.buffer.tracking.RangeBufferTracker;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.commands.CommandCycleListener;
import com.jme3.vulkan.commands.OpLocation;
import com.jme3.vulkan.pipeline.Access;
import com.jme3.vulkan.pipeline.PipelineStage;
import com.jme3.vulkan.util.Flag;
import org.lwjgl.system.MemoryUtil;

/**
 * A {@link GpuBuffer} in {@link BufferType#Local device-local} memory, written by the host
 * through a host-side copy of its contents.
 * <p>
 * The host reads and writes the buffer through {@link #cache()}, whose tracker records the
 * regions written. {@link #flushCache(CommandBuffer)} records the upload of those regions to the
 * device-local buffer, through a temporary staging buffer owned by the command buffer, so the
 * device sees them once the command buffer executes. {@link #invalidateCache(CommandBuffer)}
 * records the download of the device-local buffer, for buffers the device writes.
 * <p>
 * The device-local buffer is never host accessible through this object, even where its memory
 * happens to be host visible, so copies to and from it are always performed on the device. The
 * buffer's handle and {@link #getLifecycle() lifecycle} are those of the device-local buffer.
 * The host copy is garbage collected.
 */
public class LocalBuffer implements GpuBuffer {

    private static final Flag<MemoryProp> HOST_PROPERTIES =
            Flag.of(MemoryProp.HostVisible, MemoryProp.HostCoherent, MemoryProp.HostCached);

    private final MemoryAllocator allocator;
    private final GpuBuffer local;
    private final DataBuffer cache;
    // recorded by invalidateCache, applied to the host copy once its command buffer completes
    private Download download;

    /**
     * Creates a device-local buffer, whose writes are tracked by a {@link RangeBufferTracker}, so
     * flushes upload one region spanning everything written since the last flush.
     *
     * @param allocator allocates the device-local buffer and the staging buffers uploads go through
     * @param capacity capacity in bytes
     * @param roles roles of the buffer
     */
    public LocalBuffer(MemoryAllocator allocator, int capacity, Flag<Role> roles) {
        this(allocator, capacity, roles, new RangeBufferTracker());
    }

    /**
     * @param allocator allocates the device-local buffer and the staging buffers uploads go through
     * @param capacity capacity in bytes
     * @param roles roles of the buffer
     * @param tracker records the regions of the host copy written, which flushes upload
     */
    public LocalBuffer(MemoryAllocator allocator, int capacity, Flag<Role> roles, BufferTracker tracker) {
        this.allocator = allocator;
        // a transfer source too, so the buffer can be downloaded by invalidateCache
        this.local = allocator.createBuffer(BufferType.Local, capacity, roles.add(Role.TransferSrc));
        // direct and in native order, so struct fields write it through its address
        this.cache = new DataBuffer(MemoryUtil.memAlloc(capacity), tracker);
        ResourceLifecycle.handle(this, () -> MemoryUtil.memFree(cache.getBytes()));
    }

    /**
     * Records the upload of the regions of the host copy written since the last flush, if any,
     * to the device-local buffer. The written regions are copied into a staging buffer now, so the
     * host copy may be written again right away; the device-local buffer holds them once
     * {@code cmd} executes. Commands recorded into {@code cmd} after this see the uploaded data,
     * and the upload waits for the commands recorded before it.
     *
     * @param cmd command buffer being recorded, whose queue supports transfers
     */
    @Override
    public void flushCache(CommandBuffer cmd) {
        BufferTracker written = cache.getTracker();
        if (download != null) {
            applyDownload();
        }
        if (written.isEmpty()) {
            return;
        }
        int size = 0;
        for (BufferTracker.Island i : written) {
            size += i.getSize();
        }
        GpuBuffer staging = allocator.allocateStaging(cmd, size);
        // the written regions are packed one after another in the staging buffer
        cache.copyTo(staging.cache(), new BufferCopy().addFlatten(0, 0, written));
        staging.flushCache(cmd);
        BufferCopy upload = new BufferCopy().addExpand(0, 0, written);
        written.clear();

        // the upload overwrites what earlier commands in this command buffer may still be accessing
        cmd.cmdBufferBarrier(local, Flag.of(PipelineStage.AllCommands), Flag.of(Access.MemoryWrite),
                Flag.of(PipelineStage.Transfer), Flag.of(Access.TransferWrite));
        cmd.cmdCopy(staging, local, upload, OpLocation.Device);
        cmd.cmdBufferBarrier(local, Flag.of(PipelineStage.Transfer), Flag.of(Access.TransferWrite),
                Flag.of(PipelineStage.AllCommands), Flag.of(Access.MemoryRead, Access.MemoryWrite));
    }

    /**
     * Records the download of the device-local buffer, after the commands recorded into
     * {@code cmd} before this. Once {@code cmd} has been submitted and has completed, the next
     * call to {@link #cache()} or {@link #flushCache(CommandBuffer)} replaces the host copy with
     * the downloaded contents, and leaves no regions of it to be flushed: writes to the host copy
     * made after this and before then are overwritten. Until then, the host copy is unchanged.
     * <p>
     * A download still waiting to be applied is discarded by the next call to this.
     *
     * @param cmd command buffer being recorded, whose queue supports transfers
     */
    @Override
    public void invalidateCache(CommandBuffer cmd) {
        discardDownload();
        GpuBuffer readback = allocator.createBuffer(BufferType.Readback, local.capacity(), Flag.of(Role.TransferDst));
        cmd.cmdBufferBarrier(local, Flag.of(PipelineStage.AllCommands), Flag.of(Access.MemoryWrite),
                Flag.of(PipelineStage.Transfer), Flag.of(Access.TransferRead));
        cmd.cmdCopy(local, readback, new BufferCopy().add(0, 0, local.capacity()), OpLocation.Device);
        cmd.cmdBufferBarrier(readback, Flag.of(PipelineStage.Transfer), Flag.of(Access.TransferWrite),
                Flag.of(PipelineStage.Host), Flag.of(Access.HostRead));
        Download d = new Download(readback, cmd);
        // completion listeners run on another thread, after the submission is awaited, so the
        // download is applied by the thread using this buffer once it sees cmd has completed
        cmd.addListener(new CommandCycleListener() {
            @Override
            public void onCmdSubmit() {
                d.submitted = true;
            }
            @Override
            public void onCmdComplete() {}
        });
        download = d;
    }

    /**
     * Gets the host copy of the buffer's contents. Writes through it are uploaded by the next
     * {@link #flushCache(CommandBuffer) flush}. Applies a completed
     * {@link #invalidateCache(CommandBuffer) download} first.
     *
     * @return host copy
     */
    @Override
    public DataBuffer cache() {
        if (download != null) {
            applyDownload();
        }
        return cache;
    }

    /**
     * Replaces the host copy with the pending download, if its command buffer has completed.
     */
    private void applyDownload() {
        if (!download.submitted || download.cmd.isExecuting()) {
            return;
        }
        GpuBuffer readback = download.readback;
        download = null;
        try {
            readback.invalidateCache(null);
            // copied directly, so the downloaded contents are not marked to be uploaded again
            MemoryUtil.memCopy(MemoryUtil.memAddress0(readback.cache().getBytes()), cache.getBaseAddress(), local.capacity());
            cache.getTracker().clear();
        } finally {
            readback.destroy();
        }
    }

    private void discardDownload() {
        if (download != null) {
            // destruction waits for the download's copy, registered by cmdCopy
            download.readback.destroy();
            download = null;
        }
    }

    @Override
    public int capacity() {
        return local.capacity();
    }

    @Override
    public int offset() {
        return local.offset();
    }

    @Override
    public long getHandle() {
        return local.getHandle();
    }

    @Override
    public Flag<Role> getRoles() {
        return local.getRoles();
    }

    /**
     * Gets the properties of the device-local memory, without its host properties: the memory
     * is never accessed by the host through this object.
     *
     * @return memory properties
     */
    @Override
    public Flag<MemoryProp> getMemoryProperties() {
        return local.getMemoryProperties().remove(HOST_PROPERTIES);
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return local.getLifecycle();
    }

    /**
     * Destroys the device-local buffer, and the buffer of a download not yet applied.
     */
    @Override
    public void destroy() {
        discardDownload();
        local.destroy();
    }

    private static class Download {

        private final GpuBuffer readback;
        private final CommandBuffer cmd;
        // set on the submitting thread, before the submission
        private volatile boolean submitted = false;

        private Download(GpuBuffer readback, CommandBuffer cmd) {
            this.readback = readback;
            this.cmd = cmd;
        }

    }

}
