package com.bloodwyrm.caraxes.client.render;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import com.bloodwyrm.caraxes.client.model.ModelCube;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.slf4j.Logger;

public final class WingMembrane {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String[] LEGACY = new String[]{
        "wing2_membrane",
        "wing4_membrane",
        "wing5_membrane",
        "wing1_membrane",
        "wing10_membrane",
        "wing13_membrane",
        "wing15_membrane",
        "wing5_web",
        "wing1_web",
        "wing10_web",
        "wing10b_web",
        "wing13_web"
    };
    private static final String[] FINGERS = new String[]{"wing13", "wing5", "wing1", "wing10"};
    private static final String[] SIDES = new String[]{"left", "right"};
    static final int NS = 10;
    static final int NT = 16;
    static final int NUF = 8;
    static final int NUH = 9;
    static final int NU = 18;
    public static float CAMBER = 0.045F;
    public static float PLEAT = 0.55F;
    public static float SAG = 0.45F;
    public static float PLEATS = 4.0F;
    public static float PLEATS_INNER = 3.0F;
    public static float FLUTTER = 0.018F;
    static float TOP_R = 0.7F;
    static float TOP_G = 0.66F;
    static float TOP_B = 0.66F;
    static float BOTTOM_R = 1.0F;
    static float BOTTOM_G = 0.96F;
    static float BOTTOM_B = 0.94F;
    public static boolean DEBUG_COLORS = false;
    private static final Map<BedrockModel, WingMembrane.Wing[]> CACHE = new WeakHashMap<>();

    private WingMembrane() {
    }

    public static void hideLegacyPanels(BedrockModel model) {
        for (String side : SIDES) {
            for (String s : LEGACY) {
                ModelBone b = model.bone(side + s);
                if (b != null) {
                    b.hidden = true;
                }
            }
        }
    }

    public static void render(BedrockModel model, PoseStack pose, MultiBufferSource buffers, int light, int overlay, float ageInTicks, boolean flying) {
        WingMembrane.Wing[] wings = wings(model);
        if (wings.length != 0) {
            emit(model, pose, buffers.getBuffer(RenderType.entityCutout(model.profile.membraneTexture)), light, overlay, ageInTicks, flying);
            if (model.profile.membraneGlowTexture != null) {
                // emissive pass (additive, full-bright) over the same mesh: the glowing veins
                VertexConsumer glow = buffers.getBuffer(RenderType.eyes(model.profile.membraneGlowTexture));
                for (WingMembrane.Wing w : wings) {
                    w.emit(pose, glow, 15728880, overlay);
                }
            }
        }
    }

    public static void emit(BedrockModel model, PoseStack pose, VertexConsumer vc, int light, int overlay, float ageInTicks, boolean flying) {
        for (WingMembrane.Wing w : wings(model)) {
            w.update(false, ageInTicks, flying);
            w.emit(pose, vc, light, overlay);
        }
    }

    static WingMembrane.Wing[] wings(BedrockModel model) {
        WingMembrane.Wing[] cached = CACHE.get(model);
        if (cached == null) {
            List<WingMembrane.Wing> out = new ArrayList<>();

            for (String side : SIDES) {
                try {
                    WingMembrane.Wing w = WingMembrane.Wing.create(model, side);
                    if (w != null) {
                        out.add(w);
                    }
                } catch (RuntimeException var8) {
                    LOGGER.error("Caraxes: could not build the {} wing membrane", side, var8);
                }
            }

            cached = out.toArray(new WingMembrane.Wing[0]);
            CACHE.put(model, cached);
        }

        return cached;
    }

    public static float[] debugJoints(BedrockModel model) {
        WingMembrane.Wing[] wings = wings(model);
        if (wings.length == 0) {
            return new float[0];
        } else {
            WingMembrane.Wing w = wings[0];
            w.update(false, 0.0F, false);
            int[] ids = new int[]{w.arm[18], w.arm[9], w.arm[1], w.flank[10], w.fIdx[0][10], w.fIdx[1][10], w.fIdx[2][10], w.fIdx[3][10]};
            float[] out = new float[ids.length * 3];

            for (int i = 0; i < ids.length; i++) {
                out[i * 3] = w.px[ids[i]] * 16.0F;
                out[i * 3 + 1] = w.py[ids[i]] * 16.0F;
                out[i * 3 + 2] = w.pz[ids[i]] * 16.0F;
            }

            return out;
        }
    }

    public static float[][] debugLayout(BedrockModel model) {
        WingMembrane.Wing[] wings = wings(model);
        return wings.length == 0 ? new float[0][] : wings[0].debugLayout();
    }

    static float folded(float taut) {
        float x = Math.max(0.0F, Math.min(1.0F, (0.92F - taut) / 0.42F));
        return x * x * (3.0F - 2.0F * x);
    }

    static void boneMatrix(ModelBone b, boolean rest, Matrix4f out) {
        if (b.parent != null) {
            boneMatrix(b.parent, rest, out);
        } else {
            out.identity();
        }

        float rx = rest ? b.restRotX : b.rotX;
        float rz = rest ? b.restRotZ : b.rotZ;
        float ry = rest ? b.restRotY + WingShape.offset(b) : b.rotY;
        if (!rest) {
            out.translate(-b.posX / 16.0F, b.posY / 16.0F, b.posZ / 16.0F);
        }

        out.translate(b.pivotX / 16.0F, b.pivotY / 16.0F, b.pivotZ / 16.0F);
        if (rz != 0.0F) {
            out.rotateZ(rz);
        }

        if (ry != 0.0F) {
            out.rotateY(ry);
        }

        if (rx != 0.0F) {
            out.rotateX(rx);
        }

        if (!rest) {
            out.scale(b.scaleX, b.scaleY, b.scaleZ);
        }

        out.translate(-b.pivotX / 16.0F, -b.pivotY / 16.0F, -b.pivotZ / 16.0F);
    }

