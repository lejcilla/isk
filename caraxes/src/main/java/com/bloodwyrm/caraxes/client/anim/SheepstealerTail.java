package com.bloodwyrm.caraxes.client.anim;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;

/** A slow, lazy side to side swing of the tail on the ground (idle, sitting, walking), a wave running to the tip. */
public final class SheepstealerTail {
    private static final String[] TAIL = new String[]{"Tail", "Tail2", "Tail3", "Tail4", "Tail5"};
    private static final float[] AMP = new float[]{3.0F, 4.5F, 6.0F, 7.5F, 9.0F};
    private static final double PERIOD = 5.2;
    private static final double LAG = 0.6;

    private SheepstealerTail() {
    }

    public static void apply(BedrockModel model, CaraxesAnimator.State st, double now) {
        if (st != null && !st.airborne) {
            float idle = 0.0F;
            float walk = 0.0F;

            for (CaraxesAnimator.Layer l : st.layers.values()) {
                if ("idle".equals(l.name)) {
                    idle += l.eff;
                } else if ("sit".equals(l.name)) {
                    idle += 0.6F * l.eff;
                } else if ("walk".equals(l.name)) {
                    walk += l.eff;
                }
            }

            float w = Math.min(1.0F, idle + 0.35F * walk);
            w *= (1.0F - Math.min(1.0F, st.sleepW)) * (1.0F - Math.min(1.0F, st.fireW));
            if (!(w <= 0.001F)) {
                double phase = (now + st.seedOffset) * (Math.PI * 2) / PERIOD;

                for (int i = 0; i < TAIL.length; i++) {
                    ModelBone b = model.bone(TAIL[i]);
                    if (b != null) {
                        double s = Math.sin(phase - LAG * (double)i) + 0.3 * Math.sin(0.47 * phase + 1.1 - 0.45 * (double)i);
                        b.rotY = b.rotY + (float)Math.toRadians((double)(w * AMP[i]) * s);
                    }
                }
            }
        }
    }
}
