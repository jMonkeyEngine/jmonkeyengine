package com.jme3.image;

import com.jme3.commands.CommandBuffer;

/**
 * Tracks which queue family owns an {@link GpuImage}, and transfers the ownership between
 * families, for the image to delegate {@link GpuImage#getQueueFamily()},
 * {@link GpuImage#releaseOwnership(CommandBuffer, int)} and the ownership check of
 * {@link GpuImage#transitionLayout(CommandBuffer, GpuImage.Layout)} to.
 * <p>
 * An image created with exclusive sharing belongs to one queue family at a time. It is owned by
 * no family until a command buffer first {@link #acquire acquires} it, which takes it for the
 * command buffer's family. Moving it to another family while keeping its contents takes two
 * barriers that must match: a release recorded on a queue of the owning family, then an acquire
 * recorded on a queue of the new family. Contents that are discarded anyway, i.e. images in
 * {@link GpuImage.Layout#Undefined}, are taken by the new family without a transfer.
 * <p>
 * Images shared concurrently between families are never transferred, and report no owner.
 * <p>
 * Not thread-safe, like the layout an image tracks along with it.
 */
public final class QueueOwnership {

    /**
     * Family of an image no family owns, the same value as Vulkan's
     * {@code VK_QUEUE_FAMILY_IGNORED}.
     */
    public static final int NONE = -1;

    private final boolean concurrent;
    private int family = NONE;
    // family the owner released the image to, which must acquire it next
    private int releasedTo = NONE;

    /**
     * Creates ownership state, initially owned by no family.
     *
     * @param concurrent true if the image is shared concurrently between queue families,
     *                   so it never changes owner
     */
    public QueueOwnership(boolean concurrent) {
        this.concurrent = concurrent;
    }

    /**
     * Returns the owning queue family.
     *
     * @return family owning the image, or {@link #NONE} if none does yet, or if the
     *         image is shared concurrently
     */
    public int getFamily() {
        return family;
    }

    /**
     * Returns the family the image was released to.
     *
     * @return family the image was released to and has not acquired it yet, or {@link #NONE}
     */
    public int getReleasedTo() {
        return releasedTo;
    }

    /**
     * Tests whether the image is shared concurrently.
     *
     * @return true if the image is shared concurrently between queue families
     */
    public boolean isConcurrent() {
        return concurrent;
    }

    /**
     * Takes ownership of {@code image} for the family of {@code cmd}, before {@code cmd} uses it,
     * recording the acquiring half of a transfer if another family owns it. The other family
     * must have {@link #release released} it to this family, with a command buffer submitted
     * before {@code cmd} is recorded, so {@code cmd} waits for the release.
     *
     * @param cmd command buffer about to use {@code image}
     * @param image image this tracks
     * @param layout layout {@code image} is in
     * @throws IllegalStateException if another family owns the image and has not released it to
     *                               the family of {@code cmd}, or the owning family released it
     *                               to another family
     */
    public void acquire(CommandBuffer cmd, GpuImage image, GpuImage.Layout layout) {
        if (concurrent) {
            return;
        }
        int cmdFamily = cmd.getQueueFamily();
        if (family == NONE) {
            family = cmdFamily;
            return;
        }
        if (releasedTo == NONE) {
            if (family == cmdFamily) {
                return;
            }
            if (layout == GpuImage.Layout.Undefined) {
                // the contents are discarded, so they need not be transferred
                family = cmdFamily;
                return;
            }
            throw new IllegalStateException(image + " is owned by queue family " + family
                    + ", so it must be released to queue family " + cmdFamily
                    + " by a command buffer of family " + family + " before family " + cmdFamily + " uses it.");
        }
        if (releasedTo != cmdFamily) {
            throw new IllegalStateException(image + " was released by queue family " + family
                    + " to queue family " + releasedTo + ", so family " + cmdFamily + " cannot use it.");
        }
        cmd.cmdTransitionLayout(image, layout, layout, family, cmdFamily);
        family = cmdFamily;
        releasedTo = NONE;
    }

    /**
     * Records with {@code cmd} the releasing half of a transfer of {@code image} to
     * {@code dstFamily}, which its next {@link #acquire acquisition} completes. Does nothing if
     * the image is shared concurrently, or already belongs to {@code dstFamily}. An image no
     * family owns yet is given to {@code dstFamily} without recording anything.
     *
     * @param cmd command buffer of the owning family
     * @param image image this tracks
     * @param layout layout {@code image} is in, and stays in during the transfer
     * @param dstFamily family to transfer the image to
     * @throws IllegalArgumentException if {@code cmd} does not belong to the owning family
     * @throws IllegalStateException if the image was already released to another family
     */
    public void release(CommandBuffer cmd, GpuImage image, GpuImage.Layout layout, int dstFamily) {
        if (concurrent || dstFamily == family) {
            return;
        }
        if (releasedTo != NONE) {
            throw new IllegalStateException(image + " was already released to queue family " + releasedTo + ".");
        }
        if (family == NONE) {
            family = dstFamily;
            return;
        }
        if (cmd.getQueueFamily() != family) {
            throw new IllegalArgumentException(image + " is owned by queue family " + family
                    + ", so only command buffers of that family can release it, not of family "
                    + cmd.getQueueFamily() + ".");
        }
        cmd.cmdTransitionLayout(image, layout, layout, family, dstFamily);
        releasedTo = dstFamily;
    }

}
