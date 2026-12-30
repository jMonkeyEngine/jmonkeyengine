package com.jme3.scene;

/**
 * How a node's component relates to the components of the same type on its ancestors and
 * descendants.
 */
public enum InheritMode {

    /**
     * Pulls the component of the same type of the parent node, if not null.
     */
    Pull(1, false),

    /**
     * Pushes this component to descendents.
     */
    Push(2, false),

    /**
     * Pushes this component to descendents. Pushes from parent components are ignored.
     */
    PushIgnoreParent(2, true),

    /**
     * No inheritance, but can be {@link InheritMode#Push pushed} to.
     */
    Off(0, false),

    /**
     * No inheritance. Pushes from parent components are ignored.
     */
    OffIgnoreParent(0, true);

    private static final byte OFF = 0x0;
    private static final byte PULL = 0x1;
    private static final byte PUSH = 0x2;

    private final byte mode;
    private final boolean ignoreParent;

    InheritMode(int mode, boolean ignoreParent) {
        this.mode = (byte)mode;
        this.ignoreParent = ignoreParent;
    }

    /**
     * Tests whether the component is not inherited at all.
     *
     * @return true if off
     */
    public boolean isOff() {
        return mode == OFF;
    }

    /**
     * Tests whether the component is pulled from the parent.
     *
     * @return true if pulling
     */
    public boolean isPull() {
        return mode == PULL;
    }

    /**
     * Tests whether the component is pushed to descendants.
     *
     * @return true if pushing
     */
    public boolean isPush() {
        return mode == PUSH;
    }

    /**
     * Returns the ignore parent flag.
     *
     * @return ignore parent flag
     */
    public boolean isIgnoreParent() {
        return ignoreParent;
    }

}
