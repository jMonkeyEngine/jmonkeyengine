package com.jme3.mesh;

import com.jme3.formats.Format;
import com.jme3.shader.Shader;
import com.jme3.util.struct.Struct;
import com.jme3.util.struct.StructArray;
import com.jme3.util.struct.StructField;

import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Vertex input layout of a graphics pipeline: the buffer bindings and attributes it reads.
 *
 * <p>Build one for a mesh with the static factories; two layouts with the same entries are equal.
 */
public class VertexInput {

    private final Map<Integer, BindingEntry> bindings = new HashMap<>();
    private final Map<Integer, AttributeEntry> attributes = new HashMap<>();
    private Integer hashcode;

    private VertexInput() {}

    /**
     * Gets a vertex input layout with no bindings or attributes at all, for a technique
     * that reads vertex data itself (e.g. vertex pulling via a storage buffer or buffer
     * device address) instead of relying on the fixed-function vertex input stage.
     *
     * @return an empty vertex input layout
     */
    public static VertexInput empty() {
        return new VertexInput();
    }

    /**
     * Builds the vertex input layout a graphics pipeline
     * needs to render {@code mesh}: one binding per vertex/instance buffer that contributes
     * at least one attribute {@code attributeLocation} resolves, and one attribute entry per
     * format component of each attribute it contributes. Instance buffers are bound after
     * vertex buffers, at consecutive binding indices.
     *
     * @param attributeLocation maps an attribute name (e.g. one of
     *                          {@link CommonAttributes}) to
     *                          the shader location it occupies, or null if the shading
     *                          technique's shader doesn't consume that attribute at all
     * @param mesh mesh to read vertex/instance buffers from
     */
    public VertexInput(Function<String, Integer> attributeLocation, Mesh mesh) {
        this(attributeLocation, Collections.emptyMap(), mesh);
    }

    /**
     * Like {@link #VertexInput(Function, Mesh)}, but also reads every location in
     * {@code nullFormats} that no buffer of {@code mesh} fills from the null binding: a binding
     * after the mesh's buffers with a stride of zero, which every such attribute reads at offset
     * zero in the format {@code nullFormats} gives it. The null binding is left out if the mesh
     * fills every location.
     * <p>
     * The null attributes depend only on {@code nullFormats} and on which locations the mesh
     * fills, so meshes with the same buffer layouts get equal layouts, and so can share a
     * pipeline, regardless of which buffers they lack.
     *
     * @param attributeLocation maps an attribute name to the shader location it occupies, or null
     * @param nullFormats format to read each location the shader consumes with when no buffer
     *                    fills it, e.g. a shader's {@link Shader#getNullAttributeFormats() null formats}
     * @param mesh mesh to read vertex/instance buffers from
     */
    public VertexInput(Function<String, Integer> attributeLocation, Map<Integer, Format> nullFormats, Mesh mesh) {
        BitSet filledAttrLoc = new BitSet();
        int bindingIndex = addBuffers(attributeLocation, mesh.getVertexBuffers(), InputRate.Vertex, filledAttrLoc, 0);
        bindingIndex = addBuffers(attributeLocation, mesh.getInstanceBuffers(), InputRate.Instance, filledAttrLoc, bindingIndex);
        boolean anyNull = false;
        for (Map.Entry<Integer, Format> e : nullFormats.entrySet()) {
            if (!filledAttrLoc.get(e.getKey())) {
                add(new AttributeEntry(e.getKey(), bindingIndex, 0, e.getValue()));
                anyNull = true;
            }
        }
        if (anyNull) {
            add(new BindingEntry(bindingIndex, 0, InputRate.Vertex));
        }
    }

