package com.bloodwyrm.caraxes.client.render;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import com.bloodwyrm.caraxes.client.model.ModelCube;

public final class WingFold {
    private static final String[] SIDES = new String[]{"left", "right"};
    private static final String[] FINGERS = new String[]{"wing13", "wing5", "wing1", "wing10"};
    private static final String STRUT = "wing15";
    public static float FOLDED_SPREAD = 0.42F;
    public static float STRUT_SPREAD = 0.35F;

    private WingFold() {
    }

    public static void apply(BedrockModel model, float weight) {
        float keep = 1.0F - weight * (1.0F - FOLDED_SPREAD);
        float strutKeep = STRUT_SPREAD + (Math.min(STRUT_SPREAD, FOLDED_SPREAD) - STRUT_SPREAD) * weight;

        for (String side : SIDES) {
            ModelBone ref = model.bone(side + FINGERS[FINGERS.length - 1]);
            if (ref != null && !ref.cubes.isEmpty()) {
                float refAngle = angle(ref);
                if (weight > 0.001F) {
                    for (int i = 0; i < FINGERS.length - 1; i++) {
                        fold(model.bone(side + FINGERS[i]), refAngle, keep);
                    }
                }

                fold(model.bone(side + "wing15"), refAngle, strutKeep);
            }
        }
    }

    private static void fold(ModelBone f, float refAngle, float keep) {
        if (f != null && !f.cubes.isEmpty()) {
            float a = angle(f);
            float target = refAngle + (a - refAngle) * keep;
            f.rotY += target - a;
        }
    }

    private static float angle(ModelBone finger) {
        ModelCube c = finger.cubes.get(0);
        return c.rotY + finger.rotY;
    }
}
