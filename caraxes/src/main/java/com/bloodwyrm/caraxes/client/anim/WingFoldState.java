package com.bloodwyrm.caraxes.client.anim;

import java.util.Map;
import java.util.WeakHashMap;

public final class WingFoldState {
    static final double FOLD_DELAY = 0.45;
    static final double FOLD_TIME = 1.3;
    static final double OPEN_TIME = 0.4;
    static final float SLEEP_RELAX = 0.5F;
    private static final Map<Object, double[]> TRACK = new WeakHashMap<>();

    private WingFoldState() {
    }

    public static float groundWeight(Object animationState) {
        if (animationState instanceof CaraxesAnimator.State s && s.initialized) {
            double now = s.lastTime;
            double[] t = TRACK.get(s);
            if (t == null) {
                t = new double[]{s.airborne ? 0.0 : 1.0, now, s.airborne ? Double.NaN : now - 10.0};
                TRACK.put(s, t);
            }

            double dt = Math.max(0.0, Math.min(0.25, now - t[1]));
            t[1] = now;
            if (!s.airborne && !s.takeoffPrep) {
                if (Double.isNaN(t[2])) {
                    t[2] = now;
                }

                double delay = s.landing.active() ? 1.9 : 0.45;
                if (now - t[2] > delay) {
                    t[0] = Math.min(1.0, t[0] + dt / 1.3);
                }
            } else {
                t[2] = Double.NaN;
                t[0] = Math.max(0.0, t[0] - dt / 0.4);
            }

            float x = (float)t[0];
            return x * x * (3.0F - 2.0F * x) * (1.0F - 0.5F * s.sleepW);
        }

        return 1.0F;
    }
}
