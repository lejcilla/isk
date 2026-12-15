package com.bloodwyrm.caraxes.client.render;

import com.bloodwyrm.caraxes.client.anim.CaraxesAnimator;
import com.bloodwyrm.caraxes.config.CaraxesConfig;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import com.bloodwyrm.caraxes.registry.ModParticles;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * The wind of a dragon's wings on water. A dragon flying low over a lake, river or sea stirs the surface under it:
 * rings of ripples spread out from under its body all the time, every downstroke of the wings slaps the water with a
 * gust (a wide ring, rings under both wings, a burst of spray blown outwards), and flying fast and low it leaves a
 * wake of rings, foam and spray. The lower it flies the stronger all of it; from about a body length up the water
 * no longer feels it. Bigger dragons stir a wider patch from higher up.
 *
 * <p>Purely client side: it reads where the dragons are and spawns particles, nothing is sent to the server.
 */
@EventBusSubscriber(
    modid = "caraxes",
    bus = Bus.FORGE,
    value = {Dist.CLIENT}
)
public final class DragonWaterFx {
    /** Dragons farther than this from the camera are not looked at. */
    private static final double RANGE = 160.0;
    /** Widest body the effect scales to (the largest dragons are about 11 blocks wide). */
    private static final float MAX_WIDTH = 12.0F;
    private static final Map<Entity, DragonWaterFx.Track> TRACKS = new WeakHashMap<>();
    /** Dragons of the bundled Fire &amp; Steel mod: their "is flying" method, looked up once per class. */
    private static final Map<Class<?>, Optional<Method>> FS_FLYING = new HashMap<>();
    private static final MutableBlockPos POS = new MutableBlockPos();
    private static ClientLevel trackedLevel;

