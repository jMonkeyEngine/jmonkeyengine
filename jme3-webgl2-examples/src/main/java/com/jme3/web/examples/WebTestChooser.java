package com.jme3.web.examples;

import com.jme3.app.SimpleApplication;
import com.jme3.system.AppSettings;

/**
 * Starts a standard example selected by the browser menu.
 */
public final class WebTestChooser {
    private WebTestChooser() {
    }

    public static void main(String[] args) {
        SimpleApplication app;
        try {
            app = (SimpleApplication) Class.forName(args[0]).getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalArgumentException("Cannot start example " + args[0], e);
        }
        AppSettings settings = new AppSettings(true);
        settings.setTitle(app.getClass().getSimpleName());
        settings.setResizable(true);
        settings.setVSync(true);
        app.setSettings(settings);
        app.setShowSettings(false);
        app.start();
    }
}
