package com.bloodwyrm.caraxes.client.render;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Tracks the saddle point on the animated back so the rider sits on Caraxes instead of floating above
 * the lowered ground pose or sinking into the body in flight. The result is in the entity's body frame
 * (forward/up in blocks, before yaw/pitch/roll) and is read by CaraxesEntity#positionRider.
 */
public final class SeatLocator {
   /** Top of the torso just behind the wing shoulders (model px). */
   private static final float SEAT_Y = 42.75F;
   private static final float SEAT_Z = 2.0F;
   /** How deep a sitting player's position is below the surface they sit on (blocks). */
   private static final double SIT_DEPTH = 0.27;
   /** Smoothing so wing-beat heave and stride bounce do not shake the rider's camera. */
   private static final float SMOOTH_SECONDS = 0.12F;

   private SeatLocator() {
   }

   public static void update(CaraxesEntity entity, BedrockModel model, float partialTick) {
      ModelBone torso = model.bone("drogon3");
      if (torso != null && entity.isVehicle()) {
         Matrix4f m = new Matrix4f().scale(CaraxesRenderer.MODEL_SCALE);
         ModelSpace.applyChain(m, torso);
         Vector3f p = m.transformPosition(new Vector3f(0.0F, SEAT_Y / 16.0F, SEAT_Z / 16.0F));
         double forward = (double)(-p.z);
         double up = (double)p.y + 0.01 - SIT_DEPTH;
         double now = ((double)entity.tickCount + (double)partialTick) / 20.0;
         if (Double.isNaN(entity.clientSeatForward) || entity.tickCount - entity.clientSeatTick > 10) {
            entity.clientSeatForward = forward;
            entity.clientSeatUp = up;
         } else {
            double dt = Math.max(0.0, Math.min(0.25, now - entity.clientSeatTime));
            double k = 1.0 - Math.exp(-dt / (double)SMOOTH_SECONDS);
            entity.clientSeatForward = entity.clientSeatForward + (forward - entity.clientSeatForward) * k;
            entity.clientSeatUp = entity.clientSeatUp + (up - entity.clientSeatUp) * k;
         }

         entity.clientSeatTime = now;
         entity.clientSeatTick = entity.tickCount;
      }
   }
}
