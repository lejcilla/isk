package com.bloodwyrm.caraxes.client.render;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import com.bloodwyrm.caraxes.client.model.ModelCube;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.Map;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

public final class BedrockModelRenderer {
   private BedrockModelRenderer() {
   }

   public static void render(
      BedrockModel model, PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, float r, float g, float b, float a
   ) {
      Map<ModelBone, JointWelds.Weld> welds = JointWelds.forModel(model);

      for (ModelBone root : model.roots) {
         renderBone(root, welds, poseStack, buffer, packedLight, packedOverlay, r, g, b, a);
      }
   }

   private static void renderBone(
      ModelBone bone, Map<ModelBone, JointWelds.Weld> welds, PoseStack poseStack, VertexConsumer buffer, int light, int overlay, float r, float g, float b, float a
   ) {
      if (!bone.hidden) {
         JointWelds.Weld weld = welds.get(bone);
         Matrix4f parentPose = weld != null && weld.weldStart() ? new Matrix4f(poseStack.last().pose()) : null;
         poseStack.pushPose();
         poseStack.translate(-bone.posX / 16.0F, bone.posY / 16.0F, bone.posZ / 16.0F);
         poseStack.translate(bone.pivotX / 16.0F, bone.pivotY / 16.0F, bone.pivotZ / 16.0F);
         if (bone.rotZ != 0.0F) {
            poseStack.mulPose(Axis.ZP.rotation(bone.rotZ));
         }

         if (bone.rotY != 0.0F) {
            poseStack.mulPose(Axis.YP.rotation(bone.rotY));
         }

         if (bone.rotX != 0.0F) {
            poseStack.mulPose(Axis.XP.rotation(bone.rotX));
         }

         poseStack.scale(bone.scaleX, bone.scaleY, bone.scaleZ);
         poseStack.translate(-bone.pivotX / 16.0F, -bone.pivotY / 16.0F, -bone.pivotZ / 16.0F);
         Matrix4f nextPose = null;
         if (weld != null && weld.hasEnd()) {
            nextPose = new Matrix4f(poseStack.last().pose());

            for (ModelBone step : weld.path()) {
               ModelSpace.applyBone(nextPose, step);
            }
         }

         for (ModelCube cube : bone.cubes) {
            poseStack.pushPose();
            renderCube(cube, weld, parentPose, nextPose, poseStack, buffer, light, overlay, r, g, b, a);
            poseStack.popPose();
         }

         for (ModelBone child : bone.children) {
            renderBone(child, welds, poseStack, buffer, light, overlay, r, g, b, a);
         }

         poseStack.popPose();
      }
   }

   private static void renderCube(
      ModelCube cube,
      JointWelds.Weld weld,
      Matrix4f parentPose,
      Matrix4f nextPose,
      PoseStack poseStack,
      VertexConsumer buffer,
      int light,
      int overlay,
      float r,
      float g,
      float b,
      float a
   ) {
      Matrix4f startPose = parentPose == null ? null : withCubeRotation(new Matrix4f(parentPose), cube);
      Matrix4f endPose = nextPose == null ? null : withCubeRotation(new Matrix4f(nextPose), cube);
      if (cube.hasRotation()) {
         poseStack.translate(cube.pivotX / 16.0F, cube.pivotY / 16.0F, cube.pivotZ / 16.0F);
         poseStack.mulPose(new Quaternionf().rotationZYX(cube.rotZ, cube.rotY, cube.rotX));
         poseStack.translate(-cube.pivotX / 16.0F, -cube.pivotY / 16.0F, -cube.pivotZ / 16.0F);
      }

      Matrix4f pose = poseStack.last().pose();
      Matrix3f normalMat = poseStack.last().normal();
      Vector4f pos = new Vector4f();
      Vector3f normal = new Vector3f();
      Vector3f first = new Vector3f();

      for (ModelCube.Quad quad : cube.quads) {
         if (quad != null) {
            normalMat.transform(normal.set(quad.nx, quad.ny, quad.nz));
            if (cube.isFlat(quad.direction)) {
               pose.transformPosition(quad.x[0], quad.y[0], quad.z[0], first);
               if (normal.dot(first) > 0.0F) {
                  normal.negate();
               }
            }

            for (int i = 0; i < 4; i++) {
               Matrix4f vertexPose = pose;
               if (weld != null) {
                  float zPx = quad.z[i] * 16.0F;
                  if (endPose != null && weld.atEnd(zPx)) {
                     vertexPose = endPose;
                  } else if (startPose != null && weld.atStart(zPx)) {
                     vertexPose = startPose;
                  }
               }

               vertexPose.transform(pos.set(quad.x[i], quad.y[i], quad.z[i], 1.0F));
               buffer.vertex(pos.x(), pos.y(), pos.z(), r, g, b, a, quad.u[i], quad.v[i], overlay, light, normal.x(), normal.y(), normal.z());
            }
         }
      }
   }

   private static Matrix4f withCubeRotation(Matrix4f m, ModelCube cube) {
      if (cube.hasRotation()) {
         m.translate(cube.pivotX / 16.0F, cube.pivotY / 16.0F, cube.pivotZ / 16.0F);
         m.rotate(new Quaternionf().rotationZYX(cube.rotZ, cube.rotY, cube.rotX));
         m.translate(-cube.pivotX / 16.0F, -cube.pivotY / 16.0F, -cube.pivotZ / 16.0F);
      }

      return m;
   }
}
