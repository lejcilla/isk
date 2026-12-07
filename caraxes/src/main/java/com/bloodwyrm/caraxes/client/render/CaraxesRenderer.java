package com.bloodwyrm.caraxes.client.render;

import com.bloodwyrm.caraxes.client.CaraxesAssets;
import com.bloodwyrm.caraxes.client.DragonProfile;
import com.bloodwyrm.caraxes.client.anim.CaraxesAnimator;
import com.bloodwyrm.caraxes.client.anim.LegTuck;
import com.bloodwyrm.caraxes.client.anim.SleepDrape;
import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class CaraxesRenderer extends EntityRenderer<CaraxesEntity> {
    public static final float MODEL_SCALE = 2.0F;
    private final DragonProfile profile;

    public CaraxesRenderer(Context context) {
        this(context, DragonProfile.CARAXES);
    }

    public CaraxesRenderer(Context context, DragonProfile profile) {
        super(context);
        this.profile = profile;
        this.shadowRadius = profile.shadowRadius;
    }

    public void render(CaraxesEntity entity, float entityYaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight) {
        if (this.profile.hangLegs == null) {
            this.renderModel(entity, entityYaw, partialTick, pose, buffers, packedLight);
            return;
        }

        HangingLegs.begin(this.profile.hangLegs);

        try {
            this.renderModel(entity, entityYaw, partialTick, pose, buffers, packedLight);
        } finally {
            HangingLegs.end();
        }
    }

    private void renderModel(CaraxesEntity entity, float entityYaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight) {
        BedrockModel model = CaraxesAssets.model(this.profile);
        if (model != null && CaraxesAssets.animator() != null) {
            CaraxesAssets.animator().animate(entity, model, partialTick);

            for (String name : CaraxesAnimator.HIDDEN_BONES) {
                ModelBone bone = model.bone(name);
                if (bone != null) {
                    bone.setHiddenRecursive(true);
                }
            }

            WingMembrane.hideLegacyPanels(model);
            float folded = SleepDrape.groundWeight(entity.clientAnimationState);
            WingShape.apply(model, 1.0F - folded);
            SleepDrape.apply(model, folded);
            GroundFooting.apply(entity, model, partialTick);
            TailGround.apply(entity, model, partialTick);
            LegTuck.apply(entity, model);
            SeatLocator.update(entity, model, partialTick);
            pose.pushPose();
            float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
            pose.mulPose(Axis.YP.rotationDegrees(180.0F - bodyYaw));
            float pitch = entity.getFlightPitch(partialTick);
            float roll = entity.getFlightRoll(partialTick);
            if (pitch != 0.0F || roll != 0.0F) {
                float pivotUp = 4.5F;
                float pivotForward = 0.5F;
                pose.translate(0.0F, pivotUp, -pivotForward);
                pose.mulPose(Axis.XP.rotationDegrees(-pitch));
                pose.mulPose(Axis.ZP.rotationDegrees(-roll));
                pose.translate(0.0F, -pivotUp, pivotForward);
            }

            if (entity.deathTime > 0) {
                float f = Mth.sqrt(((float)entity.deathTime + partialTick - 1.0F) / 20.0F * 1.6F);
                pose.mulPose(Axis.ZP.rotationDegrees(Math.min(f, 1.0F) * 90.0F));
            }

            pose.translate(0.0F, 0.01F, 0.0F);
            pose.scale(2.0F, 2.0F, 2.0F);
            VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(this.getTextureLocation(entity)));
            int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);
            BedrockModelRenderer.render(model, pose, consumer, packedLight, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
            if (this.profile.glowTexture != null) {
                // emissive pass (additive, full-bright): only the bones that carry glowing texels
                VertexConsumer glow = buffers.getBuffer(RenderType.eyes(this.profile.glowTexture));
                BedrockModelRenderer.render(model, pose, glow, 15728880, overlay, 1.0F, 1.0F, 1.0F, 1.0F, this.profile.glowBones);
            }
            MouthLocator.update(entity, model, partialTick);
            WingMembrane.render(
                model, pose, buffers, packedLight, overlay, (float)entity.tickCount + partialTick, entity.isFlying() || entity.isPreparingTakeoff()
            );
            pose.popPose();
            super.render(entity, entityYaw, partialTick, pose, buffers, packedLight);
        }
    }

    public ResourceLocation getTextureLocation(CaraxesEntity entity) {
        return this.profile.texture;
    }
}
