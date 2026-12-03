package com.bloodwyrm.caraxes.client;

import com.bloodwyrm.caraxes.CaraxesMod;
import com.bloodwyrm.caraxes.client.anim.BedrockAnimation;
import com.bloodwyrm.caraxes.client.anim.CaraxesAnimator;
import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.BedrockModelLoader;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

public final class CaraxesAssets implements ResourceManagerReloadListener {
    public static final ResourceLocation ANIMATIONS = new ResourceLocation("caraxes", "animations/caraxes_original.animation.json");
    private static volatile Map<DragonProfile, BedrockModel> models = Map.of();
    private static volatile CaraxesAnimator animator;

    public static BedrockModel model() {
        return model(DragonProfile.CARAXES);
    }

    public static BedrockModel model(DragonProfile profile) {
        return models.get(profile);
    }

    public static CaraxesAnimator animator() {
        return animator;
    }

    public void onResourceManagerReload(ResourceManager manager) {
        try {
            Map<String, BedrockAnimation> anims = BedrockAnimation.parseFile(readJson(manager, ANIMATIONS));
            animator = new CaraxesAnimator(anims);
            CaraxesMod.LOGGER.info("Loaded {} Caraxes animations", anims.size());
        } catch (Exception var7) {
            CaraxesMod.LOGGER.error("Failed to load the Caraxes animations", var7);
        }

        Map<DragonProfile, BedrockModel> loaded = new IdentityHashMap<>();

        for (DragonProfile profile : DragonProfile.ALL) {
            try {
                BedrockModel m = BedrockModelLoader.load(readJson(manager, profile.geometry), (double)profile.geometryScale);
                m.profile = profile;
                loaded.put(profile, m);
                CaraxesMod.LOGGER
                    .info("Loaded {} geometry '{}' ({} bones, {} cubes)", new Object[]{profile.name, m.identifier, m.allBones.size(), m.cubeCount()});
            } catch (Exception var6) {
                CaraxesMod.LOGGER.error("Failed to load the {} model", profile.name, var6);
            }
        }

        models = loaded;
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
