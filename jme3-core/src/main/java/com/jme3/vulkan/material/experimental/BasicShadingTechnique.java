package com.jme3.vulkan.material.experimental;

import com.jme3.backend.Engine;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Mesh;
import com.jme3.util.struct.ShadeableStruct;
import com.jme3.vulkan.alloc.MemoryAllocator;
import com.jme3.vulkan.commands.CommandBuffer;
import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.vulkan.scene.Scene;
import com.jme3.vulkan.shadergen.DescriptorGlobal;
import com.jme3.vulkan.shadergen.PushConstants;
import com.jme3.vulkan.shadergen.Shader;
import com.jme3.vulkan.shadergen.struct.ShaderStructs;

import java.util.List;

/**
 * Base of the simplest {@link ShadingTechnique techniques}: each node is drawn on its own, with the
 * values of the shader's {@link Shader#getPushConstants() push constants} written for it, e.g. its
 * world matrix. Implementations only say what is specific to their shader, in three methods:
 * <ul>
 *     <li>{@link #setupKey}, to add what a node's draw depends on to its {@link RenderKey}: the
 *     {@link RenderKey#addDescriptor descriptor parts}, such as textures, and the
 *     {@link RenderKey#specialize specialization constants};</li>
 *     <li>{@link #setDescriptors}, to assign the shader's descriptor resources from those parts;</li>
 *     <li>and {@link #writeConstants}, to write the push constants of each node.</li>
 * </ul>
 * Render keys are cached, so an implementation reading a node's properties in {@link #setupKey}
 * must {@link #watchProperties watch} their types, e.g. in its constructor, for its keys to be
 * made again when they change. Properties only read in {@link #writeConstants} need not be
 * watched, since that is called for every node drawn.
 * <p>
 * Keys are made with the {@link PipelineKey#create(com.jme3.vulkan.scene.Node, Shader,
 * com.jme3.vulkan.pipeline.PipelineLayout, com.jme3.vulkan.pipeline.framebuffer.FrameBuffer)
 * pipeline key} of the node, its mesh and the LOD {@link #selectLod selected} for it. Nodes with
 * equal keys share a pipeline and descriptor sets, and are drawn one after another.
 *
 * @param <S> shader type
 * @param <C> struct of the shader's push constants, i.e. of the value of its
 *            {@link Shader#getPushConstants() push constants}; any if it declares none
 */
public abstract class BasicShadingTechnique <S extends Shader, C extends ShadeableStruct> extends AbstractShadingTechnique<S> {

    // null if the shader declares no push constants
    private final C constants;
    // null if no stage of the shader uses its push constants, which are then not pushed
    private final PushConstants<?> pushConstants;

    /**
     * Compiles {@code shader} and listens for {@code tag} in {@code scene}.
     *
     * @param scene scene to render
     * @param engine engine to create resources with
     * @param frames cycle of frames in flight
     * @param shader shader to render with, not yet compiled; if it declares push constants, their
     *               struct must be of class {@code C} and have a no-arg constructor
     * @param tag tag of the nodes to render
     * @param descriptorKeyCount number of different keys each descriptor set of the shader is
     *                           allocated for, i.e. the most different parts any one set has
     *                           among the {@link RenderKey render keys} drawn
     */
    @SuppressWarnings("unchecked")
    public BasicShadingTechnique(Scene scene, Engine engine, FrameCycle frames, S shader, String tag, int descriptorKeyCount) {
        super(scene, engine, frames, shader, tag, descriptorKeyCount);
        PushConstants<?> declared = shader.getPushConstants();
        constants = declared != null ? MemoryAllocator.calloc((C)ShaderStructs.newInstance(declared.getValue())) : null;
        pushConstants = shader.getUsedPushConstants();
    }

    /**
     * Adds what drawing {@code node} depends on, besides its pipeline key, mesh and LOD, to its
     * open render key: {@link RenderKey#addDescriptor descriptor parts} holding what
     * {@link #setDescriptors} assigns the descriptor resources from, such as textures, and the
     * values of the shader's {@link RenderKey#specialize specialization constants}. Constants not
     * set keep the default their shader declared. The {@link RenderKey#getPipeline() pipeline key}
     * may be changed here too, e.g. for a render state.
     * <p>
     * The key is cached, so it may only depend on the node's mesh, the property types
     * {@link #watchProperties watched}, the LOD and the viewport's
     * {@link #getKeyContext key context}.
     *
     * @param vp viewport rendering the node
     * @param node node id, of a node {@link #select selected} by this technique
     * @param key open render key of the node, holding its pipeline key, mesh and LOD
     */
    protected abstract void setupKey(ViewPort vp, int node, RenderKey key);

    /**
     * Assigns the resources of the shader's descriptor sets for {@code key}, under its
     * {@link RenderKey#getDescriptor() descriptor key}, e.g. with
     * {@link DescriptorGlobal#setIfUsed}, from the descriptor parts {@link #setupKey} added. Called
     * each frame before the first draw of every descriptor key, so the resources of each set may
     * only depend on what the key's parts of that set tell apart, and resources that are the same
     * for every draw may be assigned under any key. Does nothing if the shader has no descriptors.
     *
     * @param vp viewport being rendered
     * @param key render key of the draw
     */
    protected abstract void setDescriptors(ViewPort vp, RenderKey key);

    /**
     * Writes the values of the push constants for drawing {@code node}, e.g. its world matrix and
     * the camera's view projection matrix. Called before each node is drawn, so the values may
     * depend on anything. Values not written keep those written for the node drawn before, or zero.
     *
     * @param vp viewport being rendered
     * @param node node id, of a node {@link #select selected} by this technique
     * @param key render key of the node
     * @param constants values to push, or null if the shader declares no push constants
     */
    protected abstract void writeConstants(ViewPort vp, int node, RenderKey key, C constants);

    /**
     * Creates the key of {@code node} from its pipeline key, mesh and selected LOD.
     */
    @Override
    protected final RenderKey createRenderKey(ViewPort vp, int node) {
        Mesh mesh = scene.getMesh(node);
        PipelineKey pipeline = PipelineKey.create(scene.getNode(node), shader, layout, vp.getOutputFrameBuffer());
        return new RenderKey(shader, pipeline, mesh, selectLod(node, mesh));
    }

    /**
     * Delegates to {@link #setupKey}.
     */
    @Override
    protected final void configureKey(ViewPort vp, int node, RenderKey key) {
        super.configureKey(vp, node, key);
        setupKey(vp, node, key);
    }

    /**
     * Draws each node of {@code buckets} on its own, binding each pipeline and descriptor key once
     * per bucket and pushing the constants {@link #writeConstants written} for each node.
     */
    @Override
    protected final void renderBuckets(CommandBuffer cmd, ViewPort vp, List<RenderBucket> buckets) {
        PipelineKey boundPipeline = null;
        Object assignedDescriptors = null;
        for (RenderBucket bucket : buckets) {
            RenderKey key = bucket.getKey();
            if (!key.getPipeline().equals(boundPipeline)) {
                boundPipeline = key.getPipeline();
                bindPipeline(cmd, boundPipeline);
            }
            if (!key.getDescriptor().equals(assignedDescriptors)) {
                assignedDescriptors = key.getDescriptor();
                setDescriptors(vp, key);
            }
            shader.bindDescriptors(cmd, key.getDescriptor());
            for (int i = 0, n = bucket.size(); i < n; i++) {
                writeConstants(vp, bucket.get(i), key, constants);
                if (pushConstants != null) {
                    pushConstants.set(cmd, constants.cache().getBytes());
                }
                draw(cmd, key, 1);
            }
        }
    }

}
