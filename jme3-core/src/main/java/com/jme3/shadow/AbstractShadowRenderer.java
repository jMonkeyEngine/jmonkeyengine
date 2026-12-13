/*
 * Copyright (c) 2009-2024 jMonkeyEngine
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

import com.jme3.app.DetailedProfiler;
import com.jme3.backend.Engine;
import com.jme3.bounding.BoundingSphere;
import com.jme3.light.Light;
import com.jme3.math.Matrix4f;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import com.jme3.math.Vector4i;
import com.jme3.renderer.ViewPort;
import com.jme3.renderer.ViewPortArea;
import com.jme3.renderer.camera.Camera;
import com.jme3.texture.Texture;
import com.jme3.util.struct.Struct;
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
 * abstract shadow renderer that holds commons feature to have for a shadow
 * renderer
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

    private static final String SHADOW_MAPS = "Shadow maps";
    private static final String POST_SHADOW = "Post shadow";

    protected final Light.Type lightType;
    protected int nbShadowMaps = 1;
    protected float shadowMapSize;
    protected float shadowIntensity = 0.7f;
    protected Matrix4f[] lightViewProjectionsMatrices;
    protected float edgesThickness = 1.0f;
    protected EdgeFilteringMode edgeFilteringMode = EdgeFilteringMode.Bilinear;
    protected CompareMode shadowCompareMode = CompareMode.Hardware;
    protected boolean renderBackFacesShadows = true;
    protected CullMode preShadowCullMode = CullMode.Back;
    protected float preShadowSlopeBias = 5f;
    protected float preShadowConstantBias = 3f;
    protected DetailedProfiler prof;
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
                    .setFormat(Format.Depth32_SFloat)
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
        startProfiling(SHADOW_MAPS);
        updateShadowCams(scene, viewCam);
        for (int shadowMapIndex = 0; shadowMapIndex < nbShadowMaps; shadowMapIndex++) {
            renderShadowMap(cmd, shadowMapIndex, scene);
        }
        endProfiling();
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
        startProfiling(POST_SHADOW);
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
        endProfiling();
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

    private void startProfiling(String section) {
        if (prof != null) {
            prof.start(section);
        }
    }

    private void endProfiling() {
        if (prof != null) {
            prof.end();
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
     * Sets the filtering mode for shadow edges. See {@link EdgeFilteringMode}
     * for more info.
     *
     * @param filterMode the desired filtering mode (not null)
     */
    final public void setEdgeFilteringMode(EdgeFilteringMode filterMode) {
        if (filterMode == null) {
            throw new IllegalArgumentException("filterMode cannot be null");
        }
        this.edgeFilteringMode = filterMode;
    }

    /**
     * returns the edge filtering mode
     *
     * @see EdgeFilteringMode
     * @return the enum value
     */
    public EdgeFilteringMode getEdgeFilteringMode() {
        return edgeFilteringMode;
    }

    /**
     * Sets the shadow compare mode. See {@link CompareMode} for more info.
     *
     * @param compareMode the desired compare mode (not null)
     */
    final public void setShadowCompareMode(CompareMode compareMode) {
        if (compareMode == null) {
            throw new IllegalArgumentException("Shadow compare mode cannot be null");
        }
        this.shadowCompareMode = compareMode;
    }

    /**
     * returns the shadow compare mode
     *
     * @see CompareMode
     * @return the shadowCompareMode
     */
    public CompareMode getShadowCompareMode() {
        return shadowCompareMode;
    }

    /**
     * How far the shadows are rendered in the view
     *
     * @see #setShadowZExtend(float zFar)
     * @return shadowZExtend
     */
    public float getShadowZExtend() {
        return zFarOverride;
    }

    /**
     * Set the distance from the eye where the shadows will be rendered default
     * value is dynamically computed to the shadow casters/receivers union bound
     * zFar, capped to view frustum far value.
     *
     * @param zFar the zFar values that override the computed one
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
     * Define the length over which the shadow will fade out when using a
     * shadowZextend This is useful to make dynamic shadows fade into baked
     * shadows in the distance.
     *
     * @param length the fade length in world units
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
     * get the length over which the shadow will fade out when using a
     * shadowZextend
     *
     * @return the fade length in world units
     */
    public float getShadowZFadeLength() {
        if (fadeInfo != null) {
            return zFarOverride - fadeInfo.x;
        }
        return 0f;
    }

    /**
     * Returns the shadow intensity.
     *
     * @see #setShadowIntensity(float shadowIntensity)
     * @return shadowIntensity
     */
    public float getShadowIntensity() {
        return shadowIntensity;
    }

    /**
     * Set the shadowIntensity. The value should be between 0 and 1. A 0 value
     * gives a bright and invisible shadow, a 1 value gives a pitch black
     * shadow. The default is 0.7
     *
     * @param shadowIntensity the darkness of the shadow
     */
    final public void setShadowIntensity(float shadowIntensity) {
        this.shadowIntensity = shadowIntensity;
    }

    /**
     * returns the edges thickness
     *
     * @see #setEdgesThickness(int edgesThickness)
     * @return edgesThickness
     */
    public int getEdgesThickness() {
        return (int) (edgesThickness * 10);
    }

    /**
     * Read the number of shadow maps rendered by this renderer.
     *
     * @return count
     */
    public int getNumShadowMaps() {
        return nbShadowMaps;
    }

    /**
     * Read the size of each shadow map rendered by this renderer.
     *
     * @return a map's height (which is also its width, in pixels)
     */
    public int getShadowMapSize() {
        return (int) shadowMapSize;
    }

    /**
     * Sets the shadow edges thickness. Default is 10. Setting it to lower values
     * can help reduce the jagged effect of shadow edges.
     *
     * @param edgesThickness the desired thickness (in tenths of a pixel, default=10)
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
     * Set to true if you want back faces shadows on geometries.
     * Note that back faces shadows will be blended over dark lighten areas and may produce overly dark lighting.
     *
     * This also will automatically adjust the cull mode and the depth bias of the pre shadow pass.
     * You can modify them by using {@link #setPreShadowCullMode(CullMode)} and
     * {@link #setPreShadowDepthBias(float, float)}
     *
     * @param renderBackFacesShadows true or false.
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
     * if this processor renders back faces shadows
     *
     * @return true if this processor renders back faces shadows
     */
    public boolean isRenderBackFacesShadows() {
        return renderBackFacesShadows;
    }

    /**
     * Sets a profiler to measure the rendering of the shadow maps and of the shadows with, as
     * the sections {@value #SHADOW_MAPS} and {@value #POST_SHADOW}.
     *
     * @param profiler profiler to measure with, or null for none
     */
    public void setProfiler(DetailedProfiler profiler) {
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
