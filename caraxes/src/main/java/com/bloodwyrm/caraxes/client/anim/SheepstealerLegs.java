package com.bloodwyrm.caraxes.client.anim;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;

/**
 * Hind legs hanging down under the belly in flight (instead of the shared tuck or Caraxes' spread legs), swaying a
 * little out of step with each other, and following the root of the tail. Faded in with the air layer and out again
 * while the dragon comes in to land.
 */
public final class SheepstealerLegs {
    private static final String[] SEGMENTS = new String[]{"", "2", "3", "4", "5", "6", "7", "8"};
    /** Per leg bone (hip, knee, ankle, foot, toes): degrees x (forward swing), y (out), z. */
    public static final float[][] HANG = new float[][]{
        {30.0F, 5.0F, 0.0F},
        {18.0F, 0.0F, 0.0F},
        {-10.0F, 0.0F, 0.0F},
        {22.0F, 0.0F, 0.0F},
        {40.0F, 0.0F, 0.0F},
        {40.0F, 0.0F, 0.0F},
        {40.0F, 0.0F, 0.0F},
        {40.0F, 0.0F, 0.0F}
    };
    private static final double SWAY_PERIOD = 3.1;

    private SheepstealerLegs() {
    }

    public static void apply(BedrockModel model, CaraxesAnimator.State st, double now) {
        if (st != null) {
            float w = clamp01(st.layerWeight("air"));
            if (st.landing != null) {
                w *= 1.0F - clamp01(st.landing.approach);
            }

            hang(model, w, now + st.seedOffset);
        }
    }

    public static void hang(BedrockModel model, float weight, double time) {
        if (!(weight <= 0.001F)) {
            float w = weight * weight * (3.0F - 2.0F * weight);
            float swayRight = (float)Math.sin(time * (Math.PI * 2) / SWAY_PERIOD);

            for (int side = 0; side < 2; side++) {
                float mirror = side == 0 ? 1.0F : -1.0F;
                String leg = side == 0 ? "Legright" : "Legleft";
                float sway = side == 0 ? swayRight : (float)Math.sin(time * (Math.PI * 2) / SWAY_PERIOD + 1.3);

                for (int i = 0; i < SEGMENTS.length; i++) {
                    ModelBone b = model.bone(leg + SEGMENTS[i]);
                    if (b != null) {
                        float[] h = HANG[i];
                        float extra = i == 0 ? 3.0F * sway : (i == 1 ? 2.0F * sway : 0.0F);
                        float tx = b.restRotX - (float)Math.toRadians((double)(h[0] + extra));
                        float ty = b.restRotY - (float)Math.toRadians((double)(-mirror * h[1]));
                        float tz = b.restRotZ + (float)Math.toRadians((double)(mirror * h[2]));
                        b.rotX = b.rotX + (tx - b.rotX) * w;
                        b.rotY = b.rotY + (ty - b.rotY) * w;
                        b.rotZ = b.rotZ + (tz - b.rotZ) * w;
                    }
                }
            }

            // the root of the tail swings less in flight, and the legs follow what is left of it
            ModelBone tail = model.bone("Tail");
            ModelBone tail2 = model.bone("Tail2");
            damp(tail, 1.0F - 0.7F * w);
            damp(tail2, 1.0F - 0.4F * w);
            if (tail != null) {
                float dx = tail.rotX - tail.restRotX;
                float dy = tail.rotY - tail.restRotY;
                if (tail2 != null) {
                    dx += 0.5F * (tail2.rotX - tail2.restRotX);
                    dy += 0.5F * (tail2.rotY - tail2.restRotY);
                }

                for (String name : new String[]{"Legright", "Legleft"}) {
                    ModelBone hip = model.bone(name);
                    if (hip != null) {
                        hip.rotX += 0.5F * dx * w;
                        hip.rotY += 0.5F * dy * w;
                    }
                }
            }
        }
    }

    private static void damp(ModelBone b, float k) {
        if (b != null) {
            b.rotX = b.restRotX + (b.rotX - b.restRotX) * k;
            b.rotY = b.restRotY + (b.rotY - b.restRotY) * k;
            b.rotZ = b.restRotZ + (b.rotZ - b.restRotZ) * k;
        }
    }

    private static float clamp01(float v) {
        return v < 0.0F ? 0.0F : (v > 1.0F ? 1.0F : v);
    }
}
