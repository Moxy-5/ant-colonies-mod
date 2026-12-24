package com.antcolonies.savanna.client;

import com.antcolonies.savanna.animal.FieldCricketEntity;
import software.bernie.geckolib.animation.AnimationState;

/** The field cricket; a leg in a driver ant's jaws is drawn to those jaws ({@link HeldLegs}). */
public class FieldCricketModel extends SmallCreatureModel<FieldCricketEntity> {
    public FieldCricketModel() {
        super("field_cricket", FieldCricketEntity.COATS);
    }

    @Override
    public void setCustomAnimations(FieldCricketEntity cricket, long instanceId, AnimationState<FieldCricketEntity> state) {
        super.setCustomAnimations(cricket, instanceId, state);
        HeldLegs.draw(cricket, name -> getAnimationProcessor().getBone(name), state.getPartialTick());
    }
}
