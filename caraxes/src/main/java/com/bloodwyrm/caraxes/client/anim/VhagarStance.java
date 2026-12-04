package com.bloodwyrm.caraxes.client.anim;

import com.bloodwyrm.caraxes.client.DragonProfile;
import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import java.util.Map;
import java.util.WeakHashMap;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Vhagar's ground stance, run at the end of her pose pass and before the shared foot planter ({@link LocomotionRig}).
 *
 * <p>Every dragon plays the Caraxes ground animations, whose joint angles were made for Caraxes' and Drogon's legs.
 * Vhagar's legs are built differently (a long thigh, a shin that runs back almost level, a tall ankle) and her
 * wing-arms are short for how high her shoulders sit, so the same angles fold her hind legs up under her belly and
 * leave her wing-hands hanging in the air. The foot planter only takes over a foot that is already near the ground,
 * so it never engaged and she seemed to hover with dead legs.
 *
 * <p>Here her hind legs start from her own standing pose (the model's rest pose) instead of the Caraxes angles, and
 * both pairs of limbs are bent with the mod's own IK until the heels, toes, wrists and wing claws reach the ground
 * straight below them. From there the foot planter plants them on the real terrain and steps them as she walks.
 */
final class VhagarStance {
    private static final String[] SIDES = new String[]{"right", "left"};
    private static final String[] LEG = new String[]{"", "2", "3", "4"};
    /** Her standing leg, relative to rest (degrees, X): a slight bend at the knee and ankle so the legs carry weight. */
    private static final float[] LEG_BASE = new float[]{-6.0F, 10.0F, -4.0F, 0.0F};
    private static final Map<BedrockModel, LimbIK[]> CHAINS = new WeakHashMap<>();
    private static final float[] HIND_WEIGHTS = new float[]{0.6F, 1.0F};
    private static final float[] FRONT_WEIGHTS = new float[]{0.5F, 1.0F};

    private VhagarStance() {
    }

    static void apply(BedrockModel m, CaraxesAnimator.State st) {
        float stand = st.groundStanceWeight() * (1.0F - clamp01(st.sleepW));
        if (stand <= 0.001F) {
            return;
        }

        LimbIK[] ik = CHAINS.computeIfAbsent(m, VhagarStance::build);
        if (ik == null) {
            return;
        }

        float s = RigMath.smooth(stand);
        // sitting she lies on her belly: the planter lets go of the feet, so keep them on the ground here
        float sit = clamp01(st.layerWeight("sit"));
        float hind = s * Math.max(st.limbEngage(false), sit);
        // the wing-arms only reach down while the wings are folded (standing, walking, sitting); the forced landing
        // animation spreads them, and pulling a spread wing down would bury the fingers
        float folded = clamp01(st.layerWeight("idle") + st.layerWeight("walk") + sit);
        float front = s * Math.max(st.limbEngage(true), sit) * folded;

        // hind legs: back to her own standing leg, then down onto the ground
        for (String side : SIDES) {
            for (int i = 0; i < LEG.length; i++) {
                ModelBone b = m.bone("Leg" + side + LEG[i]);
                if (b != null) {
                    float x = b.restRotX + (float)Math.toRadians((double)LEG_BASE[i]);
                    b.rotX += (x - b.rotX) * hind;
                    b.rotY += (b.restRotY - b.rotY) * hind;
                    b.rotZ += (b.restRotZ - b.rotZ) * hind;
                }
            }
        }

        Matrix4f base = RigMath.entityToModel(new Matrix4f(), 0.0F, 0.0F, 0.0F);
        reach(ik[2], base, HIND_WEIGHTS, hind);
        reach(ik[3], base, HIND_WEIGHTS, hind);
        reachWing(m, "right", ik[0], base, front);
        reachWing(m, "left", ik[1], base, front);
    }

    /**
     * Lowers a wing-arm with the shoulder and elbow until the wrist and thumb claw are on the ground, keeping the hand
     * turned the way the animation holds it, so the long fingers stay folded up and back instead of swinging down
     * into the ground with the arm.
     */
    private static void reachWing(BedrockModel m, String side, LimbIK ik, Matrix4f base, float blend) {
        ModelBone hand = m.bone(side + "wing9");
        if (ik == null || hand == null || hand.parent == null || blend <= 0.001F) {
            return;
        }

        Matrix4f held = new Matrix4f(base);
        RigMath.applyChain(held, hand);
        for (int pass = 0; pass < 2; pass++) {
            reach(ik, base, FRONT_WEIGHTS, blend);
            Matrix4f parent = new Matrix4f(base);
            RigMath.applyChain(parent, hand.parent);
            Matrix4f local = parent.invert().mul(held);
            Vector3f e = local.getNormalizedRotation(new org.joml.Quaternionf()).getEulerAnglesZYX(new Vector3f());
            hand.rotX += (e.x - hand.rotX) * blend;
            hand.rotY += (e.y - hand.rotY) * blend;
            hand.rotZ += (e.z - hand.rotZ) * blend;
        }
    }

    /** Bends the limb until its two contact points stand on the ground (entity y = 0) straight below where they are. */
    private static void reach(LimbIK ik, Matrix4f base, float[] weights, float blend) {
        if (ik == null || blend <= 0.001F) {
            return;
        }

        Matrix4f root = new Matrix4f(base);
        RigMath.applyChain(root, ik.chain[0].parent);
        Vector3f[] at = new Vector3f[]{new Vector3f(), new Vector3f()};
        ik.contacts(root, at);
        Vector3f[] target = new Vector3f[]{new Vector3f(at[0].x, 0.0F, at[0].z), new Vector3f(at[1].x, 0.0F, at[1].z)};
        ik.solve(root, target, weights, blend, 16);
    }

    private static LimbIK[] build(BedrockModel m) {
        DragonProfile p = m.profile;
        if (p == null) {
            return null;
        }

        return new LimbIK[]{wing(m, "right", 1.0F, p), wing(m, "left", -1.0F, p), leg(m, "right", p.heelRight, p.toeRight), leg(m, "left", p.heelLeft, p.toeLeft)};
    }

    private static LimbIK wing(BedrockModel m, String side, float mirror, DragonProfile p) {
        return new LimbIK.Builder(m)
            .bone(side + "wing2")
            .axis(0, 1.0F, -60.0F, 60.0F)
            .axis(1, 1.5F, -40.0F, 40.0F)
            .axis(2, 0.5F, -70.0F, 70.0F)
            .bone(side + "wing3")
            .bone(side + "wing4")
            .axis(1, 1.2F, -50.0F, 50.0F)
            .axis(2, 0.6F, -70.0F, 70.0F)
            .bone(side + "wing8")
            .bone(side + "wing9")
            .point(mirror * p.wingPalm.x, p.wingPalm.y, p.wingPalm.z)
            .bone(side + "wing14")
            .point(mirror * p.wingClaw.x, p.wingClaw.y, p.wingClaw.z)
            .build();
    }

    private static LimbIK leg(BedrockModel m, String side, Vector3f heel, Vector3f toe) {
        return new LimbIK.Builder(m)
            .bone("Leg" + side)
            .axis(0, 0.3F, -70.0F, 70.0F)
            .axis(1, 6.0F, -10.0F, 10.0F)
            .axis(2, 4.0F, -15.0F, 15.0F)
            .bone("Leg" + side + "2")
            .axis(0, 0.3F, -90.0F, 90.0F)
            .bone("Leg" + side + "3")
            .axis(0, 0.5F, -80.0F, 80.0F)
            .bone("Leg" + side + "4")
            .axis(0, 0.6F, -70.0F, 70.0F)
            .point(heel.x, heel.y, heel.z)
            .point(toe.x, toe.y, toe.z)
            .build();
    }

    private static float clamp01(float v) {
        return v < 0.0F ? 0.0F : (v > 1.0F ? 1.0F : v);
    }
}
