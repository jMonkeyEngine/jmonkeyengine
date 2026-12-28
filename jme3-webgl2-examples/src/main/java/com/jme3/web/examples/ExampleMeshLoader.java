package com.jme3.web.examples;

import com.jme3.asset.AssetInfo;
import com.jme3.asset.AssetLoader;
import com.jme3.scene.Spatial;
import java.io.IOException;

/**
 * Uses the binary models shipped next to the Ogre examples in jme3-testdata.
 * The browser has no SAX parser for the original mesh XML.
 */
public final class ExampleMeshLoader implements AssetLoader {
    @Override
    public Spatial load(AssetInfo info) throws IOException {
        String path = info.getKey().getName();
        int extension = path.lastIndexOf(".mesh.xml");
        if (extension < 0) {
            throw new IOException("Expected an Ogre mesh path, got " + path);
        }
        return info.getManager().loadModel(path.substring(0, extension) + ".j3o");
    }
}
