package com.jme3.web.examples;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.system.AppSettings;

/**
 * Starts a standard example selected by the browser menu.
 */
public final class WebTestChooser {
    private WebTestChooser() {
    }

    public static void main(String[] args) {
        Application app;
        try {
            app = Class.forName(args[0]).asSubclass(Application.class).getConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalArgumentException("Cannot start example " + args[0], e);
        }
        AppSettings settings = new AppSettings(true);
        settings.putString("AssetConfigURL", "com/jme3/web/examples/Examples.cfg");
        settings.setTitle(app.getClass().getSimpleName());
        settings.setResizable(true);
        settings.setVSync(true);
        app.setSettings(settings);
        if (app instanceof SimpleApplication) {
            ((SimpleApplication) app).setShowSettings(false);
        }
        app.start();
    }
}
