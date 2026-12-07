package com.bloodwyrm.caraxes.client.render;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import com.bloodwyrm.caraxes.client.model.ModelCube;
import com.bloodwyrm.caraxes.client.model.ModelMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

public final class BedrockModelRenderer {
    private BedrockModelRenderer() {
    }

    public static void render(
        BedrockModel model, PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, float r, float g, float b, float a
    ) {
        render(model, poseStack, buffer, packedLight, packedOverlay, r, g, b, a, null);
    }

    /** Draws only the cubes of the named bones (all bones when {@code only} is null); the rest of the tree still poses them. */
    public static void render(
        BedrockModel model, PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, float r, float g, float b, float a,
        Set<String> only
    ) {
        Map<ModelBone, SpineSkin.Segment> segments = SpineSkin.forModel(model);
        Map<ModelBone, Matrix4f> recorded = new IdentityHashMap<>();
        BedrockModelRenderer.Ctx ctx = new BedrockModelRenderer.Ctx(segments, recorded, buffer, packedLight, packedOverlay, r, g, b, a, only);

        for (ModelBone root : model.roots) {
            renderBone(root, poseStack, ctx);
        }
    }

    private static void renderBone(ModelBone bone, PoseStack poseStack, BedrockModelRenderer.Ctx ctx) {
        if (!bone.hidden) {
            poseStack.pushPose();
            poseStack.translate(-bone.posX / 16.0F, bone.posY / 16.0F, bone.posZ / 16.0F);
            poseStack.translate(bone.pivotX / 16.0F, bone.pivotY / 16.0F, bone.pivotZ / 16.0F);
            if (bone.rotZ != 0.0F) {
                poseStack.mulPose(Axis.ZP.rotation(bone.rotZ));
            }

            if (bone.rotY != 0.0F) {
                poseStack.mulPose(Axis.YP.rotation(bone.rotY));
            }

            if (bone.rotX != 0.0F) {
                poseStack.mulPose(Axis.XP.rotation(bone.rotX));
            }

            poseStack.scale(bone.scaleX, bone.scaleY, bone.scaleZ);
            poseStack.translate(-bone.pivotX / 16.0F, -bone.pivotY / 16.0F, -bone.pivotZ / 16.0F);
            SpineSkin.Segment segment = ctx.segments.get(bone);
            if (segment != null || SpineSkin.isPrev(ctx.segments, bone)) {
                ctx.recorded.put(bone, new Matrix4f(poseStack.last().pose()));
            }

            Matrix4f prevPose = null;
            Matrix4f nextPose = null;
            if (segment != null) {
                prevPose = ctx.recorded.get(segment.prev());
                if (segment.hasNext()) {
                    nextPose = new Matrix4f(poseStack.last().pose());

                    for (ModelBone step : segment.path()) {
                        ModelSpace.applyBone(nextPose, step);
                    }
                }
            }

            boolean draw = ctx.only == null || ctx.only.contains(bone.name);
            for (ModelCube cube : bone.cubes) {
                if (draw && !cube.hidden) {
                    poseStack.pushPose();
                    if (segment != null && prevPose != null) {
                        renderSkinnedCube(cube, segment, prevPose, nextPose, poseStack, ctx);
                    } else {
                        renderCube(cube, poseStack, ctx);
                    }

                    poseStack.popPose();
                }
            }

            for (ModelMesh mesh : bone.meshes) {
                if (draw && !mesh.hidden) {
                    renderMesh(mesh, segment != null && prevPose != null ? segment : null, prevPose, nextPose, poseStack, ctx);
                }
            }

            for (ModelBone child : bone.children) {
                renderBone(child, poseStack, ctx);
            }

            poseStack.popPose();
        }
    }

