/*
 * Copyright (c) 2009-2020 jMonkeyEngine
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are
 * met:
 *
 * * Redistributions of source code must retain the above copyright
 *   notice, this list of conditions and the following disclaimer.
 *
 * * Redistributions in binary form must reproduce the above copyright
 *   notice, this list of conditions and the following disclaimer in the
 *   documentation and/or other materials provided with the distribution.
 *
 * * Neither the name of 'jMonkeyEngine' nor the names of its contributors
 *   may be used to endorse or promote products derived from this software
 *   without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
 * "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED
 * TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR
 * PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR
 * CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 * EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 * LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING
 * NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.util.collections;

import com.jme3.util.collections.IntMap.Entry;
import com.jme3.util.clone.Cloner;
import com.jme3.util.clone.JmeCloneable;
import java.util.Iterator;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * Similar to a {@link Map} except that ints are used as keys.
 *
 * Taken from <a href="http://code.google.com/p/skorpios/">http://code.google.com/p/skorpios/</a>
 *
 * @param <T> value type
 * @author Nate
 */
public final class IntMap<T> implements Iterable<Entry<T>>, Cloneable, JmeCloneable {

    private Entry<T>[] table;
    private final float loadFactor;
    private int size, mask, capacity, threshold;

    /**
     * Creates an int map.
     */
    public IntMap() {
        this(16, 0.75f);
    }

    /**
     * Creates an empty map.
     *
     * @param initialCapacity initial capacity
     */
    public IntMap(int initialCapacity) {
        this(initialCapacity, 0.75f);
    }

    /**
     * Creates an empty map.
     *
     * @param initialCapacity initial capacity
     * @param loadFactor fraction full before the table grows
     * @throws IllegalArgumentException if the capacity is not in (0, 2^30] or the load factor is
     *     not positive
     */
    public IntMap(int initialCapacity, float loadFactor) {
        if (initialCapacity > 1 << 30){
            throw new IllegalArgumentException("initialCapacity is too large.");
        }
        if (initialCapacity <= 0){
            throw new IllegalArgumentException("initialCapacity must be greater than zero.");
        }
        if (loadFactor <= 0){
            throw new IllegalArgumentException("loadFactor must be greater than zero.");
        }
        capacity = 1;
        while (capacity < initialCapacity){
            capacity <<= 1;
        }
        this.loadFactor = loadFactor;
        this.threshold = (int) (capacity * loadFactor);
        this.table = newTable(capacity);
        this.mask = capacity - 1;
    }

    @Override
    @SuppressWarnings("unchecked")
    public IntMap<T> clone(){
        try {
            IntMap<T> clone = (IntMap<T>) super.clone();
            Entry<T>[] newTable = newTable(table.length);
            for (int i = table.length - 1; i >= 0; i--){
                if (table[i] != null)
                    newTable[i] = table[i].clone();
            }
            clone.table = newTable;
            return clone;
        } catch (CloneNotSupportedException ex){
        }
        return null;
    }

    /**
     *  Called internally by com.jme3.util.clone.Cloner.  Do not call directly.
     */
    @Override
    public Object jmeClone() {
        try {
            return super.clone();
        } catch (CloneNotSupportedException ex) {
            throw new AssertionError();
        }
    }

    /**
     *  Called internally by com.jme3.util.clone.Cloner.  Do not call directly.
     */
    @Override
    public void cloneFields(Cloner cloner, Object original) {
        this.table = cloner.clone(table);
    }

