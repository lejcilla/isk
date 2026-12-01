package com.bloodwyrm.caraxes.client.anim;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Small damped least-squares IK solver for one limb. The joints keep as close as they can to the pose the
 * animation gave them (each joint axis has its own stiffness), while the contact points (claw, toes, heel) are
 * pulled onto their targets. Works on the model's own Euler rotations, so the result is just a corrected pose.
 */
final class LimbIK {
   /** Bones from the first solved joint down to the deepest contact point, parent first. */
   final ModelBone[] chain;
   final int[] pBone;
   final int[] pAxis;
   final float[] stiff;
   final float[] lo;
   final float[] hi;
   final int[] effBone;
   final Vector3f[] effPoint;
   private final float[][] rot;
   private final float[] theta;
   private final float[] theta0;
   private final float[] jac;
   private final float[] cur;
   private final float[] trial;
   private final float[] a;
   private final float[] g;
   private final Matrix4f m = new Matrix4f();
   private final Vector3f tmp = new Vector3f();

   private LimbIK(ModelBone[] chain, int[] pBone, int[] pAxis, float[] stiff, float[] lo, float[] hi, int[] effBone, Vector3f[] effPoint) {
      this.chain = chain;
      this.pBone = pBone;
      this.pAxis = pAxis;
      this.stiff = stiff;
      this.lo = lo;
      this.hi = hi;
      this.effBone = effBone;
      this.effPoint = effPoint;
      int n = pBone.length;
      int e = effBone.length * 3;
      this.rot = new float[chain.length][3];
      this.theta = new float[n];
      this.theta0 = new float[n];
      this.jac = new float[e * n];
      this.cur = new float[e];
      this.trial = new float[e];
      this.a = new float[n * n];
      this.g = new float[n];
   }

   /** Builder: joints are "bone:axes:stiffness:minDeg:maxDeg" (limits are offsets from the animated pose). */
   static final class Builder {
      private final BedrockModel model;
      private final java.util.List<ModelBone> chain = new java.util.ArrayList<>();
      private final java.util.List<int[]> params = new java.util.ArrayList<>();
      private final java.util.List<float[]> paramData = new java.util.ArrayList<>();
      private final java.util.List<Integer> effB = new java.util.ArrayList<>();
      private final java.util.List<Vector3f> effP = new java.util.ArrayList<>();
      private boolean ok = true;

      Builder(BedrockModel model) {
         this.model = model;
      }

      Builder bone(String name) {
         ModelBone b = this.model.bone(name);
         if (b == null) {
            this.ok = false;
         } else {
            this.chain.add(b);
         }

         return this;
      }

      /** Adds a solved axis (0 = x, 1 = y, 2 = z) to the last bone. */
      Builder axis(int axis, float stiffness, float minDeg, float maxDeg) {
         if (this.ok) {
            this.params.add(new int[]{this.chain.size() - 1, axis});
            this.paramData.add(new float[]{stiffness, (float)Math.toRadians((double)minDeg), (float)Math.toRadians((double)maxDeg)});
         }

         return this;
      }

      /** Contact point on the last bone, in model pixels (model space, x already mirrored like the loader). */
      Builder point(float x, float y, float z) {
         if (this.ok) {
            this.effB.add(this.chain.size() - 1);
            this.effP.add(new Vector3f(x / 16.0F, y / 16.0F, z / 16.0F));
         }

         return this;
      }

      LimbIK build() {
         if (!this.ok || this.params.isEmpty() || this.effB.isEmpty()) {
            return null;
         }

         int n = this.params.size();
         int[] pb = new int[n];
         int[] pa = new int[n];
         float[] st = new float[n];
         float[] lo = new float[n];
         float[] hi = new float[n];

         for (int i = 0; i < n; i++) {
            pb[i] = this.params.get(i)[0];
            pa[i] = this.params.get(i)[1];
            st[i] = this.paramData.get(i)[0];
            lo[i] = this.paramData.get(i)[1];
            hi[i] = this.paramData.get(i)[2];
         }

         int[] eb = new int[this.effB.size()];

         for (int i = 0; i < eb.length; i++) {
            eb[i] = this.effB.get(i);
         }

         return new LimbIK(this.chain.toArray(new ModelBone[0]), pb, pa, st, lo, hi, eb, this.effP.toArray(new Vector3f[0]));
      }
   }

   /** Current position of every contact point (entity frame, blocks) for the pose as it is now. */
   void contacts(Matrix4f root, Vector3f[] out) {
      this.load();
      this.fk(root, this.theta, this.cur);

      for (int i = 0; i < this.effBone.length; i++) {
         out[i].set(this.cur[i * 3], this.cur[i * 3 + 1], this.cur[i * 3 + 2]);
      }
   }

   private void load() {
      for (int i = 0; i < this.chain.length; i++) {
         ModelBone b = this.chain[i];
         this.rot[i][0] = b.rotX;
         this.rot[i][1] = b.rotY;
         this.rot[i][2] = b.rotZ;
      }

      for (int j = 0; j < this.theta.length; j++) {
         this.theta[j] = this.rot[this.pBone[j]][this.pAxis[j]];
         this.theta0[j] = this.theta[j];
      }
   }