    static final class Wing {
        final String side;
        final ModelBone humerus;
        final ModelBone forearm;
        final ModelBone hand;
        final ModelBone hip;
        final ModelBone[] finger = new ModelBone[4];
        final Vector3f shoulderL;
        final Vector3f elbowL;
        final Vector3f wristL;
        final Vector3f hipL;
        final Vector3f[] baseL = new Vector3f[4];
        final Vector3f[] tipL = new Vector3f[4];
        int count;
        final int[][] fIdx = new int[4][11];
        final int[] arm = new int[19];
        final int[] flank = new int[11];
        final int[] trail = new int[19];
        /** The inner panel's side along the last finger: that finger's own points, or with bare tips its own column
         * from the finger's base to where the membrane leaves it. */
        final int[] innerEdge = new int[11];
        final int[][][] panel = new int[3][][];
        int[][] plagio;
        final List<int[][]> patches = new ArrayList<>();
        boolean[] dorsalNatural;
        float[] px;
        float[] py;
        float[] pz;
        float[] nx;
        float[] ny;
        float[] nz;
        float[] tu;
        float[] tv;
        final float[][] restWidth = new float[3][11];
        final float[] restSpan = new float[19];
        final float[] restChord = new float[11];
        final float[] armFrac = new float[19];
        private final Matrix4f mHum = new Matrix4f();
        private final Matrix4f mFore = new Matrix4f();
        private final Matrix4f mHand = new Matrix4f();
        private final Matrix4f mHip = new Matrix4f();
        private final Matrix4f[] mFinger = new Matrix4f[]{new Matrix4f(), new Matrix4f(), new Matrix4f(), new Matrix4f()};
        private final Vector3f tmp = new Vector3f();
        private final Vector3f tmp2 = new Vector3f();
        private final Vector3f nHand = new Vector3f();
        private final Vector3f nHum = new Vector3f();
        private final Vector3f base = new Vector3f();
        private final Vector3f tip = new Vector3f();
        private final Vector3f wrist = new Vector3f();
        private final Vector3f elbow = new Vector3f();
        private final Vector3f shoulder = new Vector3f();
        private final Vector3f hipP = new Vector3f();
        private final int[] quad = new int[4];
        private float[] wx;
        private float[] wy;
        private float[] wz;
        private float[] wnx;
        private float[] wny;
        private float[] wnz;
        private final float[] td = new float[2];
        private float efx;
        private float efy;
        private float efz;
        private float ecl;
        /** This dragon's own trailing-edge profiles (lead, rear1, rear2, inner), or null for the shared ones. Unlike
         * the shared ones (depths across the edge, in edge lengths), each depth here is the fraction of the mesh
         * column cut away: the edge point lies on the line from the column's root (between the finger bases, or on
         * the arm) to the straight edge, that far in. Every edge point stays on its own column, so the membrane can
         * never fold over a finger however deep the cut. */
        float[][] outline;
        /** Fraction of each finger left bare at the tip: the panel edges run between the points this far short of
         * the tips, so the finger ends poke out past the membrane. 0 = the edges run from tip to tip. */
        float tipFree;
        /** Tint of the upper side (r, g, b); null = the shared TOP_R, TOP_G, TOP_B. */
        float[] topTint;
        private float eax;
        private float eay;
        private float eaz;
        private float ebx;
        private float eby;
        private float ebz;

        private Wing(
            String side,
            ModelBone humerus,
            ModelBone forearm,
            ModelBone hand,
            ModelBone hip,
            ModelBone[] f,
            Vector3f shoulderL,
            Vector3f elbowL,
            Vector3f wristL,
            Vector3f hipL,
            Vector3f[] base,
            Vector3f[] tip
        ) {
            this.side = side;
            this.humerus = humerus;
            this.forearm = forearm;
            this.hand = hand;
            this.hip = hip;
            System.arraycopy(f, 0, this.finger, 0, 4);
            this.shoulderL = shoulderL;
            this.elbowL = elbowL;
            this.wristL = wristL;
            this.hipL = hipL;
            System.arraycopy(base, 0, this.baseL, 0, 4);
            System.arraycopy(tip, 0, this.tipL, 0, 4);
        }

