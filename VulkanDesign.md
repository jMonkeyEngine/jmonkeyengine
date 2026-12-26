# Vulkan Design

## OpenGL Backend

The OpenGL backend in `com.jme3.opengl` is a port of `GLRenderer` from the master branch. It implements `Engine`
and `CommandBuffer` over LWJGL 3's OpenGL bindings, called directly. The `GL`, `GL2`, `GL3` and `GL4` abstraction
interfaces are not used, because LWJGL 2 support is being dropped. OpenGL ES functionality is deprecated and was not
ported.

The public APIs of `Engine` and `CommandBuffer` were not changed. Where they prevented porting a `GLRenderer`
feature, the limitation is listed below.

### Overview

#### Engine objects as interfaces

Before the port, `Engine` returned concrete Vulkan classes. Those classes are now interfaces with the same names,
and the Vulkan code moved to `Vulkan*` implementations:

| Interface             | Vulkan implementation       | OpenGL implementation   |
|-----------------------|-----------------------------|-------------------------|
| `CommandPool`         | `VulkanCommandPool`         | `GlCommandPool`         |
| `Fence`               | `VulkanFence`               | `GlFence`               |
| `BinarySemaphore`     | `VulkanBinarySemaphore`     | `GlBinarySemaphore`     |
| `TimelineSemaphore`   | `VulkanTimelineSemaphore`   | `GlTimelineSemaphore`   |
| `DescriptorSetLayout` | `VulkanDescriptorSetLayout` | `GlDescriptorSetLayout` |
| `DescriptorPool`      | `VulkanDescriptorPool`      | `GlDescriptorPool`      |
| `DescriptorSet`       | `VulkanDescriptorSet`       | `GlDescriptorSet`       |
| `PipelineLayout`      | `VulkanPipelineLayout`      | `GlPipelineLayout`      |

`AbstractDescriptorSet` holds the logic both descriptor set implementations share: tracking values and artifacts,
and deciding which descriptors need writing. `PipelineLayout.createGraphicsPipeline` creates pipelines, so callers
no longer construct `GraphicsPipeline` themselves.

`ImageTexture` and `VulkanImageLoader` used to wait for the whole queue after an upload. The pool interface no longer
exposes its queue, so they now wait only for the upload's own command buffer.

#### Image views

`ImageView` no longer calls `vkCreateImageView` itself. It asks its image to create the graphics API object, through
`EngineImage.createNativeView(ImageView)`, which returns an `ImageView.Native`. The default implementation creates a
`VulkanNativeView`, and OpenGL images override it. This lets the same `ImageView` class serve every backend.

The legacy OpenGL texture classes were also fixed:

- `GlTexture.getView()` returns the texture itself (it is a view of its image). It used to return null.
- `GlTexture.getSampler()` returns a sampler that reports the texture's current filter, wrap, compare and anisotropy
  settings. It used to return null.
- `GlTexture.getHandle()` follows the current image, since `setImage` can replace the image after construction.
- `GlTexture.read` uses `loadImmutable` in place of the removed `loadTexture`.
- `GlImage` keeps the layout it was last transitioned to, instead of throwing on transitions.

#### Modes

Each distinct mode of OpenGL rendering has its own Engine and CommandBuffer implementations, which share the abstract
base classes `GlEngine` and `GlCommandBuffer`. `GlEngine.create(GlWindow)` picks the mode for the current context.

- **`Gl3Engine` / `Gl3CommandBuffer`:** for OpenGL 3.3 core and later. They use uniform buffers, sampler objects, a
  vertex array object, `glCopyBufferSubData` and `glClearBuffer`. Where the context supports them, they also use:
    - texture storage (4.2)
    - texture views, shader storage buffers, image load/store, `glCopyImageSubData` and fixed-index primitive restart
      (4.3)
    - clip control and `glGetTextureSubImage` (4.5)
    - polygon offset clamp and core anisotropic filtering (4.6)
