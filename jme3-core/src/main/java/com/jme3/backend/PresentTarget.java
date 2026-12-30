package com.jme3.backend;

import com.jme3.image.ImageView;
import com.jme3.sync.Semaphore;

/**
 * Image acquired for presentation.
 */
public interface PresentTarget {

    /**
     * Returns the view to render to.
     *
     * @return view
     */
    ImageView getView();

    /**
     * Returns the semaphore to signal when rendering is complete.
     *
     * @return semaphore
     */
    Semaphore getRenderCompleteSync();

}
