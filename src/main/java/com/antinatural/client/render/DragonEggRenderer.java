package com.antinatural.client.render;

import com.antinatural.AntiNatural;
import com.antinatural.entity.DragonEgg;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class DragonEggRenderer extends GeoEntityRenderer<DragonEgg> {
    private static final ResourceLocation GEO = AntiNatural.id("geo/dragon_egg.geo.json");
    private static final ResourceLocation TEX = AntiNatural.id("textures/entity/robust_dragon_egg/scarlet_black.png");
    private static final ResourceLocation ANIM = AntiNatural.id("animations/dragon_egg.animation.json");

    public DragonEggRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new GeoModel<>() {
            @Override public ResourceLocation getModelResource(DragonEgg egg) { return GEO; }
            @Override public ResourceLocation getTextureResource(DragonEgg egg) { return TEX; }
            @Override public ResourceLocation getAnimationResource(DragonEgg egg) { return ANIM; }
        });
        this.shadowRadius = 0.35f;
    }

    @Override
    public RenderType getRenderType(DragonEgg egg, ResourceLocation texture, @Nullable MultiBufferSource buffers, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }

    @Override
    protected float getDeathMaxRotation(DragonEgg egg) {
        return 0f;
    }
}
