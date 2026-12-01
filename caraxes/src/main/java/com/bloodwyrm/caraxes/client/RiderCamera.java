package com.bloodwyrm.caraxes.client;

import com.bloodwyrm.caraxes.entity.CaraxesEntity;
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
   /**
    * Extra height for the first-person eye while riding (blocks). The rider's eye is about 1 block above
    * the back; lifting it a little more keeps it clear of the wing shoulders and the base of the neck
    * when the body pitches up, while the neck and head stay in view ahead.
    */
   private static final double FIRST_PERSON_LIFT = 0.3;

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
         boolean fire = keys && CaraxesKeys.FIRE.isDown();
         if (fire != wasFiring && player != null && (riding || !fire)) {
            if (player.getVehicle() instanceof CaraxesEntity dragon) {
               CaraxesNetwork.sendFire(dragon, fire);
            }

            wasFiring = fire;
         }

         if (riding && !wasRiding) {
            before = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            player.displayClientMessage(Component.translatable("message.caraxes.controls"), true);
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
      if (!(camera.getEntity().getVehicle() instanceof CaraxesEntity dragon)) {
         return;
      }

      if (FreeCamera.isActive()) {
         FreeCamera.apply(event, dragon, distance);
      } else if (!camera.isDetached()) {
         camera.setPosition(camera.getPosition().add(0.0, FIRST_PERSON_LIFT, 0.0));
      } else {
         double extra = distance - 4.0;
         if (extra > 0.0) {
            camera.move(0.0, extra * 0.1, 0.0);
            camera.move(-camera.getMaxZoom(extra), 0.0, 0.0);
         }
      }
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
