package com.bloodwyrm.caraxes.client;

import com.mojang.blaze3d.platform.InputConstants.Type;
import net.minecraft.client.KeyMapping;

public final class CaraxesKeys {
    public static final KeyMapping FIRE = new KeyMapping("key.caraxes.fire", Type.KEYSYM, 82, "key.categories.caraxes");
    public static final KeyMapping DESCEND = new KeyMapping("key.caraxes.descend", Type.KEYSYM, 90, "key.categories.caraxes");
    public static final KeyMapping FREE_CAMERA = new KeyMapping("key.caraxes.free_camera", Type.KEYSYM, 78, "key.categories.caraxes");

    private CaraxesKeys() {
    }
}
