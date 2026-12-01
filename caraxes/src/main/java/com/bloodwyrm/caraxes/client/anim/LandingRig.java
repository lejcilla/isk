package com.bloodwyrm.caraxes.client.anim;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;

/**
 * The landing, after the reference animation: on the way down he rears up and brakes with big forward wing beats,
 * hind legs swinging down to reach for the ground and the tail hanging. The hind feet touch first; the weight then
 * rolls forward, the chest drops and the head dips almost to the ground while the wing claws slam down beside him
 * with the hands fanned out behind. Then the head comes up high with the jaws open, the body rises into the normal
 * stance and only after that do the wings fold.
 *
 * <p>Angles are in the animation convention (degrees, positive x = pitch down), applied on top of the blended
 * clips. Timing is in seconds after touchdown.
 */
final class LandingRig {
   static final float DURATION = 3.0F;
   /** When the wing claws come down and take weight. */
   static final float CLAWS_DOWN = 0.38F;
   /** How long the wings stay spread on the ground before they fold. */
   static final double FOLD_DELAY = 1.9;
   private static final String[] TAIL = new String[]{"Tail", "Tail2", "Tail3", "Tail4", "Tail5"};
   private static final String[] FINGERS = new String[]{"wing13", "wing5", "wing1", "wing10"};

   private LandingRig() {
   }

   static final class State {
      /** 0..1 while coming in to land (airborne, close to the ground and descending). */
      float approach;
      /** Touchdown time (seconds), or negative when no landing is playing. */
      double start = -1.0;
      /** How hard the landing is (approach weight at touchdown, at least a little). */
      float strength;
      float fade = 1.0F;
      float elapsed;

      boolean active() {
         return this.start >= 0.0;
      }

      /** Wing claws are planted only once they come down; hind feet from touchdown. */
      float engage(boolean front) {
         if (!this.active() || !front) {
            return 1.0F;
         }

         float k = RigMath.smooth((this.elapsed - CLAWS_DOWN) / 0.14F);
         return 1.0F - (1.0F - k) * this.fade;
      }

      void updateApproach(boolean airborne, float groundDistance, float vy, float speed, float dt) {
         float target = 0.0F;
         if (airborne) {
            float near = RigMath.smooth((10.0F - groundDistance) / 7.0F);
            float descending = RigMath.smooth((-vy - 0.02F) / 0.12F);
            float slow = RigMath.smooth((0.9F - speed) / 0.5F);
            float climbing = RigMath.smooth((vy - 0.08F) / 0.15F);
            target = near * Math.max(descending, 0.6F * slow) * (1.0F - climbing);
         }

         this.approach = RigMath.approach(this.approach, target, dt, target > this.approach ? 0.35F : 0.25F);
      }

      void touchdown(double now) {
         this.start = now;
         this.strength = Math.max(0.55F, Math.min(1.0F, this.approach * 1.15F));
         this.fade = 1.0F;
         this.elapsed = 0.0F;
         this.approach = 0.0F;
      }

      void update(double now, float dt, float walking, boolean airborne) {
         if (this.active()) {
            this.elapsed = (float)(now - this.start);
            if (airborne) {
               this.start = -1.0;
               return;
            }

            // walking off early shortens the recovery
            if (walking > 0.5F && this.elapsed > 0.7F) {
               this.fade = RigMath.approach(this.fade, 0.0F, dt, 0.25F);
            }

            if (this.elapsed >= DURATION || this.fade < 0.01F) {
               this.start = -1.0;
               this.fade = 1.0F;
            }
         }
      }
   }

   /** The air part: rearing up and reaching for the ground. Weight = approach × air layer. */
   static void applyApproach(BedrockModel m, float a, double time) {
      if (!(a <= 0.001F)) {
         float s = RigMath.smooth(a);
         // the flight rig's hover/flare already rear him up ~45 degrees; a little more for the final flare
         rotAdd(m, "Body3", -4.0F * s, 0.0F, 0.0F);
         // neck and head stay level, eyes on the landing spot
         rotAdd(m, "Neck", 16.0F * s, 0.0F, 0.0F);
         rotAdd(m, "Neck2", 9.0F * s, 0.0F, 0.0F);
         rotAdd(m, "Neck4", 6.0F * s, 0.0F, 0.0F);
         rotAdd(m, "drogon2", 10.0F * s, 0.0F, 0.0F);
         float sway = (float)Math.sin(time * 2.0 * Math.PI * 0.6);

         for (int i = 0; i < TAIL.length; i++) {
            // the tail would point straight down with the body this upright: it streams out behind, drooping at the end
            rotAdd(m, TAIL[i], (i == 0 ? 34.0F : (i == 1 ? 14.0F : -3.0F - 2.0F * (float)i)) * s, 3.0F * s * sway * (float)(i + 1) * 0.5F, 0.0F);
         }

         // legs come down out of the trailing pose and reach forward under him
         legReach(m, "right", 1.0F, s);
         legReach(m, "left", -1.0F, s);
      }
   }

   private static void legReach(BedrockModel m, String side, float mirror, float s) {
      String base = "Leg" + side;
      blendRot(m, base, -48.0F, mirror * -6.0F, mirror * 8.0F, s);
      blendRot(m, base + "2", 62.0F, 0.0F, 0.0F, s);
      blendRot(m, base + "3", -58.0F, 0.0F, 0.0F, s);
      blendRot(m, base + "4", 34.0F, 0.0F, 0.0F, s);
      String[] toes = new String[]{"5", "6", "7", "8"};

      for (int i = 0; i < toes.length; i++) {
         float fan = i == 0 ? -12.0F : (i == 1 ? 12.0F : (i == 2 ? 20.0F : 0.0F));
         blendRot(m, base + toes[i], -10.0F, -mirror * fan, 0.0F, s);
      }
   }

