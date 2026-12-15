package com.bloodwyrm.caraxes.entity;

import com.bloodwyrm.caraxes.DragonSizes;
import com.bloodwyrm.caraxes.client.render.FireJetFx;
import com.bloodwyrm.caraxes.config.CaraxesConfig;
import com.bloodwyrm.caraxes.extra.FireColors;
import com.bloodwyrm.caraxes.hotd.HotdDragons;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import java.util.HashSet;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraftforge.event.ForgeEventFactory;

public final class FireBreath {
    public static final int WINDUP = 12;

    private FireBreath() {
    }

    /**
     * Per-dragon character of the flame, as multipliers on the shared config values. Vhagar's is a massive, intensely
     * hot orange-gold torrent: it reaches much further, sweeps a far wider cone, burns hotter and sets whole areas
     * alight.
     */
    public record Style(double range, double width, double damage, int burnSeconds, double rays, double burnRadius,
                        double particles, float pitch, float volume, double push) {
        public static final Style DEFAULT = new Style(1.0, 1.0, 1.0, 8, 1.0, 1.0, 1.0, 1.0F, 1.0F, 1.0);
        public static final Style VHAGAR = new Style(1.8, 1.9, 1.6, 14, 3.0, 1.9, 1.9, 0.68F, 1.5F, 1.8);
        /** The Cannibal: an old, huge wild dragon; a long, wide jet of green fire with a deep roar. */
        public static final Style CANNIBAL = new Style(1.5, 1.5, 1.35, 11, 2.0, 1.5, 1.5, 0.8F, 1.3F, 1.4);
    }

    public static Style style(CaraxesEntity d) {
        if (d instanceof VhagarEntity) {
            return Style.VHAGAR;
        }

        return HotdDragons.isCannibal(d.getType()) ? Style.CANNIBAL : Style.DEFAULT;
    }

    public static boolean flaming(CaraxesEntity d) {
        return d.fireTicks > 12;
    }

    /** The way the rider looks (or the dragon, breathing on its own). See {@link #jet} for where the fire really goes. */
    public static Vec3 aim(CaraxesEntity d, float partial) {
        LivingEntity rider = d.getControllingPassenger();
        return (rider != null ? rider.getViewVector(partial) : d.getViewVector(partial)).normalize();
    }

    /**
     * Where the fire goes this tick: a narrow jet from the mouth to the first block or creature in its way (or out to
     * its full range). A rider's jet is aimed at the point under the crosshair rather than just parallel to the
     * rider's view: the mouth is far ahead of the saddle, so a parallel jet would land several blocks off.
     *
     * @param mouth where the jet starts, or null to estimate it from the body (the server has no model)
     */
    public static Jet jet(CaraxesEntity d, float partial, @Nullable Vec3 mouth) {
        Level level = d.level();
        Style st = style(d);
        double range = CaraxesConfig.fireRange() * st.range();
        Vec3 look = aim(d, partial);
        Vec3 dir = look;
        Vec3 from = mouth != null ? mouth : approxMouth(d, dir);
        LivingEntity rider = d.getControllingPassenger();
        if (rider != null) {
            // the estimated mouth swings on the neck (see approxMouth): aim from that pivot, so the jet's line runs
            // through the target whatever way the head turns; the client aims from the model's real mouth
            Vec3 target = crosshair(d, rider, partial, range);
            Vec3 pivot = mouth != null ? mouth : approxMouth(d, Vec3.ZERO);
            Vec3 to = target.subtract(pivot);
            if (to.lengthSqr() > 4.0) {
                Vec3 conv = to.normalize();
                // the neck cannot bend back on itself: a point far off the view keeps the jet along the view
                double k = Mth.clamp((conv.dot(look) - 0.15) / 0.35, 0.0, 1.0);
                dir = look.scale(1.0 - k).add(conv.scale(k)).normalize();
                if (mouth == null) {
                    from = approxMouth(d, dir);
                }
            }
        }

        Vec3 far = from.add(dir.scale(range));
        BlockHitResult wall = level.clip(new ClipContext(from, far, Block.COLLIDER, Fluid.ANY, d));
        Vec3 end = wall.getType() == Type.MISS ? far : wall.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(
            level, d, from, end, new AABB(from, end).inflate(1.5), e -> stopsJet(d, rider, e), 0.3F
        );
        if (hit != null) {
            Vec3 at = hit.getLocation();
            return new Jet(from, dir, at, at.distanceTo(from), null, null, hit.getEntity());
        }

        if (wall.getType() == Type.MISS) {
            return new Jet(from, dir, far, range, null, null, null);
        }

        Direction face = wall.getDirection();
        Vec3 n = new Vec3((double)face.getStepX(), (double)face.getStepY(), (double)face.getStepZ());
        return new Jet(from, dir, end, end.distanceTo(from), n, wall.getBlockPos(), null);
    }

