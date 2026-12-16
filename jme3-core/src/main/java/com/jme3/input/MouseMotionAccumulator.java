/*
 * Copyright (c) 2009-2026 jMonkeyEngine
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
package com.jme3.input;

/**
 * Converts fractional relative mouse motion to whole pixels for input backends,
 * retaining the unreported fraction independently on each axis.
 */
public final class MouseMotionAccumulator {

    private double remainderX;
    private double remainderY;

    /**
     * Adds horizontal movement and returns the whole pixels ready to report.
     *
     * @param delta horizontal movement in input pixels
     * @return the signed horizontal delta to report
     */
    public int addX(double delta) {
        double accumulated = remainderX + delta;
        int whole = (int) accumulated;
        remainderX = remainder(accumulated, whole);
        return whole;
    }

    /**
     * Adds vertical movement and returns the whole pixels ready to report.
     *
     * @param delta vertical movement in input pixels
     * @return the signed vertical delta to report
     */
    public int addY(double delta) {
        double accumulated = remainderY + delta;
        int whole = (int) accumulated;
        remainderY = remainder(accumulated, whole);
        return whole;
    }

    /** Discards unreported fractions, for example when a mouse capture ends. */
    public void clear() {
        remainderX = 0.0;
        remainderY = 0.0;
    }

    private static double remainder(double accumulated, int whole) {
        double fraction = accumulated - whole;
        // A non-finite or out-of-range event must not affect later events.
        return Math.abs(fraction) < 1.0 ? fraction : 0.0;
    }
}
