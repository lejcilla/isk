package com.bloodwyrm.caraxes.client.anim;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import net.minecraft.util.Mth;

public final class FireBreathPose {
    private static final float WINDUP_END = 0.6F;
    private static final float LUNGE_END = 0.82000005F;
    private static final String[] NECK = new String[]{"Neck", "Neck3", "Neck2", "Neck4", "drogon2"};
    private static final float[] PITCH_SHARE = new float[]{0.3F, 0.22F, 0.2F, 0.16F, 0.12F};
    private static final float[] YAW_SHARE = new float[]{0.3F, 0.24F, 0.2F, 0.15F, 0.11F};
    private static final float[] COIL = new float[]{-34.0F, -16.0F, 18.0F, 26.0F, 24.0F};

    private FireBreathPose() {
    }

    private static float smooth(float edge0, float edge1, float x) {
        float t = Mth.clamp((x - edge0) / (edge1 - edge0), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    public static void apply(BedrockModel model, AnimInput in, CaraxesAnimator.State st, double now, float dt) {
        boolean active = in.fireTicks > 0;
        if (active && !st.fireActive) {
            st.fireActive = true;
            st.fireStart = now - (double)(in.fireTicks - 1) / 20.0;
        } else if (!active && st.fireActive) {
            st.fireActive = false;
            st.fireEnd = now;
        }

        float target = active ? 1.0F : 0.0F;
        float rate = active ? 7.0F : 2.2F;
        st.fireW = st.fireW + (target - st.fireW) * Math.min(1.0F, rate * dt);
        if (st.fireW < 0.002F) {
            st.fireW = 0.0F;
        } else {
            float t = (float)((active ? now : st.fireEnd) - st.fireStart);
            float aimP = Mth.clamp(in.aimPitch, -45.0F, 75.0F);
            float aimY = Mth.clamp(in.aimYaw, -70.0F, 70.0F);
            float k = Math.min(1.0F, 10.0F * dt);
            st.fireAimPitch = st.fireAimPitch + (aimP - st.fireAimPitch) * k;
            st.fireAimYaw = st.fireAimYaw + (aimY - st.fireAimYaw) * k;
            float rear = smooth(0.0F, 0.54F, t) * (1.0F - smooth(0.6F, 0.82000005F, t));
            float hold = smooth(0.6F, 0.82000005F, t);
            float snap = smooth(0.6F, 0.82000005F, t) * (1.0F - smooth(0.82000005F, 1.1700001F, t));
            float w = st.fireW;
            float time = (float)now;
            float tremble = Mth.sin(time * 37.0F) * 0.6F + Mth.sin(time * 23.0F) * 0.4F;
            float wobbleP = Mth.sin(time * 6.1F) * 1.2F;
            float wobbleY = Mth.sin(time * 4.3F) * 1.6F;

            for (int i = 0; i < NECK.length; i++) {
                ModelBone b = model.bone(NECK[i]);
                if (b != null) {
                    float pitch = COIL[i] * rear + (st.fireAimPitch * PITCH_SHARE[i] + wobbleP * PITCH_SHARE[i]) * hold + 7.0F * snap * (i >= 2 ? 1.0F : 0.3F);
                    if (i == NECK.length - 1) {
                        pitch -= 9.0F * hold;
                    }

                    float yaw = (st.fireAimYaw + wobbleY) * YAW_SHARE[i] * (hold + rear * 0.4F);
                    setBlend(b, -pitch, -yaw, 0.0F, w);
                }
            }

            ModelBone jaw = model.bone("jaw");
            if (jaw != null) {
                float open = 10.0F * rear + (42.0F + tremble * 3.0F) * hold;
                setBlend(jaw, -open, 0.0F, 0.0F, w);
            }

            ModelBone tongue = model.bone("tongue");
            if (tongue != null) {
                tongue.rotX = Mth.lerp(w * hold, tongue.rotX, tongue.restRotX + (float)Math.toRadians(15.0));
            }

            ModelBone chest = model.bone("drogon3");
            if (chest != null) {
                chest.rotX = chest.rotX + (float)Math.toRadians((double)(6.0F * rear - 3.0F * snap)) * w;
            }

            ModelBone tail = model.bone("Tail");
            if (tail != null) {
                tail.rotX = tail.rotX + (float)Math.toRadians((double)(-8.0F * rear + 5.0F * snap)) * w;
            }

            ModelBone tail3 = model.bone("Tail3");
            if (tail3 != null) {
                tail3.rotY = tail3.rotY + (float)Math.toRadians((double)(10.0F * snap * Mth.sin(time * 9.0F))) * w;
            }
        }
    }

    private static void setBlend(ModelBone b, float xDeg, float yDeg, float zDeg, float w) {
        b.rotX = Mth.lerp(w, b.rotX, b.restRotX + (float)Math.toRadians((double)xDeg));
        b.rotY = Mth.lerp(w, b.rotY, b.restRotY + (float)Math.toRadians((double)yDeg));
        b.rotZ = Mth.lerp(w, b.rotZ, b.restRotZ + (float)Math.toRadians((double)zDeg));
    }
}
