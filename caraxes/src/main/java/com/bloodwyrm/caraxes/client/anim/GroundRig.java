package com.bloodwyrm.caraxes.client.anim;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;

/**
 * Procedural ground poses layered on top of the Bedrock animations: the crawling gait, sleeping,
 * the extra "life" on the idle pose and the crouch/rear while beating the wings before take-off.
 * Angles use the same convention as the animation JSON (degrees, x/y negated like BedrockAnimation).
 */
final class GroundRig {
   private static final String[] TAIL = new String[]{"Tail", "Tail2", "Tail3", "Tail4", "Tail5"};
   /** Wing beats before take-off: shoulder swings 10..62 degrees above horizontal, softer elbow/wrist whip. */
   private static final float PREP_SHOULDER_MID = 36.0F;
   private static final float PREP_SHOULDER_SWING = 26.0F;
   private static final float PREP_WHIP = 0.6F;

   private GroundRig() {
   }

   // ---------------------------------------------------------------------------------------- crawl

   /**
    * Ground he covers per stride (blocks). The walk clip's wing-arm swing is scaled down and the hind legs are
    * stepped so that the planted wing claws and hind feet both move back exactly as fast as the ground passes.
    */
   static final float CRAWL_STRIDE_BLOCKS = 6.4F;
   /** How much of the walk clip's shoulder swing is kept (the full swing would need an 11-block stride). */
   static final float CRAWL_WING_SWING = 0.40F;
   /** Average shoulder rotation (radians) of the right wing over the walk clip; the swing is scaled around it. */
   private static final float[] CRAWL_SHOULDER_MEAN = new float[]{-0.29014F, -0.14214F, 0.31718F};
   /** Fraction of the stride a hind foot is planted; hind feet land a quarter stride before the claw on that side. */
   static final float CRAWL_HIND_DUTY = 0.62F;
   static final float CRAWL_HIP_FRONT = -64.0F;
   static final float CRAWL_HIP_BACK = 6.0F;
   /** Body3 height (px) over the stride that keeps the planted hind feet on the ground (sampled from the model). */
   static final float[] CRAWL_BODY_Y = new float[]{
      -9.56F, -9.68F, -9.93F, -10.26F, -10.62F, -10.84F, -10.86F, -10.76F,
      -10.64F, -10.61F, -10.64F, -10.55F, -10.29F, -9.99F, -9.76F, -9.64F,
      -9.64F, -9.77F, -10.00F, -10.33F, -10.67F, -10.88F, -10.89F, -10.78F,
      -10.63F, -10.59F, -10.61F, -10.51F, -10.24F, -9.92F, -9.68F, -9.56F
   };
   /** Extra shoulder roll (degrees) over the stride that puts the right wing claw on the ground while planted. */
   static final float[] CRAWL_CLAW_ROLL = new float[]{
      -6.29F, -6.96F, -7.64F, -8.32F, -8.89F, -9.34F, -9.60F, -9.63F,
      -9.39F, -8.85F, -8.01F, -6.97F, -5.82F, -4.61F, -3.33F, -2.11F,
      -1.13F, -0.41F, 0.14F, 0.63F, 1.09F, 1.39F, 1.42F, 1.22F,
      0.91F, 0.57F, 0.12F, -0.51F, -1.36F, -2.54F, -3.99F, -5.35F
   };

   static float crawlCadence(float speedPerTick) {
      return Math.max(0.08F, Math.min(0.9F, speedPerTick * 20.0F / CRAWL_STRIDE_BLOCKS));
   }

   /** Applied over the walk clip sampled at the same point of the stride (it drives wings, neck, tail and head). */
   static void crawl(BedrockModel m, double phase) {
      float u = (float)(phase - Math.floor(phase));
      float tw = (float)(2.0 * Math.PI) * u;
      wingLimb(m, "rightwing2", 1.0F, table(CRAWL_CLAW_ROLL, u));
      wingLimb(m, "leftwing2", -1.0F, table(CRAWL_CLAW_ROLL, u + 0.5F));
      crawlLeg(m, "right", u - 0.25F);
      crawlLeg(m, "left", u - 0.75F);
      // Heavy, low body: weight rolls onto the planted side, a slow pitch with each forelimb push.
      pos(m, "Body3", 0.0F, table(CRAWL_BODY_Y, u), 0.0F);
      set(m, "Body3", 1.5F + 1.0F * (float)Math.cos(2.0F * tw), 1.2F * (float)Math.sin(tw), 2.5F * (float)Math.sin(tw - 0.6F));
   }

