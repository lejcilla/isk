package com.bloodwyrm.caraxes.client.render;

import com.bloodwyrm.caraxes.client.DragonProfile;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;

public class MeleysRenderer extends CaraxesRenderer {
    public MeleysRenderer(Context context) {
        super(context, DragonProfile.MELEYS);
    }

    @Override
    public void render(CaraxesEntity entity, float yaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        MeleysWings.begin();
        HangingLegs.begin(HangingLegs.MELEYS);

        try {
            super.render(entity, yaw, partialTicks, poseStack, buffers, packedLight);
        } finally {
            HangingLegs.end();
            MeleysWings.end();
        }
    }
}
