package com.bloodwyrm.caraxes.client.anim;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Terrain-aware walking for Caraxes. He stands on four contacts, the claws at his wing wrists and his two hind
 * feet. Each contact is planted in the world and stays put while the body moves over it, then swings to its next
 * foothold in a lateral-sequence walk (left hind, left wing, right hind, right wing), like a bat or a pterosaur
 * walking on its folded wings.
 *
 * <p>Footholds are found on the real terrain, so each limb reaches up onto a ledge or down off it on its own, and
 * the body follows the feet: it pitches up when the wing claws are higher than the hind feet, rolls towards the
 * lower side and rises or sinks smoothly with the ground (vanilla's instant step-up is hidden). IK then bends each
 * limb so the contact really touches its foothold. Everything runs on the client after the animation clips.
 */
public final class LocomotionRig {
   /** Height of the walkable top surface at (x, z), searching down from a little above y; NaN if there is none. */
   public interface Terrain {
      double surface(double x, double y, double z);
   }

   /** World inputs for one frame. */
   public static final class Frame {
      /** Interpolated entity position and body yaw. */
      public double x;
      public double y;
      public double z;
      public float yaw;
      /** Horizontal velocity, blocks per second. */
      public double vx;
      public double vz;
      /** Body turn rate, degrees per second. */
      public float yawRate;
      public boolean inWater;
   }

   static final int RW = 0;
   static final int LW = 1;
   static final int RH = 2;
   static final int LH = 3;
   /** Lateral sequence: left hind, left wing, right hind, right wing, a quarter stride apart. */
   private static final float[] PHASE = new float[]{0.75F, 0.25F, 0.5F, 0.0F};
   private static final String[] STANCE_BONES = new String[]{
      "rightwing2", "rightwing4", "rightwing9", "leftwing2", "leftwing4", "leftwing9",
      "Legright", "Legright2", "Legright3", "Legright4", "Legleft", "Legleft2", "Legleft3", "Legleft4"
   };
   private static final String[] TAIL = new String[]{"Tail", "Tail2", "Tail3", "Tail4", "Tail5"};

   private LocomotionRig() {
   }

   static final class Limb {
      final boolean front;
      LimbIK ik;
      /** Planted contact (world). */
      double px;
      double py;
      double pz;
      boolean planted;
      boolean swinging;
      double sx;
      double sy;
      double sz;
      double tx;
      double ty;
      double tz;
      float swingT;
      float swingDur;
      float lift;
      boolean settle;
      /** Phase of the stride at which this limb last lifted off (moving gait). */
      int lastCycle = Integer.MIN_VALUE;
      float weight;
      /** Current IK target for the main contact (world), the heel/wrist follows it. */
      double cx;
      double cy;
      double cz;
      /** Contact height above its foothold the animation asks for (lifted by the pose, e.g. sitting). */
      float animLift;

      Limb(boolean front) {
         this.front = front;
      }
   }

   public static final class State {
      final Limb[] limbs = new Limb[]{new Limb(true), new Limb(true), new Limb(false), new Limb(false)};
      BedrockModel built;
      boolean primed;
      /** Stride phase (strides). */
      public double phase;
      boolean moving;
      double lastTime = -1.0;
      float speed;
      float stride = 3.2F;
      double bodyY = Double.NaN;
      float bodyPitch;
      float bodyRoll;
      float groundWeight;
      float[] stance = new float[0];
      final Vector3f[] contacts = new Vector3f[]{new Vector3f(), new Vector3f()};
      final Vector3f[] targets = new Vector3f[]{new Vector3f(), new Vector3f()};
      final float[] weights = new float[2];
      final Matrix4f root = new Matrix4f();
      final Matrix4f base = new Matrix4f();
      /** For the debug overlay in the preview tool. */
      public final double[][] debugTargets = new double[4][3];

      public String describe() {
         StringBuilder sb = new StringBuilder(String.format("phase %.2f %s v=%.1f", this.phase, this.moving ? "moving" : "standing", this.speed));

         for (Limb l : this.limbs) {
            sb.append(l.swinging ? " S" : (l.planted ? " P" : " -")).append(String.format("%.2f", l.weight));
         }

         return sb.toString();
      }
   }

   // ------------------------------------------------------------------------------------------ setup

   private static void build(State st, BedrockModel m) {
      st.built = m;
      st.limbs[RW].ik = wing(m, "right", 1.0F);
      st.limbs[LW].ik = wing(m, "left", -1.0F);
      st.limbs[RH].ik = leg(m, "right", 1.0F, 38.1003F);
      st.limbs[LH].ik = leg(m, "left", -1.0F, 36.1003F);
   }

   /** Shoulder, elbow and wrist; the contact is the thumb claw at the wrist, the wrist itself keeps its angle. */
   private static LimbIK wing(BedrockModel m, String side, float mirror) {
      return new LimbIK.Builder(m)
         .bone(side + "wing2").axis(0, 3.0F, -40.0F, 40.0F).axis(1, 1.2F, -45.0F, 45.0F).axis(2, 0.8F, -50.0F, 50.0F)
         .bone(side + "wing3")
         .bone(side + "wing4").axis(1, 1.5F, -50.0F, 50.0F).axis(2, 1.0F, -60.0F, 60.0F)
         .bone(side + "wing8")
         .bone(side + "wing9").axis(0, 6.0F, -30.0F, 30.0F).axis(1, 6.0F, -30.0F, 30.0F).axis(2, 4.0F, -40.0F, 40.0F)
         .point(mirror * 128.0F, 35.75F, -34.0F)
         .bone(side + "wing14")
         .point(mirror * 127.0F, 35.75F, -50.0F)
         .build();
   }

   /** Hip, knee, ankle and foot in the leg's plane plus a little hip yaw/roll; contacts are toe tip and heel. */
   private static LimbIK leg(BedrockModel m, String side, float mirror, float hipZ) {
      float zOff = hipZ - 38.1003F;
      return new LimbIK.Builder(m)
         .bone("Leg" + side).axis(0, 0.4F, -80.0F, 80.0F).axis(1, 4.0F, -20.0F, 20.0F).axis(2, 3.0F, -25.0F, 25.0F)
         .bone("Leg" + side + "2").axis(0, 0.4F, -90.0F, 90.0F)
         .bone("Leg" + side + "3").axis(0, 0.6F, -90.0F, 90.0F)
         .bone("Leg" + side + "4").axis(0, 0.8F, -80.0F, 80.0F)
         .point(mirror * 8.5F, -0.54F, 43.0F + zOff)
         .point(mirror * 8.5F, -0.54F, 29.0F + zOff)
         .build();
   }

   /** Limb bones' rotations, so the walk clip can use the idle stance for them (the clip's own swing slides). */
   static float[] captureStance(BedrockModel m, float[] out) {
      if (out.length != STANCE_BONES.length * 3) {
         out = new float[STANCE_BONES.length * 3];
      }

      for (int i = 0; i < STANCE_BONES.length; i++) {
         ModelBone b = m.bone(STANCE_BONES[i]);
         if (b != null) {
            out[i * 3] = b.rotX;
            out[i * 3 + 1] = b.rotY;
            out[i * 3 + 2] = b.rotZ;
         }
      }

      return out;
   }

   static void restoreStance(BedrockModel m, float[] saved) {
      if (saved.length == STANCE_BONES.length * 3) {
         for (int i = 0; i < STANCE_BONES.length; i++) {
            ModelBone b = m.bone(STANCE_BONES[i]);
            if (b != null) {
               b.rotX = saved[i * 3];
               b.rotY = saved[i * 3 + 1];
               b.rotZ = saved[i * 3 + 2];
            }
         }
      }
   }

   // ------------------------------------------------------------------------------------------ frame

   /**
    * Plants the feet and fits the body to the terrain. Call after the animation (and the wing shaping) for this
    * frame, before anything that reads the final pose (tail on the ground, seat, mouth).
    */
   public static void apply(BedrockModel m, CaraxesAnimator.State anim, Frame f, Terrain terrain, double now) {
      State st = anim.loco;
      if (st.built != m) {
         build(st, m);
      }

      for (Limb l : st.limbs) {
         if (l.ik == null) {
            return;
         }
      }

      float dt = st.lastTime < 0.0 ? 0.0F : (float)Math.max(0.0, Math.min(0.1, now - st.lastTime));
      st.lastTime = now;
      float groundTarget = f.inWater ? 0.0F : anim.groundStanceWeight();
      st.groundWeight = groundTarget;
      if (groundTarget <= 0.001F) {
         st.primed = false;

         for (Limb l : st.limbs) {
            l.planted = false;
            l.swinging = false;
            l.weight = 0.0F;
         }

         st.bodyPitch = 0.0F;
         st.bodyRoll = 0.0F;
         st.bodyY = Double.NaN;
         return;
      }

      float yawR = f.yaw * (float)(Math.PI / 180.0);
      // body frame in the world: forward and the frame's +x ("left" at yaw 0, as in FlightControl)
      double fx = -Math.sin(yawR);
      double fz = Math.cos(yawR);
      double lx = Math.cos(yawR);
      double lz = Math.sin(yawR);
      double vx = f.vx;
      double vz = f.vz;
      float speed = (float)Math.sqrt(vx * vx + vz * vz);
      st.speed = RigMath.approach(st.speed, speed, dt, 0.25F);
      float turn = Math.abs(f.yawRate) * (float)(Math.PI / 180.0);
      float effective = st.speed + turn * 5.0F;
      st.stride = 3.0F + 0.3F * Math.min(10.0F, st.speed);
      float cadence = Math.min(1.9F, effective / st.stride);
      if (st.moving ? effective < 0.25F : effective > 0.45F) {
         st.moving = !st.moving;
      }

      float duty = 0.76F - 0.03F * Math.min(7.0F, st.speed);

      // Where the animation puts each contact this frame (entity frame), before any correction.
      RigMath.entityToModel(st.base, f.yaw, 0.0F, 0.0F);
      float[] homeX = new float[4];
      float[] homeY = new float[4];
      float[] homeZ = new float[4];
      float[] subX = new float[4];
      float[] subY = new float[4];
      float[] subZ = new float[4];

      for (int i = 0; i < 4; i++) {
         Limb l = st.limbs[i];
         rootOf(st.base, l.ik, st.root);
         l.ik.contacts(st.root, st.contacts);
         // main contact: claw for the wings, toe for the legs; second: wrist / heel
         Vector3f main = st.contacts[1];
         Vector3f sub = st.contacts[0];
         homeX[i] = main.x;
         homeY[i] = main.y;
         homeZ[i] = main.z;
         subX[i] = sub.x - main.x;
         subY[i] = sub.y - main.y;
         subZ[i] = sub.z - main.z;
      }

      for (int i = 0; i < 4; i++) {
         Limb l = st.limbs[i];
         double hx = f.x + homeX[i];
         double hz = f.z + homeZ[i];
         double hy = f.y + homeY[i];
         double ground = surface(terrain, hx, f.y, hz, l.front);
         // The pose may hold a contact above the ground on purpose (sitting, sleeping, the landing): let it.
         float lifted = homeY[i];
         l.animLift = RigMath.approach(l.animLift, lifted, dt, 0.08F);
         float engage = 1.0F - RigMath.smooth((l.animLift - (l.front ? 0.9F : 0.5F)) / 0.7F);
         engage *= anim.limbEngage(i < 2);
         if (!st.primed || !l.planted && !l.swinging) {
            if (engage > 0.05F && !Double.isNaN(ground)) {
               if (!st.primed && anim.limbEngage(i < 2) > 0.9F) {
                  plant(l, hx, ground, hz);
               } else {
                  // touch down from wherever the animation has the contact now
                  startSwing(l, hx, hy, hz, hx, ground, hz, 0.32F, l.front ? 0.35F : 0.2F, false);
               }
            } else {
               l.cx = hx;
               l.cy = hy;
               l.cz = hz;
            }
         }

         // lead the foothold so the foot lands ahead of its home and passes behind it during stance
         double lead = Math.min((double)(st.stride * 0.45F), (double)st.speed * (double)(duty / Math.max(0.2F, cadence)) * 0.5);
         double sp = Math.max(1.0E-4, (double)st.speed);
         double tx = hx + (st.moving ? vx / sp * lead : 0.0);
         double tz = hz + (st.moving ? vz / sp * lead : 0.0);
         if (l.swinging) {
            if (!l.settle && l.swingT < 0.75F) {
               double gy = surface(terrain, tx, f.y, tz, l.front);
               if (!Double.isNaN(gy)) {
                  l.tx = tx;
                  l.tz = tz;
                  l.ty = gy;
               }
            }

            l.swingT += dt / Math.max(0.05F, l.swingDur);
            if (l.swingT >= 1.0F) {
               plant(l, l.tx, l.ty, l.tz);
            }
         } else if (l.planted && engage > 0.05F) {
            double ex = l.px - hx;
            double ez = l.pz - hz;
            double err = Math.sqrt(ex * ex + ez * ez);
            double gyHome = Double.isNaN(ground) ? l.py : ground;
            boolean step = false;
            float dur = 0.0F;
            if (st.moving) {
               double u = st.phase + (double)PHASE[i];
               int cycle = (int)Math.floor(u);
               double frac = u - (double)cycle;
               if (frac >= (double)duty && cycle != l.lastCycle) {
                  l.lastCycle = cycle;
                  step = true;
                  dur = (1.0F - duty) / Math.max(0.3F, cadence);
               }
            } else if (!anySwinging(st) && (err > (double)(l.front ? 1.3F : 0.8F) || Math.abs(l.py - gyHome) > 0.45)) {
               step = mostDisplaced(st, i, homeX, homeZ, f);
               dur = l.front ? 0.5F : 0.42F;
            }

            // never let a planted foot be dragged further than the limb can reach: give up the hold
            if (!step && err > (double)(l.front ? 4.5F : 2.4F)) {
               step = true;
               dur = 0.3F;
            }

            if (step) {
               double gy = surface(terrain, tx, f.y, tz, l.front);
               if (Double.isNaN(gy)) {
                  gy = gyHome;
               }

               float lift = (l.front ? 0.85F : 0.5F) + 0.06F * st.speed;
               startSwing(l, l.px, l.py, l.pz, tx, gy, tz, dur, lift, !st.moving);
            }
         }

         if (l.planted) {
            l.cx = l.px;
            l.cy = l.py;
            l.cz = l.pz;
         } else if (l.swinging) {
            float s = Math.min(1.0F, l.swingT);
            float h = RigMath.smooth(s);
            // rise first, then travel, so the claw clears a ledge before it moves over it
            float v = RigMath.smooth(Math.min(1.0F, Math.max(0.0F, s * 1.5F - 0.15F)));
            double top = Math.max(l.sy, l.ty);
            double arc = Math.sin(Math.PI * (double)s) * (double)l.lift;
            l.cx = l.sx + (l.tx - l.sx) * (double)h;
            l.cz = l.sz + (l.tz - l.sz) * (double)h;
            double base = l.ty > l.sy ? l.sy + (top - l.sy) * (double)v : l.sy + (l.ty - l.sy) * (double)RigMath.smooth(Math.max(0.0F, s * 1.3F - 0.3F));
            l.cy = base + arc;
         }

         float wTarget = (l.planted || l.swinging) ? engage : 0.0F;
         l.weight = RigMath.approach(l.weight, wTarget, dt, wTarget > l.weight ? 0.12F : 0.2F);
         st.debugTargets[i][0] = l.cx;
         st.debugTargets[i][1] = l.cy;
         st.debugTargets[i][2] = l.cz;
      }

      if (st.moving) {
         st.phase += (double)(cadence * dt);
      }

      if (st.phase > 10000.0) {
         st.phase -= 10000.0;

         for (Limb l : st.limbs) {
            l.lastCycle -= 10000;
         }
      }

      st.primed = true;

      // ---- body follows the feet
      float gw = RigMath.smooth(groundTarget);
      double front = 0.0;
      double hind = 0.0;
      float wf = 0.0F;
      float wh = 0.0F;
      double leftF = 0.0;
      double rightF = 0.0;

      for (int i = 0; i < 4; i++) {
         Limb l = st.limbs[i];
         // contact height minus the pose's own lift = the foothold height under it
         double foothold = l.weight > 0.01F ? l.cy - (l.swinging ? Math.sin(Math.PI * Math.min(1.0F, l.swingT)) * l.lift : 0.0) : f.y;
         double hgt = (double)l.weight * foothold + (double)(1.0F - l.weight) * f.y;
         if (l.front) {
            front += hgt;
            wf++;
            if (i == RW) {
               rightF = hgt;
            } else {
               leftF = hgt;
            }
         } else {
            hind += hgt;
            wh++;
         }
      }

      front /= (double)wf;
      hind /= (double)wh;
      float span = Math.max(4.0F, (homeZ[RW] + homeZ[LW]) * 0.5F - (homeZ[RH] + homeZ[LH]) * 0.5F);
      float pitchT = (float)Math.toDegrees(Math.atan2(front - hind, (double)span));
      pitchT = Math.max(-35.0F, Math.min(35.0F, pitchT));
      float wingSpan = (float)Math.max(6.0, Math.abs((double)(homeX[LW] - homeX[RW])));
      float rollT = (float)Math.toDegrees(Math.atan2(leftF - rightF, (double)wingSpan));
      rollT = Math.max(-10.0F, Math.min(10.0F, rollT));
      double midT = hind + (front - hind) * 0.5;
      if (Double.isNaN(st.bodyY)) {
         st.bodyY = midT;
      }

      st.bodyY = RigMath.approach(st.bodyY, midT, dt, midT > st.bodyY ? 0.16F : 0.12F);
      st.bodyPitch = RigMath.approach(st.bodyPitch, pitchT, dt, 0.22F);
      st.bodyRoll = RigMath.approach(st.bodyRoll, rollT, dt, 0.3F);
      ModelBone body = m.bone("Body3");
      if (body != null) {
         float offY = (float)(st.bodyY - f.y) * 16.0F / RigMath.MODEL_SCALE;
         body.posY += gw * offY;
         body.rotX += gw * (float)Math.toRadians((double)st.bodyPitch);
         body.rotZ += gw * (float)Math.toRadians((double)(-st.bodyRoll));
         // keep the head looking ahead instead of at the sky or the ground
         addX(m, "Neck", 0.35F * gw * st.bodyPitch);
         addX(m, "Neck2", 0.2F * gw * st.bodyPitch);
         addX(m, "drogon2", 0.25F * gw * st.bodyPitch);
      }

      walkLife(m, st, anim.walkWeight() * gw, now);
      headClearance(m, st, f, terrain, gw);

      // ---- IK: bend each limb onto its contact
      RigMath.entityToModel(st.base, f.yaw, 0.0F, 0.0F);

      for (int i = 0; i < 4; i++) {
         Limb l = st.limbs[i];
         if (l.weight > 0.001F) {
            rootOf(st.base, l.ik, st.root);
            l.ik.contacts(st.root, st.contacts);
            float cx = (float)(l.cx - f.x);
            float cy = (float)(l.cy - f.y);
            float cz = (float)(l.cz - f.z);
            // main contact (index 1) on the target; the wrist/heel keeps the offset the pose gives it,
            // but a hind heel never goes below the ground under it
            st.targets[1].set(cx, cy, cz);
            float hx = cx + subX[i];
            float hz = cz + subZ[i];
            float hy = cy + subY[i];
            if (!l.front) {
               double heelGround = surface(terrain, f.x + (double)hx, l.cy, f.z + (double)hz, false);
               float swingHeel = l.swinging ? 0.5F * (float)Math.sin(Math.PI * Math.min(1.0F, l.swingT * 1.4F)) * l.lift : 0.0F;
               if (!Double.isNaN(heelGround)) {
                  hy = Math.max(cy - 0.6F, Math.min(cy + 0.6F, (float)(heelGround - f.y)));
               } else {
                  hy = cy;
               }

               hy += swingHeel;
            }

            st.targets[0].set(hx, hy, hz);
            st.weights[0] = l.front ? 0.25F : 0.6F;
            st.weights[1] = 1.0F;
            l.ik.solve(st.root, st.targets, st.weights, gw * l.weight, 10);
         }
      }
   }

   /**
    * Keeps the chin above the ground under it (low poses, the landing's head dip, walking down off a ledge):
    * the neck root lifts just enough, the head joint gives the rest back so he still looks ahead.
    */
   private static void headClearance(BedrockModel m, State st, Frame f, Terrain terrain, float gw) {
      ModelBone head = m.bone("drogon2");
      ModelBone neck = m.bone("Neck");
      if (head != null && neck != null && gw > 0.01F) {
         for (int pass = 0; pass < 2; pass++) {
            RigMath.entityToModel(st.root, f.yaw, 0.0F, 0.0F);
            RigMath.applyChain(st.root, head);
            Vector3f chin = st.root.transformPosition(0.0F, 31.0F / 16.0F, -114.0F / 16.0F, new Vector3f());
            RigMath.entityToModel(st.root, f.yaw, 0.0F, 0.0F);
            RigMath.applyChain(st.root, neck);
            Vector3f root = st.root.transformPosition(neck.pivotX / 16.0F, neck.pivotY / 16.0F, neck.pivotZ / 16.0F, new Vector3f());
            double ground = terrain.surface(f.x + (double)chin.x, f.y + (double)Math.max(chin.y, root.y) + 1.0, f.z + (double)chin.z);
            if (Double.isNaN(ground)) {
               return;
            }

            double need = ground + 0.45 - (f.y + (double)chin.y);
            if (need <= 0.02) {
               return;
            }

            double dx = (double)(chin.x - root.x);
            double dz = (double)(chin.z - root.z);
            double reach = Math.max(4.0, Math.sqrt(dx * dx + dz * dz));
            float lift = (float)Math.atan2(need, reach) * gw;
            neck.rotX += lift;
            head.rotX -= 0.5F * lift;
         }
      }
   }

   /** World transform of the chain root's parent. */
   private static void rootOf(Matrix4f base, LimbIK ik, Matrix4f out) {
      out.set(base);
      RigMath.applyChain(out, ik.chain[0].parent);
   }

   private static double surface(Terrain terrain, double x, double y, double z, boolean front) {
      // high enough to find the top of a wall he can scramble up (4 blocks)
      return terrain.surface(x, y + (front ? 5.0 : 4.6), z);
   }

   private static void plant(Limb l, double x, double y, double z) {
      l.px = x;
      l.py = y;
      l.pz = z;
      l.planted = true;
      l.swinging = false;
      l.settle = false;
      l.cx = x;
      l.cy = y;
      l.cz = z;
   }

   private static void startSwing(Limb l, double sx, double sy, double sz, double tx, double ty, double tz, float dur, float lift, boolean settle) {
      l.sx = sx;
      l.sy = sy;
      l.sz = sz;
      l.tx = tx;
      l.ty = ty;
      l.tz = tz;
      l.swingT = 0.0F;
      l.swingDur = dur;
      l.lift = lift + (float)Math.max(0.0, ty - sy) * 0.35F;
      l.swinging = true;
      l.planted = false;
      l.settle = settle;
   }

   private static boolean anySwinging(State st) {
      for (Limb l : st.limbs) {
         if (l.swinging) {
            return true;
         }
      }

      return false;
   }

   /** While standing, only the most displaced foot steps, one at a time. */
   private static boolean mostDisplaced(State st, int index, float[] homeX, float[] homeZ, Frame f) {
      double best = -1.0;
      int bestI = -1;

      for (int i = 0; i < 4; i++) {
         Limb l = st.limbs[i];
         if (l.planted) {
            double ex = l.px - (f.x + (double)homeX[i]);
            double ez = l.pz - (f.z + (double)homeZ[i]);
            double e = Math.sqrt(ex * ex + ez * ez) / (l.front ? 1.3 : 0.8);
            if (e > best) {
               best = e;
               bestI = i;
            }
         }
      }

      return bestI == index;
   }

   /**
    * The rest of the body while walking: weight rolls onto the planted side, the chest dips as each wing claw
    * takes the weight, the neck counter-sways so the head stays steady and a slow wave runs down the tail.
    */
   private static void walkLife(BedrockModel m, State st, float w, double now) {
      if (w > 0.001F) {
         float pace = Math.min(1.0F, st.speed / 3.0F);
         w *= 0.35F + 0.65F * pace;
         float tw = (float)(2.0 * Math.PI * st.phase);
         ModelBone body = m.bone("Body3");
         if (body != null) {
            body.posY += w * (-0.9F * (0.5F + 0.5F * (float)Math.cos(2.0F * tw + 0.9F)));
            body.rotZ += w * (float)Math.toRadians(2.2 * Math.sin((double)tw));
            body.rotY += w * (float)Math.toRadians(1.6 * Math.sin((double)tw + 0.4));
            body.rotX += w * (float)Math.toRadians(0.8 * Math.cos(2.0 * (double)tw));
         }

         addY(m, "Neck", -w * 3.0F * (float)Math.sin((double)tw - 0.3));
         addY(m, "Neck2", -w * 1.5F * (float)Math.sin((double)tw - 0.7));
         addY(m, "drogon2", w * 2.8F * (float)Math.sin((double)tw - 0.5));
         addX(m, "Neck", w * 1.2F * (float)Math.cos(2.0F * tw + 0.4F));
         addX(m, "drogon2", -w * 1.0F * (float)Math.cos(2.0F * tw + 0.4F));

         for (int i = 0; i < TAIL.length; i++) {
            addY(m, TAIL[i], w * (2.0F + 1.4F * (float)i) * (float)Math.sin((double)tw - 0.9 - 0.55 * (double)i));
         }
      }
   }

   /** Adds degrees about X using the animation convention (positive = nose/limb down, like the JSON). */
   private static void addX(BedrockModel m, String name, float deg) {
      ModelBone b = m.bone(name);
      if (b != null) {
         b.rotX -= (float)Math.toRadians((double)deg);
      }
   }

   private static void addY(BedrockModel m, String name, float deg) {
      ModelBone b = m.bone(name);
      if (b != null) {
         b.rotY -= (float)Math.toRadians((double)deg);
      }
   }
}
