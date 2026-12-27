package com.jme3.backend;

import com.jme3.image.ImageView;
import com.jme3.vulkan.sync.Semaphore;

public interface PresentTarget {

    ImageView getView();

    Semaphore getRenderCompleteSync();

}
