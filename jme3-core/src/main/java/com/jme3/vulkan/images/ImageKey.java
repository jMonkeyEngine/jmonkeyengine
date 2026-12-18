package com.jme3.vulkan.images;

import com.jme3.asset.AssetKey;
import com.jme3.vulkan.images.newimage.EngineImage;

public class ImageKey extends AssetKey<EngineImage> {

    private boolean flip;

    public ImageKey(String name) {
        this(name, false);
    }

    public ImageKey(String name, boolean flip) {
        super(name);
        this.flip = flip;
    }

    public void setFlip(boolean flip) {
        this.flip = flip;
    }

    public boolean isFlip() {
        return flip;
    }

    // flipped and unflipped loads of the same image are different assets
    @Override
    public boolean equals(Object o) {
        return super.equals(o) && flip == ((ImageKey) o).flip;
    }

    @Override
    public int hashCode() {
        return 31 * super.hashCode() + Boolean.hashCode(flip);
    }

}
