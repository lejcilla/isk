package com.bloodwyrm.caraxes.client.render;

import com.bloodwyrm.caraxes.client.DragonProfile;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;

public class SyraxRenderer extends CaraxesRenderer {
    public SyraxRenderer(Context context) {
        super(context, DragonProfile.SYRAX);
    }

    @Override
    public void render(CaraxesEntity entity, float yaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        HangingLegs.begin(HangingLegs.SYRAX);

        try {
            super.render(entity, yaw, partialTicks, poseStack, buffers, packedLight);
        } finally {
            HangingLegs.end();
        }
    }
}
