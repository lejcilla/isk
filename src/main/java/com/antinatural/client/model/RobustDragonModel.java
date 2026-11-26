package com.antinatural.client.model;

import com.antinatural.AntiNatural;
import com.antinatural.entity.DragonStage;
import com.antinatural.entity.RobustDragon;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.core.molang.MolangParser;
import software.bernie.geckolib.model.GeoModel;

import java.util.HashMap;
import java.util.Map;

public class RobustDragonModel extends GeoModel<RobustDragon> {
    private static final ResourceLocation GEO_BABY = AntiNatural.id("geo/robust_dragon_baby.geo.json");
    private static final ResourceLocation GEO_YOUNG = AntiNatural.id("geo/robust_dragon_young.geo.json");
    private static final ResourceLocation GEO_ADULT = AntiNatural.id("geo/robust_dragon_adult.geo.json");
    private static final ResourceLocation ANIM_BABY = AntiNatural.id("animations/robust_dragon_baby.animation.json");
    private static final ResourceLocation ANIM_YOUNG = AntiNatural.id("animations/robust_dragon_young.animation.json");
    private static final ResourceLocation ANIM_ADULT = AntiNatural.id("animations/robust_dragon_adult.animation.json");
    private static final Map<String, ResourceLocation> TEXTURES = new HashMap<>();

    @Override
    public ResourceLocation getModelResource(RobustDragon dragon) {
        return switch (dragon.getStage().geo) {
            case BABY -> GEO_BABY;
            case YOUNG -> GEO_YOUNG;
            case ADULT -> GEO_ADULT;
        };
    }

    @Override
    public ResourceLocation getTextureResource(RobustDragon dragon) {
        DragonStage.Geo geo = dragon.getStage().geo;
        String stage = switch (geo) {
            case BABY -> "baby";
            case YOUNG -> dragon.isSaddled() ? "young_saddled" : "young";
            case ADULT -> dragon.isSaddled() ? "adult_saddled" : "adult";
        };
        String key = stage + "_" + dragon.getVariantName();
        return TEXTURES.computeIfAbsent(key, k -> AntiNatural.id("textures/entity/robust_dragon/" + k + ".png"));
    }

    @Override
    public ResourceLocation getAnimationResource(RobustDragon dragon) {
        return switch (dragon.getStage().geo) {
            case BABY -> ANIM_BABY;
            case YOUNG -> ANIM_YOUNG;
            case ADULT -> ANIM_ADULT;
        };
    }

    @Override
    public void applyMolangQueries(RobustDragon dragon, double animTime) {
        super.applyMolangQueries(dragon, animTime);
        MolangParser parser = MolangParser.INSTANCE;
        parser.setValue("variable.tilt", () -> dragon.tilt);
        parser.setValue("variable.updown", () -> dragon.updown);
        parser.setValue("variable.uphill_pitch", () -> 0);
        parser.setValue("variable.head_x_rotation", () -> -dragon.updown * 2f);
    }
}
