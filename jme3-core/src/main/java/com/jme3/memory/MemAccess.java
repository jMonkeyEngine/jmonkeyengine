package com.jme3.memory;

/**
 * Whether memory is read, written, or both.
 */
public enum MemAccess {

    /** Read only. */
    Read(true, false),
    /** Write only. */
    Write(false, true),
    /** Read and written. */
    ReadWrite(true, true);

    private final boolean read, write;

    MemAccess(boolean read, boolean write) {
        this.read = read;
        this.write = write;
    }

    /**
     * Returns the read flag.
     *
     * @return read flag
     */
    public boolean isRead() {
        return read;
    }

    /**
     * Returns the write flag.
     *
     * @return write flag
     */
    public boolean isWrite() {
        return write;
    }

}
