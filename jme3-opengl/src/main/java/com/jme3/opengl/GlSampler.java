package com.jme3.opengl;

import com.jme3.util.destruction.ResourceLifecycle;
import com.jme3.image.AddressMode;
import com.jme3.image.BorderColor;
import com.jme3.image.FilterMode;
import com.jme3.image.MipmapMode;
import com.jme3.image.Sampler;
import com.jme3.image.SamplerInfo;
import com.jme3.pipeline.CompareOp;

import java.util.Arrays;
import java.util.Objects;

import static org.lwjgl.opengl.GL33.*;

/**
 * {@link Sampler} of an OpenGL engine. Where the engine uses sampler objects it owns one;
 * otherwise its handle only identifies it, and its state is applied to the parameters of each
 * texture it samples.
 * <p>
 * Unnormalized coordinates are not supported by OpenGL samplers and are ignored.
 */
public class GlSampler implements Sampler {

    private final State state;
    private final long handle;
    private final int object;
    private final ResourceLifecycle lifecycle;

    GlSampler(GlEngine engine, SamplerInfo info) {
        state = new State(info.getMipmapMode(), info.getMinFilter(), info.getMagFilter(), info.getEdgeModes(),
                info.getAnisotropy(), info.getBorderColor(), info.getCompare(), info.getLodBias(),
                info.getMinLod(), info.getMaxLod());
        if (engine.isSamplerObjects()) {
            object = createObject(engine, state);
            handle = object;
        } else {
            object = 0;
            handle = GlEngine.nextSyntheticHandle();
        }
        engine.registerSampler(handle, this);
        long h = handle;
        int o = object;
        lifecycle = new ResourceLifecycle(this, () -> {
            engine.unregisterSampler(h);
            if (o != 0) {
                engine.runOnGlThread(() -> {
                    engine.getState().forgetSampler(o);
                    glDeleteSamplers(o);
                });
            }
        });
        engine.getLifecycle().addDependent(lifecycle);
    }

    /**
     * Creates a sampler object with the state of {@code s}.
     *
     * @return the sampler object's name
     */
    static int createObject(GlEngine engine, Sampler s) {
        int id = glGenSamplers();
        GlEnums.applySampler(s, new GlEnums.ParamTarget() {
            @Override
            public void parameter(int pname, int value) {
                glSamplerParameteri(id, pname, value);
            }
            @Override
            public void parameter(int pname, float value) {
                glSamplerParameterf(id, pname, value);
            }
            @Override
            public void parameter(int pname, float[] value) {
                glSamplerParameterfv(id, pname, value);
            }
        }, engine.getCaps(), true);
        return id;
    }

    /**
     * Returns the OpenGL sampler object.
     *
     * @return the sampler object, or 0 if the engine does not use them
     */
    public int getObject() {
        return object;
    }

    /**
     * Returns the sampler state.
     *
     * @return immutable copy of the state of the sampler
     */
    public State getState() {
        return state;
    }

    @Override
    public long getHandle() {
        return handle;
    }

    @Override
    public MipmapMode getMipmapMode() {
        return state.getMipmapMode();
    }

    @Override
    public FilterMode getMinFilter() {
        return state.getMinFilter();
    }

    @Override
    public FilterMode getMagFilter() {
        return state.getMagFilter();
    }

    @Override
    public AddressMode[] getEdgeModes() {
        return state.getEdgeModes();
    }

    @Override
    public float getAnisotropy() {
        return state.getAnisotropy();
    }

    @Override
    public BorderColor getBorderColor() {
        return state.getBorderColor();
    }

    @Override
    public CompareOp getCompare() {
        return state.getCompare();
    }

    @Override
    public float getLodBias() {
        return state.getLodBias();
    }

    @Override
    public float getMinLod() {
        return state.getMinLod();
    }

    @Override
    public float getMaxLod() {
        return state.getMaxLod();
    }

    @Override
    public boolean isUnnormalizedCoords() {
        return false;
    }

    @Override
    public ResourceLifecycle getLifecycle() {
        return lifecycle;
    }

    /**
     * Immutable sampler state with value equality, used to find sampler objects and texture
     * parameters matching any {@link Sampler}.
     */
    public static final class State implements Sampler {

        private final MipmapMode mipmap;
        private final FilterMode min, mag;
        private final AddressMode[] edges;
        private final float anisotropy, lodBias, minLod, maxLod;
        private final BorderColor border;
        private final CompareOp compare;

        State(MipmapMode mipmap, FilterMode min, FilterMode mag, AddressMode[] edges, float anisotropy,
              BorderColor border, CompareOp compare, float lodBias, float minLod, float maxLod) {
            this.mipmap = mipmap;
            this.min = min;
            this.mag = mag;
            this.edges = edges.clone();
            this.anisotropy = anisotropy;
            this.border = border;
            this.compare = compare;
            this.lodBias = lodBias;
            this.minLod = minLod;
            this.maxLod = maxLod;
        }

        /**
         * Returns the state of a sampler.
         *
         * @param s any sampler
         * @return copy of its current state
         */
        public static State of(Sampler s) {
            if (s instanceof GlSampler) {
                return ((GlSampler)s).state;
            }
            if (s instanceof State) {
                return (State)s;
            }
            return new State(s.getMipmapMode(), s.getMinFilter(), s.getMagFilter(), s.getEdgeModes(),
                    s.getAnisotropy(), s.getBorderColor(), s.getCompare(), s.getLodBias(), s.getMinLod(), s.getMaxLod());
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof State)) return false;
            State s = (State)o;
            return mipmap == s.mipmap && min == s.min && mag == s.mag && Arrays.equals(edges, s.edges)
                    && Float.compare(anisotropy, s.anisotropy) == 0 && border == s.border && compare == s.compare
                    && Float.compare(lodBias, s.lodBias) == 0 && Float.compare(minLod, s.minLod) == 0
                    && Float.compare(maxLod, s.maxLod) == 0;
        }

        @Override
        public int hashCode() {
            return Objects.hash(mipmap, min, mag, Arrays.hashCode(edges), anisotropy, border, compare, lodBias, minLod, maxLod);
        }

        @Override
        public long getHandle() {
            return 0;
        }

        @Override
        public MipmapMode getMipmapMode() {
            return mipmap;
        }

        @Override
        public FilterMode getMinFilter() {
            return min;
        }

        @Override
        public FilterMode getMagFilter() {
            return mag;
        }

        @Override
        public AddressMode[] getEdgeModes() {
            return edges.clone();
        }

        @Override
        public float getAnisotropy() {
            return anisotropy;
        }

        @Override
        public BorderColor getBorderColor() {
            return border;
        }

        @Override
        public CompareOp getCompare() {
            return compare;
        }

        @Override
        public float getLodBias() {
            return lodBias;
        }

        @Override
        public float getMinLod() {
            return minLod;
        }

        @Override
        public float getMaxLod() {
            return maxLod;
        }

        @Override
        public boolean isUnnormalizedCoords() {
            return false;
        }

        @Override
        public ResourceLifecycle getLifecycle() {
            return ResourceLifecycle.NULL;
        }

    }

}
