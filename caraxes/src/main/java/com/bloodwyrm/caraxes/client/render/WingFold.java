package com.bloodwyrm.caraxes.client.render;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import com.bloodwyrm.caraxes.client.model.ModelCube;

public final class WingFold {
   private static final String[] SIDES = new String[]{"left", "right"};
   private static final String[] FINGERS = new String[]{"wing13", "wing5", "wing1", "wing10"};
   public static float FOLDED_SPREAD = 0.42F;

   private WingFold() {
   }

   public static void apply(BedrockModel model, float weight) {
      if (!(weight <= 0.001F)) {
         float keep = 1.0F - weight * (1.0F - FOLDED_SPREAD);

         for (String side : SIDES) {
            ModelBone ref = model.bone(side + FINGERS[FINGERS.length - 1]);
            if (ref != null && !ref.cubes.isEmpty()) {
               float refAngle = angle(ref);

               for (int i = 0; i < FINGERS.length - 1; i++) {
                  ModelBone f = model.bone(side + FINGERS[i]);
                  if (f != null && !f.cubes.isEmpty()) {
                     float a = angle(f);
                     float target = refAngle + (a - refAngle) * keep;
                     f.rotY += target - a;
                  }
               }
            }
         }
      }
   }

   private static float angle(ModelBone finger) {
      ModelCube c = finger.cubes.get(0);
      return c.rotY + finger.rotY;
   }
}
