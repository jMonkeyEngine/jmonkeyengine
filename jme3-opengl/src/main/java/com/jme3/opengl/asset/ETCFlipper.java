package com.jme3.opengl.asset;

import com.jme3.formats.Format;

import java.nio.ByteBuffer;
import java.util.logging.Logger;

/**
 * A place-holder for future implementation of ETC texture flipping.
 * 
*/
public class ETCFlipper {
    private static final Logger logger = Logger.getLogger(ETCFlipper.class.getName());
    
    /**
     * Flips ETC compressed image data vertically. Not supported yet; returns the data unchanged.
     *
     * @param img image data
     * @param w width in pixels
     * @param h height in pixels
     * @param format compressed format
     * @return {@code img}, unchanged
     */
    public static ByteBuffer flipETC(ByteBuffer img, int w, int h, Format format) {
        logger.warning("ETC texture flipping is not supported yet");
        return img;
    }
}