   private static void wingLimb(BedrockModel m, String shoulder, float mirror, float roll) {
      ModelBone b = m.bone(shoulder);
      if (b != null) {
         float mx = CRAWL_SHOULDER_MEAN[0];
         float my = mirror * CRAWL_SHOULDER_MEAN[1];
         float mz = mirror * CRAWL_SHOULDER_MEAN[2];
         b.rotX = mx + CRAWL_WING_SWING * (b.rotX - mx);
         b.rotY = my + CRAWL_WING_SWING * (b.rotY - my);
         b.rotZ = mz + CRAWL_WING_SWING * (b.rotZ - mz) + mirror * (float)Math.toRadians((double)roll);
      }
   }

   static void crawlLeg(BedrockModel m, String side, float u) {
      u -= (float)Math.floor(u);
      float hip;
      float knee;
      float ankle;
      float foot;
      if (u < CRAWL_HIND_DUTY) {
         float s = u / CRAWL_HIND_DUTY;
         float e = 0.5F - 0.5F * (float)Math.cos(Math.PI * (double)s);
         float mid = (float)Math.sin(Math.PI * (double)s);
         hip = CRAWL_HIP_FRONT + (CRAWL_HIP_BACK - CRAWL_HIP_FRONT) * e;
         knee = 100.0F + 4.0F * mid - 30.0F * e * e;
         ankle = -92.0F;
         foot = 52.0F - 50.0F * e;
      } else {
         float s = (u - CRAWL_HIND_DUTY) / (1.0F - CRAWL_HIND_DUTY);
         float e = smooth(s);
         float lift = (float)Math.sin(Math.PI * (double)s);
         hip = CRAWL_HIP_BACK + (CRAWL_HIP_FRONT - CRAWL_HIP_BACK) * e;
         knee = 70.0F + 30.0F * e + 40.0F * lift;
         ankle = -92.0F - 30.0F * lift;
         foot = 2.0F + 50.0F * e + 12.0F * lift;
      }

      String base = "Leg" + side;
      set(m, base, hip, 0.0F, 0.0F);
      set(m, base + "2", knee, 0.0F, 0.0F);
      set(m, base + "3", ankle, 0.0F, 0.0F);
      set(m, base + "4", foot, 0.0F, 0.0F);
   }

   /** Periodic lookup with linear interpolation, u in strides. */
   static float table(float[] t, float u) {
      u -= (float)Math.floor(u);
      float x = u * (float)t.length;
      int i = (int)x % t.length;
      int j = (i + 1) % t.length;
      float fr = x - (float)Math.floor(x);
      return t[i] + (t[j] - t[i]) * fr;
   }

   // ---------------------------------------------------------------------------------------- sleep