    /**
     * Gets the vertex and instance buffers of {@code mesh} that the layout built by
     * {@link #VertexInput(Function, Mesh)} gives a binding, in binding index order. Buffers that
     * contribute no attribute the shader consumes get no binding and are left out.
     *
     * @param attributeLocation maps an attribute name to the shader location it occupies, or null
     * @param mesh mesh to read vertex/instance buffers from
     * @return buffers to bind, where element {@code i} belongs at binding index {@code i}
     */
    public static List<StructArray<? extends Struct>> getReferencedBuffers(Function<String, Integer> attributeLocation, Mesh mesh) {
        return getReferencedBuffers(attributeLocation, Collections.emptyMap(), mesh);
    }

    /**
     * Gets the vertex and instance buffers of {@code mesh} that the layout built by
     * {@link #VertexInput(Function, Map, Mesh)} gives a binding, in binding index order, followed
     * by a null element if the layout has a null binding.
     *
     * @param attributeLocation maps an attribute name to the shader location it occupies, or null
     * @param nullFormats the same null formats the layout was built with
     * @param mesh mesh to read vertex/instance buffers from
     * @return buffers to bind, where element {@code i} belongs at binding index {@code i}, and a
     *         null element stands for the null binding
     */
    @SuppressWarnings("unchecked")
    public static List<StructArray<? extends Struct>> getReferencedBuffers(Function<String, Integer> attributeLocation,
                                                                                   Map<Integer, Format> nullFormats, Mesh mesh) {
        List<StructArray<? extends Struct>> bound = new ArrayList<>();
        BitSet filledAttrLoc = new BitSet();
        for (Collection<StructArray<? extends Struct>> buffers : Arrays.asList(mesh.getVertexBuffers(), mesh.getInstanceBuffers())) {
            for (StructArray vb : buffers) {
                if (claimLocations(attributeLocation, vb.getStruct(), filledAttrLoc, null)) {
                    bound.add(vb);
                }
            }
        }
        for (Integer loc : nullFormats.keySet()) {
            if (!filledAttrLoc.get(loc)) {
                bound.add(null);
                break;
            }
        }
        return bound;
    }

    /**
     * Claims the locations of every attribute of {@code struct} that the shader consumes and no
     * earlier buffer already filled. Shared by the layout and {@link #getReferencedBuffers} so both
     * select the same buffers.
     *
     * @param claimed receives each claimed attribute and its first location, or null
     * @return true if any attribute was claimed, i.e. the buffer gets a binding
     */
    private static boolean claimLocations(Function<String, Integer> attributeLocation, Struct struct,
                                          BitSet filledAttrLoc, BiConsumer<VertexAttr, Integer> claimed) {
        boolean anyValid = false;
        for (StructField f : struct.getFields()) {
            VertexAttr attr = (VertexAttr)f;
            Integer loc = attributeLocation.apply(attr.getName());
            if (loc == null || filledAttrLoc.get(loc)) {
                continue;
            }
            Format[] formats = attr.getFormats();
            assert formats.length > 0 : "Vertex attribute must specify at least one format.";
            for (int i = 0; i < formats.length; i++) {
                if (i > 0 && filledAttrLoc.get(loc + i)) {
                    throw new IllegalStateException("Overlapping attributes at " + (loc + i));
                }
                filledAttrLoc.set(loc + i);
            }
            anyValid = true;
            if (claimed != null) {
                claimed.accept(attr, loc);
            }
        }
        return anyValid;
    }

    private int addBuffers(Function<String, Integer> attributeLocation,
                           Collection<StructArray<? extends Struct>> buffers,
                           InputRate rate, BitSet filledAttrLoc, int bindingIndex) {
        for (StructArray vb : buffers) {
            Struct struct = vb.getStruct();
            int binding = bindingIndex;
            boolean anyValid = claimLocations(attributeLocation, struct, filledAttrLoc, (attr, loc) -> {
                int offset = struct.getFieldOffset(attr);
                Format[] formats = attr.getFormats();
                for (int i = 0; i < formats.length; i++) {
                    add(new AttributeEntry(loc + i, binding, offset, formats[i]));
                    offset += formats[i].getBytes();
                }
            });
            if (anyValid) {
                add(new BindingEntry(bindingIndex++, vb.stride(), rate));
            }
        }
        return bindingIndex;
    }

