package com.bloodwyrm.caraxes.client;

import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(
    modid = "caraxes",
    bus = Bus.FORGE,
    value = {Dist.CLIENT}
)
public final class FreeCamera {
    private static final float TURN_RATE = 4.0F;
    private static final double LOOK_HEIGHT = 4.5;
    private static boolean active;
    private static float orbitYaw;
    private static float orbitPitch;
    private static float riderYaw;
    private static float riderPitch;
    private static CameraType before;

    private FreeCamera() {
    }

    public static boolean isActive() {
        return active;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent event) {
        if (event.phase == Phase.END) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            boolean riding = player != null && player.getVehicle() instanceof CaraxesEntity;

            while (CaraxesKeys.FREE_CAMERA.consumeClick()) {
                if (riding) {
                    if (active) {
                        disable(mc, true);
                    } else {
                        enable(mc, player);
                    }
                }
            }

            if (active && (!riding || mc.options.getCameraType().isFirstPerson())) {
                disable(mc, riding);
            }

            if (active) {
                if (mc.screen == null && player.xxa != 0.0F) {
                    riderYaw = riderYaw - player.xxa * 4.0F;
                }

                player.setYRot(riderYaw);
                player.setXRot(riderPitch);
            }
        }
    }

    private static void enable(Minecraft mc, LocalPlayer player) {
        active = true;
        riderYaw = player.getYRot();
        riderPitch = player.getXRot();
        orbitYaw = riderYaw;
        orbitPitch = Mth.clamp(riderPitch + 15.0F, -60.0F, 80.0F);
        before = mc.options.getCameraType();
        if (before.isFirstPerson()) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }

        Component.translatable("message.caraxes.free_camera_on");
        boolean var10002 = true;
    }

    private static void disable(Minecraft mc, boolean restoreView) {
        active = false;
        if (restoreView && before != null && before.isFirstPerson()) {
            mc.options.setCameraType(before);
        }

        before = null;
        if (restoreView && mc.player != null) {
            Component.translatable("message.caraxes.free_camera_off");
            boolean var10002 = true;
        }
    }

    static void apply(ComputeCameraAngles event, CaraxesEntity dragon, double distance) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player != null) {
            float dYaw = player.getYRot() - riderYaw;
            float dPitch = player.getXRot() - riderPitch;
            if (dYaw != 0.0F || dPitch != 0.0F) {
                orbitYaw += dYaw;
                orbitPitch = Mth.clamp(orbitPitch + dPitch, -89.0F, 89.0F);
                player.setYRot(riderYaw);
                player.setXRot(riderPitch);
                player.yRotO -= dYaw;
                player.xRotO -= dPitch;
            }

            float pt = (float)event.getPartialTick();
            Vec3 center = dragon.getPosition(pt).add(0.0, 4.5 * (1.0 + 2.0 * (RiderCamera.scale(dragon) - 1.0)), 0.0);
            Vec3 look = Vec3.directionFromRotation(orbitPitch, orbitYaw);
            Vec3 eye = center.subtract(look.scale(distance));
            HitResult hit = dragon.level().clip(new ClipContext(center, eye, Block.VISUAL, Fluid.NONE, player));
            if (hit.getType() != Type.MISS) {
                eye = hit.getLocation().add(look.scale(0.3));
            }

            Camera camera = event.getCamera();
            camera.setPosition(eye);
            event.setYaw(orbitYaw);
            event.setPitch(orbitPitch);
            event.setRoll(0.0F);
        }
    }
}
