package com.antinatural.client.render;

import com.antinatural.client.model.RobustDragonModel;
import com.antinatural.entity.RobustDragon;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class RobustDragonRenderer extends GeoEntityRenderer<RobustDragon> {
    public RobustDragonRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new RobustDragonModel());
        this.shadowRadius = 0.8f;
    }

    @Override
    public void render(RobustDragon dragon, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        this.shadowRadius = Math.max(0.3f, dragon.getBbWidth() * 0.6f);
        super.render(dragon, yaw, partialTick, poseStack, buffers, light);
    }

    @Override
    public void preRender(PoseStack poseStack, RobustDragon dragon, BakedGeoModel model, MultiBufferSource buffers, VertexConsumer buffer,
                          boolean isReRender, float partialTick, int light, int overlay, float r, float g, float b, float a) {
        super.preRender(poseStack, dragon, model, buffers, buffer, isReRender, partialTick, light, overlay, r, g, b, a);
        if (!isReRender) {
            float s = dragon.getModelScale();
            poseStack.scale(s, s, s);
        }
    }

    @Override
    protected void applyRotations(RobustDragon dragon, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick) {
        super.applyRotations(dragon, poseStack, ageInTicks, rotationYaw, partialTick);
        // the Bedrock model is centred on its tail; shift it so the body sits over the hitbox
        poseStack.translate(0, 0, dragon.getStage().geo.modelOffset / 16f);
    }

    @Override
    public RenderType getRenderType(RobustDragon dragon, ResourceLocation texture, @Nullable MultiBufferSource buffers, float partialTick) {
        return RenderType.entityCutoutNoCull(texture);
    }

    @Override
    protected float getDeathMaxRotation(RobustDragon dragon) {
        return 0f;
    }
}
