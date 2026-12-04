import com.bloodwyrm.caraxes.client.DragonProfile;
import com.bloodwyrm.caraxes.client.anim.AnimInput;
import com.bloodwyrm.caraxes.client.anim.BedrockAnimation;
import com.bloodwyrm.caraxes.client.anim.CaraxesAnimator;
import com.bloodwyrm.caraxes.client.anim.LegTuck;
import com.bloodwyrm.caraxes.client.anim.LocomotionRig;
import com.bloodwyrm.caraxes.client.anim.RigMath;
import com.bloodwyrm.caraxes.client.anim.SleepDrape;
import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.BedrockModelLoader;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import com.bloodwyrm.caraxes.client.render.HangingLegs;
import com.bloodwyrm.caraxes.client.render.VhagarWings;
import com.bloodwyrm.caraxes.client.render.WingMembrane;
import com.bloodwyrm.caraxes.client.render.WingShape;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Records a dragon for the showcase viewer: runs the renderer's whole pose path (animator, wing shape, sleep drape,
 * foot planter on flat ground at y = 0, tail on the ground, leg tuck) tick by tick from a script of entity inputs, and
 * writes every recorded frame's bone channels (rot xyz, pos xyz, scale xyz, as BedrockModelRenderer applies them),
 * hidden flags and wing-membrane vertices (model space, as WingMembrane emits them).
 *
 * <p>Script (JSON): {"warmup": ticks, "frames": [{"x","y","z","ground","prep","fire","gd","fly","sleep","preview"}...]}; the first frame is
 * repeated through the warm-up. Output: one header line of JSON, then per frame B*9 float32, B uint8 and the
 * membrane as an int32 count and count*5 float32 (x, y, z, u, v), little-endian.
 *
 * usage: ViewerBake <resources dir> <profile> <script.json> <out.bin>
 */
public final class ViewerBake {
    private static final String[] TAIL = {"Tail", "Tail2", "Tail3", "Tail4", "Tail5"};