    /**
     * Tests whether the map contains a value.
     *
     * @param value value
     * @return true if contained
     */
    public boolean containsValue(Object value) {
        Entry<T>[] table = this.table;
        for (int i = table.length; i-- > 0;){
            for (Entry<T> e = table[i]; e != null; e = e.next){
                if (e.value.equals(value)){
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Tests whether the map contains a key.
     *
     * @param key key
     * @return true if contained
     */
    public boolean containsKey(int key) {
        int index = ((int) key) & mask;
        for (Entry<T> e = table[index]; e != null; e = e.next){
            if (e.key == key){
                return true;
            }
        }
        return false;
    }

    /**
     * Returns the value of a key.
     *
     * @param key key
     * @return value, or null
     */
    public T get(int key) {
        int index = key & mask;
        for (Entry<T> e = table[index]; e != null; e = e.next){
            if (e.key == key){
                return e.value;
            }
        }
        return null;
    }

    /**
     * Sets the value of a key.
     *
     * @param key key
     * @param value value
     * @return previous value, or null
     */
    public T put(int key, T value) {
        int index = key & mask;
        // Check if key already exists.
        for (Entry<T> e = table[index]; e != null; e = e.next){
            if (e.key != key){
                continue;
            }
            T oldValue = e.value;
            e.value = value;
            return oldValue;
        }
        table[index] = new Entry<>(key, value, table[index]);
        if (size++ >= threshold){
            // Rehash.
            int newCapacity = 2 * capacity;
            Entry<T>[] newTable = newTable(newCapacity);
            Entry<T>[] src = table;
            int bucketMask = newCapacity - 1;
            for (int j = 0; j < src.length; j++){
                Entry<T> e = src[j];
                if (e != null){
                    src[j] = null;
                    do{
                        Entry<T> next = e.next;
                        index = e.key & bucketMask;
                        e.next = newTable[index];
                        newTable[index] = e;
                        e = next;
                    }while (e != null);
                }
            }
            table = newTable;
            capacity = newCapacity;
            threshold = (int) (newCapacity * loadFactor);
            mask = capacity - 1;
        }
        return null;
    }

    /**
     * Removes a key.
     *
     * @param key key
     * @return removed value, or null
     */
    public T remove(int key) {
        int index = key & mask;
        Entry<T> prev = table[index];
        Entry<T> e = prev;
        while (e != null){
            Entry<T> next = e.next;
            if (e.key == key){
                size--;
                if (prev == e){
                    table[index] = next;
                }else{
                    prev.next = next;
                }
                return e.value;
            }
            prev = e;
            e = next;
        }
        return null;
    }

    /**
     * Returns the number of entries.
     *
     * @return size
     */
    public int size() {
        return size;
    }

    /**
     * Removes every entry.
     */
    public void clear() {
        Entry<T>[] table = this.table;
        for (int index = table.length; --index >= 0;) {
            table[index] = null;
        }
        size = 0;
    }

    @Override
    public Iterator<Entry<T>> iterator() {
        IntMapIterator it = new IntMapIterator();
        it.beginUse();
        return it;
    }

    final class IntMapIterator implements Iterator<Entry<T>> {

        /**
         * Current entry.
         */
        private Entry<T> cur;

        /**
         * Entry in the table
         */
        private int idx = 0;

        /**
         * Element in the entry
         */
        private int el  = 0;

        public IntMapIterator() {
        }

        public void beginUse(){
            cur = table[0];
            idx = 0;
            el = 0;
        }

        @Override
        public boolean hasNext() {
            return el < size;
        }

        @Override
        public Entry<T> next() {
            if (el >= size)
                throw new NoSuchElementException("No more elements!");

            if (cur != null) {
                Entry<T> e = cur;
                cur = cur.next;
                el++;
                return e;
            }
//            if (cur != null && cur.next != null){
                // if we have a current entry, continue to the next entry in the list
//                cur = cur.next;
//                el++;
//                return cur;
//            }

            do {
                // either we exhausted the current entry list, or
                // the entry was null. find another non-null entry.
                cur = table[++idx];
            } while (cur == null);

            Entry<T> e = cur;
            cur = cur.next;
            el ++;

            return e;
        }

        @Override
        public void remove() {
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> Entry<T>[] newTable(int size) {
        return (Entry<T>[]) new Entry<?>[size];
    }

    /**
     * Key and value of an {@link IntMap}.
     *
     * @param <T> value type
     */
    public static final class Entry<T> implements Cloneable, JmeCloneable {

        final int key;
        T value;
        Entry<T> next;

        Entry(int k, T v, Entry<T> n) {
            key = k;
            value = v;
            next = n;
        }

        /**
         * Returns the key.
         *
         * @return key
         */
        public int getKey(){
            return key;
        }

        /**
         * Returns the value.
         *
         * @return value
         */
        public T getValue(){
            return value;
        }

        @Override
        public String toString(){
            return key + " => " + value;
        }

        @Override
        @SuppressWarnings("unchecked")
        public Entry<T> clone(){
            try {
                Entry<T> clone = (Entry<T>) super.clone();
                clone.next = next != null ? next.clone() : null;
                return clone;
            } catch (CloneNotSupportedException ex) {
            }
            return null;
        }

        @Override
        public Object jmeClone() {
            try {
                return super.clone();
            } catch (CloneNotSupportedException ex) {
                throw new AssertionError();
            }
        }

        @Override
        public void cloneFields(Cloner cloner, Object original) {
            this.value = cloner.clone(value);
            this.next = cloner.clone(next);
        }
    }
}