   /** The ground part, from touchdown until he stands normally again. */
   static void applyTouchdown(BedrockModel m, State st) {
      if (st.active()) {
         float t = st.elapsed;
         float k = st.strength * st.fade;
         // whole sequence fades out over the last 0.6 s
         float out = 1.0F - RigMath.smooth((t - (DURATION - 0.6F)) / 0.6F);
         k *= out;
         if (!(k <= 0.001F)) {
            // body: still reared at contact, rolls forward onto the chest, then rises
            float rear = 1.0F - RigMath.smooth(t / 0.42F);
            float pitchFwd = bump(t, 0.25F, 0.7F, 1.7F);
            float impact = bump(t, 0.0F, 0.16F, 0.75F);
            float crouch = bump(t, 0.1F, 0.55F, 1.9F);
            rotAdd(m, "Body3", k * (-30.0F * rear + 9.0F * pitchFwd), 0.0F, 0.0F);
            posAdd(m, "Body3", 0.0F, k * (-3.5F * impact - 5.0F * crouch), 0.0F);
            rotAdd(m, "Lowerbody", k * (6.0F * rear - 4.0F * pitchFwd), 0.0F, 0.0F);
            // head: dips low as the weight comes forward, then lifts high and opens the jaws
            float dip = bump(t, 0.2F, 0.75F, 1.35F);
            float raise = bump(t, 1.15F, 1.75F, 2.7F);
            float roar = bump(t, 1.45F, 1.85F, 2.35F);
            rotAdd(m, "Neck", k * (14.0F * rear + 11.0F * dip - 16.0F * raise), 0.0F, 0.0F);
            rotAdd(m, "Neck3", k * (6.0F * dip - 4.0F * raise), 0.0F, 0.0F);
            rotAdd(m, "Neck2", k * (8.0F * rear + 10.0F * dip - 8.0F * raise), 0.0F, 0.0F);
            rotAdd(m, "Neck4", k * (5.0F * dip - 6.0F * raise), 0.0F, 0.0F);
            rotAdd(m, "drogon2", k * (8.0F * rear - 6.0F * dip - 14.0F * raise), 0.0F, 0.0F);
            rotAdd(m, "jaw", k * (10.0F * impact + 26.0F * roar), 0.0F, 0.0F);
            // tail swings down with the impact and lashes once
            float lash = bump(t, 0.05F, 0.4F, 1.4F);

            for (int i = 0; i < TAIL.length; i++) {
               float wave = (float)Math.sin((double)(t * 7.5F) - 0.8 * (double)i) * lash;
               rotAdd(m, TAIL[i], k * ((i == 0 ? 10.0F : 4.0F) * rear - 3.0F * impact), k * (4.0F + 3.0F * (float)i) * wave, 0.0F);
            }

            // wings: one last hard stroke down and back at contact, then the hands stay fanned out behind on the ground
            float stroke = bump(t, 0.0F, 0.14F, 0.5F);
            float fan = bump(t, 0.25F, 0.6F, (float)FOLD_DELAY + 0.6F);
            wingLand(m, "right", 1.0F, k, stroke, fan);
            wingLand(m, "left", -1.0F, k, stroke, fan);
         }
      }
   }

   private static void wingLand(BedrockModel m, String side, float mirror, float k, float stroke, float fan) {
      rotAdd(m, side + "wing2", k * 8.0F * stroke, mirror * k * 20.0F * stroke, mirror * k * -14.0F * stroke);
      // the hand turns back so the opened fingers lie fanned out on the ground behind the planted claw
      rotAdd(m, side + "wing9", 0.0F, -mirror * k * 46.0F * fan, mirror * k * 8.0F * fan);

      for (int i = 0; i < FINGERS.length; i++) {
         rotAdd(m, side + FINGERS[i], 0.0F, -mirror * k * 3.0F * (float)i * fan, mirror * k * -4.0F * fan);
      }
   }

   /** 0 before a, rises to 1 at b, falls back to 0 at c (smooth). */
   static float bump(float t, float a, float b, float c) {
      if (t <= a || t >= c) {
         return 0.0F;
      } else {
         return t < b ? RigMath.smooth((t - a) / (b - a)) : 1.0F - RigMath.smooth((t - b) / (c - b));
      }
   }

   private static void rotAdd(BedrockModel m, String name, float x, float y, float z) {
      ModelBone b = m.bone(name);
      if (b != null) {
         b.rotX -= (float)Math.toRadians((double)x);
         b.rotY -= (float)Math.toRadians((double)y);
         b.rotZ += (float)Math.toRadians((double)z);
      }
   }

   private static void posAdd(BedrockModel m, String name, float x, float y, float z) {
      ModelBone b = m.bone(name);
      if (b != null) {
         b.posX += x;
         b.posY += y;
         b.posZ += z;
      }
   }

   /** Moves a bone's rotation towards an absolute pose (animation convention, from rest) by weight w. */
   private static void blendRot(BedrockModel m, String name, float x, float y, float z, float w) {
      ModelBone b = m.bone(name);
      if (b != null) {
         float tx = b.restRotX + (float)Math.toRadians((double)(-x));
         float ty = b.restRotY + (float)Math.toRadians((double)(-y));
         float tz = b.restRotZ + (float)Math.toRadians((double)z);
         b.rotX += (tx - b.rotX) * w;
         b.rotY += (ty - b.rotY) * w;
         b.rotZ += (tz - b.rotZ) * w;
      }
   }
}
