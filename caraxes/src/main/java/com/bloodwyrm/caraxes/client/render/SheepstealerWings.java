package com.bloodwyrm.caraxes.client.render;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;

/** Sheepstealer's wing outline (shallow arches between the fingers) and the fingers drawn in shorter on the ground. */
public final class SheepstealerWings {
    public static final float TIP_FREE = 0.07F;
    /** depth, position of the deepest point, steepness; per panel: lead, rear1, rear2, inner (see CannibalWings). */
    private static final float[][] SPEC = new float[][]{{0.15F, 0.5F, 0.62F}, {0.19F, 0.52F, 0.58F}, {0.2F, 0.5F, 0.58F}, {0.2F, 0.48F, 0.72F}};
    public static final float[][] OUTLINE = new float[][]{arch(SPEC[0]), arch(SPEC[1]), arch(SPEC[2]), arch(SPEC[3])};
    private static final String[] TUCK_FINGERS = new String[]{"wing13", "wing5", "wing1", "wing10"};
    /** How long each finger is with the wings folded on the ground (1 = full length). */
    public static float[] TUCK = new float[]{0.9F, 0.64F, 0.58F, 0.7F};

    private SheepstealerWings() {
    }

    public static void tuck(BedrockModel model, float ground) {
        if (!(ground <= 0.001F)) {
            for (String side : new String[]{"left", "right"}) {
                for (int i = 0; i < TUCK_FINGERS.length; i++) {
                    ModelBone b = model.bone(side + TUCK_FINGERS[i]);
                    if (b != null) {
                        float k = 1.0F - ground * (1.0F - TUCK[i]);
                        b.scaleX *= k;
                        b.scaleZ *= k;
                    }
                }
            }
        }
    }

    /** (t, d) pairs: 0 at both ends, deepest at 'peak', rising steeply off the ends. */
    private static float[] arch(float[] spec) {
        int n = 33;
        float[] out = new float[n * 2];

        for (int i = 0; i < n; i++) {
            float t = (float)i / (float)(n - 1);
            float u = t < spec[1] ? t / spec[1] : (1.0F - t) / (1.0F - spec[1]);
            float d = i != 0 && i != n - 1 ? spec[0] * (float)Math.pow(Math.sin((Math.PI / 2) * (double)u), (double)spec[2]) : 0.0F;
            out[i * 2] = t;
            out[i * 2 + 1] = d;
        }

        return out;
    }
}
