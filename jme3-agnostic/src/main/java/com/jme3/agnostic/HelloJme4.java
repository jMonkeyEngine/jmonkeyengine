package com.jme3.agnostic;

import com.jme3.app.AppRunner;
import com.jme3.material.unshaded.UnshadedTechnique;
import com.jme3.math.ColorRGBA;
import com.jme3.mesh.shape.Box;
import com.jme3.scene.Node;
import com.jme3.scene.properties.BaseColor;

/**
 * Minimal example of {@link SimpleApplication}: shows a single blue, unshaded box, drawn with
 * Vulkan where supported and with OpenGL elsewhere.
 */
public class HelloJme4 extends SimpleApplication {

    /**
     * Starts the example.
     *
     * @param args ignored
     */
    public static void main(String[] args) {
        HelloJme4 app = new HelloJme4();
        app.start();
    }

    @Override
    protected void simpleInit(AppRunner runner) {

        Node node = scene.createRootNode();
        node.setMesh(new Box(engine, 1f, 1f, 1f));
        node.setTag(UnshadedTechnique.TAG);
        node.set(BaseColor.class, ColorRGBA.Blue);

    }

    @Override
    protected void simpleUpdate(AppRunner runner) {}
}
