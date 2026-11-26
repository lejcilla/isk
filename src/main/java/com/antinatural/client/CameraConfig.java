package com.antinatural.client;

import net.minecraftforge.common.ForgeConfigSpec;

/** Client config (config/antinatural-client.toml): third-person camera distance while riding. */
public final class CameraConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue DRAGON;
    public static final ForgeConfigSpec.DoubleValue DIREWOLF;
    public static final ForgeConfigSpec.DoubleValue UNICORN;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.comment("Third-person camera distance (blocks) while riding. -1 = automatic, scaled to the mount's size.",
                "You can also change it in game: scroll the mouse wheel while riding in third person (F5).").push("camera");
        DRAGON = b.defineInRange("dragonDistance", -1.0, -1.0, 64.0);
        DIREWOLF = b.defineInRange("direwolfDistance", -1.0, -1.0, 64.0);
        UNICORN = b.defineInRange("unicornDistance", -1.0, -1.0, 64.0);
        b.pop();
        SPEC = b.build();
    }

    private CameraConfig() {}
}