   private void fk(Matrix4f root, float[] th, float[] out) {
      for (int j = 0; j < th.length; j++) {
         this.rot[this.pBone[j]][this.pAxis[j]] = th[j];
      }

      this.m.set(root);
      for (int i = 0; i < this.chain.length; i++) {
         float[] r = this.rot[i];
         RigMath.applyBone(this.m, this.chain[i], r[0], r[1], r[2]);

         for (int k = 0; k < this.effBone.length; k++) {
            if (this.effBone[k] == i) {
               Vector3f p = this.effPoint[k];
               this.m.transformPosition(p.x, p.y, p.z, this.tmp);
               out[k * 3] = this.tmp.x;
               out[k * 3 + 1] = this.tmp.y;
               out[k * 3 + 2] = this.tmp.z;
            }
         }
      }
   }

   /**
    * Pulls the contact points towards the targets (entity frame, blocks) and writes the solved pose, blended with
    * the animated pose by weight. Root is the transform of the chain's parent bone (entity frame).
    */
   void solve(Matrix4f root, Vector3f[] targets, float[] weights, float blend, int iterations) {
      if (blend <= 0.001F) {
         return;
      }

      this.load();
      int n = this.theta.length;
      int ne = this.effBone.length * 3;
      float eps = 0.002F;

      for (int it = 0; it < iterations; it++) {
         this.fk(root, this.theta, this.cur);

         for (int j = 0; j < n; j++) {
            float saved = this.theta[j];
            this.theta[j] = saved + eps;
            this.fk(root, this.theta, this.trial);
            this.theta[j] = saved;

            for (int r = 0; r < ne; r++) {
               this.jac[r * n + j] = (this.trial[r] - this.cur[r]) / eps;
            }
         }

         java.util.Arrays.fill(this.a, 0.0F);
         java.util.Arrays.fill(this.g, 0.0F);
         float err = 0.0F;

         for (int r = 0; r < ne; r++) {
            float w = weights[r / 3];
            Vector3f t = targets[r / 3];
            float tv = r % 3 == 0 ? t.x : (r % 3 == 1 ? t.y : t.z);
            float res = tv - this.cur[r];
            err += w * res * res;

            for (int i = 0; i < n; i++) {
               float ji = this.jac[r * n + i] * w;
               this.g[i] += ji * res;

               for (int j = 0; j < n; j++) {
                  this.a[i * n + j] += ji * this.jac[r * n + j];
               }
            }
         }

         if (err < 1.0E-6F) {
            break;
         }

         for (int i = 0; i < n; i++) {
            this.a[i * n + i] += this.stiff[i] + 0.05F;
            this.g[i] -= this.stiff[i] * (this.theta[i] - this.theta0[i]);
         }

         if (!solveLinear(this.a, this.g, n)) {
            break;
         }

         for (int i = 0; i < n; i++) {
            float step = Math.max(-0.35F, Math.min(0.35F, this.g[i]));
            float v = this.theta[i] + step;
            this.theta[i] = Math.max(this.theta0[i] + this.lo[i], Math.min(this.theta0[i] + this.hi[i], v));
         }
      }

      for (int j = 0; j < n; j++) {
         ModelBone b = this.chain[this.pBone[j]];
         float v = this.theta0[j] + (this.theta[j] - this.theta0[j]) * blend;
         switch (this.pAxis[j]) {
            case 0:
               b.rotX = v;
               break;
            case 1:
               b.rotY = v;
               break;
            default:
               b.rotZ = v;
         }
      }
   }

   /** Gaussian elimination with partial pivoting; the solution replaces b. */
   private static boolean solveLinear(float[] a, float[] b, int n) {
      for (int c = 0; c < n; c++) {
         int p = c;

         for (int r = c + 1; r < n; r++) {
            if (Math.abs(a[r * n + c]) > Math.abs(a[p * n + c])) {
               p = r;
            }
         }

         if (Math.abs(a[p * n + c]) < 1.0E-9F) {
            return false;
         }

         if (p != c) {
            for (int k = 0; k < n; k++) {
               float t = a[c * n + k];
               a[c * n + k] = a[p * n + k];
               a[p * n + k] = t;
            }

            float t = b[c];
            b[c] = b[p];
            b[p] = t;
         }

         for (int r = c + 1; r < n; r++) {
            float f = a[r * n + c] / a[c * n + c];
            if (f != 0.0F) {
               for (int k = c; k < n; k++) {
                  a[r * n + k] -= f * a[c * n + k];
               }

               b[r] -= f * b[c];
            }
         }
      }

      for (int r = n - 1; r >= 0; r--) {
         float s = b[r];

         for (int k = r + 1; k < n; k++) {
            s -= a[r * n + k] * b[k];
         }

         b[r] = s / a[r * n + r];
      }

      return true;
   }
}
