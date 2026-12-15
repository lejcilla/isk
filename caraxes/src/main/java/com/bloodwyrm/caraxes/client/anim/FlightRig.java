package com.bloodwyrm.caraxes.client.anim;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;

public final class FlightRig {
    private static final String[] TAIL = new String[]{"Tail", "Tail2", "Tail3", "Tail4", "Tail5"};
    private static final String[] TOES = new String[]{"5", "6", "7", "8"};
    static float TRAIL_HIP = 78.0F;
    static float TRAIL_SPREAD = 26.0F;
    static float TRAIL_KNEE = 2.0F;
    static float TRAIL_ANKLE = 4.0F;
    static float TRAIL_FOOT = 18.0F;
    static float TRAIL_TOE = 30.0F;
    static float TRAIL_TOE_FAN = 9.0F;
    static float MEMBRANE_OPEN_PITCH = 0.0F;
    static float MEMBRANE_FOLD_PITCH = 0.0F;
    static float MEMBRANE_OPEN_YAW = 0.0F;
    static float MEMBRANE_OPEN_LENGTH = 1.0F;
    static float MEMBRANE_FOLD_LENGTH = 1.0F;
    static float MEMBRANE_FOLD_WIDTH = 0.08F;

    private FlightRig() {
    }

    /** Body heave per beat, in model pixels (scaled by the profile's heave). */
    static float HEAVE = 9.0F;
    /** How much of the head's rise and fall with the beat the neck cancels. */
    static float NECK_KEEP = 0.8F;

    /**
     * Degrees the neck base bends down (negative: up) to keep the head steady: the body's heave ({@code heave}, model
     * pixels, up), its rock and the chest's rock ({@code rock}, {@code chestRock}, degrees, nose down) would lift the
     * head; the neck, as long as it is in this model, takes most of that out.
     */
    static float neckGive(BedrockModel m, float heave, float rock, float chestRock) {
        ModelBone neck = m.bone("Neck");
        ModelBone head = m.bone("drogon2");
        ModelBone body = m.bone("Body3");
        ModelBone chest = m.bone("drogon3");
        if (neck == null || head == null || body == null) {
            return 0.0F;
        }
        double dx = head.pivotX - neck.pivotX;
        double dy = head.pivotY - neck.pivotY;
        double dz = head.pivotZ - neck.pivotZ;
        double len = Math.max(8.0, Math.sqrt(dx * dx + dy * dy + dz * dz));
        double reach = Math.abs(head.pivotZ - body.pivotZ);
        double chestReach = chest == null ? 0.0 : Math.abs(head.pivotZ - chest.pivotZ);
        double rise = heave - reach * Math.sin(Math.toRadians(rock)) - chestReach * Math.sin(Math.toRadians(chestRock));
        return (float)Math.toDegrees(Math.asin(Math.max(-0.6, Math.min(0.6, NECK_KEEP * rise / len))));
    }

    /**
     * Height of the body over one beat, -1 (lowest) to 1 (highest): it rises through the downstroke as the wings press
     * on the air and sinks back during the upstroke; a smooth curve with the downstroke's share {@code d} of the beat.
     */
    static float lifted(double phase, float d) {
        return -stroke(phase, d);
    }

    static float stroke(double phase, float d) {
        double f = phase - Math.floor(phase);
        return (float)(f < (double)d ? Math.cos(Math.PI * f / (double)d) : -Math.cos(Math.PI * (f - (double)d) / (1.0 - (double)d)));
    }

    static float upstroke(double phase, float d) {
        double f = phase - Math.floor(phase);
        return f < (double)d ? 0.0F : (float)Math.sin(Math.PI * (f - (double)d) / (1.0 - (double)d));
    }

    static float downstroke(double phase, float d) {
        double f = phase - Math.floor(phase);
        return f < (double)d ? (float)Math.sin(Math.PI * f / (double)d) : 0.0F;
    }

