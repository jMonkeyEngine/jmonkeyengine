package com.jme3.util.collections;

/**
 * Growable list of primitive ints.
 */
public class IntList {

    private int[] array;
    private int size = 0;

    /**
     * Creates an int list.
     */
    public IntList() {
        this(16);
    }

    /**
     * Creates an empty list.
     *
     * @param initialCapacity initial capacity
     */
    public IntList(int initialCapacity) {
        array = new int[initialCapacity];
    }

    private static int[] grow(int[] array) {
        int[] temp = new int[array.length << 1];
        System.arraycopy(array, 0, temp, 0, array.length);
        return temp;
    }

    private static int[] grow(int targetCapacity) {
        return new int[Integer.highestOneBit(targetCapacity - 1) << 1];
    }

    /**
     * Appends a value.
     *
     * @param n value
     */
    public void add(int n) {
        if (size == array.length) {
            array = grow(array);
        }
        array[size++] = n;
    }

    /**
     * Inserts a value.
     *
     * @param index index to insert at
     * @param n value
     * @throws IndexOutOfBoundsException if the index is out of range
     */
    public void add(int index, int n) {
        if (index < 0 || index > size) {
            throw new IndexOutOfBoundsException("index " + index + ", size " + size);
        }
        if (size == array.length) {
            array = grow(array);
        }
        if (index < size) {
            System.arraycopy(array, index, array, index + 1, size - index);
        }
        array[index] = n;
        size++;
    }

    /**
     * Inserts a value at the start.
     *
     * @param n value
     */
    public void addFirst(int n) {
        add(0, n);
    }

    /**
     * Appends every value of a list.
     *
     * @param list values to append
     */
    public void addAll(IntList list) {
        if (list.isEmpty()) {
            return;
        }
        if (array.length - size < list.size()) {
            array = grow(size + list.size());
        }
        System.arraycopy(list.array, 0, array, size, list.size());
        size += list.size();
    }

    /**
     * Sets a value.
     *
     * @param index index
     * @param n value
     * @throws IndexOutOfBoundsException if the index is out of range
     */
    public void set(int index, int n) {
        if (index < 0 || index >= size) {
            throw new IndexOutOfBoundsException("index " + index + ", size " + size);
        }
        array[index] = n;
    }

    /**
     * Removes the value at an index.
     *
     * @param index index
     * @throws IndexOutOfBoundsException if the index is out of range
     */
    public void removeAt(int index) {
        if (index < 0 || index >= size) {
            throw new IndexOutOfBoundsException("index " + index + ", size " + size);
        }
        if (index < size - 1) {
            System.arraycopy(array, index + 1, array, index, size - index - 1);
        }
        size--;
    }

    /**
     * Removes the first occurrence of a value.
     *
     * @param n value
     * @return true if removed
     */
    public boolean remove(int n) {
        for (int i = 0; i < size; i++) {
            if (array[i] == n) {
                removeAt(i);
                return true;
            }
        }
        return false;
    }

    /**
     * Removes every occurrence of a value.
     *
     * @param n value
     * @return number removed
     */
    public int removeAll(int n) {
        int count = 0;
        for (int i = 0; i < size; i++) {
            if (array[i] == n) {
                removeAt(i--);
                count++;
            }
        }
        return count;
    }

    /**
     * Removes the first value.
     *
     * @throws IndexOutOfBoundsException if the list is empty
     */
    public void removeFirst() {
        removeAt(0);
    }

    /**
     * Removes the last value.
     *
     * @throws IllegalStateException if the list is empty
     */
    public void removeLast() {
        if (size == 0) {
            throw new IllegalStateException("No element to remove.");
        }
        size--;
    }

    /**
     * Removes every value.
     */
    public void clear() {
        size = 0;
    }

    /**
     * Returns a value.
     *
     * @param index index
     * @return value
     * @throws IndexOutOfBoundsException if the index is out of range
     */
    public int get(int index) {
        if (index < 0 || index >= size) {
            throw new IndexOutOfBoundsException("index " + index + ", size " + size);
        }
        return array[index];
    }

    /**
     * Tests whether the list contains a value.
     *
     * @param n value
     * @return true if contained
     */
    public boolean contains(int n) {
        for (int i = 0; i < size; i++) {
            if (array[i] == n) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns the number of values.
     *
     * @return size
     */
    public int size() {
        return size;
    }

    /**
     * Tests whether the list is empty.
     *
     * @return true if empty
     */
    public boolean isEmpty() {
        return size == 0;
    }

    /**
     * Stably sorts this list with powersort (Munro and Wild, 2018): natural runs are found (and
     * extended to a minimum length with binary insertion sort), and adjacent runs are merged in
     * the order given by the "power" of the boundary between them, which yields nearly optimal
     * merge costs and adapts to presorted input.
     *
     * <p>Note: fully built and tested by Claude. I did not review the code because I have no
     * idea how powersort works. Powersort is an improvement of timsort (used previously by jme3 for
     * sorting geometries), with O(nlogn) worst-case time complexity.</p>
     *
     * @param comparator element order
     * @see #sort(int, int, IntComparator)
     */
    public void sort(IntComparator comparator) {
        sort(0, size, comparator);
    }

    /**
     * Stably sorts the elements from {@code fromIndex} (inclusive) to {@code toIndex} (exclusive)
     * with powersort, as {@link #sort(IntComparator)} does for the whole list. Elements outside
     * the range are left untouched.
     *
     * @param fromIndex index of the first element to sort
     * @param toIndex index after the last element to sort
     * @param comparator element order
     * @throws IndexOutOfBoundsException if {@code fromIndex < 0}, {@code toIndex > size()} or
     *                                   {@code fromIndex > toIndex}
     */
    public void sort(int fromIndex, int toIndex, IntComparator comparator) {
        if (fromIndex < 0 || toIndex > size || fromIndex > toIndex) {
            throw new IndexOutOfBoundsException("from " + fromIndex + ", to " + toIndex + ", size " + size);
        }
        PowerSort.sort(array, fromIndex, toIndex, comparator);
    }

}
