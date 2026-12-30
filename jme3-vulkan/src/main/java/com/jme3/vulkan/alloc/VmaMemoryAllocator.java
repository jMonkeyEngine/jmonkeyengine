package com.jme3.vulkan.alloc;

import com.jme3.buffer.BufferType;
import com.jme3.memory.MemoryAllocator;
import com.jme3.math.IntVector;
import com.jme3.util.destruction.Destructable;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.image.FormatFeature;
import com.jme3.vulkan.VulkanEnums;
import com.jme3.buffer.DataBuffer;
import com.jme3.buffer.GpuBuffer;
import com.jme3.vulkan.buffer.SharingMode;
import com.jme3.commands.CommandBuffer;
import com.jme3.commands.CommandCycleListener;
import com.jme3.vulkan.devices.LogicalDevice;
import com.jme3.formats.Format;
import com.jme3.image.GpuImage;
import com.jme3.image.ImageInfo;
import com.jme3.image.QueueOwnership;
import com.jme3.memory.MemoryProp;
import com.jme3.util.Flag;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.vma.VmaAllocationCreateInfo;
import org.lwjgl.util.vma.VmaAllocatorCreateInfo;
import org.lwjgl.util.vma.VmaVulkanFunctions;
import org.lwjgl.vulkan.*;

import java.nio.IntBuffer;
import java.nio.LongBuffer;
import java.util.Set;

import static com.jme3.vulkan.VulkanUtils.check;
import static org.lwjgl.util.vma.Vma.*;

/**
 * {@link MemoryAllocator} backed by the Vulkan Memory Allocator (VMA), which suballocates buffers
 * and images from larger device memory blocks. Destroyed along with its device.
 */
public class VmaMemoryAllocator implements MemoryAllocator, Destructable {

    /**
     * Requests the optional device extensions VMA can make use of, such as memory budget and buffer
     * device address.
     *
     * @param d device builder
     * @param weightPerExtension weight of devices for each supported extension
     */
    public static void addExtensions(LogicalDevice.Builder d, float weightPerExtension) {
        d.addOptionalExtension(EXTMemoryBudget.VK_EXT_MEMORY_BUDGET_EXTENSION_NAME, weightPerExtension);
        d.addOptionalExtension(KHRBindMemory2.VK_KHR_BIND_MEMORY_2_EXTENSION_NAME, weightPerExtension);
        d.addOptionalExtension(KHRMaintenance4.VK_KHR_MAINTENANCE_4_EXTENSION_NAME, weightPerExtension);
        d.addOptionalExtension(KHRMaintenance5.VK_KHR_MAINTENANCE_5_EXTENSION_NAME, weightPerExtension);
        d.addOptionalExtension(KHRBufferDeviceAddress.VK_KHR_BUFFER_DEVICE_ADDRESS_EXTENSION_NAME, weightPerExtension);
        d.addOptionalExtension(EXTMemoryPriority.VK_EXT_MEMORY_PRIORITY_EXTENSION_NAME, weightPerExtension);
        d.addOptionalExtension(AMDDeviceCoherentMemory.VK_AMD_DEVICE_COHERENT_MEMORY_EXTENSION_NAME, weightPerExtension);
        d.addOptionalExtension(KHRExternalMemoryWin32.VK_KHR_EXTERNAL_MEMORY_WIN32_EXTENSION_NAME, weightPerExtension);
    }

    private final LogicalDevice<?> device;
    private final long allocator;
    private final ResourceLifecycle lifecycle;

