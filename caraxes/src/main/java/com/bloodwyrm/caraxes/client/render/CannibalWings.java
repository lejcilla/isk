package com.bloodwyrm.caraxes.client.render;

/**
 * The Cannibal's wing outline, traced from the concept art of him flying (wings spread, seen from below): the last
 * part of every finger is bare and pokes out past the membrane as a spike, the membrane runs down along each finger
 * and then sweeps away from it into a deep U between two fingers, deepest a little past the middle, and the panel
 * between the last finger and the body has a wide, shallower arch. Unlike Vhagar's, the membrane has no tears or
 * holes.
 *
 * <p>Used through {@code DragonProfile.wingEdges}: {@link WingMembrane} then runs each finger panel's edge between
 * the points {@link #TIP_FREE} short of the finger tips, along these profiles. Each depth is the fraction of the
 * membrane cut away along its mesh column (see {@code WingMembrane.Wing.outline}), so a cut this deep never folds the
 * membrane over a finger.
 */
public final class CannibalWings {
    /** Fraction of each finger left bare at the tip (the art: about 13-17%). */
    public static final float TIP_FREE = 0.15F;
    /** depth (the fraction of the column cut away), position of the deepest point, steepness off the fingers (lower
     * = the edge leaves the finger more sharply); per panel: lead, rear1, rear2, inner. Measured on the art: the
     * deepest U, between the last two fingers, takes about 0.3 of the wing's radius; the inner arch about 0.27 of
     * the way from the edge to the arm. */
    private static final float[][] SPEC = new float[][]{
        {0.24F, 0.5F, 0.7F},
        {0.3F, 0.55F, 0.7F},
        {0.33F, 0.55F, 0.7F},
        {0.28F, 0.5F, 0.8F}
    };
    public static final float[][] OUTLINE = new float[][]{arch(SPEC[0]), arch(SPEC[1]), arch(SPEC[2]), arch(SPEC[3])};

    private CannibalWings() {
    }

    /** (t, d) pairs: 0 at both ends, deepest at 'peak', rising steeply off the ends. */
    private static float[] arch(float[] spec) {
        int n = 33;
        float[] out = new float[n * 2];
        for (int i = 0; i < n; i++) {
            float t = (float)i / (float)(n - 1);
            float u = t < spec[1] ? t / spec[1] : (1.0F - t) / (1.0F - spec[1]);
            float d = i == 0 || i == n - 1 ? 0.0F : spec[0] * (float)Math.pow(Math.sin(Math.PI * 0.5 * (double)u), (double)spec[2]);
            out[i * 2] = t;
            out[i * 2 + 1] = d;
        }
        return out;
    }
}
