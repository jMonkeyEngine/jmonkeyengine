package com.jme3.vulkan.pass;

import com.jme3.vulkan.VulkanEnums;
import com.jme3.pipeline.PipelineBindPoint;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkAttachmentReference;
import org.lwjgl.vulkan.VkSubpassDescription;

import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

/**
 * Immutable definition of a subpass within a render pass.
 */
public class Subpass {

    private final RenderPass pass;
    private final int position;
    private final PipelineBindPoint bindPoint;
    private final List<AttachmentReference> color = new ArrayList<>();
    private final List<AttachmentReference> input = new ArrayList<>();
    private final List<AttachmentReference> resolve = new ArrayList<>();
    private final List<AttachmentReference> preserve = new ArrayList<>();
    private AttachmentReference depthStencil;

    /**
     * Creates a subpass.
     *
     * @param pass render pass of the subpass
     * @param position index of the subpass in its render pass
     * @param bindPoint pipeline bind point
     */
    protected Subpass(RenderPass pass, int position, PipelineBindPoint bindPoint) {
        this.pass = pass;
        this.position = position;
        this.bindPoint = bindPoint;
    }

    /**
     * Creates a copy of a subpass, referring to the corresponding attachments of a new render pass.
     *
     * @param pass render pass of the subpass
     * @param position index of the subpass in its render pass
     * @param base subpass to copy
     * @param attachments attachments of the new render pass
     */
    protected Subpass(RenderPass pass, int position, Subpass base, List<Attachment> attachments) {
        this.pass = pass;
        this.position = position;
        this.bindPoint = base.bindPoint;
        transferRefs(base.color, color, attachments);
        transferRefs(base.input, input, attachments);
        transferRefs(base.resolve, resolve, attachments);
        transferRefs(base.preserve, preserve, attachments);
        if (base.depthStencil != null) {
            if (!base.depthStencil.isUnused()) {
                depthStencil = attachments.get(base.depthStencil.getAttachment().getPosition())
                        .createReference(base.depthStencil.getLayout());
            } else {
                depthStencil = AttachmentReference.unused(base.depthStencil.getLayout());
            }
        }
    }

    @Override
    public int hashCode() {
        return Objects.hash(pass, position);
    }

    private void transferRefs(List<AttachmentReference> srcRefs, List<AttachmentReference> dstRefs, List<Attachment> attachments) {
        for (AttachmentReference r : srcRefs) {
            if (!r.isUnused()) {
                dstRefs.add(attachments.get(r.getAttachment().getPosition()).createReference(r.getLayout()));
            } else {
                dstRefs.add(AttachmentReference.unused(r.getLayout()));
            }
        }
    }

    /**
     * Fills a Vulkan subpass description.
     *
     * @param stack memory stack to allocate the attachment references on
     * @param struct struct to fill
     */
    public void fillStruct(MemoryStack stack, VkSubpassDescription struct) {
        struct.pipelineBindPoint(bindPoint.getEnum(VulkanEnums.instance));
        if (!color.isEmpty()) {
            struct.colorAttachmentCount(color.size());
            struct.pColorAttachments(getColorReferences(stack));
        }
        if (depthStencil != null) {
            struct.pDepthStencilAttachment(getDepthStencil(stack));
        }
        if (!input.isEmpty()) {
            struct.pInputAttachments(getInputReferences(stack));
        }
        if (!resolve.isEmpty()) {
            struct.pResolveAttachments(getResolveReferences(stack));
        }
        if (!preserve.isEmpty()) {
            struct.pPreserveAttachments(getPreserveIndices(stack));
        }
    }

    /**
     * Adds a color attachment.
     *
     * @param ref attachment reference
     */
    public void addColorAttachment(AttachmentReference ref) {
        color.add(ref);
    }

    /**
     * Adds an input attachment.
     *
     * @param ref attachment reference
     */
    public void addInputAttachment(AttachmentReference ref) {
        input.add(ref);
    }

    /**
     * Adds a resolve attachment.
     *
     * @param ref attachment reference
     */
    public void addResolveAttachment(AttachmentReference ref) {
        resolve.add(ref);
    }

    /**
     * Adds an attachment whose contents the subpass preserves.
     *
     * @param ref attachment reference
     */
    public void addPreserveAttachment(AttachmentReference ref) {
        preserve.add(ref);
    }

    /**
     * Sets the depth-stencil attachment.
     *
     * @param depthStencil attachment reference, or null for none
     */
    public void setDepthStencilAttachment(AttachmentReference depthStencil) {
        this.depthStencil = depthStencil;
    }

