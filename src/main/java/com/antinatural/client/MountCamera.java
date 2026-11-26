package com.antinatural.client;

import com.antinatural.AntiNatural;
import com.antinatural.entity.Direwolf;
import com.antinatural.entity.RobustDragon;
import com.antinatural.entity.Unicorn;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/** Pulls the third-person camera back while riding big mounts; mouse wheel adjusts the distance. */
@Mod.EventBusSubscriber(modid = AntiNatural.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class MountCamera {
    private static final double VANILLA = 4.0;
    private static final double MIN = 2.0, MAX = 64.0;

    private MountCamera() {}

    private static @Nullable ForgeConfigSpec.DoubleValue configFor(@Nullable Entity mount) {
        if (mount instanceof RobustDragon) return CameraConfig.DRAGON;
        if (mount instanceof Direwolf) return CameraConfig.DIREWOLF;
        if (mount instanceof Unicorn) return CameraConfig.UNICORN;
        return null;
    }

    private static double autoDistance(Entity mount) {
        return Math.max(VANILLA, 3.0 + Math.max(mount.getBbWidth(), mount.getBbHeight()) * 2.5);
    }

    private static double distance(Entity mount, ForgeConfigSpec.DoubleValue cfg) {
        double d = cfg.get();
        return d < 0 ? autoDistance(mount) : d;
    }

    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        Camera camera = event.getCamera();
        if (!camera.isDetached()) return;
        Entity mount = camera.getEntity().getVehicle();
        ForgeConfigSpec.DoubleValue cfg = configFor(mount);
        if (cfg == null) return;
        double extra = distance(mount, cfg) - VANILLA;
        if (extra > 0) {
            camera.move(-camera.getMaxZoom(extra), 0, 0);
        } else if (extra < 0) {
            camera.move(-extra, 0, 0); // closer than vanilla
        }
    }

    @SubscribeEvent
    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || mc.options.getCameraType().isFirstPerson()) return;
        Entity mount = mc.player.getVehicle();
        ForgeConfigSpec.DoubleValue cfg = configFor(mount);
        if (cfg == null) return;
        double d = distance(mount, cfg);
        d = Mth.clamp(d - event.getScrollDelta() * Math.max(1.0, d * 0.1), MIN, MAX);
        d = Math.round(d * 2) / 2.0;
        cfg.set(d);
        cfg.save();
        mc.player.displayClientMessage(Component.translatable("message.antinatural.camera_distance", String.valueOf(d)), true);
        event.setCanceled(true);
    }
}
