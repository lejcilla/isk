import com.bloodwyrm.caraxes.client.DragonProfile;
import com.bloodwyrm.caraxes.client.anim.AnimInput;
import com.bloodwyrm.caraxes.client.anim.BedrockAnimation;
import com.bloodwyrm.caraxes.client.anim.CaraxesAnimator;
import com.bloodwyrm.caraxes.client.anim.LegTuck;
import com.bloodwyrm.caraxes.client.anim.SleepDrape;
import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.BedrockModelLoader;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import com.bloodwyrm.caraxes.client.render.BedrockModelRenderer;
import com.bloodwyrm.caraxes.client.render.HangingLegs;
import com.bloodwyrm.caraxes.client.render.ModelSpace;
import com.bloodwyrm.caraxes.client.render.VhagarWings;
import com.bloodwyrm.caraxes.client.render.WingMembrane;
import com.bloodwyrm.caraxes.client.render.WingShape;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.FileReader;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Offline pose dump for the preview renderer: runs the mod's own animator, wing shape and wing membrane code on a
 * dragon profile and writes every emitted quad (model space, blocks) with its UVs as JSON.
 *
 * usage: PoseDump <resources dir> <profile> <state> <seconds> <out.json>  (-Djaw=degrees opens the mouth)
 *   state: rest | idle | walk | air | glide | hover | sleep | fire
 */
public final class PoseDump {
    static final class Rec implements VertexConsumer {
        final List<float[]> verts = new ArrayList<>();
        final List<String> tex = new ArrayList<>();
        String cur = "body";
        float x, y, z, u, v, r = 1, g = 1, b = 1;

        public VertexConsumer vertex(double x, double y, double z) { this.x = (float) x; this.y = (float) y; this.z = (float) z; return this; }
        public VertexConsumer color(int r, int g, int b, int a) { this.r = r / 255f; this.g = g / 255f; this.b = b / 255f; return this; }
        public VertexConsumer uv(float u, float v) { this.u = u; this.v = v; return this; }
        public VertexConsumer overlayCoords(int u, int v) { return this; }
        public VertexConsumer uv2(int u, int v) { return this; }
        public VertexConsumer normal(float x, float y, float z) { return this; }
        public void endVertex() { verts.add(new float[]{x, y, z, u, v, r, g, b}); tex.add(cur); }
        public void defaultColor(int r, int g, int b, int a) {}
        public void unsetDefaultColor() {}
    }

