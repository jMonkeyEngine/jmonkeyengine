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
package com.jme3.shadow;

import com.jme3.backend.Engine;
import com.jme3.bounding.BoundingSphere;
import com.jme3.light.Light;
import com.jme3.math.*;
import com.jme3.profile.AppProfiler;
import com.jme3.profile.SpStep;
import com.jme3.renderer.ViewPort;
import com.jme3.renderer.ViewPortArea;
import com.jme3.renderer.camera.Camera;
import com.jme3.texture.Texture;
import com.jme3.util.struct.Struct;
import com.jme3.vulkan.FormatFeature;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.formats.Format;
import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.vulkan.images.AddressMode;
import com.jme3.vulkan.images.FilterMode;
import com.jme3.vulkan.images.newimage.*;
import com.jme3.vulkan.material.experimental.InstanceBuffer;
import com.jme3.vulkan.material.experimental.PBRPostShadowTechnique;
import com.jme3.vulkan.material.experimental.PBRPreShadowTechnique;
import com.jme3.vulkan.material.experimental.ShadingTechnique;
import com.jme3.vulkan.pipeline.CompareOp;
import com.jme3.vulkan.pipeline.CullMode;
import com.jme3.vulkan.pipeline.framebuffer.FrameBuffer;
import com.jme3.vulkan.pipeline.framebuffer.RenderTarget;
import com.jme3.vulkan.scene.Scene;
import com.jme3.vulkan.util.Flag;

import java.util.*;
import java.util.logging.Logger;

/**
 * An abstract shadow renderer that provides common features for shadow rendering.
 * <p>
 * The renderer is run manually. It renders the scene of a viewport from each of its shadow cameras
 * into a shadow map, with its {@link #setPreShadowTechniques pre shadow techniques}, then renders
 * the scene again over what the viewport rendered, from the viewport's camera, with its
 * {@link #setPostShadowTechniques post shadow techniques}, which multiply how lit each fragment is
 * into the scene's color, e.g.:
 * <pre>{@code
 * scene.getOrCreateTechnique(PBRPreShadowTechnique.class, s -> new PBRPreShadowTechnique(s, engine, frames, 64));
 * scene.getOrCreateTechnique(PBRPostShadowTechnique.class, s -> new PBRPostShadowTechnique(s, engine, frames, 64, 4));
 * scene.setTag(AbstractShadowRenderer.CAST_TAG, node);
 * scene.setTag(AbstractShadowRenderer.RECEIVE_TAG, node);
 * renderer.initialize(engine, frames);
 * ...
 * // each frame, with no frame buffer being rendered to
 * renderer.renderShadowMaps(cmd, viewPort);
 * viewPort.render(cmd, techniques);
 * renderer.renderShadows(cmd, viewPort);
 * }</pre>
 * Each pass is rendered with a {@link ShadowViewPort}, through which the techniques read the
 * {@link ShadowPass} to render. Techniques render casters, the nodes tagged {@value #CAST_TAG},
 * with their shader's {@value ShadowLibrary#PRE_SHADOW} entry points, and receivers, the nodes
 * tagged {@value #RECEIVE_TAG}, with its {@value ShadowLibrary#POST_SHADOW} entry points.
 * <p>
 * Subclasses implement the parts specific to their kind of light: the cameras the shadow maps are
 * rendered from, and the light's values the shadows are computed with.
 *
 * @author Rémy Bouquet aka Nehon
 */
public abstract class AbstractShadowRenderer {

    protected static final Logger logger = Logger.getLogger(AbstractShadowRenderer.class.getName());

    /**
     * Tag of the nodes casting shadows.
     */
    public static final String CAST_TAG = "castShadows";
    /**
     * Tag of the nodes receiving shadows.
     */
    public static final String RECEIVE_TAG = "receiveShadows";

    private static final String PROFILE_NAME = "Shadow";
    private static final String SHADOW_MAPS = "Shadow maps";
    private static final String POST_SHADOW = "Post shadow";
    private static final Format SHADOW_MAP_FORMAT = Format.Depth32_SFloat;

