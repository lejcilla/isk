package com.bloodwyrm.caraxes.client.anim;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import com.bloodwyrm.caraxes.entity.ai.DragonAction;
import net.minecraft.util.Mth;

public final class BitePose {
   private static final String[] NECK = new String[]{"Neck", "Neck3", "Neck2", "Neck4", "drogon2"};
   private static final float[] SHARE = new float[]{0.3F, 0.24F, 0.2F, 0.15F, 0.11F};

   private BitePose() {
   }

   private static float smooth(float a, float b, float x) {
      float t = Mth.clamp((x - a) / (b - a), 0.0F, 1.0F);
      return t * t * (3.0F - 2.0F * t);
   }

   private static float pulse(float a, float b, float c, float d, float x) {
      return smooth(a, b, x) * (1.0F - smooth(c, d, x));
   }

   public static void apply(
      BedrockModel model, AnimInput in, CaraxesAnimator.State st, double now, float dt
   ) {
      DragonAction action = DragonAction.byId(in.action);
      if (action == DragonAction.ROAR) {
         action = DragonAction.NONE; // the roar is its own clip now (CaraxesAnimator.applyRoar)
      }

      if (action != DragonAction.NONE) {
         st.biteAction = in.action;
         st.biteAge = in.actionAge;
      } else {
         st.biteAge += dt;
      }

      boolean on = action != DragonAction.NONE;
      st.biteW = st.biteW + ((on ? 1.0F : 0.0F) - st.biteW) * Math.min(1.0F, (on ? 10.0F : 4.0F) * dt);
      if (st.biteW < 0.003F) {
         st.biteW = 0.0F;
      } else {
         float w = st.biteW;
         float t = st.biteAge;
         float time = (float)now;
         float pitch = 0.0F;
         float headPitch = 0.0F;
         float yaw = 0.0F;
         float roll = 0.0F;
         float jaw = 0.0F;
         float chest = 0.0F;
         switch (DragonAction.byId(st.biteAction)) {
            case SNAP:
               float rear = pulse(0.0F, 0.2F, 0.22F, 0.34F, t);
               float lunge = pulse(0.22F, 0.36F, 0.5F, 0.85F, t);
               pitch = -14.0F * rear + 26.0F * lunge;
               headPitch = 6.0F * lunge;
               jaw = 38.0F * smooth(0.05F, 0.3F, t) * (1.0F - smooth(0.36F, 0.44F, t));
               chest = 4.0F * rear - 3.0F * lunge;
               break;
            case HOLD:
               pitch = -10.0F;
               headPitch = 8.0F;
               jaw = 12.0F + Mth.sin(time * 9.0F) * 1.5F;
               break;
            case SHAKE:
               float shake = Mth.sin(time * 20.0F);
               pitch = -6.0F + Mth.sin(time * 40.0F) * 7.0F;
               yaw = shake * 34.0F;
               roll = -shake * 16.0F;
               headPitch = 6.0F;
               jaw = 12.0F;
               break;
            case TOSS:
               float heave = pulse(0.0F, 0.3F, 0.45F, 0.9F, t);
               pitch = -26.0F * heave;
               yaw = 30.0F * heave;
               roll = 10.0F * heave;
               jaw = 10.0F + 30.0F * pulse(0.25F, 0.35F, 0.5F, 0.8F, t);
               break;
            case WARN: {
               float tremble = Mth.sin(time * 31.0F) * 0.6F + Mth.sin(time * 19.0F) * 0.4F;
               float k = smooth(0.0F, 0.3F, t);
               pitch = 14.0F * k;
               headPitch = -10.0F * k;
               jaw = (16.0F + tremble * 3.0F) * k;
               chest = 3.0F * k;
               break;
            }
         }

         for (int i = 0; i < NECK.length; i++) {
            ModelBone b = model.bone(NECK[i]);
            if (b != null) {
               float p = pitch * SHARE[i] * 2.2F + (i == NECK.length - 1 ? headPitch : 0.0F);
               b.rotX = b.rotX + (float)Math.toRadians((double)(-p)) * w;
               b.rotY = b.rotY + (float)Math.toRadians((double)(-yaw * SHARE[i] * 2.2F)) * w;
               b.rotZ = b.rotZ + (float)Math.toRadians((double)(roll * SHARE[i] * 2.2F)) * w;
            }
         }

         ModelBone j = model.bone("jaw");
         if (j != null) {
            j.rotX = j.rotX + (float)Math.toRadians((double)(-jaw)) * w;
         }

         ModelBone c = model.bone("drogon3");
         if (c != null) {
            c.rotX = c.rotX + (float)Math.toRadians((double)chest) * w;
         }
      }
   }
}