   /** Neck joints, then tail joints, as used by the sleep poses. */
   static final String[] SLEEP_BONES = new String[]{"Neck", "Neck3", "Neck2", "Neck4", "drogon2", "Tail", "Tail2", "Tail3", "Tail4", "Tail5"};
   /**
    * Sleeping positions, [pose][bone][pitch, yaw, roll] in degrees, written for curling round to his right
    * (yaw and roll are mirrored when he curls to the left). The pitches keep the neck low with the head
    * resting on the ground; the yaws wrap the neck back along his flank and the tail forward to meet it.
    */
   static final float[][][] SLEEP_POSES = new float[][][]{
      // 0: tight curl, neck wrapped right round so the head lies tucked against his flank inside the ring of his tail
      {{8.0F, 46.0F, 0.0F}, {3.0F, 44.0F, 0.0F}, {1.0F, 40.0F, 0.0F}, {1.0F, 36.0F, 0.0F}, {-10.0F, 26.0F, 10.0F},
       {-6.0F, -34.0F, 0.0F}, {-4.0F, -48.0F, 0.0F}, {3.0F, -52.0F, 0.0F}, {-2.0F, -42.0F, 0.0F}, {-14.0F, -30.0F, 0.0F}},
      // 1: curled, chin resting on the end of his tail
      {{7.0F, 38.0F, 0.0F}, {3.0F, 36.0F, 0.0F}, {1.0F, 32.0F, 0.0F}, {0.0F, 30.0F, 0.0F}, {-10.0F, 20.0F, 12.0F},
       {-6.0F, -30.0F, 0.0F}, {-4.0F, -44.0F, 0.0F}, {3.0F, -50.0F, 0.0F}, {-2.0F, -46.0F, 0.0F}, {-14.0F, -36.0F, 0.0F}},
      // 2: looser, neck laid out along the ground in a gentle curve, tail still curled round
      {{6.0F, 16.0F, 0.0F}, {2.0F, 12.0F, 0.0F}, {1.0F, 12.0F, 0.0F}, {1.0F, 10.0F, 0.0F}, {-9.0F, 8.0F, 6.0F},
       {-6.0F, -18.0F, 0.0F}, {-4.0F, -28.0F, 0.0F}, {4.0F, -34.0F, 0.0F}, {0.0F, -34.0F, 0.0F}, {-6.0F, -28.0F, 0.0F}}
   };
   /** Body roll (degrees, mirrored) for each pose: he leans slightly into the curl. */
   static final float[] SLEEP_BODY_ROLL = new float[]{-4.0F, -3.0F, -2.0F};
   /** How far each neck joint lifts while he shifts position, so the head comes up off the ground and settles. */
   private static final float[] SLEEP_STIR_LIFT = new float[]{-6.0F, -3.0F, -3.0F, -2.0F, 4.0F};
   /**
    * Wings relaxed while asleep: let down to rest on the ground beside him, partly opened and draped back along his
    * body, never higher than his back. [shoulder, forearm, hand][x, y, z] for the right wing (mirrored on the left);
    * the fingers also open part way (WingFoldState).
    */
   static final float[][] SLEEP_WING_TUCK = new float[][]{{-20.0F, 30.0F, -15.0F}, {0.0F, -20.0F, 0.0F}, {0.0F, 0.0F, 0.0F}};
   private static final double SLEEP_SHIFT_SECONDS = 4.5;
   private static final String[] WING_JOINTS = new String[]{"wing2", "wing4", "wing9"};

   /** Which position he sleeps in and when he shifts, twitches in a dream or flicks his tail. */
   static final class SleepState {
      boolean active;
      int from;
      int to;
      float sideFrom = 1.0F;
      float sideTo = 1.0F;
      double shiftStart = -100.0;
      double nextShift;
      double twitchStart = -100.0;
      double nextTwitch;
      double flickStart = -100.0;
      double nextFlick;
      float flickDir = 1.0F;

      void update(double now, java.util.Random rng, boolean asleep) {
         if (!asleep) {
            this.active = false;
         } else {
            if (!this.active) {
               this.active = true;
               this.from = this.to = rng.nextInt(2);
               this.sideFrom = this.sideTo = rng.nextBoolean() ? 1.0F : -1.0F;
               this.shiftStart = -100.0;
               this.nextShift = now + 20.0 + (double)(rng.nextFloat() * 25.0F);
               this.nextTwitch = now + 6.0 + (double)(rng.nextFloat() * 10.0F);
               this.nextFlick = now + 3.0 + (double)(rng.nextFloat() * 5.0F);
            }

            if (now >= this.nextShift && now - this.shiftStart > SLEEP_SHIFT_SECONDS) {
               this.from = this.to;
               this.sideFrom = this.sideTo;
               int next = rng.nextInt(SLEEP_POSES.length - 1);
               this.to = next >= this.to ? next + 1 : next;
               if (rng.nextFloat() < 0.3F) {
                  this.sideTo = -this.sideTo;
               }

               this.shiftStart = now;
               this.nextShift = now + 25.0 + (double)(rng.nextFloat() * 35.0F);
            }

            if (now >= this.nextTwitch) {
               this.twitchStart = now;
               this.nextTwitch = now + 8.0 + (double)(rng.nextFloat() * 18.0F);
            }

            if (now >= this.nextFlick) {
               this.flickStart = now;
               this.flickDir = rng.nextBoolean() ? 1.0F : -1.0F;
               this.nextFlick = now + 4.0 + (double)(rng.nextFloat() * 9.0F);
            }
         }
      }
   }

