package com.jme3.material;

import com.jme3.formats.Format;
import com.jme3.image.GpuImage;
import com.jme3.mesh.CommonAttributes;
import com.jme3.mesh.Mesh;
import com.jme3.mesh.VertexInput;
import com.jme3.pipeline.*;
import com.jme3.pipeline.fbo.FrameBuffer;
import com.jme3.pipeline.fbo.RenderTarget;
import com.jme3.pipeline.graphics.ColorBlendAttachment;
import com.jme3.pipeline.graphics.DepthTest;
import com.jme3.pipeline.graphics.StencilTest;
import com.jme3.scene.Node;
import com.jme3.scene.properties.*;
import com.jme3.shader.Shader;
import com.jme3.util.Flag;

import java.util.*;
import java.util.function.Function;

/**
 * Base identity key for a graphics pipeline, and the
 * fixed-function state it is created from: every render-state parameter that can actually require
 * a distinct pipeline - the
 * Vulkan-native equivalent of what {@code com.jme3.material.RenderState} covers for the
 * classic renderer (depth testing, blending, face culling, stencil operations,
 * wireframe/polygon mode), expressed with this package's own enums instead - plus a
 * mesh's topology, face winding, and primitive-restart setting, and the
 * {@link VertexInput} layout a technique's shader needs to read that mesh. It also holds the
 * state a technique or render target decides rather than a node: the formats and sample count of
 * the attachments rendered to, push constant ranges, specialization constant values, and other rarely changed rasterization state.
 * <p>
 * Deliberately excludes anything Vulkan treats as dynamic state regardless of pipeline
 * identity - line width, depth bias factor/units, and stencil reference/compare/write
 * masks all have a {@code vkCmdSet*} call and never require a different pipeline, only
 * whether a feature is <em>enabled</em> does (hence {@link DepthTest#isBiasEnabled()} is
 * here but no bias value is). Baking dynamic-state values into the key would only
 * fragment the pipeline cache for no benefit.
 * <p>
 * A specific technique's key should extend this with whatever else, beyond render
 * state, actually changes which pipeline one of its nodes needs (e.g. a shader
 * permutation selected by material parameters). A subclass must fold its own fields into
 * {@code equals}/{@code hashCode} alongside {@code super}'s, since two keys with equal
 * render state but different subclass fields still need distinct pipelines.
 */
public class PipelineKey {

    /**
     * The property types {@link #populate(Node)} reads off a node. A cached key made from a node
     * is stale once any of them, or the node's mesh, changes.
     */
    public static final List<Class<? extends Property<?>>> NODE_PROPERTIES = List.of(PolygonModeType.class,
            CullModeType.class, DepthTestType.class, ColorWriteMask.class, Blend.class, Stencil.class);

    /**
     * Gets an object telling apart frame buffers by what {@link #setAttachments} takes from them:
     * equal for frame buffers whose attachments give pipelines rendering to them the same state.
     *
     * @param frameBuffer frame buffer
     * @return comparable description of the frame buffer's attachments
     */
    public static Object attachmentsOf(FrameBuffer frameBuffer) {
        PipelineKey key = new PipelineKey();
        key.setAttachments(frameBuffer);
        return key;
    }

    /**
     * Builds a key from {@code node}'s current render-state components, falling back to
     * this class's defaults for any component {@code node} does not have. Leaves
     * {@link #getVertexInput()} {@link VertexInput#empty() empty}, suitable for a
     * technique whose shader reads vertex data itself (vertex pulling) rather than
     * through the fixed-function vertex input stage.
     *
     * @param node node to read render state from
     * @return a key describing the pipeline {@code node} currently needs
     */
    public static PipelineKey create(Node node) {
        PipelineKey key = new PipelineKey();
        key.populate(node);
        return key;
    }

    /**
     * Builds a key from {@code node}'s current render-state components, the same as
     * {@link #create(Node)}, but also builds {@link #getVertexInput()} from {@code node}'s
     * mesh using {@code attributeLocation} to resolve where each attribute the mesh has
     * belongs in the technique's shader.
     *
     * @param node node to read render state from
     * @param attributeLocation maps a vertex attribute name (e.g. one of
     *                          {@link CommonAttributes})
     *                          to the shader location it occupies, or null if the
     *                          shader doesn't consume that attribute at all
     * @return a key describing the pipeline {@code node} currently needs
     */
    public static PipelineKey create(Node node, Function<String, Integer> attributeLocation) {
        return create(node, attributeLocation, Collections.emptyMap());
    }

