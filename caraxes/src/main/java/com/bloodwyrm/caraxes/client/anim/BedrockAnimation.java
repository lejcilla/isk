package com.bloodwyrm.caraxes.client.anim;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

public final class BedrockAnimation {
    public final String name;
    public final boolean loop;
    public final double length;
    public final Map<String, BedrockAnimation.BoneTrack> tracks;

    private BedrockAnimation(String name, boolean loop, double length, Map<String, BedrockAnimation.BoneTrack> tracks) {
        this.name = name;
        this.loop = loop;
        this.length = length;
        this.tracks = tracks;
    }

    public double localTime(double secondsSinceStart) {
        if (!Double.isInfinite(this.length) && !(this.length <= 0.0)) {
            return this.loop ? secondsSinceStart % this.length : Math.min(secondsSinceStart, this.length);
        } else {
            return secondsSinceStart;
        }
    }

    public void apply(BedrockModel model, AnimContext ctx, float weight) {
        double t = ctx.animTime;
        double[] out = new double[3];

        for (Entry<String, BedrockAnimation.BoneTrack> e : this.tracks.entrySet()) {
            ModelBone bone = model.bone(e.getKey());
            if (bone != null) {
                BedrockAnimation.BoneTrack track = e.getValue();
                if (track.rotation != null) {
                    track.rotation.sample(t, ctx, out);
                    float rx = (float)Math.toRadians(-out[0]) + bone.restRotX;
                    float ry = (float)Math.toRadians(-out[1]) + bone.restRotY;
                    float rz = (float)Math.toRadians(out[2]) + bone.restRotZ;
                    bone.rotX = lerp(bone.rotX, rx, weight);
                    bone.rotY = lerp(bone.rotY, ry, weight);
                    bone.rotZ = lerp(bone.rotZ, rz, weight);
                }

                if (track.position != null) {
                    track.position.sample(t, ctx, out);
                    bone.posX = lerp(bone.posX, (float)out[0], weight);
                    bone.posY = lerp(bone.posY, (float)out[1], weight);
                    bone.posZ = lerp(bone.posZ, (float)out[2], weight);
                }

                if (track.scale != null) {
                    track.scale.sample(t, ctx, out);
                    bone.scaleX = lerp(bone.scaleX, (float)out[0], weight);
                    bone.scaleY = lerp(bone.scaleY, (float)out[1], weight);
                    bone.scaleZ = lerp(bone.scaleZ, (float)out[2], weight);
                }
            }
        }
    }

    public void applyAdditive(BedrockModel model, AnimContext ctx, float weight) {
        double t = ctx.animTime;
        double[] out = new double[3];

        for (Entry<String, BedrockAnimation.BoneTrack> e : this.tracks.entrySet()) {
            ModelBone bone = model.bone(e.getKey());
            if (bone != null) {
                BedrockAnimation.BoneTrack track = e.getValue();
                if (track.rotation != null) {
                    track.rotation.sample(t, ctx, out);
                    bone.rotX = bone.rotX + (float)Math.toRadians(-out[0]) * weight;
                    bone.rotY = bone.rotY + (float)Math.toRadians(-out[1]) * weight;
                    bone.rotZ = bone.rotZ + (float)Math.toRadians(out[2]) * weight;
                }

                if (track.position != null) {
                    track.position.sample(t, ctx, out);
                    bone.posX = bone.posX + (float)out[0] * weight;
                    bone.posY = bone.posY + (float)out[1] * weight;
                    bone.posZ = bone.posZ + (float)out[2] * weight;
                }

                if (track.scale != null) {
                    track.scale.sample(t, ctx, out);
                    bone.scaleX = bone.scaleX * (1.0F + ((float)out[0] - 1.0F) * weight);
                    bone.scaleY = bone.scaleY * (1.0F + ((float)out[1] - 1.0F) * weight);
                    bone.scaleZ = bone.scaleZ * (1.0F + ((float)out[2] - 1.0F) * weight);
                }
            }
        }
    }