    protected final Light.Type lightType;
    protected int nbShadowMaps = 1;
    protected float shadowMapSize;
    protected float shadowIntensity = 0.7f;
    protected Matrix4f[] lightViewProjectionsMatrices;
    protected float edgesThickness = 1.0f;
    protected EdgeFilteringMode edgeFilteringMode = EdgeFilteringMode.Bilinear;
    /**
     * The compare mode the shadows are rendered with: the {@link #setShadowCompareMode requested}
     * mode, unless the engine cannot compare it in hardware.
     */
    protected CompareMode shadowCompareMode = CompareMode.Hardware;
    // the compare mode last requested, which shadowCompareMode is resolved from
    private CompareMode requestedCompareMode = CompareMode.Hardware;
    protected boolean renderBackFacesShadows = true;
    protected CullMode preShadowCullMode = CullMode.Back;
    protected float preShadowSlopeBias = 5f;
    protected float preShadowConstantBias = 3f;
    protected AppProfiler prof;
    /**
     * fade shadows at distance
     */
    protected float zFarOverride = 0;
    protected Vector2f fadeInfo;
    protected float fadeLength;
    /**
     * true to skip the post pass when there are no shadow casters
     */
    protected boolean skipPostPass = true;
    /**
     * Light-specific values the shadows are computed with, set by
     * {@link #setShadowParameters(ShadowParameters)}.
     */
    protected final ShadowParameters shadowParameters = new ShadowParameters();

    private final ShadowPass pass = new ShadowPass(this);
    private List<Class<? extends ShadingTechnique>> preShadowTechniques =
            Collections.singletonList(PBRPreShadowTechnique.class);
    private List<Class<? extends ShadingTechnique>> postShadowTechniques =
            Collections.singletonList(PBRPostShadowTechnique.class);
    // the viewport of each shadow map, made for the camera it was last rendered from
    private final ShadowViewPort[] mapViewPorts;
    // made for the camera and area of the viewport shadows were last rendered over
    private ShadowViewPort postViewPort;

    private Engine engine;
    private ShadowMap[] shadowMaps;
    private Sampler compareLinearSampler, compareNearestSampler, depthSampler;
    // whether the shadow map format may be sampled with linear filtering, as bilinear hardware
    // comparison does
    private boolean linearDepthFiltering;
    private InstanceBuffer<PassData> passData;
    private final Matrix4f tempMatrix = new Matrix4f();
    private final Vector3f tempVector = new Vector3f();
    private final Vector4f tempVector4 = new Vector4f();

    /**
     * Create an abstract shadow renderer. Subclasses invoke this constructor.
     *
     * @param lightType the type of light casting the shadows: directional, point or spot
     * @param shadowMapSize the size of the rendered shadow maps (512,1024,2048,
     * etc...)
     * @param nbShadowMaps the number of shadow maps rendered (the more shadow
     * maps the more quality, the fewer fps): 1 to 4 for a directional light, 6 for a point light,
     * 1 for a spot light
     */
    protected AbstractShadowRenderer(Light.Type lightType, int shadowMapSize, int nbShadowMaps) {
        int min = 1, max = 1;
        switch (Objects.requireNonNull(lightType, "Light type cannot be null.")) {
            case Directional: max = 4; break;
            case Point: min = max = 6; break;
            case Spot: break;
            default: throw new IllegalArgumentException("Lights of type " + lightType + " cast no shadows.");
        }
        if (nbShadowMaps < min || nbShadowMaps > max) {
            throw new IllegalArgumentException("Number of shadow maps of a " + lightType + " light must be from "
                    + min + " to " + max + ": " + nbShadowMaps);
        }
        if (shadowMapSize < 1) {
            throw new IllegalArgumentException("Shadow map size must be at least 1: " + shadowMapSize);
        }
        this.lightType = lightType;
        this.nbShadowMaps = nbShadowMaps;
        this.shadowMapSize = shadowMapSize;
        lightViewProjectionsMatrices = new Matrix4f[nbShadowMaps];
        for (int i = 0; i < nbShadowMaps; i++) {
            lightViewProjectionsMatrices[i] = new Matrix4f();
        }
        mapViewPorts = new ShadowViewPort[nbShadowMaps];
        setRenderBackFacesShadows(renderBackFacesShadows);
    }

