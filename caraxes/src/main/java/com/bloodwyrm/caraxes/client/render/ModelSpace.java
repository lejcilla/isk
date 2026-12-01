package com.bloodwyrm.caraxes.client.render;

import com.bloodwyrm.caraxes.client.model.ModelBone;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** The same transforms CaraxesRenderer/BedrockModelRenderer use, for locating points on the animated model. */
final class ModelSpace {
   private ModelSpace() {
   }

   /** Entity yaw, flight pitch/roll and model scale, relative to the entity's interpolated position (blocks). */
   static Matrix4f entityToModel(CaraxesEntity entity, float partialTick) {
      Matrix4f m = new Matrix4f();
      float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
      m.rotateY((180.0F - bodyYaw) * (float) (Math.PI / 180.0));
      float pitch = entity.getFlightPitch(partialTick);
      float roll = entity.getFlightRoll(partialTick);
      if (pitch != 0.0F || roll != 0.0F) {
         m.translate(0.0F, 4.5F, -0.5F);
         m.rotateX(-pitch * (float) (Math.PI / 180.0));
         m.rotateZ(-roll * (float) (Math.PI / 180.0));
         m.translate(0.0F, -4.5F, 0.5F);
      }

      m.translate(0.0F, 0.01F, 0.0F);
      m.scale(CaraxesRenderer.MODEL_SCALE);
      return m;
   }

   /** Applies one bone's animated transform (model px are /16). */
   static void applyBone(Matrix4f m, ModelBone b) {
      m.translate(-b.posX / 16.0F, b.posY / 16.0F, b.posZ / 16.0F);
      m.translate(b.pivotX / 16.0F, b.pivotY / 16.0F, b.pivotZ / 16.0F);
      if (b.rotZ != 0.0F) {
         m.rotateZ(b.rotZ);
      }

      if (b.rotY != 0.0F) {
         m.rotateY(b.rotY);
      }

      if (b.rotX != 0.0F) {
         m.rotateX(b.rotX);
      }

      m.scale(b.scaleX, b.scaleY, b.scaleZ);
      m.translate(-b.pivotX / 16.0F, -b.pivotY / 16.0F, -b.pivotZ / 16.0F);
   }

   /** Applies the whole parent chain of a bone, root first, including the bone itself. */
   static void applyChain(Matrix4f m, ModelBone bone) {
      if (bone != null) {
         applyChain(m, bone.parent);
         applyBone(m, bone);
      }
   }
}
