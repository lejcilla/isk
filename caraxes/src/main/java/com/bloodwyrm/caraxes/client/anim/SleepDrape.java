package com.bloodwyrm.caraxes.client.anim;

import com.bloodwyrm.caraxes.client.DragonProfile;
import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import com.bloodwyrm.caraxes.client.render.WingFold;

public final class SleepDrape {
    private static final String[] TAIL = new String[]{"Tail", "Tail2", "Tail3", "Tail4", "Tail5"};
    private static final String[] FINGERS = new String[]{"wing13", "wing5", "wing1", "wing10"};
    private static final float SWING = -16.0F;
    private static final float LOWER = -18.0F;
    private static final float SPREAD = 5.0F;
    private static float sleepW;

    private SleepDrape() {
    }

    public static float groundWeight(Object var0) {
        sleepW = var0 instanceof CaraxesAnimator.State var1 ? var1.sleepW : 0.0F;
        return WingFoldState.groundWeight(var0);
    }

    public static void apply(BedrockModel var0, float var1) {
        WingFold.apply(var0, var1);
        if (sleepW > 0.001F && var0.profile == DragonProfile.SYRAX) {
            drape(var0, smooth(sleepW));
        }
    }

    private static void drape(BedrockModel var0, float var1) {
        float var2 = 0.0F;

        for (String var6 : TAIL) {
            ModelBone var7 = var0.bone(var6);
            if (var7 != null) {
                var2 += var7.rotY;
            }
        }

        String var8 = var2 > 0.0F ? "right" : "left";
        float var9 = var8.equals("left") ? 1.0F : -1.0F;
        add(var0, var8 + "wing2", var1, 0.0F, var9 * -16.0F, var9 * -18.0F);

        for (int var10 = 0; var10 < FINGERS.length; var10++) {
            add(var0, var8 + FINGERS[var10], var1, 0.0F, var9 * 5.0F * (float)var10, 0.0F);
        }
    }

    private static void add(BedrockModel var0, String var1, float var2, float var3, float var4, float var5) {
        ModelBone var6 = var0.bone(var1);
        if (var6 != null) {
            float var7 = var2 * (float) Math.PI / 180.0F;
            var6.rotX += var3 * var7;
            var6.rotY += var4 * var7;
            var6.rotZ += var5 * var7;
        }
    }

    private static float smooth(float var0) {
        var0 = Math.max(0.0F, Math.min(1.0F, var0));
        return var0 * var0 * (3.0F - 2.0F * var0);
    }
}
