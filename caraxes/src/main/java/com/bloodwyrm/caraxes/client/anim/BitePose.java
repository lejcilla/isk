package com.bloodwyrm.caraxes.client.anim;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import com.bloodwyrm.caraxes.entity.ai.DragonAction;
import net.minecraft.util.Mth;

/**
 * Head, neck and jaw for the dragon's own actions, layered on top of whatever it is doing: a lunging bite, prey held and
 * thrashed in the jaws and flung aside, a low warning growl, a roar. Negative X lowers the head and opens the jaw.
 */
public final class BitePose {
    private static final String[] NECK = new String[]{"Neck", "Neck3", "Neck2", "Neck4", "drogon2"};
    private static final float[] SHARE = new float[]{0.3F, 0.24F, 0.2F, 0.15F, 0.11F};

    private BitePose() {
    }

    private static float smooth(float a, float b, float x) {
        float t = Mth.clamp((x - a) / (b - a), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    /** Rises from {@code a} to {@code b}, holds, falls from {@code c} to {@code d}. */
    private static float pulse(float a, float b, float c, float d, float x) {
        return smooth(a, b, x) * (1.0F - smooth(c, d, x));
    }

    public static void apply(BedrockModel model, AnimInput in, CaraxesAnimator.State st, double now, float dt) {
        DragonAction action = DragonAction.byId(in.action);
        if (action != DragonAction.NONE) {
            st.biteAction = in.action;
            st.biteAge = in.actionAge;
        } else {
            st.biteAge += dt;
        }
        boolean on = action != DragonAction.NONE;
        st.biteW += ((on ? 1.0F : 0.0F) - st.biteW) * Math.min(1.0F, (on ? 10.0F : 4.0F) * dt);
        if (st.biteW < 0.003F) {
            st.biteW = 0.0F;
            return;
        }

        float w = st.biteW;
        float t = st.biteAge;
        float time = (float)now;
        float pitch = 0.0F;   // whole-neck pitch, degrees; positive = head down
        float headPitch = 0.0F;
        float yaw = 0.0F;     // positive = to its right
        float roll = 0.0F;
        float jaw = 0.0F;     // degrees open
        float chest = 0.0F;
        switch (DragonAction.byId(st.biteAction)) {
            case SNAP -> {
                // rear back, lunge down and forward, jaws shut with a snap, recover
                float rear = pulse(0.0F, 0.2F, 0.22F, 0.34F, t);
                float lunge = pulse(0.22F, 0.36F, 0.5F, 0.85F, t);
                pitch = -14.0F * rear + 26.0F * lunge;
                headPitch = 6.0F * lunge;
                jaw = 38.0F * smooth(0.05F, 0.3F, t) * (1.0F - smooth(0.36F, 0.44F, t));
                chest = 4.0F * rear - 3.0F * lunge;
            }
            case HOLD -> {
                // prey clamped in the jaws, head held up and a little back
                pitch = -10.0F;
                headPitch = 8.0F;
                jaw = 12.0F + Mth.sin(time * 9.0F) * 1.5F;
            }
            case SHAKE -> {
                // violent thrashing from side to side
                float shake = Mth.sin(time * 20.0F);
                pitch = -6.0F + Mth.sin(time * 40.0F) * 7.0F;
                yaw = shake * 34.0F;
                roll = -shake * 16.0F;
                headPitch = 6.0F;
                jaw = 12.0F;
            }
            case TOSS -> {
                // a heave up and to the side, the jaws open and the prey flies
                float heave = pulse(0.0F, 0.3F, 0.45F, 0.9F, t);
                pitch = -26.0F * heave;
                yaw = 30.0F * heave;
                roll = 10.0F * heave;
                jaw = 10.0F + 30.0F * pulse(0.25F, 0.35F, 0.5F, 0.8F, t);
            }
            case WARN -> {
                // head low and forward, lips drawn back, a trembling growl
                float tremble = Mth.sin(time * 31.0F) * 0.6F + Mth.sin(time * 19.0F) * 0.4F;
                float k = smooth(0.0F, 0.3F, t);
                pitch = 14.0F * k;
                headPitch = -10.0F * k;
                jaw = (16.0F + tremble * 3.0F) * k;
                chest = 3.0F * k;
            }
            case ROAR -> {
                // rears up, jaws wide, the whole neck shuddering; the head sweeps slowly a little to one side and the
                // other as it roars
                float k = smooth(0.0F, 0.45F, t) * (1.0F - smooth(2.0F, 2.5F, t));
                float tremble = Mth.sin(time * 27.0F) * 0.7F + Mth.sin(time * 17.0F) * 0.3F;
                float sweep = Mth.sin(t * 2.7F);
                pitch = -24.0F * k + tremble * 1.5F * k;
                headPitch = 16.0F * k;
                yaw = 5.0F * sweep * k;
                roll = -2.0F * sweep * k;
                jaw = (48.0F + tremble * 4.0F) * k;
                chest = 6.0F * k;
            }
            default -> {
            }
        }

        for (int i = 0; i < NECK.length; i++) {
            ModelBone b = model.bone(NECK[i]);
            if (b != null) {
                float p = pitch * SHARE[i] * 2.2F + (i == NECK.length - 1 ? headPitch : 0.0F);
                b.rotX += (float)Math.toRadians(-p) * w;
                b.rotY += (float)Math.toRadians(-yaw * SHARE[i] * 2.2F) * w;
                b.rotZ += (float)Math.toRadians(roll * SHARE[i] * 2.2F) * w;
            }
        }
        ModelBone j = model.bone("jaw");
        if (j != null) {
            j.rotX += (float)Math.toRadians(-jaw) * w;
        }
        ModelBone c = model.bone("drogon3");
        if (c != null) {
            c.rotX += (float)Math.toRadians(chest) * w;
        }
    }
}
