package com.jme3.opengl;

import com.jme3.material.PipelineKey;
import com.jme3.pipeline.DynamicState;
import com.jme3.pipeline.Pipeline;
import com.jme3.pipeline.PipelineBindPoint;
import com.jme3.pipeline.PipelineLayout;
import com.jme3.shader.ShaderModule;
import com.jme3.shader.ShaderStage;
import com.jme3.util.destruction.ResourceLifecycle;

import java.util.*;

/**
 * Graphics pipeline of an OpenGL engine: the fixed function state of its {@link PipelineKey},
 * applied when a draw uses it, and an OpenGL program cross compiled from its shader modules.
 * <p>
 * The program is built on the engine's thread when a draw first uses it. Without clip control,
 * the clip space convention of the viewport is compiled into the program, so a pipeline has a
 * variant for flipped (negative height) viewports and one for unflipped viewports.
 */
public class GlPipeline implements Pipeline {

    private final GlEngine engine;
    private final GlPipelineLayout layout;
    private final PipelineKey key;
    private final Map<ShaderStage, GlShaderModule> modules = new EnumMap<>(ShaderStage.class);
    private final GlProgram[] programs = new GlProgram[2];
    private final long id = GlEngine.nextSyntheticHandle();
    private final ResourceLifecycle lifecycle;

    GlPipeline(GlPipelineLayout layout, Collection<? extends ShaderModule> shaders, PipelineKey key) {
        this.engine = layout.getEngine();
        this.layout = layout;
        this.key = key;
        for (ShaderModule m : shaders) {
            if (!(m instanceof GlShaderModule)) {
                throw new IllegalArgumentException("OpenGL pipelines need shader modules of an OpenGL engine.");
            }
            modules.put(m.getStage(), (GlShaderModule)m);
        }
        if (!modules.containsKey(ShaderStage.Vertex)) {
            throw new IllegalArgumentException("Graphics pipeline needs a vertex shader.");
        }
        GlProgram[] p = programs;
        lifecycle = new ResourceLifecycle(this, () -> engine.runOnGlThread(() -> {
            for (int i = 0; i < p.length; i++) {
                if (p[i] != null) {
                    p[i].delete();
                    p[i] = null;
                }
            }
        }));
        engine.getLifecycle().addDependent(lifecycle);
    }

    /**
     * Gets the program for viewports of the given orientation, building it on first use.
     *
     * @param flipped true for flipped (negative height) viewports; ignored with clip control
     * @return the program
     */
    GlProgram getProgram(boolean flipped) {
        boolean clipControl = engine.getCaps().clipControl;
        int index = clipControl || flipped ? 0 : 1;
        if (programs[index] == null) {
            engine.checkGlThread();
            ShaderStage last = lastVertexStage();
            Map<ShaderStage, GlslCross.Result> compiled = new EnumMap<>(ShaderStage.class);
            for (Map.Entry<ShaderStage, GlShaderModule> e : modules.entrySet()) {
                GlslCross.Options o = new GlslCross.Options();
                o.glslVersion = engine.getGlslVersion();
                o.plainUniformBuffers = engine.isPlainUniformBuffers();
                o.specialization = key.getSpecialization() != null
                        ? key.getSpecialization().getValues() : Collections.emptyMap();
                if (e.getKey() == last && !clipControl) {
                    o.flipY = flipped;
                    o.fixupDepth = true;
                }
                compiled.put(e.getKey(), GlslCross.translate(e.getValue().getSpirv(), e.getKey(), o));
            }
            programs[index] = GlProgram.link(engine, layout, compiled);
        }
        return programs[index];
    }

    /**
     * @return last stage before rasterization, the one writing the final clip space position
     */
    private ShaderStage lastVertexStage() {
        if (modules.containsKey(ShaderStage.Geometry)) return ShaderStage.Geometry;
        if (modules.containsKey(ShaderStage.TessellationEval)) return ShaderStage.TessellationEval;
        return ShaderStage.Vertex;
    }

    /**
     * Returns the key the pipeline was created from.
     *
     * @return pipeline key
     */
    public PipelineKey getKey() {
        return key;
    }

    /**
     * Returns the layout of the pipeline.
     *
     * @return pipeline layout
     */
    public GlPipelineLayout getGlLayout() {
        return layout;
    }

    @Override
    public long getHandle() {
        return id;
    }

    @Override
    public PipelineLayout getLayout() {
        return layout;
    }

    @Override
    public PipelineBindPoint getBindPoint() {
        return PipelineBindPoint.Graphics;
    }

    @Override
    public boolean isDynamic(DynamicState state) {
        Set<DynamicState> dynamic = key.getDynamicStates();
        return dynamic != null && dynamic.contains(state);
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

}
