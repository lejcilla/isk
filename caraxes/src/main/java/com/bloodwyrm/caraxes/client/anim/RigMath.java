package com.bloodwyrm.caraxes.client.anim;

import com.bloodwyrm.caraxes.client.model.ModelBone;
import org.joml.Matrix4f;

/**
 * Bone transforms in the same convention as BedrockModelRenderer/ModelSpace, so points on the animated model can be
 * located in the entity frame (blocks, relative to the entity's interpolated position) while posing.
 */
public final class RigMath {
   /** Model scale applied by CaraxesRenderer. */
   public static final float MODEL_SCALE = 2.0F;
   public static final float PITCH_PIVOT_UP = 4.5F;
   public static final float PITCH_PIVOT_FORWARD = 0.5F;

   private RigMath() {
   }

   /** Entity yaw, flight pitch/roll and model scale, relative to the entity's interpolated position (blocks). */
   public static Matrix4f entityToModel(Matrix4f m, float bodyYaw, float pitch, float roll) {
      m.identity();
      m.rotateY((180.0F - bodyYaw) * (float)(Math.PI / 180.0));
      if (pitch != 0.0F || roll != 0.0F) {
         m.translate(0.0F, PITCH_PIVOT_UP, -PITCH_PIVOT_FORWARD);
         m.rotateX(-pitch * (float)(Math.PI / 180.0));
         m.rotateZ(-roll * (float)(Math.PI / 180.0));
         m.translate(0.0F, -PITCH_PIVOT_UP, PITCH_PIVOT_FORWARD);
      }

      m.translate(0.0F, 0.01F, 0.0F);
      m.scale(MODEL_SCALE);
      return m;
   }

   /** Applies one bone's animated transform (model px are /16). */
   public static void applyBone(Matrix4f m, ModelBone b) {
      applyBone(m, b, b.rotX, b.rotY, b.rotZ);
   }

   /** Applies one bone's transform with the given rotation instead of its current one. */
   public static void applyBone(Matrix4f m, ModelBone b, float rx, float ry, float rz) {
      m.translate(-b.posX / 16.0F + b.pivotX / 16.0F, b.posY / 16.0F + b.pivotY / 16.0F, b.posZ / 16.0F + b.pivotZ / 16.0F);
      if (rz != 0.0F) {
         m.rotateZ(rz);
      }

      if (ry != 0.0F) {
         m.rotateY(ry);
      }

      if (rx != 0.0F) {
         m.rotateX(rx);
      }

      if (b.scaleX != 1.0F || b.scaleY != 1.0F || b.scaleZ != 1.0F) {
         m.scale(b.scaleX, b.scaleY, b.scaleZ);
      }

      m.translate(-b.pivotX / 16.0F, -b.pivotY / 16.0F, -b.pivotZ / 16.0F);
   }

   /** Applies the whole parent chain of a bone, root first, including the bone itself. */
   public static void applyChain(Matrix4f m, ModelBone bone) {
      if (bone != null) {
         applyChain(m, bone.parent);
         applyBone(m, bone);
      }
   }

   static float smooth(float x) {
      x = Math.max(0.0F, Math.min(1.0F, x));
      return x * x * (3.0F - 2.0F * x);
   }

   static float approach(float cur, float target, float dt, float tau) {
      return cur + (target - cur) * (1.0F - (float)Math.exp((double)(-dt / tau)));
   }

   static double approach(double cur, double target, float dt, float tau) {
      return cur + (target - cur) * (1.0 - Math.exp((double)(-dt / tau)));
   }
}