    public static void main(String[] args) throws Exception {
        Path res = Path.of(args[0]);
        String name = args[1];
        String state = args[2];
        double seconds = Double.parseDouble(args[3]);
        boolean raw = name.startsWith("file:");
        DragonProfile profile = raw ? DragonProfile.CARAXES : DragonProfile.ALL.stream().filter(p -> p.name.equals(name)).findFirst().orElseThrow();
        JsonObject geo = read(raw ? Path.of(name.substring(5)) : res.resolve("assets/caraxes/" + profile.geometry.getPath()));
        BedrockModel model = BedrockModelLoader.load(geo, raw ? 1.0 : profile.geometryScale);
        model.profile = profile;
        if (System.getProperty("stride") != null) {          // -Dstride=1 -Dheavy=1: the shared gait, to compare
            profile.strideScale = Float.parseFloat(System.getProperty("stride"));
        }
        if (System.getProperty("heavy") != null) {
            profile.stepWeight = Float.parseFloat(System.getProperty("heavy"));
        }
        if (System.getProperty("poseScale") != null) {
            profile.poseScale = Float.parseFloat(System.getProperty("poseScale")) * com.bloodwyrm.caraxes.DragonSizes.mult(profile.name);
        }
        Map<String, BedrockAnimation> anims = BedrockAnimation.parseFile(read(res.resolve("assets/caraxes/animations/caraxes_original.animation.json")));
        CaraxesAnimator animator = new CaraxesAnimator(anims);
        CaraxesAnimator.State st = new CaraxesAnimator.State(7);
        AnimInput in = new AnimInput();
        boolean air = state.equals("air") || state.equals("glide") || state.equals("hover") || state.equals("climb");
        double vx = state.equals("walk") ? 0.12 : (state.equals("air") || state.equals("climb") ? 0.9 : (state.equals("glide") ? 1.3 : 0.0));
        double vy = state.equals("glide") ? -0.2 : (state.equals("climb") ? 0.25 : 0.0);
        // -Dsim: walk for real (the body travels at the walk speed, -Dspeed blocks a second, and the feet are planted
        // on flat ground by LocomotionRig, as GroundFooting does in game); the dump is centred on where he is
        boolean sim = state.equals("walk") && System.getProperty("sim") != null;
        double speed = Double.parseDouble(System.getProperty("speed", "1.54"));
        double travelled = 0.0;
        if (!state.equals("rest")) {
            int ticks = (int) Math.round(seconds * 20.0);
            for (int t = 0; t <= ticks; t++) {
                for (int sub = 0; sub < 4; sub++) {
                    in.tickCount = t;
                    in.partialTicks = sub / 4.0F;
                    in.xo = 0; in.x = 0;
                    in.zo = 0; in.z = vx;
                    if (sim) {
                        in.zo = t * speed / 20.0;
                        in.z = (t + 1) * speed / 20.0;
                    }
                    in.yo = 0; in.y = vy;
                    in.onGround = !air;
                    in.noGravity = air;
                    in.groundDistance = air ? 14.0F : 0.0F;
                    in.asleep = state.equals("sleep");
                    in.fireTicks = state.equals("fire") ? t : 0;
                    in.stamina = 1.0F;
                    resetPose(model);
                    animator.animate(in, st, model);
                    if (sim) {
                        com.bloodwyrm.caraxes.client.anim.LocomotionRig.Frame f = new com.bloodwyrm.caraxes.client.anim.LocomotionRig.Frame();
                        f.z = in.zo + (in.z - in.zo) * in.partialTicks;
                        f.vz = (in.z - in.zo) * 20.0;
                        travelled = f.z;
                        com.bloodwyrm.caraxes.client.anim.LocomotionRig.apply(model, st, f, (x, y, z) -> 0.0,
                            (t + in.partialTicks) / 20.0);
                        if (System.getProperty("trace") != null && sub == 0) {     // -Dtrace: feet (world) per tick
                            double[][] ft = st.loco.debugTargets;
                            ModelBone b3 = model.bone("Body3");
                            System.out.println(String.format(Locale.ROOT, "T %.2f %.3f %.3f %.3f %.3f %.3f %.3f %.3f %.3f %.3f %.3f %.3f %.3f",
                                t / 20.0, st.loco.phase, f.z, ft[0][1], ft[0][2], ft[1][1], ft[1][2], ft[2][1], ft[2][2], ft[3][1], ft[3][2],
                                b3 == null ? 0.0 : b3.posY, b3 == null ? 0.0 : Math.toDegrees(b3.rotZ)));
                        }
                    }
                }
            }
        }
        for (String n : CaraxesAnimator.HIDDEN_BONES) {
            ModelBone bone = model.bone(n);
            if (bone != null) bone.setHiddenRecursive(true);
        }
        WingMembrane.hideLegacyPanels(model);
        float folded = state.equals("rest") ? 0.0F : SleepDrape.groundWeight(st);
        WingShape.apply(model, 1.0F - folded);
        SleepDrape.apply(model, folded);
        boolean vh = profile.name.equals("vhagar");
        float[][] hang = profile.hangLegs;
        if (System.getProperty("hang") != null) {          // -Dhang=a,b,c;a,b,c;... (8 segments) to try a pose
            String[] segs = System.getProperty("hang").split(";");
            hang = new float[segs.length][];
            for (int i = 0; i < segs.length; i++) {
                String[] v = segs[i].split(",");
                hang[i] = new float[]{Float.parseFloat(v[0]), Float.parseFloat(v[1]), Float.parseFloat(v[2])};
            }
        }
        if (vh) {
            HangingLegs.begin(HangingLegs.VHAGAR);
            VhagarWings.begin();
        } else if (hang != null) {
            HangingLegs.begin(hang);
        }
        LegTuck.apply(st, model);
        if (System.getProperty("jaw") != null) {
            ModelBone jawBone = model.bone("jaw");
            if (jawBone != null) jawBone.rotX += (float) Math.toRadians(Double.parseDouble(System.getProperty("jaw")));
        }
        ModelBone torso = model.bone("drogon3");
        if (torso != null) {
            org.joml.Matrix4f sm = new org.joml.Matrix4f().scale(2.0F);
            ModelSpace.applyChain(sm, torso);
            org.joml.Vector3f seat = sm.transformPosition(new org.joml.Vector3f(profile.seat.x / 16.0F, profile.seat.y / 16.0F, profile.seat.z / 16.0F));
            System.out.println(String.format(Locale.ROOT, "seat %.3f %.3f %.3f", seat.x, seat.y, seat.z));
        }

        Rec rec = new Rec();
        PoseStack pose = new PoseStack();
        pose.scale(2.0F, 2.0F, 2.0F);
        BedrockModelRenderer.render(model, pose, rec, 0, 0, 1, 1, 1, 1);
        rec.cur = "membrane";
        WingMembrane.emit(model, pose, rec, 0, 0, (float) (seconds * 20.0), air);
        if (vh) {
            HangingLegs.end();
            VhagarWings.end();
        } else if (hang != null) {
            HangingLegs.end();
        }

        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(Path.of(args[4])))) {
            w.print("{\"state\":\"" + st.describe().replace("\"", "'") + "\",\"quads\":[");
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
        System.out.println("quads " + rec.verts.size() / 4 + " state " + st.describe());
    }

    static void resetPose(BedrockModel model) {
        for (ModelBone b : model.allBones) {
            b.rotX = b.restRotX; b.rotY = b.restRotY; b.rotZ = b.restRotZ;
            b.posX = 0; b.posY = 0; b.posZ = 0;
            b.scaleX = 1; b.scaleY = 1; b.scaleZ = 1;
        }
    }

    static JsonObject read(Path p) throws Exception {
        try (FileReader r = new FileReader(p.toFile())) {
            return JsonParser.parseReader(r).getAsJsonObject();
        }
    }
}