    private static void renderCube(ModelCube cube, PoseStack poseStack, BedrockModelRenderer.Ctx ctx) {
        if (cube.hasRotation()) {
            poseStack.translate(cube.pivotX / 16.0F, cube.pivotY / 16.0F, cube.pivotZ / 16.0F);
            poseStack.mulPose(new Quaternionf().rotationZYX(cube.rotZ, cube.rotY, cube.rotX));
            poseStack.translate(-cube.pivotX / 16.0F, -cube.pivotY / 16.0F, -cube.pivotZ / 16.0F);
        }

        Matrix4f pose = poseStack.last().pose();
        Matrix3f normalMat = poseStack.last().normal();
        Vector4f pos = new Vector4f();
        Vector3f normal = new Vector3f();
        Vector3f first = new Vector3f();

        for (ModelCube.Quad quad : cube.quads) {
            if (quad != null) {
                normalMat.transform(normal.set(quad.nx, quad.ny, quad.nz));
                if (cube.isFlat(quad.direction)) {
                    pose.transformPosition(quad.x[0], quad.y[0], quad.z[0], first);
                    if (normal.dot(first) > 0.0F) {
                        normal.negate();
                    }
                }

                for (int i = 0; i < 4; i++) {
                    pose.transform(pos.set(quad.x[i], quad.y[i], quad.z[i], 1.0F));
                    ctx.buffer
                        .vertex(
                            pos.x(),
                            pos.y(),
                            pos.z(),
                            ctx.r,
                            ctx.g,
                            ctx.b,
                            ctx.a,
                            quad.u[i],
                            quad.v[i],
                            ctx.overlay,
                            ctx.light,
                            normal.x(),
                            normal.y(),
                            normal.z()
                        );
                }
            }
        }
    }

    private static void renderSkinnedCube(
        ModelCube cube, SpineSkin.Segment segment, Matrix4f prevPose, Matrix4f nextPose, PoseStack poseStack, BedrockModelRenderer.Ctx ctx
    ) {
        Matrix4f prev = withCubeRotation(new Matrix4f(prevPose), cube);
        Matrix4f next = nextPose == null ? null : withCubeRotation(new Matrix4f(nextPose), cube);
        if (cube.hasRotation()) {
            poseStack.translate(cube.pivotX / 16.0F, cube.pivotY / 16.0F, cube.pivotZ / 16.0F);
            poseStack.mulPose(new Quaternionf().rotationZYX(cube.rotZ, cube.rotY, cube.rotX));
            poseStack.translate(-cube.pivotX / 16.0F, -cube.pivotY / 16.0F, -cube.pivotZ / 16.0F);
        }

        Matrix4f own = poseStack.last().pose();
        Matrix3f normalMat = poseStack.last().normal();
        Vector3f normal = new Vector3f();
        Vector3f first = new Vector3f();
        BedrockModelRenderer.Blender blend = new BedrockModelRenderer.Blender(segment, prev, own, next);

        for (ModelCube.Quad quad : cube.quads) {
            if (quad != null) {
                normalMat.transform(normal.set(quad.nx, quad.ny, quad.nz));
                if (cube.isFlat(quad.direction)) {
                    own.transformPosition(quad.x[0], quad.y[0], quad.z[0], first);
                    if (normal.dot(first) > 0.0F) {
                        normal.negate();
                    }
                }

                float zMin = Math.min(Math.min(quad.z[0], quad.z[1]), Math.min(quad.z[2], quad.z[3])) * 16.0F;
                float zMax = Math.max(Math.max(quad.z[0], quad.z[1]), Math.max(quad.z[2], quad.z[3])) * 16.0F;
                boolean edges01 = Math.abs(quad.z[0] - quad.z[1]) > Math.abs(quad.z[1] - quad.z[2]);
                int slices = Math.max(1, (int)Math.ceil((double)((zMax - zMin) / 4.0F)));
                if (zMax - zMin < 0.5F) {
                    slices = 1;
                }

                int a0 = edges01 ? 0 : 1;
                int a1 = edges01 ? 1 : 2;
                int b0 = edges01 ? 3 : 0;
                int b1 = edges01 ? 2 : 3;

                for (int s = 0; s < slices; s++) {
                    float t0 = (float)s / (float)slices;
                    float t1 = (float)(s + 1) / (float)slices;
                    float[][] c = new float[4][];
                    c[a0] = lerpCorner(quad, a0, a1, t0);
                    c[a1] = lerpCorner(quad, a0, a1, t1);
                    c[b1] = lerpCorner(quad, b0, b1, t1);
                    c[b0] = lerpCorner(quad, b0, b1, t0);

                    for (int i = 0; i < 4; i++) {
                        Vector3f p = blend.apply(c[i][0], c[i][1], c[i][2]);
                        ctx.buffer
                            .vertex(p.x, p.y, p.z, ctx.r, ctx.g, ctx.b, ctx.a, c[i][3], c[i][4], ctx.overlay, ctx.light, normal.x(), normal.y(), normal.z());
                    }
                }
            }
        }
    }

