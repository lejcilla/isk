import com.bloodwyrm.caraxes.client.DragonProfile;
import com.bloodwyrm.caraxes.client.anim.CaraxesAnimator;
import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.BedrockModelLoader;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import com.bloodwyrm.caraxes.client.model.ModelCube;
import com.bloodwyrm.caraxes.client.model.ModelMesh;
import com.bloodwyrm.caraxes.client.render.WingMembrane;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Writes a dragon's skinned body mesh for the showcase viewer, exactly as BedrockModelRenderer draws it at rest: every
 * visible quad of every cube in render order, with the cube's own rotation baked in (model space, blocks / 16 as the
 * renderer's quads are). Cubes on the spine bones (SpineSkin's chains) are cut into the same 4-unit slices and each
 * slice corner carries the same blend weights towards the previous and the next bone.
 *
 * <p>Output JSON: bones [[name, parent, pivotX, pivotY, pivotZ]...] in model.allBones order (as ViewerBake records
 * them), vpos (x, y, z per vertex), vuv (u, v), vbone (own bone, previous bone + 1 or 0, next bone + 1 or 0) and vw
 * (previous weight, next weight, 0..255).
 *
 * usage: ViewerMesh <resources dir> <profile> <out.json>
 */
public final class ViewerMesh {
    /** SpineSkin.CHAINS (the renderer's class is package-private). */
    private static final String[][] CHAINS = {
        {"drogon3", "Neck", "Neck2", "Neck4", "drogon2"}, {"Lowerbody", "Tail", "Tail2", "Tail3", "Tail4", "Tail5", null}
    };
    private static final float SLICE = 4.0F;

    record Seg(ModelBone prev, ModelBone next, float start, float end, float prevWeight, float nextWeight) {
        void weights(float z, float[] out) {
            float t = Math.max(0.0F, Math.min(1.0F, (z - start) / (end - start)));
            out[0] = prevWeight * Math.max(0.0F, 1.0F - 2.0F * t);
            out[1] = next != null ? nextWeight * Math.max(0.0F, 2.0F * t - 1.0F) : 0.0F;
        }
    }