    private DragonWaterFx() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent event) {
        if (event.phase != Phase.END) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level != trackedLevel) {
            TRACKS.clear();
            trackedLevel = level;
        }

        if (level == null || mc.isPaused() || !CaraxesConfig.waterEffects()) {
            return;
        }

        double amount = CaraxesConfig.waterEffectAmount() * switch (mc.options.particles().get()) {
            case ALL -> 1.0;
            case DECREASED -> 0.55;
            case MINIMAL -> 0.25;
        };
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        RandomSource rnd = level.random;

        for (Entity e : level.entitiesForRendering()) {
            boolean dragon = e instanceof CaraxesEntity;
            if (!dragon && !isFireSteelDragon(e)) {
                continue;
            }

            DragonWaterFx.Track track = TRACKS.computeIfAbsent(e, k -> new DragonWaterFx.Track());
            track.landPulses(level, amount, rnd);
            if (e.distanceToSqr(eye) > RANGE * RANGE) {
                track.lose();
                continue;
            }

            boolean flying;
            double phase;
            float flap;
            float down;
            if (e instanceof CaraxesEntity d) {
                flying = d.isFlying() && !d.isAsleep();
                if (d.clientAnimationState instanceof CaraxesAnimator.State st) {
                    phase = st.wingPhase();
                    flap = st.wingFlap();
                    down = st.wingDownFraction();
                } else {
                    phase = (double)e.tickCount / 20.0 * 0.75;
                    flap = 1.0F;
                    down = 0.56F;
                }
            } else {
                // no wing clock to read: a steady beat a little slower than a mid-sized dragon's
                flying = fireSteelFlying(e);
                phase = (double)e.tickCount / 20.0 * 0.65;
                flap = 1.0F;
                down = 0.56F;
            }

            if (flying && e.isAlive()) {
                tickDragon(level, e, track, phase, flap, down, amount, rnd);
            } else {
                track.lose();
            }
        }
    }

    private static void tickDragon(ClientLevel level, Entity e, DragonWaterFx.Track tr, double phase, float flap, float down, double amount, RandomSource rnd) {
        float width = Mth.clamp(e.getBbWidth(), 1.0F, MAX_WIDTH);
        float scale = width / 4.2F;
        // the wings reach far beyond the hitbox: the stirred patch is about as wide as the spread wings
        double reach = Math.min(45.0, (double)width * 5.5);
        double maxH = Math.min(40.0, 8.0 + (double)width * 4.0);
        double surf = surfaceBelow(level, e.getX(), e.getY(), e.getZ(), (double)e.getBbHeight(), maxH);
        long beat = (long)Math.floor(phase - (double)down * 0.55);
        boolean newBeat = tr.lastBeat != Long.MIN_VALUE && beat > tr.lastBeat && beat <= tr.lastBeat + 3L;
        tr.lastBeat = beat;
        if (Double.isNaN(surf)) {
            tr.lose();
            return;
        }

        double h = Math.max(0.0, e.getY() - surf);
        if (h > maxH) {
            tr.lose();
            return;
        }

        float near = (float)Mth.clamp(1.0 - h / maxH, 0.0, 1.0);
        float power = (float)Math.pow((double)near, 1.5);
        float beating = Mth.clamp(flap, 0.0F, 1.0F);
        double cx = e.getX();
        double cz = e.getZ();
        double vx = e.getX() - e.xo;
        double vz = e.getZ() - e.zo;
        double speed = Math.sqrt(vx * vx + vz * vz);
        float yaw = (e instanceof CaraxesEntity ? ((CaraxesEntity)e).yBodyRot : e.getYRot()) * (float) (Math.PI / 180.0);
        // rings are what makes it read as wind on water: keep some of them even on low particle settings
        double ringAmount = Math.max(0.5, Math.min(amount, 1.5));

        // each downstroke: a gust that reaches the water a moment later, the longer the higher the dragon flies
        if (newBeat && beating > 0.25F && power > 0.03F) {
            DragonWaterFx.Pulse p = new DragonWaterFx.Pulse();
            p.delay = (int)Math.round(h * 0.25);
            p.x = cx + vx * (double)p.delay * 0.5;
            p.z = cz + vz * (double)p.delay * 0.5;
            p.y = surf;
            p.strength = power * (0.6F + 0.4F * beating);
            p.reach = reach;
            p.scale = scale;
            p.yaw = yaw;
            tr.pending.add(p);
        }

        // the steady downwash: small rings popping up all over the patch under the body
        float steady = 0.45F + 0.55F * beating;
        int rings = count(rnd, ringAmount * (double)power * 1.1 * (double)steady);
        double spread = reach * (0.12 + 0.22 * (1.0 - (double)near));

        for (int i = 0; i < rings; i++) {
            double x = cx + rnd.nextGaussian() * spread;
            double z = cz + rnd.nextGaussian() * spread;
            ring(
                level, x, z, surf, 0.3F + 0.5F * rnd.nextFloat(), (2.5F + 5.0F * rnd.nextFloat()) * (0.5F + 0.5F * power) * scale,
                26 + rnd.nextInt(18), 0.5F + 0.45F * power
            );
        }

        // spray blown off the water close under the dragon
        if (power > 0.3F) {
            int puffs = count(rnd, amount * (double)(power - 0.3F) * 5.0 * (double)steady);

            for (int i = 0; i < puffs; i++) {
                double ang = rnd.nextDouble() * Math.PI * 2.0;
                double dist = reach * (0.08 + 0.25 * rnd.nextDouble());
                double out = (0.12 + 0.25 * (double)power) * (0.6 + 0.8 * rnd.nextDouble());
                mist(
                    level, cx + Math.cos(ang) * dist, cz + Math.sin(ang) * dist, surf, Math.cos(ang) * out + vx * 0.3,
                    0.01 + 0.04 * rnd.nextDouble(), Math.sin(ang) * out + vz * 0.3, (1.0F + 0.8F * rnd.nextFloat()) * scale, 25 + rnd.nextInt(20),
                    0.5F + 0.5F * power
                );
            }
        }

        // a wake behind a dragon flying fast and low
        if (speed > 0.2 && power > 0.3F) {
            double dx = vx / speed;
            double dz = vz / speed;
            double sideX = -dz;
            double sideZ = dx;
            double spacing = 0.4 + 1.2 * (double)scale;
            tr.wakeCarry += speed;

            while (tr.wakeCarry >= spacing) {
                tr.wakeCarry -= spacing;
                // spread evenly back along the path flown this tick
                double back = Math.min(tr.wakeCarry, speed);
                double x = cx - dx * back;
                double z = cz - dz * back;
                ring(
                    level, x, z, surf, 0.4F * scale, (1.5F + 1.5F * power) * scale + (float)speed * 0.8F, 30 + rnd.nextInt(12),
                    0.3F + 0.5F * power
                );
                if (power > 0.55F && rnd.nextDouble() < amount * 0.7) {
                    double side = rnd.nextBoolean() ? 1.0 : -1.0;
                    foam(
                        level, x + sideX * side * reach * 0.08, z + sideZ * side * reach * 0.08, surf, sideX * side * 0.06, sideZ * side * 0.06,
                        (0.8F + 0.8F * rnd.nextFloat()) * scale, (2.0F + 1.5F * rnd.nextFloat()) * scale, 40 + rnd.nextInt(30), 0.4F + 0.5F * power
                    );
                }
            }

            // the two arms of the wake: spray thrown out sideways behind the body
            for (int side = -1; side <= 1; side += 2) {
                int n = count(rnd, amount * (double)(power - 0.3F) * 1.4 * Math.min(speed, 2.0));

                for (int i = 0; i < n; i++) {
                    double x = cx - dx * reach * 0.2 + sideX * (double)side * reach * 0.15;
                    double z = cz - dz * reach * 0.2 + sideZ * (double)side * reach * 0.15;
                    double out = 0.15 + 0.2 * (double)power;
                    mist(
                        level, x, z, surf, sideX * (double)side * out + vx * 0.25, 0.02 + 0.04 * rnd.nextDouble(), sideZ * (double)side * out + vz * 0.25,
                        (0.6F + 0.4F * rnd.nextFloat()) * scale, 20 + rnd.nextInt(16), 0.45F + 0.5F * power
                    );
                }
            }

            // skimming the surface: a tail of droplets thrown up behind it
            if (h < 1.5 + 0.25 * (double)width && speed > 0.5) {
                int n = count(rnd, amount * 3.0 * (double)power * Math.min(speed, 2.5));

                for (int i = 0; i < n; i++) {
                    double x = cx - dx * (double)width * 0.6 + rnd.nextGaussian() * 0.5 * (double)scale;
                    double z = cz - dz * (double)width * 0.6 + rnd.nextGaussian() * 0.5 * (double)scale;
                    droplet(
                        level, x, z, surf, vx * 0.35 + sideX * rnd.nextGaussian() * 0.12, 0.25 + 0.35 * rnd.nextDouble(),
                        vz * 0.35 + sideZ * rnd.nextGaussian() * 0.12
                    );
                }
            }
        } else {
            tr.wakeCarry = 0.0;
        }

        // touching the water: it churns under the body
        boolean touching = h < 0.35;
        if (touching) {
            int n = count(rnd, amount * 4.0);

            for (int i = 0; i < n; i++) {
                double ang = rnd.nextDouble() * Math.PI * 2.0;
                double out = 0.1 + 0.2 * rnd.nextDouble();
                double dist = (double)width * 0.4 * rnd.nextDouble();
                droplet(level, cx + Math.cos(ang) * dist, cz + Math.sin(ang) * dist, surf, Math.cos(ang) * out, 0.2 + 0.3 * rnd.nextDouble(), Math.sin(ang) * out);
            }

            if (rnd.nextDouble() < amount * 0.5) {
                foam(
                    level, cx + rnd.nextGaussian() * (double)width * 0.3, cz + rnd.nextGaussian() * (double)width * 0.3, surf, vx * 0.2, vz * 0.2,
                    scale, 3.0F * scale, 50 + rnd.nextInt(30), 0.8F
                );
            }

            if (!tr.touching) {
                level.playLocalSound(cx, surf, cz, SoundEvents.GENERIC_SPLASH, SoundSource.NEUTRAL, 0.6F, 0.6F + 0.2F * rnd.nextFloat(), false);
            }
        }

        tr.touching = touching;
    }

    /** A gust of one wingbeat hitting the water. */
    private static void landPulse(ClientLevel level, DragonWaterFx.Pulse p, double amount, RandomSource rnd) {
        float s = p.strength;
        float scale = p.scale;
        float reach = (float)p.reach;
        double ringAmount = Math.max(0.5, Math.min(amount, 1.5));
        // the wide ring the gust pushes out, with a second one close behind it
        ring(level, p.x, p.z, p.y, 0.6F * scale, reach * (0.55F + 0.45F * s), 40 + Math.round(16.0F * s), 0.65F + 0.35F * s);
        if (rnd.nextDouble() < ringAmount) {
            ring(level, p.x, p.z, p.y, 0.3F * scale, reach * (0.3F + 0.25F * s), 30 + rnd.nextInt(8), 0.5F + 0.4F * s);
        }

        // and rings under each wing, where the wind off the membranes hits
        double sideX = (double)Mth.cos(p.yaw);
        double sideZ = (double)Mth.sin(p.yaw);

        for (int side = -1; side <= 1; side += 2) {
            for (int k = 0; k < 2; k++) {
                double along = k == 0 ? 0.4 : 0.75;
                double wx = p.x + sideX * (double)side * (double)reach * along + rnd.nextGaussian() * (double)scale;
                double wz = p.z + sideZ * (double)side * (double)reach * along + rnd.nextGaussian() * (double)scale;
                ring(level, wx, wz, p.y, 0.4F * scale, reach * (k == 0 ? 0.25F + 0.2F * s : 0.15F + 0.15F * s), 30 + rnd.nextInt(10), (0.55F + 0.4F * s) * (k == 0 ? 1.0F : 0.8F));
            }
        }

        // spray blown outwards from under the body
        int puffs = count(rnd, amount * 22.0 * (double)s);

        for (int i = 0; i < puffs; i++) {
            double ang = rnd.nextDouble() * Math.PI * 2.0;
            double dist = (double)reach * (0.05 + 0.25 * rnd.nextDouble());
            double out = (0.25 + 0.5 * (double)s) * (0.7 + 0.6 * rnd.nextDouble());
            mist(
                level, p.x + Math.cos(ang) * dist, p.z + Math.sin(ang) * dist, p.y, Math.cos(ang) * out, 0.02 + 0.05 * rnd.nextDouble(),
                Math.sin(ang) * out, (1.1F + 0.9F * rnd.nextFloat()) * scale, 28 + rnd.nextInt(22), 0.45F + 0.5F * s
            );
        }

        if (s > 0.4F) {
            int drops = count(rnd, amount * 10.0 * (double)(s - 0.3F));

            for (int i = 0; i < drops; i++) {
                double ang = rnd.nextDouble() * Math.PI * 2.0;
                double dist = (double)reach * 0.2 * rnd.nextDouble();
                double out = 0.15 + 0.2 * rnd.nextDouble();
                droplet(
                    level, p.x + Math.cos(ang) * dist, p.z + Math.sin(ang) * dist, p.y, Math.cos(ang) * out, 0.15 + 0.25 * rnd.nextDouble(),
                    Math.sin(ang) * out
                );
            }
        }

        if (s > 0.5F) {
            int patches = count(rnd, amount * 5.0 * (double)(s - 0.4F));

            for (int i = 0; i < patches; i++) {
                double ang = rnd.nextDouble() * Math.PI * 2.0;
                double dist = (double)reach * 0.15 * rnd.nextDouble();
                double out = 0.05 + 0.08 * rnd.nextDouble();
                foam(
                    level, p.x + Math.cos(ang) * dist, p.z + Math.sin(ang) * dist, p.y, Math.cos(ang) * out, Math.sin(ang) * out,
                    (0.8F + 0.6F * rnd.nextFloat()) * scale, (2.2F + 1.5F * rnd.nextFloat()) * scale, 40 + rnd.nextInt(30), 0.5F + 0.4F * s
                );
            }
        }

        if (s > 0.35F) {
            level.playLocalSound(p.x, p.y, p.z, SoundEvents.GENERIC_SPLASH, SoundSource.NEUTRAL, 0.08F + 0.25F * s, 0.5F + 0.2F * rnd.nextFloat(), false);
        }
    }

    /**
     * The top of the water straight under a flying body, or NaN when there is none within {@code maxH} (land, ice, lava,
     * a roof in between) or the body is itself under water.
     */
    static double surfaceBelow(ClientLevel level, double x, double y, double z, double bodyH, double maxH) {
        POS.set(x, y + bodyH * 0.5, z);
        if (level.getFluidState(POS).is(FluidTags.WATER)) {
            return Double.NaN;
        }

        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        int top = Mth.floor(y + 1.0);
        int bottom = Mth.floor(y - maxH - 1.0);

        for (int by = top; by >= bottom; by--) {
            POS.set(bx, by, bz);
            BlockState state = level.getBlockState(POS);
            FluidState fluid = state.getFluidState();
            if (!fluid.isEmpty()) {
                return fluid.is(FluidTags.WATER) ? (double)((float)by + fluid.getHeight(level, POS)) : Double.NaN;
            }

            if (!state.getCollisionShape(level, POS).isEmpty()) {
                return Double.NaN;
            }
        }

        return Double.NaN;
    }

    /** The top of open water at a point near the height {@code hint}, or NaN when there is no water there (a bank, a rock). */
    static double surfaceAt(ClientLevel level, double x, double z, double hint) {
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        int y0 = Mth.floor(hint);

        for (int by = y0 + 1; by >= y0 - 2; by--) {
            POS.set(bx, by, bz);
            FluidState fluid = level.getFluidState(POS);
            if (fluid.is(FluidTags.WATER)) {
                float height = fluid.getHeight(level, POS);
                POS.set(bx, by + 1, bz);
                BlockState above = level.getBlockState(POS);
                if (!above.getFluidState().isEmpty() || !above.getCollisionShape(level, POS).isEmpty()) {
                    return Double.NaN;
                }

                return (double)((float)by + height);
            }
        }

        return Double.NaN;
    }

    private static void ring(ClientLevel level, double x, double z, double hint, float from, float to, int life, float strength) {
        double y = surfaceAt(level, x, z, hint);
        if (!Double.isNaN(y)) {
            // a hair apart in height, so overlapping rings do not flicker against each other
            Particle p = Minecraft.getInstance()
                .particleEngine
                .createParticle(ModParticles.WATER_RIPPLE.get(), x, y + 0.012 + level.random.nextDouble() * 0.02, z, 0.0, 0.0, 0.0);
            if (p instanceof WaterParticles.Ripple r) {
                r.ring(from, to, life, strength);
            }
        }
    }

    private static void foam(ClientLevel level, double x, double z, double hint, double vx, double vz, float from, float to, int life, float strength) {
        double y = surfaceAt(level, x, z, hint);
        if (!Double.isNaN(y)) {
            Particle p = Minecraft.getInstance()
                .particleEngine
                .createParticle(ModParticles.WATER_FOAM.get(), x, y + 0.008 + level.random.nextDouble() * 0.01, z, vx, 0.0, vz);
            if (p instanceof WaterParticles.Foam f) {
                f.patch(from, to, life, strength);
            }
        }
    }

    private static void mist(
        ClientLevel level, double x, double z, double hint, double vx, double vy, double vz, float size, int life, float strength
    ) {
        double y = surfaceAt(level, x, z, hint);
        if (!Double.isNaN(y)) {
            Particle p = Minecraft.getInstance()
                .particleEngine
                .createParticle(ModParticles.WATER_MIST.get(), x, y + 0.2 + (double)size * 0.3, z, vx, vy, vz);
            if (p instanceof WaterParticles.Mist m) {
                m.puff(size, life, strength);
            }
        }
    }

    private static void droplet(ClientLevel level, double x, double z, double hint, double vx, double vy, double vz) {
        double y = surfaceAt(level, x, z, hint);
        if (!Double.isNaN(y)) {
            Minecraft.getInstance().particleEngine.createParticle(ModParticles.WATER_DROPLET.get(), x, y + 0.1, z, vx, vy, vz);
        }
    }

    /** A whole number of things to spawn this tick for an expected (fractional) amount. */
    private static int count(RandomSource rnd, double expected) {
        if (expected <= 0.0) {
            return 0;
        }

        int n = (int)expected;
        return rnd.nextDouble() < expected - (double)n ? n + 1 : n;
    }

    private static boolean isFireSteelDragon(Entity e) {
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(e.getType());
        return key != null && "titans_fs".equals(key.getNamespace()) && flyingMethod(e).isPresent();
    }

    private static boolean fireSteelFlying(Entity e) {
        Optional<Method> m = flyingMethod(e);
        if (m.isPresent()) {
            try {
                return Boolean.TRUE.equals(m.get().invoke(e)) && !e.onGround();
            } catch (ReflectiveOperationException | RuntimeException ex) {
                FS_FLYING.put(e.getClass(), Optional.empty());
            }
        }

        return false;
    }

    private static Optional<Method> flyingMethod(Entity e) {
        return FS_FLYING.computeIfAbsent(e.getClass(), c -> {
            try {
                Method m = c.getMethod("isDragonFlying");
                return m.getReturnType() == boolean.class ? Optional.of(m) : Optional.empty();
            } catch (NoSuchMethodException | SecurityException ex) {
                return Optional.empty();
            }
        });
    }

    /** What the effect remembers about one dragon between ticks. */
    static final class Track {
        long lastBeat = Long.MIN_VALUE;
        double wakeCarry;
        boolean touching;
        final List<DragonWaterFx.Pulse> pending = new ArrayList<>();

        /** The dragon is no longer over water (or out of range): stop the wake, but let gusts on their way land. */
        void lose() {
            this.wakeCarry = 0.0;
            this.touching = false;
        }

        void landPulses(ClientLevel level, double amount, RandomSource rnd) {
            Iterator<DragonWaterFx.Pulse> it = this.pending.iterator();

            while (it.hasNext()) {
                DragonWaterFx.Pulse p = it.next();
                if (--p.delay <= 0) {
                    it.remove();
                    landPulse(level, p, amount, rnd);
                }
            }
        }
    }

    /** One wingbeat's gust on its way down to the water. */
    static final class Pulse {
        int delay;
        double x;
        double y;
        double z;
        float strength;
        double reach;
        float scale;
        float yaw;
    }
}
