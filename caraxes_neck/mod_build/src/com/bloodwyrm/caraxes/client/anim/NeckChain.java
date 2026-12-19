package com.bloodwyrm.caraxes.client.anim;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import com.bloodwyrm.caraxes.entity.ai.DragonAction;
import com.bloodwyrm.caraxes.entity.ai.Mood;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Drives Caraxes's 12-segment neck.
 *
 * Step 1 spreads whatever the clips and rigs wrote into the four legacy control
 * bones (Neck, Neck3, Neck2, Neck4) smoothly over all twelve segments, so every
 * existing animation keeps its overall shape but bends as one continuous curve.
 *
 * Step 2 layers serpentine motion on top: a slow travelling S-wave with a
 * stabilised head, a mood-driven posture (relaxed swan curve, raised alert
 * neck, coiled cobra threat), a coil-and-thrust screech for roars, a coiled
 * hiss for warnings, a coiled strike for bites, whip waves for shaking prey,
 * a steadied neck while breathing fire and slow breathing waves while asleep.
 *
 * Models without the NeckSeg bones (every other dragon) are left untouched.
 */
public final class NeckChain {
   static final String[] SEG = new String[]{
      "Neck", "NeckSeg1", "NeckSeg2", "Neck3", "NeckSeg4", "NeckSeg5", "Neck2", "NeckSeg7", "NeckSeg8", "Neck4", "NeckSeg10", "NeckSeg11"
   };
   static final String[] CTRL = new String[]{"Neck", "Neck3", "Neck2", "Neck4"};
   // Where each legacy control bone bent the old 4-bone neck, as a fraction of its length.
   static final float[] CA = new float[]{0.0F, 0.175F, 0.352F, 0.659F};
   static final float[] CB = new float[]{0.175F, 0.352F, 0.659F, 1.0F};
   private static final float D2R = (float)(Math.PI / 180.0);
   static float BOW_RISE = Float.parseFloat(System.getProperty("bow.rise", "54"));
   static float BOW_CURL = Float.parseFloat(System.getProperty("bow.curl", "135"));
   static float CURL_A = Float.parseFloat(System.getProperty("bow.ca", "0.1"));
   static float CURL_B = Float.parseFloat(System.getProperty("bow.cb", "0.55"));
   static float BOW_HEAD = Float.parseFloat(System.getProperty("bow.head", "38"));
   private static final Map<BedrockModel, NeckChain.Rig> RIGS = new WeakHashMap<>();
   private static final Map<Object, NeckChain.Live> LIVE = new WeakHashMap<>();

   private NeckChain() {
   }

   public static void apply(CaraxesEntity entity, BedrockModel model, AnimInput in) {
      if (entity == null || model == null || in == null || !(entity.clientAnimationState instanceof CaraxesAnimator.State st)) {
         return;
      }
      NeckChain.Rig rig = rig(model);
      if (rig == null) {
         return;
      }
      NeckChain.Live live = LIVE.computeIfAbsent(st, k -> new NeckChain.Live(entity.m_19879_()));
      double now = (double)((float)in.tickCount + in.partialTicks) / 20.0;
      float dt = live.last < 0.0 ? 0.0F : (float)Math.max(0.0, Math.min(0.25, now - live.last));
      live.last = now;
      Mood mood = entity.getMood();
      apply(rig, live, st, in, mood, now, dt);
   }