        static WingMembrane.Wing create(BedrockModel model, String side) {
            ModelBone hum = model.bone(side + "wing2");
            ModelBone fore = model.bone(side + "wing4");
            ModelBone hand = model.bone(side + "wing9");
            ModelBone hip = model.bone("Lowerbody");
            if (hum != null && fore != null && hand != null && hip != null && !hum.cubes.isEmpty() && !fore.cubes.isEmpty()) {
                ModelBone[] f = new ModelBone[4];
                Vector3f[] base = new Vector3f[4];
                Vector3f[] tip = new Vector3f[4];
                Vector3f handPivot = new Vector3f(hand.pivotX / 16.0F, hand.pivotY / 16.0F, hand.pivotZ / 16.0F);

                for (int i = 0; i < 4; i++) {
                    f[i] = model.bone(side + WingMembrane.FINGERS[i]);
                    if (f[i] == null || f[i].cubes.isEmpty()) {
                        return null;
                    }

                    Vector3f[] cl = centerline(longest(f[i]));
                    boolean firstIsBase = cl[0].distanceSquared(handPivot) <= cl[1].distanceSquared(handPivot);
                    base[i] = firstIsBase ? cl[0] : cl[1];
                    tip[i] = firstIsBase ? cl[1] : cl[0];
                }

                Vector3f[] h = centerline(longest(hum));
                Vector3f shoulder = Math.abs(h[0].x) <= Math.abs(h[1].x) ? h[0] : h[1];
                Vector3f elbow = new Vector3f(fore.pivotX / 16.0F, fore.pivotY / 16.0F, fore.pivotZ / 16.0F);
                Vector3f[] fa = centerline(longest(fore));
                Vector3f wrist = fa[0].distanceSquared(elbow) >= fa[1].distanceSquared(elbow) ? fa[0] : fa[1];
                float s = Math.signum(shoulder.x);
                Vector3f root = model.profile.flankRoot;
                Vector3f hipPoint = new Vector3f(s * root.x / 16.0F, root.y / 16.0F, root.z / 16.0F);
                WingMembrane.Wing w = new WingMembrane.Wing(side, hum, fore, hand, hip, f, shoulder, elbow, wrist, hipPoint, base, tip);
                w.outline = model.profile.wingOutline;
                w.tipFree = model.profile.wingTipFree;
                w.topTint = model.profile.membraneTopTint;
                w.buildTopology();
                w.initRest();
                return w;
            } else {
                return null;
            }
        }

        private static ModelCube longest(ModelBone b) {
            ModelCube best = null;
            float bestLen = -1.0F;

            for (ModelCube c : b.cubes) {
                float len = Math.max(c.sizeX, Math.max(c.sizeY, c.sizeZ));
                if (len > bestLen) {
                    bestLen = len;
                    best = c;
                }
            }

            return best;
        }

        private static Vector3f[] centerline(ModelCube c) {
            float minX = Float.MAX_VALUE;
            float minY = Float.MAX_VALUE;
            float minZ = Float.MAX_VALUE;
            float maxX = -Float.MAX_VALUE;
            float maxY = -Float.MAX_VALUE;
            float maxZ = -Float.MAX_VALUE;

            for (ModelCube.Quad q : c.quads) {
                if (q != null) {
                    for (int i = 0; i < 4; i++) {
                        minX = Math.min(minX, q.x[i]);
                        maxX = Math.max(maxX, q.x[i]);
                        minY = Math.min(minY, q.y[i]);
                        maxY = Math.max(maxY, q.y[i]);
                        minZ = Math.min(minZ, q.z[i]);
                        maxZ = Math.max(maxZ, q.z[i]);
                    }
                }
            }

            float cx = (minX + maxX) / 2.0F;
            float cy = (minY + maxY) / 2.0F;
            float cz = (minZ + maxZ) / 2.0F;
            float dx = maxX - minX;
            float dy = maxY - minY;
            float dz = maxZ - minZ;
            Vector3f a;
            Vector3f b;
            if (dx >= dy && dx >= dz) {
                a = new Vector3f(minX, cy, cz);
                b = new Vector3f(maxX, cy, cz);
            } else if (dy >= dz) {
                a = new Vector3f(cx, minY, cz);
                b = new Vector3f(cx, maxY, cz);
            } else {
                a = new Vector3f(cx, cy, minZ);
                b = new Vector3f(cx, cy, maxZ);
            }

            if (c.hasRotation()) {
                Quaternionf qx = new Quaternionf().rotationZYX(c.rotZ, c.rotY, c.rotX);
                Vector3f piv = new Vector3f(c.pivotX / 16.0F, c.pivotY / 16.0F, c.pivotZ / 16.0F);
                a.sub(piv);
                qx.transform(a);
                a.add(piv);
                b.sub(piv);
                qx.transform(b);
                b.add(piv);
            }

            return new Vector3f[]{a, b};
        }

        private void buildTopology() {
            int n = 0;

            for (int i = 0; i < 4; i++) {
                for (int s = 0; s <= 10; s++) {
                    this.fIdx[i][s] = n++;
                }
            }

            this.arm[0] = this.fIdx[3][0];

            for (int u = 1; u <= 18; u++) {
                this.arm[u] = n++;
            }

            this.flank[0] = this.arm[18];

            for (int v = 1; v <= 10; v++) {
                this.flank[v] = n++;
            }

            this.innerEdge[0] = this.fIdx[3][0];

            for (int v = 1; v <= 10; v++) {
                this.innerEdge[v] = this.tipFree > 0.0F ? n++ : this.fIdx[3][v];
            }

            this.trail[0] = this.innerEdge[10];
            this.trail[18] = this.flank[10];

            for (int u = 1; u < 18; u++) {
                this.trail[u] = n++;
            }

            for (int p = 0; p < 3; p++) {
                int[][] g = new int[11][17];

                for (int s = 0; s <= 10; s++) {
                    g[s][0] = this.fIdx[p][s];
                    g[s][16] = this.fIdx[p + 1][s];

                    for (int t = 1; t < 16; t++) {
                        g[s][t] = n++;
                    }
                }

                this.panel[p] = g;
                this.patches.add(g);
            }

            this.plagio = new int[11][19];

            for (int v = 0; v <= 10; v++) {
                for (int u = 0; u <= 18; u++) {
                    if (v == 0) {
                        this.plagio[v][u] = this.arm[u];
                    } else if (v == 10) {
                        this.plagio[v][u] = this.trail[u];
                    } else if (u == 0) {
                        this.plagio[v][u] = this.innerEdge[v];
                    } else if (u == 18) {
                        this.plagio[v][u] = this.flank[v];
                    } else {
                        this.plagio[v][u] = n++;
                    }
                }
            }

            this.patches.add(this.plagio);
            this.count = n;
            this.px = new float[n];
            this.py = new float[n];
            this.pz = new float[n];
            this.nx = new float[n];
            this.ny = new float[n];
            this.nz = new float[n];
            this.tu = new float[n];
            this.tv = new float[n];
        }