    /** The point under the rider's crosshair, as far as the fire can reach. */
    private static Vec3 crosshair(CaraxesEntity d, LivingEntity rider, float partial, double range) {
        Level level = d.level();
        Vec3 eye = rider.getEyePosition(partial);
        Vec3 look = rider.getViewVector(partial);
        Vec3 end = eye.add(look.scale(range + 12.0 * DragonSizes.mouthForward(d)));
        BlockHitResult wall = level.clip(new ClipContext(eye, end, Block.COLLIDER, Fluid.ANY, rider));
        if (wall.getType() != Type.MISS) {
            end = wall.getLocation();
        }

        EntityHitResult hit = ProjectileUtil.getEntityHitResult(level, rider, eye, end, new AABB(eye, end).inflate(1.0), e -> stopsJet(d, rider, e), 0.3F);
        return hit != null ? hit.getEntity().getBoundingBox().getCenter() : end;
    }

    private static boolean stopsJet(CaraxesEntity d, @Nullable LivingEntity rider, Entity e) {
        return e instanceof LivingEntity
            && e.isAlive()
            && !e.isSpectator()
            && e != d
            && e != rider
            && !d.hasPassenger(e)
            && e.getVehicle() != d
            && (rider != null || !d.mind().spares(e));
    }

    /**
     * One tick of the jet.
     *
     * @param normal the face of the block it ends on (null in the open or on a creature)
     * @param block  the block it ends on, if any
     * @param entity the creature it ends on, if any
     */
    public record Jet(Vec3 mouth, Vec3 dir, Vec3 end, double length, @Nullable Vec3 normal, @Nullable BlockPos block, @Nullable Entity entity) {
        public boolean landed() {
            return this.block != null || this.entity != null;
        }

        /**
         * Middle of the splash: a little off the surface, carried on by what is left of the jet's push along it (the
         * fire runs on forward where it lands).
         */
        public Vec3 splashCenter(double radius) {
            if (this.normal == null) {
                return this.end.subtract(this.dir.scale(0.5));
            }

            Vec3 along = this.dir.subtract(this.normal.scale(this.dir.dot(this.normal)));
            return this.end.add(this.normal.scale(0.6)).add(along.scale(Math.min(2.0, radius * 0.3)));
        }
    }

    /** How far the fire splashes around where the jet lands. */
    public static double splashRadius(Style st, Jet j) {
        double r = (2.0 + j.length() * 0.05) * st.burnRadius();
        return j.landed() ? r : r * 0.5;
    }

    public static Vec3 approxMouth(CaraxesEntity d, Vec3 dir) {
        float yaw = d.yBodyRot * (float) (Math.PI / 180.0);
        Vec3 fwd = new Vec3((double)(-Mth.sin(yaw)), 0.0, (double)Mth.cos(yaw));
        Vec3 neckBase = d.position().add(fwd.scale(1.5 * DragonSizes.mouthForward(d))).add(0.0, 4.3 * DragonSizes.mouthUp(d), 0.0);
        return neckBase.add(fwd.scale(6.5 * DragonSizes.mouthForward(d))).add(dir.scale(7.0 * DragonSizes.mouthForward(d)));
    }

    public static void tick(CaraxesEntity d) {
        Level level = d.level();
        if (!level.isClientSide && d.isBreathingFire() && (d.getControllingPassenger() == null && d.aiFireTicks <= 0 || !d.isAlive())) {
            d.setBreathingFire(false);
        }

        if (d.isBreathingFire()) {
            d.fireTicks++;
        } else {
            d.fireTicks = 0;
        }

        if (d.fireTicks > 0) {
            if (level.isClientSide) {
                clientTick(d);
            } else {
                serverTick(d);
            }
        }
    }

