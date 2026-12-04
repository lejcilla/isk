package com.bloodwyrm.caraxes.client.anim;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;

/**
 * Vhagar's own pose pass, run after the shared animator.
 *
 * <p>She is very old: the neck hangs a little lower and sways slowly on the ground, and the loose skin under her
 * throat (bones {@code dewlap1..3}) keeps hanging with gravity and swings after every movement of the neck: it lags
 * behind each heavy wingbeat in flight, sways with her steps and breathing on the ground.
 */
public final class VhagarRig {
    private static final float SLEEP_NECK_LIFT = 6.0F;   // degrees
    private static final String[] DEWLAPS = new String[]{"dewlap1", "dewlap2", "dewlap3"};
    private static final String[][] CHAINS = new String[][]{
        {"Body3", "drogon3", "Neck"},
        {"Body3", "drogon3", "Neck", "Neck3", "Neck2"},
        {"Body3", "drogon3", "Neck", "Neck3", "Neck2", "Neck4"}
    };

    private VhagarRig() {
    }

    public static void apply(BedrockModel m, CaraxesAnimator.State st, double now) {
        float air = clamp01(st.layerWeight("air"));
        float ground = 1.0F - air;
        float sleep = clamp01(st.sleepW);
        float awake = 1.0F - sleep;
        FlightRig.Params p = st.air;
        float flap = p.flap * air;
        float d = p.downFrac;
        float walk = clamp01(st.speed / 0.3F) * ground;

        // slow, old sway of the neck on the ground (breathing; a faint tremor when standing still)
        double w = now * 2.0 * Math.PI;
        float sway = (float)Math.sin(w * 0.11 + 0.4) * 1.6F + (float)Math.sin(w * 0.37) * 0.35F;
        float breathe = (float)Math.sin(w * 0.2);
        addRot(m, "Neck", 1.2F * breathe * ground * awake, sway * ground * awake, 0.0F);
        addRot(m, "Neck2", 0.8F * breathe * ground * awake, 0.7F * sway * ground * awake, 0.0F);
        addRot(m, "Neck4", -0.6F * breathe * ground * awake, 0.4F * sway * ground * awake, 0.0F);
        // the shared sleep pose lays her long neck so low that her deep lower jaw sank into the ground: lift the
        // middle of the neck a little while she sleeps, so the jaw rests on the ground instead
        addRot(m, "Neck2", -SLEEP_NECK_LIFT * sleep, 0.0F, 0.0F);

        for (int i = 0; i < DEWLAPS.length; i++) {
            ModelBone dew = m.bone(DEWLAPS[i]);
            if (dew == null) {
                continue;
            }

            // keep hanging down: undo most of the pitch and roll the neck chain has picked up
            float pitch = 0.0F;
            float roll = 0.0F;
            float yaw = 0.0F;
            for (String name : CHAINS[i]) {
                ModelBone b = m.bone(name);
                if (b != null) {
                    pitch += b.rotX - b.restRotX;
                    roll += b.rotZ - b.restRotZ;
                    yaw += b.rotY - b.restRotY;
                }
            }

            float lag = 0.38F + 0.07F * (float)i;
            float swingAir = flap * 9.0F * FlightRig.stroke(p.phase - lag, d);
            float swingWalk = walk * 4.5F * (float)Math.sin(w * 1.05 - 0.8 * (double)i);
            float swingBreath = (2.0F + 1.0F * sleep) * (float)Math.sin(w * 0.2 - 0.9 - 0.5 * (double)i);
            float side = -0.45F * yaw * 57.29578F + (2.2F * walk + 1.2F * awake * ground) * (float)Math.sin(w * 0.52 - 0.6 * (double)i);
            dew.rotX = dew.restRotX - 0.8F * pitch + rad(swingAir + swingWalk + swingBreath);
            dew.rotZ = dew.restRotZ - 0.8F * roll + rad(side);
            float stretch = 1.0F + 0.035F * Math.max(0.0F, swingAir / 9.0F) * flap;
            dew.scaleY = stretch;
        }

        VhagarStance.apply(m, st);
    }

    private static void addRot(BedrockModel m, String name, float x, float y, float z) {
        ModelBone b = m.bone(name);
        if (b != null) {
            b.rotX -= rad(x);
            b.rotY -= rad(y);
            b.rotZ += rad(z);
        }
    }

    private static float rad(float deg) {
        return deg * ((float)Math.PI / 180.0F);
    }

    private static float clamp01(float v) {
        return v < 0.0F ? 0.0F : (v > 1.0F ? 1.0F : v);
    }
}