- **`Gl2Engine` / `Gl2CommandBuffer`:** for OpenGL 2.1 with framebuffer objects.
    - Uniform buffers are emitted as plain uniforms and uploaded for each draw from the buffer's host copy, using
      reflected member offsets.
    - Sampler state is applied to the texture's own parameters.
    - Buffers are copied between their host copies.
    - Attachments are cleared one draw buffer at a time.
    - There are no vertex array objects.

`GlCaps` detects the context's capabilities, ported from `GLRenderer.loadCapabilities` without the ES parts.
`GlState` skips redundant state changes, in the role of `RenderContext`.

#### Execution model

- Command buffers record operations and run them when submitted, on the thread the context is current on.
  Fixed-function state, descriptors, push constants and vertex attributes are applied for each draw.
- OpenGL orders all commands on its single queue. Submission therefore signals a command buffer's completion
  semaphore, and the semaphores it signals, as soon as its commands are issued. `isExecuting()` is always false, and
  cycle listeners are notified before `submit` returns.
- A fence given to a submission inserts a `glFenceSync`, which `Fence.block` waits for with `glClientWaitSync`.
  Contexts without sync objects call `glFinish` instead.
- Resources may be destroyed from any thread. Their OpenGL objects are deleted the next time the engine runs on its
  thread, at a submit, a present or `waitIdle`.

#### Resources

- **`GlBuffer`:** an OpenGL buffer object.
    - Host visible buffers keep a host copy. Writes to it are uploaded lazily with `glBufferSubData` when a command
      reads the buffer. Writes are known either from the `DataBuffer`'s tracker or from `flushCache()`.
    - Writes by commands are downloaded into the host copy by `invalidateCache()`.
    - Host visible buffers report no `HostCoherent` memory, so code written for Vulkan flushes after raw writes.
- **`GlEngineImage`:** a texture, allocated with texture storage where available.
    - Views of the whole image share the image's texture. Other views are OpenGL texture views, created lazily on the
      GL thread.
- **`GlSampler`:**
    - In `Gl3Engine`: a sampler object.
    - In `Gl2Engine`: a state holder whose settings are applied to texture parameters.
    - Samplers without an OpenGL object of their own, such as a `GlTexture`'s, share cached sampler objects matched by
      state.
- **`GlFramebuffers`:**
    - Caches framebuffer objects by their attachments.
    - Provides scratch framebuffers for copies, blits and reads.
    - Resolves engine images, views and legacy `GlImage`s to OpenGL textures. A `GlImage` is created and uploaded on
      demand.
- **`GlEngine` registries:** look up buffers, textures and samplers by handle. Descriptor artifacts only carry
  handles, so they are resolved through these registries.

#### Shaders and pipelines

- `GlShaderModule` compiles Vulkan GLSL to SPIR-V with shaderc, exactly as for Vulkan (`VulkanShaderModule.compile`
  is now public), and keeps the SPIR-V.
- `GlPipeline` cross-compiles the SPIR-V to the context's GLSL with SPIRV-Cross (`GlslCross`) the first time a draw
  uses it. The GLSL version is 330 to 460 in `Gl3Engine`, and 120 to 150 in `Gl2Engine`.
- Translation applies specialization constant values and renames resources so they can be found by name:
    - uniform buffers: block `jme_S<set>_B<binding>`
    - storage buffers: block `jme_SS<set>_B<binding>`
    - combined image samplers: `jme_t<set>_b<binding>`
    - storage images: `jme_i<set>_b<binding>`
    - push constants: plain uniform struct `jme_pc`
    - vertex inputs: `jme_attr<location>`
    - varyings: `jme_v<location>`
    - fragment outputs: `jme_out<location>`
    - struct members: `m<index>`
- Binding decorations are removed. `GlProgram` assigns binding points after linking:
    - `glUniformBlockBinding` for uniform buffers
    - `glShaderStorageBlockBinding` for storage buffers
    - `glUniform1i` for samplers and images
    - `glBindAttribLocation` for vertex inputs
    - `glBindFragDataLocation` for fragment outputs
- `GlPipelineLayout` maps descriptor bindings to flat OpenGL binding points. Uniform buffer bindings, storage buffer
  bindings, texture units and image units are each numbered through set 0, then set 1 and so on, in binding order.
- Push constants are uploaded with `glUniform*` using offsets reflected by SPIRV-Cross, and only when they change.