    /**
     * Creates an allocator, using the extensions enabled on the device.
     *
     * @param device logical device
     */
    public VmaMemoryAllocator(LogicalDevice<?> device) {
        this.device = device;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VmaAllocatorCreateInfo create = VmaAllocatorCreateInfo.calloc(stack)
                    .instance(device.getInstance().getHandle())
                    .device(device.getHandle())
                    .physicalDevice(device.getPhysicalDevice().getHandle())
                    .vulkanApiVersion(device.getInstance().getApiVersion().getEnum())
                    .flags(allocatorCreateFlags(device.getEnabledExtensions()))
                    // required by LWJGL's VMA, which loads no Vulkan functions itself
                    .pVulkanFunctions(VmaVulkanFunctions.calloc(stack)
                            .set(device.getInstance().getHandle(), device.getHandle()));
            PointerBuffer ptr = stack.mallocPointer(1);
            check(vmaCreateAllocator(create, ptr), "Failed to create memory allocator.");
            allocator = ptr.get(0);
        }
        lifecycle = new ResourceLifecycle(this, () -> vmaDestroyAllocator(allocator));
        device.getLifecycle().addDependent(lifecycle);
    }

    private int allocatorCreateFlags(Set<String> enabledExtensions) {
        int flags = 0;
        for (String ext : enabledExtensions) switch (ext) {
            case "VK_KHR_dedicated_allocation": flags |= VMA_ALLOCATOR_CREATE_KHR_DEDICATED_ALLOCATION_BIT; break;
            case "VK_KHR_bind_memory2": flags |= VMA_ALLOCATOR_CREATE_KHR_BIND_MEMORY2_BIT; break;
            case "VK_KHR_maintenance4": flags |= VMA_ALLOCATOR_CREATE_KHR_MAINTENANCE4_BIT; break;
            case "VK_KHR_maintenance5": flags |= VMA_ALLOCATOR_CREATE_KHR_MAINTENANCE5_BIT; break;
            case "VK_EXT_memory_budget": flags |= VMA_ALLOCATOR_CREATE_EXT_MEMORY_BUDGET_BIT; break;
            case "VK_KHR_buffer_device_address": flags |= VMA_ALLOCATOR_CREATE_BUFFER_DEVICE_ADDRESS_BIT; break;
            case "VK_EXT_memory_priority": flags |= VMA_ALLOCATOR_CREATE_EXT_MEMORY_PRIORITY_BIT; break;
            case "VK_AMD_device_coherent_memory": flags |= VMA_ALLOCATOR_CREATE_AMD_DEVICE_COHERENT_MEMORY_BIT; break;
            case "VK_KHR_external_memory_win32": flags |= VMA_ALLOCATOR_CREATE_KHR_EXTERNAL_MEMORY_WIN32_BIT; break;
        }
        return flags;
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

    private VmaBuffer createBuffer(int capacity, Flag<GpuBuffer.Role> roles, VmaMemoryUsage allocUsage, Flag<VmaAllocation> allocFlags) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("Buffer capacity must be positive.");
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer bufferPtr = stack.mallocLong(1);
            PointerBuffer allocPtr = stack.mallocPointer(1);
            VkBufferCreateInfo bufCreate = VkBufferCreateInfo.calloc(stack)
                    .sType$Default()
                    .size(capacity)
                    .usage(VulkanEnums.instance.getBufferRoleFlag(roles));
            VmaAllocationCreateInfo allocCreate = VmaAllocationCreateInfo.calloc(stack)
                    .usage(allocUsage.getEnum())
                    .flags(allocFlags.bits());
            check(vmaCreateBuffer(allocator, bufCreate, allocCreate, bufferPtr, allocPtr, null),
                    "Failed to create buffer.");
            return new VmaBuffer(bufferPtr.get(0), allocPtr.get(0), capacity, roles, allocFlags);
        }
    }

    /**
     * Dispatches to the VMA-recommended preset for {@code type}.
     * See <a href="https://gpuopen-librariesandsdks.github.io/VulkanMemoryAllocator/html/usage_patterns.html">here</a>
     * for more details.
     */
    @Override
    public GpuBuffer createBuffer(BufferType type, int capacity, Flag<GpuBuffer.Role> roles) {
        switch (type) {
            case Dynamic: return createDynamicBuffer(capacity, roles);
            case Readback: return createReadbackBuffer(capacity, roles);
            case Local: return createLocalBuffer(capacity, roles);
            case Streaming: return createStreamingBuffer(capacity, roles);
            default: throw new IllegalArgumentException("Unsupported buffer type: " + type);
        }
    }

    /**
     * Allocates a dedicated, mapped buffer from host memory, preferring memory that is also
     * device-local where the device has it, whose offset of zero meets any copy alignment.
     */
    @Override
    public GpuBuffer allocateStaging(CommandBuffer cmd, int capacity) {
        if (!cmd.isRecording()) {
            throw new IllegalStateException("Command buffer is not recording.");
        }
        GpuBuffer buf = createBuffer(capacity, Flag.of(GpuBuffer.Role.TransferSrc),
                VmaMemoryUsage.AutoPreferHost, VmaAllocation.HostAccessSequentialWrite);
        cmd.addListener(CommandCycleListener.destroyOnComplete(buf));
        return buf;
    }

    @Override
    public int getMinUniformOffsetAlignment() {
        return Math.toIntExact(device.getPhysicalLimits().minUniformBufferOffsetAlignment());
    }

    @Override
    public int getMinStorageOffsetAlignment() {
        return Math.toIntExact(device.getPhysicalLimits().minStorageBufferOffsetAlignment());
    }

    private GpuBuffer createDynamicBuffer(int capacity, Flag<GpuBuffer.Role> roles) {
        return createBuffer(capacity, roles.add(GpuBuffer.Role.TransferDst), VmaMemoryUsage.Auto,
                Flag.of(VmaAllocation.HostAccessSequentialWrite, VmaAllocation.HostAccessAllowTransferInstead));
    }

    private GpuBuffer createReadbackBuffer(int capacity, Flag<GpuBuffer.Role> roles) {
        return createBuffer(capacity, roles.add(GpuBuffer.Role.TransferDst), VmaMemoryUsage.Auto, VmaAllocation.HostAccessRandom);
    }

    private GpuBuffer createLocalBuffer(int capacity, Flag<GpuBuffer.Role> roles) {
        return createBuffer(capacity, roles.add(GpuBuffer.Role.TransferDst), VmaMemoryUsage.AutoPreferDevice, Flag.empty());
    }

    private GpuBuffer createStreamingBuffer(int capacity, Flag<GpuBuffer.Role> roles) {
        return createBuffer(capacity, roles.add(GpuBuffer.Role.TransferSrc), VmaMemoryUsage.AutoPreferHost, VmaAllocation.HostAccessSequentialWrite);
    }

    /* IMAGES */

    private VmaImage createImage(ImageInfo info, VmaMemoryUsage allocUsage, Flag<VmaAllocation> allocFlags) {
        ImageInfo copy = new ImageInfo(info);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkImageCreateInfo imgCreate = VkImageCreateInfo.calloc(stack)
                .sType$Default()
                .flags(VulkanEnums.instance.getImageCreateFlag(copy.getCreateFlags()))
                .imageType(copy.getType().getEnum(VulkanEnums.instance))
                .format(copy.getFormat().getEnum(VulkanEnums.instance))
                .samples(copy.getSamples())
                .mipLevels(copy.getMipLevels())
                .arrayLayers(copy.getArrayLayers())
                .usage(VulkanEnums.instance.getImageRoleFlag(copy.getRoles()))
                .tiling(copy.getTiling().getEnum(VulkanEnums.instance))
                .initialLayout(copy.getLayout().getEnum(VulkanEnums.instance))
                .sharingMode(SharingMode.Exclusive.getEnum());
            imgCreate.extent().set(copy.getSize().x, copy.getSize().y, copy.getSize().z);
            VmaAllocationCreateInfo allocCreate = VmaAllocationCreateInfo.calloc(stack)
                .usage(allocUsage.getEnum())
                .flags(allocFlags.bits());
            LongBuffer imgPtr = stack.mallocLong(1);
            PointerBuffer allocPtr = stack.mallocPointer(1);
            check(vmaCreateImage(allocator, imgCreate, allocCreate, imgPtr, allocPtr, null),
                    "Failed to create image.");
            return new VmaImage(imgPtr.get(0), allocPtr.get(0), copy);
        }
    }

    @Override
    public GpuImage createImage(ImageInfo info) {
        return createImage(info, VmaMemoryUsage.Auto, Flag.empty());
    }

    private class VmaBuffer implements GpuBuffer {

        private final long buffer, alloc;
        private final Flag<Role> roles;
        private final Flag<MemoryProp> memProps;
        private final DataBuffer mapping;
        private final int capacity;
        private final ResourceLifecycle lifecycle;

        public VmaBuffer(long buffer, long alloc, int capacity, Flag<Role> roles, Flag<VmaAllocation> allocFlags) {
            this.buffer = buffer;
            this.alloc = alloc;
            this.roles = roles;
            this.capacity = capacity;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                IntBuffer memPropBuf = stack.mallocInt(1);
                vmaGetAllocationMemoryProperties(allocator, alloc, memPropBuf);
                memProps = VulkanEnums.instance.getMemoryProps(memPropBuf.get(0));
                // Mapping an AUTO*-usage allocation that wasn't created with one of these
                // flags is undefined per VMA's contract, even if the memory type VMA chose
                // happens to also be host-visible.
                boolean hostAccessRequested = allocFlags.containsAny(VmaAllocation.HostAccessSequentialWrite, VmaAllocation.HostAccessRandom);
                if (hostAccessRequested && memProps.contains(MemoryProp.HostVisible)) {
                    PointerBuffer pmap = stack.mallocPointer(1);
                    vmaMapMemory(allocator, alloc, pmap);
                    mapping = new DataBuffer(MemoryUtil.memByteBuffer(pmap.get(0), capacity));
                } else {
                    mapping = null;
                }
            }
            this.lifecycle = new ResourceLifecycle(this, () -> vmaDestroyBuffer(allocator, buffer, alloc));
            VmaMemoryAllocator.this.lifecycle.addDependent(lifecycle);
        }

        @Override
        public void flushCache(CommandBuffer cmd) {
            if (mapping != null && !memProps.contains(MemoryProp.HostCoherent)) {
                vmaFlushAllocation(allocator, alloc, 0, mapping.capacity());
            }
        }

        @Override
        public long getHandle() {
            return buffer;
        }

        @Override
        public void invalidateCache(CommandBuffer cmd) {
            if (mapping != null && !memProps.contains(MemoryProp.HostCoherent)) {
                vmaInvalidateAllocation(allocator, alloc, 0, mapping.capacity());
            }
        }

        @Override
        public DataBuffer cache() {
            if (mapping == null) {
                throw new IllegalStateException("Memory mapping unavailable.");
            }
            return mapping;
        }

        @Override
        public int capacity() {
            return capacity;
        }

        @Override
        public int offset() {
            return 0;
        }

        @Override
        public Flag<Role> getRoles() {
            return roles;
        }

        @Override
        public Flag<MemoryProp> getMemoryProperties() {
            return memProps;
        }

        @Override
        public ResourceLifecycle getLifecycle() {
            return lifecycle;
        }

    }

    private class VmaImage implements GpuImage {

        private final long image;
        private final ImageInfo info;
        private final Flag<MemoryProp> memProps;
        private final ResourceLifecycle lifecycle;
        private Layout layout;
        // created with exclusive sharing, see createImage
        private final QueueOwnership ownership = new QueueOwnership(false);
        // whether the device can generate the mip levels, found when first asked
        private Boolean mipmapGeneration;

        public VmaImage(long image, long alloc, ImageInfo info) {
            this.image = image;
            this.info = info;
            this.layout = info.getLayout();
            try (MemoryStack stack = MemoryStack.stackPush()) {
                IntBuffer memPropBuf = stack.mallocInt(1);
                vmaGetAllocationMemoryProperties(allocator, alloc, memPropBuf);
                memProps = VulkanEnums.instance.getMemoryProps(memPropBuf.get(0));
            }
            lifecycle = new ResourceLifecycle(this, () -> vmaDestroyImage(allocator, image, alloc));
            VmaMemoryAllocator.this.lifecycle.addDependent(lifecycle);
        }

        @Override
        public long getHandle() {
            return image;
        }

        @Override
        public Type getType() {
            return info.getType();
        }

        @Override
        public Format getFormat() {
            return info.getFormat();
        }

        @Override
        public Layout getLayout() {
            return layout;
        }

        @Override
        public IntVector getSize() {
            return info.getSize();
        }

        @Override
        public int getSamples() {
            return info.getSamples();
        }

        @Override
        public int getMipLevels() {
            return info.getMipLevels();
        }

        @Override
        public int getArrayLayers() {
            return info.getArrayLayers();
        }

        @Override
        public Tiling getTiling() {
            return info.getTiling();
        }

        @Override
        public Flag<Role> getRoles() {
            return info.getRoles();
        }

        @Override
        public Flag<Create> getCreateFlags() {
            return info.getCreateFlags();
        }

        @Override
        public Flag<MemoryProp> getMemoryProperties() {
            return memProps;
        }

        @Override
        public void transitionLayout(CommandBuffer cmd, Layout layout) {
            ownership.acquire(cmd, this, this.layout);
            cmd.cmdTransitionLayout(this, this.layout, layout);
            this.layout = layout;
        }

        @Override
        public int getQueueFamily() {
            return ownership.getFamily();
        }

        @Override
        public void releaseOwnership(CommandBuffer cmd, int dstFamily) {
            ownership.release(cmd, this, layout, dstFamily);
        }

        @Override
        public boolean isMipmapGenerationSupported() {
            if (mipmapGeneration == null) {
                mipmapGeneration = isBlitMipmapGenerationSupported(device, this);
            }
            return mipmapGeneration;
        }

        @Override
        public ResourceLifecycle getLifecycle() {
            return lifecycle;
        }

    }

    /**
     * Tests whether the mip levels of {@code image} can be generated by blitting each level to the
     * next with linear filtering, as {@link com.jme3.vulkan.commands.VulkanCommandBuffer} does:
     * the image must be a single sampled, uncompressed color image that may be copied from and
     * to, and its format must support being blitted from, blitted to and filtered linearly with
     * the image's tiling.
     *
     * @param device device the image belongs to
     * @param image image to test
     * @return true if the image's mip levels can be generated by the device
     */
    public static boolean isBlitMipmapGenerationSupported(LogicalDevice<?> device, GpuImage image) {
        Format format = image.getFormat();
        if (image.getSamples() != 1 || format.isCompressed() || !format.getAspects().isColor()
                || !image.getRoles().contains(Flag.of(GpuImage.Role.TransferSrc, GpuImage.Role.TransferDst))) {
            return false;
        }
        return device.getPhysicalDevice().findSupportedFormat(image.getTiling(),
                Flag.of(FormatFeature.BlitSrc, FormatFeature.BlitDst, FormatFeature.SampledImageFilterLinear),
                format).isPresent();
    }

}
