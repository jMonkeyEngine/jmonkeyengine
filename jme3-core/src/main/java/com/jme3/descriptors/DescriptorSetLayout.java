package com.jme3.descriptors;

import com.jme3.shader.ShaderStage;
import com.jme3.util.Flag;
import com.jme3.util.destruction.Destructable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Layout of the bindings in a descriptor set, created by a {@link Builder} from
 * {@link com.jme3.backend.Engine#createDescriptorSetLayout()}. The layout lives until it or its
 * engine is destroyed.
 */
public interface DescriptorSetLayout extends Destructable {

    /**
     * @return native layout handle, or 0 if the graphics API has no such object
     */
    long getHandle();

    /**
     * @return the bindings of this layout, by binding slot
     */
    Map<Integer, Binding> getBindings();

    /**
     * Collects the bindings of a {@link DescriptorSetLayout} and creates it.
     */
    interface Builder {

        default Builder addBinding(DescriptorType type, int bindingSlot, Flag<ShaderStage> stages, BindingLogic<Object, Object> logic) {
            return addBinding(type, bindingSlot, 1, stages, logic);
        }

        Builder addBinding(DescriptorType type, int bindingSlot, int descriptors, Flag<ShaderStage> stages, BindingLogic<Object, Object> logic);

        /**
         * Creates the layout from the added bindings.
         *
         * @return the layout
         * @throws IllegalStateException if this builder already built its layout
         */
        DescriptorSetLayout build();

    }

    /**
     * {@link Builder} that collects the bindings, for backends to create their layout from.
     */
    abstract class AbstractBuilder implements Builder {

        private final Map<Integer, Binding> bindings = new HashMap<>();
        private boolean built = false;

        @Override
        public Builder addBinding(DescriptorType type, int bindingSlot, int descriptors, Flag<ShaderStage> stages, BindingLogic<Object, Object> logic) {
            if (built) {
                throw new IllegalStateException("Layout is already built.");
            }
            bindings.put(bindingSlot, new Binding(type, descriptors, stages, logic));
            return this;
        }

        @Override
        public DescriptorSetLayout build() {
            if (built) {
                throw new IllegalStateException("Layout is already built.");
            }
            built = true;
            return create(Collections.unmodifiableMap(new HashMap<>(bindings)));
        }

        /**
         * Creates the layout.
         *
         * @param bindings the added bindings, by binding slot (unmodifiable)
         * @return the layout
         */
        protected abstract DescriptorSetLayout create(Map<Integer, Binding> bindings);

    }

    class Binding {

        private final DescriptorType type;
        private final int descriptors;
        private final Flag<ShaderStage> stages;
        private final BindingLogic<Object, Object> logic;

        public Binding(DescriptorType type, int descriptors, Flag<ShaderStage> stages, BindingLogic<Object, Object> logic) {
            this.type = type;
            this.descriptors = descriptors;
            this.stages = stages;
            this.logic = logic;
        }

        /**
         * Returns the type.
         *
         * @return type
         */
        public DescriptorType getType() {
            return type;
        }

        /**
         * Returns the descriptors.
         *
         * @return descriptors
         */
        public int getDescriptors() {
            return descriptors;
        }

        /**
         * Returns the stages.
         *
         * @return stages
         */
        public Flag<ShaderStage> getStages() {
            return stages;
        }

        /**
         * Returns the logic.
         *
         * @return logic
         */
        public BindingLogic<Object, ?> getLogic() {
            return logic;
        }

    }

}
