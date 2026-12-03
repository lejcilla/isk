package com.bloodwyrm.caraxes.client.render;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;

public final class WingShape {
    static final String[] FINGERS = new String[]{"wing13", "wing5", "wing1", "wing10"};
    public static final float[] SWEEP = new float[]{21.31F, 23.47F, 5.99F, 8.62F};
    public static float HUMERUS_SWEEP = -4.71F;
    public static float FOREARM_SWEEP = 19.74F;

    private WingShape() {
    }

    public static void apply(BedrockModel model, float flight) {
        for (String side : new String[]{"left", "right"}) {
            float s = side.equals("left") ? 1.0F : -1.0F;
            add(model.bone(side + "wing2"), s * HUMERUS_SWEEP * flight);
            add(model.bone(side + "wing4"), s * FOREARM_SWEEP * flight);
            float hand = (HUMERUS_SWEEP + FOREARM_SWEEP) * flight;

            for (int i = 0; i < FINGERS.length; i++) {
                add(model.bone(side + FINGERS[i]), s * (SWEEP[i] - hand));
            }
        }
    }

    private static void add(ModelBone bone, float degrees) {
        if (bone != null) {
            bone.rotY = bone.rotY + (float)Math.toRadians((double)degrees);
        }
    }

    static float offset(ModelBone bone) {
        String n = bone.name;
        boolean left = n.startsWith("left");
        if (!left && !n.startsWith("right")) {
            return 0.0F;
        } else {
            float s = left ? 1.0F : -1.0F;
            String f = n.substring(left ? 4 : 5);
            float hand = HUMERUS_SWEEP + FOREARM_SWEEP;
            if (f.equals("wing2")) {
                return (float)Math.toRadians((double)(s * HUMERUS_SWEEP));
            } else if (f.equals("wing4")) {
                return (float)Math.toRadians((double)(s * FOREARM_SWEEP));
            } else {
                for (int i = 0; i < FINGERS.length; i++) {
                    if (FINGERS[i].equals(f)) {
                        return (float)Math.toRadians((double)(s * (SWEEP[i] - hand)));
                    }
                }

                return 0.0F;
            }
        }
    }
}
