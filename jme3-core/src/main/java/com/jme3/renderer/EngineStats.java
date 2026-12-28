package com.jme3.renderer;

public class EngineStats {

    /**
     * A shared stats object to dump stats to when no explicit stats object is provided.
     * Stats cannot be read from this object with any degree of accuracy.
     */
    public static final EngineStats SHARED_STAT_DUMP = new EngineStats();

    private long bufferMemory = 0;
    private long imageMemory = 0;
    private long vertices = 0;
    private long triangles = 0;
    private int descriptorSets = 0;
    private int descriptorSetSwitches = 0;
    private int descriptorUpdates = 0;
    private int pipelines = 0;
    private int pipelineSwitches = 0;
    private int framebufferSwitches = 0;

    public void clear() {
        frameReset();
        bufferMemory = 0;
        imageMemory = 0;
        vertices = 0;
        triangles = 0;
        descriptorSets = 0;
        pipelines = 0;
    }

    public void frameReset() {
        vertices = 0;
        triangles = 0;
        descriptorSetSwitches = 0;
        descriptorUpdates = 0;
        pipelineSwitches = 0;
        framebufferSwitches = 0;
    }

    public void logBufferMemory(long bytes) {
        bufferMemory += bytes;
    }

    public void logImageMemory(long bytes) {
        imageMemory += bytes;
    }

    public void logMeshRender(long vertices, long triangles) {
        this.vertices += vertices;
        this.triangles += triangles;
    }

    public void logDescriptorSets(int sets) {
        descriptorSets += sets;
    }

    public void logDescriptorSetSwitches(int switches) {
        descriptorSetSwitches += switches;
    }

    public void logDescriptorUpdates(int updates) {
        descriptorUpdates += updates;
    }

    public void logPipelines(int pipelines) {
        this.pipelines += pipelines;
    }

    public void logPipelineSwitches(int switches) {
        pipelineSwitches += switches;
    }

    public void logFramebufferSwitches(int switches) {
        framebufferSwitches += switches;
    }

    public long getBufferMemory() {
        return bufferMemory;
    }

    public long getImageMemory() {
        return imageMemory;
    }

    public long getVertices() {
        return vertices;
    }

    public long getTriangles() {
        return triangles;
    }

    public int getDescriptorSets() {
        return descriptorSets;
    }

    public int getDescriptorSetSwitches() {
        return descriptorSetSwitches;
    }

    public int getDescriptorUpdates() {
        return descriptorUpdates;
    }

    public int getPipelines() {
        return pipelines;
    }

    public int getPipelineSwitches() {
        return pipelineSwitches;
    }

    public int getFramebufferSwitches() {
        return framebufferSwitches;
    }
}