    private void add(BindingEntry b) {
        if (bindings.putIfAbsent(b.index, b) != null) {
            throw new IllegalStateException("Failed to construct vertex input: duplicate binding index (" + b.index + ")");
        }
    }

    private void add(AttributeEntry a) {
        if (attributes.putIfAbsent(a.location, a) != null) {
            throw new IllegalStateException("Failed to construct vertex input: duplicate attribute location (" + a.location + ")");
        }
    }

    /**
     * Returns the buffer bindings.
     *
     * @return bindings
     */
    public Collection<BindingEntry> getBindings() {
        return Collections.unmodifiableCollection(bindings.values());
    }

    /**
     * Returns the attributes.
     *
     * @return attributes
     */
    public Collection<AttributeEntry> getAttributes() {
        return Collections.unmodifiableCollection(attributes.values());
    }

    /**
     * Returns the number of buffer bindings.
     *
     * @return binding count
     */
    public int getNumBindings() {
        return bindings.size();
    }

    /**
     * Returns the number of attributes.
     *
     * @return attribute count
     */
    public int getNumAttributes() {
        return attributes.size();
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        VertexInput that = (VertexInput) o;
        return Objects.equals(bindings, that.bindings) && Objects.equals(attributes, that.attributes);
    }

    @Override
    public int hashCode() {
        if (hashcode == null) hashcode = Objects.hash(bindings, attributes);
        return hashcode;
    }

    /**
     * Buffer binding of a layout.
     */
    public static class BindingEntry {

        private final int index, stride;
        private final InputRate rate;

        /**
         * Creates a binding.
         *
         * @param index binding index
         * @param stride bytes between elements
         * @param rate how often the buffer advances
         */
        protected BindingEntry(int index, int stride, InputRate rate) {
            this.index = index;
            this.stride = stride;
            this.rate = rate;
        }

        @Override
        public boolean equals(Object o) {
            if (o == null || getClass() != o.getClass()) return false;
            BindingEntry that = (BindingEntry) o;
            return index == that.index && stride == that.stride && rate == that.rate;
        }

        @Override
        public int hashCode() {
            return Objects.hash(index, stride, rate);
        }

        /**
         * Returns the index.
         *
         * @return index
         */
        public int getIndex() {
            return index;
        }

        /**
         * Returns the stride.
         *
         * @return stride
         */
        public int getStride() {
            return stride;
        }

        /**
         * Returns the rate.
         *
         * @return rate
         */
        public InputRate getRate() {
            return rate;
        }

    }

    /**
     * Attribute of a layout.
     */
    public static class AttributeEntry {

        private final int location, binding, offset;
        private final Format format;

        /**
         * Creates an attribute.
         *
         * @param location shader input location
         * @param binding index of the buffer binding it reads from
         * @param offset byte offset within an element
         * @param format format of the data
         */
        protected AttributeEntry(int location, int binding, int offset, Format format) {
            this.location = location;
            this.binding = binding;
            this.offset = offset;
            this.format = format;
        }

        @Override
        public boolean equals(Object o) {
            if (o == null || getClass() != o.getClass()) return false;
            AttributeEntry that = (AttributeEntry) o;
            return location == that.location && binding == that.binding && offset == that.offset && format == that.format;
        }

        @Override
        public int hashCode() {
            return Objects.hash(location, binding, offset, format);
        }

        /**
         * Returns the location.
         *
         * @return location
         */
        public int getLocation() {
            return location;
        }

        /**
         * Returns the binding.
         *
         * @return binding
         */
        public int getBinding() {
            return binding;
        }

        /**
         * Returns the offset.
         *
         * @return offset
         */
        public int getOffset() {
            return offset;
        }

        /**
         * Returns the format.
         *
         * @return format
         */
        public Format getFormat() {
            return format;
        }

    }

}
