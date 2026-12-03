package com.bloodwyrm.caraxes.client.render;

/**
 * Vhagar's old, torn wings, traced from the concept art: deep scalloped trailing edges between the finger tips, the
 * finger claws poking out past the membrane, and torn bites out of the edges. Finer tears and holes are cut into the
 * membrane texture's alpha. The membrane also billows and flutters more than the other dragons' wings.
 *
 * <p>Swaps the shared {@link WingOutline} profiles (41 (t, d) pairs each) and membrane constants for the duration of
 * one render call, like {@link MeleysWings}.
 */
public final class VhagarWings {
    /** depth, peak position, finger-tip steepness, then tear bites as (t, extra depth, width) */
    private static final float[][] SPEC = new float[][]{
        {0.235F, 0.42F, 0.55F, 0.625F, 0.075F, 0.05F, 0.19F, 0.03F, 0.045F},
        {0.205F, 0.5F, 0.6F, 0.3125F, 0.085F, 0.05F, 0.75F, 0.055F, 0.05F},
        {0.225F, 0.55F, 0.6F, 0.5F, 0.095F, 0.06F, 0.875F, 0.04F, 0.04F},
        {0.13F, 0.62F, 0.8F, 0.375F, 0.06F, 0.06F, 0.8F, 0.035F, 0.05F}
    };
    static final float[] LEAD = profile(SPEC[0]);
    static final float[] REAR1 = profile(SPEC[1]);
    static final float[] REAR2 = profile(SPEC[2]);
    static final float[] INNER = profile(SPEC[3]);
    private static final float[][] TARGETS = new float[][]{WingOutline.LEAD, WingOutline.REAR1, WingOutline.REAR2, WingOutline.INNER};
    private static final float[][] MINE = new float[][]{LEAD, REAR1, REAR2, INNER};
    private static final float[][] SAVED = new float[4][];
    private static final float CAMBER = 0.06F;
    private static final float FLUTTER = 0.045F;
    private static float savedCamber;
    private static float savedFlutter;
    private static int depth;

    private VhagarWings() {
    }

    private static float[] profile(float[] spec) {
        int n = WingOutline.LEAD.length / 2;
        float[] out = new float[n * 2];
        float depthMax = spec[0];
        float peak = spec[1];
        float steep = spec[2];
        for (int i = 0; i < n; i++) {
            float t = (float)i / (float)(n - 1);
            // skewed arch: 0 at both finger tips, deepest at 'peak', rising steeply off the tips
            float u = t < peak ? t / peak : (1.0F - t) / (1.0F - peak);
            float d = depthMax * (float)Math.pow(Math.sin(Math.PI * 0.5 * (double)u), (double)steep);
            for (int k = 3; k + 2 < spec.length; k += 3) {
                float x = (t - spec[k]) / spec[k + 2];
                if (Math.abs(x) < 1.0F) {
                    d += spec[k + 1] * (1.0F - Math.abs(x));
                }
            }
            if (i == 0 || i == n - 1) {
                d = 0.0F;
            }
            out[i * 2] = t;
            out[i * 2 + 1] = d;
        }
        return out;
    }

    public static void begin() {
        if (depth++ == 0) {
            for (int i = 0; i < 4; i++) {
                System.arraycopy(MINE[i], 0, TARGETS[i], 0, MINE[i].length);
            }
            savedCamber = WingMembrane.CAMBER;
            savedFlutter = WingMembrane.FLUTTER;
            WingMembrane.CAMBER = CAMBER;
            WingMembrane.FLUTTER = FLUTTER;
        }
    }

    public static void end() {
        if (depth > 0 && --depth == 0) {
            for (int i = 0; i < 4; i++) {
                System.arraycopy(SAVED[i], 0, TARGETS[i], 0, SAVED[i].length);
            }
            WingMembrane.CAMBER = savedCamber;
            WingMembrane.FLUTTER = savedFlutter;
        }
    }

    static {
        for (int i = 0; i < 4; i++) {
            SAVED[i] = (float[])TARGETS[i].clone();
        }
    }
}