    /**
     * Initializes this renderer, creating its shadow maps. The techniques it renders with are not
     * created by the renderer: they must be created in the scene rendered, with
     * {@link Scene#getOrCreateTechnique}, and those missing are skipped.
     *
     * @param engine engine to create resources with
     * @param frames cycle of frames in flight
     * @throws IllegalStateException if this renderer is already initialized
     */
    public void initialize(Engine engine, FrameCycle frames) {
        if (isInitialized()) {
            throw new IllegalStateException("Shadow renderer is already initialized.");
        }
        this.engine = engine;
        linearDepthFiltering = engine.findSupportedFormat(EngineImage.Tiling.Optimal,
                Flag.of(FormatFeature.SampledImage, FormatFeature.SampledImageFilterLinear),
                SHADOW_MAP_FORMAT).isPresent();
        resolveShadowCompareMode();
        compareLinearSampler = engine.createSampler(createShadowMapSamplerInfo(FilterMode.Linear)
                .setCompare(CompareOp.LessOrEqual));
        compareNearestSampler = engine.createSampler(createShadowMapSamplerInfo(FilterMode.Nearest)
                .setCompare(CompareOp.LessOrEqual));
        depthSampler = engine.createSampler(createShadowMapSamplerInfo(FilterMode.Nearest));
        int size = (int) shadowMapSize;
        shadowMaps = new ShadowMap[nbShadowMaps];
        for (int i = 0; i < nbShadowMaps; i++) {
            shadowMaps[i] = new ShadowMap(engine.createImage(new ImageInfo(EngineImage.Type.TwoDimensional)
                    .setSize(size, size, 1)
                    .setFormat(SHADOW_MAP_FORMAT)
                    .setSamples(1)
                    .setTiling(EngineImage.Tiling.Optimal)
                    .setRoles(Flag.of(EngineImage.Role.DepthStencilAttachment, EngineImage.Role.Sampled))));
        }
        passData = new InstanceBuffer<>(engine, frames, new PassData(), 1);
        skipPostPass = true;
    }

    private static SamplerInfo createShadowMapSamplerInfo(FilterMode filter) {
        return new SamplerInfo()
                .setMinFilter(filter)
                .setMagFilter(filter)
                .setEdgeMode(AddressMode.ClampToEdge, AddressMode.ClampToEdge);
    }

    /**
     * @return true if {@link #initialize(Engine, FrameCycle)} has been called and
     * {@link #cleanup()} has not since
     */
    public boolean isInitialized() {
        return engine != null;
    }

    /**
     * Destroys the shadow maps and the other resources made by {@link #initialize}, and releases
     * the descriptor sets the post shadow techniques rendered this renderer's shadows with, so the
     * renderer may be initialized again. Must not be called while the device may still be using
     * them.
     */
    public void cleanup() {
        if (!isInitialized()) {
            return;
        }
        pass.release();
        Arrays.fill(mapViewPorts, null);
        postViewPort = null;
        for (ShadowMap map : shadowMaps) {
            map.image.destroy(); // also destroys the view
        }
        shadowMaps = null;
        compareLinearSampler.destroy();
        compareNearestSampler.destroy();
        depthSampler.destroy();
        compareLinearSampler = compareNearestSampler = depthSampler = null;
        passData.destroy();
        passData = null;
        skipPostPass = true;
        engine = null;
        linearDepthFiltering = false;
        resolveShadowCompareMode();
    }

    /**
     * Invoked once per frame to update the shadow cams according to the light
     * view.
     *
     * @param scene the scene the shadow maps are rendered for
     * @param viewCam the scene cam
     */
    protected abstract void updateShadowCams(Scene scene, Camera viewCam);

    /**
     * return the shadow camera to use for rendering the shadow map according
     * the given index. Invoked after {@link #updateShadowCams}, right before the shadow map is
     * rendered, so a camera may be updated here and returned for several shadow maps.
     *
     * @param shadowMapIndex the index of the shadow map being rendered
     * @return the shadowCam
     */
    protected abstract Camera getShadowCam(int shadowMapIndex);

    /**
     * This method is called each time shadows are rendered, and is responsible for setting the
     * light-specific values the shadows are computed with.
     *
     * @param parameters the parameters to set, holding the values set last time
     */
    protected abstract void setShadowParameters(ShadowParameters parameters);

    /**
     * @param viewCam a Camera to define the view frustum
     * @return true if the light source bounding box is in the view frustum, within the
     *         {@link #setShadowZExtend shadow z extend} if one is set
     */
    protected abstract boolean checkCulling(Camera viewCam);

    /**
     * Checks that {@code light} is of the {@link #getLightType() type} this renderer casts the
     * shadows of, e.g. for a subclass's light setter.
     *
     * @param light the light, or null
     * @return {@code light}
     * @throws IllegalArgumentException if {@code light} is of another type
     */
    protected Light checkLightType(Light light) {
        if (light != null && light.getType() != lightType) {
            throw new IllegalArgumentException("Expected a " + lightType + " light, got a " + light.getType() + " light.");
        }
        return light;
    }