    public static void main(String[] args) throws Exception {
        Path res = Path.of(args[0]);
        DragonProfile profile = DragonProfile.byName(args[1]);
        JsonObject geo = JsonParser.parseString(Files.readString(res.resolve("assets/caraxes/" + profile.geometry.getPath()))).getAsJsonObject();
        BedrockModel model = BedrockModelLoader.load(geo, profile.geometryScale);
        model.profile = profile;
        for (String n : CaraxesAnimator.HIDDEN_BONES) {
            ModelBone bone = model.bone(n);
            if (bone != null) bone.setHiddenRecursive(true);
        }
        WingMembrane.hideLegacyPanels(model);

        java.util.Map<ModelBone, Seg> segs = new java.util.IdentityHashMap<>();
        for (String[] chain : CHAINS) {
            ModelBone prev = model.bone(chain[0]);
            if (prev == null) continue;
            for (int i = 1; i < chain.length - 1; i++) {
                ModelBone bone = model.bone(chain[i]);
                if (bone == null) break;
                ModelBone next = chain[i + 1] == null ? null : model.bone(chain[i + 1]);
                boolean lastIsRigid = i + 1 == chain.length - 1 && next != null;
                float end = next != null ? next.pivotZ : bone.pivotZ + (bone.pivotZ - prev.pivotZ);
                if (Math.abs(end - bone.pivotZ) > 1.0F) {
                    segs.put(bone, new Seg(prev, next, bone.pivotZ, end, i == 1 ? 1.0F : 0.5F, lastIsRigid ? 1.0F : 0.5F));
                }
                prev = bone;
            }
        }

        List<float[]> verts = new ArrayList<>();   // x y z u v
        List<int[]> skin = new ArrayList<>();      // own prev+1 next+1 wPrev wNext
        for (ModelBone root : model.roots) walk(model, root, segs, verts, skin);

        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(Path.of(args[2])))) {
            w.print("{\"bones\":[");
            for (int i = 0; i < model.allBones.size(); i++) {
                ModelBone b = model.allBones.get(i);
                if (i > 0) w.print(',');
                w.print(String.format(Locale.ROOT, "[\"%s\",%d,%.5f,%.5f,%.5f]", b.name,
                    b.parent == null ? -1 : model.allBones.indexOf(b.parent), b.pivotX, b.pivotY, b.pivotZ));
            }
            w.print("],\"vpos\":[");
            for (int i = 0; i < verts.size(); i++) {
                float[] v = verts.get(i);
                w.print(String.format(Locale.ROOT, "%s%.6f,%.6f,%.6f", i > 0 ? "," : "", v[0], v[1], v[2]));
            }
            w.print("],\"vuv\":[");
            for (int i = 0; i < verts.size(); i++) {
                float[] v = verts.get(i);
                w.print(String.format(Locale.ROOT, "%s%.7f,%.7f", i > 0 ? "," : "", v[3], v[4]));
            }
            w.print("],\"vbone\":[");
            for (int i = 0; i < skin.size(); i++) {
                int[] s = skin.get(i);
                w.print((i > 0 ? "," : "") + s[0] + "," + s[1] + "," + s[2]);
            }
            w.print("],\"vw\":[");
            for (int i = 0; i < skin.size(); i++) {
                int[] s = skin.get(i);
                w.print((i > 0 ? "," : "") + s[3] + "," + s[4]);
            }
            w.print("]}");
        }
        System.out.println("wrote " + args[2] + " verts " + verts.size());
    }

    static void walk(BedrockModel model, ModelBone bone, java.util.Map<ModelBone, Seg> segs, List<float[]> verts, List<int[]> skin) {
        if (bone.hidden) return;
        int own = model.allBones.indexOf(bone);
        Seg seg = segs.get(bone);
        int pb = seg == null ? 0 : model.allBones.indexOf(seg.prev()) + 1;
        int nb = seg == null || seg.next() == null ? 0 : model.allBones.indexOf(seg.next()) + 1;
        float[] wt = new float[2];
        Vector3f p = new Vector3f();
        for (ModelCube cube : bone.cubes) {
            if (cube.hidden) continue;
            Matrix4f m = new Matrix4f();
            if (cube.hasRotation()) {
                m.translate(cube.pivotX / 16.0F, cube.pivotY / 16.0F, cube.pivotZ / 16.0F);
                m.rotate(new Quaternionf().rotationZYX(cube.rotZ, cube.rotY, cube.rotX));
                m.translate(-cube.pivotX / 16.0F, -cube.pivotY / 16.0F, -cube.pivotZ / 16.0F);
            }
            for (ModelCube.Quad q : cube.quads) {
                if (q == null) continue;
                int slices = 1, a0 = 0, a1 = 1, b0 = 3, b1 = 2;
                if (seg != null) {
                    float zMin = Math.min(Math.min(q.z[0], q.z[1]), Math.min(q.z[2], q.z[3])) * 16.0F;
                    float zMax = Math.max(Math.max(q.z[0], q.z[1]), Math.max(q.z[2], q.z[3])) * 16.0F;
                    boolean edges01 = Math.abs(q.z[0] - q.z[1]) > Math.abs(q.z[1] - q.z[2]);
                    slices = Math.max(1, (int) Math.ceil((zMax - zMin) / SLICE));
                    if (zMax - zMin < 0.5F) slices = 1;
                    a0 = edges01 ? 0 : 1; a1 = edges01 ? 1 : 2; b0 = edges01 ? 3 : 0; b1 = edges01 ? 2 : 3;
                }
                for (int s = 0; s < slices; s++) {
                    float t0 = (float) s / slices, t1 = (float) (s + 1) / slices;
                    float[][] c = new float[4][];
                    if (seg == null) {
                        for (int i = 0; i < 4; i++) c[i] = new float[]{q.x[i], q.y[i], q.z[i], q.u[i], q.v[i]};
                    } else {
                        c[a0] = lerp(q, a0, a1, t0);
                        c[a1] = lerp(q, a0, a1, t1);
                        c[b1] = lerp(q, b0, b1, t1);
                        c[b0] = lerp(q, b0, b1, t0);
                    }
                    for (int i = 0; i < 4; i++) {
                        m.transformPosition(c[i][0], c[i][1], c[i][2], p);
                        verts.add(new float[]{p.x, p.y, p.z, c[i][3], c[i][4]});
                        if (seg != null) {
                            seg.weights(c[i][2] * 16.0F, wt);
                            skin.add(new int[]{own, pb, nb, Math.round(wt[0] * 255.0F), Math.round(wt[1] * 255.0F)});
                        } else {
                            skin.add(new int[]{own, 0, 0, 0, 0});
                        }
                    }
                }
            }
        }
        // free meshes (poly_mesh: smooth horns): corners as they are, blended by their z like the cube corners
        for (ModelMesh mesh : bone.meshes) {
            if (mesh.hidden) continue;
            for (int k : mesh.faces) {
                verts.add(new float[]{mesh.x[k], mesh.y[k], mesh.z[k], mesh.u[k], mesh.v[k]});
                if (seg != null) {
                    seg.weights(mesh.z[k] * 16.0F, wt);
                    skin.add(new int[]{own, pb, nb, Math.round(wt[0] * 255.0F), Math.round(wt[1] * 255.0F)});
                } else {
                    skin.add(new int[]{own, 0, 0, 0, 0});
                }
            }
        }
        for (ModelBone child : bone.children) walk(model, child, segs, verts, skin);
    }

    static float[] lerp(ModelCube.Quad q, int i, int j, float t) {
        return new float[]{q.x[i] + (q.x[j] - q.x[i]) * t, q.y[i] + (q.y[j] - q.y[i]) * t, q.z[i] + (q.z[j] - q.z[i]) * t,
            q.u[i] + (q.u[j] - q.u[i]) * t, q.v[i] + (q.v[j] - q.v[i]) * t};
    }
}