        private void initRest() {
            this.update(true, 0.0F, false);

            for (int p = 0; p < 3; p++) {
                for (int s = 0; s <= 10; s++) {
                    this.restWidth[p][s] = this.dist(this.fIdx[p][s], this.fIdx[p + 1][s]);
                }
            }

            for (int u = 0; u <= 18; u++) {
                this.restSpan[u] = this.dist(this.arm[u], this.trail[u]);
            }

            for (int v = 0; v <= 10; v++) {
                this.restChord[v] = this.dist(this.innerEdge[v], this.flank[v]);
            }

            this.dorsalNatural = new boolean[this.patches.size()];

            for (int k = 0; k < this.patches.size(); k++) {
                int[][] g = this.patches.get(k);
                double sum = 0.0;

                for (int r = 0; r + 1 < g.length; r++) {
                    for (int c = 0; c + 1 < g[r].length; c++) {
                        sum += (double)this.faceNormalY(g[r][c], g[r][c + 1], g[r + 1][c + 1], g[r + 1][c]);
                    }
                }

                this.dorsalNatural[k] = sum >= 0.0;
            }

            float sx = Math.signum(this.px[this.arm[18]]);
            float minA = Float.MAX_VALUE;
            float maxA = -Float.MAX_VALUE;
            float minB = Float.MAX_VALUE;
            float maxB = -Float.MAX_VALUE;

            for (int i = 0; i < this.count; i++) {
                float a = this.px[i] * sx;
                float b = this.pz[i];
                minA = Math.min(minA, a);
                maxA = Math.max(maxA, a);
                minB = Math.min(minB, b);
                maxB = Math.max(maxB, b);
            }

            float scale = Math.max(maxA - minA, maxB - minB) * 1.04F;
            float offA = minA - (scale - (maxA - minA)) / 2.0F;
            float offB = minB - (scale - (maxB - minB)) / 2.0F;

            for (int i = 0; i < this.count; i++) {
                this.tu[i] = (this.px[i] * sx - offA) / scale;
                this.tv[i] = (this.pz[i] - offB) / scale;
            }
        }

        private float faceNormalY(int a, int b, int c, int d) {
            float e1x = this.px[c] - this.px[a];
            float e1z = this.pz[c] - this.pz[a];
            float e2x = this.px[d] - this.px[b];
            float e2z = this.pz[d] - this.pz[b];
            return e1z * e2x - e1x * e2z;
        }

        private float dist(int a, int b) {
            float dx = this.px[a] - this.px[b];
            float dy = this.py[a] - this.py[b];
            float dz = this.pz[a] - this.pz[b];
            return (float)Math.sqrt((double)(dx * dx + dy * dy + dz * dz));
        }

        private void put(int i, Vector3f v) {
            this.px[i] = v.x;
            this.py[i] = v.y;
            this.pz[i] = v.z;
        }

        private void put(int i, float x, float y, float z) {
            this.px[i] = x;
            this.py[i] = y;
            this.pz[i] = z;
        }

        private void transform(Matrix4f m, Vector3f local, Vector3f out) {
            m.transformPosition(local, out);
        }