    /**
     * Tests whether a sphere, e.g. bounding what a light lights, may be seen by {@code viewCam}:
     * whether it intersects the camera's frustum, ending at the
     * {@link #setShadowZExtend shadow z extend} if one is set.
     *
     * @param center center of the sphere in world space
     * @param radius radius of the sphere
     * @param viewCam camera viewing the scene
     * @return true if the sphere may be seen
     */
    protected boolean isInView(Vector3f center, float radius, Camera viewCam) {
        if (zFarOverride > 0) {
            float depth = center.subtract(viewCam.getLocation(), tempVector).dot(viewCam.getDirection());
            if (depth - radius > zFarOverride) {
                return false;
            }
        }
        return viewCam.contains(new BoundingSphere(radius, center)) != Camera.FrustumIntersect.Outside;
    }

    /**
     * Renders the shadow maps for the scene of {@code viewPort}, as seen by its camera, unless the
     * light's shadows cannot be seen. The casters are rendered from each shadow camera with the
     * {@link #setPreShadowTechniques pre shadow techniques}. Must be recorded with no frame buffer
     * being rendered to, and before the shadows are {@link #renderShadows rendered}. The shadow
     * maps are left ready to be sampled.
     *
     * @param cmd command buffer to record into
     * @param viewPort viewport the shadows are to be rendered over
     * @return true if the shadow maps were rendered, false if the light's shadows cannot be
     *         seen, or the viewport has no scene, in which case rendering the shadows does nothing
     * @throws IllegalStateException if this renderer is not initialized
     */
    public boolean renderShadowMaps(CommandBuffer cmd, ViewPort viewPort) {
        checkInitialized();
        skipPostPass = true;
        Scene scene = viewPort.getScene();
        Camera viewCam = viewPort.getCamera();
        if (scene == null || !checkCulling(viewCam)) {
            return false;
        }
        profile(SpStep.ProcPostQueue, SHADOW_MAPS);
        updateShadowCams(scene, viewCam);
        for (int shadowMapIndex = 0; shadowMapIndex < nbShadowMaps; shadowMapIndex++) {
            renderShadowMap(cmd, shadowMapIndex, scene);
        }
        skipPostPass = false;
        return true;
    }

    protected void renderShadowMap(CommandBuffer cmd, int shadowMapIndex, Scene scene) {
        Camera shadowCam = getShadowCam(shadowMapIndex);

        //saving light view projection matrix for this split
        lightViewProjectionsMatrices[shadowMapIndex].set(shadowCam.getViewProjectionMatrix());

        ShadowMap map = shadowMaps[shadowMapIndex];
        ShadowViewPort vp = mapViewPorts[shadowMapIndex];
        if (vp == null || vp.getCamera() != shadowCam) {
            vp = new ShadowViewPort(shadowCam, new ViewPortArea(shadowMapSize, shadowMapSize), pass);
            vp.setOutputFrameBuffer(map.frameBuffer);
            // shadow maps are cleared, and only their depth kept
            vp.getLoadStorePolicy()
                    .setColorLoad(EngineImage.Load.DontCare).setColorStore(EngineImage.Store.DontCare)
                    .setDepthLoad(EngineImage.Load.Clear).setDepthStore(EngineImage.Store.Store);
            mapViewPorts[shadowMapIndex] = vp;
        }
        vp.setScene(scene);
        vp.render(cmd, preShadowTechniques);
        map.image.transitionLayout(cmd, EngineImage.Layout.ShaderReadOnlyOptimal);
    }

    /**
     * Renders the shadows over what {@code viewPort} rendered, from its camera, with the
     * {@link #setPostShadowTechniques post shadow techniques}, after the
     * {@link #renderShadowMaps shadow maps} were rendered for it. Does nothing if the shadow maps
     * were not rendered.
     * <p>
     * Must be recorded with no frame buffer being rendered to, after {@code viewPort} was rendered.
     * The receivers are drawn over the same area of its output framebuffer, testing against its
     * depth without writing to it, and how lit each fragment is gets multiplied into its color.
     *
     * @param cmd command buffer to record into
     * @param viewPort viewport the scene was rendered with, whose output framebuffer holds the
     *                 scene's color and depth, which are kept
     * @throws IllegalStateException if this renderer is not initialized
     */
    public void renderShadows(CommandBuffer cmd, ViewPort viewPort) {
        checkInitialized();
        ShadowPass pass = prepareShadowPass(viewPort.getCamera());
        if (pass == null) {
            return;
        }
        profile(SpStep.ProcPostFrame, POST_SHADOW);
        ShadowViewPort vp = postViewPort;
        if (vp == null || vp.getCamera() != viewPort.getCamera() || vp.getArea() != viewPort.getArea()) {
            vp = new ShadowViewPort(viewPort.getCamera(), viewPort.getArea(), pass);
            // shadows are drawn over the scene, which is kept
            vp.getLoadStorePolicy()
                    .setColorLoad(EngineImage.Load.Load).setColorStore(EngineImage.Store.Store)
                    .setDepthLoad(EngineImage.Load.Load).setDepthStore(EngineImage.Store.Store);
            postViewPort = vp;
        }
        vp.setScene(viewPort.getScene());
        vp.setOutputFrameBuffer(viewPort.getOutputFrameBuffer());
        Vector4i scissor = viewPort.getScissor();
        vp.setScissor(scissor.x, scissor.y, scissor.z, scissor.w);
        vp.render(cmd, postShadowTechniques);
    }

