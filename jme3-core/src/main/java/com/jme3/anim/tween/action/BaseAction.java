/*
 * Copyright (c) 2009-2024 jMonkeyEngine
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

import com.jme3.anim.AnimationMask;
import com.jme3.anim.tween.ContainsTweens;
import com.jme3.anim.tween.Tween;
import com.jme3.util.collections.SafeArrayList;
import com.jme3.util.clone.Cloner;
import com.jme3.util.clone.JmeCloneable;
import java.util.List;

/**
 * A simple implementation for the abstract class {@link Action} to provide a wrapper for a {@link Tween}.
 * Internally, it is used as a helper class for {@link Action} to extract and gather actions from a tween and interpolate it.
 * <p>
 * An example showing two clip actions running in parallel at 2x of their ordinary speed
 * by the help of BaseAction on a new Animation Layer :
 * <pre class="prettyprint">
 * //create a base action from a tween.
 * final BaseAction action = new BaseAction(Tweens.parallel(clipAction0, clipAction1));
 * //set the action properties - utilized within the #{@link Action} class.
 * baseAction.setSpeed(2f);
 * //register the action as an observer to the animComposer control.
 * animComposer.addAction("basicAction", action);
 * //make a new Layer for a basic armature mask
 * animComposer.makeLayer(ActionState.class.getSimpleName(), new ArmatureMask());
 * //run the action within this layer
 * animComposer.setCurrentAction("basicAction", ActionState.class.getSimpleName());
 * </pre>
 * Created by Nehon.
 */
public class BaseAction extends Action {

    private Tween tween;
    private boolean maskPropagationEnabled = true;

    /**
     * Instantiates an action from a tween by extracting the actions from a tween
     * to a list of sub-actions to be interpolated later.
     *
     * @param tween a tween to extract the actions from (not null).
     */
    public BaseAction(Tween tween) {
        this.tween = tween;
        setLength(tween.getLength());
        List<Action> subActions = new SafeArrayList<>(Action.class);
        gatherActions(tween, subActions);
        actions = new Action[subActions.size()];
        subActions.toArray(actions);
    }

    /**
     * Tests whether the animation mask is applied to the wrapped actions {@link BaseAction#actions}.
     *
     * @return true if mask propagation to child actions is enabled else returns false.
     */
    public boolean isMaskPropagationEnabled() {
        return maskPropagationEnabled;
    }

    /**
     * Determines whether to apply the animation mask to the wrapped or child actions {@link BaseAction#actions}.
     *
     * @param maskPropagationEnabled If true, then mask set by AnimLayer will be
     *                               forwarded to all child actions (Default=true).
     */
    public void setMaskPropagationEnabled(boolean maskPropagationEnabled) {
        this.maskPropagationEnabled = maskPropagationEnabled;
    }

    /**
     * Sets the animation mask which determines which part of the model will 
     * be animated by the animation layer. If the {@link BaseAction#isMaskPropagationEnabled()} is false, setting
     * the mask attribute will not affect the actions under this base action. Setting this to 'null' will animate
     * the entire model.
     *
     * @param mask an animation mask to be applied to this action (nullable).
     * @see com.jme3.anim.AnimLayer to adjust the animation mask to control which part will be animated
     * @see BaseAction#setMaskPropagationEnabled(boolean)
     */
    @Override
    public void setMask(AnimationMask mask) {
        super.setMask(mask);

        if (maskPropagationEnabled) {
            for (Action action : actions) {
                action.setMask(mask);
            }
        }
    }

    @Override
    public boolean interpolate(double t) {
        return tween.interpolate(t);
    }
    
    /**
     * Clones the wrapped tween when it supports JME cloning or the cloner has
     * an explicit mapping or clone function for it. Other custom tweens remain
     * shared with the original action.
     *
     * <p>Custom subclasses of {@link com.jme3.anim.tween.AbstractTween} inherit
     * shallow copying of their fields. They need to override cloneFields only
     * when referenced fields should be cloned or remapped instead of shared.</p>
     *
     * @param cloner the cloner that's cloning this action (not null)
     * @param original the action from which this action was shallow-cloned
     */
    @Override
    public void cloneFields(Cloner cloner, Object original) {
        super.cloneFields(cloner, original);
        if (tween != null && (tween instanceof JmeCloneable || cloner.isCloned(tween)
                || cloner.getCloneFunction(tween.getClass()) != null)) {
            tween = cloner.clone(tween);
        }
    }

    /**
     * Extracts the actions from a tween into a list.
     *
     * @param tween      the tween to extract the actions from (not null).
     * @param subActions a collection to gather the extracted actions (not null).
     */
    private void gatherActions(Tween tween, List<Action> subActions) {
        if (tween instanceof Action) {
            subActions.add((Action) tween);
        } else if (tween instanceof ContainsTweens) {
            Tween[] tweens = ((ContainsTweens) tween).getTweens();
            for (Tween t : tweens) {
                gatherActions(t, subActions);
            }
        }
    }
}