        void update(boolean rest, float time, boolean flying) {
            WingMembrane.boneMatrix(this.humerus, rest, this.mHum);
            WingMembrane.boneMatrix(this.forearm, rest, this.mFore);
            WingMembrane.boneMatrix(this.hand, rest, this.mHand);
            WingMembrane.boneMatrix(this.hip, rest, this.mHip);

            for (int i = 0; i < 4; i++) {
                WingMembrane.boneMatrix(this.finger[i], rest, this.mFinger[i]);
            }

            this.mHand.transformDirection(0.0F, 1.0F, 0.0F, this.nHand).normalize();
            this.mHum.transformDirection(0.0F, 1.0F, 0.0F, this.nHum).normalize();
            float handSign = 1.0F;

            for (int i = 0; i < 4; i++) {
                this.transform(this.mFinger[i], this.baseL[i], this.base);
                this.transform(this.mFinger[i], this.tipL[i], this.tip);

                for (int s = 0; s <= 10; s++) {
                    float f = (float)s / 10.0F;
                    this.put(
                        this.fIdx[i][s],
                        this.base.x + (this.tip.x - this.base.x) * f,
                        this.base.y + (this.tip.y - this.base.y) * f,
                        this.base.z + (this.tip.z - this.base.z) * f
                    );
                }
            }

            if (this.tipFree > 0.0F) {
                int b3 = this.fIdx[3][0];
                float k = 1.0F - this.tipFree;

                for (int v = 1; v <= 10; v++) {
                    int f3 = this.fIdx[3][v];
                    this.put(
                        this.innerEdge[v],
                        this.px[b3] + (this.px[f3] - this.px[b3]) * k,
                        this.py[b3] + (this.py[f3] - this.py[b3]) * k,
                        this.pz[b3] + (this.pz[f3] - this.pz[b3]) * k
                    );
                }
            }

            this.transform(this.mFore, this.wristL, this.wrist);
            this.transform(this.mFore, this.elbowL, this.elbow);
            this.transform(this.mHum, this.shoulderL, this.shoulder);
            this.transform(this.mHip, this.hipL, this.hipP);
            this.put(this.arm[1], this.wrist);

            for (int k = 1; k <= 8; k++) {
                float f = (float)k / 8.0F;
                this.put(
                    this.arm[1 + k],
                    this.wrist.x + (this.elbow.x - this.wrist.x) * f,
                    this.wrist.y + (this.elbow.y - this.wrist.y) * f,
                    this.wrist.z + (this.elbow.z - this.wrist.z) * f
                );
            }

            for (int k = 1; k <= 9; k++) {
                float f = (float)k / 9.0F;
                this.put(
                    this.arm[9 + k],
                    this.elbow.x + (this.shoulder.x - this.elbow.x) * f,
                    this.elbow.y + (this.shoulder.y - this.elbow.y) * f,
                    this.elbow.z + (this.shoulder.z - this.elbow.z) * f
                );
            }

            this.armFrac[0] = 0.0F;

            for (int u = 1; u <= 18; u++) {
                this.armFrac[u] = this.armFrac[u - 1] + this.dist(this.arm[u - 1], this.arm[u]);
            }

            float armLen = Math.max(this.armFrac[18], 1.0E-4F);

            for (int u = 1; u <= 18; u++) {
                this.armFrac[u] = this.armFrac[u] / armLen;
            }

            for (int v = 1; v <= 10; v++) {
                float f = (float)v / 10.0F;
                this.put(
                    this.flank[v],
                    this.shoulder.x + (this.hipP.x - this.shoulder.x) * f,
                    this.shoulder.y + (this.hipP.y - this.shoulder.y) * f,
                    this.shoulder.z + (this.hipP.z - this.shoulder.z) * f
                );
            }

            int elbowIdx = this.arm[9];
            this.edgeFrame(this.trail[0], this.trail[18], this.px[elbowIdx], this.py[elbowIdx], this.pz[elbowIdx]);

            float[] innerProf = this.outline != null ? this.outline[3] : WingOutline.INNER;

            for (int u = 1; u < 18; u++) {
                WingOutline.at(innerProf, this.armFrac[u], this.td);
                if (this.outline != null) {
                    // this dragon's own outline: in from the straight edge toward the arm, along the column
                    int a0 = this.trail[0];
                    int a1 = this.trail[18];
                    int au = this.arm[u];
                    float cx = this.px[a0] + (this.px[a1] - this.px[a0]) * this.td[0];
                    float cy = this.py[a0] + (this.py[a1] - this.py[a0]) * this.td[0];
                    float cz = this.pz[a0] + (this.pz[a1] - this.pz[a0]) * this.td[0];
                    this.put(
                        this.trail[u],
                        cx + (this.px[au] - cx) * this.td[1],
                        cy + (this.py[au] - cy) * this.td[1],
                        cz + (this.pz[au] - cz) * this.td[1]
                    );
                } else {
                    this.put(
                        this.trail[u],
                        this.edgePoint(this.trail[0], this.trail[18], this.td[0], this.td[1], 0),
                        this.edgePoint(this.trail[0], this.trail[18], this.td[0], this.td[1], 1),
                        this.edgePoint(this.trail[0], this.trail[18], this.td[0], this.td[1], 2)
                    );
                }
            }

            for (int p = 0; p < 3; p++) {
                int[][] g = this.panel[p];
                int bi = g[0][0];
                int bj = g[0][16];
                int ti = g[10][0];
                int tj = g[10][16];
                float[] prof = this.outline != null
                    ? this.outline[p]
                    : (p == 0 ? WingOutline.LEAD : (p == 1 ? WingOutline.REAR1 : WingOutline.REAR2));
                // with bare finger tips the edge runs between the points where the membrane leaves the fingers
                boolean bare = this.tipFree > 0.0F;
                float k = 1.0F - this.tipFree;
                this.edgeFrameAt(
                    bare ? this.px[bi] + (this.px[ti] - this.px[bi]) * k : this.px[ti],
                    bare ? this.py[bi] + (this.py[ti] - this.py[bi]) * k : this.py[ti],
                    bare ? this.pz[bi] + (this.pz[ti] - this.pz[bi]) * k : this.pz[ti],
                    bare ? this.px[bj] + (this.px[tj] - this.px[bj]) * k : this.px[tj],
                    bare ? this.py[bj] + (this.py[tj] - this.py[bj]) * k : this.py[tj],
                    bare ? this.pz[bj] + (this.pz[tj] - this.pz[bj]) * k : this.pz[tj],
                    (this.px[bi] + this.px[bj]) * 0.5F,
                    (this.py[bi] + this.py[bj]) * 0.5F,
                    (this.pz[bi] + this.pz[bj]) * 0.5F
                );

                for (int t = 1; t < 16; t++) {
                    float f = (float)t / 16.0F;
                    float sinT = (float)Math.sin(Math.PI * (double)f);
                    float ecx;
                    float ecy;
                    float ecz;
                    float fb;
                    // bare tips: the first and last columns lie on the fingers (from the base to where the membrane
                    // leaves them), so the strips next to the fingers have no area; the edge curve uses the rest
                    boolean onFinger = bare && (t == 1 || t == 15);
                    if (onFinger) {
                        boolean first = t == 1;
                        ecx = first ? this.eax : this.ebx;
                        ecy = first ? this.eay : this.eby;
                        ecz = first ? this.eaz : this.ebz;
                        fb = first ? 0.0F : 1.0F;
                    } else {
                        WingOutline.at(prof, bare ? (float)(t - 1) / 14.0F : f, this.td);
                        fb = Math.max(0.0F, Math.min(1.0F, this.td[0]));
                        if (this.outline != null) {
                            // this dragon's own outline: in from the straight edge toward the column's root
                            float cx = this.eax + (this.ebx - this.eax) * this.td[0];
                            float cy = this.eay + (this.eby - this.eay) * this.td[0];
                            float cz = this.eaz + (this.ebz - this.eaz) * this.td[0];
                            ecx = cx + (this.px[bi] + (this.px[bj] - this.px[bi]) * fb - cx) * this.td[1];
                            ecy = cy + (this.py[bi] + (this.py[bj] - this.py[bi]) * fb - cy) * this.td[1];
                            ecz = cz + (this.pz[bi] + (this.pz[bj] - this.pz[bi]) * fb - cz) * this.td[1];
                        } else {
                            ecx = this.edgePointAt(this.td[0], this.td[1], 0);
                            ecy = this.edgePointAt(this.td[0], this.td[1], 1);
                            ecz = this.edgePointAt(this.td[0], this.td[1], 2);
                        }
                    }
                    float blx = this.px[bi] + (this.px[bj] - this.px[bi]) * fb;
                    float bly = this.py[bi] + (this.py[bj] - this.py[bi]) * fb;
                    float blz = this.pz[bi] + (this.pz[bj] - this.pz[bi]) * fb;
                    float pat = (float)Math.sin(Math.PI * (double)WingMembrane.PLEATS * (double)f) * (float)((p & 1) == 0 ? 1 : -1);

                    for (int s = 0; s <= 10; s++) {
                        float fs = (float)s / 10.0F;
                        float x = blx + (ecx - blx) * fs;
                        float y = bly + (ecy - bly) * fs;
                        float z = blz + (ecz - blz) * fs;
                        int ia = g[s][0];
                        int ib = g[s][16];
                        float w = this.dist(ia, ib);
                        float wr = this.restWidth == null ? w : this.restWidth[p][s];
                        float taut = wr > 1.0E-5F ? Math.min(1.0F, w / wr) : 1.0F;
                        float slack = (float)Math.sqrt((double)Math.max(0.0F, wr * wr - w * w)) * 0.5F;
                        float off = rest || onFinger ? 0.0F : WingMembrane.CAMBER * w * sinT * taut * handSign;
                        if (!rest && !onFinger) {
                            off += WingMembrane.PLEAT * WingMembrane.folded(taut) * slack / WingMembrane.PLEATS * pat;
                            if (flying) {
                                off += WingMembrane.FLUTTER * w * fs * fs * fs * taut * (float)Math.sin((double)(time * 1.9F + f * 4.0F + (float)p * 1.3F));
                            }
                        }

                        this.put(g[s][t], x + this.nHand.x * off, y + this.nHand.y * off, z + this.nHand.z * off);
                    }
                }
            }

            float c00x = this.px[this.arm[0]];
            float c00y = this.py[this.arm[0]];
            float c00z = this.pz[this.arm[0]];
            float c10x = this.px[this.arm[18]];
            float c10y = this.py[this.arm[18]];
            float c10z = this.pz[this.arm[18]];
            float c01x = this.px[this.trail[0]];
            float c01y = this.py[this.trail[0]];
            float c01z = this.pz[this.trail[0]];
            float c11x = this.px[this.trail[18]];
            float c11y = this.py[this.trail[18]];
            float c11z = this.pz[this.trail[18]];

            for (int v = 1; v <= 10; v++) {
                float b = (float)v / 10.0F;
                int fv = this.innerEdge[v];
                int bv = this.flank[v];
                float chord = this.dist(fv, bv);
                float chordRest = this.restChord[v];
                float slackChord = rest ? 0.0F : (float)Math.sqrt((double)Math.max(0.0F, chordRest * chordRest - chord * chord)) * 0.5F;

                for (int u = 1; u < 18; u++) {
                    float a = this.armFrac[u];
                    int au = this.arm[u];
                    int tu_ = this.trail[u];
                    float x;
                    float y;
                    float z;
                    if (v == 10) {
                        x = this.px[tu_];
                        y = this.py[tu_];
                        z = this.pz[tu_];
                    } else {
                        x = (1.0F - b) * this.px[au]
                            + b * this.px[tu_]
                            + (1.0F - a) * this.px[fv]
                            + a * this.px[bv]
                            - ((1.0F - a) * (1.0F - b) * c00x + a * (1.0F - b) * c10x + (1.0F - a) * b * c01x + a * b * c11x);
                        y = (1.0F - b) * this.py[au]
                            + b * this.py[tu_]
                            + (1.0F - a) * this.py[fv]
                            + a * this.py[bv]
                            - ((1.0F - a) * (1.0F - b) * c00y + a * (1.0F - b) * c10y + (1.0F - a) * b * c01y + a * b * c11y);
                        z = (1.0F - b) * this.pz[au]
                            + b * this.pz[tu_]
                            + (1.0F - a) * this.pz[fv]
                            + a * this.pz[bv]
                            - ((1.0F - a) * (1.0F - b) * c00z + a * (1.0F - b) * c10z + (1.0F - a) * b * c01z + a * b * c11z);
                    }

                    if (!rest) {
                        float span = this.dist(au, tu_);
                        float spanRest = this.restSpan[u];
                        float taut = spanRest > 1.0E-5F ? Math.min(1.0F, span / spanRest) : 1.0F;
                        float slackSpan = (float)Math.sqrt((double)Math.max(0.0F, spanRest * spanRest - span * span)) * 0.5F;
                        float sinA = (float)Math.sin(Math.PI * (double)a);
                        float sinB = (float)Math.sin(Math.PI * (double)b);
                        float nnx = this.nHand.x + (this.nHum.x - this.nHand.x) * a;
                        float nny = this.nHand.y + (this.nHum.y - this.nHand.y) * a;
                        float nnz = this.nHand.z + (this.nHum.z - this.nHand.z) * a;
                        float nl = (float)Math.sqrt((double)(nnx * nnx + nny * nny + nnz * nnz));
                        if (nl > 1.0E-5F) {
                            nnx /= nl;
                            nny /= nl;
                            nnz /= nl;
                        }

                        float chordTaut = chordRest > 1.0E-5F ? Math.min(1.0F, chord / chordRest) : 1.0F;
                        float pat = (float)Math.sin(Math.PI * (double)WingMembrane.PLEATS_INNER * (double)a);
                        float off = WingMembrane.CAMBER * span * sinA * sinB * taut
                            + WingMembrane.PLEAT * WingMembrane.folded(chordTaut) * slackChord / WingMembrane.PLEATS_INNER * pat * b;
                        float sag = WingMembrane.SAG * WingMembrane.folded(taut) * slackSpan * sinA * (float)Math.sin((Math.PI / 2) * (double)b);
                        if (flying && v == 10) {
                            off += WingMembrane.FLUTTER * span * taut * (float)Math.sin((double)(time * 1.7F + a * 5.0F));
                        }

                        x += nnx * off;
                        y += nny * off - sag;
                        z += nnz * off;
                    }

                    this.put(this.plagio[v][u], x, y, z);
                }
            }

            this.computeNormals();
        }

