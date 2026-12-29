package com.jme3.image;

import com.jme3.pipeline.CompareOp;

/**
 * Settings a {@link Sampler} is created from.
 */
public class SamplerInfo {

    private MipmapMode mipmapMode = MipmapMode.Nearest;
    private FilterMode minFilter = FilterMode.Linear;
    private FilterMode magFilter = FilterMode.Linear;
    private final AddressMode[] edgeModes = {AddressMode.ClampToEdge, AddressMode.ClampToEdge, AddressMode.ClampToEdge};
    private float anisotropy = Float.NaN;
    private BorderColor border = BorderColor.FloatOpaqueBlack;
    private CompareOp compare = CompareOp.Always;
    private float lodBias = 0f;
    private float minLod = Float.NaN;
    private float maxLod = Float.NaN;
    private boolean unnormalizedCoords = false;

    /**
     * Sets the mipmap mode.
     *
     * @param mipmapMode mipmap mode
     * @return this
     */
    public SamplerInfo setMipmapMode(MipmapMode mipmapMode) {
        this.mipmapMode = mipmapMode;
        return this;
    }

    /**
     * Sets the min filter.
     *
     * @param minFilter min filter
     * @return this
     */
    public SamplerInfo setMinFilter(FilterMode minFilter) {
        this.minFilter = minFilter;
        return this;
    }

    /**
     * Sets the mag filter.
     *
     * @param magFilter mag filter
     * @return this
     */
    public SamplerInfo setMagFilter(FilterMode magFilter) {
        this.magFilter = magFilter;
        return this;
    }

    /**
     * Sets the address mode of each axis.
     *
     * @param u mode along U
     * @param v mode along V
     * @param w mode along W
     * @return {@code this}
     */
    public SamplerInfo setEdgeMode(AddressMode u, AddressMode v, AddressMode w) {
        edgeModes[Sampler.U_AXIS] = u;
        edgeModes[Sampler.V_AXIS] = v;
        edgeModes[Sampler.W_AXIS] = w;
        return this;
    }

    /**
     * Sets the address mode along U and V.
     *
     * @param u mode along U
     * @param v mode along V
     * @return {@code this}
     */
    public SamplerInfo setEdgeMode(AddressMode u, AddressMode v) {
        edgeModes[Sampler.U_AXIS] = u;
        edgeModes[Sampler.V_AXIS] = v;
        return this;
    }

    /**
     * Sets the address mode along U.
     *
     * @param u address mode
     * @return {@code this}
     */
    public SamplerInfo setEdgeModeU(AddressMode u) {
        edgeModes[Sampler.U_AXIS] = u;
        return this;
    }

    /**
     * Sets the address mode along V.
     *
     * @param v address mode
     * @return {@code this}
     */
    public SamplerInfo setEdgeModeV(AddressMode v) {
        edgeModes[Sampler.V_AXIS] = v;
        return this;
    }

    /**
     * Sets the address mode along W.
     *
     * @param w address mode
     * @return {@code this}
     */
    public SamplerInfo setEdgeModeW(AddressMode w) {
        edgeModes[Sampler.W_AXIS] = w;
        return this;
    }

    /**
     * Sets the anisotropy.
     *
     * @param anisotropy anisotropy
     * @return this
     */
    public SamplerInfo setAnisotropy(float anisotropy) {
        this.anisotropy = anisotropy;
        return this;
    }

    /**
     * Sets the border color.
     *
     * @param border border color
     * @return this
     */
    public SamplerInfo setBorderColor(BorderColor border) {
        this.border = border;
        return this;
    }

    /**
     * Sets the compare.
     *
     * @param compare compare
     * @return this
     */
    public SamplerInfo setCompare(CompareOp compare) {
        this.compare = compare;
        return this;
    }

    /**
     * Sets the LOD bias.
     *
     * @param lodBias LOD bias
     * @return this
     */
    public SamplerInfo setLodBias(float lodBias) {
        this.lodBias = lodBias;
        return this;
    }

    /**
     * Sets the min LOD.
     *
     * @param minLod min LOD
     * @return this
     */
    public SamplerInfo setMinLod(float minLod) {
        this.minLod = minLod;
        return this;
    }

    /**
     * Sets the max LOD.
     *
     * @param maxLod max LOD
     * @return this
     */
    public SamplerInfo setMaxLod(float maxLod) {
        this.maxLod = maxLod;
        return this;
    }

    /**
     * Sets the unnormalized coords.
     *
     * @param unnormalizedCoords unnormalized coords
     * @return this
     */
    public SamplerInfo setUnnormalizedCoords(boolean unnormalizedCoords) {
        this.unnormalizedCoords = unnormalizedCoords;
        return this;
    }

    /**
     * Returns the mipmap mode.
     *
     * @return mipmap mode
     */
    public MipmapMode getMipmapMode() {
        return mipmapMode;
    }

    /**
     * Returns the min filter.
     *
     * @return min filter
     */
    public FilterMode getMinFilter() {
        return minFilter;
    }

    /**
     * Returns the mag filter.
     *
     * @return mag filter
     */
    public FilterMode getMagFilter() {
        return magFilter;
    }

    /**
     * Returns the edge modes.
     *
     * @return edge modes
     */
    public AddressMode[] getEdgeModes() {
        return edgeModes;
    }

    /**
     * Returns the address mode along U.
     *
     * @return address mode
     */
    public AddressMode getEdgeModeU() {
        return edgeModes[Sampler.U_AXIS];
    }

    /**
     * Returns the address mode along V.
     *
     * @return address mode
     */
    public AddressMode getEdgeModeV() {
        return edgeModes[Sampler.V_AXIS];
    }

    /**
     * Returns the address mode along W.
     *
     * @return address mode
     */
    public AddressMode getEdgeModeW() {
        return edgeModes[Sampler.W_AXIS];
    }

    /**
     * Returns the anisotropy.
     *
     * @return anisotropy
     */
    public float getAnisotropy() {
        return anisotropy;
    }

    /**
     * Returns the border color.
     *
     * @return border color
     */
    public BorderColor getBorderColor() {
        return border;
    }

    /**
     * Returns the compare.
     *
     * @return compare
     */
    public CompareOp getCompare() {
        return compare;
    }

    /**
     * Returns the LOD bias.
     *
     * @return LOD bias
     */
    public float getLodBias() {
        return lodBias;
    }

    /**
     * Returns the min LOD.
     *
     * @return min LOD
     */
    public float getMinLod() {
        return minLod;
    }

    /**
     * Returns the max LOD.
     *
     * @return max LOD
     */
    public float getMaxLod() {
        return maxLod;
    }

    /**
     * Returns the unnormalized coords flag.
     *
     * @return unnormalized coords flag
     */
    public boolean isUnnormalizedCoords() {
        return unnormalizedCoords;
    }

}
