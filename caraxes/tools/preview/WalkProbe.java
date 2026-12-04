import com.bloodwyrm.caraxes.client.DragonProfile;
import com.bloodwyrm.caraxes.client.anim.AnimInput;
import com.bloodwyrm.caraxes.client.anim.BedrockAnimation;
import com.bloodwyrm.caraxes.client.anim.CaraxesAnimator;
import com.bloodwyrm.caraxes.client.anim.LegTuck;
import com.bloodwyrm.caraxes.client.anim.LocomotionRig;
import com.bloodwyrm.caraxes.client.anim.SleepDrape;
import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.BedrockModelLoader;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import com.bloodwyrm.caraxes.client.render.BedrockModelRenderer;
import com.bloodwyrm.caraxes.client.render.HangingLegs;
import com.bloodwyrm.caraxes.client.render.VhagarWings;
import com.bloodwyrm.caraxes.client.render.WingMembrane;
import com.bloodwyrm.caraxes.client.render.WingShape;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.FileReader;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

/**
 * Offline ground probe: runs the renderer's ground path (animator, wing shape, LocomotionRig foot planting on flat
 * ground at y = 0, leg tuck) for a dragon standing or walking, and reports where the feet, wings and belly are.
 *
 * usage: WalkProbe <resources dir> <profile> <idle|walk|run> <seconds> [out.json]
 */