        private void edgeFrame(int p, int q, float rx, float ry, float rz) {
            this.edgeFrameAt(this.px[p], this.py[p], this.pz[p], this.px[q], this.py[q], this.pz[q], rx, ry, rz);
        }

        /** Frame of the edge from a to b: its length and the unit direction across it toward r. */
        private void edgeFrameAt(float ax, float ay, float az, float bx, float by, float bz, float rx, float ry, float rz) {
            this.eax = ax;
            this.eay = ay;
            this.eaz = az;
            this.ebx = bx;
            this.eby = by;
            this.ebz = bz;
            float cx = bx - ax;
            float cy = by - ay;
            float cz = bz - az;
            float cl = (float)Math.sqrt((double)(cx * cx + cy * cy + cz * cz));
            this.ecl = cl;
            if (cl < 1.0E-6F) {
                this.efx = this.efy = this.efz = 0.0F;
            } else {
                float ux = cx / cl;
                float uy = cy / cl;
                float uz = cz / cl;
                float wx = rx - ax;
                float wy = ry - ay;
                float wz = rz - az;
                float dot = wx * ux + wy * uy + wz * uz;
                wx -= ux * dot;
                wy -= uy * dot;
                wz -= uz * dot;
                float wl = (float)Math.sqrt((double)(wx * wx + wy * wy + wz * wz));
                if (wl < 1.0E-6F) {
                    this.efx = this.efy = this.efz = 0.0F;
                } else {
                    this.efx = wx / wl;
                    this.efy = wy / wl;
                    this.efz = wz / wl;
                }
            }
        }

