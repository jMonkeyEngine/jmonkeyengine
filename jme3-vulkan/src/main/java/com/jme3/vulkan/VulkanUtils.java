package com.jme3.vulkan;

import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.Struct;
import org.lwjgl.system.StructBuffer;
import org.lwjgl.vulkan.VkInstance;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.LongBuffer;
import java.util.Collection;
import java.util.Iterator;
import java.util.function.*;
import java.util.stream.Stream;

import static org.lwjgl.vulkan.VK10.*;

/**
 * Static helpers for calling Vulkan through LWJGL: checking result codes, enumerating arrays, and
 * moving values through native buffers.
 */
public class VulkanUtils {

    /** Largest unsigned 32-bit value, which Vulkan uses as a special value in some fields. */
    public static final int UINT32_MAX = 0xFFFFFFFF;

    /**
     * Checks a Vulkan result code.
     *
     * @param vulkanCode result code
     * @param message message of the exception thrown on failure
     * @return {@code vulkanCode}
     * @throws RuntimeException if the code is not {@code VK_SUCCESS}
     */
    public static int check(int vulkanCode, String message) {
        if (vulkanCode != VK_SUCCESS) {
            throw new RuntimeException(message + " (VkResult " + vulkanCode + ")");
        }
        return vulkanCode;
    }

    /**
     * Checks a Vulkan result code.
     *
     * @param vulkanCode result code
     * @return {@code vulkanCode}
     * @throws RuntimeException if the code is not {@code VK_SUCCESS}
     */
    public static int check(int vulkanCode) {
        return check(vulkanCode, "Operation unsuccessful.");
    }

    /**
     * Checks that a pointer is not null.
     *
     * @param id pointer
     * @param message message of the exception thrown if null
     * @return {@code id}
     * @throws NullPointerException if {@code id} is null
     */
    public static long nonNull(long id, String message) {
        if (id == MemoryUtil.NULL) {
            throw new NullPointerException(message);
        }
        return id;
    }

    /**
     * Checks that a pointer is not null.
     *
     * @param id pointer
     * @return {@code id}
     * @throws NullPointerException if {@code id} is null
     */
    public static long nonNull(long id) {
        return nonNull(id, "Pointer ID is NULL.");
    }

    /**
     * Calls a Vulkan enumeration function twice, first for the count and then to fill a buffer of
     * that size.
     *
     * @param <T> buffer type
     * @param stack memory stack holding the count
     * @param factory allocates a buffer of a given size
     * @param fetch calls the enumeration function, with a null buffer for the count
     * @return filled buffer, or null if there are no elements
     */
    public static <T> T enumerateBuffer(MemoryStack stack, IntFunction<T> factory, BiConsumer<IntBuffer, T> fetch) {
        IntBuffer count = stack.callocInt(1);
        fetch.accept(count, null);
        if (count.get(0) <= 0) {
            return null;
        }
        T buffer = factory.apply(count.get(0));
        fetch.accept(count, buffer);
        return buffer;
    }

    /**
     * Calls a Vulkan enumeration function twice, first for the count and then to fill a buffer of
     * that size, without a memory stack.
     *
     * @param <T> buffer type
     * @param factory allocates a buffer of a given size
     * @param fetch calls the enumeration function, with a null buffer for the count
     * @return filled buffer, or null if there are no elements
     */
    public static <T> T enumerateBuffer(IntFunction<T> factory, BiConsumer<IntBuffer, T> fetch) {
        IntBuffer count = MemoryUtil.memAllocInt(1);
        fetch.accept(count, null);
        if (count.get(0) <= 0) {
            return null;
        }
        T buffer = factory.apply(count.get(0));
        fetch.accept(count, buffer);
        MemoryUtil.memFree(count);
        return buffer;
    }

    /**
     * Gathers the addresses of elements' native data into a pointer buffer.
     *
     * @param <T> element type
     * @param stack memory stack to allocate on
     * @param stream elements
     * @param count number of elements
     * @param toBytes gets the native data of an element
     * @return pointer buffer, rewound
     */
    public static <T> PointerBuffer toPointers(MemoryStack stack, Stream<T> stream, int count, Function<T, ByteBuffer> toBytes) {
        PointerBuffer ptrs = stack.mallocPointer(count);
        stream.map(toBytes).forEach(ptrs::put);
        return ptrs.rewind();
    }

    /**
     * Gathers the addresses of elements' native data into a pointer buffer.
     *
     * @param <T> element type
     * @param stack memory stack to allocate on
     * @param collection elements
     * @param toBytes gets the native data of an element
     * @return pointer buffer, rewound
     */
    public static <T> PointerBuffer toPointers(MemoryStack stack, Collection<T> collection, Function<T, ByteBuffer> toBytes) {
        return toPointers(stack, collection.stream(), collection.size(), toBytes);
    }

