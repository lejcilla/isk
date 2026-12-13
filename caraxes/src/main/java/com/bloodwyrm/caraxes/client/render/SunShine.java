package com.bloodwyrm.caraxes.client.render;

import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.ModelBone;
import com.bloodwyrm.caraxes.client.model.ModelCube;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A dragon that shines like the sun by day (Sunfyre). Under an open sky in daylight he is drawn as if lit by his own
 * light, with a share of his own colours added on top, unshaded, so even his sides turned from the light glow. Now
 * and then a wave of brighter light runs down him from the nose to the tail, and golden glints spark off his hide.
 * At night, under a roof, and in the Nether and the End he looks as any other dragon does. Rain and storms dim it.
 */
public final class SunShine {
    /** Lengthwise strips of the body, each drawn with its own brightness as the wave passes. */
    private static final int BANDS = 12;
    /** Ticks from one wave of light down the body to the next, and ticks a wave takes from the nose to the tail. */
    private static final float PERIOD = 100.0F;
    private static final float SWEEP = 34.0F;
    /** How much brighter the wave makes the skin under it, and its width (a share of the body's length). */
    private static final float WAVE = 0.7F;
    private static final float WIDTH = 0.1F;
    /** Golden glints per tick in full sun. */
    private static final float GLINTS = 1.4F;
    private static final Map<BedrockModel, Band[]> BAND_CACHE = new WeakHashMap<>();
    private static final Map<BedrockModel, Spots> SPOT_CACHE = new WeakHashMap<>();
    private static final Map<CaraxesEntity, Integer> LAST_GLINT = new WeakHashMap<>();
    /** Per dragon: the shine drawn last and when (ticks), so the shine fades rather than switches. */
    private static final Map<CaraxesEntity, float[]> FADE = new WeakHashMap<>();
    /** Shine gained or lost per tick (a full fade takes a second). */
    private static final float FADE_RATE = 0.05F;

    private SunShine() {
    }

    /** How much the sun shines on the dragon: 1 in full daylight under an open sky, 0 at night, in caves, under a
     * roof or deep shade, and in a dimension without a sun. It fades in and out over about a second rather than
     * switching, as he flies out of a cave or the sun sets. */
    public static float level(CaraxesEntity entity, float partialTick, int packedLight) {
        float target = sunlight(entity, partialTick, packedLight);
        float now = (float)entity.tickCount + partialTick;
        float[] last = FADE.get(entity);
        if (last == null) {
            FADE.put(entity, new float[]{target, now});
            return target;
        }

        float step = Mth.clamp(now - last[1], 0.0F, 20.0F) * FADE_RATE;
        last[0] += Mth.clamp(target - last[0], -step, step);
        last[1] = now;
        return last[0];
    }

    private static float sunlight(CaraxesEntity entity, float partialTick, int packedLight) {
        Level level = entity.level();
        if (!(level instanceof ClientLevel client) || !level.dimensionType().hasSkyLight() || level.dimensionType().hasFixedTime()) {
            return 0.0F;
        }

        // the sky's brightness: 0.2 at night up to 1.0 at a clear noon, lower in rain and storms
        float day = (client.getSkyDarken(partialTick) - 0.2F) / 0.8F;
        float sun = Mth.clamp((day - 0.3F) / 0.5F, 0.0F, 1.0F);
        // sky light 15 is the open sky; it falls by one a block into a cave or under a roof: gone by 12
        float open = Mth.clamp((LightTexture.sky(packedLight) - 12) / 3.0F, 0.0F, 1.0F);
        return sun * open;
    }

    /** The light to draw the dragon with: lifted toward full-bright as the sun shines on it. */
    public static int light(int packedLight, float shine) {
        if (shine <= 0.0F) {
            return packedLight;
        }

        int lift = Math.round(15.0F * shine);
        return LightTexture.pack(Math.max(LightTexture.block(packedLight), lift), Math.max(LightTexture.sky(packedLight), lift));
    }