    /**
     * Returns the render pass of the subpass.
     *
     * @return render pass
     */
    public RenderPass getPass() {
        return pass;
    }

    /**
     * Returns the depth-stencil attachment.
     *
     * @return attachment reference, or null
     */
    public AttachmentReference getDepthStencil() {
        return depthStencil;
    }

    /**
     * Returns the color attachments.
     *
     * @return color attachment references
     */
    public List<AttachmentReference> getColor() {
        return color;
    }

    /**
     * Returns the input attachments.
     *
     * @return input attachment references
     */
    public List<AttachmentReference> getInput() {
        return input;
    }

    /**
     * Returns the resolve attachments.
     *
     * @return resolve attachment references
     */
    public List<AttachmentReference> getResolve() {
        return resolve;
    }

    /**
     * Returns the preserved attachments.
     *
     * @return preserved attachment references
     */
    public List<AttachmentReference> getPreserve() {
        return preserve;
    }

    /**
     * Creates a Vulkan reference to the depth-stencil attachment.
     *
     * @param stack memory stack to allocate on
     * @return attachment reference struct
     */
    public VkAttachmentReference getDepthStencil(MemoryStack stack) {
        VkAttachmentReference ref = VkAttachmentReference.calloc(stack);
        depthStencil.fillStruct(ref);
        return ref;
    }

    private VkAttachmentReference.Buffer getReferenceBuffer(MemoryStack stack, Collection<AttachmentReference> refs) {
        VkAttachmentReference.Buffer att = VkAttachmentReference.calloc(color.size(), stack);
        for (AttachmentReference ref : refs) {
            ref.fillStruct(att.get());
        }
        return att.flip();
    }

    /**
     * Creates Vulkan references to the color attachments.
     *
     * @param stack memory stack to allocate on
     * @return attachment reference structs
     */
    public VkAttachmentReference.Buffer getColorReferences(MemoryStack stack) {
        return getReferenceBuffer(stack, color);
    }

    /**
     * Creates Vulkan references to the input attachments.
     *
     * @param stack memory stack to allocate on
     * @return attachment reference structs
     */
    public VkAttachmentReference.Buffer getInputReferences(MemoryStack stack) {
        return getReferenceBuffer(stack, input);
    }

    /**
     * Creates Vulkan references to the resolve attachments.
     *
     * @param stack memory stack to allocate on
     * @return attachment reference structs
     */
    public VkAttachmentReference.Buffer getResolveReferences(MemoryStack stack) {
        return getReferenceBuffer(stack, resolve);
    }

    /**
     * Returns the indices of the preserved attachments.
     *
     * @param stack memory stack to allocate on
     * @return attachment indices
     */
    public IntBuffer getPreserveIndices(MemoryStack stack) {
        IntBuffer indices = stack.mallocInt(preserve.size());
        for (AttachmentReference ref : preserve) {
            indices.put(ref.getAttachmentPosition());
        }
        indices.flip();
        return indices;
    }

    /**
     * Returns the index of the subpass in its render pass.
     *
     * @return subpass index
     */
    public int getPosition() {
        return position;
    }

    /**
     * Returns the pipeline bind point.
     *
     * @return bind point
     */
    public PipelineBindPoint getBindPoint() {
        return bindPoint;
    }

    /**
     * Tests whether the subpass has a depth-stencil attachment.
     *
     * @return true if it has one
     */
    public boolean hasDepthStencil() {
        return depthStencil != null;
    }

    /**
     * Tests compatibility with another subpass: same bind point and compatible attachment
     * references.
     *
     * @param pass subpass to compare with
     * @return true if compatible
     */
    public boolean isCompatible(Subpass pass) {
        return bindPoint == pass.bindPoint
            && hasDepthStencil() == pass.hasDepthStencil()
            && (!hasDepthStencil() || depthStencil.isCompatible(pass.depthStencil))
            && compareReferenceLists(color, pass.color)
            && compareReferenceLists(input, pass.input)
            && compareReferenceLists(resolve, pass.resolve)
            && compareReferenceLists(preserve, pass.preserve);
    }

    private boolean compareReferenceLists(List<AttachmentReference> list1, List<AttachmentReference> list2) {
        int lower = Math.min(list1.size(), list2.size());
        int higher = Math.max(list1.size(), list2.size());
        for (int i = 0; i < lower; i++) {
            if (!list1.get(i).isCompatible(list2.get(i))) {
                return false;
            }
        }
        for (int i = lower; i < higher; i++) {
            if (i < list1.size()) {
                if (!list1.get(i).isUnused()) {
                    return false;
                }
            } else if (!list2.get(i).isUnused()) {
                return false;
            }
        }
        return true;
    }

}
