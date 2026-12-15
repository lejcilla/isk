package com.bloodwyrm.caraxes.client;

import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import com.bloodwyrm.caraxes.entity.VhagarEntity;
import com.bloodwyrm.caraxes.entity.RiderInput;
import com.bloodwyrm.caraxes.network.CaraxesNetwork;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent.MouseScrollingEvent;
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
public final class RiderCamera {
    private static final double VANILLA = 4.0;
    private static final double MIN = 6.0;
    private static final double MAX = 90.0;
    private static double distance = 40.0;
    private static boolean wasRiding;
    private static CameraType before;
    private static boolean wasFiring;
    /** Ticks the fire key has been held: a short tap roars, holding it past this many ticks breathes fire. */
    private static final int HOLD_FOR_FIRE = 5;
    private static int fireHeld;
    private static final double FIRST_PERSON_LIFT_FLYING = 0.3;
    private static final double FIRST_PERSON_LIFT_GROUND = 1.1;
    private static double firstPersonLift = 1.1;
    private static long lastLiftNanos;

    private RiderCamera() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent event) {
        if (event.phase == Phase.END) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            boolean riding = player != null && player.getVehicle() instanceof CaraxesEntity;
            boolean keys = riding && mc.screen == null;
            RiderInput.ascend = keys && mc.options.keyJump.isDown();
            RiderInput.descend = keys && CaraxesKeys.DESCEND.isDown();
            RiderInput.boost = keys && mc.options.keySprint.isDown();
            // R: a tap roars, holding it breathes fire
            int taps = 0;
            while (CaraxesKeys.FIRE.consumeClick()) {
                taps++;
            }

            boolean fireKey = keys && CaraxesKeys.FIRE.isDown();
            boolean fire = false;
            if (fireKey) {
                fireHeld++;
                fire = fireHeld >= HOLD_FOR_FIRE;
            } else {
                boolean tapped = fireHeld > 0 && fireHeld < HOLD_FOR_FIRE || fireHeld == 0 && taps > 0;
                if (keys && tapped && player.getVehicle() instanceof CaraxesEntity dragon) {
                    CaraxesNetwork.sendRoar(dragon);
                }

                fireHeld = 0;
            }

            if (fire != wasFiring && player != null && (riding || !fire)) {
                if (player.getVehicle() instanceof CaraxesEntity dragon) {
                    CaraxesNetwork.sendFire(dragon, fire);
                }

                wasFiring = fire;
            }

            if (riding && !wasRiding) {
                before = mc.options.getCameraType();
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                Component.translatable("message.caraxes.controls");
                boolean var10002 = true;
            } else if (!riding && wasRiding && before != null) {
                mc.options.setCameraType(before);
                before = null;
            }

            wasRiding = riding;
        }
    }

    @SubscribeEvent
    public static void onCamera(ComputeCameraAngles event) {
        Camera camera = event.getCamera();
        if (camera.getEntity().getVehicle() instanceof CaraxesEntity dragon) {
            double scaled = distance * scale(dragon);
            if (FreeCamera.isActive()) {
                FreeCamera.apply(event, dragon, scaled);
            } else if (!camera.isDetached()) {
                long now = System.nanoTime();
                double dt = lastLiftNanos == 0L ? 1.0 : Math.min(0.25, (double)(now - lastLiftNanos) / 1.0E9);
                lastLiftNanos = now;
                double target = dragon.isFlying() ? 0.3 : 1.1;
                firstPersonLift = firstPersonLift + (target - firstPersonLift) * (1.0 - Math.exp(-dt / 0.6));
                camera.setPosition(camera.getPosition().add(0.0, firstPersonLift, 0.0));
            } else {
                double extra = scaled - 4.0;
                if (extra > 0.0) {
                    camera.move(0.0, extra * 0.1, 0.0);
                    camera.move(-camera.getMaxZoom(extra), 0.0, 0.0);
                }
            }
        }
    }

    /** Camera distances are scaled up for the giants so the view starts clear of their body and wings. */
    public static double scale(CaraxesEntity dragon) {
        return dragon instanceof VhagarEntity ? 2.3 : 1.0;
    }

    @SubscribeEvent
    public static void onScroll(MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.screen == null && !mc.options.getCameraType().isFirstPerson() && mc.player.getVehicle() instanceof CaraxesEntity) {
            distance = Mth.clamp(distance - event.getScrollDelta() * Math.max(1.5, distance * 0.1), 6.0, 90.0);
            distance = (double)Math.round(distance);
            mc.player.displayClientMessage(Component.translatable("message.caraxes.camera_distance", new Object[]{(int)distance}), true);
            event.setCanceled(true);
        }
    }
}