    private static float lerp(float a, float b, float t) {
        return t >= 1.0F ? b : a + (b - a) * t;
    }

    public static Map<String, BedrockAnimation> parseFile(JsonObject root) {
        Map<String, BedrockAnimation> out = new LinkedHashMap<>();
        JsonObject anims = root.getAsJsonObject("animations");

        for (Entry<String, JsonElement> e : anims.entrySet()) {
            out.put(e.getKey(), parse(e.getKey(), e.getValue().getAsJsonObject()));
        }

        return out;
    }

    static BedrockAnimation parse(String name, JsonObject json) {
        boolean loop = json.has("loop")
            && json.get("loop").isJsonPrimitive()
            && json.get("loop").getAsJsonPrimitive().isBoolean()
            && json.get("loop").getAsBoolean();
        Map<String, BedrockAnimation.BoneTrack> tracks = new LinkedHashMap<>();
        double maxKey = 0.0;
        if (json.has("bones")) {
            for (Entry<String, JsonElement> e : json.getAsJsonObject("bones").entrySet()) {
                JsonObject b = e.getValue().getAsJsonObject();
                BedrockAnimation.Channel rot = b.has("rotation") ? channel(b.get("rotation"), 0.0) : null;
                BedrockAnimation.Channel pos = b.has("position") ? channel(b.get("position"), 0.0) : null;
                BedrockAnimation.Channel scl = b.has("scale") ? channel(b.get("scale"), 1.0) : null;

                for (BedrockAnimation.Channel c : new BedrockAnimation.Channel[]{rot, pos, scl}) {
                    if (c != null) {
                        maxKey = Math.max(maxKey, c.lastKeyTime());
                    }
                }

                tracks.put(e.getKey(), new BedrockAnimation.BoneTrack(rot, pos, scl));
            }
        }

        double length = maxKey == 0.0 ? Double.POSITIVE_INFINITY : maxKey;
        return new BedrockAnimation(name, loop, length, tracks);
    }

    private static BedrockAnimation.Channel channel(JsonElement el, double defaultValue) {
        if (el.isJsonObject() && !el.getAsJsonObject().has("vector")) {
            JsonObject obj = el.getAsJsonObject();
            List<BedrockAnimation.Keyframe> frames = new ArrayList<>();

            for (Entry<String, JsonElement> e : obj.entrySet()) {
                double time = Double.parseDouble(e.getKey());
                JsonElement v = e.getValue();
                if (v.isJsonObject() && !v.getAsJsonObject().has("vector")) {
                    JsonObject k = v.getAsJsonObject();
                    Molang.Expr[] post = vector(k.has("post") ? k.get("post") : k.get("pre"), defaultValue);
                    Molang.Expr[] pre = k.has("pre") ? vector(k.get("pre"), defaultValue) : post;
                    boolean catmull = k.has("lerp_mode") && "catmullrom".equals(k.get("lerp_mode").getAsString());
                    frames.add(new BedrockAnimation.Keyframe(time, pre, post, catmull));
                } else {
                    Molang.Expr[] vec = vector(v, defaultValue);
                    frames.add(new BedrockAnimation.Keyframe(time, vec, vec, false));
                }
            }

            frames.sort(Comparator.comparingDouble(BedrockAnimation.Keyframe::time));
            return new BedrockAnimation.KeyframeChannel(frames);
        } else {
            Molang.Expr[] v = vector(el, defaultValue);
            return new BedrockAnimation.StaticChannel(v[0], v[1], v[2]);
        }
    }

    private static Molang.Expr[] vector(JsonElement el, double defaultValue) {
        if (el.isJsonObject() && el.getAsJsonObject().has("vector")) {
            el = el.getAsJsonObject().get("vector");
        }

        if (el.isJsonArray()) {
            JsonArray a = el.getAsJsonArray();
            return new Molang.Expr[]{value(a.get(0)), value(a.get(1)), value(a.get(2))};
        } else {
            Molang.Expr v = el == null ? Molang.constant(defaultValue) : value(el);
            return new Molang.Expr[]{v, v, v};
        }
    }