    /**
     * Renders the shadow maps, then the shadows over what {@code viewPort} rendered, e.g. once the
     * scene was rendered with it.
     *
     * @return true if shadows were rendered, false if the light's shadows cannot be seen
     * @see #renderShadowMaps(CommandBuffer, ViewPort)
     * @see #renderShadows(CommandBuffer, ViewPort)
     */
    public boolean render(CommandBuffer cmd, ViewPort viewPort) {
        if (!renderShadowMaps(cmd, viewPort)) {
            return false;
        }
        renderShadows(cmd, viewPort);
        return true;
    }

    /**
     * Prepares the pass rendering the shadows seen by {@code viewCam}, after the shadow maps were
     * {@link #renderShadowMaps rendered}: writes its data for this frame.
     *
     * @param viewCam camera viewing the scene the shadows are rendered over
     * @return the pass, or null if the shadow maps were not rendered, in which case no shadows are
     *         to be rendered
     * @throws IllegalStateException if this renderer is not initialized
     */
    ShadowPass prepareShadowPass(Camera viewCam) {
        checkInitialized();
        if (skipPostPass) {
            return null;
        }
        pass.setIndex(writePassData(viewCam));
        return pass;
    }

    /**
     * Writes the data of the post shadow pass seen by {@code viewCam}, including the values set by
     * {@link #setShadowParameters(ShadowParameters)}.
     *
     * @return index of the pass's data
     */
    private int writePassData(Camera viewCam) {
        setShadowParameters(shadowParameters);
        int index = passData.reserve(1);
        PassData data = passData.get(index);
        data.params.set(tempVector4.set(shadowIntensity, edgesThickness, shadowMapSize, 1f / shadowMapSize));
        if (fadeInfo != null) {
            data.fade.set(tempVector4.set(fadeInfo.x, fadeInfo.y, 0f, 0f));
        } else {
            data.fade.set(tempVector4.set(0f, 0f, 0f, 0f));
        }
        data.cameraLocation.set(toVector4(viewCam.getLocation(tempVector)));
        data.cameraDirection.set(toVector4(viewCam.getDirection(tempVector)));
        data.splits.set(tempVector4.set(shadowParameters.getSplits()));
        data.lightPosition.set(toVector4(shadowParameters.getLightPosition()));
        data.lightDirection.set(toVector4(shadowParameters.getLightDirection()));
        data.inverseViewProjection.set(tempMatrix.set(viewCam.getViewProjectionMatrix()).invertLocal());
        for (int i = 0; i < nbShadowMaps; i++) {
            data.lightViewProjections.get(i).set(lightViewProjectionsMatrices[i]);
        }
        passData.flush();
        return index;
    }

    private Vector4f toVector4(Vector3f v) {
        return tempVector4.set(v.x, v.y, v.z, 0f);
    }

    ShadowMap[] getShadowMaps() {
        return shadowMaps;
    }

    InstanceBuffer<PassData> getPassData() {
        return passData;
    }

    private void checkInitialized() {
        if (!isInitialized()) {
            throw new IllegalStateException("Shadow renderer is not initialized.");
        }
    }

    private void profile(SpStep step, String section) {
        if (prof != null) {
            prof.spStep(step, PROFILE_NAME, section);
        }
    }

    /**
     * Sets the techniques the casters are rendered into the shadow maps with, in the order given:
     * every caster is rendered by the first technique that renders it.
     *
     * @param techniques types of the techniques, as created in the scene rendered (default:
     *                   {@link PBRPreShadowTechnique})
     */
    public void setPreShadowTechniques(Collection<Class<? extends ShadingTechnique>> techniques) {
        preShadowTechniques = Collections.unmodifiableList(new ArrayList<>(techniques));
    }

