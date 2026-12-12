package com.bloodwyrm.caraxes.client.render;

/**
 * Sunfyre's wing outline, after the art of him flying with the sun behind him: a rounded U between every two
 * fingers, deepest a little past the middle, the last bit of each finger bare as a golden claw, and a wide, gentle
 * arch on the inner panel from the last finger to the hip. No tears or holes.
 *
 * <p>Used through {@code DragonProfile.wingEdges} (see {@link CannibalWings} for how the profiles are read).
 */
public final class SunfyreWings {
    /** Fraction of each finger left bare at the tip. */
    public static final float TIP_FREE = 0.1F;
    /** depth, position of the deepest point, steepness off the fingers; per panel: lead, rear1, rear2, inner. */
    private static final float[][] SPEC = new float[][]{
        {0.2F, 0.5F, 0.68F},
        {0.26F, 0.55F, 0.68F},
        {0.28F, 0.55F, 0.68F},
        {0.22F, 0.46F, 0.8F}
    };
    public static final float[][] OUTLINE = new float[][]{arch(SPEC[0]), arch(SPEC[1]), arch(SPEC[2]), arch(SPEC[3])};

    private SunfyreWings() {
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