    public static void apply(BedrockModel m, FlightRig.Params p) {
        float d = p.downFrac;
        double ph = p.phase;
        float F = p.flap;
        double t = p.time;
        float s0 = stroke(ph, d);
        float s1 = stroke(ph - 0.07, d);
        float s2 = stroke(ph - 0.14, d);
        float up = upstroke(ph, d);
        float dn = downstroke(ph, d);
        float sx = 0.0F;
        float sy = 0.0F;
        float sz = 0.0F;
        float ey = 0.0F;
        float ez = 0.0F;
        float wy = 0.0F;
        float wz = 0.0F;
        float close = 0.0F;
        float lift = Math.max(p.flare, p.nearGround);
        sz += F * (16.0F + 22.0F * lift + (50.0F - 16.0F * lift) * s0);
        sy += F * (-9.0F * dn + 15.0F * up);
        sx += F * (7.0F * dn - 6.0F * up);
        ez += F * (48.0F * s1 - 42.0F * s0);
        ey += F * 26.0F * upstroke(ph - 0.02, d);
        wz += F * (54.0F * s2 - 48.0F * s1 - 18.0F * up);
        wy += F * 30.0F * upstroke(ph - 0.06, d);
        close += F * 0.85F * upstroke(ph - 0.05, d);
        sy += p.hover * F * (-18.0F * dn + 10.0F * up);
        sz += p.hover * 6.0F;
        float trim = (float)Math.sin(t * 2.0 * Math.PI * 0.31);
        float trim2 = (float)Math.sin(t * 2.0 * Math.PI * 0.31 - 1.1);
        sz += p.glide * (5.0F + 1.6F * trim);
        sx += p.glide * -2.5F;
        ez += p.glide * -7.0F;
        wz += p.glide * (8.0F + 1.4F * trim2);
        wy += p.glide * 3.0F;
        sz += p.dive * 6.0F;
        sy += p.dive * 26.0F;
        ey += p.dive * 34.0F;
        ez += p.dive * -6.0F;
        wy += p.dive * 40.0F;
        wz += p.dive * -10.0F;
        close += p.dive * 0.7F;
        sz += p.sink * 26.0F;
        sy += p.sink * -6.0F;
        wz += p.sink * -12.0F;
        sz += p.flare * 14.0F;
        sy += p.flare * -15.0F;
        sx += p.flare * -14.0F;
        wy += p.flare * -6.0F;
        sz += p.launch * 10.0F;
        sz += p.tired * -7.0F;
        wz += p.tired * -7.0F;
        close += p.tired * 0.1F;
        close = Math.min(close, 1.0F);
        wing(m, "right", 1.0F, sx, sy, sz, ey, ez, wy, wz, close, p.bank);
        wing(m, "left", -1.0F, sx, sy, sz, ey, ez, wy, wz, close, -p.bank);
        float rock = 1.0F + 0.35F * (p.heave - 1.0F);
        // each downstroke lifts the whole body and pitches the nose up; it sinks back while the wings recover
        float lift1 = lifted(ph - 0.1, d);
        float rockDyn = 6.0F * rock * F * stroke(ph - 0.2, d);
        float bodyPitch = -26.0F * p.hover - 22.0F * p.flare - 16.0F * p.launch - 6.0F * p.sink + rockDyn;
        float heave = (HEAVE + 4.0F * p.hover + 3.0F * p.launch) * F * lift1 * p.heave;
        // gliding, it still rides the air a little
        heave += p.glide * 1.2F * (float)Math.sin(t * 2.0 * Math.PI * 0.23);
        float sway = (float)Math.sin(t * 2.0 * Math.PI * 0.21);
        rot(m, "Body3", bodyPitch, 1.2F * sway * (1.0F - p.dive), -8.0F * p.bank * (1.0F - 0.5F * p.hover));
        pos(m, "Body3", 0.0F, heave, 0.0F);
        float chestRock = 4.0F * F * stroke(ph - 0.05, d);
        rot(m, "drogon3", chestRock, 0.0F, 0.0F);
        float headComp = -(bodyPitch - rockDyn);
        // the neck gives against the beat so the head stays steady while the body rises, falls and rocks under it:
        // it bends at its base by as much as it takes to cancel most of the head's rise, and the head keeps level
        float bob = -neckGive(m, heave, rockDyn, chestRock);
        float straight = 1.0F - p.dive;
        double w = t * 2.0 * Math.PI * 0.21;
        float sag = p.neckSag;
        float lag1 = -F * stroke(ph - 0.3, d);
        float lag2 = -F * stroke(ph - 0.4, d);
        float lag3 = -F * stroke(ph - 0.5, d);
        rot(m, "Neck", -5.0F * straight + 0.25F * headComp - bob + 7.0F * p.tired + sag * (5.0F + 4.5F * lag1),
            2.5F * (float)Math.sin(w) * straight + 9.0F * p.bank, 0.0F);
        rot(m, "Neck2", 2.0F * straight + 0.15F * headComp + 3.0F * p.tired + sag * (3.0F + 3.5F * lag2),
            2.5F * (float)Math.sin(w - 0.9) * straight + 7.0F * p.bank, 0.0F);
        rot(m, "Neck4", 3.0F * straight + 0.1F * headComp + 2.0F * p.tired + sag * (-1.5F + 2.5F * lag3),
            2.0F * (float)Math.sin(w - 1.8) * straight + 5.0F * p.bank, 0.0F);
        rot(m, "drogon2", 4.0F * straight + 0.2F * headComp + 0.85F * (bob - rockDyn - chestRock) + 4.0F * p.tired - sag * (6.0F + 6.0F * lag3),
            -3.5F * (float)Math.sin(w - 1.8) * straight + 4.0F * p.bank, 14.0F * p.bank);
        float pant = 0.5F + 0.5F * (float)Math.sin(t * 2.0 * Math.PI * 1.4);
        rot(m, "jaw", p.tired * (5.0F + 7.0F * pant), 0.0F, 0.0F);
        double wt = t * 2.0 * Math.PI * 0.14;
        float tailCalm = 1.0F - 0.6F * p.dive;

        for (int i = 0; i < TAIL.length; i++) {
            float x = F * (0.6F + 1.3F * (float)i) * stroke(ph - 0.2 - 0.1 * (double)i, d)
                + 5.0F * (p.pitch - p.pitchTail)
                + p.hover * (i == 0 ? -6.0F : 3.0F)
                - 2.0F * p.tired;
            float y = tailCalm * (0.8F + 0.7F * (float)i) * (float)Math.sin(wt - 0.55 * (double)i) + p.bankTail * (5.0F + 2.5F * (float)i);
            rot(m, TAIL[i], x, y, 0.0F);
        }

        float hang = Math.max(Math.max(p.hover, p.launch), Math.max(p.sink, p.flare));
        float tuck = 1.0F - hang;
        float reach = p.flare;
        float legSwing = (1.0F - tuck) * 4.0F * F * stroke(ph - 0.25, d);
        float drift = 3.0F * (float)Math.sin(t * 2.0 * Math.PI * 0.17);
        leg(m, "right", 1.0F, tuck, reach, legSwing, drift);
        leg(m, "left", -1.0F, tuck, reach, legSwing, -drift);
    }

