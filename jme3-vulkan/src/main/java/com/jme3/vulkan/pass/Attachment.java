package com.jme3.vulkan.pass;

import com.jme3.math.ColorRGBA;
import com.jme3.vulkan.VulkanEnums;
import com.jme3.formats.Format;
import com.jme3.image.GpuImage;
import org.lwjgl.vulkan.VkAttachmentDescription;

/**
 * Attachment of a {@link RenderPass}: its format and sample count, how its contents are loaded and
 * stored, its layouts before and after the pass, and its clear values. Created by {@link
 * RenderPass.Builder#createAttachment(Format, int)}.
 */
public class Attachment {

    private final int position;
    private final Format format;
    private final int samples;
    private GpuImage.Load load = GpuImage.Load.DontCare;
    private GpuImage.Store store = GpuImage.Store.DontCare;
    private GpuImage.Load stencilLoad = GpuImage.Load.DontCare;
    private GpuImage.Store stencilStore = GpuImage.Store.DontCare;
    private GpuImage.Layout initialLayout = GpuImage.Layout.Undefined;
    private GpuImage.Layout finalLayout = GpuImage.Layout.General;
    private final ColorRGBA clearColor = ColorRGBA.Black.clone();
    private float clearDepth = 1f;
    private int clearStencil = 0;

    /**
     * Creates an attachment.
     *
     * @param position index of the attachment in its render pass
     * @param format format of the attachment
     * @param samples samples per pixel
     */
    protected Attachment(int position, Format format, int samples) {
        this.position = position;
        this.format = format;
        this.samples = samples;
    }

    /**
     * Creates a copy of an attachment.
     *
     * @param position index of the attachment in its render pass
     * @param base attachment to copy
     */
    protected Attachment(int position, Attachment base) {
        this.position = position;
        this.format = base.format;
        this.samples = base.samples;
        this.load = base.load;
        this.store = base.store;
        this.stencilLoad = base.stencilLoad;
        this.stencilStore = base.stencilStore;
        this.initialLayout = base.initialLayout;
        this.finalLayout = base.finalLayout;
    }

    /**
     * Creates a reference to this attachment, for use by a subpass.
     *
     * @param layout layout of the attachment during the subpass
     * @return new reference
     */
    public AttachmentReference createReference(GpuImage.Layout layout) {
        return new AttachmentReference(this, layout);
    }

    /**
     * Fills a Vulkan attachment description.
     *
     * @param struct struct to fill
     */
    public void fillStruct(VkAttachmentDescription struct) {
        struct.format(format.getEnum(VulkanEnums.instance))
                .samples(samples)
                .loadOp(load.getEnum(VulkanEnums.instance))
                .storeOp(store.getEnum(VulkanEnums.instance))
                .stencilLoadOp(stencilLoad.getEnum(VulkanEnums.instance))
                .stencilStoreOp(stencilStore.getEnum(VulkanEnums.instance))
                .initialLayout(initialLayout.getEnum(VulkanEnums.instance))
                .finalLayout(finalLayout.getEnum(VulkanEnums.instance));
    }

    /**
     * Sets how the contents are loaded at the start of the pass.
     *
     * @param load load operation
     */
    public void setLoad(GpuImage.Load load) {
        this.load = load;
    }

    /**
     * Sets how the stencil contents are loaded at the start of the pass.
     *
     * @param stencilLoad load operation
     */
    public void setStencilLoad(GpuImage.Load stencilLoad) {
        this.stencilLoad = stencilLoad;
    }

    /**
     * Sets how the contents are stored at the end of the pass.
     *
     * @param store store operation
     */
    public void setStore(GpuImage.Store store) {
        this.store = store;
    }

    /**
     * Sets how the stencil contents are stored at the end of the pass.
     *
     * @param stencilStore store operation
     */
    public void setStencilStore(GpuImage.Store stencilStore) {
        this.stencilStore = stencilStore;
    }

    /**
     * Sets the layout of the image when the pass begins.
     *
     * @param initialLayout initial layout
     */
    public void setInitialLayout(GpuImage.Layout initialLayout) {
        this.initialLayout = initialLayout;
    }

    /**
     * Sets the layout the image is transitioned to when the pass ends.
     *
     * @param finalLayout final layout
     */
    public void setFinalLayout(GpuImage.Layout finalLayout) {
        this.finalLayout = finalLayout;
    }

    /**
     * Sets the color the attachment is cleared to.
     *
     * @param color clear color, which is copied
     */
    public void setClearColor(ColorRGBA color) {
        this.clearColor.set(color);
    }

    /**
     * Sets the depth the attachment is cleared to.
     *
     * @param clearDepth clear depth
     */
    public void setClearDepth(float clearDepth) {
        this.clearDepth = clearDepth;
    }

    /**
     * Sets the stencil value the attachment is cleared to.
     *
     * @param clearStencil clear stencil value
     */
    public void setClearStencil(int clearStencil) {
        this.clearStencil = clearStencil;
    }

    /**
     * Returns the index of the attachment in its render pass.
     *
     * @return attachment index
     */
    public int getPosition() {
        return position;
    }

    /**
     * Returns the format.
     *
     * @return format
     */
    public Format getFormat() {
        return format;
    }

    /**
     * Returns the samples per pixel.
     *
     * @return sample count
     */
    public int getSamples() {
        return samples;
    }

    /**
     * Returns the load operation.
     *
     * @return load operation
     */
    public GpuImage.Load getLoad() {
        return load;
    }

    /**
     * Returns the stencil load operation.
     *
     * @return stencil load operation
     */
    public GpuImage.Load getStencilLoad() {
        return stencilLoad;
    }

    /**
     * Returns the store operation.
     *
     * @return store operation
     */
    public GpuImage.Store getStore() {
        return store;
    }

    /**
     * Returns the stencil store operation.
     *
     * @return stencil store operation
     */
    public GpuImage.Store getStencilStore() {
        return stencilStore;
    }

    /**
     * Returns the initial layout.
     *
     * @return initial layout
     */
    public GpuImage.Layout getInitialLayout() {
        return initialLayout;
    }

    /**
     * Returns the final layout.
     *
     * @return final layout
     */
    public GpuImage.Layout getFinalLayout() {
        return finalLayout;
    }

    /**
     * Returns the clear color.
     *
     * @return clear color
     */
    public ColorRGBA getClearColor() {
        return clearColor;
    }

    /**
     * Returns the clear depth.
     *
     * @return clear depth
     */
    public float getClearDepth() {
        return clearDepth;
    }

    /**
     * Returns the clear stencil value.
     *
     * @return clear stencil value
     */
    public int getClearStencil() {
        return clearStencil;
    }

    /**
     * Tests compatibility with another attachment: same position, format and sample count.
     *
     * @param a attachment to compare with
     * @return true if compatible
     */
    public boolean isCompatible(Attachment a) {
        return position == a.position && format == a.format && samples == a.samples;
    }

}
