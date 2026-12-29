/*
 * Copyright (c) 2009-2025 jMonkeyEngine
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are
 * met:
 *
 * * Redistributions of source code must retain the above copyright
 *   notice, this list of conditions and the following disclaimer.
 *
 * * Redistributions in binary form must reproduce the above copyright
 *   notice, this list of conditions and the following disclaimer in the
 *   documentation and/or other materials provided with the distribution.
 *
 * * Neither the name of 'jMonkeyEngine' nor the names of its contributors
 *   may be used to endorse or promote products derived from this software
 *   without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
 * "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED
 * TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR
 * PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR
 * CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 * EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 * LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING
 * NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.system;

import com.jme3.asset.AssetManager;
import com.jme3.audio.AudioRenderer;
import com.jme3.input.SoftTextDialogInput;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Constructor;
import java.net.URL;
import java.nio.ByteBuffer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Utility class to access platform-dependant features.
 */
public class JmeSystem {

    private static final Logger logger = Logger.getLogger(JmeSystem.class.getName());

    /**
     * Kind of storage folder.
     */
    public enum StorageFolderType {
        /** Application-private storage. */
        Internal,
        /** Storage shared with other applications. */
        External,
    }

    private static JmeSystemDelegate systemDelegate;

    /**
     * A private constructor to inhibit instantiation of this class.
     */
    private JmeSystem() {
    }

    /**
     * Sets the platform delegate.
     *
     * @param systemDelegate delegate
     */
    public static void setSystemDelegate(JmeSystemDelegate systemDelegate) {
        JmeSystem.systemDelegate = systemDelegate;
    }

    /**
     * Returns the external storage folder.
     *
     * @return folder
     */
    public static synchronized File getStorageFolder() {
        return getStorageFolder(StorageFolderType.External);
    }

    /**
     * Returns a storage folder.
     *
     * @param type kind of folder
     * @return folder
     */
    public static synchronized File getStorageFolder(StorageFolderType type) {
        checkDelegate();
        return systemDelegate.getStorageFolder(type);
    }

    /**
     * Returns the full engine name and version.
     *
     * @return full name
     */
    public static String getFullName() {
        checkDelegate();
        return systemDelegate.getFullName();
    }

    /**
     * Opens a resource.
     *
     * @param name resource name
     * @return stream, or null if not found
     */
    public static InputStream getResourceAsStream(String name) {
        checkDelegate();
        return systemDelegate.getResourceAsStream(name);
    }

    /**
     * Finds a resource.
     *
     * @param name resource name
     * @return URL, or null if not found
     */
    public static URL getResource(String name) {
        checkDelegate();
        return systemDelegate.getResource(name);
    }

    /**
     * Tests whether direct memory use is tracked.
     *
     * @return true if tracked
     */
    public static boolean trackDirectMemory() {
        checkDelegate();
        return systemDelegate.trackDirectMemory();
    }

    /**
     * Sets whether the application runs with low permissions.
     *
     * @param lowPerm true for low permissions
     */
    public static void setLowPermissions(boolean lowPerm) {
        checkDelegate();
        systemDelegate.setLowPermissions(lowPerm);
    }

    /**
     * Tests whether the application runs with low permissions.
     *
     * @return true for low permissions
     */
    public static boolean isLowPermissions() {
        // only set through setLowPermissions, which loads the delegate, so without one it was
        // never set; asset locators ask this, and must work without a desktop or android jar
        return systemDelegate != null && systemDelegate.isLowPermissions();
    }

    /**
     * Sets the soft text dialog input.
     *
     * @param input dialog input
     */
    public static void setSoftTextDialogInput(SoftTextDialogInput input) {
        checkDelegate();
        systemDelegate.setSoftTextDialogInput(input);
    }

    /**
     * Displays or hides the onscreen soft keyboard
     *
     * @param show If true, the keyboard is displayed, if false, the screen is hidden.
     */
    public static void showSoftKeyboard(boolean show) {
        checkDelegate();
        systemDelegate.showSoftKeyboard(show);
    }

    /**
     * Tests whether the device can rumble.
     *
     * @return true if supported
     */
    public static boolean isDeviceRumbleSupported() {
        checkDelegate();
        return systemDelegate.isDeviceRumbleSupported();
    }

    /**
     * Rumbles the device.
     *
     * @param amount strength, from 0 to 1
     */
    public static void rumble(float amount) {
        checkDelegate();
        systemDelegate.rumble(amount);
    }

    /**
     * Rumbles the device.
     *
     * @param amountHigh strength of the high frequency motor, from 0 to 1
     * @param amountLow strength of the low frequency motor, from 0 to 1
     * @param duration duration in seconds
     */
    public static void rumble(float amountHigh, float amountLow, float duration) {
        checkDelegate();
        systemDelegate.rumble(amountHigh, amountLow, duration);
    }

    /**
     * Stops rumbling.
     */
    public static void stopRumble() {
        checkDelegate();
        systemDelegate.stopRumble();
    }

    /**
     * Detects if you are in a Wayland session.
     *
     * @return {@code true} if you are in a Wayland session, otherwise it will
     * be {@code false}
     */
    public static boolean isWaylandSession() {
        checkDelegate();
        return systemDelegate.isWaylandSession();
    }

    /**
     * Returns the soft text dialog input.
     *
     * @return dialog input
     */
    public static SoftTextDialogInput getSoftTextDialogInput() {
        checkDelegate();
        return systemDelegate.getSoftTextDialogInput();
    }

