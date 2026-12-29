/*
 * Copyright (c) 2009-2022 jMonkeyEngine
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
package com.jme3.anim.tween.action;

import com.jme3.anim.util.HasLocalTransform;
import com.jme3.math.FastMath;
import com.jme3.math.Transform;
import com.jme3.util.clone.Cloner;
import com.jme3.util.clone.JmeCloneable;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * Action blending between child actions by the value of a {@link BlendSpace}.
 *
 * <p>Children of different lengths are stretched to the same length; see {@link
 * #setSpeedFactors(double...)} to compensate.
 */
public class BlendAction extends BlendableAction {

    private int firstActiveIndex;
    private int secondActiveIndex;
    private BlendSpace blendSpace;
    private float blendWeight;
    final private double[] timeFactor;
    private double[] speedFactors;
    private Map<HasLocalTransform, Transform> targetMap = new HashMap<>();

    /**
     * Creates a blend action.
     *
     * @param blendSpace blend space choosing the children and weight
     * @param actions child actions
     */
    public BlendAction(BlendSpace blendSpace, BlendableAction... actions) {
        super(actions);
        timeFactor = new double[actions.length];
        this.blendSpace = blendSpace;
        blendSpace.setBlendAction(this);

        for (BlendableAction action : actions) {
            if (action.getLength() > getLength()) {
                setLength(action.getLength());
            }
            Collection<HasLocalTransform> targets = action.getTargets();
            for (HasLocalTransform target : targets) {
                Transform t = targetMap.get(target);
                if (t == null) {
                    t = new Transform();
                    targetMap.put(target, t);
                }
            }
        }

        //Blending effect maybe unexpected when blended animation don't have the same length
        //Stretching any action that doesn't have the same length.
        for (int i = 0; i < this.actions.length; i++) {
            this.timeFactor[i] = 1;
            if (this.actions[i].getLength() != getLength()) {
                double actionLength = this.actions[i].getLength();
                if (actionLength > 0 && getLength() > 0) {
                    this.timeFactor[i] = this.actions[i].getLength() / getLength();
                }
            }
        }

        // Calculate default factors that dynamically adjust speed to resolve
        // slow motion effect on stretched actions.
        applyDefaultSpeedFactors();
    }

    @Override
    public void doInterpolate(double t) {
        blendWeight = blendSpace.getWeight();
        BlendableAction firstActiveAction = (BlendableAction) actions[firstActiveIndex];
        BlendableAction secondActiveAction = (BlendableAction) actions[secondActiveIndex];
        firstActiveAction.setCollectTransformDelegate(this);
        secondActiveAction.setCollectTransformDelegate(this);

        // Only interpolate the first action if the weight is below 1.
        if (blendWeight < 1f) {
            firstActiveAction.setWeight(1f);
            firstActiveAction.interpolate(t * timeFactor[firstActiveIndex]);
            if (blendWeight == 0) {
                for (HasLocalTransform target : targetMap.keySet()) {
                    collect(target, targetMap.get(target));
                }
            }
        }

        //Second action should be interpolated
        secondActiveAction.setWeight(blendWeight);
        secondActiveAction.interpolate(t * timeFactor[secondActiveIndex]);

        firstActiveAction.setCollectTransformDelegate(null);
        secondActiveAction.setCollectTransformDelegate(null);

    }

    /**
     * Returns the actions.
     *
     * @return actions
     */
    protected Action[] getActions() {
        return actions;
    }

    /**
     * Returns the blend space.
     *
     * @return blend space
     */
    public BlendSpace getBlendSpace() {
        return blendSpace;
    }

    @Override
    public double getSpeed() {
        if (speedFactors != null) {
            return super.getSpeed() * FastMath.interpolateLinear(blendWeight,
                    (float) speedFactors[firstActiveIndex],
                    (float) speedFactors[secondActiveIndex]);
        }

        return super.getSpeed();
    }