#### Clip space and presentation

Vulkan's clip space convention is reproduced exactly, including the flipped (negative height) viewports the engine
normally uses:

- **With clip control** (4.5 or `ARB_clip_control`): flipped viewports use the `GL_UPPER_LEFT` origin and unflipped
  viewports use `GL_LOWER_LEFT`, both with a [0, 1] depth range.
- **Without clip control:** the pipeline compiles a program variant per viewport orientation. SPIRV-Cross negates
  clip space Y in the flipped variant and converts depth to [-w, w] in both.
- **Front face:** the front face winding is inverted except for flipped viewports with clip control, which keeps
  Vulkan's facing.

Images therefore hold the same rows, in the same order, as under Vulkan.

`GlPresenter` stands in for a swapchain:

- Frames are drawn to presenter images (`BGRA8_SRGB` when sRGB framebuffers are supported).
- Presenting blits the image to the default framebuffer, flipped to OpenGL's bottom-up row order, and swaps buffers.
- `GL_FRAMEBUFFER_SRGB` is enabled while rendering, because Vulkan always encodes writes to sRGB attachments. It is
  disabled for raw copies and the present blit.

`GlWindow` is a window with an OpenGL context. `SdlGlWindow` creates the newest core profile context available, from
4.6 down to 3.3, and falls back to a 2.1 compatibility context when allowed.

### Limitations imposed by the public API

These are `GLRenderer` features, or OpenGL behaviors, that the port could not express through the unchanged
`Engine` and `CommandBuffer` APIs (and the types they use).

1. **Stencil reference and masks.** `CommandBuffer` has no stencil reference, compare mask or write mask setters,
   and `StencilTest` only carries ops and compare functions. The reference is fixed at 0 and both masks at `0xFF`.
   `GLRenderer` set these from `RenderState`.
2. **Line width.** There is no line width setter, so lines are always 1 pixel wide.
3. **Blend constants.** There is no blend constant setter. Blend factors using the constant color see (0, 0, 0, 0).
4. **Depth bounds.** `PipelineKey` can enable the depth bounds test but carries no bounds, and core OpenGL has no
   depth bounds test. It is ignored.
5. **Per-attachment blending.** `PipelineKey` has a single `ColorBlendAttachment`, which is applied to every color
   attachment. OpenGL 4's independent blending goes unused.
6. **Dynamic buffer offsets.** `cmdBindDescriptors` takes no dynamic offsets, so `UniformBufferDynamic` and
   `StorageBufferDynamic` descriptors behave like their non-dynamic types.
7. **Waiting for later submissions.** Semaphores have no host-side signal, and OpenGL commands run when submitted.
   Waiting on a semaphore that only a later submission signals cannot be honored: it logs a warning once and is
   ignored.
8. **Descriptor types.** OpenGL cannot bind separate samplers and sampled images without combining them in the
   shader, and the API has no way to express that. Those types, uniform/storage texel buffers and input attachments
   are rejected, as are shaders that use separate images or samplers, or subpass inputs.
9. **Vulkan types in the image interface.** `EngineImage.getDevice()` returns a Vulkan `LogicalDevice`, so OpenGL
   images return null.
10. **Vulkan types in descriptor binding.** `BindingLogic.populate` takes Vulkan structs and is unused by the OpenGL
    backend.
11. **Sampler state in descriptor artifacts.** `ImageArtifact` holds only handles. A `GlTexture`'s sampler has no
    OpenGL object (its handle is 0), so the artifact does not describe its sampler state. `GlDescriptorSet` keeps the
    bound values along with the artifacts, and resolves textures from the values when drawing.
12. **Threading.** The `Engine` interface has no threading rules, while OpenGL commands only run on the context's
    thread. Creating buffers, images and samplers, submitting and presenting must happen on that thread. Destruction
    may happen on any thread and is deferred.
