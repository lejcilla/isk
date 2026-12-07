package com.bloodwyrm.caraxes.client.anim;

import com.bloodwyrm.caraxes.client.DragonProfile;
import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class LocomotionRig {
    static final int RW = 0;
    static final int LW = 1;
    static final int RH = 2;
    static final int LH = 3;
    private static final float[] PHASE = new float[]{0.75F, 0.25F, 0.5F, 0.0F};
    private static final String[] STANCE_BONES = new String[]{
        "rightwing2",
        "rightwing4",
        "rightwing9",
        "leftwing2",
        "leftwing4",
        "leftwing9",
        "Legright",
        "Legright2",
        "Legright3",
        "Legright4",
        "Legleft",
        "Legleft2",
        "Legleft3",
        "Legleft4"
    };
    private static final String[] TAIL = new String[]{"Tail", "Tail2", "Tail3", "Tail4", "Tail5"};

    private LocomotionRig() {
    }

    private static void build(LocomotionRig.State st, BedrockModel m) {
        st.built = m;
        DragonProfile p = m.profile;
        st.limbs[0].ik = wing(m, "right", 1.0F, p);
        st.limbs[1].ik = wing(m, "left", -1.0F, p);
        st.limbs[2].ik = leg(m, "right", p.heelRight, p.toeRight);
        st.limbs[3].ik = leg(m, "left", p.heelLeft, p.toeLeft);
    }

    private static LimbIK wing(BedrockModel m, String side, float mirror, DragonProfile p) {
        return new LimbIK.Builder(m)
            .bone(side + "wing2")
            .axis(0, 3.0F, -40.0F, 40.0F)
            .axis(1, 1.2F, -45.0F, 45.0F)
            .axis(2, 0.8F, -50.0F, 50.0F)
            .bone(side + "wing3")
            .bone(side + "wing4")
            .axis(1, 1.5F, -50.0F, 50.0F)
            .axis(2, 1.0F, -60.0F, 60.0F)
            .bone(side + "wing8")
            .bone(side + "wing9")
            .axis(0, 6.0F, -30.0F, 30.0F)
            .axis(1, 6.0F, -30.0F, 30.0F)
            .axis(2, 4.0F, -40.0F, 40.0F)
            .point(mirror * p.wingPalm.x, p.wingPalm.y, p.wingPalm.z)
            .bone(side + "wing14")
            .point(mirror * p.wingClaw.x, p.wingClaw.y, p.wingClaw.z)
            .build();
    }

    private static LimbIK leg(BedrockModel m, String side, Vector3f heel, Vector3f toe) {
        return new LimbIK.Builder(m)
            .bone("Leg" + side)
            .axis(0, 0.4F, -80.0F, 80.0F)
            .axis(1, 4.0F, -20.0F, 20.0F)
            .axis(2, 3.0F, -25.0F, 25.0F)
            .bone("Leg" + side + "2")
            .axis(0, 0.4F, -90.0F, 90.0F)
            .bone("Leg" + side + "3")
            .axis(0, 0.6F, -90.0F, 90.0F)
            .bone("Leg" + side + "4")
            .axis(0, 0.8F, -80.0F, 80.0F)
            .point(heel.x, heel.y, heel.z)
            .point(toe.x, toe.y, toe.z)
            .build();
    }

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

    public static void apply(BedrockModel m, CaraxesAnimator.State anim, LocomotionRig.Frame f, LocomotionRig.Terrain terrain, double now) {
        LocomotionRig.State st = anim.loco;
        if (st.built != m) {
            build(st, m);
        }

        for (LocomotionRig.Limb l : st.limbs) {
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

            for (LocomotionRig.Limb lx : st.limbs) {
                lx.planted = false;
                lx.swinging = false;
                lx.weight = 0.0F;
            }

            st.bodyPitch = 0.0F;
            st.bodyRoll = 0.0F;
            st.bodyY = Double.NaN;
        } else {
            float yawR = f.yaw * (float) (Math.PI / 180.0);
            double fx = -Math.sin((double)yawR);
            double fz = Math.cos((double)yawR);
            double lx = Math.cos((double)yawR);
            double lz = Math.sin((double)yawR);
            double vx = f.vx;
            double vz = f.vz;
            float speed = (float)Math.sqrt(vx * vx + vz * vz);
            st.speed = RigMath.approach(st.speed, speed, dt, 0.25F);
            float turn = Math.abs(f.yawRate) * (float) (Math.PI / 180.0);
            float effective = st.speed + turn * 5.0F;
            // a big dragon (DragonProfile.gait) strides further at the same speed: fewer, longer steps, the feet
            // lifted higher, and it lets them stray further from under it before it shuffles them
            float k = m.profile.strideScale;
            float heavy = m.profile.stepWeight;
            st.stride = (3.0F + 0.3F * Math.min(10.0F, st.speed)) * k;
            float cadence = Math.min(1.9F, effective / st.stride);
            if (st.moving ? effective < 0.25F : effective > 0.45F) {
                st.moving = !st.moving;
            }

            float duty = 0.76F - 0.03F * Math.min(7.0F, st.speed);
            RigMath.entityToModel(st.base, f.yaw, 0.0F, 0.0F);
            float[] homeX = new float[4];
            float[] homeY = new float[4];
            float[] homeZ = new float[4];
            float[] subX = new float[4];
            float[] subY = new float[4];
            float[] subZ = new float[4];

            for (int i = 0; i < 4; i++) {
                LocomotionRig.Limb lxx = st.limbs[i];
                rootOf(st.base, lxx.ik, st.root);
                lxx.ik.contacts(st.root, st.contacts);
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
                LocomotionRig.Limb lxx = st.limbs[i];
                double hx = f.x + (double)homeX[i];
                double hz = f.z + (double)homeZ[i];
                double hy = f.y + (double)homeY[i];
                double ground = surface(terrain, hx, f.y, hz, lxx.front);
                float lifted = homeY[i];
                lxx.animLift = RigMath.approach(lxx.animLift, lifted, dt, 0.08F);
                float engage = 1.0F - RigMath.smooth((lxx.animLift - (lxx.front ? 0.9F : 0.5F)) / 0.7F);
                engage *= anim.limbEngage(i < 2);
                if (!st.primed || !lxx.planted && !lxx.swinging) {
                    if (engage > 0.05F && !Double.isNaN(ground)) {
                        if (!st.primed && anim.limbEngage(i < 2) > 0.9F) {
                            plant(lxx, hx, ground, hz);
                        } else {
                            startSwing(lxx, hx, hy, hz, hx, ground, hz, 0.32F, lxx.front ? 0.35F : 0.2F, false);
                        }
                    } else {
                        lxx.cx = hx;
                        lxx.cy = hy;
                        lxx.cz = hz;
                    }
                }

                double lead = Math.min((double)(st.stride * 0.45F), (double)st.speed * (double)(duty / Math.max(0.2F, cadence)) * 0.5);
                double sp = Math.max(1.0E-4, (double)st.speed);
                double tx = hx + (st.moving ? vx / sp * lead : 0.0);
                double tz = hz + (st.moving ? vz / sp * lead : 0.0);
                if (lxx.swinging) {
                    if (!lxx.settle && lxx.swingT < 0.75F) {
                        double gy = surface(terrain, tx, f.y, tz, lxx.front);
                        if (!Double.isNaN(gy)) {
                            lxx.tx = tx;
                            lxx.tz = tz;
                            lxx.ty = gy;
                        }
                    }

                    lxx.swingT = lxx.swingT + dt / Math.max(0.05F, lxx.swingDur);
                    if (lxx.swingT >= 1.0F) {
                        plant(lxx, lxx.tx, lxx.ty, lxx.tz);
                    }
                } else if (lxx.planted && engage > 0.05F) {
                    double ex = lxx.px - hx;
                    double ez = lxx.pz - hz;
                    double err = Math.sqrt(ex * ex + ez * ez);
                    double gyHome = Double.isNaN(ground) ? lxx.py : ground;
                    boolean step = false;
                    float dur = 0.0F;
                    if (st.moving) {
                        double u = st.phase + (double)PHASE[i];
                        int cycle = (int)Math.floor(u);
                        double frac = u - (double)cycle;
                        if (frac >= (double)duty && cycle != lxx.lastCycle) {
                            lxx.lastCycle = cycle;
                            step = true;
                            dur = (1.0F - duty) / Math.max(0.3F, cadence);
                        }
                    } else if (!anySwinging(st) && (err > (double)((lxx.front ? 1.3F : 0.8F) * k) || Math.abs(lxx.py - gyHome) > 0.45)) {
                        step = mostDisplaced(st, i, homeX, homeZ, f);
                        dur = lxx.front ? 0.5F : 0.42F;
                    }

                    if (!step && err > (double)((lxx.front ? 4.5F : 2.4F) * k)) {
                        step = true;
                        dur = 0.3F;
                    }

                    if (step) {
                        double gy = surface(terrain, tx, f.y, tz, lxx.front);
                        if (Double.isNaN(gy)) {
                            gy = gyHome;
                        }

                        float lift = ((lxx.front ? 0.85F : 0.5F) + 0.06F * st.speed) * (float)Math.pow((double)k, 0.8);
                        startSwing(lxx, lxx.px, lxx.py, lxx.pz, tx, gy, tz, dur, lift, !st.moving);
                    }
                }

                if (lxx.planted) {
                    lxx.cx = lxx.px;
                    lxx.cy = lxx.py;
                    lxx.cz = lxx.pz;
                } else if (lxx.swinging) {
                    float s = Math.min(1.0F, lxx.swingT);
                    // a heavy foot gets over its target a little early and comes straight down onto it
                    float h = RigMath.smooth(Math.min(1.0F, s / (1.0F - 0.05F * Math.min(2.0F, heavy - 1.0F))));
                    float v = RigMath.smooth(Math.min(1.0F, Math.max(0.0F, s * 1.5F - 0.15F)));
                    double top = Math.max(lxx.sy, lxx.ty);
                    double arc = swingArc(s, heavy) * (double)lxx.lift;
                    lxx.cx = lxx.sx + (lxx.tx - lxx.sx) * (double)h;
                    lxx.cz = lxx.sz + (lxx.tz - lxx.sz) * (double)h;
                    double base = lxx.ty > lxx.sy
                        ? lxx.sy + (top - lxx.sy) * (double)v
                        : lxx.sy + (lxx.ty - lxx.sy) * (double)RigMath.smooth(Math.max(0.0F, s * 1.3F - 0.3F));
                    lxx.cy = base + arc;
                }

                float wTarget = !lxx.planted && !lxx.swinging ? 0.0F : engage;
                lxx.weight = RigMath.approach(lxx.weight, wTarget, dt, wTarget > lxx.weight ? 0.12F : 0.2F);
                st.debugTargets[i][0] = lxx.cx;
                st.debugTargets[i][1] = lxx.cy;
                st.debugTargets[i][2] = lxx.cz;
            }

            if (st.moving) {
                st.phase += (double)(cadence * dt);
            }

            if (st.phase > 10000.0) {
                st.phase -= 10000.0;

                for (LocomotionRig.Limb lxxx : st.limbs) {
                    lxxx.lastCycle -= 10000;
                }
            }

            st.primed = true;
            float gw = RigMath.smooth(groundTarget);
            double front = 0.0;
            double hind = 0.0;
            float wf = 0.0F;
            float wh = 0.0F;
            double leftF = 0.0;
            double rightF = 0.0;

            for (int i = 0; i < 4; i++) {
                LocomotionRig.Limb lxxx = st.limbs[i];
                double foothold = lxxx.weight > 0.01F
                    ? lxxx.cy - (lxxx.swinging ? swingArc(Math.min(1.0F, lxxx.swingT), heavy) * (double)lxxx.lift : 0.0)
                    : f.y;
                double hgt = (double)lxxx.weight * foothold + (double)(1.0F - lxxx.weight) * f.y;
                if (lxxx.front) {
                    front += hgt;
                    wf++;
                    if (i == 0) {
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
            float span = Math.max(4.0F, (homeZ[0] + homeZ[1]) * 0.5F - (homeZ[2] + homeZ[3]) * 0.5F);
            float pitchT = (float)Math.toDegrees(Math.atan2(front - hind, (double)span));
            pitchT = Math.max(-35.0F, Math.min(35.0F, pitchT));
            float wingSpan = (float)Math.max(6.0, Math.abs((double)(homeX[1] - homeX[0])));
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
                float offY = (float)(st.bodyY - f.y) * 16.0F / 2.0F;
                body.posY += gw * offY;
                body.rotX = body.rotX + gw * (float)Math.toRadians((double)st.bodyPitch);
                body.rotZ = body.rotZ + gw * (float)Math.toRadians((double)(-st.bodyRoll));
                addX(m, "Neck", 0.35F * gw * st.bodyPitch);
                addX(m, "Neck2", 0.2F * gw * st.bodyPitch);
                addX(m, "drogon2", 0.25F * gw * st.bodyPitch);
            }

            walkLife(m, st, anim.walkWeight() * gw, now);
            headClearance(m, st, f, terrain, gw);
            RigMath.entityToModel(st.base, f.yaw, 0.0F, 0.0F);

            for (int ix = 0; ix < 4; ix++) {
                LocomotionRig.Limb lxxx = st.limbs[ix];
                if (lxxx.weight > 0.001F) {
                    rootOf(st.base, lxxx.ik, st.root);
                    lxxx.ik.contacts(st.root, st.contacts);
                    float cx = (float)(lxxx.cx - f.x);
                    float cy = (float)(lxxx.cy - f.y);
                    float cz = (float)(lxxx.cz - f.z);
                    st.targets[1].set(cx, cy, cz);
                    float hxx = cx + subX[ix];
                    float hzx = cz + subZ[ix];
                    float hyx = cy + subY[ix];
                    if (!lxxx.front) {
                        double heelGround = surface(terrain, f.x + (double)hxx, lxxx.cy, f.z + (double)hzx, false);
                        float swingHeel = lxxx.swinging ? 0.5F * (float)Math.sin(Math.PI * (double)Math.min(1.0F, lxxx.swingT * 1.4F)) * lxxx.lift : 0.0F;
                        if (!Double.isNaN(heelGround)) {
                            hyx = Math.max(cy - 0.6F, Math.min(cy + 0.6F, (float)(heelGround - f.y)));
                        } else {
                            hyx = cy;
                        }

                        hyx += swingHeel;
                    }

                    st.targets[0].set(hxx, hyx, hzx);
                    st.weights[0] = lxxx.front ? 0.25F : 0.6F;
                    st.weights[1] = 1.0F;
                    lxxx.ik.solve(st.root, st.targets, st.weights, gw * lxxx.weight, 10);
                }
            }
        }
    }

    private static void headClearance(BedrockModel m, LocomotionRig.State st, LocomotionRig.Frame f, LocomotionRig.Terrain terrain, float gw) {
        ModelBone head = m.bone("drogon2");
        ModelBone neck = m.bone("Neck");
        if (head != null && neck != null && gw > 0.01F) {
            for (int pass = 0; pass < 2; pass++) {
                RigMath.entityToModel(st.root, f.yaw, 0.0F, 0.0F);
                RigMath.applyChain(st.root, head);
                Vector3f c = m.profile.chin;
                Vector3f chin = st.root.transformPosition(c.x / 16.0F, c.y / 16.0F, c.z / 16.0F, new Vector3f());
                RigMath.entityToModel(st.root, f.yaw, 0.0F, 0.0F);
                RigMath.applyChain(st.root, neck);
                Vector3f root = st.root.transformPosition(neck.pivotX / 16.0F, neck.pivotY / 16.0F, neck.pivotZ / 16.0F, new Vector3f());
                // the scan looks 11 blocks down from its start: on a dragon as tall as Vhagar the neck root is higher
                // than that above the ground, so start at most 9 blocks above the chin
                double top = Math.min((double)Math.max(chin.y, root.y) + 1.0, (double)chin.y + 9.0);
                double ground = terrain.surface(f.x + (double)chin.x, f.y + top, f.z + (double)chin.z);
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

    /** Height of a swinging foot over its path (0..1) at swing time s: a heavy foot (DragonProfile.stepWeight)
     * goes up sooner and comes down faster, so it lands with a thump instead of easing down. */
    private static double swingArc(float s, float heavy) {
        double a = 1.0 / (1.0 + 0.15 * (double)Math.max(0.0F, heavy - 1.0F));
        return Math.sin(Math.PI * Math.pow((double)Math.max(0.0F, s), a));
    }

    private static void rootOf(Matrix4f base, LimbIK ik, Matrix4f out) {
        out.set(base);
        RigMath.applyChain(out, ik.chain[0].parent);
    }

    private static double surface(LocomotionRig.Terrain terrain, double x, double y, double z, boolean front) {
        return terrain.surface(x, y + (front ? 5.0 : 4.6), z);
    }

    private static void plant(LocomotionRig.Limb l, double x, double y, double z) {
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

    private static void startSwing(
        LocomotionRig.Limb l, double sx, double sy, double sz, double tx, double ty, double tz, float dur, float lift, boolean settle
    ) {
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

    private static boolean anySwinging(LocomotionRig.State st) {
        for (LocomotionRig.Limb l : st.limbs) {
            if (l.swinging) {
                return true;
            }
        }

        return false;
    }

    private static boolean mostDisplaced(LocomotionRig.State st, int index, float[] homeX, float[] homeZ, LocomotionRig.Frame f) {
        double best = -1.0;
        int bestI = -1;

        for (int i = 0; i < 4; i++) {
            LocomotionRig.Limb l = st.limbs[i];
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

    private static void walkLife(BedrockModel m, LocomotionRig.State st, float w, double now) {
        if (w > 0.001F) {
            float pace = Math.min(1.0F, st.speed / 3.0F);
            w *= 0.35F + 0.65F * pace;
            float tw = (float)((Math.PI * 2) * st.phase);
            // DragonProfile.stepWeight: a heavy walker drops onto every footfall (phase 0, 0.25, 0.5, 0.75, just
            // after it lands), sharply (the dip narrow, the rise slow) and in proportion to its size (poseScale, as
            // the clips' moves are); it rolls and swings more from side to side and nods its neck deeper. A light
            // walker (stepWeight 1) keeps the shared small bob, twice a cycle
            float heavy = Math.max(1.0F, m.profile.stepWeight);
            float sway = 1.0F + 0.4F * (heavy - 1.0F);
            ModelBone body = m.bone("Body3");
            if (body != null) {
                float drop;
                if (heavy > 1.0F) {
                    double dip = Math.pow(0.5 + 0.5 * Math.cos((double)(4.0F * tw - 0.75F)), 1.0 + 0.5 * (double)(heavy - 1.0F));
                    drop = 0.9F * heavy * (float)Math.sqrt((double)Math.max(1.0F, m.profile.poseScale)) * (float)dip;
                } else {
                    drop = 0.9F * (0.5F + 0.5F * (float)Math.cos((double)(2.0F * tw + 0.9F)));
                }

                body.posY = body.posY - w * drop;
                body.rotZ = body.rotZ + w * sway * (float)Math.toRadians(2.2 * Math.sin((double)tw));
                body.rotY = body.rotY + w * sway * (float)Math.toRadians(1.6 * Math.sin((double)tw + 0.4));
                body.rotX = body.rotX + w * heavy * (float)Math.toRadians(0.8 * Math.cos(2.0 * (double)tw));
            }

            addY(m, "Neck", -w * sway * 3.0F * (float)Math.sin((double)tw - 0.3));
            addY(m, "Neck2", -w * sway * 1.5F * (float)Math.sin((double)tw - 0.7));
            addY(m, "drogon2", w * sway * 2.8F * (float)Math.sin((double)tw - 0.5));
            addX(m, "Neck", w * heavy * 1.2F * (float)Math.cos((double)(2.0F * tw + 0.4F)));
            addX(m, "drogon2", -w * heavy * 1.0F * (float)Math.cos((double)(2.0F * tw + 0.4F)));

            for (int i = 0; i < TAIL.length; i++) {
                addY(m, TAIL[i], w * sway * (2.0F + 1.4F * (float)i) * (float)Math.sin((double)tw - 0.9 - 0.55 * (double)i));
            }
        }
    }

    private static void addX(BedrockModel m, String name, float deg) {
        ModelBone b = m.bone(name);
        if (b != null) {
            b.rotX = b.rotX - (float)Math.toRadians((double)deg);
        }
    }

    private static void addY(BedrockModel m, String name, float deg) {
        ModelBone b = m.bone(name);
        if (b != null) {
            b.rotY = b.rotY - (float)Math.toRadians((double)deg);
        }
    }

    public static final class Frame {
        public double x;
        public double y;
        public double z;
        public float yaw;
        public double vx;
        public double vz;
        public float yawRate;
        public boolean inWater;
    }

    static final class Limb {
        final boolean front;
        LimbIK ik;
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
        int lastCycle = Integer.MIN_VALUE;
        float weight;
        double cx;
        double cy;
        double cz;
        float animLift;

        Limb(boolean front) {
            this.front = front;
        }
    }

    public static final class State {
        final LocomotionRig.Limb[] limbs = new LocomotionRig.Limb[]{
            new LocomotionRig.Limb(true), new LocomotionRig.Limb(true), new LocomotionRig.Limb(false), new LocomotionRig.Limb(false)
        };
        BedrockModel built;
        boolean primed;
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
        public final double[][] debugTargets = new double[4][3];

        public String describe() {
            StringBuilder sb = new StringBuilder(String.format("phase %.2f %s v=%.1f", this.phase, this.moving ? "moving" : "standing", this.speed));

            for (LocomotionRig.Limb l : this.limbs) {
                sb.append(l.swinging ? " S" : (l.planted ? " P" : " -")).append(String.format("%.2f", l.weight));
            }

            return sb.toString();
        }
    }

    public interface Terrain {
        double surface(double var1, double var3, double var5);
    }
}