   static void apply(NeckChain.Rig rig, NeckChain.Live live, CaraxesAnimator.State st, AnimInput in, Mood mood, double now, float dt) {
      int n = rig.seg.length;
      float ground = 0.0F;
      float air = 0.0F;
      float sleep = 0.0F;
      float walk = 0.0F;
      for (CaraxesAnimator.Layer l : st.layers.values()) {
         if ("air".equals(l.name)) {
            air += l.eff;
         } else if ("sleep".equals(l.name)) {
            sleep += l.eff;
         } else if ("walk".equals(l.name)) {
            walk += l.eff;
            ground += l.eff;
         } else {
            ground += l.eff;
         }
      }
      ground = clamp01(ground);
      air = clamp01(air);
      sleep = clamp01(Math.max(sleep, in.asleep ? 1.0F : 0.0F));
      walk = clamp01(walk);
      float roar = st.roarW;
      float fire = st.fireW;
      float bite = st.biteW;
      DragonAction act = DragonAction.byId(st.biteAction);
      float bt = st.biteAge;
      float rt = st.roarAge;

      // ---- roar timing (matches the 3.5 s roar clip) ----
      float rCoil = roar * pulse(0.0F, 0.28F, 0.42F, 0.72F, rt);
      float rThrust = roar * pulse(0.42F, 0.8F, 2.6F, 3.3F, rt);
      float rHold = roar * smooth(0.75F, 1.0F, rt) * (1.0F - smooth(2.5F, 3.1F, rt));

      // ---- step 1: spread the legacy control rotations over the chain ----
      float ext = clamp01(0.45F * rThrust);
      float[] cx = new float[4];
      float[] cy = new float[4];
      float[] cz = new float[4];
      for (int c = 0; c < 4; c++) {
         ModelBone b = rig.ctrl[c];
         cx[c] = (b.rotX - b.restRotX) * (1.0F - ext);
         cy[c] = b.rotY - b.restRotY;
         cz[c] = b.rotZ - b.restRotZ;
         b.rotX = b.restRotX;
         b.rotY = b.restRotY;
         b.rotZ = b.restRotZ;
      }
      for (int j = 0; j < n; j++) {
         ModelBone b = rig.seg[j];
         float ax = 0.0F;
         float ay = 0.0F;
         float az = 0.0F;
         for (int c = 0; c < 4; c++) {
            float w = rig.w[c][j];
            ax += w * cx[c];
            ay += w * cy[c];
            az += w * cz[c];
         }
         b.rotX += ax;
         b.rotY += ay;
      }
      if (rig.head != null) {
         rig.head.rotZ += cz[0] + cz[1] + cz[2] + cz[3];
      }

      // ---- step 2: mood-driven posture targets ----
      float tArch;
      float tCoil;
      float tAmp;
      float tFreq;
      float tDip;
      switch (mood == null ? Mood.RELAXED : mood) {
         case CURIOUS:
            tArch = 0.8F; tCoil = 0.15F; tAmp = 1.15F; tFreq = 0.2F; tDip = 0.0F;
            break;
         case ALERT:
            tArch = 1.1F; tCoil = 0.25F; tAmp = 0.75F; tFreq = 0.22F; tDip = 0.0F;
            break;
         case IRRITATED:
            tArch = 1.05F; tCoil = 0.5F; tAmp = 1.3F; tFreq = 0.3F; tDip = 0.25F;
            break;
         case ANGRY:
            tArch = 1.25F; tCoil = 0.85F; tAmp = 1.5F; tFreq = 0.38F; tDip = 0.5F;
            break;
         case DEFENSIVE:
            tArch = 1.15F; tCoil = 0.7F; tAmp = 1.2F; tFreq = 0.32F; tDip = 0.4F;
            break;
         case FRIGHTENED:
            tArch = 0.2F; tCoil = 0.65F; tAmp = 1.4F; tFreq = 0.45F; tDip = 0.6F;
            break;
         case EXHAUSTED:
            tArch = -0.45F; tCoil = 0.0F; tAmp = 0.5F; tFreq = 0.1F; tDip = 0.0F;
            break;
         default:
            tArch = 0.55F; tCoil = 0.0F; tAmp = 1.0F; tFreq = 0.15F; tDip = 0.0F;
      }
      float k = dt <= 0.0F ? 1.0F : 1.0F - (float)Math.exp(-dt / 0.9F);
      live.arch += (tArch - live.arch) * k;
      live.coil += (tCoil - live.coil) * k;
      live.amp += (tAmp - live.amp) * k;
      live.freq += (tFreq - live.freq) * k;
      live.dip += (tDip - live.dip) * k;
      float freq = live.freq * (1.0F + 1.4F * walk) + 0.1F * air;
      live.phase += Math.PI * 2.0 * (double)freq * (double)dt;
      live.phase2 += Math.PI * 2.0 * (double)(freq * 0.71F) * (double)dt;

      float[] px = new float[n];
      float[] py = new float[n];
      float[] pz = new float[n];
      float stabX = 0.0F;
      float stabY = 0.0F;

      // bow: exploring or sizing up something dangerous, he lifts the neck into a high
      // arch and peers down at it from above, cocking his head from side to side
      float bowT = mood == Mood.CURIOUS || mood == Mood.ALERT ? 1.0F : 0.0F;
      bowT *= ground * (1.0F - sleep) * (1.0F - 0.45F * walk);
      float kb = dt <= 0.0F ? 1.0F : 1.0F - (float)Math.exp(-dt / 1.1F);
      live.bow += (bowT - live.bow) * kb;
      live.wary += ((mood == Mood.ALERT ? 1.0F : 0.0F) - live.wary) * kb;
      float bow = live.bow * (1.0F - fire) * (1.0F - bite) * (1.0F - roar);

      // posture: swan arch (zero-sum along the chain, so the head keeps its aim)
      float poseW = ground * (1.0F - sleep) * (1.0F - 0.8F * fire) * (1.0F - 0.7F * roar) * (1.0F - bow);
      float arch = live.arch * poseW;
      float coil = clamp01(live.coil * poseW + 0.9F * rCoil + 0.35F * live.wary * bow);
      for (int j = 0; j < n; j++) {
         float s = (float)j / (float)(n - 1);
         float a = (float)Math.cos(Math.PI * (double)s);
         float c = rig.coilProfile[j];
         px[j] += -4.5F * arch * a;
         // coiled threat pose: lateral S plus a vertical fold, both zero-sum
         py[j] += 7.0F * coil * c * live.side;
         px[j] += -3.0F * coil * c;
      }
      // threatened dragons carry the head low and forward
      float dip = live.dip * poseW;
      if (rig.head != null) {
         addDeg(rig.head, 8.0F * dip, 0.0F, 0.0F);
      }

      if (bow > 0.001F) {
         float wary = live.wary;
         double t = now + (double)live.side * 2.3;
         // every few seconds he reaches in for a closer look, then draws back up
         float reach = (float)Math.pow(Math.max(0.0, Math.sin(t * Math.PI * 2.0 * 0.16)), 2.0) * (1.0F - 0.6F * wary);
         float rise = -(BOW_RISE + 10.0F * wary) * (1.0F + 0.06F * reach);
         float curl = (BOW_CURL - 30.0F * wary) * (1.0F - 0.16F * reach);
         float sway = (float)Math.sin(t * Math.PI * 2.0 * 0.085);
         for (int j = 0; j < n; j++) {
            px[j] += bow * (rise * rig.riseW[j] + curl * rig.curlW[j]);
            // the head drifts sideways while the arch keeps it aimed at the target
            py[j] += bow * 5.0F * sway * rig.shift[j];
         }
         if (rig.head != null) {
            float cock = (float)Math.tanh(2.2 * Math.sin(t * Math.PI * 2.0 * 0.12 + 1.3));
            float sniff = 1.4F * reach * (float)Math.sin(t * Math.PI * 2.0 * 2.6);
            addDeg(rig.head, bow * (-(BOW_HEAD - 10.0F * wary) + 7.0F * reach + sniff), bow * 6.0F * cock, bow * (16.0F - 6.0F * wary) * cock);
         }
      }

      // serpentine travelling wave with a stabilised head
      float amp = (ground * (1.0F - sleep) * live.amp * 1.5F * (1.0F - 0.65F * bow) + air * 1.1F + sleep * 0.2F)
         * (1.0F - 0.85F * fire)
         * (1.0F - 0.7F * bite)
         * (1.0F - 0.6F * roar);
      if (amp > 0.001F) {
         for (int j = 0; j < n; j++) {
            float env = rig.env[j];
            float wy = amp * env * (float)Math.sin(live.phase - 0.62 * (double)j);
            float wx = 0.4F * amp * env * (float)Math.sin(live.phase2 - 0.5 * (double)j + 1.7);
            py[j] += wy;
            px[j] += wx;
            stabY += wy;
            stabX += wx;
         }
      }

      // flight: the neck rides the wingbeat, a wave rolling from shoulders to head
      if (air > 0.01F) {
         double fp = st.flapPhase * Math.PI * 2.0;
         float fa = air * Math.min(1.5F, st.flapAmp) * (1.0F - 0.85F * fire);
         for (int j = 0; j < n; j++) {
            float wx = 0.9F * fa * rig.env[j] * (float)Math.sin(fp - 0.5 * (double)j);
            px[j] += wx;
            stabX += wx;
         }
      }

      // walking: lateral counter-sway that travels down the neck with the gait
      if (walk > 0.01F) {
         double g = now * Math.PI * 2.0 * (0.55 + 1.2 * (double)Math.min(1.0F, st.speed * 6.0F));
         for (int j = 0; j < n; j++) {
            float wy = 1.1F * walk * rig.env[j] * (float)Math.sin(g - 0.55 * (double)j);
            py[j] += wy;
            stabY += wy;
         }
      }

      // sleeping: slow breathing waves
      if (sleep > 0.01F) {
         double b = now * Math.PI * 2.0 * 0.17;
         for (int j = 0; j < n; j++) {
            px[j] += 0.45F * sleep * (float)Math.sin(b - 0.4 * (double)j);
         }
      }

      // roar: coil back, thrust forward, then a trembling screech
      if (rHold > 0.001F) {
         double t1 = now * Math.PI * 2.0 * 6.0;
         double t2 = now * Math.PI * 2.0 * 7.3;
         for (int j = 0; j < n; j++) {
            float e = 0.4F + 0.6F * (float)j / (float)(n - 1);
            float wy = 0.9F * rHold * e * (float)Math.sin(t1 - 1.1 * (double)j);
            float wx = 0.6F * rHold * e * (float)Math.sin(t2 - 0.9 * (double)j + 1.0);
            py[j] += wy;
            px[j] += wx;
            stabY += 0.5F * wy;
            stabX += 0.5F * wx;
         }
      }
      if (rThrust > 0.001F) {
         // throw the head forward: the front of the neck dips a little as it reaches out
         for (int j = n / 2; j < n; j++) {
            px[j] += 1.2F * rThrust;
         }
         if (rig.head != null) {
            addDeg(rig.head, -1.2F * rThrust * (float)(n - n / 2) * 0.6F, 0.0F, 0.0F);
         }
      }

      // bites and threats
      if (bite > 0.001F && act != null) {
         float bp = 0.0F;
         float by = 0.0F;
         float time = (float)now;
         switch (act) {
            case SNAP: bp = -14.0F * pulse(0.0F, 0.2F, 0.22F, 0.34F, bt) + 26.0F * pulse(0.22F, 0.36F, 0.5F, 0.85F, bt); break;
            case HOLD: bp = -10.0F; break;
            case SHAKE: bp = -6.0F + (float)Math.sin(time * 40.0F) * 7.0F; by = (float)Math.sin(time * 20.0F) * 34.0F; break;
            case TOSS: { float h = pulse(0.0F, 0.3F, 0.45F, 0.9F, bt); bp = -26.0F * h; by = 30.0F * h; break; }
            case WARN: bp = 14.0F * smooth(0.0F, 0.3F, bt); break;
            default: break;
         }
         float comp = 0.35F * 1.958F * bite / (float)n;
         for (int j = 0; j < n; j++) {
            px[j] -= comp * bp;
            py[j] -= comp * by;
         }
         switch (act) {
            case SNAP: {
               float rear = pulse(0.0F, 0.2F, 0.22F, 0.34F, bt);
               for (int j = 0; j < n; j++) {
                  float c = rig.coilProfile[j];
                  py[j] += 6.5F * bite * rear * c * live.side;
                  px[j] += -5.0F * bite * rear * c;
               }
               break;
            }
            case WARN: {
               float kk = smooth(0.0F, 0.35F, bt) * bite;
               double sw = now * Math.PI * 2.0 * 1.6;
               for (int j = 0; j < n; j++) {
                  float c = rig.coilProfile[j];
                  py[j] += 6.0F * kk * c * live.side;
                  px[j] += -3.5F * kk * c;
               }
               if (rig.head != null) {
                  addDeg(rig.head, 0.0F, 6.0F * kk * (float)Math.sin(sw), 3.0F * kk * (float)Math.sin(sw + 0.6));
               }
               break;
            }
            case SHAKE: {
               double w = now * 20.0;
               for (int j = 0; j < n; j++) {
                  float e = 0.5F + 0.5F * (float)j / (float)(n - 1);
                  py[j] += 1.6F * bite * e * (float)Math.sin(w - 0.8 * (double)j);
               }
               break;
            }
            case TOSS: {
               float heave = pulse(0.0F, 0.3F, 0.45F, 0.9F, bt);
               double w = (double)bt * Math.PI * 2.0 * 2.2;
               for (int j = 0; j < n; j++) {
                  px[j] += -2.5F * bite * heave * (float)Math.sin(w - 0.7 * (double)j);
               }
               break;
            }
            default:
               break;
         }
      }

      // fire: the neck locks steady, only the force of the flame trembles through it
      if (fire > 0.001F) {
         double w = now * Math.PI * 2.0 * 9.0;
         for (int j = 0; j < n; j++) {
            float wy = 0.35F * fire * (float)Math.sin(w - (double)j);
            py[j] += wy;
            stabY += wy;
         }
      }

      for (int j = 0; j < n; j++) {
         addDeg(rig.seg[j], px[j], py[j], pz[j]);
      }
      if (rig.head != null) {
         addDeg(rig.head, -0.7F * stabX, -0.8F * stabY, 0.0F);
      }

      // Long leg membranes stay stretched back along the body toward the tail whatever the
      // legs do: draped when sitting or lying, trailing between legs and tail in flight.
      float drape = 1.0F;
      legMembrane(rig.thighR, null, rig.memThighR, drape);
      legMembrane(rig.thighR, rig.shinR, rig.memShinR, drape);
      legMembrane(rig.thighL, null, rig.memThighL, drape);
      legMembrane(rig.thighL, rig.shinL, rig.memShinL, drape);
   }

