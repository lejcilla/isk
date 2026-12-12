package com.bloodwyrm.caraxes.client.anim;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.render.SheepstealerWings;

/** Sheepstealer's own rig: a lazy tail on the ground, legs hanging in flight, wings tucked in close on the ground. */
public final class SheepstealerRig {
    private SheepstealerRig() {
    }

    public static void apply(BedrockModel model, CaraxesAnimator.State st, double now) {
        SheepstealerTail.apply(model, st, now);
        SheepstealerLegs.apply(model, st, now);
        SheepstealerWings.tuck(model, WingFoldState.groundWeight(st));
    }
}
