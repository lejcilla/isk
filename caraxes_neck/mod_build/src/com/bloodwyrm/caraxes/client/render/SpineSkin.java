package com.bloodwyrm.caraxes.client.render;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

final class SpineSkin {
   private static final String[][] CHAINS = new String[][]{
      {"drogon3", "Neck", "Neck2", "Neck4", "drogon2"}, {"Lowerbody", "Tail", "Tail2", "Tail3", "Tail4", "Tail5", null}
   };
   private static final String[][] LONG_NECK_CHAINS = new String[][]{
      {"drogon3", "Neck", "NeckSeg1", "NeckSeg2", "Neck3", "NeckSeg4", "NeckSeg5", "Neck2", "NeckSeg7", "NeckSeg8", "Neck4", "NeckSeg10", "NeckSeg11", "drogon2"},
      {"Lowerbody", "Tail", "Tail2", "Tail3", "Tail4", "Tail5", null}
   };
   static final float SLICE = 4.0F;
   private static final Map<BedrockModel, Map<ModelBone, SpineSkin.Segment>> CACHE = new WeakHashMap<>();

   private SpineSkin() {
   }

   static Map<ModelBone, SpineSkin.Segment> forModel(BedrockModel model) {
      Map<ModelBone, SpineSkin.Segment> cached = CACHE.get(model);
      if (cached == null) {
         Map<ModelBone, SpineSkin.Segment> map = new IdentityHashMap<>();

         for (String[] chain : model.bone("NeckSeg1") != null ? LONG_NECK_CHAINS : CHAINS) {
            ModelBone root = model.bone(chain[0]);
            if (root != null) {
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
         }

         cached = map;
         CACHE.put(model, map);
      }

      return cached;
   }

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

   static record Segment(ModelBone prev, ModelBone[] path, float start, float end, float prevWeight, float nextWeight) {
      boolean hasNext() {
         return this.path.length > 0;
      }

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
}