    private static Molang.Expr value(JsonElement el) {
        JsonPrimitive p = el.getAsJsonPrimitive();
        if (p.isNumber()) {
            return Molang.constant(p.getAsDouble());
        } else {
            String s = p.getAsString().trim();
            return s.isEmpty() ? Molang.constant(0.0) : Molang.parse(s);
        }
    }

    public static record BoneTrack(BedrockAnimation.Channel rotation, BedrockAnimation.Channel position, BedrockAnimation.Channel scale) {
    }

    public interface Channel {
        void sample(double var1, AnimContext var3, double[] var4);

        double lastKeyTime();
    }

    static record Keyframe(double time, Molang.Expr[] pre, Molang.Expr[] post, boolean catmull) {
    }

    static final class KeyframeChannel implements BedrockAnimation.Channel {
        final List<BedrockAnimation.Keyframe> frames;

        KeyframeChannel(List<BedrockAnimation.Keyframe> frames) {
            this.frames = frames;
        }

        @Override
        public double lastKeyTime() {
            return this.frames.get(this.frames.size() - 1).time;
        }

        @Override
        public void sample(double t, AnimContext ctx, double[] out) {
            int n = this.frames.size();
            BedrockAnimation.Keyframe first = this.frames.get(0);
            if (n != 1 && !(t <= first.time)) {
                BedrockAnimation.Keyframe last = this.frames.get(n - 1);
                if (t >= last.time) {
                    eval(last.post, ctx, out);
                } else {
                    int i = 0;

                    while (i < n - 2 && this.frames.get(i + 1).time <= t) {
                        i++;
                    }

                    BedrockAnimation.Keyframe k0 = this.frames.get(i);
                    BedrockAnimation.Keyframe k1 = this.frames.get(i + 1);
                    double alpha = (t - k0.time) / (k1.time - k0.time);
                    double[] a = new double[3];
                    double[] b = new double[3];
                    eval(k0.post, ctx, a);
                    eval(k1.pre, ctx, b);
                    if (k0.catmull || k1.catmull) {
                        double[] p0 = new double[3];
                        double[] p3 = new double[3];
                        if (i > 0) {
                            eval(this.frames.get(i - 1).post, ctx, p0);
                        } else {
                            System.arraycopy(a, 0, p0, 0, 3);
                        }

                        if (i + 2 < n) {
                            eval(this.frames.get(i + 2).pre, ctx, p3);
                        } else {
                            System.arraycopy(b, 0, p3, 0, 3);
                        }

                        for (int c = 0; c < 3; c++) {
                            out[c] = catmullRom(alpha, p0[c], a[c], b[c], p3[c]);
                        }
                    } else {
                        for (int c = 0; c < 3; c++) {
                            out[c] = a[c] + (b[c] - a[c]) * alpha;
                        }
                    }
                }
            } else {
                eval(t <= first.time ? first.pre : first.post, ctx, out);
            }
        }

        private static void eval(Molang.Expr[] v, AnimContext ctx, double[] out) {
            out[0] = v[0].eval(ctx);
            out[1] = v[1].eval(ctx);
            out[2] = v[2].eval(ctx);
        }

        private static double catmullRom(double t, double p0, double p1, double p2, double p3) {
            double t2 = t * t;
            double t3 = t2 * t;
            return 0.5 * (2.0 * p1 + (-p0 + p2) * t + (2.0 * p0 - 5.0 * p1 + 4.0 * p2 - p3) * t2 + (-p0 + 3.0 * p1 - 3.0 * p2 + p3) * t3);
        }
    }

    static record StaticChannel(Molang.Expr x, Molang.Expr y, Molang.Expr z) implements BedrockAnimation.Channel {
        @Override
        public void sample(double time, AnimContext ctx, double[] out) {
            out[0] = this.x.eval(ctx);
            out[1] = this.y.eval(ctx);
            out[2] = this.z.eval(ctx);
        }

        @Override
        public double lastKeyTime() {
            return 0.0;
        }
    }
}