13. **Tessellation patch size.** `PipelineKey` has no patch control point count, so the OpenGL default of 3 applies.
14. **Unnormalized sampler coordinates.** OpenGL samplers have no equivalent, so `isUnnormalizedCoords` is ignored.
15. **`GLRenderer` features with no `Engine` or `CommandBuffer` equivalent:**
    - GPU timer and occlusion queries (the GPU profiler)
    - reading framebuffer pixels into arbitrary memory: only image-to-buffer copies are available
    - alpha-to-coverage and point size
    - the background color clear of the main framebuffer
    - the sRGB toggles (`setLinearizeSrgbImages`, `setMainFrameBufferSrgb`)
    - renderbuffers: all attachments are textures
    - render statistics
    - main framebuffer override
    - GL debug output and error checking: `GlEngine.setCheckErrors` was added outside the interface instead
16. **Mipmap generation.** `CommandBuffer.cmdGenerateMipmaps` uses `glGenerateMipmap` (`glGenerateTextureMipmap`
    from 4.5), which needs framebuffer objects and a color-renderable, filterable format: integer formats, RGB sRGB
    formats and RGB float formats are left to `MipMapGenerator`'s host path. OpenGL filters sRGB images in linear space
    and never weights color by alpha, as Vulkan blits do, so `MipMapGenerator` generates sRGB images with alpha on the
    host by default.
17. **Context restart.** The API has no notion of losing the graphics context. `SdlGlWindow`'s context belongs to the
    native window, so recreating the window loses it, and the engine must be destroyed before the window and created
    again for the new one.

### Caveats

These come from OpenGL itself or from the implementation rather than from the public API.

- **No runtime testing.** The backend compiles without errors, and the SPIRV-Cross translation was checked against a
  sample shader for GLSL 450, 330 and 120. Nothing has been run against a real OpenGL context.
- **Not wired in.** Nothing in `App` or `WindowedAppRunner` chooses this backend yet. The entry points are
  `GlEngine.create(GlWindow)` and `SdlGlWindow`.
- **Texture views.** Without OpenGL 4.3 or `ARB_texture_view`, views of part of an image, or with another format,
  type or swizzle, share the image's texture and see all of it (a warning is logged once). Texture views also need
  immutable texture storage.
- **Missing formats.** Core OpenGL has no single-channel sRGB format, so `R8_SRGB` is stored as `R8`. It has no
  depth16+stencil format, so `Depth16_UNorm_Stencil8_UInt` is stored as depth24+stencil8.
- **Depth copies.** Copying only the depth of a depth24 image to a buffer uses OpenGL's normalized 32-bit layout,
  which differs from Vulkan's 24 bits in 32.
- **Compressed images.** Reading compressed images back needs OpenGL 4.5. Uploads of compressed images ignore buffer
  row length and image height.
- **Legacy `GlImage`.** It deletes its texture without telling the engine. Cached framebuffers and recorded texture
  parameters could go stale if OpenGL reuses the texture name. Its texture is also created with the target of its
  first use, so copies that resolve it by image properties alone may pick a different target, for example for cube
  maps.
- **Vertex attributes.** They are set up with `glVertexAttribPointer` for every changed draw, rather than with
  vertex attribute binding (4.3).
- **Zero-stride bindings.** These include the null buffer. They become disabled attribute arrays with the constant
  value (0, 0, 0, 1), which matches a null buffer holding zeros.
- **Storage barriers.** After a draw that binds storage buffers or images, every storage buffer bound is marked as
  written and a full `glMemoryBarrier` is issued. Layout transitions to or from `General` also issue a full barrier.
- **Clears and blits.** These disable the scissor test, and clears enable all write masks. Blits disable
  `GL_FRAMEBUFFER_SRGB`, so copies are raw like Vulkan's.
- **`Gl2Engine`.**
    - No storage buffers, storage images, texture views or clip control.
    - Primitive restart needs OpenGL 3.1.
    - Instancing needs `ARB_draw_instanced` and `ARB_instanced_arrays`.
    - Arrays of uniform buffers and multidimensional uniform arrays cannot be emitted as plain uniforms.
    - Every buffer keeps a host copy.
- **Presenter.** It keeps three images and recreates them when the window size changes. Present waits are not needed,
  since OpenGL orders presentation after the frame's commands.
- **Binary semaphores.** They order nothing in OpenGL and only identify themselves.
