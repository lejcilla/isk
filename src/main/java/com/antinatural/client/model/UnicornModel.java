package com.antinatural.client.model;

import com.antinatural.AntiNatural;
import com.antinatural.entity.Unicorn;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

public class UnicornModel extends GeoModel<Unicorn> {
    private static final ResourceLocation GEO = AntiNatural.id("geo/unicorn.geo.json");
    private static final ResourceLocation ANIM = AntiNatural.id("animations/unicorn.animation.json");
    private static final ResourceLocation[] SKINS = new ResourceLocation[Unicorn.SKINS.length];

    static {
        for (int i = 0; i < Unicorn.SKINS.length; i++) SKINS[i] = AntiNatural.id("textures/entity/unicorn/" + Unicorn.SKINS[i] + ".png");
    }

    @Override
    public ResourceLocation getModelResource(Unicorn unicorn) {
        return GEO;
    }

    @Override
    public ResourceLocation getTextureResource(Unicorn unicorn) {
        return SKINS[Math.max(0, Math.min(SKINS.length - 1, unicorn.getSkin()))];
    }

    @Override
    public ResourceLocation getAnimationResource(Unicorn unicorn) {
        return ANIM;
    }

    @Override
    public void setCustomAnimations(Unicorn unicorn, long instanceId, AnimationState<Unicorn> state) {
        super.setCustomAnimations(unicorn, instanceId, state);
        getBone("Horn").ifPresent(b -> b.setHidden(!unicorn.hasHorn()));
        getBone("reins").ifPresent(b -> b.setHidden(!unicorn.hasReins()));
    }

    @Override
    public void applyMolangQueries(Unicorn e, double animTime) {
        super.applyMolangQueries(e, animTime);
        // Bedrock pre_animation: v.tilt follows vertical speed while airborne
        float tilt = e.onGround() ? 0f : net.minecraft.util.Mth.clamp((float) (-(e.getY() - e.yo) * 300.0), -50f, 50f);
        software.bernie.geckolib.core.molang.MolangParser.INSTANCE.setValue("variable.tilt", () -> tilt);
        software.bernie.geckolib.core.molang.MolangParser.INSTANCE.setValue("variable.updown", () -> 0);
        software.bernie.geckolib.core.molang.MolangParser.INSTANCE.setValue("variable.uphill_pitch", () -> 0);
        software.bernie.geckolib.core.molang.MolangParser.INSTANCE.setValue("variable.head_x_rotation", () -> e.getXRot());
    }
}
