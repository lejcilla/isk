package com.antinatural.entity;

import com.antinatural.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;

/** One puff of dragon fire. The breath is a stream of these (Bedrock: dat:dragon_fire_breath). */
public class DragonFireBreath extends Projectile {
    private static final double SPEED = 1.25;
    private float damage = 4f;
    private int life;

    public DragonFireBreath(EntityType<? extends DragonFireBreath> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public DragonFireBreath(Level level, LivingEntity owner, Vec3 dir, float damage) {
        this(ModEntities.DRAGON_FIRE_BREATH.get(), level);
        setOwner(owner);
        this.damage = damage;
        setDeltaMovement(dir.normalize().scale(SPEED));
    }

    @Override
    protected void defineSynchedData() {}

    @Override
    public void tick() {
        super.tick();
        Vec3 motion = getDeltaMovement();
        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS && !ForgeEventFactory.onProjectileImpact(this, hit)) {
            onHit(hit);
            if (isRemoved()) return;
        }
        setPos(getX() + motion.x, getY() + motion.y, getZ() + motion.z);
        if (level().isClientSide) {
            for (int i = 0; i < 4; i++) {
                double f = random.nextDouble();
                level().addParticle(ParticleTypes.FLAME, getX() - motion.x * f + random.nextGaussian() * 0.15,
                        getY() - motion.y * f + random.nextGaussian() * 0.15, getZ() - motion.z * f + random.nextGaussian() * 0.15,
                        motion.x * 0.2, motion.y * 0.2, motion.z * 0.2);
            }
            if (random.nextInt(3) == 0) level().addParticle(ParticleTypes.LARGE_SMOKE, getX(), getY(), getZ(), 0, 0.02, 0);
        }
        if (isInWaterOrBubble()) {
            playSound(SoundEvents.FIRE_EXTINGUISH, 0.5f, 1.5f);
            discard();
            return;
        }
        if (++life > 24) discard();
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        Entity owner = getOwner();
        if (target instanceof DragonFireBreath) return false;
        if (owner != null && (target == owner || target.isPassengerOfSameVehicle(owner) || owner.hasPassenger(target))) return false;
        return super.canHitEntity(target);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (level().isClientSide) return;
        Entity target = result.getEntity();
        Entity owner = getOwner();
        target.hurt(damageSources().mobProjectile(this, owner instanceof LivingEntity l ? l : null), damage);
        target.setSecondsOnFire(5);
        discard();
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (level().isClientSide) return;
        Entity owner = getOwner();
        if (owner == null || ForgeEventFactory.getMobGriefingEvent(level(), owner)) {
            BlockPos pos = result.getBlockPos().relative(result.getDirection());
            if (level().isEmptyBlock(pos) && BaseFireBlock.canBePlacedAt(level(), pos, result.getDirection()) && random.nextInt(3) == 0) {
                level().setBlockAndUpdate(pos, BaseFireBlock.getState(level(), pos));
            }
        }
        discard();
    }

    @Override
    public boolean isOnFire() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }
}