    private static void serverTick(CaraxesEntity d) {
        Level level = d.level();
        RandomSource rnd = d.getRandom();
        Style st = style(d);
        if (d.fireTicks == 1) {
            level.playSound(
                null, d.getX(), d.getY() + 4.0, d.getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 3.0F * st.volume(), (0.75F + rnd.nextFloat() * 0.1F) * st.pitch()
            );
        }

        if (d.fireTicks > 12) {
            Jet j = jet(d, 1.0F, null);
            Vec3 dir = j.dir();
            Vec3 from = j.mouth();
            Vec3 mouth = from;
            if (d.fireTicks == 13) {
                level.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 4.0F * st.volume(), 0.5F * st.pitch());
            }

            if (d.fireTicks % 4 == 0) {
                level.playSound(
                    null, mouth.x, mouth.y, mouth.z, SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 3.0F * st.volume(), (0.55F + rnd.nextFloat() * 0.2F) * st.pitch()
                );
            }

            if (d.fireTicks % 9 == 0) {
                level.playSound(
                    null, mouth.x, mouth.y, mouth.z, SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 2.5F * st.volume(), (0.4F + rnd.nextFloat() * 0.15F) * st.pitch()
                );
            }

            if (j.landed() && d.fireTicks % 6 == 0) {
                // the roar of the fire where it lands
                Vec3 at = j.end();
                level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_BURN, SoundSource.HOSTILE, 1.6F * st.volume(), (0.5F + rnd.nextFloat() * 0.2F) * st.pitch());
            }