    /**
     * Like {@link #create(Node, Function)}, but locations in {@code nullFormats} that
     * {@code node}'s mesh doesn't fill are read from the vertex input layout's null binding
     * (see {@link VertexInput#VertexInput(Function, Map, Mesh)}).
     *
     * @param node node to read render state from
     * @param attributeLocation maps a vertex attribute name to the shader location it
     *                          occupies, or null if the shader doesn't consume it
     * @param nullFormats format to read each shader location with when the mesh doesn't fill it
     * @return a key describing the pipeline {@code node} currently needs
     */
    public static PipelineKey create(Node node, Function<String, Integer> attributeLocation, Map<Integer, Format> nullFormats) {
        PipelineKey key = new PipelineKey();
        key.populate(node, attributeLocation, nullFormats);
        return key;
    }

    /**
     * Creates the key a node needs to be drawn with a shader into a framebuffer.
     *
     * @param node node to read render state from
     * @param shader shader to draw with
     * @param layout pipeline layout, providing the push constant ranges
     * @param frameBuffer framebuffer providing the attachment formats
     * @return the key
     */
    public static PipelineKey create(Node node, Shader shader, PipelineLayout layout, FrameBuffer frameBuffer) {
        PipelineKey key = new PipelineKey();
        key.populate(node, shader.getVertexAttributeLocations()::get, shader.getNullAttributeFormats());
        key.setPushConstants(layout.getPushConstantRanges());
        key.setSpecialization(shader.getSpecializationConstants());
        key.setAttachments(frameBuffer);
        return key;
    }

    /**
     * Reads every property this key understands off {@code node}, keeping this key's
     * current value for anything {@code node} has no override for. Does not touch
     * {@link #getVertexInput()} - see {@link #populate(Node, Function)} for that. A
     * subclass (e.g. a technique's own key) should call this from its own factory method
     * before reading whatever additional properties it adds.
     *
     * @param node node to read render state from
     */
    protected void populate(Node node) {
        Mesh mesh = node.getMesh();
        if (mesh != null) {
            topology = mesh.getTopology();
            winding = mesh.getFaceWinding();
            primitiveRestart = mesh.isPrimitiveRestart();
        }
        polygonMode = node.get(PolygonModeType.class, polygonMode);
        cullMode = node.get(CullModeType.class, cullMode);
        depthTest = node.get(DepthTestType.class, depthTest);
        colorWriteMask = node.get(ColorWriteMask.class, colorWriteMask);
        blend = node.get(Blend.class, blend);
        stencil = node.get(Stencil.class, stencil);
    }

    /**
     * Like {@link #populate(Node)}, but also builds {@link #getVertexInput()} from
     * {@code node}'s mesh, using {@code attributeLocation} to resolve where each
     * attribute the mesh has belongs in the shading technique's shader. Leaves
     * {@link #getVertexInput()} {@link VertexInput#empty() empty} if {@code node} has no
     * mesh.
     *
     * @param node node to read render state from
     * @param attributeLocation maps a vertex attribute name to the shader location it
     *                          occupies, or null if the shader doesn't consume it
     */
    protected void populate(Node node, Function<String, Integer> attributeLocation) {
        populate(node, attributeLocation, Collections.emptyMap());
    }

    /**
     * Like {@link #populate(Node, Function)}, but locations in {@code nullFormats} that
     * {@code node}'s mesh doesn't fill are read from the vertex input layout's null binding.
     *
     * @param node node to read render state from
     * @param attributeLocation maps a vertex attribute name to the shader location it
     *                          occupies, or null if the shader doesn't consume it
     * @param nullFormats format to read each shader location with when the mesh doesn't fill it
     */
    protected void populate(Node node, Function<String, Integer> attributeLocation, Map<Integer, Format> nullFormats) {
        populate(node);
        Mesh mesh = node.getMesh();
        vertexInput = mesh != null ? new VertexInput(attributeLocation, nullFormats, mesh) : VertexInput.empty();
    }