   private static void legMembrane(ModelBone thigh, ModelBone shin, ModelBone mem, float k) {
      if (thigh == null || mem == null || k <= 0.0F) {
         return;
      }
      float dx = thigh.rotX - thigh.restRotX;
      if (shin != null) {
         dx += shin.rotX - shin.restRotX;
      }
      mem.rotX -= dx * k;
   }

   private static NeckChain.Rig rig(BedrockModel model) {
      NeckChain.Rig r = RIGS.get(model);
      if (r == null && !RIGS.containsKey(model)) {
         r = NeckChain.Rig.build(model);
         RIGS.put(model, r);
      }
      return r;
   }

   static void addDeg(ModelBone b, float x, float y, float z) {
      b.rotX -= x * D2R;
      b.rotY -= y * D2R;
      b.rotZ += z * D2R;
   }

   static float clamp01(float v) {
      return v < 0.0F ? 0.0F : (v > 1.0F ? 1.0F : v);
   }

   static float smooth(float a, float b, float x) {
      float t = clamp01((x - a) / (b - a));
      return t * t * (3.0F - 2.0F * t);
   }

   static float pulse(float a, float b, float c, float d, float x) {
      return smooth(a, b, x) * (1.0F - smooth(c, d, x));
   }

   static final class Rig {
      ModelBone[] seg;
      ModelBone[] ctrl;
      ModelBone head;
      ModelBone thighR, shinR, memThighR, memShinR, thighL, shinL, memThighL, memShinL;
      float[][] w;
      float[] env;
      float[] coilProfile;
      float[] riseW;
      float[] curlW;
      float[] shift;

