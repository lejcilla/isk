package com.titans.client;

import com.titans.Titans;
import com.titans.entity.BlackDragon;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.core.molang.MolangParser;
import software.bernie.geckolib.model.GeoModel;

public class BlackDragonModel extends GeoModel<BlackDragon> {
    private static final ResourceLocation GEO = Titans.id("geo/black_dragon.geo.json");
    private static final ResourceLocation ANIM = Titans.id("animations/black_dragon.animation.json");
    private static final ResourceLocation TEXTURE = Titans.id("textures/entity/black_dragon.png");
    private static final ResourceLocation TEXTURE_SLEEPING = Titans.id("textures/entity/black_dragon_sleeping.png");

    @Override
    public ResourceLocation getModelResource(BlackDragon dragon) {
        return GEO;
    }

    @Override
    public ResourceLocation getTextureResource(BlackDragon dragon) {
        return dragon.isSleepingPose() ? TEXTURE_SLEEPING : TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(BlackDragon dragon) {
        return ANIM;
    }

    @Override
    public void applyMolangQueries(BlackDragon dragon, double animTime) {
        super.applyMolangQueries(dragon, animTime);
        MolangParser parser = MolangParser.INSTANCE;
        parser.setValue("variable.tilt", () -> dragon.tilt);
        parser.setValue("variable.updown", () -> dragon.updown);
        parser.setValue("variable.uphill_pitch", () -> 0);
        parser.setValue("variable.head_x_rotation", () -> -dragon.updown * 2f);
    }
}
