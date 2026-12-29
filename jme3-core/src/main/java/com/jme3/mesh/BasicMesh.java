package com.jme3.mesh;

import com.jme3.bounding.BoundingBox;
import com.jme3.bounding.BoundingVolume;
import com.jme3.collision.bih.BIHTree;
import com.jme3.math.Triangle;
import com.jme3.math.Vector3f;
import com.jme3.util.struct.FieldArray;
import com.jme3.util.struct.Struct;
import com.jme3.util.struct.StructArray;
import com.jme3.util.struct.StructField;
import com.jme3.util.struct.ValueField;
import com.jme3.mesh.lod.LodSelector;
import com.jme3.pipeline.FaceWinding;
import com.jme3.pipeline.Topology;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * General-purpose {@link Mesh} storing its buffers and draw state in fields.
 *
 * <p>It starts with no buffers, drawn as a counter-clockwise triangle list. Shapes such as {@link
 * com.jme3.mesh.shape.Box} extend it to fill in their own buffers.
 */
public class BasicMesh implements Mesh {

    private final Collection<StructArray<? extends Struct>> vertexBuffers = new ArrayList<>();
    private final Collection<StructArray<? extends Struct>> instanceBuffers = new ArrayList<>();
    private IdxBuffer indexBuffer;
    private LodSelector lodSelector;
    private Topology topology = Topology.TriangleList;
    private FaceWinding faceWinding = FaceWinding.CounterClockwise;
    private boolean primitiveRestart = false;
    private BoundingVolume volume = new BoundingBox();
    private BIHTree collisionTree;
    private final List<MorphTarget> morphTargets = new ArrayList<>();

    /**
     * Creates a basic mesh.
     */
    public BasicMesh() {}

    @Override
    public void setIndexBuffer(IdxBuffer buffer) {
        this.indexBuffer = buffer;
    }

    @Override
    @SuppressWarnings("unchecked")
    public FieldArray<ValueField<Vector3f>> getPosition() {
        for (StructArray<? extends Struct> vb : vertexBuffers) {
            for (StructField f : vb.getStruct().getFields()) {
                VertexAttr<?> a = (VertexAttr<?>)f;
                if (CommonAttributes.position.equals(a.getName())) {
                    ValueField<Vector3f> position = (ValueField<Vector3f>)a.getField();
                    // binding the vertex's struct also binds the position attribute to that vertex
                    return new FieldArray<>(vb, i -> {
                        vb.index(i);
                        return position;
                    });
                }
            }
        }
        throw new IllegalStateException("Mesh is missing its required position data.");
    }

    @Override
    public IdxBuffer getIndexBuffer() {
        return indexBuffer;
    }

    @Override
    public void setLodSelector(LodSelector selector) {
        this.lodSelector = selector;
    }

    @Override
    public LodSelector getLodSelector() {
        return lodSelector;
    }

    @Override
    public void addVertexBuffer(StructArray<? extends Struct> vertexBuffer) {
        vertexBuffers.add(vertexBuffer);
    }

    @Override
    public void addInstanceBuffer(StructArray<? extends Struct> instanceBuffer) {
        instanceBuffers.add(instanceBuffer);
    }

    @Override
    public Collection<StructArray<? extends Struct>> getVertexBuffers() {
        return Collections.unmodifiableCollection(vertexBuffers);
    }

    @Override
    public Collection<StructArray<? extends Struct>> getInstanceBuffers() {
        return Collections.unmodifiableCollection(instanceBuffers);
    }

    @Override
    public void setTopology(Topology topology) {
        this.topology = topology;
    }

    @Override
    public void setFaceWinding(FaceWinding winding) {
        this.faceWinding = winding;
    }

    @Override
    public void setPrimitiveRestart(boolean primitiveRestart) {
        this.primitiveRestart = primitiveRestart;
    }

    @Override
    public BoundingVolume getBounds() {
        return volume;
    }

    @Override
    public Topology getTopology() {
        return topology;
    }

    @Override
    public FaceWinding getFaceWinding() {
        return faceWinding;
    }

    @Override
    public boolean isPrimitiveRestart() {
        return primitiveRestart;
    }

    @Override
    public List<MorphTarget> getMorphTargets() {
        return Collections.unmodifiableList(morphTargets);
    }

    @Override
    public void addMorphTarget(MorphTarget target) {
        morphTargets.add(target);
    }

    @Override
    public void clearMorphTargets() {
        morphTargets.clear();
    }

    /**
     * @return 1 if this mesh has an index buffer, otherwise 0
     */
    @Override
    public int getNumLodLevels() {
        return indexBuffer != null ? 1 : 0;
    }

    /**
     * Gets the positions of a triangle's vertices. Supports the {@link Topology#TriangleList list},
     * {@link Topology#TriangleStrip strip}, and {@link Topology#TriangleFan fan} topologies, without
     * primitive restart.
     *
     * @param triangleIndex index of the triangle, from 0 to {@link #getTriangleCount()} minus one
     * @param store triangle to store the result in, or null to create a new one
     * @return {@code store}
     * @throws UnsupportedOperationException if this mesh's topology is not a supported triangle topology
     */
    @Override
    public Triangle getTriangle(int triangleIndex, Triangle store) {
        if (store == null) {
            store = new Triangle();
        }
        int v1, v2, v3;
        switch (topology) {
            case TriangleList:
                v1 = triangleIndex * 3;
                v2 = v1 + 1;
                v3 = v1 + 2;
                break;
            case TriangleStrip:
                // odd triangles are flipped to keep a consistent winding
                v1 = triangleIndex;
                v2 = triangleIndex + 1 + (triangleIndex & 1);
                v3 = triangleIndex + 2 - (triangleIndex & 1);
                break;
            case TriangleFan:
                v1 = 0;
                v2 = triangleIndex + 1;
                v3 = triangleIndex + 2;
                break;
            default:
                throw new UnsupportedOperationException("Cannot get triangles from " + topology + " topology.");
        }
        FieldArray<ValueField<Vector3f>> position = getPosition();
        position.index(getVertexIndex(v1)).get(store.get1());
        position.index(getVertexIndex(v2)).get(store.get2());
        position.index(getVertexIndex(v3)).get(store.get3());
        store.calculateCenter();
        store.calculateNormal();
        return store;
    }

    /**
     * Recomputes {@link #getBounds() bounds} to contain every vertex position.
     */
    public void updateBound() {
        volume.setFromPoints(getPosition());
    }

    private int getVertexIndex(int i) {
        if (indexBuffer == null) {
            return i;
        }
        ByteBuffer bytes = indexBuffer.getBuffer().cache().getBytes();
        // triangles are read from the most detailed LOD
        i += indexBuffer.getFirstIndex(0);
        switch (indexBuffer.getIndexType()) {
            case UInt8: return bytes.get(i) & 0xFF;
            case UInt16: return bytes.getShort(i * Short.BYTES) & 0xFFFF;
            case UInt32: return bytes.getInt(i * Integer.BYTES);
            default: throw new UnsupportedOperationException("Unsupported index type: " + indexBuffer.getIndexType());
        }
    }

}
