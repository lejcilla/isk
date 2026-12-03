package com.bloodwyrm.caraxes.client;

import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent.Post;
import net.minecraftforge.client.event.RenderPlayerEvent.Pre;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(
    modid = "caraxes",
    bus = Bus.FORGE,
    value = {Dist.CLIENT}
)
public final class RiderPose {
    private static PoseStack pushedOn;

    private RiderPose() {
    }

    @SubscribeEvent(
        priority = EventPriority.LOWEST
    )
    public static void onPre(Pre event) {
        if (event.getEntity().getVehicle() instanceof CaraxesEntity dragon) {
            float pt = event.getPartialTick();
            float pitch = dragon.getFlightPitch(pt);
            float roll = dragon.getFlightRoll(pt);
            if (Math.abs(pitch) > 0.01F || Math.abs(roll) > 0.01F) {
                float yaw = Mth.rotLerp(pt, dragon.yBodyRotO, dragon.yBodyRot);
                PoseStack ps = event.getPoseStack();
                ps.pushPose();
                ps.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
                ps.mulPose(Axis.XP.rotationDegrees(-pitch));
                ps.mulPose(Axis.ZP.rotationDegrees(-roll));
                ps.mulPose(Axis.YP.rotationDegrees(yaw - 180.0F));
                pushedOn = ps;
            }
        }
    }

    @SubscribeEvent(
        priority = EventPriority.HIGHEST,
        receiveCanceled = true
    )
    public static void onPost(Post event) {
        if (pushedOn != null && pushedOn == event.getPoseStack()) {
            pushedOn.popPose();
        }

        pushedOn = null;
    }
}
