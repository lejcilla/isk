package com.bloodwyrm.caraxes.client;

import com.mojang.blaze3d.platform.InputConstants.Type;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public final class CaraxesKeys {
   public static final KeyMapping FIRE = new KeyMapping("key.caraxes.fire", Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.caraxes");
   public static final KeyMapping DESCEND = new KeyMapping("key.caraxes.descend", Type.KEYSYM, GLFW.GLFW_KEY_Z, "key.categories.caraxes");
   public static final KeyMapping FREE_CAMERA = new KeyMapping("key.caraxes.free_camera", Type.KEYSYM, GLFW.GLFW_KEY_N, "key.categories.caraxes");

   private CaraxesKeys() {
   }
}
