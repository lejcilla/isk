package com.bloodwyrm.caraxes;

import com.bloodwyrm.caraxes.extra.ExtraDragons;
import com.bloodwyrm.caraxes.titans.MeleysDragon;
import net.minecraft.world.entity.Entity;

public final class DragonSizes {
    private DragonSizes() {
    }

    public static float mult(String var0) {
        if (var0 == null) {
            return 1.0F;
        } else {
            switch (var0) {
                case "caraxes":
                    return 1.2F;
                case "syrax":
                    return 1.35F;
                case "drogon":
                    return 1.35F;
                case "rhaegal":
                    return 1.25F;
                case "viserion":
                    return 1.25F;
                case "dreamfyre":
                    return 1.7F;
                case "meleys":
                    return 1.6F;
                case "vhagar":
                    return 1.424F;
                default:
                    return 1.0F;
            }
        }
    }

    public static float hitbox(String var0) {
        if (var0 == null) {
            return 1.0F;
        } else {
            switch (var0) {
                case "caraxes":
                    return 1.2F;
                case "drogon":
                    return 1.07F;
                case "dreamfyre":
                    return 1.35F;
                case "meleys":
                    return 1.34F;
                default:
                    return 1.0F;
            }
        }
    }

    public static float hitboxWidth(String var0) {
        return 3.5F * hitbox(var0);
    }

    public static float hitboxHeight(String var0) {
        return 3.9F * hitbox(var0);
    }

    public static double seat(String var0) {
        if (var0 == null) {
            return 1.0;
        } else {
            switch (var0) {
                case "caraxes":
                    return 1.21;
                case "syrax":
                    return 0.89;
                case "drogon":
                    return 1.07;
                case "rhaegal":
                    return 0.99;
                case "viserion":
                    return 0.99;
                case "dreamfyre":
                    return 1.36;
                case "meleys":
                    return 1.28;
                default:
                    return 1.0;
            }
        }
    }

    public static double mouthForward(String var0) {
        if (var0 == null) {
            return 1.0;
        } else {
            switch (var0) {
                case "caraxes":
                    return 1.2;
                case "syrax":
                    return 0.55;
                case "drogon":
                    return 0.83;
                case "rhaegal":
                    return 0.77;
                case "viserion":
                    return 0.77;
                case "dreamfyre":
                    return 1.04;
                case "meleys":
                    return 1.16;
                default:
                    return 1.0;
            }
        }
    }

    public static double mouthUp(String var0) {
        if (var0 == null) {
            return 1.0;
        } else {
            switch (var0) {
                case "caraxes":
                    return 1.2;
                case "syrax":
                    return 0.87;
                case "drogon":
                    return 1.06;
                case "rhaegal":
                    return 0.98;
                case "viserion":
                    return 0.98;
                case "dreamfyre":
                    return 1.33;
                case "meleys":
                    return 1.24;
                default:
                    return 1.0;
            }
        }
    }

    public static String nameOf(Object var0) {
        if (var0 == null) {
            return "caraxes";
        } else if (var0 == ExtraDragons.SYRAX) {
            return "syrax";
        } else if (var0 == ExtraDragons.DROGON) {
            return "drogon";
        } else if (var0 == ExtraDragons.RHAEGAL) {
            return "rhaegal";
        } else if (var0 == ExtraDragons.VISERION) {
            return "viserion";
        } else if (var0 == ExtraDragons.DREAMFYRE) {
            return "dreamfyre";
        } else {
            return var0 == MeleysDragon.MELEYS ? "meleys" : "caraxes";
        }
    }

    public static String nameOf(Entity var0) {
        return var0 == null ? "caraxes" : nameOf(var0.getType());
    }

    public static double seat(Entity var0) {
        return seat(nameOf(var0));
    }

    public static double mouthForward(Entity var0) {
        return mouthForward(nameOf(var0));
    }

    public static double mouthUp(Entity var0) {
        return mouthUp(nameOf(var0));
    }
}
