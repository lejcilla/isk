package com.bloodwyrm.caraxes.client;

import com.bloodwyrm.caraxes.CaraxesMod;
import com.bloodwyrm.caraxes.client.anim.BedrockAnimation;
import com.bloodwyrm.caraxes.client.anim.CaraxesAnimator;
import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.BedrockModelLoader;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

public final class CaraxesAssets implements ResourceManagerReloadListener {
   public static final ResourceLocation GEOMETRY = new ResourceLocation("caraxes", "geo/caraxes_original.geo.json");
   public static final ResourceLocation ANIMATIONS = new ResourceLocation("caraxes", "animations/caraxes_original.animation.json");
   private static volatile BedrockModel model;
   private static volatile CaraxesAnimator animator;

   public static BedrockModel model() {
      return model;
   }

   public static CaraxesAnimator animator() {
      return animator;
   }

   public void onResourceManagerReload(ResourceManager manager) {
      try {
         JsonObject geo = readJson(manager, GEOMETRY);
         BedrockModel m = BedrockModelLoader.load(geo);
         Map<String, BedrockAnimation> anims = BedrockAnimation.parseFile(readJson(manager, ANIMATIONS));
         model = m;
         animator = new CaraxesAnimator(anims);
         CaraxesMod.LOGGER
            .info(
               "Loaded Caraxes geometry '{}' ({} bones, {} cubes, texture {}x{}) and {} animations",
               new Object[]{m.identifier, m.allBones.size(), m.cubeCount(), m.textureWidth, m.textureHeight, anims.size()}
            );
      } catch (Exception var51) {
         CaraxesMod.LOGGER.error("Failed to load Caraxes model/animations", var51);
      }
   }

   private static JsonObject readJson(ResourceManager manager, ResourceLocation id) throws Exception {
      Optional<Resource> res = manager.getResource(id);
      if (res.isEmpty()) {
         throw new IllegalStateException("Missing resource " + id);
      } else {
         JsonObject var4;
         try (Reader reader = res.get().openAsReader()) {
            var4 = JsonParser.parseReader(reader).getAsJsonObject();
         }

         return var4;
      }
   }
}
