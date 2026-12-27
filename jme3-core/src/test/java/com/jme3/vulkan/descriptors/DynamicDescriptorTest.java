package com.jme3.vulkan.descriptors;

import com.jme3.descriptors.*;
import com.jme3.buffer.BufferDescription;
import com.jme3.buffer.GpuBuffer;
import com.jme3.vulkan.frames.FrameCycle;
import com.jme3.vulkan.util.Flag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Tests dynamic offsets of descriptor sets: a dynamic buffer binding is written without the
 * region's offset in its buffer, which the set gives as a dynamic offset instead, so a set can be
 * shifted along a buffer without being written again.
 */
public class DynamicDescriptorTest {

    private static final int UNIFORM_ALIGNMENT = 256, STORAGE_ALIGNMENT = 16;

    private DescriptorSetLayout layout;
    private DescriptorPool pool;
    private final List<TestSet> allocated = new ArrayList<>();
    private GpuBuffer bufferA, bufferB;

    @BeforeEach
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void setUp() {
        Map<Integer, DescriptorSetLayout.Binding> bindings = new HashMap<>();
        // declared out of order, as offsets are ordered by binding number regardless
        bindings.put(4, new DescriptorSetLayout.Binding(DescriptorType.StorageBufferDynamic, 2, Flag.empty(),
                (BindingLogic)new DynamicBufferBindingLogic(null, STORAGE_ALIGNMENT)));
        bindings.put(1, new DescriptorSetLayout.Binding(DescriptorType.UniformBufferDynamic, 1, Flag.empty(),
                (BindingLogic)new DynamicBufferBindingLogic(null, UNIFORM_ALIGNMENT)));
        bindings.put(2, new DescriptorSetLayout.Binding(DescriptorType.UniformBuffer, 1, Flag.empty(),
                (BindingLogic)new BufferBindingLogic()));
        layout = mock(DescriptorSetLayout.class);
        when(layout.getBindings()).thenReturn(bindings);
        pool = mock(DescriptorPool.class);
        when(pool.getFlags()).thenReturn(Flag.empty());
        // a mock stubs the default method too, so it is answered directly
        when(pool.allocateSet(any())).thenAnswer(inv -> {
            TestSet s = new TestSet(pool, layout);
            allocated.add(s);
            return Optional.of(s);
        });
        bufferA = buffer(1L, 4096);
        bufferB = buffer(2L, 4096);
    }

    @Test
    public void testOffsetsOrderedByBinding() {
        TestSet set = new TestSet(pool, layout);
        assertEquals(3, set.getDynamicOffsetCount());
        assertEquals(0, set.getDynamicOffsetIndex(1));
        assertEquals(1, set.getDynamicOffsetIndex(4));
        assertEquals(-1, set.getDynamicOffsetIndex(2));

        set.set(1, region(bufferA, 512, 64));
        set.set(4, 0, region(bufferA, 32, 16));
        set.set(4, 1, region(bufferB, 48, 16));
        int[] offsets = new int[5];
        set.getDynamicOffsets(offsets, 2);
        assertArrayEquals(new int[] {0, 0, 512, 32, 48}, offsets);
    }

    @Test
    public void testMissingResourceHasZeroOffset() {
        TestSet set = new TestSet(pool, layout);
        int[] offsets = new int[3];
        set.getDynamicOffsets(offsets, 0);
        assertArrayEquals(new int[] {0, 0, 0}, offsets);
    }

    @Test
    public void testShiftWritesNothing() {
        TestSet set = new TestSet(pool, layout);
        set.set(1, region(bufferA, 0, 64));
        set.update();
        assertEquals(1, set.writes);

        // same buffer and size at another offset: only the dynamic offset changes
        set.set(1, region(bufferA, 768, 64));
        assertFalse(set.updateNeeded());
        set.update();
        assertEquals(1, set.writes);
        int[] offsets = new int[3];
        set.getDynamicOffsets(offsets, 0);
        assertEquals(768, offsets[0]);
    }

    @Test
    public void testOtherBufferOrSizeIsWritten() {
        TestSet set = new TestSet(pool, layout);
        set.set(1, region(bufferA, 0, 64));
        set.update();
        set.set(1, region(bufferA, 256, 128));
        assertTrue(set.updateNeeded());
        set.set(1, region(bufferB, 256, 64));
        assertTrue(set.updateNeeded());
    }

    @Test
    public void testPlainBindingStillWritesOffset() {
        TestSet set = new TestSet(pool, layout);
        set.set(2, region(bufferA, 0, 64));
        set.update();
        set.set(2, region(bufferA, 256, 64));
        assertTrue(set.updateNeeded());
    }

    @Test
    public void testMisalignedOffsetIsRejected() {
        TestSet set = new TestSet(pool, layout);
        set.set(1, region(bufferA, 16, 64));
        assertThrows(IllegalArgumentException.class, () -> set.getDynamicOffsets(new int[3], 0));
        set.set(1, null);
        set.set(4, 0, region(bufferA, 8, 16));
        assertThrows(IllegalArgumentException.class, () -> set.getDynamicOffsets(new int[3], 0));
    }

    @Test
    public void testCacheKeepsShiftedSetInFlight() {
        FrameCycle frames = new FrameCycle(2);
        DescriptorSetCache<Object> cache = new DescriptorSetCache<>(pool, layout, frames);
        Object key = "buffer A";
        cache.get(key).set(1, region(bufferA, 0, 64));
        DescriptorSet first = cache.update(key);
        int[] offsets = new int[3];
        first.getDynamicOffsets(offsets, 0);
        assertEquals(0, offsets[0]);

        // another draw of the same frame, while the set is in flight, reads another region
        cache.get(key).set(1, region(bufferA, 256, 64));
        DescriptorSet second = cache.update(key);
        assertSame(first, second);
        second.getDynamicOffsets(offsets, 0);
        assertEquals(256, offsets[0]);
        assertEquals(1, allocated.size());
        assertEquals(1, allocated.get(0).writes);

        // a region of another buffer cannot be shifted to, so it goes to another set
        cache.get(key).set(1, region(bufferB, 0, 64));
        assertNotSame(first, cache.update(key));
        assertEquals(2, allocated.size());
    }

    private static GpuBuffer buffer(long handle, int capacity) {
        GpuBuffer b = mock(GpuBuffer.class);
        when(b.getHandle()).thenReturn(handle);
        when(b.offset()).thenReturn(0);
        when(b.capacity()).thenReturn(capacity);
        return b;
    }

    private static BufferDescription region(GpuBuffer buffer, int offset, int size) {
        BufferDescription d = mock(BufferDescription.class);
        when(d.getBuffer()).thenReturn(buffer);
        when(d.offset()).thenReturn(offset);
        when(d.size()).thenReturn(size);
        return d;
    }

    /**
     * Set counting the runs of descriptors it writes.
     */
    private static class TestSet extends AbstractDescriptorSet {

        private int writes;

        private TestSet(DescriptorPool pool, DescriptorSetLayout layout) {
            super(pool, layout);
        }

        @Override
        protected <T> void write(int binding, int start, BindingLogic<Object, T> logic, List<T> artifacts, List<Object> values) {
            writes++;
        }

        @Override
        protected void flushWrites() {}

        @Override
        public long getHandle() {
            return 0;
        }

    }

}