    /** The shine over the body (after the body itself is drawn, with the same pose). */
    public static void renderBody(BedrockModel model, PoseStack pose, MultiBufferSource buffers, int overlay, float shine, float strength, float age) {
        VertexConsumer vc = buffers.getBuffer(SunShineRenderType.shine(model.profile.texture));
        float wave = wave(age);

        for (Band band : bands(model)) {
            float k = strength * shine * (1.0F + WAVE * bump(band.middle, wave));
            BedrockModelRenderer.render(model, pose, vc, LightTexture.FULL_BRIGHT, overlay, k, k, k, 1.0F, band.bones);
        }
    }

    /** The shine over the wing membranes (after they are drawn, with the same pose). */
    public static void renderWings(BedrockModel model, PoseStack pose, MultiBufferSource buffers, int overlay, float shine, float strength, float age) {
        // from the front only, as the membranes are drawn: both their sheets at once would flicker in squares
        VertexConsumer vc = buffers.getBuffer(SunShineRenderType.shineFront(model.profile.membraneTexture));
        float k = strength * shine * (1.0F + WAVE * bump(wingMiddle(model), wave(age)));
        WingMembrane.emitAgain(model, pose, vc, LightTexture.FULL_BRIGHT, overlay, k);
    }

    /** Golden glints sparking off the hide, once a tick (after the body is posed). */
    public static void glints(CaraxesEntity entity, BedrockModel model, float partialTick, float shine) {
        if (shine < 0.05F || entity.isInvisible()) {
            return;
        }

        Integer last = LAST_GLINT.put(entity, entity.tickCount);
        if (last != null && last == entity.tickCount) {
            return;
        }

        Spots spots = spots(model);
        if (spots.total <= 0.0F) {
            return;
        }

        RandomSource random = entity.getRandom();
        float rate = GLINTS * shine;
        int n = (int)rate + (random.nextFloat() < rate - (int)rate ? 1 : 0);
        double x = Mth.lerp((double)partialTick, entity.xo, entity.getX());
        double y = Mth.lerp((double)partialTick, entity.yo, entity.getY());
        double z = Mth.lerp((double)partialTick, entity.zo, entity.getZ());
        Vector3f p = new Vector3f();

        for (int i = 0; i < n; i++) {
            Spot spot = spots.pick(random.nextFloat() * spots.total);
            if (!visible(spot.bone) || spot.cube.hidden) {
                continue;
            }

            Matrix4f m = ModelSpace.entityToModel(entity, partialTick);
            ModelSpace.applyChain(m, spot.bone);
            ModelCube c = spot.cube;
            if (c.hasRotation()) {
                m.translate(c.pivotX / 16.0F, c.pivotY / 16.0F, c.pivotZ / 16.0F);
                m.rotate(new Quaternionf().rotationZYX(c.rotZ, c.rotY, c.rotX));
                m.translate(-c.pivotX / 16.0F, -c.pivotY / 16.0F, -c.pivotZ / 16.0F);
            }

            ModelCube.Quad q = spot.quad;
            float s = random.nextFloat();
            float t = random.nextFloat();
            p.set(
                Mth.lerp(t, Mth.lerp(s, q.x[0], q.x[1]), Mth.lerp(s, q.x[3], q.x[2])),
                Mth.lerp(t, Mth.lerp(s, q.y[0], q.y[1]), Mth.lerp(s, q.y[3], q.y[2])),
                Mth.lerp(t, Mth.lerp(s, q.z[0], q.z[1]), Mth.lerp(s, q.z[3], q.z[2]))
            );
            m.transformPosition(p);
            entity.level().addParticle(ParticleTypes.WAX_ON, x + p.x, y + p.y, z + p.z, 0.0, 0.0, 0.0);
        }
    }

    /** Where the wave is along the body (0 the nose, 1 the tail tip), or far off it between two waves. */
    private static float wave(float age) {
        float phase = age % PERIOD;
        return phase < SWEEP ? -2.0F * WIDTH + (1.0F + 4.0F * WIDTH) * phase / SWEEP : -10.0F;
    }

    private static float bump(float at, float wave) {
        float d = (at - wave) / WIDTH;
        return (float)Math.exp(-d * d);
    }

    private static boolean visible(ModelBone bone) {
        for (ModelBone b = bone; b != null; b = b.parent) {
            if (b.hidden) {
                return false;
            }
        }

        return true;
    }