public final class WalkProbe {
    public static void main(String[] args) throws Exception {
        Path res = Path.of(args[0]);
        String name = args[1];
        String state = args[2];
        double seconds = Double.parseDouble(args[3]);
        DragonProfile profile = DragonProfile.byName(name);
        BedrockModel model = BedrockModelLoader.load(read(res.resolve("assets/caraxes/" + profile.geometry.getPath())), profile.geometryScale);
        model.profile = profile;
        Map<String, BedrockAnimation> anims = BedrockAnimation.parseFile(read(res.resolve("assets/caraxes/animations/caraxes_original.animation.json")));
        CaraxesAnimator animator = new CaraxesAnimator(anims);
        CaraxesAnimator.State st = new CaraxesAnimator.State(7);
        AnimInput in = new AnimInput();
        double speed = state.equals("walk") ? 0.16 : (state.equals("run") ? 0.42 : 0.0);
        LocomotionRig.Terrain flat = (x, y, z) -> y >= 0.0 && y - 11.0 <= 0.0 ? 0.0 : Double.NaN;
        boolean vh = name.equals("vhagar");
        int ticks = (int)Math.round(seconds * 20.0);
        double z = 0.0;
        for (int t = 0; t <= ticks; t++) {
            for (int sub = 0; sub < 4; sub++) {
                float pt = sub / 4.0F;
                in.tickCount = t;
                in.partialTicks = pt;
                in.xo = 0; in.x = 0;
                in.zo = z; in.z = z + speed;
                in.yo = 0; in.y = 0;
                in.onGround = true;
                in.noGravity = false;
                in.groundDistance = 0.0F;
                in.stamina = 1.0F;
                in.asleep = Boolean.getBoolean("asleep");
                PoseDump.resetPose(model);
                animator.animate(in, st, model);
                for (String n : CaraxesAnimator.HIDDEN_BONES) {
                    ModelBone bone = model.bone(n);
                    if (bone != null) bone.setHiddenRecursive(true);
                }
                WingMembrane.hideLegacyPanels(model);
                float folded = SleepDrape.groundWeight(st);
                WingShape.apply(model, 1.0F - folded);
                SleepDrape.apply(model, folded);
                LocomotionRig.Frame f = new LocomotionRig.Frame();
                f.x = 0; f.y = 0; f.z = z + speed * pt;
                f.yaw = 0.0F;
                f.vx = 0.0; f.vz = speed * 20.0;
                f.yawRate = 0.0F;
                if (System.getProperty("noloco") == null) LocomotionRig.apply(model, st, f, flat, (t + pt) / 20.0);
                if (vh) HangingLegs.begin(HangingLegs.VHAGAR);
                LegTuck.apply(st, model);
                if (vh) HangingLegs.end();
                if (sub == 0 && t % 10 == 0) {
                    report(model, t / 20.0, st);
                    if (System.getProperty("bones") != null && t == ticks - ticks % 10) {
                        for (String bn : System.getProperty("bones").split(",")) {
                            ModelBone b = model.bone(bn);
                            if (b != null) System.out.println(String.format(Locale.ROOT, "   %-10s rot %7.1f %7.1f %7.1f  pos %7.2f %7.2f %7.2f",
                                bn, Math.toDegrees(b.rotX), Math.toDegrees(b.rotY), Math.toDegrees(b.rotZ), b.posX, b.posY, b.posZ));
                        }
                    }
                }
            }
            z += speed;
        }
        if (args.length > 4) {
            PoseDump.Rec rec = new PoseDump.Rec();
            PoseStack pose = new PoseStack();
            pose.scale(2.0F, 2.0F, 2.0F);
            if (vh) VhagarWings.begin();
            BedrockModelRenderer.render(model, pose, rec, 0, 0, 1, 1, 1, 1);
            rec.cur = "membrane";
            WingMembrane.emit(model, pose, rec, 0, 0, (float)(seconds * 20.0), false);
            if (vh) VhagarWings.end();
            try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(Path.of(args[4])))) {
                w.print("{\"state\":\"" + state + "\",\"quads\":[");
                for (int i = 0; i + 3 < rec.verts.size(); i += 4) {
                    if (i > 0) w.print(',');
                    w.print("{\"t\":\"" + rec.tex.get(i) + "\",\"v\":[");
                    for (int k = 0; k < 4; k++) {
                        float[] v = rec.verts.get(i + k);
                        if (k > 0) w.print(',');
                        w.print(String.format(Locale.ROOT, "[%.4f,%.4f,%.4f,%.5f,%.5f,%.3f]", v[0], v[1], v[2], v[3], v[4], v[5]));
                    }
                    w.print("]}");
                }
                w.print("]}");
            }
        }
    }

    /** Lowest point (blocks, entity space) of each part: the pose is drawn once per part with the other cubes removed. */
    static void report(BedrockModel model, double time, CaraxesAnimator.State st) {
        String[] parts = {"body", "hind", "wing", "head", "tail"};
        float[] low = new float[parts.length];
        java.util.Map<ModelBone, java.util.List<com.bloodwyrm.caraxes.client.model.ModelCube>> saved = new java.util.IdentityHashMap<>();
        for (ModelBone b : model.allBones) saved.put(b, new java.util.ArrayList<>(b.cubes));
        for (int k = 0; k < parts.length; k++) {
            for (ModelBone b : model.allBones) {
                b.cubes.clear();
                if (partOf(b.name).equals(parts[k])) b.cubes.addAll(saved.get(b));
            }
            PoseDump.Rec rec = new PoseDump.Rec();
            PoseStack pose = new PoseStack();
            pose.scale(2.0F, 2.0F, 2.0F);
            BedrockModelRenderer.render(model, pose, rec, 0, 0, 1, 1, 1, 1);
            float m = Float.NaN;
            for (float[] v : rec.verts) m = Float.isNaN(m) ? v[1] : Math.min(m, v[1]);
            low[k] = m;
        }
        for (ModelBone b : model.allBones) { b.cubes.clear(); b.cubes.addAll(saved.get(b)); }
        System.out.println(String.format(Locale.ROOT, "t=%5.2f  lowest: belly %6.2f  hind feet %6.2f  wing hands %6.2f  head %6.2f  tail %6.2f   %s",
            time, low[0], low[1], low[2], low[3], low[4], st.describe() + " | " + st.loco.describe()));
    }

    static String partOf(String b) {
        String only = System.getProperty("part");
        if (only != null) return b.matches(only) ? "wing" : "body";
        if (b.startsWith("Leg")) return "hind";
        if (b.contains("wing")) return "wing";
        if (b.startsWith("Tail")) return "tail";
        if (b.equals("drogon2") || b.equals("jaw") || b.startsWith("Neck") || b.startsWith("dewlap") || b.startsWith("cheek") || b.contains("eye")) return "head";
        return "body";
    }

    static JsonObject read(Path p) throws Exception {
        try (FileReader r = new FileReader(p.toFile())) {
            return JsonParser.parseReader(r).getAsJsonObject();
        }
    }
}
