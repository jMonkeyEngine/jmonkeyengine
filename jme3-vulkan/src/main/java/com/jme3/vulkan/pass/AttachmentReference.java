package com.jme3.vulkan.pass;

import com.jme3.vulkan.VulkanEnums;
import com.jme3.image.GpuImage;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkAttachmentReference;

/**
 * Immutable reference to an {@link Attachment}.
 */
public class AttachmentReference {

    private final Attachment attachment;
    private final GpuImage.Layout layout;

    /**
     * Creates a reference.
     *
     * @param attachment attachment referred to, or null if unused
     * @param layout layout of the attachment during the subpass
     */
    protected AttachmentReference(Attachment attachment, GpuImage.Layout layout) {
        this.attachment = attachment;
        this.layout = layout;
    }

    /**
     * Fills a Vulkan attachment reference.
     *
     * @param struct struct to fill
     */
    public void fillStruct(VkAttachmentReference struct) {
        struct.attachment(getAttachmentPosition())
                .layout(layout.getEnum(VulkanEnums.instance));
    }

    /**
     * Returns the attachment referred to.
     *
     * @return attachment, or null if unused
     */
    public Attachment getAttachment() {
        return attachment;
    }

    /**
     * Returns the layout during the subpass.
     *
     * @return image layout
     */
    public GpuImage.Layout getLayout() {
        return layout;
    }

    /**
     * Returns the index of the attachment referred to.
     *
     * @return attachment index, or {@code VK_ATTACHMENT_UNUSED}
     */
    public int getAttachmentPosition() {
        return attachment != null ? attachment.getPosition() : VK10.VK_ATTACHMENT_UNUSED;
    }

    /**
     * Tests whether the reference is unused.
     *
     * @return true if no attachment is referred to
     */
    public boolean isUnused() {
        return attachment == null;
    }

    /**
     * Tests compatibility with another reference.
     *
     * @param ref reference to compare with
     * @return true if compatible
     */
    public boolean isCompatible(AttachmentReference ref) {
        return isUnused() == ref.isUnused() && (isUnused() || attachment.isCompatible(ref.attachment)) && layout == ref.layout;
    }

    /**
     * Creates an unused reference.
     *
     * @param layout layout of the reference
     * @return new reference
     */
    public static AttachmentReference unused(GpuImage.Layout layout) {
        return new AttachmentReference(null, layout);
    }

}
