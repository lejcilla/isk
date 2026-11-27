package com.titans.client;

import net.minecraftforge.common.ForgeConfigSpec;

/** Client config (config/titans-client.toml): third-person camera distance while riding the dragon. */
public final class CameraConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue DRAGON;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.comment("Third-person camera distance (blocks) while riding the black dragon. -1 = automatic.",
                "You can also change it in game: scroll the mouse wheel while riding in third person (F5).").push("camera");
        DRAGON = b.defineInRange("dragonDistance", -1.0, -1.0, 64.0);
        b.pop();
        SPEC = b.build();
    }

    private CameraConfig() {}
}
