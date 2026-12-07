package com.bloodwyrm.caraxes.client.render;

import com.bloodwyrm.caraxes.client.anim.LegTuck;
import java.lang.reflect.Field;

public final class HangingLegs {
    public static final float[][] MELEYS = new float[][]{
        {32.0F, 6.0F, 0.0F},
        {20.0F, 0.0F, 0.0F},
        {-8.0F, 0.0F, 0.0F},
        {25.0F, 0.0F, 0.0F},
        {45.0F, 0.0F, 0.0F},
        {45.0F, 0.0F, 0.0F},
        {45.0F, 0.0F, 0.0F},
        {45.0F, 0.0F, 0.0F}
    };
    public static final float[][] SYRAX = new float[][]{
        {30.0F, 0.0F, 0.0F},
        {15.0F, 0.0F, 0.0F},
        {-10.0F, 0.0F, 0.0F},
        {30.0F, 0.0F, 0.0F},
        {40.0F, 0.0F, 0.0F},
        {40.0F, 0.0F, 0.0F},
        {40.0F, 0.0F, 0.0F},
        {40.0F, 0.0F, 0.0F}
    };
    public static final float[][] VHAGAR = new float[][]{
        {62.0F, 4.0F, 0.0F},
        {22.0F, 0.0F, 0.0F},
        {30.0F, 0.0F, 0.0F},
        {38.0F, 0.0F, 0.0F},
        {50.0F, 0.0F, 0.0F},
        {50.0F, 0.0F, 0.0F},
        {50.0F, 0.0F, 0.0F},
        {50.0F, 0.0F, 0.0F}
    };
    /** The Cannibal (shared Caraxes skeleton): legs hanging down under the belly, like Meleys' (the hip a little more upright). */
    public static final float[][] CANNIBAL = new float[][]{
        {18.0F, 6.0F, 0.0F},
        {20.0F, 0.0F, 0.0F},
        {-8.0F, 0.0F, 0.0F},
        {25.0F, 0.0F, 0.0F},
        {45.0F, 0.0F, 0.0F},
        {45.0F, 0.0F, 0.0F},
        {45.0F, 0.0F, 0.0F},
        {45.0F, 0.0F, 0.0F}
    };
    private static float[][] shared;
    private static float[][] saved;
    private static boolean unavailable;
    private static int depth;

    private HangingLegs() {
    }

    public static void begin(float[][] pose) {
        float[][] target = shared();
        if (target != null && pose != null && pose.length == target.length) {
            if (depth++ == 0) {
                for (int i = 0; i < target.length; i++) {
                    System.arraycopy(pose[i], 0, target[i], 0, 3);
                }
            }
        }
    }

    public static void end() {
        if (shared != null && depth > 0 && --depth == 0) {
            for (int i = 0; i < shared.length; i++) {
                System.arraycopy(saved[i], 0, shared[i], 0, 3);
            }
        }
    }

    private static float[][] shared() {
        if (shared == null && !unavailable) {
            try {
                Field f = LegTuck.class.getDeclaredField("POSE");
                f.setAccessible(true);
                float[][] pose = (float[][])f.get(null);
                if (pose == null) {
                    unavailable = true;
                    return null;
                }

                float[][] copy = new float[pose.length][];

                for (int i = 0; i < pose.length; i++) {
                    if (pose[i] == null || pose[i].length < 3) {
                        unavailable = true;
                        return null;
                    }

                    copy[i] = (float[])pose[i].clone();
                }

                saved = copy;
                shared = pose;
            } catch (RuntimeException | ReflectiveOperationException var4) {
                unavailable = true;
            }
        }

        return shared;
    }
}
