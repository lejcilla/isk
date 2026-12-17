package com.bloodwyrm.caraxes.entity;

import com.bloodwyrm.caraxes.DragonSizes;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.phys.AABB;

/**
 * The solid shape of a dragon: torso, neck, head, tail and wings as boxes that follow the dragon. Sizes come from the
 * same model measurements the renderer uses (model pixels times the model scale). Wings are spread in the air and while
 * taking off, folded up along the flanks on the ground.
 */
public final class DragonBody {
    public static final int TORSO_FRONT = 0, TORSO_BACK = 1, NECK_A = 2, NECK_B = 3, HEAD = 4, TAIL = 5; // tail 5..8
    public static final int WING_R = 9, WING_L = 12; // 3 boxes each
    public static final int COUNT = 15;
    public static final String[] NAMES = {
        "torso_front", "torso_back", "neck", "neck_upper", "head", "tail1", "tail2", "tail3", "tail4",
        "wing_r1", "wing_r2", "wing_r3", "wing_l1", "wing_l2", "wing_l3"
    };

    /** Model measurements, in model pixels: mouth (y, z), tail points (y, z) with radii, wing palm (x, y, z). */
    record Shape(float scale, float mouthY, float mouthZ, float[][] tail, float[] tailR, float palmX, float palmY, float palmZ) {
    }

    private static final float[][] HOTD_TAIL = {{34.46F, 67.1F}, {34.46F, 100.1F}, {35.2F, 141.11F}, {34.15F, 178.91F}, {35.15F, 207.97F}};
    private static final float[] HOTD_R = {5.0F, 4.0F, 3.0F, 2.5F, 2.0F};
    private static final Map<String, Shape> SHAPES = new HashMap<>();

    static {
        SHAPES.put("caraxes", new Shape(1.2F, 35.0F, -119.5F,
            new float[][]{{34.46F, 85.1F}, {34.46F, 123.1F}, {35.2F, 167.1F}, {34.15F, 209.9F}, {35.15F, 249.7F}}, HOTD_R, 128.0F, 35.75F, -34.0F));
        SHAPES.put("syrax", new Shape(0.65F * 1.35F, 34.65F, -75.1F,
            new float[][]{{34.46F, 68.1F}, {34.46F, 98.1F}, {34.46F, 141.1F}, {34.46F, 179.85F}, {35.45F, 208.9F}}, HOTD_R, 128.0F, 35.75F, -31.94F));
        float[][] drogonTail = {{56.0F, 43.0F}, {56.0F, 121.0F}, {56.0F, 207.0F}, {56.0F, 234.5F}, {56.0F, 262.0F}};
        float[] drogonR = {11.6F, 8.6F, 5.1F, 2.6F, 2.6F};
        SHAPES.put("drogon", new Shape(0.5F * 1.35F, 54.8F, -146.7F, drogonTail, drogonR, 150.34F, 55.7F, -68.8F));
        SHAPES.put("rhaegal", new Shape(0.5F * 1.25F, 54.8F, -146.7F, drogonTail, drogonR, 150.34F, 55.7F, -68.8F));
        SHAPES.put("viserion", new Shape(0.5F * 1.25F, 54.8F, -146.7F, drogonTail, drogonR, 150.34F, 55.7F, -68.8F));
        SHAPES.put("dreamfyre", new Shape(0.5F * 1.7F, 54.8F, -146.7F, drogonTail, drogonR, 150.34F, 55.7F, -68.8F));
        SHAPES.put("meleys", new Shape(0.5F * 1.6F, 54.46F, -172.64F,
            new float[][]{{56.0F, 61.0F}, {56.0F, 139.0F}, {56.0F, 225.0F}, {56.0F, 252.5F}, {56.0F, 282.0F}}, new float[]{7.8F, 4.3F, 2.1F, 1.8F, 1.5F},
            150.34F, 55.7F, -68.8F));
        SHAPES.put("vhagar", new Shape(1.424F, 80.0F, -376.0F,
            new float[][]{{118.0F, 100.0F}, {106.0F, 195.0F}, {94.0F, 290.0F}, {92.0F, 352.0F}, {90.0F, 420.0F}}, new float[]{28.0F, 22.0F, 14.0F, 9.0F, 6.0F},
            262.0F, 130.0F, -160.0F));
        hotd("arrax", 0.7F, -81.79F);
        hotd("seasmoke", 1.05F, -78.12F);
        hotd("vermax", 0.78F, -81.79F);
        SHAPES.put("sunfyre", new Shape(1.04F, 35.26F, -101.57F,
            new float[][]{{35.4F, 54.05F}, {35.4F, 70.55F}, {35.4F, 91.06F}, {35.4F, 109.95F}, {35.4F, 160.0F}}, new float[]{4.7F, 3.4F, 2.25F, 1.4F, 1.0F},
            128.0F, 35.75F, -33.94F));
        hotd("moondancer", 0.63F, -78.12F);
        hotd("tessarion", 0.9F, -76.12F);
        hotd("vermithor", 2.12F, -76.12F);
        hotd("silverwing", 1.79F, -78.12F);
        hotd("sheepstealer", 1.6F, -68.6F);
        hotd("grey_ghost", 0.99F, -79.79F);
        hotd("cannibal", 2.5F, -66.12F);
        hotd("tyraxes", 0.69F, -77.12F);
        hotd("morning", 0.48F, -76.12F);
        hotd("stormcloud", 0.58F, -76.12F);
        hotd("shrykos", 0.64F, -76.12F);
        hotd("morghul", 0.63F, -78.12F);
        hotd("balerion", 4.21F, -78.12F);
        hotd("meraxes", 2.05F, -76.12F);
    }

