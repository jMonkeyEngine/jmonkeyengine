package com.jme3.example;

import com.jme3.input.controls.AnalogListener;
import com.jme3.math.ColorRGBA;
import com.jme3.mesh.shape.Box;
import com.jme3.material.unshaded.UnshadedTechnique;
import com.jme3.scene.Node;
import com.jme3.scene.properties.BaseColor;
import com.jme3.app.AppRunner;

public class HelloApplication extends SimpleApplication implements AnalogListener {

    public static void main(String[] args){
        HelloApplication app = new HelloApplication();
        app.start(); // start the game, with Vulkan where supported; start(GraphicsAPI.OpenGL) forces OpenGL
    }

    @Override
    protected void simpleInit(AppRunner runner) {

        /* Initialize your application here! */

        Node node = scene.createNode();
        node.setMesh(new Box(engine, 1f, 1f, 1f));
        node.set(BaseColor.class, ColorRGBA.Blue);
        node.setTag(UnshadedTechnique.TAG);
        node.makeRoot();

    }

    @Override
    protected void simpleUpdate(AppRunner runner) {
        /* Update your application here! */
    }

    @Override
    public void onAnalog(String name, float value, float tpf) {

    }

}
