package com.jme3.vulkan.pass;

import com.jme3.vulkan.VulkanEnums;
import com.jme3.pipeline.Access;
import com.jme3.pipeline.PipelineStage;
import com.jme3.util.Flag;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkSubpassDependency;

import java.util.List;

/**
 * Immutable definition of a render pass dependency.
 */
public class SubpassDependency {

    private final Subpass srcSubpass, dstSubpass;
    private Flag<PipelineStage> srcStageMask, dstStageMask;
    private Flag<Access> srcAccessMask, dstAccessMask;

    /**
     * Creates a dependency.
     *
     * @param srcSubpass subpass depended on, or null for commands outside the pass
     * @param dstSubpass dependent subpass, or null for commands outside the pass
     */
    protected SubpassDependency(Subpass srcSubpass, Subpass dstSubpass) {
        this.srcSubpass = srcSubpass;
        this.dstSubpass = dstSubpass;
    }

    /**
     * Creates a copy of a dependency, referring to the corresponding subpasses of a new render
     * pass.
     *
     * @param base dependency to copy
     * @param subpasses subpasses of the new render pass
     */
    protected SubpassDependency(SubpassDependency base, List<Subpass> subpasses) {
        srcSubpass = base.srcSubpass != null ? subpasses.get(base.srcSubpass.getPosition()) : null;
        dstSubpass = base.dstSubpass != null ? subpasses.get(base.dstSubpass.getPosition()) : null;
        this.srcStageMask = base.srcStageMask;
        this.srcAccessMask = base.srcAccessMask;
        this.dstStageMask = base.dstStageMask;
        this.dstAccessMask = base.dstAccessMask;
    }

    /**
     * Fills a Vulkan subpass dependency.
     *
     * @param struct struct to fill
     */
    public void fillStruct(VkSubpassDependency struct) {
        struct.srcSubpass(srcSubpass != null ? srcSubpass.getPosition() : VK10.VK_SUBPASS_EXTERNAL)
                .dstSubpass(dstSubpass != null ? dstSubpass.getPosition() : VK10.VK_SUBPASS_EXTERNAL)
                .srcStageMask(VulkanEnums.instance.getPipelineStageFlag(srcStageMask))
                .srcAccessMask(VulkanEnums.instance.getAccessFlag(srcAccessMask))
                .dstStageMask(VulkanEnums.instance.getPipelineStageFlag(dstStageMask))
                .dstAccessMask(VulkanEnums.instance.getAccessFlag(dstAccessMask));
    }

    /**
     * Sets the source stages.
     *
     * @param srcStageMask pipeline stages
     */
    public void setSrcStageMask(Flag<PipelineStage> srcStageMask) {
        this.srcStageMask = srcStageMask;
    }

    /**
     * Sets the source accesses.
     *
     * @param srcAccessMask access types
     */
    public void setSrcAccessMask(Flag<Access> srcAccessMask) {
        this.srcAccessMask = srcAccessMask;
    }

    /**
     * Sets the destination stages.
     *
     * @param dstStageMask pipeline stages
     */
    public void setDstStageMask(Flag<PipelineStage> dstStageMask) {
        this.dstStageMask = dstStageMask;
    }

    /**
     * Sets the destination accesses.
     *
     * @param dstAccessMask access types
     */
    public void setDstAccessMask(Flag<Access> dstAccessMask) {
        this.dstAccessMask = dstAccessMask;
    }

    /**
     * Returns the subpass depended on.
     *
     * @return source subpass, or null if external
     */
    public Subpass getSrcSubpass() {
        return srcSubpass;
    }

    /**
     * Returns the dependent subpass.
     *
     * @return destination subpass, or null if external
     */
    public Subpass getDstSubpass() {
        return dstSubpass;
    }

    /**
     * Returns the source stages.
     *
     * @return pipeline stages
     */
    public Flag<PipelineStage> getSrcStageMask() {
        return srcStageMask;
    }

    /**
     * Returns the source accesses.
     *
     * @return access types
     */
    public Flag<Access> getSrcAccessMask() {
        return srcAccessMask;
    }

    /**
     * Returns the destination stages.
     *
     * @return pipeline stages
     */
    public Flag<PipelineStage> getDstStageMask() {
        return dstStageMask;
    }

    /**
     * Returns the destination accesses.
     *
     * @return access types
     */
    public Flag<Access> getDstAccessMask() {
        return dstAccessMask;
    }

    /**
     * Tests whether the source is outside the render pass.
     *
     * @return true if external
     */
    public boolean isSourceExternal() {
        return srcSubpass == null;
    }

    /**
     * Tests whether the destination is outside the render pass.
     *
     * @return true if external
     */
    public boolean isDestinationExternal() {
        return dstSubpass == null;
    }

    /**
     * Tests compatibility with another dependency: same subpasses, stages and accesses.
     *
     * @param dependency dependency to compare with
     * @return true if compatible
     */
    public boolean isCompatible(SubpassDependency dependency) {
        return srcSubpass.getPosition() == dependency.srcSubpass.getPosition()
            && dstSubpass.getPosition() == dependency.dstSubpass.getPosition()
            && srcStageMask == dependency.srcStageMask
            && srcAccessMask == dependency.srcAccessMask
            && dstStageMask == dependency.dstStageMask
            && dstAccessMask == dependency.dstAccessMask;
    }

}