    /** The bones with cubes, in lengthwise strips by where their pivot sits (nose to tail tip). */
    private static Band[] bands(BedrockModel model) {
        return BAND_CACHE.computeIfAbsent(model, m -> {
            float lo = Float.MAX_VALUE;
            float hi = -Float.MAX_VALUE;
            for (ModelBone b : m.allBones) {
                if (!b.cubes.isEmpty()) {
                    lo = Math.min(lo, b.pivotZ);
                    hi = Math.max(hi, b.pivotZ);
                }
            }

            List<Set<String>> sets = new ArrayList<>();
            for (int i = 0; i < BANDS; i++) {
                sets.add(new HashSet<>());
            }

            for (ModelBone b : m.allBones) {
                if (!b.cubes.isEmpty()) {
                    sets.get(band(b.pivotZ, lo, hi)).add(b.name);
                }
            }

            List<Band> out = new ArrayList<>();
            for (int i = 0; i < BANDS; i++) {
                if (!sets.get(i).isEmpty()) {
                    out.add(new Band((i + 0.5F) / BANDS, Set.copyOf(sets.get(i))));
                }
            }

            return out.toArray(new Band[0]);
        });
    }

    private static int band(float z, float lo, float hi) {
        return Mth.clamp((int)((z - lo) / Math.max(hi - lo, 1.0F) * BANDS), 0, BANDS - 1);
    }

    /** Where the wings sit along the body, as a band's middle. */
    private static float wingMiddle(BedrockModel model) {
        ModelBone wings = model.bone("wings");
        if (wings == null) {
            return 0.4F;
        }

        for (Band band : bands(model)) {
            for (ModelBone b : model.allBones) {
                if (b.parent == wings && band.bones.contains(b.name)) {
                    return band.middle;
                }
            }
        }

        return 0.4F;
    }

    /** Every face of every cube a glint can spark on, by its area (the wing membranes and the smallest bits, such as
     * the teeth, left out). */
    private static Spots spots(BedrockModel model) {
        return SPOT_CACHE.computeIfAbsent(model, m -> {
            List<Spot> list = new ArrayList<>();
            for (ModelBone b : m.allBones) {
                if (b.name.endsWith("_membrane")) {
                    continue;
                }

                for (ModelCube c : b.cubes) {
                    if (Math.min(Math.min(c.sizeX, c.sizeY), c.sizeZ) < 0.6F && Math.max(Math.max(c.sizeX, c.sizeY), c.sizeZ) < 2.0F) {
                        continue;
                    }

                    for (ModelCube.Quad q : c.quads) {
                        if (q != null) {
                            float area = area(q);
                            if (area > 1.0E-6F) {
                                list.add(new Spot(b, c, q, area));
                            }
                        }
                    }
                }
            }

            return new Spots(list);
        });
    }

    private static float area(ModelCube.Quad q) {
        Vector3f a = new Vector3f(q.x[1] - q.x[0], q.y[1] - q.y[0], q.z[1] - q.z[0]);
        Vector3f b = new Vector3f(q.x[3] - q.x[0], q.y[3] - q.y[0], q.z[3] - q.z[0]);
        return a.cross(b).length();
    }

    private record Band(float middle, Set<String> bones) {
    }

    private record Spot(ModelBone bone, ModelCube cube, ModelCube.Quad quad, float area) {
    }

    private static final class Spots {
        final Spot[] spots;
        final float[] upTo;
        final float total;

        Spots(List<Spot> list) {
            this.spots = list.toArray(new Spot[0]);
            this.upTo = new float[this.spots.length];
            float sum = 0.0F;
            for (int i = 0; i < this.spots.length; i++) {
                sum += this.spots[i].area;
                this.upTo[i] = sum;
            }

            this.total = sum;
        }

        Spot pick(float at) {
            int lo = 0;
            int hi = this.spots.length - 1;
            while (lo < hi) {
                int mid = (lo + hi) >>> 1;
                if (this.upTo[mid] < at) {
                    lo = mid + 1;
                } else {
                    hi = mid;
                }
            }

            return this.spots[lo];
        }
    }
}