    /**
     * Returns the speed factors.
     *
     * @return The speed factor or null if there is none
     */
    public double[] getSpeedFactors() {
        return speedFactors;
    }

    /**
     * Used to resolve the slow motion side effect caused by stretching actions that
     * doesn't have the same length.
     *
     * @param speedFactors The speed factors for each child action. BlendAction will
     *                     interpolate factor for current frame based on blend weight
     *                     and will multiply it to speed.
     */
    public void setSpeedFactors(double... speedFactors) {
        if (speedFactors.length != actions.length) {
            throw new IllegalArgumentException("Array length must be " + actions.length);
        }

        this.speedFactors = speedFactors;
    }

    /**
     * Removes the speed factors.
     */
    public void clearSpeedFactors() {
        this.speedFactors = null;
    }

    /**
     * BlendAction will stretch it's child actions if they don't have the same length.
     * This might cause stretched animations to run slowly. This method generates factors
     * based on how much actions are stretched. Multiplying this factor to base speed will
     * resolve the slow-motion side effect caused by stretching. BlendAction will use the
     * blend weight taken from BlendSpace to interpolate the speed factor for current frame.
     */
    public void applyDefaultSpeedFactors() {
        double[] factors = Arrays.stream(getActions())
                .mapToDouble(action -> getLength() / action.getLength())
                .toArray();
        setSpeedFactors(factors);
    }

    /**
     * Sets the first active index.
     *
     * @param index first active index
     */
    protected void setFirstActiveIndex(int index) {
        this.firstActiveIndex = index;
    }

    /**
     * Sets the second active index.
     *
     * @param index second active index
     */
    protected void setSecondActiveIndex(int index) {
        this.secondActiveIndex = index;
    }

    @Override
    public Collection<HasLocalTransform> getTargets() {
        return targetMap.keySet();
    }

    @Override
    public void collectTransform(HasLocalTransform target, Transform t, float weight, BlendableAction source) {

        Transform tr = targetMap.get(target);
        if (weight == 1) {
            tr.set(t);
        } else if (weight > 0) {
            tr.interpolateTransforms(tr, t, weight);
        }

        if (source == actions[secondActiveIndex]) {
            collect(target, tr);
        }
    }

    /**
     * Resolve the cloned child targets and copy mutable blending state.
     * Blend spaces implementing {@link JmeCloneable}, with an existing cloner
     * mapping, or with a registered clone function use the same cloner. Other
     * spaces remain shared and are not rebound.
     *
     * @param cloner the cloner that's cloning this action (not null)
     * @param original the action from which this action was shallow-cloned
     */
    @Override
    public void cloneFields(Cloner cloner, Object original) {
        super.cloneFields(cloner, original);
        Map<HasLocalTransform, Transform> clonedTargets = new HashMap<>();
        for (Map.Entry<HasLocalTransform, Transform> entry : targetMap.entrySet()) {
            HasLocalTransform target = entry.getKey();
            // A custom child action may deliberately retain a non-cloneable target.
            if (cloner.isCloned(target)) {
                target = cloner.clone(target);
            }
            clonedTargets.put(target, cloner.clone(entry.getValue()));
        }
        targetMap = clonedTargets;
        speedFactors = cloner.clone(speedFactors);
        if (blendSpace instanceof JmeCloneable || cloner.isCloned(blendSpace)
                || cloner.getCloneFunction(blendSpace.getClass()) != null) {
            blendSpace = cloner.clone(blendSpace);
        }
    }

    private void collect(HasLocalTransform target, Transform tr) {
        if (collectTransformDelegate != null) {
            collectTransformDelegate.collectTransform(target, tr, this.getWeight(), this);
        } else {
            if (getTransitionWeight() == 1) {
                target.setLocalTransform(tr);
            } else {
                Transform trans = target.getLocalTransform();
                trans.interpolateTransforms(trans, tr, getTransitionWeight());
                target.setLocalTransform(trans);
            }
        }
    }

}
