package com.jme3.vulkan.pass;

import com.jme3.util.AbstractNativeBuilder;
import com.jme3.util.destruction.Destructable;
import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.vulkan.commands.VulkanCommandBuffer;
import com.jme3.vulkan.devices.LogicalDevice;
import com.jme3.formats.Format;
import com.jme3.pipeline.PipelineBindPoint;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;

import java.nio.LongBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

import static com.jme3.vulkan.VulkanUtils.check;
import static org.lwjgl.vulkan.VK10.*;

/**
 * Vulkan render pass: attachments, subpasses using them, and dependencies between the subpasses.
 *
 * <p>A render pass is created by its {@link Builder}, usually through {@link #build(LogicalDevice,
 * Consumer)}, and lives until it or its device is destroyed. Commands render within a pass between
 * {@link #begin} and {@link #end(VulkanCommandBuffer)}.
 */
public class RenderPass implements Destructable {

    private final LogicalDevice<?> device;
    private long object = VK_NULL_HANDLE;
    private ResourceLifecycle lifecycle;
    private final List<Attachment> attachments = new ArrayList<>();
    private final List<Subpass> subpasses = new ArrayList<>();
    private final List<SubpassDependency> dependencies = new ArrayList<>();

    /**
     * Creates a render pass that is not built yet.
     *
     * @param device logical device
     */
    public RenderPass(LogicalDevice<?> device) {
        this.device = device;
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

    /**
     * Returns the render pass handle.
     *
     * @return {@code VkRenderPass} handle, or {@code VK_NULL_HANDLE} if not built
     */
    public long getHandle() {
        return object;
    }

    /**
     * Begins this render pass, rendering to all of {@code framebuffer}, with commands recorded
     * inline.
     *
     * @param cmd command buffer to record to
     * @param framebuffer handle of the VkFramebuffer to render to, compatible with this pass
     * @param width width of the framebuffer
     * @param height height of the framebuffer
     */
    public void begin(VulkanCommandBuffer cmd, long framebuffer, int width, int height) {
        begin(cmd, framebuffer, width, height, true);
    }

    /**
     * Begins this render pass, rendering to all of {@code framebuffer}.
     *
     * @param cmd command buffer to record to
     * @param framebuffer handle of the VkFramebuffer to render to, compatible with this pass
     * @param width width of the framebuffer
     * @param height height of the framebuffer
     * @param commandsInline true if the subpass's commands are recorded in {@code cmd}, false
     *                       if they are recorded in secondary command buffers
     */
    public void begin(VulkanCommandBuffer cmd, long framebuffer, int width, int height, boolean commandsInline) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkClearValue.Buffer clear = VkClearValue.calloc(attachments.size(), stack);
            for (Attachment a : attachments) {
                VkClearValue clr = clear.get();
                clr.color().float32(a.getClearColor().toBuffer(stack));
                clr.depthStencil().set(a.getClearDepth(), a.getClearStencil());
            }
            clear.flip();
            VkRenderPassBeginInfo begin = VkRenderPassBeginInfo.calloc(stack)
                    .sType(VK_STRUCTURE_TYPE_RENDER_PASS_BEGIN_INFO)
                    .renderPass(object)
                    .framebuffer(framebuffer)
                    .clearValueCount(clear.limit())
                    .pClearValues(clear);
            begin.renderArea().offset().set(0, 0);
            begin.renderArea().extent().set(width, height);
            vkCmdBeginRenderPass(cmd.getBuffer(), begin, commandsInline ? VK_SUBPASS_CONTENTS_INLINE : VK_SUBPASS_CONTENTS_SECONDARY_COMMAND_BUFFERS);
        }
    }

    /**
     * Moves to the next subpass, with inline commands.
     *
     * @param cmd command buffer recording the pass
     */
    public void nextSubpass(VulkanCommandBuffer cmd) {
        nextSubpass(cmd, true);
    }

    /**
     * Moves to the next subpass.
     *
     * @param cmd command buffer recording the pass
     * @param inline true if the subpass's commands are recorded inline, false if in secondary
     *     command buffers
     */
    public void nextSubpass(VulkanCommandBuffer cmd, boolean inline) {
        vkCmdNextSubpass(cmd.getBuffer(), inline ? VK_SUBPASS_CONTENTS_INLINE : VK_SUBPASS_CONTENTS_SECONDARY_COMMAND_BUFFERS);
    }

    /**
     * Ends the render pass.
     *
     * @param cmd command buffer recording the pass
     */
    public void end(VulkanCommandBuffer cmd) {
        vkCmdEndRenderPass(cmd.getBuffer());
    }

    /**
     * Returns a subpass.
     *
     * @param i subpass index
     * @return subpass
     */
    public Subpass getSubpass(int i) {
        return subpasses.get(i);
    }

    /**
     * Returns the device of the render pass.
     *
     * @return logical device
     */
    public LogicalDevice getDevice() {
        return device;
    }

    /**
     * Returns the attachments.
     *
     * @return unmodifiable list of attachments
     */
    public List<Attachment> getAttachments() {
        return Collections.unmodifiableList(attachments);
    }

    /**
     * Returns the subpasses.
     *
     * @return unmodifiable list of subpasses
     */
    public List<Subpass> getSubpasses() {
        return Collections.unmodifiableList(subpasses);
    }

    /**
     * Returns the subpass dependencies.
     *
     * @return unmodifiable list of dependencies
     */
    public List<SubpassDependency> getDependencies() {
        return Collections.unmodifiableList(dependencies);
    }

    /**
     * Tests whether framebuffers and pipelines of one pass can be used with another: both have
     * compatible attachments, subpasses and dependencies.
     *
     * @param pass render pass to compare with
     * @return true if compatible
     */
    public boolean isCompatible(RenderPass pass) {
        if (this == pass) {
            return true;
        }
        if (attachments.size() != pass.attachments.size()) {
            return false;
        }
        if (subpasses.size() != pass.subpasses.size()) {
            return false;
        }
        if (dependencies.size() != pass.dependencies.size()) {
            return false;
        }
        for (int i = 0; i < attachments.size(); i++) {
            if (!attachments.get(i).isCompatible(pass.attachments.get(i))) {
                return false;
            }
        }
        for (int i = 0; i < subpasses.size(); i++) {
            if (!subpasses.get(i).isCompatible(pass.subpasses.get(i))) {
                return false;
            }
        }
        for (int i = 0; i < dependencies.size(); i++) {
            if (!dependencies.get(i).isCompatible(pass.dependencies.get(i))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Creates and builds a render pass.
     *
     * @param device logical device
     * @param config configures the builder
     * @return built render pass
     */
    public static RenderPass build(LogicalDevice<?> device, Consumer<Builder> config) {
        Builder b = new RenderPass(device).new Builder();
        config.accept(b);
        return b.build();
    }

    /**
     * Creates and builds a render pass starting from copies of another pass's attachments,
     * subpasses and dependencies.
     *
     * @param device logical device
     * @param base render pass to copy
     * @param config configures the builder
     * @return built render pass
     */
    public static RenderPass build(LogicalDevice<?> device, RenderPass base, Consumer<Builder> config) {
        Builder b = new RenderPass(device).new Builder(base);
        config.accept(b);
        return b.build();
    }

    /**
     * Builds the render pass from the attachments, subpasses and dependencies created through it.
     */
    public class Builder extends AbstractNativeBuilder<RenderPass> {

        /**
         * Creates a builder for an empty render pass.
         */
        public Builder() {}

        /**
         * Creates a builder starting from copies of another pass's attachments, subpasses and
         * dependencies.
         *
         * @param base render pass to copy
         */
        public Builder(RenderPass base) {
            for (Attachment a : base.attachments) {
                attachments.add(new Attachment(attachments.size(), a));
            }
            for (Subpass s : base.subpasses) {
                subpasses.add(new Subpass(RenderPass.this, subpasses.size(), s, attachments));
            }
            for (SubpassDependency d : base.dependencies) {
                dependencies.add(new SubpassDependency(d, subpasses));
            }
        }

        @Override
        protected RenderPass construct() {
            VkRenderPassCreateInfo create = VkRenderPassCreateInfo.calloc(stack)
                    .sType(VK_STRUCTURE_TYPE_RENDER_PASS_CREATE_INFO);
            if (!attachments.isEmpty()) {
                VkAttachmentDescription.Buffer buf = VkAttachmentDescription.calloc(attachments.size(), stack);
                for (Attachment a : attachments) {
                    a.fillStruct(buf.get());
                }
                create.pAttachments(buf.flip());
            }
            if (!subpasses.isEmpty()) {
                VkSubpassDescription.Buffer buf = VkSubpassDescription.calloc(subpasses.size(), stack);
                for (Subpass s : subpasses) {
                    s.fillStruct(stack, buf.get());
                }
                create.pSubpasses(buf.flip());
            }
            if (!dependencies.isEmpty()) {
                VkSubpassDependency.Buffer buf = VkSubpassDependency.calloc(dependencies.size(), stack);
                for (SubpassDependency d : dependencies) {
                    d.fillStruct(buf.get());
                }
                create.pDependencies(buf.flip());
            }
            LongBuffer idBuf = stack.mallocLong(1);
            check(vkCreateRenderPass(device.getHandle(), create, null, idBuf), "Failed to create render pass.");
            object = idBuf.get(0);
            VkDevice deviceHandle = device.getHandle();
            long handle = object;
            lifecycle = new ResourceLifecycle(RenderPass.this, () -> vkDestroyRenderPass(deviceHandle, handle, null));
            device.getLifecycle().addDependent(lifecycle);
            return RenderPass.this;
        }

        /**
         * Creates an attachment.
         *
         * @param format format of the attachment
         * @param samples samples per pixel
         * @return new attachment
         */
        public Attachment createAttachment(Format format, int samples) {
            Attachment a = new Attachment(attachments.size(), format, samples);
            attachments.add(a);
            return a;
        }

        /**
         * Creates and configures an attachment.
         *
         * @param format format of the attachment
         * @param samples samples per pixel
         * @param config configures the attachment
         * @return new attachment
         */
        public Attachment createAttachment(Format format, int samples, Consumer<Attachment> config) {
            Attachment a = createAttachment(format, samples);
            config.accept(a);
            return a;
        }

        /**
         * Returns an attachment.
         *
         * @param i attachment index
         * @return attachment
         */
        public Attachment getAttachment(int i) {
            return attachments.get(i);
        }

        /**
         * Returns and configures an attachment.
         *
         * @param i attachment index
         * @param config configures the attachment
         * @return attachment
         */
        public Attachment getAttachment(int i, Consumer<Attachment> config) {
            Attachment a = getAttachment(i);
            config.accept(a);
            return a;
        }

        /**
         * Returns the attachments.
         *
         * @return unmodifiable list of attachments
         */
        public List<Attachment> getAttachments() {
            return Collections.unmodifiableList(attachments);
        }

        /**
         * Creates a subpass.
         *
         * @param bindPoint pipeline bind point of the subpass
         * @return new subpass
         */
        public Subpass createSubpass(PipelineBindPoint bindPoint) {
            Subpass p = new Subpass(RenderPass.this, subpasses.size(), bindPoint);
            subpasses.add(p);
            return p;
        }

        /**
         * Creates and configures a subpass.
         *
         * @param bindPoint pipeline bind point of the subpass
         * @param config configures the subpass
         * @return new subpass
         */
        public Subpass createSubpass(PipelineBindPoint bindPoint, Consumer<Subpass> config) {
            Subpass p = createSubpass(bindPoint);
            config.accept(p);
            return p;
        }

        /**
         * Returns a subpass.
         *
         * @param i subpass index
         * @return subpass
         */
        public Subpass getSubpass(int i) {
            return subpasses.get(i);
        }

        /**
         * Returns and configures a subpass.
         *
         * @param i subpass index
         * @param config configures the subpass
         * @return subpass
         */
        public Subpass getSubpass(int i, Consumer<Subpass> config) {
            Subpass p = getSubpass(i);
            config.accept(p);
            return p;
        }

        /**
         * Returns the subpasses.
         *
         * @return unmodifiable list of subpasses
         */
        public List<Subpass> getSubpasses() {
            return Collections.unmodifiableList(subpasses);
        }

        /**
         * Creates a dependency between subpasses.
         *
         * @param src subpass depended on
         * @param dst dependent subpass
         * @return new dependency
         */
        public SubpassDependency createDependency(Subpass src, Subpass dst) {
            SubpassDependency d = new SubpassDependency(src, dst);
            dependencies.add(d);
            return d;
        }

        /**
         * Creates and configures a dependency between subpasses.
         *
         * @param src subpass depended on
         * @param dst dependent subpass
         * @param config configures the dependency
         * @return new dependency
         */
        public SubpassDependency createDependency(Subpass src, Subpass dst, Consumer<SubpassDependency> config) {
            SubpassDependency d = createDependency(src, dst);
            config.accept(d);
            return d;
        }

        /**
         * Returns a dependency.
         *
         * @param i dependency index
         * @return dependency
         */
        public SubpassDependency getDependency(int i) {
            return dependencies.get(i);
        }

        /**
         * Returns and configures a dependency.
         *
         * @param i dependency index
         * @param config configures the dependency
         * @return dependency
         */
        public SubpassDependency getDependency(int i, Consumer<SubpassDependency> config) {
            SubpassDependency d = getDependency(i);
            config.accept(d);
            return d;
        }

        /**
         * Returns the dependencies.
         *
         * @return unmodifiable list of dependencies
         */
        public List<SubpassDependency> getDependencies() {
            return Collections.unmodifiableList(dependencies);
        }

        /**
         * Returns the memory stack of the build.
         *
         * @return memory stack
         */
        public MemoryStack getStack() {
            return stack;
        }

    }

}