        /** Point at t along the last edge given to edgeFrameAt and d edge lengths across it. */
        private float edgePointAt(float t, float d, int axis) {
            float a = axis == 0 ? this.eax : (axis == 1 ? this.eay : this.eaz);
            float b = axis == 0 ? this.ebx : (axis == 1 ? this.eby : this.ebz);
            float n = axis == 0 ? this.efx : (axis == 1 ? this.efy : this.efz);
            return a + (b - a) * t + d * this.ecl * n;
        }

        private float edgePoint(int p, int q, float t, float d, int axis) {
            float a = axis == 0 ? this.px[p] : (axis == 1 ? this.py[p] : this.pz[p]);
            float b = axis == 0 ? this.px[q] : (axis == 1 ? this.py[q] : this.pz[q]);
            float n = axis == 0 ? this.efx : (axis == 1 ? this.efy : this.efz);
            return a + (b - a) * t + d * this.ecl * n;
        }

        private void computeNormals() {
            Arrays.fill(this.nx, 0.0F);
            Arrays.fill(this.ny, 0.0F);
            Arrays.fill(this.nz, 0.0F);

            for (int k = 0; k < this.patches.size(); k++) {
                int[][] g = this.patches.get(k);
                float sign = this.dorsalNatural != null && !this.dorsalNatural[k] ? -1.0F : 1.0F;

                for (int r = 0; r + 1 < g.length; r++) {
                    for (int c = 0; c + 1 < g[r].length; c++) {
                        int a = g[r][c];
                        int b = g[r][c + 1];
                        int cc = g[r + 1][c + 1];
                        int d = g[r + 1][c];
                        float e1x = this.px[cc] - this.px[a];
                        float e1y = this.py[cc] - this.py[a];
                        float e1z = this.pz[cc] - this.pz[a];
                        float e2x = this.px[d] - this.px[b];
                        float e2y = this.py[d] - this.py[b];
                        float e2z = this.pz[d] - this.pz[b];
                        float fx = (e1y * e2z - e1z * e2y) * sign;
                        float fy = (e1z * e2x - e1x * e2z) * sign;
                        float fz = (e1x * e2y - e1y * e2x) * sign;
                        this.nx[a] = this.nx[a] + fx;
                        this.ny[a] = this.ny[a] + fy;
                        this.nz[a] = this.nz[a] + fz;
                        this.nx[b] = this.nx[b] + fx;
                        this.ny[b] = this.ny[b] + fy;
                        this.nz[b] = this.nz[b] + fz;
                        this.nx[cc] = this.nx[cc] + fx;
                        this.ny[cc] = this.ny[cc] + fy;
                        this.nz[cc] = this.nz[cc] + fz;
                        this.nx[d] = this.nx[d] + fx;
                        this.ny[d] = this.ny[d] + fy;
                        this.nz[d] = this.nz[d] + fz;
                    }
                }
            }

            for (int i = 0; i < this.count; i++) {
                float l = (float)Math.sqrt((double)(this.nx[i] * this.nx[i] + this.ny[i] * this.ny[i] + this.nz[i] * this.nz[i]));
                if (l > 1.0E-9F) {
                    this.nx[i] = this.nx[i] / l;
                    this.ny[i] = this.ny[i] / l;
                    this.nz[i] = this.nz[i] / l;
                } else {
                    this.nx[i] = this.nHand.x;
                    this.ny[i] = this.nHand.y;
                    this.nz[i] = this.nHand.z;
                }
            }
        }

