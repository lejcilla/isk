package com.bloodwyrm.caraxes.client.anim;

import com.bloodwyrm.caraxes.client.model.BedrockModel;

/** Sunfyre's own rig: his hind legs hang down under him in flight (as Sheepstealer's do) instead of tucking up. */
public final class SunfyreRig {
    private SunfyreRig() {
    }

    public static void apply(BedrockModel model, CaraxesAnimator.State st, double now) {
        SheepstealerLegs.apply(model, st, now);
    }
}