    /**
     * Gets a pointer written by an action.
     *
     * @param stack memory stack to allocate on
     * @param action writes the pointer
     * @return pointer
     */
    public static long getPointer(MemoryStack stack, Consumer<PointerBuffer> action) {
        PointerBuffer ptr = stack.mallocPointer(1);
        action.accept(ptr);
        return ptr.get(0);
    }

    /**
     * Gets a long written by an action.
     *
     * @param stack memory stack to allocate on
     * @param action writes the value
     * @return value
     */
    public static long getLong(MemoryStack stack, Consumer<LongBuffer> action) {
        LongBuffer l = stack.mallocLong(1);
        action.accept(l);
        return l.get(0);
    }

    /**
     * Gets an int written by an action.
     *
     * @param stack memory stack to allocate on
     * @param action writes the value
     * @return value
     */
    public static int getInt(MemoryStack stack, Consumer<IntBuffer> action) {
        IntBuffer i = stack.mallocInt(1);
        action.accept(i);
        return i.get(0);
    }

    /**
     * Concatenates pointer buffers.
     *
     * @param stack memory stack to allocate on
     * @param pointers buffers to concatenate
     * @return combined buffer
     */
    public static PointerBuffer gatherPointers(MemoryStack stack, Collection<PointerBuffer> pointers) {
        int size = 0;
        for (PointerBuffer p : pointers) {
            size += p.limit();
        }
        PointerBuffer gather = stack.mallocPointer(size);
        for (PointerBuffer p : pointers) {
            gather.put(p);
        }
        return gather.rewind();
    }

    /**
     * Prints a labeled list to standard output, one element per line.
     *
     * @param <T> element type
     * @param label label printed first
     * @param list elements
     * @param toString converts an element to text
     */
    public static <T> void printListed(String label, Iterable<T> list, Function<T, String> toString) {
        System.out.println(label);
        for (T o : list) {
            System.out.println("  " + toString.apply(o));
        }
    }

    /**
     * Checks that an instance function exists.
     *
     * @param instance Vulkan instance
     * @param name function name
     * @throws NullPointerException if the function does not exist
     */
    public static void verifyExtensionMethod(VkInstance instance, String name) {
        if (vkGetInstanceProcAddr(instance, name) == MemoryUtil.NULL) {
            throw new NullPointerException("Extension method " + name + " does not exist.");
        }
    }

    /**
     * Iterates over a pointer buffer, converting each pointer.
     *
     * @param <T> element type
     * @param buffer pointers
     * @param func converts a pointer
     * @return iterator
     */
    public static <T> NativeIterator<T> iteratePointers(PointerBuffer buffer, LongFunction<T> func) {
        return new NativeIterator<>(buffer, func);
    }

    /**
     * Tests whether any bit of a mask is set in a value.
     *
     * @param n value
     * @param bit bit mask
     * @return true if any bit is set
     */
    public static boolean isBitSet(int n, int bit) {
        return (n & bit) > 0;
    }

    /**
     * Returns the Vulkan sharing mode.
     *
     * @param concurrent true for concurrent sharing
     * @return {@code VK_SHARING_MODE_CONCURRENT} or {@code VK_SHARING_MODE_EXCLUSIVE}
     */
    @Deprecated
    public static int sharingMode(boolean concurrent) {
        return concurrent ? VK_SHARING_MODE_CONCURRENT : VK_SHARING_MODE_EXCLUSIVE;
    }

    /**
     * Copies structs into a new struct buffer.
     *
     * @param <T> buffer type
     * @param <E> struct type
     * @param collection structs to copy
     * @param allocate allocates a buffer of a given size
     * @return filled buffer, rewound
     */
    public static <T extends StructBuffer<E, T>, E extends Struct<E>> T accumulate(Collection<E> collection, IntFunction<T> allocate) {
        T buffer = allocate.apply(collection.size());
        for (E e : collection) {
            buffer.put(e);
        }
        return buffer.rewind();
    }

    /**
     * Iterates over a pointer buffer, converting each pointer to an object. It is its own iterator,
     * so it can be iterated only once.
     *
     * @param <T> element type
     */
    public static class NativeIterator <T> implements Iterable<T>, Iterator<T> {

        private final PointerBuffer pointers;
        private final LongFunction<T> func;
        private int index = 0;

        /**
         * Creates an iterator.
         *
         * @param pointers pointers to iterate
         * @param func converts a pointer
         */
        public NativeIterator(PointerBuffer pointers, LongFunction<T> func) {
            this.pointers = pointers;
            this.func = func;
        }

        @Override
        public Iterator<T> iterator() {
            return this;
        }

        @Override
        public boolean hasNext() {
            return index < pointers.limit();
        }

        @Override
        public T next() {
            return func.apply(pointers.get(index++));
        }

    }

}
