package com.bloodwyrm.caraxes.client.anim;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;

final class LandingRig {
    static final float DURATION = 3.0F;
    static final float CLAWS_DOWN = 0.38F;
    static final double FOLD_DELAY = 1.9;
    private static final String[] TAIL = new String[]{"Tail", "Tail2", "Tail3", "Tail4", "Tail5"};
    private static final String[] FINGERS = new String[]{"wing13", "wing5", "wing1", "wing10"};

    private LandingRig() {
    }

    static void applyApproach(BedrockModel m, float a, double time) {
        if (!(a <= 0.001F)) {
            float s = RigMath.smooth(a);
            rotAdd(m, "Body3", -4.0F * s, 0.0F, 0.0F);
            rotAdd(m, "Neck", 16.0F * s, 0.0F, 0.0F);
            rotAdd(m, "Neck2", 9.0F * s, 0.0F, 0.0F);
            rotAdd(m, "Neck4", 6.0F * s, 0.0F, 0.0F);
            rotAdd(m, "drogon2", 10.0F * s, 0.0F, 0.0F);
            float sway = (float)Math.sin(time * 2.0 * Math.PI * 0.6);

            for (int i = 0; i < TAIL.length; i++) {
                rotAdd(m, TAIL[i], (i == 0 ? 34.0F : (i == 1 ? 14.0F : -3.0F - 2.0F * (float)i)) * s, 3.0F * s * sway * (float)(i + 1) * 0.5F, 0.0F);
            }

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

    static void applyTouchdown(BedrockModel m, LandingRig.State st) {
        if (st.active()) {
            float t = st.elapsed;
            float k = st.strength * st.fade;
            float out = 1.0F - RigMath.smooth((t - 2.4F) / 0.6F);
            k *= out;
            if (!(k <= 0.001F)) {
                float rear = 1.0F - RigMath.smooth(t / 0.42F);
                float pitchFwd = bump(t, 0.25F, 0.7F, 1.7F);
                float impact = bump(t, 0.0F, 0.16F, 0.75F);
                float crouch = bump(t, 0.1F, 0.55F, 1.9F);
                rotAdd(m, "Body3", k * (-30.0F * rear + 9.0F * pitchFwd), 0.0F, 0.0F);
                posAdd(m, "Body3", 0.0F, k * (-3.5F * impact - 5.0F * crouch), 0.0F);
                rotAdd(m, "Lowerbody", k * (6.0F * rear - 4.0F * pitchFwd), 0.0F, 0.0F);
                float dip = bump(t, 0.2F, 0.75F, 1.35F);
                float raise = bump(t, 1.15F, 1.75F, 2.7F);
                float roar = bump(t, 1.45F, 1.85F, 2.35F);
                rotAdd(m, "Neck", k * (14.0F * rear + 11.0F * dip - 16.0F * raise), 0.0F, 0.0F);
                rotAdd(m, "Neck3", k * (6.0F * dip - 4.0F * raise), 0.0F, 0.0F);
                rotAdd(m, "Neck2", k * (8.0F * rear + 10.0F * dip - 8.0F * raise), 0.0F, 0.0F);
                rotAdd(m, "Neck4", k * (5.0F * dip - 6.0F * raise), 0.0F, 0.0F);
                rotAdd(m, "drogon2", k * (8.0F * rear - 6.0F * dip - 14.0F * raise), 0.0F, 0.0F);
                rotAdd(m, "jaw", k * (10.0F * impact + 26.0F * roar), 0.0F, 0.0F);
                float lash = bump(t, 0.05F, 0.4F, 1.4F);

                for (int i = 0; i < TAIL.length; i++) {
                    float wave = (float)Math.sin((double)(t * 7.5F) - 0.8 * (double)i) * lash;
                    rotAdd(m, TAIL[i], k * ((i == 0 ? 10.0F : 4.0F) * rear - 3.0F * impact), k * (4.0F + 3.0F * (float)i) * wave, 0.0F);
                }

                float stroke = bump(t, 0.0F, 0.14F, 0.5F);
                float fan = bump(t, 0.25F, 0.6F, 2.5F);
                wingLand(m, "right", 1.0F, k, stroke, fan);
                wingLand(m, "left", -1.0F, k, stroke, fan);
            }
        }
    }

    private static void wingLand(BedrockModel m, String side, float mirror, float k, float stroke, float fan) {
        rotAdd(m, side + "wing2", k * 8.0F * stroke, mirror * k * 20.0F * stroke, mirror * k * -14.0F * stroke);
        rotAdd(m, side + "wing9", 0.0F, -mirror * k * 46.0F * fan, mirror * k * 8.0F * fan);

        for (int i = 0; i < FINGERS.length; i++) {
            rotAdd(m, side + FINGERS[i], 0.0F, -mirror * k * 3.0F * (float)i * fan, mirror * k * -4.0F * fan);
        }
    }

    static float bump(float t, float a, float b, float c) {
        if (!(t <= a) && !(t >= c)) {
            return t < b ? RigMath.smooth((t - a) / (b - a)) : 1.0F - RigMath.smooth((t - b) / (c - b));
        } else {
            return 0.0F;
        }
    }

    private static void rotAdd(BedrockModel m, String name, float x, float y, float z) {
        ModelBone b = m.bone(name);
        if (b != null) {
            b.rotX = b.rotX - (float)Math.toRadians((double)x);
            b.rotY = b.rotY - (float)Math.toRadians((double)y);
            b.rotZ = b.rotZ + (float)Math.toRadians((double)z);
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

    private static void blendRot(BedrockModel m, String name, float x, float y, float z, float w) {
        ModelBone b = m.bone(name);
        if (b != null) {
            float tx = b.restRotX + (float)Math.toRadians((double)(-x));
            float ty = b.restRotY + (float)Math.toRadians((double)(-y));
            float tz = b.restRotZ + (float)Math.toRadians((double)z);
            b.rotX = b.rotX + (tx - b.rotX) * w;
            b.rotY = b.rotY + (ty - b.rotY) * w;
            b.rotZ = b.rotZ + (tz - b.rotZ) * w;
        }
    }

    static final class State {
        float approach;
        double start = -1.0;
        float strength;
        float fade = 1.0F;
        float elapsed;

        boolean active() {
            return this.start >= 0.0;
        }

        float engage(boolean front) {
            if (this.active() && front) {
                float k = RigMath.smooth((this.elapsed - 0.38F) / 0.14F);
                return 1.0F - (1.0F - k) * this.fade;
            } else {
                return 1.0F;
            }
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

                if (walking > 0.5F && this.elapsed > 0.7F) {
                    this.fade = RigMath.approach(this.fade, 0.0F, dt, 0.25F);
                }

                if (this.elapsed >= 3.0F || this.fade < 0.01F) {
                    this.start = -1.0;
                    this.fade = 1.0F;
                }
            }
        }
    }
}