    private static void hotd(String name, float scale, float mouthZ) {
        SHAPES.put(name, new Shape(scale, 34.0F, mouthZ, HOTD_TAIL, HOTD_R, 128.0F, 35.75F, -33.94F));
    }

    private DragonBody() {
    }

    static Shape shape(CaraxesEntity d) {
        Shape s = SHAPES.get(DragonSizes.nameOf(d));
        return s != null ? s : SHAPES.get("caraxes");
    }

    /**
     * The boxes of the dragon at the given place and heading.
     *
     * @param spread wings spread (in the air or taking off) instead of folded
     */
    public static AABB[] boxes(CaraxesEntity d, double x, double y, double z, float yawDeg, boolean spread) {
        Shape s = shape(d);
        double px = s.scale() / 16.0;
        double w = d.getBbWidth();
        double h = d.getBbHeight();
        float yaw = yawDeg * ((float)Math.PI / 180.0F);
        // forward and right in the world
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
        Frame fr = new Frame(x, y, z, fx, fz, rx, rz);
        AABB[] out = new AABB[COUNT];

        double half = Math.max(0.5, w * 0.45);
        double bodyY = s.tail()[0][0] * px;
        double top = Math.max(h * 0.92, bodyY + s.tailR()[0] * px * 2.0);
        double shoulder = -(s.palmZ() - 0.08 * s.palmX()) * px; // forward of the middle
        double hip = -s.tail()[0][1] * px;                      // behind the middle (negative)
        double mid = (shoulder + hip) * 0.5;
        out[TORSO_FRONT] = fr.box(-half, half, 0.0, top, mid, shoulder);
        out[TORSO_BACK] = fr.box(-half, half, 0.0, top * 0.95, hip, mid);

        // neck and head, from the shoulders to the mouth
        double neckR = Math.max(0.45, w * 0.13);
        double headR = Math.max(0.6, w * 0.19);
        double headF = -s.mouthZ() * px;
        double headY = Math.max(s.mouthY() * px, bodyY);
        double neckY0 = Math.max(bodyY, top * 0.7);
        double nA = shoulder + (headF - shoulder) * 0.45;
        double nAy = neckY0 + (headY - neckY0) * 0.45;
        out[NECK_A] = fr.seg(0, neckY0, shoulder, 0, nAy, nA, neckR * 1.2);
        out[NECK_B] = fr.seg(0, nAy, nA, 0, headY, headF - headR, neckR);
        out[HEAD] = fr.box(-headR, headR, headY - headR, headY + headR, headF - headR * 1.8, headF + headR * 0.4);

        // tail
        float[][] t = s.tail();
        for (int i = 0; i < 4; i++) {
            double r0 = Math.max(0.3, s.tailR()[i] * px * 1.6);
            out[TAIL + i] = fr.seg(0, t[i][0] * px, -t[i][1] * px, 0, t[i + 1][0] * px, -t[i + 1][1] * px, r0);
        }

        // wings
        double palmX = s.palmX() * px;
        double palmY = s.palmY() * px;
        double lead = -s.palmZ() * px;
        for (int side = 0; side < 2; side++) {
            double sg = side == 0 ? 1.0 : -1.0;
            int base = side == 0 ? WING_R : WING_L;
            if (spread) {
                double x0 = half * 0.8;
                double tip = palmX * 1.4;
                double thick = Math.max(0.3, palmX * 0.12);
                for (int k = 0; k < 3; k++) {
                    double a = x0 + (tip - x0) * k / 3.0;
                    double b = x0 + (tip - x0) * (k + 1) / 3.0;
                    double chord = palmX * (0.55 - 0.13 * k);
                    double sweep = palmX * 0.08 * k;
                    double zl = lead - sweep;
                    out[base + k] = fr.box(sg > 0 ? a : -b, sg > 0 ? b : -a, palmY - thick, palmY + thick, zl - chord, zl + palmX * 0.05);
                }
            } else {
                double x0 = half * 0.7;
                double x1 = half + palmX * 0.12;
                double y0 = Math.max(bodyY, palmY * 0.9);
                double y1 = palmY + palmX * 0.35;
                AABB folded = fr.box(sg > 0 ? x0 : -x1, sg > 0 ? x1 : -x0, y0, y1, lead - palmX * 0.6, lead + palmX * 0.1);
                out[base] = folded;
                out[base + 1] = folded;
                out[base + 2] = folded;
            }
        }
        return out;
    }