    /**
     * @return the types of the techniques the casters are rendered into the shadow maps with
     */
    public List<Class<? extends ShadingTechnique>> getPreShadowTechniques() {
        return preShadowTechniques;
    }

    /**
     * Sets the techniques the shadows are rendered over the receivers with, in the order given:
     * every receiver is rendered by the first technique that renders it.
     *
     * @param techniques types of the techniques, as created in the scene rendered (default:
     *                   {@link PBRPostShadowTechnique})
     */
    public void setPostShadowTechniques(Collection<Class<? extends ShadingTechnique>> techniques) {
        postShadowTechniques = Collections.unmodifiableList(new ArrayList<>(techniques));
    }

    /**
     * @return the types of the techniques the shadows are rendered over the receivers with
     */
    public List<Class<? extends ShadingTechnique>> getPostShadowTechniques() {
        return postShadowTechniques;
    }

    /**
     * @return the type of the light casting the shadows
     */
    public Light.Type getLightType() {
        return lightType;
    }

    /**
     * Gets a shadow map, e.g. to display it for debugging. Its depth is read without comparison.
     *
     * @param shadowMapIndex the index of the shadow map
     * @return the shadow map's texture, or null if this renderer is not initialized
     */
    public Texture getShadowMap(int shadowMapIndex) {
        return shadowMaps != null ? shadowMaps[shadowMapIndex].depthTexture : null;
    }

    /**
     * Sets the filtering mode for shadow edges. This affects the smoothness of
     * shadow boundaries.
     * <p>
     * {@link EdgeFilteringMode#Bilinear Bilinear} filtering compares the shadow maps with linear
     * filtering when the {@link #setShadowCompareMode compare mode} is
     * {@link CompareMode#Hardware Hardware}. If the engine cannot filter the shadow maps' format
     * linearly, the shadows are compared in software while this mode is used.
     *
     * @param filterMode The desired filtering mode (cannot be null). See {@link EdgeFilteringMode}
     * for available options.
     */
    final public void setEdgeFilteringMode(EdgeFilteringMode filterMode) {
        if (filterMode == null) {
            throw new IllegalArgumentException("filterMode cannot be null");
        }
        this.edgeFilteringMode = filterMode;
        resolveShadowCompareMode();
    }

    /**
     * Returns the current edge filtering mode for shadows.
     *
     * @return The current {@link EdgeFilteringMode} enum value.
     * @see EdgeFilteringMode
     */
    public EdgeFilteringMode getEdgeFilteringMode() {
        return edgeFilteringMode;
    }

    /**
     * Sets the shadow comparison mode. This determines how shadow map values are
     * compared to generate shadows.
     * <p>
     * If {@link CompareMode#Hardware Hardware} comparison is requested but the engine cannot do
     * it, as when the shadow maps' format cannot be filtered linearly for
     * {@link EdgeFilteringMode#Bilinear Bilinear} filtering, the shadows are compared in
     * {@link CompareMode#Software Software} instead. The engine is known once this renderer is
     * initialized.
     *
     * @param compareMode The desired compare mode (cannot be null). See {@link CompareMode}
     * for available options.
     */
    final public void setShadowCompareMode(CompareMode compareMode) {
        if (compareMode == null) {
            throw new IllegalArgumentException("Shadow compare mode cannot be null");
        }
        this.requestedCompareMode = compareMode;
        resolveShadowCompareMode();
    }

    /**
     * Resolves the compare mode the shadows are rendered with from the requested one, falling
     * back to software comparison where hardware comparison is unsupported.
     */
    private void resolveShadowCompareMode() {
        if (requestedCompareMode == CompareMode.Hardware && isInitialized()
                && edgeFilteringMode == EdgeFilteringMode.Bilinear && !linearDepthFiltering) {
            shadowCompareMode = CompareMode.Software;
        } else {
            shadowCompareMode = requestedCompareMode;
        }
    }

    /**
     * Returns the current shadow comparison mode: the requested mode, or
     * {@link CompareMode#Software Software} if hardware comparison was requested but is
     * unsupported.
     *
     * @return The current {@link CompareMode} enum value.
     * @see CompareMode
     * @see #setShadowCompareMode(CompareMode)
     */
    public CompareMode getShadowCompareMode() {
        return shadowCompareMode;
    }

    /**
     * Returns the maximum distance from the eye where shadows are rendered.
     * A value of 0 indicates that the distance is dynamically computed based on scene bounds.
     *
     * @return The shadow Z-extend distance in world units.
     * @see #setShadowZExtend(float zFar)
     */
    public float getShadowZExtend() {
        return zFarOverride;
    }