    /**
     * A free mesh: every corner with its own normal, so the lighting blends smoothly across the faces. On a bone that
     * the spine skin bends (segment not null) each corner is blended between the neighbouring bones by its z, like
     * the cubes' corners; the normals follow the bone itself.
     */
    private static void renderMesh(
        ModelMesh mesh, SpineSkin.Segment segment, Matrix4f prevPose, Matrix4f nextPose, PoseStack poseStack, BedrockModelRenderer.Ctx ctx
    ) {
        Matrix4f own = poseStack.last().pose();
        Matrix3f normalMat = poseStack.last().normal();
        BedrockModelRenderer.Blender blend = segment == null ? null : new BedrockModelRenderer.Blender(segment, prevPose, own, nextPose);
        Vector3f p = new Vector3f();
        Vector3f n = new Vector3f();

        for (int k : mesh.faces) {
            if (blend != null) {
                p.set(blend.apply(mesh.x[k], mesh.y[k], mesh.z[k]));
            } else {
                own.transformPosition(mesh.x[k], mesh.y[k], mesh.z[k], p);
            }

            normalMat.transform(n.set(mesh.nx[k], mesh.ny[k], mesh.nz[k]));
            ctx.buffer.vertex(p.x, p.y, p.z, ctx.r, ctx.g, ctx.b, ctx.a, mesh.u[k], mesh.v[k], ctx.overlay, ctx.light, n.x, n.y, n.z);
        }
    }

    private static float[] lerpCorner(ModelCube.Quad q, int i, int j, float t) {
        return new float[]{
            q.x[i] + (q.x[j] - q.x[i]) * t,
            q.y[i] + (q.y[j] - q.y[i]) * t,
            q.z[i] + (q.z[j] - q.z[i]) * t,
            q.u[i] + (q.u[j] - q.u[i]) * t,
            q.v[i] + (q.v[j] - q.v[i]) * t
        };
    }

    private static Matrix4f withCubeRotation(Matrix4f m, ModelCube cube) {
        if (cube.hasRotation()) {
            m.translate(cube.pivotX / 16.0F, cube.pivotY / 16.0F, cube.pivotZ / 16.0F);
            m.rotate(new Quaternionf().rotationZYX(cube.rotZ, cube.rotY, cube.rotX));
            m.translate(-cube.pivotX / 16.0F, -cube.pivotY / 16.0F, -cube.pivotZ / 16.0F);
        }

        return m;
    }

    private static final class Blender {
        final SpineSkin.Segment segment;
        final Matrix4f prev;
        final Matrix4f own;
        final Matrix4f next;
        final float[] w = new float[3];
        final Vector3f a = new Vector3f();
        final Vector3f b = new Vector3f();
        final Vector3f out = new Vector3f();

        Blender(SpineSkin.Segment segment, Matrix4f prev, Matrix4f own, Matrix4f next) {
            this.segment = segment;
            this.prev = prev;
            this.own = own;
            this.next = next;
        }

        Vector3f apply(float x, float y, float z) {
            this.segment.weights(z * 16.0F, this.w);
            this.own.transformPosition(x, y, z, this.out).mul(this.w[1]);
            if (this.w[0] > 0.0F) {
                this.out.add(this.prev.transformPosition(x, y, z, this.a).mul(this.w[0]));
            }

            if (this.w[2] > 0.0F && this.next != null) {
                this.out.add(this.next.transformPosition(x, y, z, this.b).mul(this.w[2]));
            }

            return this.out;
        }
    }

    private static record Ctx(
        Map<ModelBone, SpineSkin.Segment> segments,
        Map<ModelBone, Matrix4f> recorded,
        VertexConsumer buffer,
        int light,
        int overlay,
        float r,
        float g,
        float b,
        float a,
        Set<String> only
    ) {
    }
}
