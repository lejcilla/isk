package com.bloodwyrm.caraxes.client.render;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Smooth neck and tail. Each segment is a rigid box, so a sharp bend would show a hard corner (or a hole). Instead,
 * the boxes are drawn in thin slices along their length and every slice is blended between the neighbouring
 * segments: the first half of a segment leans towards the previous one, the second half towards the next, meeting
 * exactly half way at each joint. The bend is spread over both sides of the joint like a real neck, the surface
 * stays closed, the neck base stays attached to the chest, the tail base to the hips and the last neck segment to
 * the head. At rest all transforms are equal, so the model is drawn exactly as designed.
 */
final class SpineSkin {
   /** Chains: the rigid part they grow out of, their segments root first, and the rigid part at the end (or null). */
   private static final String[][] CHAINS = new String[][]{{"drogon3", "Neck", "Neck2", "Neck4", "drogon2"}, {"Lowerbody", "Tail", "Tail2", "Tail3", "Tail4", "Tail5", null}};
   /** Slice length along a segment (model px). */
   static final float SLICE = 4.0F;
   private static BedrockModel cachedModel;
   private static Map<ModelBone, SpineSkin.Segment> cached = Map.of();

   private SpineSkin() {
   }

   /**
    * @param prev the segment (or rigid part) before this one; its matrix is recorded while rendering
    * @param path bones from just below this one down to the next segment, empty if there is none
    * @param start joint of this segment (model px along z), {@code end} the next joint
    * @param prevWeight how far the start leans to {@code prev} (1 = fully attached to a rigid part)
    * @param nextWeight how far the end leans to the next segment (1 = fully attached to a rigid part)
    */
   record Segment(ModelBone prev, ModelBone[] path, float start, float end, float prevWeight, float nextWeight) {
      boolean hasNext() {
         return this.path.length > 0;
      }

      /** Weights for (prev, own, next) at a point {@code z} along the segment. */
      void weights(float z, float[] out) {
         float t = (z - this.start) / (this.end - this.start);
         t = Math.max(0.0F, Math.min(1.0F, t));
         float wp = this.prevWeight * Math.max(0.0F, 1.0F - 2.0F * t);
         float wn = this.hasNext() ? this.nextWeight * Math.max(0.0F, 2.0F * t - 1.0F) : 0.0F;
         out[0] = wp;
         out[1] = 1.0F - wp - wn;
         out[2] = wn;
      }
   }

   static Map<ModelBone, SpineSkin.Segment> forModel(BedrockModel model) {
      if (model != cachedModel) {
         Map<ModelBone, SpineSkin.Segment> map = new IdentityHashMap<>();

         for (String[] chain : CHAINS) {
            ModelBone root = model.bone(chain[0]);
            if (root == null) {
               continue;
            }

            ModelBone prev = root;

            for (int i = 1; i < chain.length - 1; i++) {
               ModelBone bone = model.bone(chain[i]);
               if (bone == null) {
                  break;
               }

               String nextName = chain[i + 1];
               ModelBone next = nextName == null ? null : model.bone(nextName);
               ModelBone[] path = next == null ? new ModelBone[0] : pathBetween(bone, next);
               if (path == null) {
                  break;
               }

               boolean lastIsRigid = i + 1 == chain.length - 1 && next != null;
               float end = next != null ? next.pivotZ : bone.pivotZ + (bone.pivotZ - prev.pivotZ);
               if (Math.abs(end - bone.pivotZ) > 1.0F) {
                  map.put(bone, new SpineSkin.Segment(prev, path, bone.pivotZ, end, i == 1 ? 1.0F : 0.5F, lastIsRigid ? 1.0F : 0.5F));
               }

               prev = bone;
            }
         }

         cached = map;
         cachedModel = model;
      }

      return cached;
   }

   /** Bones that must have their matrix recorded while rendering (the "prev" of each segment). */
   static boolean isPrev(Map<ModelBone, SpineSkin.Segment> segments, ModelBone bone) {
      for (SpineSkin.Segment s : segments.values()) {
         if (s.prev() == bone) {
            return true;
         }
      }

      return false;
   }

   private static ModelBone[] pathBetween(ModelBone from, ModelBone to) {
      List<ModelBone> path = new ArrayList<>();

      for (ModelBone b = to; b != null; b = b.parent) {
         if (b == from) {
            return path.toArray(new ModelBone[0]);
         }

         path.add(0, b);
      }

      return null;
   }
}