    static void wing(
        BedrockModel m, String side, float mirror, float sx, float sy, float sz, float ey, float ez, float wy, float wz, float close, float bankSide
    ) {
        float inner = Math.max(0.0F, bankSide);
        ey += 10.0F * inner;
        sz += -3.0F * bankSide;
        rot(m, side + "wing2", sx, mirror * sy, mirror * sz);
        rot(m, side + "wing4", 0.0F, mirror * ey, mirror * ez);
        rot(m, side + "wing9", 0.0F, mirror * wy, mirror * wz);
        rot(m, side + "wing13", 0.0F, mirror * 18.0F * close, 0.0F);
        rot(m, side + "wing5", 0.0F, mirror * 10.0F * close, 0.0F);
        rot(m, side + "wing1", 0.0F, mirror * -8.0F * close, 0.0F);
        rot(m, side + "wing10", 0.0F, mirror * -24.0F * close, 0.0F);
    }

    private static void leg(BedrockModel m, String side, float mirror, float tuck, float reach, float swing, float drift) {
        String base = "Leg" + side;
        float hang = 1.0F - tuck;
        float hip = TRAIL_HIP * tuck + 12.0F * hang - 42.0F * reach + swing;
        float knee = TRAIL_KNEE * tuck + 8.0F * hang - 13.0F * reach;
        float ankle = TRAIL_ANKLE * tuck + 10.0F * hang + 5.0F * reach;
        float foot = TRAIL_FOOT * tuck + 30.0F * hang - 45.0F * reach;
        float spread = (TRAIL_SPREAD + drift) * tuck;
        rot(m, base, hip, -mirror * spread, mirror * (28.0F + drift) * hang * (1.0F - reach * 0.5F));
        rot(m, base + "2", knee, 0.0F, 0.0F);
        rot(m, base + "3", ankle, 0.0F, 0.0F);
        rot(m, base + "4", foot, 0.0F, 0.0F);

        for (int i = 0; i < TOES.length; i++) {
            float fan = (i == 0 ? -1.0F : (i == 1 ? 1.0F : (i == 2 ? 1.6F : 0.0F))) * TRAIL_TOE_FAN * 1.0F;
            rot(m, base + TOES[i], TRAIL_TOE * tuck + 25.0F * hang - 30.0F * reach, -mirror * fan, 0.0F);
        }
    }

    public static void legMembrane(BedrockModel m, String name, float mirror, float open, float flutter) {
        ModelBone b = m.bone(name);
        if (b != null) {
            float pitch = MEMBRANE_FOLD_PITCH + (MEMBRANE_OPEN_PITCH - MEMBRANE_FOLD_PITCH) * open + 0.0F * flutter * open;
            float yaw = -mirror * MEMBRANE_OPEN_YAW * open;
            float roll = mirror * 2.5F * flutter * open;
            rot(m, name, pitch, roll, yaw);
            b.scaleX = MEMBRANE_FOLD_WIDTH + (1.0F - MEMBRANE_FOLD_WIDTH) * open;
            b.scaleY = MEMBRANE_FOLD_LENGTH + (MEMBRANE_OPEN_LENGTH - MEMBRANE_FOLD_LENGTH) * open;
        }
    }

    private static void rot(BedrockModel m, String name, float x, float y, float z) {
        ModelBone b = m.bone(name);
        if (b != null) {
            b.rotX = b.restRotX + (float)Math.toRadians((double)(-x));
            b.rotY = b.restRotY + (float)Math.toRadians((double)(-y));
            b.rotZ = b.restRotZ + (float)Math.toRadians((double)z);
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

    public static final class Params {
        public float heave = 1.0F;
        public float neckSag = 0.0F;
        public double phase;
        public float flap;
        public float glide;
        public float hover;
        public float dive;
        public float sink;
        public float flare;
        public float launch;
        public float nearGround;
        public float bank;
        public float bankTail;
        public float pitch;
        public float pitchTail;
        public float tired;
        public float downFrac = 0.56F;
        public double time;
    }
}