            float damage = (float)(CaraxesConfig.fireDamage() * st.damage());
            LivingEntity rider = d.getControllingPassenger();
            DamageSource src = new DamageSource(
                level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.IN_FIRE), d, (Entity)(rider != null ? rider : d)
            );
            Set<Entity> burnt = new HashSet<>();

            // the jet itself: narrow, it only burns what is right in its path
            AABB box = new AABB(from, j.end()).inflate(1.5 + st.width());
            for (Entity e : level.getEntities(d, box, ex -> burns(d, rider, ex))) {
                Vec3 c = e.getBoundingBox().getCenter();
                Vec3 to = c.subtract(from);
                double along = to.dot(dir);
                if (along < -1.0 || along > j.length() + 1.0) {
                    continue;
                }

                double perp = to.subtract(dir.scale(along)).length();
                double radius = (0.7 + Math.max(0.0, along) * 0.03) * st.width() + (double)e.getBbWidth() * 0.5;
                if (perp <= radius && level.clip(new ClipContext(from, c, Block.COLLIDER, Fluid.NONE, d)).getType() != Type.BLOCK) {
                    burn(e, src, damage, dir.scale(0.15 * st.push()), st);
                    burnt.add(e);
                }
            }

            // the splash where it lands: everything around the impact catches fire
            double splash = splashRadius(st, j);
            Vec3 center = j.splashCenter(splash);
            for (Entity e : level.getEntities(d, new AABB(center, center).inflate(splash + 2.0), ex -> !burnt.contains(ex) && burns(d, rider, ex))) {
                Vec3 c = e.getBoundingBox().getCenter();
                double dist = Math.max(0.0, c.distanceTo(center) - (double)e.getBbWidth() * 0.5);
                if (dist <= splash && level.clip(new ClipContext(center, c, Block.COLLIDER, Fluid.NONE, d)).getType() != Type.BLOCK) {
                    Vec3 out = c.subtract(center);
                    Vec3 push = out.lengthSqr() < 1.0E-4 ? dir : new Vec3(out.x, 0.0, out.z).normalize().add(0.0, 0.3, 0.0);
                    burn(e, src, damage * (float)(1.0 - 0.4 * dist / splash), push.scale(0.12 * st.push()), st);
                }
            }

            if (CaraxesConfig.fireBurnsBlocks() && (rider != null || CaraxesConfig.aiFireBurnsBlocks()) && ForgeEventFactory.getMobGriefingEvent(level, d)) {
                burnBlocks(level, rnd, st, j, center, splash);
            }
        }
    }

    private static boolean burns(CaraxesEntity d, @Nullable LivingEntity rider, Entity e) {
        // a dragon breathing on its own spares its owner and companions
        return e instanceof LivingEntity && e.isAlive() && e != rider && !d.hasPassenger(e) && (rider != null || !d.mind().spares(e));
    }

    private static void burn(Entity e, DamageSource src, float damage, Vec3 push, Style st) {
        e.setSecondsOnFire(st.burnSeconds());
        if (e.hurt(src, damage)) {
            e.setDeltaMovement(e.getDeltaMovement().add(push));
        }
    }

    /** Sets fire where the jet lands and in a patch around it (not through walls). */
    private static void burnBlocks(Level level, RandomSource rnd, Style st, Jet j, Vec3 center, double radius) {
        if (j.block() != null && j.normal() != null) {
            Direction face = Direction.getNearest(j.normal().x, j.normal().y, j.normal().z);
            ignite(level, j.block().relative(face), face);
        }

        if (!j.landed()) {
            return;
        }

        int tries = (int)Math.round(4.0 * CaraxesConfig.fireBurnAmount() * st.burnRadius());
        for (int i = 0; i < tries; i++) {
            double a = rnd.nextDouble() * Math.PI * 2.0;
            double r = radius * Math.sqrt(rnd.nextDouble());
            int x = Mth.floor(center.x + Math.cos(a) * r);
            int z = Mth.floor(center.z + Math.sin(a) * r);
            int top = Mth.floor(center.y) + 3;
            for (int y = top; y >= top - 8; y--) {
                BlockPos q = new BlockPos(x, y, z);
                if (level.isEmptyBlock(q) && !level.isEmptyBlock(q.below())) {
                    Vec3 qc = Vec3.atCenterOf(q);
                    if (level.clip(new ClipContext(center, qc, Block.COLLIDER, Fluid.NONE, null)).getType() != Type.BLOCK) {
                        ignite(level, q, Direction.UP);
                    }

                    break;
                }
            }
        }
    }

    private static void ignite(Level level, BlockPos pos, Direction face) {
        if (level.isEmptyBlock(pos) && BaseFireBlock.canBePlacedAt(level, pos, face)) {
            level.setBlock(pos, BaseFireBlock.getState(level, pos), 11);
        }
    }

    private static void clientTick(CaraxesEntity d) {
        Level level = d.level();
        RandomSource rnd = d.getRandom();
        // the same jet the server burns with, drawn from the model's real mouth to the same impact point (the head
        // in the model does not sit exactly where the server's estimate puts it)
        Jet j = jet(d, 1.0F, null);
        Vec3 seen = d.clientMouth != null && d.tickCount - d.clientMouthTick <= 3 ? d.clientMouth : null;
        if (seen != null) {
            Vec3 to = j.end().subtract(seen);
            double len = to.length();
            if (len > 1.5 && to.scale(1.0 / len).dot(j.dir()) > 0.2) {
                j = new Jet(seen, to.scale(1.0 / len), j.end(), len, j.normal(), j.block(), j.entity());
            }
        }
        Vec3 dir = j.dir();
        Vec3 mouth = j.mouth();
        d.clientFireDir = dir;
        Vec3 move = d.getDeltaMovement();
        Style st = style(d);
        double density = CaraxesConfig.fireAmount();
        if (d.fireTicks <= 12) {
            if (d.fireTicks > 6) {
                for (int i = 0; i < 3; i++) {
                    level.addAlwaysVisibleParticle(
                        ParticleTypes.SMOKE,
                        true,
                        mouth.x + rnd.nextGaussian() * 0.3,
                        mouth.y + rnd.nextGaussian() * 0.3,
                        mouth.z + rnd.nextGaussian() * 0.3,
                        move.x,
                        move.y + 0.05,
                        move.z
                    );
                }

                level.addAlwaysVisibleParticle(
                    FireColors.spark(d), true, mouth.x, mouth.y, mouth.z, move.x + dir.x * 0.1, move.y + dir.y * 0.1, move.z + dir.z * 0.1
                );
            }

            return;
        }

        double range = CaraxesConfig.fireRange() * st.range();
        double ramp = Math.min(1.0, (double)(d.fireTicks - 12) / 4.0);
        double speed = Math.max(1.6, range / 13.0);
        float scale = (float)st.width();
        ParticleOptions flame = FireColors.flame(d);

        // the jet: a tight stream of flame that flies straight to where it lands
        int count = (int)Math.round(36.0 * density * ramp * st.particles());
        for (int i = 0; i < count; i++) {
            double s = speed * (0.93 + rnd.nextDouble() * 0.14);
            double spread = (0.012 + rnd.nextDouble() * 0.018) * st.width();
            Vec3 v = dir.add(rnd.nextGaussian() * spread, rnd.nextGaussian() * spread, rnd.nextGaussian() * spread).normalize().scale(s);
            double f = rnd.nextDouble();
            double ticks = Math.max(0.0, j.length() - s * f) / s;
            FireJetFx.flame(
                flame, mouth.x + v.x * f + move.x, mouth.y + v.y * f + move.y, mouth.z + v.z * f + move.z, v.x + move.x, v.y + move.y, v.z + move.z, ticks, j.normal(), scale
            );
        }

        // a hot core of small flames right at the mouth
        for (int i = 0; i < (int)(5.0 * density); i++) {
            double s = speed * 0.25 * rnd.nextDouble();
            level.addAlwaysVisibleParticle(
                FireColors.spark(d),
                true,
                mouth.x,
                mouth.y,
                mouth.z,
                dir.x * s + move.x + rnd.nextGaussian() * 0.03,
                dir.y * s + move.y + rnd.nextGaussian() * 0.03,
                dir.z * s + move.z + rnd.nextGaussian() * 0.03
            );
        }

        // the splash, once the jet has reached it: billows rolling out from the impact, smoke and embers rising
        if ((double)(d.fireTicks - 12) * speed < j.length()) {
            return;
        }

        double splash = splashRadius(st, j);
        Vec3 c = j.splashCenter(splash);
        boolean water = j.block() != null && !level.getFluidState(j.block()).isEmpty();
        if (water) {
            for (int i = 0; i < (int)(6.0 * density * st.particles()); i++) {
                level.addAlwaysVisibleParticle(
                    ParticleTypes.CLOUD,
                    true,
                    c.x + rnd.nextGaussian() * splash * 0.4,
                    c.y + rnd.nextDouble() * 0.5,
                    c.z + rnd.nextGaussian() * splash * 0.4,
                    rnd.nextGaussian() * 0.05,
                    0.12 + rnd.nextDouble() * 0.1,
                    rnd.nextGaussian() * 0.05
                );
            }

            return;
        }

        for (int i = 0; i < (int)Math.round(4.0 * density * st.particles()); i++) {
            Vec3 v = dir.scale(speed * 0.5);
            FireJetFx.flame(flame, j.end().x - dir.x * 0.4, j.end().y - dir.y * 0.4, j.end().z - dir.z * 0.4, v.x, v.y, v.z, 0, j.normal(), scale * 1.15F);
        }

        if (!j.landed()) {
            return;
        }

        for (int i = 0; i < (int)Math.round(3.0 * density * st.particles()); i++) {
            double a = rnd.nextDouble() * Math.PI * 2.0;
            double r = splash * Math.sqrt(rnd.nextDouble());
            level.addAlwaysVisibleParticle(
                ParticleTypes.LARGE_SMOKE,
                true,
                c.x + Math.cos(a) * r,
                c.y + 0.5 + rnd.nextDouble(),
                c.z + Math.sin(a) * r,
                rnd.nextGaussian() * 0.02,
                0.1 + rnd.nextDouble() * 0.12,
                rnd.nextGaussian() * 0.02
            );
        }

        for (int i = 0; i < (int)Math.round(2.0 * density); i++) {
            level.addAlwaysVisibleParticle(
                FireColors.ember(d),
                true,
                c.x + rnd.nextGaussian() * splash * 0.3,
                c.y + 0.2,
                c.z + rnd.nextGaussian() * splash * 0.3,
                rnd.nextGaussian() * 0.15,
                0.25 + rnd.nextDouble() * 0.3,
                rnd.nextGaussian() * 0.15
            );
        }
    }
}