      static NeckChain.Rig build(BedrockModel model) {
         if (model.bone("NeckSeg1") == null) {
            return null;
         }
         NeckChain.Rig r = new NeckChain.Rig();
         int n = SEG.length;
         r.seg = new ModelBone[n];
         for (int j = 0; j < n; j++) {
            r.seg[j] = model.bone(SEG[j]);
            if (r.seg[j] == null) {
               return null;
            }
         }
         r.ctrl = new ModelBone[4];
         for (int c = 0; c < 4; c++) {
            r.ctrl[c] = model.bone(CTRL[c]);
         }
         r.head = model.bone("drogon2");
         r.thighR = model.bone("Legright");
         r.shinR = model.bone("Legright2");
         r.memThighR = model.bone("LegMembraneR");
         r.memShinR = model.bone("LegMembraneR2");
         r.thighL = model.bone("Legleft");
         r.shinL = model.bone("Legleft2");
         r.memThighL = model.bone("LegMembraneL");
         r.memShinL = model.bone("LegMembraneL2");
         float z0 = r.seg[0].pivotZ;
         float z1 = r.head != null ? r.head.pivotZ : r.seg[n - 1].pivotZ - (r.seg[n - 1].pivotZ - r.seg[n - 2].pivotZ);
         float len = Math.abs(z1 - z0);
         float[] s = new float[n];
         for (int j = 0; j < n; j++) {
            s[j] = Math.abs(r.seg[j].pivotZ - z0) / len;
         }
         // each legacy control's bend is spread over the joints of its old span, with soft edges
         r.w = new float[4][n];
         for (int c = 0; c < 4; c++) {
            float mid = 0.5F * (CA[c] + CB[c]);
            float half = 0.5F * (CB[c] - CA[c]);
            float soft = 0.08F;
            float sum = 0.0F;
            for (int j = 0; j < n; j++) {
               float d = Math.abs(s[j] - mid);
               float v = clamp01((half + soft - d) / (2.0F * soft));
               v = v * v * (3.0F - 2.0F * v);
               r.w[c][j] = v;
               sum += v;
            }
            if (sum <= 1.0E-4F) {
               int best = 0;
               for (int j = 1; j < n; j++) {
                  if (Math.abs(s[j] - mid) < Math.abs(s[best] - mid)) {
                     best = j;
                  }
               }
               r.w[c][best] = 1.0F;
            } else {
               for (int j = 0; j < n; j++) {
                  r.w[c][j] /= sum;
               }
            }
         }
         r.env = new float[n];
         r.coilProfile = new float[n];
         for (int j = 0; j < n; j++) {
            r.env[j] = 0.55F + 0.45F * (float)Math.sin(Math.PI * ((double)j + 0.5) / (double)n);
            r.coilProfile[j] = (float)Math.cos(Math.PI * 2.0 * ((double)j + 0.5) / (double)n);
         }
         // bow: the shoulders lift the neck, the rest curls it forward and over
         r.riseW = new float[n];
         r.curlW = new float[n];
         r.shift = new float[n];
         float rs = 0.0F;
         float cs = 0.0F;
         for (int j = 0; j < n; j++) {
            float sj = (float)j / (float)(n - 1);
            r.riseW[j] = j < 5 ? (float)Math.exp(-(double)j / 1.4) : 0.0F;
            r.curlW[j] = smooth(CURL_A, CURL_B, sj) * (0.5F + 0.5F * sj);
            r.shift[j] = (float)Math.cos(Math.PI * ((double)j + 0.5) / (double)n);
            rs += r.riseW[j];
            cs += r.curlW[j];
         }
         for (int j = 0; j < n; j++) {
            r.riseW[j] /= rs;
            r.curlW[j] /= cs;
         }
         return r;
      }
   }

   static final class Live {
      double last = -1.0;
      double phase;
      double phase2;
      float arch = 0.55F;
      float coil;
      float amp = 1.0F;
      float freq = 0.15F;
      float dip;
      float bow;
      float wary;
      final float side;

      Live(int seed) {
         this.side = (seed & 1) == 0 ? 1.0F : -1.0F;
         this.phase = (double)(seed % 97) * 0.37;
         this.phase2 = (double)(seed % 89) * 0.53;
      }
   }
}
