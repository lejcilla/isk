package com.bloodwyrm.caraxes.entity;

import com.bloodwyrm.caraxes.DragonSizes;
import com.bloodwyrm.caraxes.config.CaraxesConfig;
import com.bloodwyrm.caraxes.extra.FireColors;
import com.bloodwyrm.caraxes.hotd.HotdDragons;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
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

    public static Vec3 aim(CaraxesEntity d, float partial) {
        LivingEntity rider = d.getControllingPassenger();
        return (rider != null ? rider.getViewVector(partial) : d.getViewVector(partial)).normalize();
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
            Vec3 dir = aim(d, 1.0F);
            Vec3 mouth = approxMouth(d, dir);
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

            double range = CaraxesConfig.fireRange() * st.range();
            BlockHitResult wall = level.clip(new ClipContext(mouth, mouth.add(dir.scale(range)), Block.COLLIDER, Fluid.ANY, d));
            double reach = wall.getType() == Type.MISS ? range : wall.getLocation().distanceTo(mouth) + 1.5;
            float damage = (float)(CaraxesConfig.fireDamage() * st.damage());
            LivingEntity rider = d.getControllingPassenger();
            AABB box = new AABB(mouth, mouth.add(dir.scale(reach))).inflate(2.0 + reach * 0.2 * st.width());
            DamageSource src = new DamageSource(
                level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.IN_FIRE), d, (Entity)(rider != null ? rider : d)
            );

            // a dragon breathing on its own spares its owner and companions
            for (Entity e : level.getEntities(
                d, box, ex -> ex instanceof LivingEntity && ex.isAlive() && ex != rider && !d.hasPassenger(ex) && (rider != null || !d.mind().spares(ex))
            )) {
                Vec3 c = e.getBoundingBox().getCenter();
                Vec3 to = c.subtract(mouth);
                double along = to.dot(dir);
                if (!(along < -1.0) && !(along > reach)) {
                    double perp = to.subtract(dir.scale(along)).length();
                    double radius = (1.2 + Math.max(0.0, along) * 0.2) * st.width() + (double)e.getBbWidth() * 0.5;
                    if (!(perp > radius) && level.clip(new ClipContext(mouth, c, Block.COLLIDER, Fluid.NONE, d)).getType() != Type.BLOCK) {
                        e.setSecondsOnFire(st.burnSeconds());
                        if (e.hurt(src, damage)) {
                            e.setDeltaMovement(e.getDeltaMovement().add(dir.scale(0.15 * st.push())));
                        }
                    }
                }
            }

            if (CaraxesConfig.fireBurnsBlocks() && (rider != null || CaraxesConfig.aiFireBurnsBlocks()) && ForgeEventFactory.getMobGriefingEvent(level, d)) {
                double amount = CaraxesConfig.fireBurnAmount();
                int rays = (int)Math.round(14.0 * amount * st.rays());

                for (int i = 0; i < rays; i++) {
                    double spread = Math.min(0.26, 0.13 * st.width());
                    Vec3 ray = dir.add(rnd.nextGaussian() * spread, rnd.nextGaussian() * spread, rnd.nextGaussian() * spread).normalize();
                    BlockHitResult hit = level.clip(new ClipContext(mouth, mouth.add(ray.scale(range + 4.0)), Block.COLLIDER, Fluid.ANY, d));
                    if (hit.getType() == Type.BLOCK) {
                        ignite(level, hit.getBlockPos().relative(hit.getDirection()), hit.getDirection());
                        double dist = hit.getLocation().distanceTo(mouth);
                        int radius = 1 + (int)(dist * 0.08 * st.burnRadius());
                        BlockPos center = hit.getBlockPos();

                        for (int j = 0; j < (int)Math.round(4.0 * st.burnRadius()); j++) {
                            BlockPos p = center.offset(rnd.nextInt(radius * 2 + 1) - radius, 0, rnd.nextInt(radius * 2 + 1) - radius);

                            for (int dy = 2; dy >= -2; dy--) {
                                BlockPos q = p.above(dy);
                                if (level.isEmptyBlock(q) && !level.isEmptyBlock(q.below())) {
                                    ignite(level, q, Direction.UP);
                                    break;
                                }
                            }
                        }
                    }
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
        Vec3 dir = aim(d, 1.0F);
        Vec3 mouth = d.clientMouth != null && d.tickCount - d.clientMouthTick <= 3 ? d.clientMouth : approxMouth(d, dir);
        Vec3 move = d.getDeltaMovement();
        Style st = style(d);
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
                    FireColors.spark(d),
                    true,
                    mouth.x,
                    mouth.y,
                    mouth.z,
                    move.x + dir.x * 0.1,
                    move.y + dir.y * 0.1,
                    move.z + dir.z * 0.1
                );
            }
        } else {
            double density = CaraxesConfig.fireAmount();
            double range = CaraxesConfig.fireRange() * st.range();
            double ramp = Math.min(1.0, (double)(d.fireTicks - 12) / 4.0);
            int count = (int)Math.round(60.0 * density * ramp * st.particles());
            double speed = range / 16.0;

            for (int i = 0; i < count; i++) {
                double s = speed * (0.75 + rnd.nextDouble() * 0.5);
                double spread = (0.07 + rnd.nextDouble() * 0.06) * st.width();
                double vx = dir.x * s + rnd.nextGaussian() * spread * s;
                double vy = dir.y * s + rnd.nextGaussian() * spread * s;
                double vz = dir.z * s + rnd.nextGaussian() * spread * s;
                double f = rnd.nextDouble();
                double px = mouth.x + vx * f + move.x;
                double py = mouth.y + vy * f + move.y;
                double pz = mouth.z + vz * f + move.z;
                level.addAlwaysVisibleParticle(FireColors.flame(d), true, px, py, pz, vx + move.x, vy + move.y, vz + move.z);
            }

            for (int i = 0; i < (int)(8.0 * density); i++) {
                double s = speed * 0.35 * rnd.nextDouble();
                level.addAlwaysVisibleParticle(
                    FireColors.spark(d),
                    true,
                    mouth.x,
                    mouth.y,
                    mouth.z,
                    dir.x * s + move.x + rnd.nextGaussian() * 0.05,
                    dir.y * s + move.y + rnd.nextGaussian() * 0.05,
                    dir.z * s + move.z + rnd.nextGaussian() * 0.05
                );
            }

            for (int i = 0; i < (int)(6.0 * density * st.particles()); i++) {
                double t = rnd.nextDouble() * range * 0.8;
                double px = mouth.x + dir.x * t + rnd.nextGaussian() * (0.5 + t * 0.12 * st.width());
                double py = mouth.y + dir.y * t + rnd.nextGaussian() * (0.5 + t * 0.12 * st.width());
                double pz = mouth.z + dir.z * t + rnd.nextGaussian() * (0.5 + t * 0.12 * st.width());
                level.addAlwaysVisibleParticle(
                    rnd.nextInt(3) == 0 ? FireColors.ember(d) : ParticleTypes.LARGE_SMOKE,
                    true,
                    px,
                    py,
                    pz,
                    dir.x * 0.2,
                    0.08 + dir.y * 0.2,
                    dir.z * 0.2
                );
            }
        }
    }
}