    public static void main(String[] args) throws Exception {
        Path res = Path.of(args[0]);
        DragonProfile profile = DragonProfile.byName(args[1]);
        JsonObject script = JsonParser.parseString(Files.readString(Path.of(args[2]))).getAsJsonObject();
        BedrockModel model = BedrockModelLoader.load(read(res.resolve("assets/caraxes/" + profile.geometry.getPath())), profile.geometryScale);
        model.profile = profile;
        Map<String, BedrockAnimation> anims = BedrockAnimation.parseFile(read(res.resolve("assets/caraxes/animations/caraxes_original.animation.json")));
        CaraxesAnimator animator = new CaraxesAnimator(anims);
        CaraxesAnimator.State st = new CaraxesAnimator.State(7);
        AnimInput in = new AnimInput();
        LocomotionRig.Terrain flat = (x, y, z) -> y >= 0.0 && y - 11.0 <= 0.0 ? 0.0 : Double.NaN;
        boolean vh = profile.name.equals("vhagar");
        float[] tailLift = new float[TAIL.length];
        double[] tailTime = {-1.0};

        JsonArray frames = script.getAsJsonArray("frames");
        int warm = script.get("warmup").getAsInt();
        int total = warm + frames.size();
        int B = model.allBones.size();
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(Path.of(args[3])), 1 << 20))) {
            StringBuilder h = new StringBuilder("{\"bones\":[");
            for (int i = 0; i < B; i++) {
                ModelBone b = model.allBones.get(i);
                if (i > 0) h.append(',');
                h.append(String.format(java.util.Locale.ROOT, "[\"%s\",%d,%.5f,%.5f,%.5f]", b.name,
                    b.parent == null ? -1 : model.allBones.indexOf(b.parent), b.pivotX, b.pivotY, b.pivotZ));
            }
            h.append("],\"frames\":").append(frames.size()).append("}\n");
            out.write(h.toString().getBytes(StandardCharsets.UTF_8));

            JsonObject prev = frames.get(0).getAsJsonObject();
            for (int t = 0; t < total; t++) {
                JsonObject fr = frames.get(Math.max(0, t - warm)).getAsJsonObject();
                JsonObject fo = t - warm >= 1 ? frames.get(t - warm - 1).getAsJsonObject() : (t - warm == 0 ? prev : fr);
                if (t < warm) fo = fr;
                for (int sub = 0; sub < 4; sub++) {
                    float pt = sub / 4.0F;
                    in.tickCount = t;
                    in.partialTicks = pt;
                    in.xo = fo.get("x").getAsDouble(); in.x = fr.get("x").getAsDouble();
                    in.yo = fo.get("y").getAsDouble(); in.y = fr.get("y").getAsDouble();
                    in.zo = fo.get("z").getAsDouble(); in.z = fr.get("z").getAsDouble();
                    in.onGround = fr.get("ground").getAsBoolean();
                    in.noGravity = !in.onGround;
                    in.groundDistance = fr.has("gd") ? fr.get("gd").getAsFloat() : 0.0F;
                    in.takeoffPrep = fr.has("prep") && fr.get("prep").getAsBoolean();
                    in.fireTicks = fr.has("fire") ? fr.get("fire").getAsInt() : 0;
                    in.stamina = 1.0F;
                    in.asleep = fr.has("sleep") && fr.get("sleep").getAsBoolean();
                    in.preview = fr.has("preview") ? fr.get("preview").getAsString() : "";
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
                    double ex = in.xo + (in.x - in.xo) * pt, ey = in.yo + (in.y - in.yo) * pt, ez = in.zo + (in.z - in.zo) * pt;
                    LocomotionRig.Frame f = new LocomotionRig.Frame();
                    f.x = ex; f.y = ey; f.z = ez;
                    f.yaw = 0.0F;
                    f.vx = (in.x - in.xo) * 20.0; f.vz = (in.z - in.zo) * 20.0;
                    f.yawRate = 0.0F;
                    double now = (t + pt) / 20.0;
                    if (System.getProperty("noloco") == null) LocomotionRig.apply(model, st, f, flat, now);
                    tailGround(model, ey, now, tailLift, tailTime);
                    if (vh) HangingLegs.begin(HangingLegs.VHAGAR);
                    LegTuck.apply(st, model);
                    if (vh) HangingLegs.end();
                    if (sub == 0 && t >= warm) write(out, model, B, t, fr.has("fly") && fr.get("fly").getAsBoolean());
                }
                prev = fr;
            }
        }
        System.out.println("wrote " + args[3] + " frames " + frames.size());
    }

    /** TailGround on flat ground at y = 0 (the renderer's version reads the entity and the level). */
    static void tailGround(BedrockModel model, double ey, double now, float[] lift, double[] last) {
        ModelBone root = model.bone(TAIL[0]);
        if (root == null) return;
        float dt = last[0] < 0.0 ? 1.0F : (float) Math.max(0.0, Math.min(0.25, now - last[0]));
        last[0] = now;
        float[][] ends = model.profile.tailEnd;
        float[] radius = model.profile.tailRadius;
        Matrix4f parent = RigMath.entityToModel(new Matrix4f(), 0.0F, 0.0F, 0.0F);
        RigMath.applyChain(parent, root.parent);
        Vector3f joint = new Vector3f(), end = new Vector3f();
        Matrix4f m = new Matrix4f();
        for (int i = 0; i < Math.min(TAIL.length, ends.length); i++) {
            ModelBone b = model.bone(TAIL[i]);
            if (b == null) break;
            float animRotX = b.rotX;
            b.rotX = animRotX - (float) Math.toRadians(lift[i]);
            m.set(parent);
            RigMath.applyBone(m, b);
            m.transformPosition(b.pivotX / 16.0F, b.pivotY / 16.0F, b.pivotZ / 16.0F, joint);
            m.transformPosition(ends[i][0] / 16.0F, ends[i][1] / 16.0F, ends[i][2] / 16.0F, end);
            double endY = ey + end.y;
            double ground = endY + 2.0 >= 0.0 && endY + 2.0 - 11.0 <= 0.0 ? 0.0 : Double.NaN;
            float target = 0.0F;
            if (!Double.isNaN(ground)) {
                double need = ground + radius[i] * 2.0F / 16.0F - endY;
                double dx = end.x - joint.x, dz = end.z - joint.z;
                double hz = Math.max(0.05, Math.sqrt(dx * dx + dz * dz));
                double dy = end.y - joint.y;
                float extra = (float) Math.toDegrees(Math.atan2(dy + need, hz) - Math.atan2(dy, hz));
                target = Math.max(0.0F, Math.min(70.0F, lift[i] + extra));
            }
            float tau = target > lift[i] ? 0.05F : 0.3F;
            lift[i] += (target - lift[i]) * (1.0F - (float) Math.exp(-dt / tau));
            b.rotX = animRotX - (float) Math.toRadians(lift[i]);
            RigMath.applyBone(parent, b);
        }
    }

    static void write(DataOutputStream out, BedrockModel model, int B, int t, boolean flying) throws Exception {
        ByteBuffer bb = ByteBuffer.allocate(B * 9 * 4 + B).order(ByteOrder.LITTLE_ENDIAN);
        for (ModelBone b : model.allBones) {
            bb.putFloat(b.rotX).putFloat(b.rotY).putFloat(b.rotZ).putFloat(b.posX).putFloat(b.posY).putFloat(b.posZ)
                .putFloat(b.scaleX).putFloat(b.scaleY).putFloat(b.scaleZ);
        }
        for (ModelBone b : model.allBones) bb.put((byte) (isHidden(b) ? 1 : 0));
        out.write(bb.array());
        PoseDump.Rec rec = new PoseDump.Rec();
        PoseStack pose = new PoseStack();
        boolean vh = model.profile.name.equals("vhagar");
        if (vh) VhagarWings.begin();
        WingMembrane.emit(model, pose, rec, 0, 0, (float) t, flying);
        if (vh) VhagarWings.end();
        ByteBuffer mb = ByteBuffer.allocate(4 + rec.verts.size() * 20).order(ByteOrder.LITTLE_ENDIAN);
        mb.putInt(rec.verts.size());
        for (float[] v : rec.verts) mb.putFloat(v[0]).putFloat(v[1]).putFloat(v[2]).putFloat(v[3]).putFloat(v[4]);
        out.write(mb.array());
    }

    static boolean isHidden(ModelBone b) {
        for (ModelBone p = b; p != null; p = p.parent) if (p.hidden) return true;
        return false;
    }

    static JsonObject read(Path p) throws Exception {
        return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
    }
}
