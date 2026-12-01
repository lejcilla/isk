package com.bloodwyrm.caraxes.client.render;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Seamless joints for the neck and tail. Each segment is a rigid box, so a sharp bend opens a gap on the
 * outside of the joint. To keep the dragon closed, the vertices at the end of a segment are drawn with the
 * next segment's transform (so the two boxes always meet), and the first neck and tail segments keep their
 * root end fixed to the chest and hips. At rest every transform is identical, so the model is unchanged;
 * only bent joints are affected.
 */
final class JointWelds {
   /** Chains of bones whose consecutive segments are welded, root first. */
   private static final String[][] CHAINS = new String[][]{{"Neck", "Neck2", "Neck4", "drogon2"}, {"Tail", "Tail2", "Tail3", "Tail4", "Tail5"}};
   /** Vertices this close (px) to the next joint, or past it, follow the next segment. */
   private static final float END_ZONE = 1.5F;
   /** Vertices this close (px) to the segment's own joint stay with the parent (chest or hips). */
   private static final float START_ZONE = 3.0F;
   private static BedrockModel cachedModel;
   private static Map<ModelBone, JointWelds.Weld> cached = Map.of();

   private JointWelds() {
   }

   /**
    * @param path bones from just below this one down to the next segment (applied in order)
    * @param dir +1 if the chain runs towards +z (tail), -1 towards -z (neck)
    */
   record Weld(ModelBone[] path, float endZ, boolean weldStart, float startZ, float dir) {
      boolean hasEnd() {
         return this.path.length > 0;
      }

      boolean atEnd(float z) {
         return this.hasEnd() && (z - this.endZ) * this.dir >= -END_ZONE;
      }

      boolean atStart(float z) {
         return this.weldStart && (z - this.startZ) * this.dir <= START_ZONE;
      }
   }

   static Map<ModelBone, JointWelds.Weld> forModel(BedrockModel model) {
      if (model != cachedModel) {
         Map<ModelBone, JointWelds.Weld> map = new IdentityHashMap<>();

         for (String[] chain : CHAINS) {
            for (int i = 0; i < chain.length; i++) {
               ModelBone bone = model.bone(chain[i]);
               if (bone == null) {
                  break;
               }

               ModelBone next = i + 1 < chain.length ? model.bone(chain[i + 1]) : null;
               ModelBone[] path = next == null ? new ModelBone[0] : pathBetween(bone, next);
               float dir = Math.signum(next != null ? next.pivotZ - bone.pivotZ : bone.pivotZ - (bone.parent == null ? 0.0F : bone.parent.pivotZ));
               if (path == null || dir == 0.0F) {
                  continue;
               }

               boolean root = i == 0;
               if (path.length > 0 || root) {
                  map.put(bone, new JointWelds.Weld(path, next == null ? 0.0F : next.pivotZ, root, bone.pivotZ, dir));
               }
            }
         }

         cached = map;
         cachedModel = model;
      }

      return cached;
   }

   /** Bones from below {@code from} down to {@code to}, or null if {@code to} is not a descendant. */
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
