package com.jme3.vulkan.pass;

import com.jme3.math.ColorRGBA;
import com.jme3.vulkan.VulkanEnums;
import com.jme3.formats.Format;
import com.jme3.image.GpuImage;
import org.lwjgl.vulkan.VkAttachmentDescription;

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

    protected Attachment(int position, Format format, int samples) {
        this.position = position;
        this.format = format;
        this.samples = samples;
    }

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

    public AttachmentReference createReference(GpuImage.Layout layout) {
        return new AttachmentReference(this, layout);
    }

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

    public void setLoad(GpuImage.Load load) {
        this.load = load;
    }

    public void setStencilLoad(GpuImage.Load stencilLoad) {
        this.stencilLoad = stencilLoad;
    }

    public void setStore(GpuImage.Store store) {
        this.store = store;
    }

    public void setStencilStore(GpuImage.Store stencilStore) {
        this.stencilStore = stencilStore;
    }

    public void setInitialLayout(GpuImage.Layout initialLayout) {
        this.initialLayout = initialLayout;
    }

    public void setFinalLayout(GpuImage.Layout finalLayout) {
        this.finalLayout = finalLayout;
    }

    public void setClearColor(ColorRGBA color) {
        this.clearColor.set(color);
    }

    public void setClearDepth(float clearDepth) {
        this.clearDepth = clearDepth;
    }

    public void setClearStencil(int clearStencil) {
        this.clearStencil = clearStencil;
    }

    public int getPosition() {
        return position;
    }

    public Format getFormat() {
        return format;
    }

    public int getSamples() {
        return samples;
    }

    public GpuImage.Load getLoad() {
        return load;
    }

    public GpuImage.Load getStencilLoad() {
        return stencilLoad;
    }

    public GpuImage.Store getStore() {
        return store;
    }

    public GpuImage.Store getStencilStore() {
        return stencilStore;
    }

    public GpuImage.Layout getInitialLayout() {
        return initialLayout;
    }

    public GpuImage.Layout getFinalLayout() {
        return finalLayout;
    }

    public ColorRGBA getClearColor() {
        return clearColor;
    }

    public float getClearDepth() {
        return clearDepth;
    }

    public int getClearStencil() {
        return clearStencil;
    }

    public boolean isCompatible(Attachment a) {
        return position == a.position && format == a.format && samples == a.samples;
    }

}