   /**
    * Applied over the sit pose: lying flat, curled up with the wings relaxed, breathing slowly. Blends
    * between sleeping positions when he shifts, with small dream twitches and a lazily moving tail.
    */
   static void sleep(BedrockModel m, SleepState s, double now, double time) {
      float k = smooth((float)((now - s.shiftStart) / SLEEP_SHIFT_SECONDS));
      float stir = (float)Math.sin(Math.PI * (double)k);
      float side = s.sideFrom + (s.sideTo - s.sideFrom) * k;
      float[][] a = SLEEP_POSES[s.from];
      float[][] b = SLEEP_POSES[s.to];
      float breath = (float)Math.sin(time * 2.0 * Math.PI / 5.5);
      float roll = SLEEP_BODY_ROLL[s.from] + (SLEEP_BODY_ROLL[s.to] - SLEEP_BODY_ROLL[s.from]) * k;
      pos(m, "Body3", 0.0F, -18.0F + 0.5F * breath + 0.8F * stir, 0.0F);
      set(m, "Body3", -1.5F * stir, 0.0F, side * roll + 2.0F * stir * (float)Math.sin(now * 2.1));
      set(m, "drogon3", -1.3F * breath, 0.0F, 0.0F);
      set(m, "Lowerbody", 0.0F, 0.0F, -0.5F * side * roll);
      float neckDrift = noise(time, 0.021, 0.037, 0.053);
      float tailLazy = noise(time + 31.0, 0.043, 0.067, 0.11);
      float tailLazyLate = noise(time + 29.5, 0.043, 0.067, 0.11);

      for (int i = 0; i < SLEEP_BONES.length; i++) {
         float pitch = a[i][0] + (b[i][0] - a[i][0]) * k;
         float yaw = (a[i][1] + (b[i][1] - a[i][1]) * k) * side;
         float rollI = (a[i][2] + (b[i][2] - a[i][2]) * k) * side;
         if (i < 5) {
            pitch += SLEEP_STIR_LIFT[i] * stir + (i == 0 ? -0.6F * breath : 0.2F * breath);
            yaw += 2.0F * neckDrift * side;
         } else if (i >= 7) {
            yaw += (i == 7 ? 2.5F * tailLazy : (i == 8 ? 4.0F * tailLazy : 6.0F * tailLazyLate)) * side;
         }

         set(m, SLEEP_BONES[i], pitch, yaw, rollI);
      }

      float twitch = pulse(now, s.twitchStart, 0.9, 0.15F);
      if (twitch > 0.0F) {
         add(m, "drogon2", 2.0F * twitch * (float)Math.sin(now * 31.0), 4.0F * twitch * (float)Math.sin(now * 23.0), 0.0F);
         add(m, "Neck4", 0.0F, 1.5F * twitch * (float)Math.sin(now * 19.0), 0.0F);
      }

      set(m, "jaw", twitch * 4.0F * Math.max(0.0F, (float)Math.sin(now * 17.0)), 0.0F, 0.0F);
      float flick = pulse(now, s.flickStart, 1.4, 0.2F);
      if (flick > 0.0F) {
         add(m, "Tail4", 0.0F, 8.0F * s.flickDir * flick, 0.0F);
         add(m, "Tail5", 0.0F, 18.0F * s.flickDir * flick, 0.0F);
      }

      for (int w = 0; w < 2; w++) {
         String wingSide = w == 0 ? "right" : "left";
         float mirror = w == 0 ? 1.0F : -1.0F;

         for (int j = 0; j < WING_JOINTS.length; j++) {
            float[] t = SLEEP_WING_TUCK[j];
            float lift = j == 0 ? 0.8F * breath + 6.0F * stir : 0.0F;
            add(m, wingSide + WING_JOINTS[j], t[0], mirror * t[1], mirror * (t[2] + lift));
         }
      }
   }

