package com.jme3.app;

import com.jme3.app.AbstractAppRunner;
import com.jme3.app.App;
import com.jme3.system.AppSettings;
import com.jme3.system.Sync;
import com.jme3.window.AwtCanvasWindow;
import com.jme3.window.Window;
import org.lwjgl.system.Platform;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Runs the main application update loop on a {@link Window}.
 *
 * <p>The loop owns the thread the window lives on: it creates the window,
 * then each frame processes window events, initializes and updates its
 * {@link App}s inside a {@link Window#beginFrame()} /
 * {@link Window#endFrame()} pair and limits the frame rate. On shutdown it
 * destroys the clients, in reverse order, and then the window.</p>
 *
 * <p>Clients are updated in the order they were added. Each client is
 * initialized on the first frame the window can render after it is added,
 * so that a graphics context which only exists inside frames (such as
 * {@link AwtCanvasWindow}'s) is current during initialization. Close requests
 * from the window and errors that end the loop are passed to every client.</p>
 *
 * <p>On macOS the loop runs on the thread that calls {@link #start(boolean)},
 * because GLFW requires its windows to be used from the main thread there.
 * On other platforms it runs on a new thread.</p>
 */
public class WindowedAppRunner extends AbstractAppRunner {

    private static final Logger LOGGER = Logger.getLogger(WindowedAppRunner.class.getName());

    /** Frame rate used while frames are not flushed or cannot be rendered. */
    private static final int IDLE_FRAME_RATE = 20;

    private final Window window;
    private final AppSettings settings = new AppSettings(true);
    private volatile boolean autoFlush = true;

    /**
     * Creates an update loop for the given window.
     *
     * @param window the window to run the loop on
     * @param clients the clients to run, in the order they are initialized and updated
     */
    public WindowedAppRunner(Window window, App... clients) {
        super(clients);
        this.window = window;
    }

    @Override
    protected boolean runOnCallingThread() {
        // NOTE: this is required for Mac OS X!
        return Platform.get() == Platform.MACOSX;
    }

    @Override
    protected void onLoopStart() {
        window.create(settings);
    }

    @Override
    protected void runFrame() {
        window.processEvents();
        if (window.closeIfRequested()) {
            requestClientsClose();
        }
        if (isStopRequested()) {
            return;
        }

        boolean rendered = window.beginFrame();
        if (rendered) {
            try {
                updateClients();
            } finally {
                window.endFrame();
            }
        }

        Sync.sync(rendered && autoFlush ? settings.getFrameRate() : IDLE_FRAME_RATE);
    }

    @Override
    protected void onRestart() {
        try {
            window.destroy();
            window.create(settings);
            LOGGER.fine("Window restarted.");
        } catch (RuntimeException ex) {
            LOGGER.log(Level.SEVERE, "Failed to apply the window settings!", ex);
        }
    }

    @Override
    protected void onLoopEnd() {
        window.destroy();
    }

    /**
     * Enables or disables flushing frames at the settings' frame rate. While
     * disabled, for example when the application loses focus, the loop runs
     * at a low frame rate. Can be called from any thread.
     *
     * @param enabled true to run at the normal frame rate
     */
    public void setAutoFlushFrames(boolean enabled) {
        autoFlush = enabled;
    }

    /**
     * Copies the given settings. Changes take effect when the window is
     * created, or after {@link #restart()}. The frame rate is read every frame.
     *
     * @param settings the settings to copy
     */
    public void setSettings(AppSettings settings) {
        this.settings.copyFrom(settings);
    }

    /**
     * Returns the settings the window is created with.
     *
     * @return the settings
     */
    public AppSettings getSettings() {
        return settings;
    }

}
