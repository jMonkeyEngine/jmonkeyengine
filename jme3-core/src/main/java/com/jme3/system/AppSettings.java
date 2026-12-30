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

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * <code>AppSettings</code> provides a store of configuration
 * to be used by the application.
 * <p>
 * By default only the {@link JmeContext context} uses the configuration,
 * however the user may set and retrieve the settings as well.
 * The settings can be stored either in the Java preferences
 * (using {@link #save(java.lang.String) }) or
 * a .properties file (using {@link #save(java.io.OutputStream) }).
 *
 * @author Kirill Vainer
 */
@Deprecated
public final class AppSettings extends HashMap<String, Object> {

    private static final long serialVersionUID = 1L;

    private static final Logger logger = Logger.getLogger(AppSettings.class.getName());

    private static final AppSettings defaults = new AppSettings(false);

    /**
     * Do not request display scaling support on platforms where the backend can
     * opt out.
     */
    public static final float DISPLAY_SCALE_DISABLED = 0f;

    /**
     * Request the native-density framebuffer and expose physical framebuffer
     * pixels as the application coordinate system.
     */
    public static final float DISPLAY_SCALE_NATIVE_PIXELS = -1f;

    /**
     * Request the native-density framebuffer while keeping cameras, GUI,
     * picking, and input in DPI-aware logical coordinates.
     */
    public static final float DISPLAY_SCALE_DPI_AWARE = 1f;

    /**
     * Use borderless fullscreen desktop mode when fullscreen is enabled.
     *
     * @see #setFullscreenMode(java.lang.String)
     */
    public static final String FULLSCREEN_MODE_BORDERLESS_WINDOW = "BorderlessWindow";

    /**
     * Use an exclusive fullscreen display mode when fullscreen is enabled.
     *
     * @see #setFullscreenMode(java.lang.String)
     */
    public static final String FULLSCREEN_MODE_EXCLUSIVE_FULLSCREEN = "ExclusiveFullscreen";

    /**
     * Use LWJGL as the display system and force using the OpenGL2.0 renderer.
     * <p>
     * If the underlying system does not support OpenGL2.0, then the context
     * initialization will throw an exception.
     *
     * @see AppSettings#setRenderer(java.lang.String)
     */
    @Deprecated
    public static final String LWJGL_OPENGL2 = "LWJGL-OpenGL2";

    /**
     * Use LWJGL as the display system and force using the core OpenGL3.2 renderer.
     * <p>
     * If the underlying system does not support OpenGL3.2, then the context
     * initialization will throw an exception. Note that currently jMonkeyEngine
     * does not have any shaders that support OpenGL3.2 therefore this
     * option is not useful.
     * <p>
     * Note: OpenGL 3.2 is used to give 3.x support to Mac users.
     *
     * @deprecated Previously meant 3.2, use LWJGL_OPENGL32 or LWJGL_OPENGL30
     * @see AppSettings#setRenderer(java.lang.String)
     */
    @Deprecated
    public static final String LWJGL_OPENGL3 = "LWJGL-OpenGL3";

    /**
     * Use LWJGL as the display system and force using the core OpenGL3.0 renderer.
     * <p>
     * If the underlying system does not support OpenGL3.0, then the context
     * initialization will throw an exception. Note that currently jMonkeyEngine
     * does not have any shaders that support OpenGL3.0 therefore this
     * option is not useful.
     * </p>
     *
     * @see AppSettings#setRenderer(java.lang.String)
     */
    @Deprecated
    public static final String LWJGL_OPENGL30 = "LWJGL-OpenGL30";

    /**
     * Use LWJGL as the display system and force using the core OpenGL3.1 renderer.
     * <p>
     * If the underlying system does not support OpenGL3.1, then the context
     * initialization will throw an exception. Note that currently jMonkeyEngine
     * does not have any shaders that support OpenGL3.0 therefore this
     * option is not useful.
     * </p>
     *
     * @see AppSettings#setRenderer(java.lang.String)
     */
    @Deprecated
    public static final String LWJGL_OPENGL31 = "LWJGL-OpenGL31";

    /**
     * Use LWJGL as the display system and force using the core OpenGL3.2 renderer.
     * <p>
     * If the underlying system does not support OpenGL3.2, then the context
     * initialization will throw an exception. Note that currently jMonkeyEngine
     * does not have any shaders that support OpenGL3.2 therefore this
     * option is not useful.
     * <p>
     * Note: OpenGL 3.2 is used to give 3.x support to Mac users.
     *
     * @see AppSettings#setRenderer(java.lang.String)
     */
    public static final String LWJGL_OPENGL32 = LWJGL_OPENGL3;

    /**
     * Use LWJGL as the display system and force using the OpenGL3.3 renderer.
     * <p>
     * If the underlying system does not support OpenGL3.3, then the context
     * initialization will throw an exception.
     *
     * @see AppSettings#setRenderer(java.lang.String)
     */
    public static final String LWJGL_OPENGL33 = "LWJGL-OpenGL33";

    /**
     * Use LWJGL as the display system and force using the OpenGL4.0 renderer.
     * <p>
     * If the underlying system does not support OpenGL4.0, then the context
     * initialization will throw an exception.
     *
     * @deprecated Use LWJGL_OPENGL40
     * @see AppSettings#setRenderer(java.lang.String)
     */
    @Deprecated
    public static final String LWJGL_OPENGL4 = "LWJGL-OpenGL4";

    /**
     * Use LWJGL as the display system and force using the OpenGL4.0 renderer.
     * <p>
     * If the underlying system does not support OpenGL4.0, then the context
     * initialization will throw an exception.
     *
     * @see AppSettings#setRenderer(java.lang.String)
     */
    public static final String LWJGL_OPENGL40 = LWJGL_OPENGL4;

    /**
     * Use LWJGL as the display system and force using the OpenGL4.1 renderer.
     * <p>
     * If the underlying system does not support OpenGL4.1, then the context
     * initialization will throw an exception.
     *
     * @see AppSettings#setRenderer(java.lang.String)
     */
    public static final String LWJGL_OPENGL41 = "LWJGL-OpenGL41";

    /**
     * Use LWJGL as the display system and force using the OpenGL4.2 renderer.
     * <p>
     * If the underlying system does not support OpenGL4.2, then the context
     * initialization will throw an exception.
     *
     * @see AppSettings#setRenderer(java.lang.String)
     */
    public static final String LWJGL_OPENGL42 = "LWJGL-OpenGL42";

    /**
     * Use LWJGL as the display system and force using the OpenGL4.3 renderer.
     * <p>
     * If the underlying system does not support OpenGL4.3, then the context
     * initialization will throw an exception.
     *
     * @see AppSettings#setRenderer(java.lang.String)
     */
    public static final String LWJGL_OPENGL43 = "LWJGL-OpenGL43";

    /**
     * Use LWJGL as the display system and force using the OpenGL4.4 renderer.
     * <p>
     * If the underlying system does not support OpenGL4.4, then the context
     * initialization will throw an exception.
     *
     * @see AppSettings#setRenderer(java.lang.String)
     */
    public static final String LWJGL_OPENGL44 = "LWJGL-OpenGL44";

    /**
     * Use LWJGL as the display system and force using the OpenGL4.5 renderer.
     * <p>
     * If the underlying system does not support OpenGL4.5, then the context
     * initialization will throw an exception.
     *
     * @see AppSettings#setRenderer(java.lang.String)
     */
    public static final String LWJGL_OPENGL45 = "LWJGL-OpenGL45";

    /**
     * Use the LWJGL OpenAL based renderer for audio capabilities.
     *
     * @see AppSettings#setAudioRenderer(java.lang.String)
     * @deprecated Use {@link #OPENAL} instead.
     */
    @Deprecated
    public static final String LWJGL_OPENAL = "LWJGL";

    /** Use OpenGL ES 3 through ANGLE. */
    public static final String ANGLE_GLES3 = "ANGLE_GLES3";

    /**
     * Use the default OpenAL renderer for the current platform.
     *
     * @see AppSettings#setAudioRenderer(java.lang.String)
     */
    public static final String OPENAL = "OPENAL";

    /**
     * Disable the on-screen virtual gamepad entirely.
     *
     * @see #setVirtualJoystick(String)
     */
    public static final String VIRTUAL_JOYSTICK_DISABLED = "VirtualJoystickDisabled";

    /**
     * Always display the full virtual gamepad, even on desktop and even when a
     * hardware gamepad is detected.
     *
     * @see #setVirtualJoystick(String)
     */
    public static final String VIRTUAL_JOYSTICK_ENABLED = "VirtualJoystickEnabled";

    /**
     * Display the full virtual gamepad automatically on mobile when no
     * hardware gamepad is detected.
     *
     * @see #setVirtualJoystick(String)
     */
    public static final String VIRTUAL_JOYSTICK_AUTO = "VirtualJoystickAuto";

    /**
     * Use the fixed Xbox-like virtual joystick layout.
     *
     * @see #setVirtualJoystickDefaultLayout(String)
     */
    public static final String VIRTUAL_JOYSTICK_LAYOUT_XBOX = "Xbox";

    /**
     * Use a virtual joystick layout that only displays bound controls.
     *
     * @see #setVirtualJoystickDefaultLayout(String)
     */
    public static final String VIRTUAL_JOYSTICK_LAYOUT_DYNAMIC = "Dynamic";


    /**
     * Use the Android MediaPlayer / SoundPool based renderer for Android audio capabilities.
     * <p>
     * NOTE: Supports Android 2.2+ platforms.
     *
     * @see AppSettings#setAudioRenderer(java.lang.String)
     * @deprecated This audio renderer has too many limitations. Use {@link #OPENAL} instead.
     */
    @Deprecated
    public static final String ANDROID_MEDIAPLAYER = "MediaPlayer";

    /**
     * Use the OpenAL Soft based renderer for Android audio capabilities.
     * <p>
     * NOTE: Only to be used on Android 2.3+ platforms due to using OpenSL.
     *
     * @see AppSettings#setAudioRenderer(java.lang.String)
     * @deprecated Use {@link #OPENAL} instead.
     */
    @Deprecated
    public static final String ANDROID_OPENAL_SOFT = "OpenAL_SOFT";

    /**
     * Use JogAmp's JOGL as the display system, with the OpenGL forward compatible profile
     * <p>
     * N.B: This backend is EXPERIMENTAL
     *
     * @see AppSettings#setRenderer(java.lang.String)
     * @deprecated Use LWJGL
     */
    @Deprecated
    public static final String JOGL_OPENGL_FORWARD_COMPATIBLE = "JOGL_OPENGL_FORWARD_COMPATIBLE";

    /**
     * Use JogAmp's JOGL as the display system, with the backward compatible profile
     * <p>
     * N.B: This backend is EXPERIMENTAL
     *
     * @see AppSettings#setRenderer(java.lang.String)
     * @deprecated Use LWJGL
     */
    @Deprecated
    public static final String JOGL_OPENGL_BACKWARD_COMPATIBLE = "JOGL_OPENGL_BACKWARD_COMPATIBLE";

    /**
     * Use JogAmp's JOAL as the audio renderer.
     * <p>
     * N.B: This backend is EXPERIMENTAL
     *
     * @see AppSettings#setAudioRenderer(java.lang.String)
     * @deprecated Use {@link #OPENAL} instead.
     */
    @Deprecated
    public static final String JOAL = "JOAL";

    /**
     * Map joysticks to Xbox-like layout.
     */
    public static final String JOYSTICKS_XBOX_MAPPER = "JOYSTICKS_XBOX_MAPPER";

    /**
     * Map joysticks to an Xbox-like layout, with fallback to raw if the joystick is not recognized.
     */
    public static final String JOYSTICKS_XBOX_WITH_FALLBACK_MAPPER = "JOYSTICKS_XBOX_WITH_FALLBACK_MAPPER";

    /**
     * Map joysticks to an Xbox-like layout using the legacy jME input
     */
    public static final String JOYSTICKS_XBOX_LEGACY_MAPPER = "JOYSTICKS_XBOX_LEGACY_MAPPER";

    /**
     * Map joysticks using the legacy jME mapper and input.
     */
    public static final String JOYSTICKS_LEGACY_MAPPER = "JOYSTICKS_LEGACY_MAPPER";

    /**
     * Don't map joysticks, use raw events instead (ie. bring your own mapper)
     */
    public static final String JOYSTICKS_RAW_MAPPER = "JOYSTICKS_RAW_MAPPER";

    static {
        defaults.put("Display", 0);
        defaults.put("CenterWindow", true);
        defaults.put("Width", 1440);
        defaults.put("Height", 900);
        defaults.put("WindowWidth", Integer.MIN_VALUE);
        defaults.put("WindowHeight", Integer.MIN_VALUE);
        defaults.put("BitsPerPixel", 24);
        defaults.put("Frequency", 0);
        defaults.put("DepthBits", 24);
        defaults.put("StencilBits", 0);
        defaults.put("Samples", 0);
        defaults.put("Fullscreen", false);
        defaults.put("FullscreenMode", FULLSCREEN_MODE_BORDERLESS_WINDOW);
        defaults.put("Title", JmeVersion.FULL_NAME);
        defaults.put("Renderer", ANGLE_GLES3);
        defaults.put("AudioRenderer", OPENAL);
        defaults.put("DisableJoysticks", false);
        defaults.put("UseInput", true);
        defaults.put("VSync", true);
        defaults.put("FrameRate", -1);
        defaults.put("SettingsDialogImage", "/com/jme3/app/Monkey.png");
        defaults.put("MinHeight", 0);
        defaults.put("MinWidth", 0);
        defaults.put("GammaCorrection", true);
        defaults.put("Resizable", true);
        defaults.put("SwapBuffers", true);
        defaults.put("UseRetinaFrameBuffer", false);
        defaults.put("WindowYPosition", 0);
        defaults.put("WindowXPosition", 0);
        defaults.put("X11PlatformPreferred", false);
        defaults.put("JoysticksMapper", JOYSTICKS_XBOX_MAPPER);
        defaults.put("JoysticksTriggerToButtonThreshold", 0.5f);
        defaults.put("JoysticksAxisJitterThreshold", 0.0001f);
        defaults.put("SDLGameControllerDBResourcePath", "");
        defaults.put("OnDeviceJoystickRumble", false);
        defaults.put("UseAndroidSensorJoystick", false);
        defaults.put("VirtualJoystick", VIRTUAL_JOYSTICK_AUTO);
        defaults.put("VirtualJoystickDefaultLayout", VIRTUAL_JOYSTICK_LAYOUT_DYNAMIC);
        //  defaults.put("Icons", null);
    }

    /**
     * Create a new instance of <code>AppSettings</code>.
     * <p>
     * If <code>loadDefaults</code> is true, then the default settings
     * will be set on the AppSettings.
     * Use false if you want to change some settings but you would like the
     * application to load settings from previous launches.
     *
     * @param loadDefaults If default settings are to be loaded.
     */
    public AppSettings(boolean loadDefaults) {
        if (loadDefaults) {
            putAll(defaults);
        }
    }

    /**
     * Copies all settings from <code>other</code> to <code>this</code>
     * AppSettings.
     * <p>
     * Any settings that are specified in other will overwrite settings
     * set on this AppSettings.
     *
     * @param other The AppSettings to copy the settings from
     */
    public void copyFrom(AppSettings other) {
        this.putAll(other);
    }

    /**
     * Same as {@link #copyFrom(com.jme3.system.AppSettings) }, except
     * doesn't overwrite settings that are already set.
     *
     * @param other  The AppSettings to merge the settings from
     */
    public void mergeFrom(AppSettings other) {
        for (String key : other.keySet()) {
            if (!this.containsKey(key)) {
                put(key, other.get(key));
            }
        }
    }

    /**
     * Loads the settings from the given properties input stream.
     *
     * @param in The InputStream to load from
     * @throws IOException If an IOException occurs
     *
     * @see #save(java.io.OutputStream)
     */
    public void load(InputStream in) throws IOException {
        Properties props = new Properties();
        props.load(in);
        for (Map.Entry<Object, Object> entry : props.entrySet()) {
            String key = (String) entry.getKey();
            String val = (String) entry.getValue();
            if (val != null) {
                val = val.trim();
            }
            if (key.endsWith("(int)")) {
                key = key.substring(0, key.length() - 5);
                int iVal = Integer.parseInt(val);
                putInteger(key, iVal);
            } else if (key.endsWith("(string)")) {
                putString(key.substring(0, key.length() - 8), val);
            } else if (key.endsWith("(bool)")) {
                boolean bVal = Boolean.parseBoolean(val);
                putBoolean(key.substring(0, key.length() - 6), bVal);
            } else if (key.endsWith("(float)")) {
                float fVal = Float.parseFloat(val);
                putFloat(key.substring(0, key.length() - 7), fVal);
            } else {
                throw new IOException("Cannot parse key: " + key);
            }
        }
    }

    /**
     * Saves all settings to the given properties output stream.
     *
     * @param out The OutputStream to write to
     * @throws IOException If an IOException occurs
     *
     * @see #load(java.io.InputStream)
     */
    public void save(OutputStream out) throws IOException {
        Properties props = new Properties();
        for (Map.Entry<String, Object> entry : entrySet()) {
            Object val = entry.getValue();
            String type;
            if (val instanceof Integer) {
                type = "(int)";
            } else if (val instanceof String) {
                type = "(string)";
            } else if (val instanceof Boolean) {
                type = "(bool)";
            } else if (val instanceof Float) {
                type = "(float)";
            } else {
                // See the note in the AppSettings.save(String)
                // method regarding object type settings.
                continue;
            }
            props.setProperty(entry.getKey() + type, val.toString());
        }
        props.store(out, "jME3 AppSettings");
    }

    /**
     * Loads settings previously saved in the Java preferences.
     *
     * @param preferencesKey The preferencesKey previously used to save the settings.
     * @throws BackingStoreException If an exception occurs with the preferences
     *
     * @see #save(java.lang.String)
     */
    public void load(String preferencesKey) throws BackingStoreException {
        Preferences prefs = Preferences.userRoot().node(preferencesKey);
        String[] keys = prefs.keys();
        if (keys != null) {
            for (String key : keys) {
                if (key.charAt(1) == '_') {
                    // Try loading using new method
                    switch (key.charAt(0)) {
                        case 'I':
                            put(key.substring(2), prefs.getInt(key, 0));
                            break;
                        case 'F':
                            put(key.substring(2), prefs.getFloat(key, 0f));
                            break;
                        case 'S':
                            put(key.substring(2), prefs.get(key, null));
                            break;
                        case 'B':
                            put(key.substring(2), prefs.getBoolean(key, false));
                            break;
                        default:
                            throw new UnsupportedOperationException(
                                    "Undefined setting type: " + key.charAt(0)
                            );
                    }
                } else {
                    // Use old method for compatibility with older preferences
                    // TODO: Remove when no longer necessary
                    Object defaultValue = defaults.get(key);
                    if (defaultValue instanceof Integer) {
                        put(key, prefs.getInt(key, (Integer) defaultValue));
                    } else if (defaultValue instanceof String) {
                        put(key, prefs.get(key, (String) defaultValue));
                    } else if (defaultValue instanceof Boolean) {
                        put(key, prefs.getBoolean(key, (Boolean) defaultValue));
                    }
                }
            }
        }
    }

    /**
     * Saves settings into the Java preferences.
     * <p>
     * On the Windows operating system, the preferences are saved in the registry
     * at the following key:<br>
     * <code>HKEY_CURRENT_USER\Software\JavaSoft\Prefs\[preferencesKey]</code>
     *
     * @param preferencesKey The preferences key to save at. Generally the
     * application's unique name.
     *
     * @throws BackingStoreException If an exception occurs with the preferences
     */
    public void save(String preferencesKey) throws BackingStoreException {
        Preferences prefs = Preferences.userRoot().node(preferencesKey);

        // Clear any previous settings set before saving, this will
        // purge any other parameters set in older versions of the app, so
        // that they don't leak onto the AppSettings of newer versions.
        prefs.clear();

        for (String key : keySet()) {
            Object val = get(key);
            if (val instanceof Integer) {
                prefs.putInt("I_" + key, (Integer) val);
            } else if (val instanceof Float) {
                prefs.putFloat("F_" + key, (Float) val);
            } else if (val instanceof String) {
                prefs.put("S_" + key, (String) val);
            } else if (val instanceof Boolean) {
                prefs.putBoolean("B_" + key, (Boolean) val);
            }
            // NOTE: Ignore any parameters of unsupported types instead
            // of throwing exception. This is specifically for handling
            // BufferedImage which is used in setIcons(), as you do not
            // want to export such data in the preferences.
        }

        // Ensure the data is properly written into preferences before
        // continuing.
        prefs.sync();
    }

    /**
     * Get an integer from the settings.
     * <p>
     * If the key is not set, then 0 is returned.
     *
     * @param key the key of an integer setting
     * @return the corresponding value, or 0 if not set
     */
    public int getInteger(String key) {
        return getInteger(key, 0);
    }

    /**
     * Get an integer from the settings.
     * <p>
     * If the key is not set, or the stored value is not an Integer, then the
     * provided default value is returned.
     *
     * @param key the key of an integer setting
     * @param defaultValue the value to return if the key is not found or the
     * value is not an integer
     * @return the stored integer, or {@code defaultValue}
     */
    public int getInteger(String key, int defaultValue) {
        Object val = get(key);
        if (val == null) {
            return defaultValue;
        }
        return (Integer) val;
    }

    /**
     * Get a boolean from the settings.
     * <p>
     * If the key is not set, then false is returned.
     *
     * @param key the key of a boolean setting
     * @return the corresponding value, or false if not set
     */
    public boolean getBoolean(String key) {
        return getBoolean(key, false);
    }

    /**
     * Get a boolean from the settings.
     * <p>
     * If the key is not set, or the stored value is not a Boolean, then the
     * provided default value is returned.
     *
     * @param key the key of a boolean setting
     * @param defaultValue the value to return if the key is not found or the
     * value is not a boolean
     * @return the stored boolean, or {@code defaultValue}
     */
    public boolean getBoolean(String key, boolean defaultValue) {
        Object val = get(key);
        if (val == null) {
            return defaultValue;
        }
        return (Boolean) val;
    }

    /**
     * Get a string from the settings.
     * <p>
     * If the key is not set, then null is returned.
     *
     * @param key the key of a string setting
     * @return the corresponding value, or null if not set
     */
    public String getString(String key) {
        return getString(key, null);
    }

    /**
     * Get a string from the settings.
     * <p>
     * If the key is not set, or the stored value is not a String, then the
     * provided default value is returned.
     *
     * @param key the key of a string setting
     * @param defaultValue the value to return if the key is not found or the
     * value is not a string
     * @return the stored string, or {@code defaultValue}
     */
    public String getString(String key, String defaultValue) {
        Object val = get(key);
        if (val == null) {
            return defaultValue;
        }
        return (String) val;
    }

    /**
     * Get a float from the settings.
     * <p>
     * If the key is not set, then 0.0 is returned.
     *
     * @param key the key of a float setting
     * @return the corresponding value, or 0 if not set
     */
    public float getFloat(String key) {
        return getFloat(key, 0f);
    }

    /**
     * Get a float from the settings.
     * <p>
     * If the key is not set, or the stored value is not a Float, then the
     * provided default value is returned.
     *
     * @param key the key of a float setting
     * @param defaultValue the value to return if the key is not found or the
     * value is not a float
     * @return the stored float, or {@code defaultValue}
     */
    public float getFloat(String key, float defaultValue) {
        Object val = get(key);
        if (val == null) {
            return defaultValue;
        }
        return (Float) val;
    }

    /**
     * Set an integer on the settings.
     *
     * @param key the desired key
     * @param value the desired integer value
     */
    public void putInteger(String key, int value) {
        put(key, value);
    }

    /**
     * Set a boolean on the settings.
     *
     * @param key the desired key
     * @param value the desired boolean value
     */
    public void putBoolean(String key, boolean value) {
        put(key, value);
    }

    /**
     * Set a string on the settings.
     *
     * @param key the desired key
     * @param value the desired string value
     */
    public void putString(String key, String value) {
        put(key, value);
    }

    /**
     * Set a float on the settings.
     *
     * @param key the desired key
     * @param value the desired float value
     */
    public void putFloat(String key, float value) {
        put(key, value);
    }

    /**
     * Enable or disable mouse emulation on touchscreen based devices.
     * This will convert taps on the touchscreen or movement of finger
     * over touchscreen (only the first) into the appropriate mouse events.
     *
     * @param emulateMouse If mouse emulation should be enabled.
     */
    public void setEmulateMouse(boolean emulateMouse) {
        putBoolean("TouchEmulateMouse", emulateMouse);
    }

    /**
     * Returns true if mouse emulation is enabled, false otherwise.
     *
     * @return Mouse emulation mode.
     */
    public boolean isEmulateMouse() {
        return getBoolean("TouchEmulateMouse");
    }

    /**
     * Specify if the X or Y (or both) axes should be flipped for emulated mouse.
     *
     * @param flipX Set to flip X axis
     * @param flipY Set to flip Y axis
     *
     * @see #setEmulateMouse(boolean)
     */
    public void setEmulateMouseFlipAxis(boolean flipX, boolean flipY) {
        putBoolean("TouchEmulateMouseFlipX", flipX);
        putBoolean("TouchEmulateMouseFlipY", flipY);
    }

    /**
     * Tests whether emulated mouse x coordinates are flipped.
     *
     * @return true if flipped
     */
    public boolean isEmulateMouseFlipX() {
        return getBoolean("TouchEmulateMouseFlipX");
    }

    /**
     * Tests whether emulated mouse y coordinates are flipped.
     *
     * @return true if flipped
     */
    public boolean isEmulateMouseFlipY() {
        return getBoolean("TouchEmulateMouseFlipY");
    }

    /**
     * Enable or disable keyboard emulation on touchscreen based devices.
     * This will convert soft keyboard key presses on the touchscreen
     * into the appropriate key events.
     *
     * @param emulateKeyboard If soft keyboard emulation should be enabled.
     */
    public void setEmulateKeyboard(boolean emulateKeyboard) {
        putBoolean("TouchEmulateKeyboard", emulateKeyboard);
    }

    /**
     * Returns true if keyboard emulation is enabled, false otherwise.
     *
     * @return Soft keyboard emulation mode.
     */
    public boolean isEmulateKeyboard() {
        return getBoolean("TouchEmulateKeyboard");
    }

    /**
     * Sets the frame rate limit.
     *
     * @param frameRate The frame-rate is the upper limit on how high
     * the application's frames-per-second can go.
     * (Default: -1 no frame rate limit imposed)
     */
    public void setFrameRate(int frameRate) {
        putInteger("FrameRate", frameRate);
    }

    /**
     * Sets whether keyboard and mouse input are used.
     *
     * @param use If true, the application will initialize and use input.
     * Set to false for headless applications that do not require keyboard
     * or mouse input.
     * (Default: true)
     */
    public void setUseInput(boolean use) {
        putBoolean("UseInput", use);
    }

    /**
     * Sets whether joystick input is used.
     *
     * @param use If true, the application will initialize and use joystick
     * input, including hardware gamepads when available. Set to false if no
     * joystick input is desired.
     * (Default: true)
     */
    public void setUseJoysticks(boolean use) {
        putBoolean("DisableJoysticks", !use);
    }

    /**
     * Sets whether joystick rumble may use the device's rumble motor.
     *
     * @param enabled If true, joystick rumble requests may be redirected to
     * the device rumble motor on supported platforms.
     * (Default: false)
     */
    public void setOnDeviceJoystickRumble(boolean enabled) {
        putBoolean("OnDeviceJoystickRumble", enabled);
    }

    /**
     * Sets whether the Android orientation sensors act as a joystick.
     *
     * @param use If true, Android exposes device orientation sensors as a
     * joystick. This is disabled by default because the sensor joystick reports
     * movement from device rotation and can conflict with gamepad or virtual
     * joystick mappings.
     * (Default: false)
     */
    public void setUseAndroidSensorJoystick(boolean use) {
        putBoolean("UseAndroidSensorJoystick", use);
    }

    /**
     * Sets the on-screen virtual joystick mode.
     * <p>
     * The default mode is {@link #VIRTUAL_JOYSTICK_AUTO}, which displays the
     * virtual joystick on mobile only when joystick mappings exist and no
     * hardware gamepad is connected.
     * <ul>
     * <li>{@link #VIRTUAL_JOYSTICK_DISABLED}: disable the virtual gamepad
     * entirely.</li>
     * <li>{@link #VIRTUAL_JOYSTICK_ENABLED}: always display the virtual
     * joystick, even on desktop and even when a hardware gamepad is detected.</li>
     * <li>{@link #VIRTUAL_JOYSTICK_AUTO}: display the full virtual gamepad
     * automatically on mobile when joystick mappings exist and no hardware
     * gamepad is detected.</li>
     * </ul>
     *
     * @param mode one of {@link #VIRTUAL_JOYSTICK_DISABLED},
     * {@link #VIRTUAL_JOYSTICK_ENABLED}, or {@link #VIRTUAL_JOYSTICK_AUTO}
     */
    public void setVirtualJoystick(String mode) {
        if (!VIRTUAL_JOYSTICK_DISABLED.equals(mode)
                && !VIRTUAL_JOYSTICK_ENABLED.equals(mode)
                && !VIRTUAL_JOYSTICK_AUTO.equals(mode)) {
            throw new IllegalArgumentException("Unsupported virtual joystick mode: " + mode);
        }
        putString("VirtualJoystick", mode);
    }

    /**
     * Sets the default virtual joystick layout used by supporting backends.
     *
     * @param layout one of {@link #VIRTUAL_JOYSTICK_LAYOUT_XBOX} or
     * {@link #VIRTUAL_JOYSTICK_LAYOUT_DYNAMIC}
     */
    public void setVirtualJoystickDefaultLayout(String layout) {
        if (VIRTUAL_JOYSTICK_LAYOUT_XBOX.equalsIgnoreCase(layout)) {
            putString("VirtualJoystickDefaultLayout", VIRTUAL_JOYSTICK_LAYOUT_XBOX);
        } else if (VIRTUAL_JOYSTICK_LAYOUT_DYNAMIC.equalsIgnoreCase(layout)) {
            putString("VirtualJoystickDefaultLayout", VIRTUAL_JOYSTICK_LAYOUT_DYNAMIC);
        } else {
            throw new IllegalArgumentException("Unsupported virtual joystick layout: " + layout);
        }
    }

    /**
     * Set the graphics renderer to use, one of:<br>
     * <ul>
     * <li>AppSettings.LWJGL_OPENGL1 - Force OpenGL1.1 compatibility</li>
     * <li>AppSettings.LWJGL_OPENGL2 - Force OpenGL2 compatibility</li>
     * <li>AppSettings.LWJGL_OPENGL3 - Force OpenGL3.3 compatibility</li>
     * <li>AppSettings.LWJGL_OPENGL_ANY - Choose an appropriate
     * OpenGL version based on system capabilities</li>
     * <li>AppSettings.JOGL_OPENGL_BACKWARD_COMPATIBLE</li>
     * <li>AppSettings.JOGL_OPENGL_FORWARD_COMPATIBLE</li>
     * <li>null - Disable graphics rendering</li>
     * </ul>
     * @param renderer The renderer to set
     * (Default: AppSettings.LWJGL_OPENGL32)
     */
    public void setRenderer(String renderer) {
        putString("Renderer", renderer);
    }

    /**
     * Set a custom graphics renderer to use. The class should implement
     * the {@link JmeContext} interface.
     * @param clazz The custom context class.
     * (Default: not set)
     */
    public void setCustomRenderer(Class<? extends JmeContext> clazz) {
        put("Renderer", "CUSTOM" + clazz.getName());
    }

    /**
     * Set the audio renderer to use. One of:<br>
     * <ul>
     * <li>AppSettings.OPENAL - Default OpenAL renderer for the current platform</li>
     * <li>AppSettings.LWJGL_OPENAL - Deprecated LWJGL OpenAL renderer identifier</li>
     * <li>AppSettings.JOAL</li>
     * <li>null - Disable audio</li>
     * </ul>
     * @param audioRenderer
     * (Default: AppSettings.OPENAL)
     */
    public void setAudioRenderer(String audioRenderer) {
        putString("AudioRenderer", audioRenderer);
    }

    /**
     * Sets the width.
     *
     * @param value the width for the default frame buffer.
     * (Default: 640)
     */
    public void setWidth(int value) {
        putInteger("Width", value);
    }

    /**
     * Sets the height.
     *
     * @param value the height for the default frame buffer.
     * (Default: 480)
     */
    public void setHeight(int value) {
        putInteger("Height", value);
    }

    /**
     * Set the resolution for the default frame buffer
     * Use {@link #setWindowSize(int, int)} instead, for HiDPI display support.
     * @param width The width
     * @param height The height
     * (Default: 640x480)
     */
    public void setResolution(int width, int height) {
        setWidth(width);
        setHeight(height);
    }

    /**
     * Set the size of the window
     *
     * @param width The width in pixels (default = width of the default frame buffer)
     * @param height The height in pixels (default = height of the default frame buffer)
     */
    public void setWindowSize(int width, int height) {
        putInteger("WindowWidth", width);
        putInteger("WindowHeight", height);
    }

    /**
     * Sets the minimum width.
     *
     * @param value the minimum width the settings window will allow for the rendering display.
     * (Default: 0)
     */
    public void setMinWidth(int value) {
        putInteger("MinWidth", value);
    }

    /**
     * Sets the minimum height.
     *
     * @param value the minimum height the settings window will allow for the rendering display.
     * (Default: 0)
     */
    public void setMinHeight(int value) {
        putInteger("MinHeight", value);
    }

    /**
     * Set the minimum resolution the settings window will allow for the rendering display
     * @param width The minimum width
     * @param height The minimum height
     * (Default: 0x0)
     */
    public void setMinResolution(int width, int height) {
        setMinWidth(width);
        setMinHeight(height);
    }

    /**
     * Set the frequency, also known as refresh rate, for the
     * rendering display.
     * @param value The frequency
     * (Default: 60)
     */
    public void setFrequency(int value) {
        putInteger("Frequency", value);
    }

    /**
     * Sets the number of depth bits to use.
     * <p>
     * The number of depth bits specifies the precision of the depth buffer.
     * To increase precision, specify 32 bits. To decrease precision, specify
     * 16 bits. On some platforms 24 bits might not be supported, in that case,
     * specify 16 bits.<p>
     * (Default: 24)
     *
     * @param value The depth bits
     */
    public void setDepthBits(int value) {
        putInteger("DepthBits", value);
    }

    /**
     * Android Only
     * Sets the number of alpha bits to use.
     * <p>
     * The number of alpha bits specifies the precision of the surface view
     * background alpha value.  To set the surface view to opaque (fastest setting),
     * leave the number of alpha bits = 0.  This will cause faster rendering,
     * but android views located behind the surface view will not be viewable.
     * To set the surface view to translucent, set the number of alphaBits to 8
     * or higher.  Values less than 8 (except 0) will set the surface view pixel
     * format to transparent. <p>
     * (Default: 0)
     *
     * @param value The alpha bits
     */
    public void setAlphaBits(int value) {
        putInteger("AlphaBits", value);
    }

    /**
     * Set the number of stencil bits.
     * <p>
     * This value is only relevant when the stencil buffer is being used.
     * Specify 8 to indicate an 8-bit stencil buffer, specify 0 to disable
     * the stencil buffer.
     * </p>
     * (Default: 0)
     *
     * @param value Number of stencil bits
     */
    public void setStencilBits(int value) {
        putInteger("StencilBits", value);
    }

    /**
     * Set the bits per pixel for the display. Appropriate
     * values are 16 for RGB565 color format, or 24 for RGB8 color format.
     *
     * @param value The bits per pixel to set
     * (Default: 24)
     */
    public void setBitsPerPixel(int value) {
        putInteger("BitsPerPixel", value);
    }

    /**
     * Set the number of samples per pixel. A value of 0 or 1 indicates
     * each pixel should be single-sampled, higher values indicate
     * a pixel should be multi-sampled.
     *
     * @param value The number of samples
     * (Default: 0)
     */
    public void setSamples(int value) {
        putInteger("Samples", value);
    }

    /**
     * Sets the window title.
     *
     * @param title The title of the rendering display
     * (Default: jMonkeyEngine 3.0)
     */
    public void setTitle(String title) {
        putString("Title", title);
    }

    /**
     * Sets whether the window is fullscreen.
     *
     * @param value true to enable full-screen rendering, false to render in a window
     * (Default: false)
     */
    public void setFullscreen(boolean value) {
        putBoolean("Fullscreen", value);
    }

    /**
     * Sets how supporting backends enter fullscreen when
     * {@link #setFullscreen(boolean)} is enabled.
     * <ul>
     * <li>{@link #FULLSCREEN_MODE_BORDERLESS_WINDOW}: borderless fullscreen
     * desktop mode.</li>
     * <li>{@link #FULLSCREEN_MODE_EXCLUSIVE_FULLSCREEN}: exclusive fullscreen
     * using the closest display mode to the configured resolution and refresh
     * rate.</li>
     * </ul>
     * Some backends may ignore this setting.
     * (Default: {@link #FULLSCREEN_MODE_BORDERLESS_WINDOW})
     *
     * @param mode fullscreen mode
     */
    public void setFullscreenMode(String mode) {
        if (!FULLSCREEN_MODE_BORDERLESS_WINDOW.equals(mode)
                && !FULLSCREEN_MODE_EXCLUSIVE_FULLSCREEN.equals(mode)) {
            throw new IllegalArgumentException("Unsupported fullscreen mode: " + mode);
        }
        putString("FullscreenMode", mode);
    }

    /**
     * Enable or disable vertical synchronization. If enabled, rendering will be
     * synchronized with the display's refresh interval.
     *
     * @param value true to enable, false to disable (Default : true)
     */
    public void setVSync(boolean value) {
        putBoolean("VSync", value);
    }

    /**
     * Enable 3D stereo.
     * <p>This feature requires hardware support from the GPU driver.
     * See <a href="http://en.wikipedia.org/wiki/Quad_buffering">http://en.wikipedia.org/wiki/Quad_buffering</a><br>
     * Once enabled, filters or scene processors that handle 3D stereo rendering
     * could use this feature to render using hardware 3D stereo.</p>
     *
     * @param value true to enable 3-D stereo, false to disable (default=false)
     */
    public void setStereo3D(boolean value) {
        putBoolean("Stereo3D", value);
    }

    /**
     * Sets the application icons to be used, with the most preferred first.
     * For Windows, you should supply at least one 16x16 icon and one 32x32. The former is used for the title/task bar,
     * the latter for the alt-tab icon.
     * Linux (and similar platforms) expect one 32x32 icon.
     * Mac OS X should be supplied one 128x128 icon.
     * <br>
     * The icon is used for the settings window, and the LWJGL render window.
     * Note that a bug in Java 6 (bug ID 6445278, currently hidden but available in Google cache) currently prevents
     * the icon working for alt-tab on the settings dialog in Windows.
     *
     * @param value An array of BufferedImages to use as icons.
     * (Default: not set)
     */
    public void setIcons(Object[] value) {
        put("Icons", value);
    }

    /**
     * Sets the path of the settings dialog image to use.
     * <p>
     * The image will be displayed in the settings dialog when the
     * application is started.
     * </p>
     * (Default: /com/jme3/app/Monkey.png)
     *
     * @param path The path to the image in the classpath.
     */
    public void setSettingsDialogImage(String path) {
        putString("SettingsDialogImage", path);
    }

    /**
     * Enable or disable gamma correction. If enabled, the main framebuffer will
     * be configured for sRGB colors, and sRGB images will be linearized.
     * <p>
     * Gamma correction requires a GPU that supports GL_ARB_framebuffer_sRGB;
     * otherwise this setting will be ignored.
     *
     * @param gammaCorrection true to enable, false to disable (Default : true)
     */
    public void setGammaCorrection(boolean gammaCorrection) {
        putBoolean("GammaCorrection", gammaCorrection);
    }

    /**
     * Get the frame rate.
     *
     * @return the maximum rate (in frames per second), or -1 for unlimited
     * @see #setFrameRate(int)
     */
    public int getFrameRate() {
        return getInteger("FrameRate");
    }

    /**
     * Get the use input state.
     *
     * @return true if input is enabled, false if it's disabled
     * @see #setUseInput(boolean)
     */
    public boolean useInput() {
        return getBoolean("UseInput");
    }

    /**
     * Get the renderer
     *
     * @return the graphics renderer's name and version,
     * for example "LWJGL-OpenGL33"
     * @see #setRenderer(java.lang.String)
     */
    public String getRenderer() {
        return getString("Renderer");
    }

    /**
     * Get the width
     *
     * @return the width of the default frame buffer (in pixels)
     * @see #setWidth(int)
     */
    public int getWidth() {
        return getInteger("Width");
    }

    /**
     * Get the height
     *
     * @return the height of the default frame buffer (in pixels)
     * @see #setHeight(int)
     */
    public int getHeight() {
        return getInteger("Height");
    }

    /**
     * Get the width of the window
     *
     * @return the width of the window (in pixels)
     * @see #setWindowSize(int, int)
     */
    public int getWindowWidth() {
        int w = getInteger("WindowWidth");
        return w != Integer.MIN_VALUE ? w : getWidth();
    }

    /**
     * Get the height of the window
     *
     * @return the height of the window (in pixels)
     * @see #setWindowSize(int, int)
     */
    public int getWindowHeight() {
        int h = getInteger("WindowHeight");
        return h != Integer.MIN_VALUE ? h : getHeight();
    }

    /**
     * Get the width
     *
     * @return the minimum width for the rendering display (in pixels)
     * @see #setWidth(int)
     */
    public int getMinWidth() {
        return getInteger("MinWidth");
    }

    /**
     * Get the height
     *
     * @return the minimum height for the rendering display (in pixels)
     * @see #setHeight(int)
     */
    public int getMinHeight() {
        return getInteger("MinHeight");
    }

    /**
     * Get the bits per pixel
     *
     * @return the number of color bits per rendered pixel
     * @see #setBitsPerPixel(int)
     */
    public int getBitsPerPixel() {
        return getInteger("BitsPerPixel");
    }

    /**
     * Get the frequency
     *
     * @return the refresh rate of the (full-screen) display (in Hertz)
     * @see #setFrequency(int)
     */
    public int getFrequency() {
        return getInteger("Frequency");
    }

    /**
     * Get the number of depth bits
     *
     * @return the number of depth bits per rendered pixel
     * @see #setDepthBits(int)
     */
    public int getDepthBits() {
        return getInteger("DepthBits");
    }

    /**
     * Android Only
     * Get the number of alpha bits for the surface view to use.
     *
     * @return the number of alpha bits per rendered pixel
     * @see #setAlphaBits(int)
     */
    public int getAlphaBits() {
        return getInteger("AlphaBits");
    }

    /**
     * Get the number of stencil bits
     *
     * @return the number of stencil bits per rendered pixel
     * @see #setStencilBits(int)
     */
    public int getStencilBits() {
        return getInteger("StencilBits");
    }

    /**
     * Get the number of samples
     *
     * @return the number of samples per pixel (for multisample anti-aliasing)
     * @see #setSamples(int)
     */
    public int getSamples() {
        return getInteger("Samples");
    }

    /**
     * Get the application title
     *
     * @return the title text
     * @see #setTitle(java.lang.String)
     */
    public String getTitle() {
        return getString("Title");
    }

    /**
     * Test whether vertical synchronization should be enabled.
     *
     * @return true for enabled, false for disabled
     * @see #setVSync(boolean)
     */
    public boolean isVSync() {
        return getBoolean("VSync");
    }

    /**
     * Get the fullscreen state
     *
     * @return true for fullscreen display, false for windowed display
     * @see #setFullscreen(boolean)
     */
    public boolean isFullscreen() {
        return getBoolean("Fullscreen");
    }

    /**
     * Gets how supporting backends enter fullscreen.
     *
     * @return one of {@link #FULLSCREEN_MODE_BORDERLESS_WINDOW} or
     * {@link #FULLSCREEN_MODE_EXCLUSIVE_FULLSCREEN}
     * @see #setFullscreenMode(java.lang.String)
     */
    public String getFullscreenMode() {
        String mode = getString("FullscreenMode", FULLSCREEN_MODE_BORDERLESS_WINDOW);
        if (!FULLSCREEN_MODE_EXCLUSIVE_FULLSCREEN.equals(mode)) {
            return FULLSCREEN_MODE_BORDERLESS_WINDOW;
        }
        return mode;
    }

    /**
     * Get the use joysticks state
     *
     * @return true to enable joystick input, false to disable it
     * @see #setUseJoysticks(boolean)
     */
    public boolean useJoysticks() {
        return !getBoolean("DisableJoysticks");
    }

    /**
     * Get whether joystick rumble may be redirected to device rumble.
     *
     * @return true to redirect joystick rumble to device rumble when supported
     * @see #setOnDeviceJoystickRumble(boolean)
     */
    public boolean isOnDeviceJoystickRumble() {
        return getBoolean("OnDeviceJoystickRumble");
    }

    /**
     * Get the Android sensor joystick state.
     *
     * @return true to expose Android device orientation sensors as a joystick
     * @see #setUseAndroidSensorJoystick(boolean)
     */
    public boolean useAndroidSensorJoystick() {
        return getBoolean("UseAndroidSensorJoystick");
    }

    /**
     * Get whether supporting backends should expose an on-screen virtual joystick.
     *
     * @return true to expose the on-screen virtual joystick
     * @see #setVirtualJoystick(String)
     */
    public boolean isVirtualJoystick() {
        return !VIRTUAL_JOYSTICK_DISABLED.equals(getVirtualJoystickMode());
    }

    /**
     * Get whether supporting backends should expose an on-screen virtual joystick.
     *
     * @return true to expose the on-screen virtual joystick
     * @see #setVirtualJoystick(String)
     */
    public boolean isVirtualJoystickEnabled() {
        return isVirtualJoystick();
    }

    /**
     * Gets the on-screen virtual joystick mode.
     *
     * @return one of {@link #VIRTUAL_JOYSTICK_DISABLED},
     * {@link #VIRTUAL_JOYSTICK_ENABLED}, or {@link #VIRTUAL_JOYSTICK_AUTO}
     */
    public String getVirtualJoystickMode() {
        Object value = get("VirtualJoystick");
        if (value instanceof Boolean) {
            return (Boolean) value ? VIRTUAL_JOYSTICK_ENABLED : VIRTUAL_JOYSTICK_DISABLED;
        }
        if (value instanceof String) {
            String mode = (String) value;
            if (VIRTUAL_JOYSTICK_DISABLED.equalsIgnoreCase(mode)) {
                return VIRTUAL_JOYSTICK_DISABLED;
            } else if (VIRTUAL_JOYSTICK_ENABLED.equalsIgnoreCase(mode)) {
                return VIRTUAL_JOYSTICK_ENABLED;
            } else if (VIRTUAL_JOYSTICK_AUTO.equalsIgnoreCase(mode)) {
                return VIRTUAL_JOYSTICK_AUTO;
            }
        }
        return VIRTUAL_JOYSTICK_AUTO;
    }

    /**
     * Gets the default virtual joystick layout.
     *
     * @return one of {@link #VIRTUAL_JOYSTICK_LAYOUT_XBOX} or
     * {@link #VIRTUAL_JOYSTICK_LAYOUT_DYNAMIC}
     */
    public String getVirtualJoystickDefaultLayout() {
        Object value = get("VirtualJoystickDefaultLayout");
        if (value instanceof String) {
            String layout = (String) value;
            if (VIRTUAL_JOYSTICK_LAYOUT_XBOX.equalsIgnoreCase(layout)) {
                return VIRTUAL_JOYSTICK_LAYOUT_XBOX;
            } else if (VIRTUAL_JOYSTICK_LAYOUT_DYNAMIC.equalsIgnoreCase(layout)) {
                return VIRTUAL_JOYSTICK_LAYOUT_DYNAMIC;
            }
        }
        return VIRTUAL_JOYSTICK_LAYOUT_DYNAMIC;
    }

    /**
     * Get the audio renderer
     *
     * @return the audio renderer's name, for example "OPENAL"
     * @see #setAudioRenderer(java.lang.String)
     */
    public String getAudioRenderer() {
        return getString("AudioRenderer");
    }

    /**
     * Get the stereo 3D state
     *
     * @return true if 3-D stereo is enabled, otherwise false
     * @see #setStereo3D(boolean)
     */
    public boolean useStereo3D() {
        return getBoolean("Stereo3D");
    }

    /**
     * Get the icon array
     *
     * @return the pre-existing array
     * @see #setIcons(java.lang.Object[])
     */
    public Object[] getIcons() {
        return (Object[]) get("Icons");
    }

    /**
     * Get the settings dialog image
     *
     * @return a path to the image asset
     * @see #setSettingsDialogImage(java.lang.String)
     */
    public String getSettingsDialogImage() {
        return getString("SettingsDialogImage");
    }

    /**
     * Test whether gamma correction should be enabled.
     *
     * @return true for enabled, false for disabled
     */
    public boolean isGammaCorrection() {
        return getBoolean("GammaCorrection");
    }

    /**
     * Allows the display window to be resized by dragging its edges.
     * <p>
     * Only supported for {@link JmeContext.Type#Display} contexts which
     * are in windowed mode, ignored for other types.
     * The default value is <code>false</code>.
     *
     * @param resizable True to make a resizable window, false to make a fixed
     * size window.
     */
    public void setResizable(boolean resizable) {
        putBoolean("Resizable", resizable);
    }

    /**
     * Determine if the display window can be resized by dragging its edges.
     *
     * @return True if the window is resizable, false if it is fixed size.
     *
     * @see #setResizable(boolean)
     */
    public boolean isResizable() {
        return getBoolean("Resizable");
    }

    /**
     * When enabled the display context will swap buffers every frame.
     * <p>
     * This may need to be disabled when integrating with an external
     * library that handles buffer swapping on its own, e.g. Oculus Rift.
     * When disabled, the engine will process window messages
     * after each frame, but it will not swap buffers. Note that this
     * will cause 100% CPU usage normally as there's no VSync or any framerate
     * caps (unless set via {@link #setFrameRate(int) }).
     * The default is <code>true</code>.
     *
     * @param swapBuffers True to enable buffer swapping, false to disable it.
     */
    public void setSwapBuffers(boolean swapBuffers) {
        putBoolean("SwapBuffers", swapBuffers);
    }

    /**
     * Determine if the display context will swap buffers every frame.
     *
     * @return True if buffer swapping is enabled, false otherwise.
     *
     * @see #setSwapBuffers(boolean)
     */
    public boolean isSwapBuffers() {
        return getBoolean("SwapBuffers");
    }

    /**
     * OpenCL support has been removed from the engine.
     *
     * @param support ignored
     * @deprecated OpenCL support has been removed.
     */
    @Deprecated
    public void setOpenCLSupport(boolean support) {
    }

    /**
     * OpenCL support has been removed from the engine.
     *
     * @return false
     * @deprecated OpenCL support has been removed.
     */
    @Deprecated
    public boolean isOpenCLSupport() {
        return false;
    }

    /**
     * OpenCL support has been removed from the engine.
     *
     * @param chooser ignored
     * @deprecated OpenCL support has been removed.
     */
    @Deprecated
    public void setOpenCLPlatformChooser(Class<?> chooser) {
    }

    /**
     * OpenCL support has been removed from the engine.
     *
     * @return null
     * @deprecated OpenCL support has been removed.
     */
    @Deprecated
    public String getOpenCLPlatformChooser() {
        return null;
    }

    /**
     * Determine if the renderer will be run in Graphics Debug mode, which means every openGL call is checked and
     * if it returns an error code, throw a {@link com.jme3.renderer.RendererException}.<br>
     * Without this, many openGL calls might fail without notice, so turning it on is recommended for development.
     * Graphics Debug mode will also label native objects and group calls on supported renderers. Compatible
     * graphics debuggers will be able to use this data to show a better outlook of your application
     *
     * @return whether the context will be run in Graphics Debug Mode or not
     * @see #setGraphicsDebug(boolean)
     */
    public boolean isGraphicsDebug() {
        return getBoolean("GraphicsDebug");
    }

    /**
     * Set whether the renderer will be run in Graphics Debug mode, which means every openGL call is checked and
     * if it returns an error code, throw a {@link com.jme3.renderer.RendererException}.<br>
     * Without this, many openGL calls might fail without notice, so turning it on is recommended for development.
     * Graphics Debug mode will also label native objects and group calls on supported renderers. Compatible
     * graphics debuggers will be able to use this data to show a better outlook of your application
     *
     * @param debug whether the context will be run in Graphics Debug Mode or not
     * @see #isGraphicsDebug()
     */
    public void setGraphicsDebug(boolean debug) {
        putBoolean("GraphicsDebug", debug);
    }

    /**
     * Determine if the renderer will be run in Graphics Timing mode, which means every openGL call is checked and
     * if it runs for longer than a millisecond, log it.
     *
     * @return whether the context will be run in Graphics Timing Mode or not
     * @see #setGraphicsTiming(boolean)
     */
    public boolean isGraphicsTiming() {
        return getBoolean("GraphicsTiming");
    }

    /**
     * Set whether the renderer will be run in Graphics Timing mode, which means every openGL call is checked and
     * if it runs for longer than a millisecond, log it.
     *
     * @param timing whether the context will be run in Graphics Timing Mode or not
     * @see #isGraphicsTiming()
     */
    public void setGraphicsTiming(boolean timing) {
        putBoolean("GraphicsTiming", timing);
    }

    /**
     * Determine if the renderer will be run in Graphics Trace mode, which means every openGL call is logged so one
     * can trace what openGL commands where executed in which order by the engine.
     *
     * @return whether the context will be run in Graphics Trace Mode or not
     * @see #setGraphicsTrace(boolean)
     */
    public boolean isGraphicsTrace() {
        return getBoolean("GraphicsTrace");
    }

    /**
     * Set whether the renderer will be run in Graphics Trace mode, which means every openGL call is logged so one
     * can trace what openGL commands where executed in which order by the engine.
     *
     * @param trace whether the context will be run in Graphics Trace Mode or not
     * @see #isGraphicsTrace()
     */
    public void setGraphicsTrace(boolean trace) {
        putBoolean("GraphicsTrace", trace);
    }

    /**
     * Returns the active display scale mode.
     * <p>
     * If {@link #setDisplayScaleMode(float)} was not called, this method
     * returns {@link #DISPLAY_SCALE_DISABLED}.
     * <p>
     * Values greater than {@link #DISPLAY_SCALE_DPI_AWARE} mean emulated display
     * scaling. For example, {@code 1.5f} keeps DPI-aware application coordinates
     * while rendering on-screen content to an intermediate framebuffer sized
     * {@code physicalFramebufferSize * 1.5}.
     *
     * @return the active display scale mode
     */
    public float getDisplayScaleMode() {
        Object mode = get("DisplayScaleMode");
        if (mode instanceof Float) {
            return DisplayScaleUtils.normalizeDisplayScaleMode((Float) mode);
        }
        return DISPLAY_SCALE_DISABLED;
    }

    /**
     * Sets the display scale mode. New applications should use this API
     * instead of {@link #setUseRetinaFrameBuffer(boolean)}.
     * <p>
     * Use {@link #DISPLAY_SCALE_DISABLED},
     * {@link #DISPLAY_SCALE_NATIVE_PIXELS}, or
     * {@link #DISPLAY_SCALE_DPI_AWARE} for built-in modes. Values below
     * {@code 1.0}, except {@link #DISPLAY_SCALE_NATIVE_PIXELS}, are normalized
     * to {@link #DISPLAY_SCALE_DISABLED}. Values above
     * {@link #DISPLAY_SCALE_DPI_AWARE} enable emulated display scaling above the
     * physical framebuffer size.
     *
     * @param mode the desired mode
     */
    public void setDisplayScaleMode(float mode) {
        if (!Float.isFinite(mode)) {
            throw new IllegalArgumentException("DisplayScaleMode must be finite.");
        }
        putFloat("DisplayScaleMode", DisplayScaleUtils.normalizeDisplayScaleMode(mode));
    }

    /**
     * Determine whether to use full resolution framebuffers on Retina displays.
     *
     * @return whether to use full resolution framebuffers on Retina displays.
     * @deprecated use {@link #getDisplayScaleMode()} instead.
     */
    @Deprecated
    public boolean isUseRetinaFrameBuffer() {
        return getBoolean("UseRetinaFrameBuffer");
    }

    /**
     * Specifies whether to use full resolution framebuffers on Retina/high-DPI
     * displays where the backend supports requesting them.
     *
     * @param useRetinaFrameBuffer whether to use full resolution framebuffers on Retina displays.
     * @deprecated use {@link #setDisplayScaleMode(float)} instead.
     */
    @Deprecated
    public void setUseRetinaFrameBuffer(boolean useRetinaFrameBuffer) {
        putBoolean("UseRetinaFrameBuffer", useRetinaFrameBuffer);
    }

    /**
     * Tests the state of the Center Window flag.
     *
     * <p>The Center Window flag is used only with LWJGL3 and has no effect on
     * fullscreen windows.
     *
     * @return true to center the window on the desktop, false to position the
     *    window at (WindowXPosition, WindowYPosition)
     * @see #setCenterWindow(boolean)
     */
    public boolean getCenterWindow() {
        return getBoolean("CenterWindow");
    }

    /**
     * Enables or disables the Center Window flag.
     *
     * <p>The Center Window flag is used only with LWJGL3 and has no effect on
     * fullscreen windows. It defaults to true.
     *
     * @param center true to center the window on the desktop, false to position
     *     the window at (WindowXPosition, WindowYPosition)
     */
    public void setCenterWindow(boolean center) {
        putBoolean("CenterWindow", center);
    }

    /**
     * Gets the window's initial X position on the desktop.
     *
     * <p>This setting is used only with LWJGL3, has no effect on fullscreen
     * windows, and is ignored if the Center Window flag is true.
     *
     * @return the initial position of the window's left edge relative to the
     *     left edge of the desktop
     * @see #setCenterWindow(boolean)
     * @see #setWindowXPosition(int)
     */
    public int getWindowXPosition() {
        return getInteger("WindowXPosition");
    }

    /**
     * Sets the window's initial X position on the desktop.
     *
     * <p>This setting is used only with LWJGL3, has no effect on fullscreen
     * windows, and is ignored if the Center Window flag is true. Its default
     * value is 0.
     *
     * @param pos the desired initial position of the window's left edge
     *     relative to the left edge of the desktop
     * @see #setCenterWindow(boolean)
     */
    public void setWindowXPosition(int pos) {
        putInteger("WindowXPosition", pos);
    }

    /**
     * Gets the window's initial Y position on the desktop.
     *
     * <p>This setting is used only with LWJGL3, has no effect on fullscreen
     * windows, and is ignored if the Center Window flag is true.
     *
     * @return the initial position of the window's upper edge relative to the
     *     upper edge of the desktop
     * @see #setCenterWindow(boolean)
     * @see #setWindowYPosition(int)
     */
    public int getWindowYPosition() {
        return getInteger("WindowYPosition");
    }

    /**
     * Sets the window's initial Y position on the desktop.
     *
     * <p>This setting is used only with LWJGL3, has no effect on fullscreen
     * windows, and is ignored if the Center Window flag is true. Its default
     * value is 0.
     *
     * @param pos the desired initial position of the window's upper edge
     *     relative to the upper edge of the desktop
     * @see #setCenterWindow(boolean)
     */
    public void setWindowYPosition(int pos) {
        putInteger("WindowYPosition", pos);
    }

    /**
     * Gets the display number used when creating a window.
     *
     * <p>
     * This setting is used only with LWJGL3, it defines which display to use when creating a OpenGL
     * window.
     *
     * @return the desired display used when creating a OpenGL window
     */
    public int getDisplay() {
        return getInteger("Display");
    }

    /**
     * Sets the display number used when creating a window. The position number is the number in the
     * list of monitors GlfwGetMonitors returns.
     *
     * <p>
     * This setting is used only with LWJGL3, it defines which display to use when creating a OpenGL
     * window. its default value is 0.
     *
     * @param mon the desired display used when creating a OpenGL window
     *
     */
    public void setDisplay(int mon) {
        putInteger("Display", mon);
    }

    /**
     * Prints all key-value pairs stored under a given preferences key
     * in the Java Preferences API to standard output.
     *
     * @param preferencesKey The preferences key (node path) to inspect.
     * @throws BackingStoreException If an exception occurs while accessing the preferences.
     */
    public static void printPreferences(String preferencesKey) throws BackingStoreException {
        Preferences prefs = Preferences.userRoot().node(preferencesKey);
        String[] keys = prefs.keys();

        if (keys == null || keys.length == 0) {
            logger.log(Level.WARNING, "No Preferences found under key: {0}", preferencesKey);
        } else {
            StringBuilder sb = new StringBuilder();
            sb.append("Preferences for key: ").append(preferencesKey);
            for (String key : keys) {
                // Retrieve the value as a String (default fallback for Preferences API)
                String value = prefs.get(key, "[Value Not Found]");
                sb.append("\n * ").append(key).append(" = ").append(value);
            }
            logger.log(Level.INFO, sb.toString());
        }
    }
    /**
     * Sets the preferred native platform for creating the GL context on Linux distributions.
     * <p>
     * This setting is relevant for Linux distributions or derivatives that utilize a Wayland session alongside an X11 via the XWayland bridge.
     * Enabling this option allows the use of GLX for window positioning and/or icon configuration.
     *
     * @param preferred true to prefer GLX (native X11) for the GL context, false to prefer EGL (native Wayland).
     */
    public void setX11PlatformPreferred(boolean preferred) {
        putBoolean("X11PlatformPreferred", preferred);
    }

    /**
     * Determines which native platform is preferred for GL context creation on Linux distributions.
     * <p>
     * This setting is only valid on Linux distributions or derivatives that support Wayland,
     * and it indicates whether GLX (native X11) or EGL (native Wayland) is enabled for the GL context.
     *
     * @return true if GLX is preferred, otherwise false if EGL is preferred (native Wayland).
     */
    public boolean isX11PlatformPreferred() {
        return getBoolean("X11PlatformPreferred");
    }

    /**
     * Set which joystick mapping to use for normalization of controller inputs
     *
     * @param mapper
     *            JOYSTICKS_MAPPER_* constant defining which mapping to use
     */
    public void setJoysticksMapper(String mapper) {
        putString("JoysticksMapper", mapper);
    }

    /**
     * Get which joystick mapping to use for normalization of controller inputs
     *
     * @return name of the joystick mapping
     */
    public String getJoysticksMapper() {
        return getString("JoysticksMapper");
    }

    /**
     * Sets the threshold above which an analog trigger should also generate a button-press event.
     * If the value is set to -1, the trigger will never generate button-press events.
     *
     * <p>
     * This is intended to normalize behavior between controllers that expose triggers as analog
     * axes and controllers that expose triggers as digital buttons.
     *
     * @param threshold the trigger threshold in the range [0, 1] (default: 0.5f)
     */
    public void setJoysticksTriggerToButtonThreshold(float threshold) {
        putFloat("JoysticksTriggerToButtonThreshold", threshold);
    }

    /**
     * Gets the threshold above which an analog trigger should also generate a button-press event.
     *
     * @return the trigger threshold in the range [0, 1] (default: 0.5f)
     * @see #setJoysticksTriggerToButtonThreshold(float)
     */
    public float getJoysticksTriggerToButtonThreshold() {
        return getFloat("JoysticksTriggerToButtonThreshold");
    }

    /**
     * Sets the jitter threshold for joystick axes.
     *
     * <p>
     * Axis movements with a delta smaller than this threshold will be ignored. This is intended to reduce
     * noise from analog joysticks.
     *
     * @param threshold smallest axis change reported
     */
    public void setJoysticksAxisJitterThreshold(float threshold) {
        putFloat("JoysticksAxisJitterThreshold", threshold);
    }

    /**
     * Gets the jitter threshold for joystick axes.
     *
     * @return the jitter threshold
     * @see #setJoysticksAxisJitterThreshold(float)
     */
    public float getJoysticksAxisJitterThreshold() {
        return getFloat("JoysticksAxisJitterThreshold");
    }

    /**
     * Set resource path for a custom SDL game controller database.
     *
     * @param path resource path of the database
     */
    public void setSDLGameControllerDBResourcePath(String path) {
        putString("SDLGameControllerDBResourcePath", path);
    }

    /**
     * Get resource path for a custom SDL game controller database.
     *
     * @return resource path
     */
    public String getSDLGameControllerDBResourcePath() {
        return getString("SDLGameControllerDBResourcePath");
    }
}