   /** 0..1..0 bump starting at start, lasting duration, rising over the first rise fraction. */
   private static float pulse(double now, double start, double duration, float rise) {
      double x = (now - start) / duration;
      if (x <= 0.0 || x >= 1.0) {
         return 0.0F;
      } else {
         return x < (double)rise ? smooth((float)(x / (double)rise)) : 1.0F - smooth((float)((x - (double)rise) / (1.0 - (double)rise)));
      }
   }

   // ------------------------------------------------------------------------------------ idle life

   /**
    * Continuous, non-repeating neck sway with a stabilised head, small head movements and deeper
    * breathing, added on top of the idle animation (which keeps its look/sniff/tail events).
    */
   static void idleLife(BedrockModel m, double time, double breathDeg, float w) {
      if (!(w <= 0.001F)) {
         float yaw1 = noise(time, 0.11, 0.173, 0.29);
         float yaw2 = noise(time - 0.4, 0.11, 0.173, 0.29);
         float yaw3 = noise(time - 0.8, 0.11, 0.173, 0.29);
         float pit1 = noise(time + 17.3, 0.083, 0.151, 0.237);
         float pit2 = noise(time + 16.8, 0.083, 0.151, 0.237);
         float pit3 = noise(time + 16.3, 0.083, 0.151, 0.237);
         float neckYaw = 4.0F * yaw1 + 3.0F * yaw2 + 2.5F * yaw3;
         float neckPitch = 2.2F * pit1 + 1.5F * pit2 + 1.2F * pit3;
         add(m, "Neck", w * 2.2F * pit1, w * 4.0F * yaw1, 0.0F);
         add(m, "Neck2", w * 1.5F * pit2, w * 3.0F * yaw2, 0.0F);
         add(m, "Neck4", w * 1.2F * pit3, w * 2.5F * yaw3, 0.0F);
         float microP = noise(time + 41.1, 0.37, 0.53, 0.71);
         float microY = noise(time + 63.7, 0.31, 0.47, 0.83);
         float microR = noise(time + 88.9, 0.23, 0.41, 0.61);
         add(m, "drogon2", w * (-0.4F * neckPitch + 1.6F * microP), w * (-0.45F * neckYaw + 2.2F * microY), w * 2.5F * microR);
         float breath = (float)Math.sin(Math.toRadians(breathDeg));
         float breathLate = (float)Math.sin(Math.toRadians(breathDeg) - 1.2);
         addPos(m, "Body3", 0.0F, w * 0.3F * breath, 0.0F);
         add(m, "drogon3", w * -0.6F * breath, 0.0F, 0.0F);
         add(m, "jaw", w * 1.2F * (0.5F + 0.5F * breathLate), 0.0F, 0.0F);
         float lazy = noise(time + 5.1, 0.07, 0.13, 0.19);
         float lazyLate = noise(time + 4.5, 0.07, 0.13, 0.19);
         add(m, "Tail4", 0.0F, w * 3.0F * lazy, 0.0F);
         add(m, "Tail5", 0.0F, w * 5.0F * lazyLate, 0.0F);
      }
   }

   // ------------------------------------------------------------------------------ take-off wind-up

   /**
    * Body during the wing beats before take-off: rears up the front, heaves with every beat and
    * crouches for the jump at the end. Additive, weighted by w.
    */
   static void takeoffPrep(BedrockModel m, float w, float progress, double phase, float downFrac) {
      if (!(w <= 0.001F)) {
         float beat = -FlightRig.stroke(phase - 0.1, downFrac);
         float crouch = smooth((progress - 0.8F) / 0.2F);
         float rear = smooth(progress / 0.35F);
         addPos(m, "Body3", 0.0F, w * (1.6F * beat - 1.0F - 2.5F * crouch), 0.0F);
         add(m, "Body3", w * (-9.0F * rear - 1.5F * beat), 0.0F, 0.0F);
         add(m, "Neck", w * (-8.0F * rear + 2.0F * beat), 0.0F, 0.0F);
         add(m, "Neck2", w * -2.0F * rear, 0.0F, 0.0F);
         add(m, "drogon2", w * (8.0F * rear - 2.0F * beat), 0.0F, 0.0F);
         add(m, "jaw", w * 6.0F * rear, 0.0F, 0.0F);
         add(m, "Tail", w * 5.0F * rear, 0.0F, 0.0F);
         add(m, "Tail2", w * 3.0F * rear, 0.0F, 0.0F);
      }
   }

