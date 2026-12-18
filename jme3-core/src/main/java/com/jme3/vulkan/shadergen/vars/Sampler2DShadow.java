package com.jme3.vulkan.shadergen.vars;

/**
 * A 2D depth texture sampled with depth comparison, whose sampler must have a
 * {@link com.jme3.vulkan.images.newimage.SamplerInfo#setCompare compare operation}.
 */
public class Sampler2DShadow extends AbstractVar<Sampler2DShadow> {

    public static final String TYPE = "sampler2DShadow";

    public Sampler2DShadow() {
        this("");
    }

    public Sampler2DShadow(String exp) {
        super(TYPE, exp);
    }

    @Override
    public Sampler2DShadow create(String exp) {
        return new Sampler2DShadow(exp);
    }

    /**
     * Compares {@code coord.z} against the depth at {@code coord.xy}, filtered as the sampler
     * filters.
     *
     * @param coord texture coordinate (xy) and reference depth (z)
     * @return fraction of the samples that pass the comparison
     */
    public Flt compare(Vec3 coord) {
        return new Flt(fmt("texture(%s, %s)", exp, coord));
    }

    public IVec2 size(Int lod) {
        return new IVec2(fmt("textureSize(%s,%s)", exp, lod));
    }

}