        void emit(PoseStack pose, VertexConsumer vc, int light, int overlay) {
            Matrix4f m = pose.last().pose();
            Matrix3f nm = pose.last().normal();
            if (this.wx == null || this.wx.length != this.count) {
                this.wx = new float[this.count];
                this.wy = new float[this.count];
                this.wz = new float[this.count];
                this.wnx = new float[this.count];
                this.wny = new float[this.count];
                this.wnz = new float[this.count];
            }

            Vector3f p = this.tmp;
            Vector3f n = this.tmp2;
            int[] top = this.quad;

            for (int i = 0; i < this.count; i++) {
                m.transformPosition(this.px[i], this.py[i], this.pz[i], p);
                this.wx[i] = p.x;
                this.wy[i] = p.y;
                this.wz[i] = p.z;
                nm.transform(this.nx[i], this.ny[i], this.nz[i], n);
                n.normalize();
                this.wnx[i] = n.x;
                this.wny[i] = n.y;
                this.wnz[i] = n.z;
            }

            for (int k = 0; k < this.patches.size(); k++) {
                int[][] g = this.patches.get(k);
                boolean natural = this.dorsalNatural[k];

                for (int r = 0; r + 1 < g.length; r++) {
                    for (int c = 0; c + 1 < g[r].length; c++) {
                        int a = g[r][c];
                        int b = g[r][c + 1];
                        int cc = g[r + 1][c + 1];
                        int d = g[r + 1][c];
                        if ((a != d || b != cc) && (a != b || d != cc)) {
                            if (natural) {
                                top[0] = a;
                                top[1] = b;
                                top[2] = cc;
                                top[3] = d;
                            } else {
                                top[0] = d;
                                top[1] = cc;
                                top[2] = b;
                                top[3] = a;
                            }

                            float tr = WingMembrane.DEBUG_COLORS ? 0.1F * (float)(k + 1) : (this.topTint != null ? this.topTint[0] : WingMembrane.TOP_R);
                            float tg = this.topTint != null ? this.topTint[1] : WingMembrane.TOP_G;
                            float tb = this.topTint != null ? this.topTint[2] : WingMembrane.TOP_B;
                            float br = WingMembrane.DEBUG_COLORS ? 0.1F * (float)(k + 1) + 0.05F : WingMembrane.BOTTOM_R;

                            for (int i : top) {
                                vc.vertex(
                                    this.wx[i],
                                    this.wy[i],
                                    this.wz[i],
                                    tr,
                                    tg,
                                    tb,
                                    1.0F,
                                    this.tu[i],
                                    this.tv[i],
                                    overlay,
                                    light,
                                    this.wnx[i],
                                    this.wny[i],
                                    this.wnz[i]
                                );
                            }

                            for (int j = 3; j >= 0; j--) {
                                int i = top[j];
                                vc.vertex(
                                    this.wx[i],
                                    this.wy[i],
                                    this.wz[i],
                                    br,
                                    WingMembrane.BOTTOM_G,
                                    WingMembrane.BOTTOM_B,
                                    1.0F,
                                    this.tu[i],
                                    this.tv[i],
                                    overlay,
                                    light,
                                    -this.wnx[i],
                                    -this.wny[i],
                                    -this.wnz[i]
                                );
                            }
                        }
                    }
                }
            }
        }

        float[][] debugLayout() {
            List<float[]> out = new ArrayList<>();

            for (int i = 0; i < 4; i++) {
                out.add(new float[]{this.tu[this.fIdx[i][0]], this.tv[this.fIdx[i][0]], this.tu[this.fIdx[i][10]], this.tv[this.fIdx[i][10]]});
            }

            float[] a = new float[38];

            for (int u = 0; u <= 18; u++) {
                a[u * 2] = this.tu[this.arm[u]];
                a[u * 2 + 1] = this.tv[this.arm[u]];
            }

            out.add(a);
            float[] fl = new float[22];

            for (int v = 0; v <= 10; v++) {
                fl[v * 2] = this.tu[this.flank[v]];
                fl[v * 2 + 1] = this.tv[this.flank[v]];
            }

            out.add(fl);
            float[] tr = new float[38];

            for (int u = 0; u <= 18; u++) {
                tr[u * 2] = this.tu[this.trail[u]];
                tr[u * 2 + 1] = this.tv[this.trail[u]];
            }

            out.add(tr);

            for (int p = 0; p < 3; p++) {
                float[] e = new float[34];

                for (int t = 0; t <= 16; t++) {
                    e[t * 2] = this.tu[this.panel[p][10][t]];
                    e[t * 2 + 1] = this.tv[this.panel[p][10][t]];
                }

                out.add(e);
            }

            return out.toArray(new float[0][]);
        }
    }
}
