# jMonkeyEngine 4 Developer Guide

> **Human Note:** I tried to write a developer guide by hand, but I could never get it satisfactory and it was taking a long time, so I had claude generate the whole thing. I reviewed the entire document and edited it where necessary.

jME 4 is a rework of the engine around modern graphics APIs. Vulkan is the primary backend. OpenGL is
still supported, through a backend that implements the same interfaces. Most of the engine's core
abstractions have changed as a result: rendering, scenes, materials, shaders and memory.

This guide gives an overview of each major change and the reason for it. See the Javadoc of the classes
it names for details. `VulkanDesign.md` covers the OpenGL backend in depth.

## Contents

- [Modules](#modules)
- [Applications](#applications)
- [Backends: Engine and CommandBuffer](#backends-engine-and-commandbuffer)
- [Frames and synchronization](#frames-and-synchronization)
- [Resource lifetime](#resource-lifetime)
- [Memory, buffers and structs](#memory-buffers-and-structs)
- [Images and textures](#images-and-textures)
- [Scene](#scene)
- [Cameras and viewports](#cameras-and-viewports)
- [Shading techniques](#shading-techniques)
- [Shaders written in Java, Groovy and Kotlin](#shaders-written-in-java-groovy-and-kotlin)
- [Pipelines and descriptors](#pipelines-and-descriptors)
- [Meshes](#meshes)
- [Lights](#lights)
- [Post-processing, shadows and environment baking](#post-processing-shadows-and-environment-baking)
- [Assets](#assets)
- [Windows and input](#windows-and-input)
- [What was replaced](#what-was-replaced)

## Modules

| Module          | Contents                                                                                     |
|-----------------|----------------------------------------------------------------------------------------------|
| `jme3-core`     | API-agnostic engine: scene, techniques, shader generation, structs, buffers, assets, input  |
| `jme3-vulkan`   | Vulkan backend (`VulkanEngine`, `VulkanInstance`, ...)                                       |
| `jme3-opengl`   | OpenGL 2.1–4.6 backend (`GlEngine`), driven by the same interfaces                           |
| `jme3-agnostic` | `SimpleApplication`, which runs on Vulkan where supported and on OpenGL otherwise            |
| `jme3-effects`  | Post-processing filters and shadows, ported to the new shader system                         |

**Why:** `jme3-core` only depends on interfaces, so everything above the backend works on either API.
Backend code stays in its own module.

## Applications

`Application`, `LegacyApplication`, `AppState` and `AppStateManager` are replaced by two small
interfaces:

- **`AppRunner`** runs the update loop. `WindowedAppRunner` runs it on a window and
  `HeadlessAppRunner` without one.
- **`App`** is anything the runner drives: it is initialized, updated once per frame and destroyed. A
  runner can drive any number of apps. `AbstractAppState` is the familiar enable/disable variant.

`SimpleApplication` (in `jme3-agnostic`) handles the boilerplate:

- picks Vulkan if the system supports it, falling back to OpenGL;
- creates the window, engine, frame scheduler and presenter;
- creates a `Scene` with the PBR and unshaded techniques;
- adds a camera, a viewport and a fly camera.

```java
public class HelloJme4 extends SimpleApplication {
    public static void main(String[] args) {
        new HelloJme4().start();
    }
    @Override
    protected void simpleInit(AppRunner runner) {
        Node node = scene.createRootNode();
        node.setMesh(new Box(engine, 1f, 1f, 1f));
        node.setTag(UnshadedTechnique.TAG);
        node.set(BaseColor.class, ColorRGBA.Blue);
    }
    @Override
    protected void simpleUpdate(AppRunner runner) {}
}
```

**Why:** jME 3's `Application` exposed globals, such as the one viewport, camera and render manager,
that custom rendering had to work around. Splitting "the loop" from "things the loop drives" makes custom
setups simple to write, while `SimpleApplication` still gives a working default.

## Backends: Engine and CommandBuffer

`Renderer`, `RenderManager` and `GLRenderer` are gone. A backend now consists of:

- **`Engine`** creates resources on the device: buffers, images, samplers, shader modules, pipeline
  layouts, descriptor pools, command pools and presenters.
- **`CommandBuffer`** records GPU work, such as draws, dispatches, copies, barriers and binds, and submits it.
- **`Presenter`** shows finished frames, for example on a window's swapchain.

Device objects such as `CommandPool`, `Fence`, `DescriptorSet` and `PipelineLayout` are interfaces with
`Vulkan*` and `Gl*` implementations. API-agnostic enums, such as `Format`, `CompareOp` and `BlendFactor`,
are translated to each API by an `EnumInterpreter`.

`Commands` gives each thread a current command buffer. Code deep in a call stack, such as a buffer that
needs to grow, can record commands without one being passed down:

```java
try (Commands.Session s = Commands.acquire()) {
    s.get().cmdCopy(src, dst, copy, OpLocation.PreferHost);
}
```

**Why:** the engine is modeled on how Vulkan works: work is recorded explicitly and submitted, with no
hidden global state. OpenGL can emulate this model (see `VulkanDesign.md`), but Vulkan can't emulate
OpenGL's model efficiently.

## Frames and synchronization

`FrameScheduler` runs a fixed number of frames in flight, three by default in `SimpleApplication`.
`FrameCycle` tells per-frame resources which frame is active. For example, a `RapidBuffer` keeps one copy
per frame, so the host can write the next frame while the device is still reading the previous one.

`Fence`, `BinarySemaphore` and `TimelineSemaphore` (in `com.jme3.sync`) order work between the host,
the device and the presenter.

**Why:** with several frames in flight, the CPU and GPU work in parallel instead of waiting on each other.
It requires every resource that changes per frame to know which copy it may touch.

## Resource lifetime

Native resources are destroyed through a `ResourceLifecycle`.

- Calling `destroy()` doesn't free a resource straight away. It waits until all submitted GPU work using
  the resource has completed, and until the resources created from it (its dependents) are destroyed.
- A resource that becomes unreachable without being destroyed is caught, logged as a leak and destroyed
  anyway.
- `ResourceLifecycle.flush()` runs pending destruction once per frame.

**Why:** a Vulkan resource must not be destroyed while the GPU might still use it. Tracking this per
resource makes `destroy()` safe to call at any time, from user code.

## Memory, buffers and structs

**Buffers.** `GpuBuffer` is device memory that the host reads and writes through a cache (a `DataBuffer`).
Writes reach the device on `flushCache(CommandBuffer)`. `BufferType` decides where the memory lives:

- `Local`: device-local memory, written through a host copy.
- `Dynamic`: host-visible memory.
- `Readback`: for reading results back on the host.
- `Streaming`: host-visible memory accessed directly by the device.

`RapidBuffer` keeps a copy per frame in flight, for data rewritten every frame. Memory trackers record
which byte ranges are dirty, so only those are uploaded.

**Structs.** In jME 3 you had to "know" how a buffer's bytes were laid out. In jME 4, a `Struct` describes
the layout, and binding it to a buffer gives typed access to the bytes:

```java
public class Material extends Std430Struct {
    public final ColorField color = add(new ColorField());
    public final FloatField roughness = add(new FloatField());
}
```

- `Std140Struct`, `Std430Struct` and `OptimalStruct` follow the GLSL uniform, storage and tightly packed
  (vertex) layout rules. `StructLayout` defines those rules.
- `StructArray` is an array of structs in a buffer. `StructList` additionally owns its buffer and grows it
  on demand, like an `ArrayList`.
- `ConcurrentStructArray` lets several threads write different elements at once.
- The same struct class can be declared in generated shaders (`ShaderStructs`), so the Java and GLSL views
  of a buffer can't drift apart.

**Why:** buffers are where most CPU/GPU bugs hide. A single typed description of each buffer replaces
hand-computed offsets, and it is used by mesh data, material data, lights and shader declarations alike.

## Images and textures

- **Images:** `GpuImage` is an image on the device. `ImageView` views part of one: a range of mip levels,
  array layers or aspects.
- **Samplers:** `Sampler` is now a separate object, describing filtering and addressing.
- **Textures:** `Texture` pairs a view with a sampler. `ImageTexture` also owns its image.
- **Loading:** decoders produce `ImageData` in host memory, and `ImageUploader` uploads it to the device.
- **Render targets:** `FrameBuffer` holds an array of color `RenderTarget`s plus a depth/stencil target.
  The `ViewPort`'s `LoadStorePolicy` decides whether contents are cleared, kept or discarded.

**Why:** these are the concepts Vulkan uses. Separate samplers and views let one image be read in
different ways without copying it, for example per mip level when baking environments.

## Scene

`Spatial`, `Node` and `Geometry` are replaced by **`Scene`**.

- A scene stores all of its nodes in flat arrays and identifies them by `int` id. `Node` is a cheap handle
  pairing an id with its scene. Any node can have children and any node can be drawn: there is no separate
  geometry class.
- Data is attached to nodes as **components**. Most components are **properties**: typed values such as
  `BaseColor`, `Roughness`, `ColorMap` or `CullModeType`, set with `node.set(BaseColor.class, color)`.
  A property's world value can be inherited from parent to child through its `InheritMode`. Listeners are
  told when a world value changes.
- **Tags** (`node.setTag("pbr")`) mark which technique draws a node.
- A `NodeType` defines what a node *is*, such as text or a picture, and a `Control` defines what it *does*.
- Traversal: `depthFirst(node)` and `hierarchyOrdered()` (a node is visited only after all its
  ancestors). The second is what world transform updates use, and the storage is optimized for it.
- A node only exists within the scene that created it. Nodes can't be moved between scenes.

**Why:**

- Speed: object-per-node trees spread nodes across memory, so every traversal jumps around it. Flat arrays
  are traversed in order.
- Flexibility: material data becomes plain per-node properties, so any technique can read what it needs
  without a fixed `Material` class in between.

## Cameras and viewports

- **Cameras.** `Camera` is split into `BaseCamera`, `PerspectiveCamera`, `ParallelCamera`, `GuiCamera` and
  `ObliqueCamera`. Extension cameras forward to a base camera. For example, `new ParallelCamera(perspective)`
  shares the perspective camera's location and rotation, and changes to either are seen by both.
- **Viewports.** A `ViewPort` renders a `Scene` from a `Camera` into a `FrameBuffer`, and no central manager
  owns viewports. The area of the target it draws to (`ViewPortArea`) belongs to the viewport, not the
  camera.
- **Buckets.** Nodes are sorted into named `Bucket`s, such as opaque, transparent and gui. Each bucket draws
  its nodes with the scene's techniques, in its own order. Viewports can use custom buckets.

**Why:** in jME 3, the GUI and other special cases were handled by checks scattered through the renderer.
Separate camera types and configurable buckets put each case in its own class. Since the GUI is now drawn
by its own camera, GUI and scene nodes can no longer share a viewport.

## Shading techniques

Materials (`.j3md`, `Material`, `TechniqueDef`, `TechniqueDefLogic`) are replaced by
**`ShadingTechnique`**: an object that renders the scene nodes it selects, usually by tag.

- **`AbstractShadingTechnique`** compiles one shader and caches a pipeline per `PipelineKey`.
- **Render keys.** For each node it makes a `RenderKey`: the pipeline, specialization constant values,
  mesh, LOD and descriptor resources. Nodes with equal keys are drawn together.
- **Key caching.** `RenderKeyCache` caches keys per node and only rebuilds one when the node's mesh, LOD
  or a property the technique *watches* changes. Without changes, there is no per-frame key work.
- **Instanced techniques.** `InstancedTechnique` draws each group of equal keys with one instanced draw
  call. Per-instance transforms, material slots and bone offsets are written to storage buffers.
  `PBRTechnique` and `UnshadedTechnique` are built on it.
- **Basic techniques.** `BasicShadingTechnique` is the simplest base class. A subclass fills in the render
  key (`setupKey`), assigns descriptors (`setDescriptors`) and writes push constants per node
  (`writeConstants`).
- **Material data.** `StructPipe` and `PerNodeDescriptorPipe` keep per-node material structs and
  descriptor sets up to date from node properties.

**Why:** the jME 3 material system tightly coupled data and shading logic:

- Custom shaders had to fit `TechniqueDefLogic`.
- Material parameter names had to be remembered or looked up.
- Engine globals were a black box.

Now, data lives in typed properties, and each technique decides exactly how it reads them and how it
batches draws.

## Shaders written in Java, Groovy and Kotlin

GLSL files and `.j3md` definitions are replaced by `Shader` subclasses whose methods *generate* GLSL:

- Methods marked `@EntryPoint` are stage entry points. Entry points are selected by their tags, so one
  class can hold several variants, such as default, depth and glow.
- Other methods become GLSL functions when called through the `if (calling()) return call(...)` pattern.
- Values are `Var`s (`Flt`, `Vec3`, `Mat4`, `Sampler2D`, ...). Their operations emit GLSL as they run:
  each operation in a function body becomes its own GLSL variable, so `declare()` calls are no longer
  needed.
- Control flow uses builders: `If`, `ElseIf`, `For`, `While`, `Switch`, and the preprocessor-level `IfDir`.
- Resources are fields: `Global.uniform`, `Global.storage`, `Global.sampler`, `Global.specialization`,
  and push constants. Uniform and storage contents are described by the same `Struct` classes the host
  writes.
- Other shaders can be imported as libraries, such as `Lighting` and `Skinning`.
- Kotlin and Groovy operator overloading work, so `a + b * c`, `v[0]`, `tex(uv)` and `x += 1f` are
  available there.

```java
@EntryPoint(stage = ShaderStage.Fragment)
public void fragment(@In(0) Vec2 texCoord, @Out(0) Vec4 fragColor) {
    Vec4 color = new Vec4(1f, 1f, 1f, 1f);
    If(COLORMAP.use(), () -> color.multLocal(colorMap.use().sample(texCoord)));
    fragColor.set(color);
}
```

The generated GLSL is compiled to SPIR-V with shaderc. The OpenGL backend cross-compiles that SPIR-V to
the context's GLSL version with SPIRV-Cross.

> **Human note:** OpenGL shaders compile from Java -> GLSL -> SPIR-V -> GLSL. GLSL emitted from Java is terribly inefficient, so running it through ShaderC optimizes it before it reaches the graphics driver. If this is not acceptable, we can always feed the initial GLSL straight to the driver.

**Why:**

- Shaders get the compiler's type checking, refactoring and IDE navigation.
- The descriptor set layouts, push constant ranges and vertex inputs a technique needs are derived from
  the shader itself, instead of being kept in sync by hand.
- Specialization constants replace `#define` permutations, so variants don't need recompiling on Vulkan.

## Pipelines and descriptors

- **Pipelines.** `PipelineKey` holds the fixed-function state of a pipeline: depth, blend, cull, stencil,
  topology, vertex input and attachment formats. It replaces `RenderState`. Per-node overrides are
  properties (`DepthTestType`, `Blend`, `CullModeType`, ...). Values Vulkan treats as dynamic state are
  left out on purpose, so they don't split the pipeline cache.
- **Descriptors.** A `DescriptorSetCache` keeps a technique's descriptor sets per node or key, and only
  writes descriptors that changed. Placeholders fill unassigned bindings. Dynamic uniform and storage
  buffers let one set be reused for many draws by shifting its offset.

**Why:** pipelines and descriptor sets are expensive to create in Vulkan. Caching them by exactly the
state that requires a new one keeps draw setup cheap.

## Meshes

`Mesh` is an interface; `BasicMesh` is the general implementation.

- `VertexBuffer.Type` is gone. Vertex attributes are identified by name (`CommonAttributes`) and mapped
  to shader locations by the technique.
- Vertex data is described by structs. Each `VertexAttr` carries the `StructField` that reads and writes
  it. Any attributes can be interleaved in one buffer, and any buffer can be per-vertex or per-instance
  (`InputRate`).
- Index buffers (`IdxBuffer`) hold every level of detail as ranges of one buffer. A per-node
  `LodSelectorType` picks one per viewport.
- A node's mesh can be inherited, so many nodes can share one mesh and be instanced together.

**Why:** fixed attribute types limited what meshes could carry and how they could be packed. Named
attributes plus struct layouts let a mesh carry exactly what its shader needs.

## Lights

- **Storage.** A scene's lights live in `Lights`, created with `Lights.get(scene)`. The scene only stores
  each light's properties.
- **Listeners.** A technique that needs lights on the device registers a `LightListener`, and is told of
  every light added, removed or changed. It can then keep its own copy in any format. `PackedLightBuffer`
  is one such format: every light packed into a single storage buffer.
- **Shaders.** Shaders loop over the lights in that buffer.

**Why:** jME 3 uploaded light data for every lit geometry it drew, and recompiled shaders when the light
count changed (`NB_LIGHTS`). One shared buffer, updated only when lights change, removes both costs.

## Post-processing, shadows and environment baking

> **Human Note:** None of these systems have been tested.

- **Filters.** `Filter` and `FilterPostProcessor` remain. Each filter pass is now a `FilterShader` that
  draws a single triangle covering its target.
- **Shadows.** The shadow renderers in `jme3-effects` (`ShadowLibrary`, `PBRShadows`, `UnshadedShadows`,
  `ShadowFilterShader`) are ported to generated shaders.
- **IBL baking.** Light probe baking uses the same system: `IBLKernels` holds the specular,
  irradiance and BRDF kernels, run by the `EnvBaker` implementations.

**Why:** these effects now use the same shader, pipeline and resource-lifetime machinery as the rest of
the engine, instead of relying on the removed material system.

## Assets

`AssetManager` works as before.

- **Images:** stb (common formats), KTX and WebP. Images are uploaded with `ImageUploader`.
- **Models:** Assimp (`AssimpSceneLoader`) loads each model into its own `Scene`, which can be merged
  into the scene it is rendered in.

**Why:** LWJGL's native loaders cover far more formats than the old Java decoders did. Loading into a
`Scene` matches the new scene model.

> **Human Note:** `AssetManager` actually changed a lot to support asynchronous asset loading and a more predictable and intuitive caching system. Assets can be loaded immutably by `loadImmutable___()`, indicating that a shared asset can be returned, or mutably by `loadMutable___()`, indicating that a new asset should be cloned from a cached asset. The `async` variants of these methods run asynchronously from the calling thread and return a `CompletableFuture`.

## Windows and input

- **`Window`** is the native window that `WindowedAppRunner` drives, with `SdlDisplayWindow` as the main
  implementation. Vulkan and
  OpenGL windows (`SdlVulkanWindow`, `SdlGlWindow`) add the surface or context their backend needs.
- **`InputManager`** reads its input from a window passed to its constructor. SDL implementations cover
  mouse, keyboard and joysticks. `InputManager` is an `App` that can be run directly by an `AppRunner`.

**Why:** SDL3 handles windows and input consistently across platforms, and makes Vulkan surfaces and
OpenGL contexts equally easy to create.

## What was replaced

| jME 3                                              | jME 4                                              |
|----------------------------------------------------|----------------------------------------------------|
| `Application`, `LegacyApplication`, `AppState`     | `AppRunner`, `App`, `AbstractAppState`             |
| `Renderer`, `RenderManager`, `GLRenderer`          | `Engine`, `CommandBuffer`, `Presenter`, `ViewPort` |
| `Spatial`, `Node`, `Geometry`                      | `Scene`, with `Node` handles                       |
| `Material`, `.j3md`, `TechniqueDef`, `RenderState` | `ShadingTechnique`, node properties, `PipelineKey` |
| GLSL files and shader nodes                        | `Shader` subclasses that generate GLSL             |
| `VertexBuffer`, `VertexBuffer.Type`                | `GpuBuffer`, structs, named `VertexAttr`s          |
| `Texture`/`Image` with built-in sampler state      | `GpuImage`, `ImageView`, `Sampler`, `Texture`      |
| `NB_LIGHTS` and per-geometry light uniforms        | `Lights` and `PackedLightBuffer`                   |

A few deprecated types (`com.jme3.renderer.Caps`, `Limits`, `Statistics`) remain only for compatibility.
