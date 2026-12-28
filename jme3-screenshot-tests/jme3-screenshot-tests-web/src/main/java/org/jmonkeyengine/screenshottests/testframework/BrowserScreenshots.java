package org.jmonkeyengine.screenshottests.testframework;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.system.AppSettings;
import java.util.List;
import org.jmonkeyengine.screenshottests.scenarios.animation.ScenarioMotionPath;
import org.jmonkeyengine.screenshottests.scenarios.effects.ScenarioExplosionEffect;
import org.jmonkeyengine.screenshottests.scenarios.gui.ScenarioBitmapText3D;
import org.jmonkeyengine.screenshottests.scenarios.light.pbr.ScenarioPBRSunlight;
import org.jmonkeyengine.screenshottests.scenarios.material.ScenarioSimpleBumps;
import org.jmonkeyengine.screenshottests.scenarios.model.shape.ScenarioBillboard;
import org.jmonkeyengine.screenshottests.scenarios.post.ScenarioFog;
import org.jmonkeyengine.screenshottests.scenarios.scene.instancing.ScenarioInstanceNodeWithPbr;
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
        ScreenshotTest test = createTest(name);
        prepare(test.scenarios.size(), test.framesToTakeScreenshotsOn.size());
        new BrowserScreenshots(test, scenario).start();
    }

    private static ScreenshotTest createTest(String name) {
        switch (name) {
            case "bitmapText":
                return ScenarioBitmapText3D.testBitmapText3D();
            case "billboard":
                return ScenarioBillboard.testBillboard(new Vector3f(5, 6, 14));
            case "sunlight":
                return ScenarioPBRSunlight.testSunlightInputs();
            case "parallax":
                return ScenarioPBRSunlight.testSunlightParallax();
            case "instancing":
                return ScenarioInstanceNodeWithPbr.testInstanceNodeWithPbr();
            case "bumps":
                return ScenarioSimpleBumps.testSimpleBumps();
            case "motionPath":
                return ScenarioMotionPath.testMotionPath();
            case "explosion":
                return ScenarioExplosionEffect.testExplosionEffect();
            case "fog":
                return ScenarioFog.testFog();
            default:
                throw new IllegalArgumentException("Unknown screenshot test " + name);
        }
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
