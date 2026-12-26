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
import com.jme3.texture.GlImage;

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

    public enum StorageFolderType {
        Internal,
        External,
    }

    private static JmeSystemDelegate systemDelegate;

    /**
     * A private constructor to inhibit instantiation of this class.
     */
    private JmeSystem() {
    }

    public static void setSystemDelegate(JmeSystemDelegate systemDelegate) {
        JmeSystem.systemDelegate = systemDelegate;
    }

    public static synchronized File getStorageFolder() {
        return getStorageFolder(StorageFolderType.External);
    }

    public static synchronized File getStorageFolder(StorageFolderType type) {
        checkDelegate();
        return systemDelegate.getStorageFolder(type);
    }

    public static String getFullName() {
        checkDelegate();
        return systemDelegate.getFullName();
    }

    public static InputStream getResourceAsStream(String name) {
        checkDelegate();
        return systemDelegate.getResourceAsStream(name);
    }

    public static URL getResource(String name) {
        checkDelegate();
        return systemDelegate.getResource(name);
    }

    public static boolean trackDirectMemory() {
        checkDelegate();
        return systemDelegate.trackDirectMemory();
    }

    public static void setLowPermissions(boolean lowPerm) {
        checkDelegate();
        systemDelegate.setLowPermissions(lowPerm);
    }

    public static boolean isLowPermissions() {
        // only set through setLowPermissions, which loads the delegate, so without one it was
        // never set; asset locators ask this, and must work without a desktop or android jar
        return systemDelegate != null && systemDelegate.isLowPermissions();
    }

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

    public static boolean isDeviceRumbleSupported() {
        checkDelegate();
        return systemDelegate.isDeviceRumbleSupported();
    }

    public static void rumble(float amount) {
        checkDelegate();
        systemDelegate.rumble(amount);
    }

    public static void rumble(float amountHigh, float amountLow, float duration) {
        checkDelegate();
        systemDelegate.rumble(amountHigh, amountLow, duration);
    }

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
     * @param imageData The image data in {@link GlImage.Format#RGBA8} format.
     * @param width     The width of the image.
     * @param height    The height of the image.
     * @throws IOException If outStream throws an exception while writing.
     */
    public static void writeImageFile(OutputStream outStream, String format, ByteBuffer imageData, int width, int height) throws IOException {
        checkDelegate();
        systemDelegate.writeImageFile(outStream, format, imageData, width, height);
    }

    public static AssetManager newAssetManager(URL configFile) {
        checkDelegate();
        return systemDelegate.newAssetManager(configFile);
    }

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

    public static JmeContext newContext(AppSettings settings, JmeContext.Type contextType) {
        checkDelegate();
        return systemDelegate.newContext(settings, contextType);
    }

    public static AudioRenderer newAudioRenderer(AppSettings settings) {
        checkDelegate();
        return systemDelegate.newAudioRenderer(settings);
    }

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

    public static void handleErrorMessage(String message) {
        checkDelegate();
        systemDelegate.handleErrorMessage(message);
    }

    public static void setErrorMessageHandler(Consumer<String> handler) {
        checkDelegate();
        systemDelegate.setErrorMessageHandler(handler);
    }

    public static void handleSettings(AppSettings sourceSettings, boolean loadFromRegistry) {
        checkDelegate();
        systemDelegate.handleSettings(sourceSettings, loadFromRegistry);
    }

    public static void setSettingsHandler(BiFunction<AppSettings, Boolean, Boolean> handler) {
        checkDelegate();
        systemDelegate.setSettingsHandler(handler);
    }

    @Deprecated
    public static boolean showSettingsDialog(AppSettings sourceSettings, final boolean loadFromRegistry) {
        checkDelegate();
        return systemDelegate.showSettingsDialog(sourceSettings, loadFromRegistry);
    }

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