    /** Dragon-local to world: x to the right, y up, z forward. */
    private record Frame(double ox, double oy, double oz, double fx, double fz, double rx, double rz) {
        AABB box(double x0, double x1, double y0, double y1, double z0, double z1) {
            double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, minZ = Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
            for (int i = 0; i < 4; i++) {
                double lx = (i & 1) == 0 ? x0 : x1;
                double lz = (i & 2) == 0 ? z0 : z1;
                double wx = this.ox + this.rx * lx + this.fx * lz;
                double wz = this.oz + this.rz * lx + this.fz * lz;
                minX = Math.min(minX, wx);
                maxX = Math.max(maxX, wx);
                minZ = Math.min(minZ, wz);
                maxZ = Math.max(maxZ, wz);
            }
            return new AABB(minX, this.oy + Math.min(y0, y1), minZ, maxX, this.oy + Math.max(y0, y1), maxZ);
        }

        /** A limb from one point to another, r thick (as a box around both ends). */
        AABB seg(double x0, double y0, double z0, double x1, double y1, double z1, double r) {
            double ax = this.ox + this.rx * x0 + this.fx * z0;
            double az = this.oz + this.rz * x0 + this.fz * z0;
            double bx = this.ox + this.rx * x1 + this.fx * z1;
            double bz = this.oz + this.rz * x1 + this.fz * z1;
            return new AABB(Math.min(ax, bx) - r, this.oy + Math.min(y0, y1) - r, Math.min(az, bz) - r,
                Math.max(ax, bx) + r, this.oy + Math.max(y0, y1) + r, Math.max(az, bz) + r);
        }
    }
}