    /**
     * Sets the distance from the camera where shadows will be rendered.
     * By default (0), this value is dynamically computed based on the union bound
     * of shadow casters and receivers, capped by the view frustum's far value.
     * Setting a positive value overrides this dynamic computation.
     *
     * @param zFar The zFar value that overrides the computed one. Set to 0 to use dynamic computation.
     */
    public void setShadowZExtend(float zFar) {
        this.zFarOverride = zFar;
        if(zFarOverride == 0){
            fadeInfo = null;
        }else{
            if (fadeInfo != null) {
                fadeInfo.set(zFarOverride - fadeLength, 1f / fadeLength);
            }
        }
    }

    /**
     * Defines the length over which the shadow will fade out when using a
     * custom {@link #setShadowZExtend shadow Z extend}. This is useful for smoothly transitioning
     * dynamic shadows into baked shadows or for preventing abrupt shadow cut-offs.
     *
     * @param length The fade length in world units. Set to 0 to disable fading.
     */
    public void setShadowZFadeLength(float length) {
        if (length == 0) {
            fadeInfo = null;
            fadeLength = 0;
        } else {
            if (zFarOverride == 0) {
                fadeInfo = new Vector2f(0, 0);
            } else {
                fadeInfo = new Vector2f(zFarOverride - length, 1.0f / length);
            }
            fadeLength = length;
        }
    }

    /**
     * Returns the length over which the shadow will fade out when using a
     * custom {@link #setShadowZExtend shadow Z extend}.
     *
     * @return The fade length in world units. Returns 0 if no fading is applied.
     */
    public float getShadowZFadeLength() {
        if (fadeInfo != null) {
            return zFarOverride - fadeInfo.x;
        }
        return 0f;
    }

    /**
     * Returns the current shadow intensity.
     *
     * @return The shadow intensity value, ranging from 0.0 to 1.0.
     * @see #setShadowIntensity(float shadowIntensity)
     */
    public float getShadowIntensity() {
        return shadowIntensity;
    }

    /**
     * Sets the shadow intensity. This value controls the darkness of the shadows.
     * A value of 0.0 results in bright, almost invisible shadows, while 1.0 creates
     * pitch-black shadows. The default value is 0.7.
     *
     * @param shadowIntensity The desired darkness of the shadow, a float between 0.0 and 1.0.
     */
    final public void setShadowIntensity(float shadowIntensity) {
        this.shadowIntensity = shadowIntensity;
    }

    /**
     * Returns the configured shadow edges thickness. The value is returned
     * as an integer representing tenths of a pixel (e.g., 10 for 1.0 pixel).
     *
     * @return The edges thickness in tenths of a pixel.
     * @see #setEdgesThickness(int edgesThickness)
     */
    public int getEdgesThickness() {
        return (int) (edgesThickness * 10);
    }

    /**
     * Returns the number of shadow maps rendered by this renderer.
     *
     * @return The count of shadow maps.
     */
    public int getNumShadowMaps() {
        return nbShadowMaps;
    }

    /**
     * Returns the size (width and height) of each shadow map rendered by this renderer.
     *
     * @return The resolution of a single shadow map in pixels.
     */
    public int getShadowMapSize() {
        return (int) shadowMapSize;
    }

    /**
     * Sets the shadow edges thickness. This parameter influences the
     * smoothness of shadow edges, particularly with PCF (Percentage-Closer Filtering).
     * Setting lower values can help reduce jagged artifacts.
     *
     * @param edgesThickness The desired thickness in tenths of a pixel (e.g., 10 for 1.0 pixel).
     * The value is clamped between 1 and 10. Default is 10.
     */
    public void setEdgesThickness(int edgesThickness) {
        this.edgesThickness = Math.max(1, Math.min(edgesThickness, 10));
        this.edgesThickness *= 0.1f;
    }

    /**
     * Sets the faces of the casters culled when rendering the shadow maps.
     * {@link #setRenderBackFacesShadows(boolean)} sets it too.
     *
     * @param cullMode the cull mode of the pre shadow pass (not null)
     */
    public void setPreShadowCullMode(CullMode cullMode) {
        this.preShadowCullMode = Objects.requireNonNull(cullMode, "Cull mode cannot be null.");
    }

    /**
     * @return the faces of the casters culled when rendering the shadow maps
     */
    public CullMode getPreShadowCullMode() {
        return preShadowCullMode;
    }

