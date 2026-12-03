package com.bloodwyrm.caraxes.client.render;

import com.bloodwyrm.caraxes.client.DragonProfile;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;

public class VhagarRenderer extends CaraxesRenderer {
    public VhagarRenderer(Context context) {
        super(context, DragonProfile.VHAGAR);
    }

    @Override
    public void render(CaraxesEntity entity, float yaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        VhagarWings.begin();
        HangingLegs.begin(HangingLegs.VHAGAR);

        try {
            super.render(entity, yaw, partialTicks, poseStack, buffers, packedLight);
        } finally {
            HangingLegs.end();
            VhagarWings.end();
        }
    }
}