    /**
     * Compresses a raw image into a stream.
     * <p>
     * The encoding is performed via system libraries. On desktop, the encoding
     * is performed via ImageIO, whereas on Android, is done via the
     * Bitmap class.
     *
     * @param outStream The stream where to write the image data.
     * @param format    The format to use, either "png" or "jpg".
     * @param imageData The image data in RGBA 8-bit format.
     * @param width     The width of the image.
     * @param height    The height of the image.
     * @throws IOException If outStream throws an exception while writing.
     */
    public static void writeImageFile(OutputStream outStream, String format, ByteBuffer imageData, int width, int height) throws IOException {
        checkDelegate();
        systemDelegate.writeImageFile(outStream, format, imageData, width, height);
    }

    /**
     * Creates an asset manager.
     *
     * @param configFile configuration, or null for the default
     * @return asset manager
     */
    public static AssetManager newAssetManager(URL configFile) {
        checkDelegate();
        return systemDelegate.newAssetManager(configFile);
    }

    /**
     * Creates an asset manager with the default configuration.
     *
     * @return asset manager
     */
    public static AssetManager newAssetManager() {
        checkDelegate();
        return systemDelegate.newAssetManager();
    }

    /**
     * Determine which Platform (operating system and architecture) the
     * application is running on.
     *
     * @return an enum value (not null)
     */
    public static Platform getPlatform() {
        checkDelegate();
        // the platform can be detected without a delegate, e.g. by applications that only use jme3-core
        return systemDelegate != null ? systemDelegate.getPlatform() : JmeSystemDelegate.detectPlatform();
    }

    /**
     * Creates a context.
     *
     * @param settings settings
     * @param contextType context type
     * @return context
     */
    public static JmeContext newContext(AppSettings settings, JmeContext.Type contextType) {
        checkDelegate();
        return systemDelegate.newContext(settings, contextType);
    }

    /**
     * Creates an audio renderer.
     *
     * @param settings settings
     * @return audio renderer
     */
    public static AudioRenderer newAudioRenderer(AppSettings settings) {
        checkDelegate();
        return systemDelegate.newAudioRenderer(settings);
    }

    /**
     * Returns the platform's asset configuration.
     *
     * @return configuration URL
     */
    public static URL getPlatformAssetConfigURL() {
        checkDelegate();
        return systemDelegate.getPlatformAssetConfigURL();
    }

    /**
     * Displays an error message to the user in whichever way the context
     * feels is appropriate. If this is a headless or an offscreen surface
     * context, this method should do nothing.
     *
     * @param message The error message to display. May contain new line
     *                characters.
     * @deprecated Use JmeSystem.handleErrorMessage(String) instead
     */
    @Deprecated
    public static void showErrorDialog(String message) {
        handleErrorMessage(message);
    }

    /**
     * Passes an error to the error message handler.
     *
     * @param message error message
     */
    public static void handleErrorMessage(String message) {
        checkDelegate();
        systemDelegate.handleErrorMessage(message);
    }

    /**
     * Sets the error message handler.
     *
     * @param handler handler
     */
    public static void setErrorMessageHandler(Consumer<String> handler) {
        checkDelegate();
        systemDelegate.setErrorMessageHandler(handler);
    }

    /**
     * Passes settings to the settings handler.
     *
     * @param sourceSettings settings
     * @param loadFromRegistry true to load saved settings first
     */
    public static void handleSettings(AppSettings sourceSettings, boolean loadFromRegistry) {
        checkDelegate();
        systemDelegate.handleSettings(sourceSettings, loadFromRegistry);
    }

    /**
     * Sets the settings handler.
     *
     * @param handler handler returning true to continue
     */
    public static void setSettingsHandler(BiFunction<AppSettings, Boolean, Boolean> handler) {
        checkDelegate();
        systemDelegate.setSettingsHandler(handler);
    }

    /**
     * Shows the settings dialog.
     *
     * @param sourceSettings settings
     * @param loadFromRegistry true to load saved settings first
     * @return true to continue
     */
    @Deprecated
    public static boolean showSettingsDialog(AppSettings sourceSettings, final boolean loadFromRegistry) {
        checkDelegate();
        return systemDelegate.showSettingsDialog(sourceSettings, loadFromRegistry);
    }

    /**
     * Initializes the platform.
     *
     * @param settings settings
     */
    public static void initialize(AppSettings settings) {
        checkDelegate();
        systemDelegate.initialize(settings);
    }

    private static final String[] delegateClassNames = {
            "com.jme3.system.JmeDesktopSystem",
            "com.jme3.system.android.JmeAndroidSystem",
            "com.jme3.system.ios.JmeIosSystem"
    };

    private static void checkDelegate() {
        if (systemDelegate == null) {
            try {
                for (String className : delegateClassNames) {
                    systemDelegate = tryLoadDelegate(className);
                    if (systemDelegate != null) {
                        return; // Delegate found and loaded
                    }
                }
                // None of the system delegates were found.
                logger.log(Level.SEVERE, "Failed to find a JmeSystem delegate!\n"
                        + "Ensure either desktop or android jME3 jar is in the classpath.");

            } catch (ReflectiveOperationException | IllegalArgumentException ex) {
                logger.log(Level.SEVERE, "Failed to create JmeSystem delegate:\n{0}", ex);
            }
        }
    }

    private static JmeSystemDelegate tryLoadDelegate(String className) throws ReflectiveOperationException, IllegalArgumentException {
        try {
            Constructor<?> c = Class.forName(className).getDeclaredConstructor();
            return (JmeSystemDelegate) c.newInstance();
        } catch (ClassNotFoundException ex) {
            return null;
        }
    }
}