    private Topology topology = Topology.TriangleList;
    private FaceWinding winding = FaceWinding.Clockwise;
    private boolean primitiveRestart = false;
    private PolygonMode polygonMode = PolygonMode.Fill;
    private CullMode cullMode = CullMode.Back;
    private DepthTest depthTest = new DepthTest();
    private Flag<ColorComponent> colorWriteMask = ColorComponent.All;
    private ColorBlendAttachment blend = new ColorBlendAttachment(false);
    private StencilTest stencil = new StencilTest();
    private VertexInput vertexInput = VertexInput.empty();
    private List<PushConstantRange> pushConstants = Collections.emptyList();
    private SpecializationConstants specialization = SpecializationConstants.empty();
    private boolean depthClamp = false;
    private boolean depthBoundsTest = false;
    private boolean rasterizerDiscard = false;
    private LogicOp logicOp = null;
    private int samples = 1;
    private List<Format> colorFormats = Collections.emptyList();
    private Format depthFormat = null;
    private Format stencilFormat = null;
    private Set<DynamicState> dynamicStates = Collections.emptySet();

    private Integer hash;

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        PipelineKey k = (PipelineKey)o;
        return topology == k.topology
                && winding == k.winding
                && primitiveRestart == k.primitiveRestart
                && polygonMode == k.polygonMode
                && cullMode == k.cullMode
                && Objects.equals(depthTest, k.depthTest)
                && Flag.equals(colorWriteMask, k.colorWriteMask)
                && Objects.equals(blend, k.blend)
                && Objects.equals(stencil, k.stencil)
                && Objects.equals(vertexInput, k.vertexInput)
                && pushConstants.equals(k.pushConstants)
                && specialization.equals(k.specialization)
                && depthClamp == k.depthClamp
                && depthBoundsTest == k.depthBoundsTest
                && rasterizerDiscard == k.rasterizerDiscard
                && logicOp == k.logicOp
                && samples == k.samples
                && colorFormats.equals(k.colorFormats)
                && depthFormat == k.depthFormat
                && stencilFormat == k.stencilFormat
                && dynamicStates.equals(k.dynamicStates);
    }

    @Override
    public int hashCode() {
        if (hash == null) {
            hash = Objects.hash(topology, winding, primitiveRestart, polygonMode, cullMode, depthTest,
                    colorWriteMask, blend, stencil, vertexInput, pushConstants, specialization, depthClamp, depthBoundsTest,
                    rasterizerDiscard, logicOp, samples, colorFormats, depthFormat, stencilFormat, dynamicStates);
        }
        return hash;
    }

    /**
     * Returns the topology.
     *
     * @return topology
     */
    public Topology getTopology() {
        return topology;
    }

    /**
     * Sets the topology.
     *
     * @param topology topology
     */
    public void setTopology(Topology topology) {
        this.topology = topology;
    }

    /**
     * Returns the winding.
     *
     * @return winding
     */
    public FaceWinding getWinding() {
        return winding;
    }

    /**
     * Sets the winding.
     *
     * @param winding winding
     */
    public void setWinding(FaceWinding winding) {
        this.winding = winding;
    }

    /**
     * Returns the primitive restart flag.
     *
     * @return primitive restart flag
     */
    public boolean isPrimitiveRestart() {
        return primitiveRestart;
    }

    /**
     * Sets the primitive restart.
     *
     * @param primitiveRestart primitive restart
     */
    public void setPrimitiveRestart(boolean primitiveRestart) {
        this.primitiveRestart = primitiveRestart;
    }

    /**
     * Returns the polygon mode.
     *
     * @return polygon mode
     */
    public PolygonMode getPolygonMode() {
        return polygonMode;
    }

    /**
     * Sets the polygon mode.
     *
     * @param polygonMode polygon mode
     */
    public void setPolygonMode(PolygonMode polygonMode) {
        this.polygonMode = polygonMode;
    }

    /**
     * Returns the cull mode.
     *
     * @return cull mode
     */
    public CullMode getCullMode() {
        return cullMode;
    }

    /**
     * Sets the cull mode.
     *
     * @param cullMode cull mode
     */
    public void setCullMode(CullMode cullMode) {
        this.cullMode = cullMode;
    }

    /**
     * Returns the depth test.
     *
     * @return depth test
     */
    public DepthTest getDepthTest() {
        return depthTest;
    }

    /**
     * Sets the depth test.
     *
     * @param depthTest depth test
     */
    public void setDepthTest(DepthTest depthTest) {
        this.depthTest = depthTest;
    }

    /**
     * Returns the color write mask.
     *
     * @return color write mask
     */
    public Flag<ColorComponent> getColorWriteMask() {
        return colorWriteMask;
    }

    /**
     * Sets the color write mask.
     *
     * @param colorWriteMask color write mask
     */
    public void setColorWriteMask(Flag<ColorComponent> colorWriteMask) {
        this.colorWriteMask = colorWriteMask;
    }

    /**
     * Returns the blend.
     *
     * @return blend
     */
    public ColorBlendAttachment getBlend() {
        return blend;
    }

    /**
     * Sets the blend.
     *
     * @param blend blend
     */
    public void setBlend(ColorBlendAttachment blend) {
        this.blend = blend;
    }

    /**
     * Returns the stencil.
     *
     * @return stencil
     */
    public StencilTest getStencil() {
        return stencil;
    }

    /**
     * Sets the stencil.
     *
     * @param stencil stencil
     */
    public void setStencil(StencilTest stencil) {
        this.stencil = stencil;
    }
    /**
     * Gets the vertex input layout a technique's shader needs to read a node's mesh.
     * Empty (not null) for a technique that reads vertex data itself (vertex pulling)
     * instead of relying on the fixed-function vertex input stage - see
     * {@link VertexInput#empty()}.
     *
     * @return this key's vertex input layout, never null
     */
    public VertexInput getVertexInput() {
        return vertexInput;
    }

    /**
     * Sets the vertex input layout.
     *
     * @param vertexInput layout, never null
     */
    public void setVertexInput(VertexInput vertexInput) {
        this.vertexInput = Objects.requireNonNull(vertexInput, "Use VertexInput.empty() instead of null.");
    }

    /**
     * Gets the push constant ranges the pipeline's layout must have, e.g. a shader's
     * {@link Shader#getPushConstantRanges() ranges}. Part of the key
     * because a pipeline is created against one layout and can't be used with another.
     *
     * @return push constant ranges, empty (not null) if the pipeline has none
     */
    public List<PushConstantRange> getPushConstants() {
        return pushConstants;
    }

    /**
     * Sets the push constant ranges.
     *
     * @param pushConstants push constant ranges the pipeline's layout must have, copied
     */
    public void setPushConstants(List<PushConstantRange> pushConstants) {
        this.pushConstants = pushConstants.isEmpty() ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(pushConstants));
    }

    /**
     * Gets the values given to the shader's specialization constants, e.g. a shader's
     * {@link Shader#getSpecializationConstants() constants}.
     * Part of the key because the values are fixed when a pipeline is created.
     *
     * @return specialization constants, {@link SpecializationConstants#empty() empty} (not null) if
     *         every constant keeps its default
     */
    public SpecializationConstants getSpecialization() {
        return specialization;
    }

    /**
     * Sets the specialization constant values.
     *
     * @param specialization values, never null
     */
    public void setSpecialization(SpecializationConstants specialization) {
        this.specialization = Objects.requireNonNull(specialization, "Use SpecializationConstants.empty() instead of null.");
    }

    /**
     * Returns the depth clamp flag.
     *
     * @return depth clamp flag
     */
    public boolean isDepthClamp() {
        return depthClamp;
    }

    /**
     * Sets the depth clamp.
     *
     * @param depthClamp depth clamp
     */
    public void setDepthClamp(boolean depthClamp) {
        this.depthClamp = depthClamp;
    }

    /**
     * Tests whether the depth bounds test is enabled.
     *
     * @return true if fragments outside the depth bounds are discarded; the bounds themselves
     *         are dynamic state
     */
    public boolean isDepthBoundsTest() {
        return depthBoundsTest;
    }

    /**
     * Sets the depth bounds test.
     *
     * @param depthBoundsTest depth bounds test
     */
    public void setDepthBoundsTest(boolean depthBoundsTest) {
        this.depthBoundsTest = depthBoundsTest;
    }

    /**
     * Returns the rasterizer discard flag.
     *
     * @return rasterizer discard flag
     */
    public boolean isRasterizerDiscard() {
        return rasterizerDiscard;
    }

    /**
     * Sets the rasterizer discard.
     *
     * @param rasterizerDiscard rasterizer discard
     */
    public void setRasterizerDiscard(boolean rasterizerDiscard) {
        this.rasterizerDiscard = rasterizerDiscard;
    }

    /**
     * Returns the logic op.
     *
     * @return logic op applied to color attachments instead of blending, or null if disabled
     */
    public LogicOp getLogicOp() {
        return logicOp;
    }

    /**
     * Sets the logic op.
     *
     * @param logicOp logic op
     */
    public void setLogicOp(LogicOp logicOp) {
        this.logicOp = logicOp;
    }

    /**
     * Returns the sample count.
     *
     * @return number of samples per pixel of the attachments rendered to
     */
    public int getSamples() {
        return samples;
    }

    /**
     * Sets the sample count.
     *
     * @param samples number of samples per pixel of the attachments rendered to: 1, 2, 4, 8, 16, 32 or 64
     * @throws IllegalArgumentException if not a power of two from 1 to 64
     */
    public void setSamples(int samples) {
        if (samples < 1 || samples > 64 || Integer.bitCount(samples) != 1) {
            throw new IllegalArgumentException("Sample count must be a power of two from 1 to 64: " + samples);
        }
        this.samples = samples;
    }

    /**
     * Gets the formats of the color attachments rendered to, in attachment order. Every color
     * attachment is blended with {@link #getBlend()} and written with {@link #getColorWriteMask()}.
     *
     * @return color attachment formats, empty (not null) if there are none
     */
    public List<Format> getColorFormats() {
        return colorFormats;
    }

    /**
     * Sets the color attachment formats.
     *
     * @param colorFormats formats, copied
     */
    public void setColorFormats(List<Format> colorFormats) {
        this.colorFormats = colorFormats.isEmpty() ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(colorFormats));
    }

    /**
     * Returns the depth format.
     *
     * @return format of the depth attachment rendered to, or null if there is none
     */
    public Format getDepthFormat() {
        return depthFormat;
    }

    /**
     * Sets the depth format.
     *
     * @param depthFormat depth format
     */
    public void setDepthFormat(Format depthFormat) {
        this.depthFormat = depthFormat;
    }

    /**
     * Returns the stencil format.
     *
     * @return format of the stencil attachment rendered to, or null if there is none
     */
    public Format getStencilFormat() {
        return stencilFormat;
    }

    /**
     * Sets the stencil format.
     *
     * @param stencilFormat stencil format
     */
    public void setStencilFormat(Format stencilFormat) {
        this.stencilFormat = stencilFormat;
    }

    /**
     * Sets the color, depth and stencil formats and the sample count to those of the attachments of
     * {@code frameBuffer}, so pipelines created from this key can render to it. The depth and stencil
     * formats are taken from the depth/stencil target only for the aspects it is rendered with. If
     * {@code frameBuffer} has no attachments, the sample count is left unchanged.
     *
     * @param frameBuffer frame buffer to render to
     * @throws IllegalArgumentException if the attachments of {@code frameBuffer} don't all have the
     *                                  same sample count
     */
    public void setAttachments(FrameBuffer frameBuffer) {
        int fboSamples = -1;
        List<Format> colors = new ArrayList<>(frameBuffer.getColorTargets().size());
        for (RenderTarget t : frameBuffer.getColorTargets()) {
            colors.add(t.getFormat());
            fboSamples = checkSamples(fboSamples, t);
        }
        setColorFormats(colors);
        RenderTarget ds = frameBuffer.getDepthStencilTarget();
        if (ds != null) {
            depthFormat = ds.getAspects().contains(GpuImage.Aspect.Depth) ? ds.getFormat() : null;
            stencilFormat = ds.getAspects().contains(GpuImage.Aspect.Stencil) ? ds.getFormat() : null;
            fboSamples = checkSamples(fboSamples, ds);
        } else {
            depthFormat = null;
            stencilFormat = null;
        }
        if (fboSamples > 0) {
            setSamples(fboSamples);
        }
    }

    private static int checkSamples(int samples, RenderTarget target) {
        int s = target.getView().getImage().getSamples();
        if (samples > 0 && s != samples) {
            throw new IllegalArgumentException("Frame buffer attachments have different sample counts: " + samples + " and " + s + ".");
        }
        return s;
    }

    /**
     * Gets the states to make dynamic beyond those every pipeline makes dynamic. A pipeline always
     * makes the viewport and scissor dynamic, and the values this key leaves out when the feature
     * that uses them is enabled: line width for line rasterization, depth bias values when depth
     * bias is enabled, depth bounds when the depth bounds test is enabled, and stencil masks and
     * reference when the stencil test is enabled.
     *
     * @return additional dynamic states
     */
    public Set<DynamicState> getDynamicStates() {
        return dynamicStates;
    }

    /**
     * Sets additional dynamic states.
     *
     * @param dynamicStates states, copied
     */
    public void setDynamicStates(Set<DynamicState> dynamicStates) {
        this.dynamicStates = dynamicStates.isEmpty() ? Collections.emptySet()
                : Collections.unmodifiableSet(EnumSet.copyOf(dynamicStates));
    }

}