   /**
    * Wing beats on the ground before take-off. Same joints and stroke timing as the flight rig, but the
    * shoulder never drops below horizontal and the hand barely folds on the up-stroke, so the long wings
    * do not cut into the ground next to him.
    */
   static void prepWings(BedrockModel m, double ph, float f, float d) {
      float s0 = FlightRig.stroke(ph, d);
      float s1 = FlightRig.stroke(ph - 0.07, d);
      float s2 = FlightRig.stroke(ph - 0.14, d);
      float up = FlightRig.upstroke(ph, d);
      float dn = FlightRig.downstroke(ph, d);
      float sz = f * (PREP_SHOULDER_MID + PREP_SHOULDER_SWING * s0);
      float sy = f * (-6.0F * dn + 8.0F * up);
      float sx = f * (5.0F * dn - 4.0F * up);
      float ez = f * PREP_WHIP * (48.0F * s1 - 42.0F * s0);
      float ey = f * 10.0F * FlightRig.upstroke(ph - 0.02, d);
      float wz = f * (PREP_WHIP * (54.0F * s2 - 48.0F * s1) - 6.0F * up);
      float wy = f * 12.0F * FlightRig.upstroke(ph - 0.06, d);
      float close = f * 0.3F * FlightRig.upstroke(ph - 0.05, d);
      FlightRig.wing(m, "right", 1.0F, sx, sy, sz, ey, ez, wy, wz, close, 0.0F);
      FlightRig.wing(m, "left", -1.0F, sx, sy, sz, ey, ez, wy, wz, close, 0.0F);
   }

   // -------------------------------------------------------------------------------------- helpers

   /** Smooth pseudo-random signal in [-1, 1] from three incommensurate sines (never visibly repeats). */
   static float noise(double t, double f1, double f2, double f3) {
      double v = Math.sin(t * 2.0 * Math.PI * f1) * 0.5 + Math.sin(t * 2.0 * Math.PI * f2 + 1.7) * 0.3 + Math.sin(t * 2.0 * Math.PI * f3 + 4.1) * 0.2;
      return (float)v;
   }

   static float smooth(float x) {
      x = Math.max(0.0F, Math.min(1.0F, x));
      return x * x * (3.0F - 2.0F * x);
   }

   private static void set(BedrockModel m, String name, float x, float y, float z) {
      ModelBone b = m.bone(name);
      if (b != null) {
         b.rotX = b.restRotX + (float)Math.toRadians((double)(-x));
         b.rotY = b.restRotY + (float)Math.toRadians((double)(-y));
         b.rotZ = b.restRotZ + (float)Math.toRadians((double)z);
      }
   }

   private static void add(BedrockModel m, String name, float x, float y, float z) {
      ModelBone b = m.bone(name);
      if (b != null) {
         b.rotX = b.rotX + (float)Math.toRadians((double)(-x));
         b.rotY = b.rotY + (float)Math.toRadians((double)(-y));
         b.rotZ = b.rotZ + (float)Math.toRadians((double)z);
      }
   }

   private static void pos(BedrockModel m, String name, float x, float y, float z) {
      ModelBone b = m.bone(name);
      if (b != null) {
         b.posX = x;
         b.posY = y;
         b.posZ = z;
      }
   }

   private static void addPos(BedrockModel m, String name, float x, float y, float z) {
      ModelBone b = m.bone(name);
      if (b != null) {
         b.posX += x;
         b.posY += y;
         b.posZ += z;
      }
   }
}
