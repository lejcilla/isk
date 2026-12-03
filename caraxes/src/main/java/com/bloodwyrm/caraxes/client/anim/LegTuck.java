package com.bloodwyrm.caraxes.client.anim;

import com.bloodwyrm.caraxes.client.DragonProfile;
import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;

public final class LegTuck {
    private static final String[] SEGMENTS = new String[]{"", "2", "3", "4", "5", "6", "7", "8"};
    private static final float[][] POSE = new float[][]{
        {68.0F, 6.0F, 0.0F},
        {30.0F, 0.0F, 0.0F},
        {40.0F, 0.0F, 0.0F},
        {30.0F, 0.0F, 0.0F},
        {55.0F, 0.0F, 0.0F},
        {55.0F, 0.0F, 0.0F},
        {55.0F, 0.0F, 0.0F},
        {55.0F, 0.0F, 0.0F}
    };
    private static final String[][] BONES = new String[2][SEGMENTS.length];

    private LegTuck() {
    }

    public static void apply(CaraxesEntity var0, BedrockModel var1) {
        if (var0 != null && var0.clientAnimationState instanceof CaraxesAnimator.State var4) {
            apply(var4, var1);
        }
    }

    public static void apply(CaraxesAnimator.State var4, BedrockModel var1) {
        if (var4 != null && var1 != null) {
            DragonProfile var2 = var1.profile;
            if (var2 != null && var2.tuckLegsInFlight) {
                {
                    float var5 = clamp01(var4.layerWeight("air"));
                    LandingRig.State var6 = var4.landing;
                    if (var6 != null) {
                        var5 *= 1.0F - clamp01(var6.approach);
                    }

                    if (!(var5 <= 0.001F)) {
                        var5 = var5 * var5 * (3.0F - 2.0F * var5);

                        for (int var7 = 0; var7 < 2; var7++) {
                            float var8 = var7 == 0 ? 1.0F : -1.0F;

                            for (int var9 = 0; var9 < SEGMENTS.length; var9++) {
                                ModelBone var10 = var1.bone(BONES[var7][var9]);
                                if (var10 != null) {
                                    float[] var11 = POSE[var9];
                                    float var12 = var10.restRotX - (float)Math.toRadians((double)var11[0]);
                                    float var13 = var10.restRotY - (float)Math.toRadians((double)(-var8 * var11[1]));
                                    float var14 = var10.restRotZ + (float)Math.toRadians((double)(var8 * var11[2]));
                                    var10.rotX = var10.rotX + (var12 - var10.rotX) * var5;
                                    var10.rotY = var10.rotY + (var13 - var10.rotY) * var5;
                                    var10.rotZ = var10.rotZ + (var14 - var10.rotZ) * var5;
                                }
                            }
                        }

                        ModelBone var16 = var1.bone("Tail");
                        ModelBone var17 = var1.bone("Tail2");
                        damp(var16, 1.0F - 0.7F * var5);
                        damp(var17, 1.0F - 0.4F * var5);
                        if (var16 != null) {
                            float var18 = var16.rotX - var16.restRotX;
                            float var19 = var16.rotY - var16.restRotY;
                            if (var17 != null) {
                                var18 += 0.5F * (var17.rotX - var17.restRotX);
                                var19 += 0.5F * (var17.rotY - var17.restRotY);
                            }

                            for (int var20 = 0; var20 < 2; var20++) {
                                ModelBone var21 = var1.bone(BONES[var20][0]);
                                if (var21 != null) {
                                    var21.rotX += var18 * var5;
                                    var21.rotY += var19 * var5;
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static void damp(ModelBone var0, float var1) {
        if (var0 != null) {
            var0.rotX = var0.restRotX + (var0.rotX - var0.restRotX) * var1;
            var0.rotY = var0.restRotY + (var0.rotY - var0.restRotY) * var1;
            var0.rotZ = var0.restRotZ + (var0.rotZ - var0.restRotZ) * var1;
        }
    }

    private static float clamp01(float var0) {
        return var0 < 0.0F ? 0.0F : (var0 > 1.0F ? 1.0F : var0);
    }

    static {
        for (int var0 = 0; var0 < SEGMENTS.length; var0++) {
            BONES[0][var0] = "Legright" + SEGMENTS[var0];
            BONES[1][var0] = "Legleft" + SEGMENTS[var0];
        }
    }
}
