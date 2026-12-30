package org.jmonkeyengine.screenshottests.testframework;

import com.jme3.math.FastMath;
import com.jme3.system.AppSettings;
import java.util.List;
import org.teavm.jso.JSBody;

/**
 * Runs one shared scenario per page with the same fixed clock as the desktop and Android tests.
 */
public final class BrowserScreenshots extends TestContainingApp {
    private final List<Integer> frames;
    private int frame;

    private BrowserScreenshots(ScreenshotTest test, int scenario) {
        super(test.scenarios.get(scenario).states);
        frames = test.framesToTakeScreenshotsOn;
        AppSettings settings = new AppSettings(true);
        settings.setResizable(false);
        settings.setResolution(test.resolution.getWidth(), test.resolution.getHeight());
        settings.setDisplayScaleMode(test.displayScaleMode);
        settings.setAudioRenderer(null);
        settings.setUseInput(false);
        setSettings(settings);
        setShowSettings(false);
    }

    public static void main(String[] args) {
        String name = query("test");
        int scenario = Integer.parseInt(query("scenario"));
        FastMath.rand.setSeed(0);
        ScreenshotTest test = ScreenshotCatalog.create(name);
        prepare(test.scenarios.size(), test.framesToTakeScreenshotsOn.size());
        new BrowserScreenshots(test, scenario).start();
    }

    @Override
    public void update() {
        // The WebGL context presents its gamma-corrected buffer after update returns.
        if (frames.contains(frame)) {
            capture(frame);
        }
        super.update();
        frame++;
    }

    @JSBody(params = "name", script = "return new URLSearchParams(location.search).get(name);")
    private static native String query(String name);

    @JSBody(params = {"scenarios", "count"},
            script = "window.captures = {scenarios, count, frames: {}};")
    private static native void prepare(int scenarios, int count);

    @JSBody(params = "frame",
            script = "window.captures.frames[frame] = document.getElementById('jme').toDataURL();")
    private static native void capture(int frame);
}
