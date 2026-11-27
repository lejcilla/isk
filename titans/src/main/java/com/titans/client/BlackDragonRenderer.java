package com.titans.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.titans.Titans;
import com.titans.entity.BlackDragon;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

public class BlackDragonRenderer extends GeoEntityRenderer<BlackDragon> {
    private static final ResourceLocation EYES = Titans.id("textures/entity/black_dragon_eyes.png");

    public BlackDragonRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new BlackDragonModel());
        this.shadowRadius = 2.5f;
        addRenderLayer(new EyesLayer(this));
    }

    @Override
    public void preRender(PoseStack poseStack, BlackDragon dragon, BakedGeoModel model, MultiBufferSource buffers, VertexConsumer buffer,
                          boolean isReRender, float partialTick, int light, int overlay, float r, float g, float b, float a) {
        super.preRender(poseStack, dragon, model, buffers, buffer, isReRender, partialTick, light, overlay, r, g, b, a);
        if (!isReRender) poseStack.scale(BlackDragon.MODEL_SCALE, BlackDragon.MODEL_SCALE, BlackDragon.MODEL_SCALE);
    }

    @Override
    public RenderType getRenderType(BlackDragon dragon, ResourceLocation texture, @Nullable MultiBufferSource buffers, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }

    @Override
    protected float getDeathMaxRotation(BlackDragon dragon) {
        return 0f;
    }

    /** The glowing Ice and Fire eyes, hidden while the dragon sleeps. */
    static class EyesLayer extends GeoRenderLayer<BlackDragon> {
        EyesLayer(GeoRenderer<BlackDragon> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, BlackDragon dragon, BakedGeoModel model, RenderType renderType, MultiBufferSource buffers,
                           VertexConsumer buffer, float partialTick, int light, int overlay) {
            if (dragon.isSleepingPose() || dragon.isInvisible()) return;
            RenderType eyes = RenderType.eyes(EYES);
            getRenderer().reRender(model, poseStack, buffers, dragon, eyes, buffers.getBuffer(eyes), partialTick,
                    0xF000F0, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
        }
    }
}
