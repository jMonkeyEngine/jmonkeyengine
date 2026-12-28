
# 4.0 Guide

## Application

`StateManager` and `JmeContext` are both replaced by `AppRunner`. Runners manage an update loop, and `Apps` can be submitted to the runner for management. `Application` and `AppState` are replaced by `App`, which just have init, update, destroy, error, and request close hooks into an `AppRunner`. Essentially all JME applications are app states.

Windowing is somewhat split off from the update loop. Windows are handled by `Window` separately from `AppRunner`, but you still need to use `WindowedAppRunner` to properly interface windows with the rest of the engine.

Multiple `AppRunners` can be running at once. The idea is to allow background threads to be run from it.

```java
main()
    WindowedAppRunner
        Window
        MyGame
        StatsAppState
        ConstantsVerifierState
        etc...
    AppRunner
        BackgroundWorkState
        etc...
```

```java
import com.jme3.app.App;
import com.jme3.app.AppRunner;

public class MyGame implements App {

    @Override
    public void initialize(AppRunner runner) {
        // called by AppRunner when the runner has completed start up
        // or when the app is first added to the runner
    }

    @Override
    public void update(AppRunner runner) {
        // called on each update tick dispatched by the runner
    }

    @Override
    public void requestClose(AppRunner runner) {
        // called when the runner is requested to stop by some
        // process (usually the window). The main App instance is
        // expected to call runner.stop() to actually stop the runner.
    }

    @Override
    public void destroy(AppRunner runner) {
        // called when [the runner is stopped or when this app is removed
        // from the runner] AND this app has been initialized
    }

    @Override
    public void handleAppError(AppRunner runner, Thread thread, Throwable error) {
        // called when an error occurs that reaches the runner.
        // Errors do not stop the runner.
    }

}
```

No enabled/disabled state is handled by `AppRunner` for apps.

This is all that is necessary to launch a standard OpenGL+SDL `Window` and the projects main application:

```java
Window window = new SdlGlWindow();
MyGame app = new MyGame(window);
AppRunner runner = new WindowedAppRunner(window, app);
runner.start(false);
```

`AppSettings` is currently deprecated. Since projects are more free to create context themselves there is less need to have a start-up settings object like it. I haven't landed on an appropriate replacement yet, so it is still used in a few places. No settings dialog is displayed on start-up yet.

### Engine

`Engine` interfaces with the graphics backend and is the primary way to create graphics objects and allocate graphics memory. `Engine` models Vulkan closely.

### Scheduling and Presentation

`FrameScheduler` dispatches frames-in-flight. `Presenter` exposes color images to render the final on-screen image to (i.e. Vulkan swapchain images).

```java
FrameScheduler scheduler = new FrameScheduler(engine, 3);
Presenter presenter = engine.createPresenter(scheduler, window);
scheduler.add(i -> new InFlightFrame());

public class InFlightFrame implements LogicalFrame {
    
    Semaphore targetAcquired = engine.createBinarySemaphore();
    
    @Override
    public void run(Engine engine, AppRunner runner) {
        if (!presenter.isAvailable()) {
            return; // surface not ready
        }
        Optional<PresentTarget> target = presenter.acquireNextImage(targetAcquired, null, 2000);
        if (target.isEmpty()) {
            return; // no target available
        }
        FrameBuffer out = new FrameBuffer();
        out.addColorTarget(RenderTarget.createColorTarget(target.get().getView()));
        // ... render with output framebuffer
        // synchronize command submission with targetAcquired
        presenter.present(target.get()); // submit target to screen
    }
}
```

## ViewPort

`Camera` is abstracted to an interface with an implementation per camera mode (perspective, parallel projection, GUI, and oblique perspective). Each concrete implementation (except `BaseCamera`) refers to an underlying camera object to get properties/behaviors and overrides the underlying camera where appropriate. Any camera type can be "cast" to any other camera type.

```java
Camera projection = new ProjectionCamera();
Camera parallel = new ParallelCamera(projection);
Camera oblique = new ObliqueCamera(parallel);
// oblique refers to parallel which refers to projection
```

The graphics viewport and scissor are handled by `ViewPort`. `ViewPorts` can be created on-demand without needing a `RenderManager`.

```java
ViewPort vp = new ViewPort(new ProjectionCamera(), window.createArea());
vp.getArea().setArea(.25f, .75f, 0f, 1f);
vp.getLoadStorePolicy()
    .setColorLoad(GpuImage.Load.Load)
    .setColorStore(GpuImage.Store.Store)
    .setDepthLoad(GpuImage.Load.Clear)
    .setDepthStore(GpuImage.Store.DontCare);
```

`FrameBuffer` enforces an exact number of color targets. This is to make setting the color targets less awkward with multiple targets.

```java
FrameBuffer fbo = new FrameBuffer(2);
fbo.setColorTarget(0, RenderTarget.color(colorTex));
fbo.setColorTarget(1, RenderTarget.color(depthTex));
fbo.setDepthStencilTarget(RenderTarget.depth(depthTex));
vp.setOutputFrameBuffer(fbo);
```

## Scene

`Spatial` is replaced by `Scene`.

* Nodes are owned by the scene that created them. Nodes cannot be attached to any other scene.
* All nodes can have meshes attached to them and be rendered as a `Geometry` would have.
* Nodes are identified by `int` IDs. `Node` wraps a node ID
