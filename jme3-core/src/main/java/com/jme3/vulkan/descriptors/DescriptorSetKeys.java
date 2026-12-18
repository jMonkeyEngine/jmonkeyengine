package com.jme3.vulkan.descriptors;

/**
 * A descriptor key that keys each descriptor set of a draw separately. Wherever a
 * {@link com.jme3.vulkan.shadergen.Shader Shader} takes a descriptor key, it keys each set with
 * the key {@link #forSet given for that set}, so draws differing only in what one set holds share
 * every other set. Any other object given as a descriptor key keys every set itself.
 */
public interface DescriptorSetKeys {

    /**
     * Gets the key of descriptor set {@code set}, compared with {@code equals}.
     *
     * @param set set number
     * @return key of the set, not null
     */
    Object forSet(int set);

    /**
     * Gets the key {@code key} gives descriptor set {@code set}.
     *
     * @param key descriptor key
     * @param set set number
     * @return {@code key}'s key for {@code set} if it is a {@link DescriptorSetKeys}, otherwise
     *         {@code key} itself
     */
    static Object resolve(Object key, int set) {
        return key instanceof DescriptorSetKeys ? ((DescriptorSetKeys)key).forSet(set) : key;
    }

}