    /**
     * Sets the depth bias of the casters rendered to the shadow maps, which pushes them away from
     * the light to keep surfaces from shadowing themselves.
     * {@link #setRenderBackFacesShadows(boolean)} sets it too.
     *
     * @param slopeFactor factor of each polygon's depth slope (default 5)
     * @param constantFactor constant offset, in units of the smallest resolvable depth difference
     *                       (default 3)
     */
    public void setPreShadowDepthBias(float slopeFactor, float constantFactor) {
        this.preShadowSlopeBias = slopeFactor;
        this.preShadowConstantBias = constantFactor;
    }

    /**
     * @return the slope factor of the depth bias of the casters rendered to the shadow maps
     */
    public float getPreShadowSlopeBias() {
        return preShadowSlopeBias;
    }

    /**
     * @return the constant factor of the depth bias of the casters rendered to the shadow maps
     */
    public float getPreShadowConstantBias() {
        return preShadowConstantBias;
    }

    /**
     * Sets whether back faces of geometries should cast shadows.
     * When enabled, shadows cast by the back side of an object can appear.
     * Be aware that back face shadows can sometimes lead to overly dark lighting
     * when blended with existing dark areas.
     *
     * <p>This method also automatically adjusts the cull mode and the depth bias of the
     * pre shadow pass to accommodate back face rendering. You can further modify them by using
     * {@link #setPreShadowCullMode(CullMode)} and {@link #setPreShadowDepthBias(float, float)}.
     *
     * @param renderBackFacesShadows True to enable back face shadows, false to disable.
     */
    public void setRenderBackFacesShadows(boolean renderBackFacesShadows) {
        this.renderBackFacesShadows = renderBackFacesShadows;
        if (renderBackFacesShadows) {
            setPreShadowDepthBias(5, 3);
            setPreShadowCullMode(CullMode.Back);
        } else {
            setPreShadowDepthBias(0, 0);
            setPreShadowCullMode(CullMode.Front);
        }
    }

    /**
     * Checks if this renderer is configured to render shadows from back faces.
     *
     * @return True if back face shadows are enabled, false otherwise.
     */
    public boolean isRenderBackFacesShadows() {
        return renderBackFacesShadows;
    }

    /**
     * Sets a profiler to report the rendering of the shadow maps and of the shadows to, as the
     * steps {@value #SHADOW_MAPS} ({@link SpStep#ProcPostQueue}) and {@value #POST_SHADOW}
     * ({@link SpStep#ProcPostFrame}) of {@value #PROFILE_NAME}.
     *
     * @param profiler profiler to report to, or null for none
     */
    public void setProfiler(AppProfiler profiler) {
        this.prof = profiler;
    }

    /**
     * A shadow map's image, the frame buffer rendering to it, and its texture for each way it is
     * sampled.
     */
    final class ShadowMap {

        private final EngineImage image;
        private final FrameBuffer frameBuffer = new FrameBuffer();
        final Texture compareLinearTexture, compareNearestTexture, depthTexture;

        private ShadowMap(EngineImage image) {
            this.image = image;
            ImageView view = image.createView();
            frameBuffer.setDepthStencilTarget(RenderTarget.createDepthTarget(view));
            compareLinearTexture = new BasicTexture(view, compareLinearSampler);
            compareNearestTexture = new BasicTexture(view, compareNearestSampler);
            depthTexture = new BasicTexture(view, depthSampler);
        }

    }

    /**
     * The data of a post shadow pass, read by {@link ShadowLibrary} as
     * {@value ShadowLibrary#PASS_VECTORS} vectors, a matrix taking four, one per column.
     */
    static class PassData extends Struct {
        final Field<Vector4f> params = add(new Field<>(new Vector4f()));
        final Field<Vector4f> fade = add(new Field<>(new Vector4f()));
        final Field<Vector4f> cameraLocation = add(new Field<>(new Vector4f()));
        final Field<Vector4f> cameraDirection = add(new Field<>(new Vector4f()));
        final Field<Vector4f> splits = add(new Field<>(new Vector4f()));
        final Field<Vector4f> lightPosition = add(new Field<>(new Vector4f()));
        final Field<Vector4f> lightDirection = add(new Field<>(new Vector4f()));
        final Field<Matrix4f> inverseViewProjection = add(new Field<>(new Matrix4f()));
        final List<Field<Matrix4f>> lightViewProjections = new ArrayList<>(ShadowLibrary.MAX_SHADOW_MAPS);
        {
            for (int i = 0; i < ShadowLibrary.MAX_SHADOW_MAPS; i++) {
                lightViewProjections.add(add(new Field<>(new Matrix4f())));
            }
        }
    }

}
