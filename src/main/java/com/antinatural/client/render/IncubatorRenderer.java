package com.antinatural.client.render;

import com.antinatural.AntiNatural;
import com.antinatural.entity.Incubator;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class IncubatorRenderer extends GeoEntityRenderer<Incubator> {
    private static final ResourceLocation GEO = AntiNatural.id("geo/incubator.geo.json");
    private static final ResourceLocation ANIM = AntiNatural.id("animations/incubator.animation.json");
    private static final ResourceLocation[] TEX = {
            AntiNatural.id("textures/entity/incubator/empty.png"),
            AntiNatural.id("textures/entity/incubator/scarlet_black.png")};

    public IncubatorRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new GeoModel<>() {
            @Override public ResourceLocation getModelResource(Incubator e) { return GEO; }
            @Override public ResourceLocation getTextureResource(Incubator e) { return TEX[Math.min(1, Math.max(0, e.getTextureVariant()))]; }
            @Override public ResourceLocation getAnimationResource(Incubator e) { return ANIM; }

            @Override
            public void setCustomAnimations(Incubator e, long instanceId, AnimationState<Incubator> state) {
                super.setCustomAnimations(e, instanceId, state);
                boolean egg = e.getState() != Incubator.EMPTY;
                getBone("Egg").ifPresent(b -> b.setHidden(!egg));
                getBone("Egg_Top").ifPresent(b -> b.setHidden(!egg));
            }
        });
        this.shadowRadius = 0.6f;
    }

    @Override
    public RenderType getRenderType(Incubator e, ResourceLocation texture, @Nullable MultiBufferSource buffers, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }

    @Override
    protected float getDeathMaxRotation(Incubator e) {
        return 0f;
    }
}
