package com.antinatural.client.model;

import com.antinatural.AntiNatural;
import com.antinatural.entity.Direwolf;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

public class DirewolfModel extends GeoModel<Direwolf> {
    private static final ResourceLocation GEO_ADULT = AntiNatural.id("geo/adult_direwolf.geo.json");
    private static final ResourceLocation GEO_BABY = AntiNatural.id("geo/baby_direwolf.geo.json");
    private static final ResourceLocation ANIM_ADULT = AntiNatural.id("animations/adult_direwolf.animation.json");
    private static final ResourceLocation ANIM_BABY = AntiNatural.id("animations/baby_direwolf.animation.json");
    private static final ResourceLocation[] ADULT_TEX = new ResourceLocation[Direwolf.VARIANTS.length];
    private static final ResourceLocation[] BABY_TEX = new ResourceLocation[Direwolf.VARIANTS.length];

    static {
        for (int i = 0; i < Direwolf.VARIANTS.length; i++) {
            ADULT_TEX[i] = AntiNatural.id("textures/entity/direwolf/adult/adult_" + Direwolf.VARIANTS[i] + ".png");
            BABY_TEX[i] = AntiNatural.id("textures/entity/direwolf/baby/baby_" + Direwolf.VARIANTS[i] + ".png");
        }
    }

    @Override
    public ResourceLocation getModelResource(Direwolf wolf) {
        return wolf.isBaby() ? GEO_BABY : GEO_ADULT;
    }

    @Override
    public ResourceLocation getTextureResource(Direwolf wolf) {
        return (wolf.isBaby() ? BABY_TEX : ADULT_TEX)[wolf.getVariant()];
    }

    @Override
    public ResourceLocation getAnimationResource(Direwolf wolf) {
        return wolf.isBaby() ? ANIM_BABY : ANIM_ADULT;
    }

    @Override
    public void setCustomAnimations(Direwolf wolf, long instanceId, AnimationState<Direwolf> state) {
        super.setCustomAnimations(wolf, instanceId, state);
        if (!wolf.isBaby()) {
            boolean saddle = wolf.isTame();
            getBone("Saddle").ifPresent(b -> b.setHidden(!saddle));
            getBone("Saddleback").ifPresent(b -> b.setHidden(!saddle));
        }
    }

    @Override
    public void applyMolangQueries(Direwolf e, double animTime) {
        super.applyMolangQueries(e, animTime);
        // Bedrock pre_animation: v.tilt follows vertical speed while airborne
        float tilt = e.onGround() ? 0f : net.minecraft.util.Mth.clamp((float) (-(e.getY() - e.yo) * 300.0), -50f, 50f);
        software.bernie.geckolib.core.molang.MolangParser.INSTANCE.setValue("variable.tilt", () -> tilt);
        software.bernie.geckolib.core.molang.MolangParser.INSTANCE.setValue("variable.updown", () -> 0);
        software.bernie.geckolib.core.molang.MolangParser.INSTANCE.setValue("variable.uphill_pitch", () -> 0);
        software.bernie.geckolib.core.molang.MolangParser.INSTANCE.setValue("variable.head_x_rotation", () -> e.getXRot());
    }
}
