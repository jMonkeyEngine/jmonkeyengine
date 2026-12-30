package com.jme3.util.collections;

import java.util.Comparator;

/**
 * Comparator of primitive ints.
 */
public interface IntComparator extends Comparator<Integer> {

    /**
     * Compares two ints.
     *
     * @param o1 first value
     * @param o2 second value
     * @return negative, zero or positive as {@code o1} is less than, equal to or greater than
     *     {@code o2}
     */
    int compare(int o1, int o2);

    @Override
    default int compare(Integer o1, Integer o2) {
        return compare((int)o1, (int)o2);
    }

}
