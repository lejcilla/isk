package com.antinatural.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Shared horse-like riding for the direwolf and the unicorn (charged jump, rider steering). */
public abstract class AbstractMount extends TamableAnimal implements PlayerRideableJumping, AbilityMount {
    private float playerJumpPendingScale;
    private boolean riderJumping;

    protected AbstractMount(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
    }

    /** Whether a player may currently steer this mount. */
    protected abstract boolean canBeControlled();

    /** Bedrock horse.jump_strength converted to a Java jump velocity. */
    protected abstract double jumpStrength();

    protected float riddenSpeedFactor() {
        return 1.0f;
    }

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        if (canBeControlled() && getFirstPassenger() instanceof Player p) return p;
        return null;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().isEmpty();
    }

    @Override
    public boolean isImmobile() {
        return super.isImmobile() || (isVehicle() && getControllingPassenger() != null);
    }

    @Override
    protected void tickRidden(Player player, Vec3 input) {
        super.tickRidden(player, input);
        setRot(player.getYRot(), player.getXRot() * 0.5f);
        yRotO = yBodyRot = yHeadRot = getYRot();
        if (isControlledByLocalInstance()) {
            if (onGround()) {
                riderJumping = false;
                if (playerJumpPendingScale > 0) executeRidersJump(playerJumpPendingScale, input);
            }
            playerJumpPendingScale = 0;
        }
    }

    private void executeRidersJump(float scale, Vec3 input) {
        double jump = jumpStrength() * scale * getBlockJumpFactor() + (hasEffect(MobEffects.JUMP) ? 0.1 * (getEffect(MobEffects.JUMP).getAmplifier() + 1) : 0);
        Vec3 dm = getDeltaMovement();
        setDeltaMovement(dm.x, jump, dm.z);
        riderJumping = true;
        hasImpulse = true;
        if (input.z > 0) {
            float s = Mth.sin(getYRot() * Mth.DEG_TO_RAD);
            float c = Mth.cos(getYRot() * Mth.DEG_TO_RAD);
            setDeltaMovement(getDeltaMovement().add(-0.4f * s * scale, 0, 0.4f * c * scale));
        }
    }

    @Override
    protected Vec3 getRiddenInput(Player player, Vec3 travel) {
        float strafe = player.xxa * 0.5f;
        float forward = player.zza;
        if (forward <= 0) forward *= 0.25f;
        return new Vec3(strafe, 0, forward);
    }

    @Override
    protected float getRiddenSpeed(Player player) {
        return (float) getAttributeValue(Attributes.MOVEMENT_SPEED) * riddenSpeedFactor();
    }

    public boolean isRiderJumping() {
        return riderJumping;
    }

    @Override
    public void onPlayerJump(int power) {
        if (power < 0) power = 0;
        playerJumpPendingScale = power >= 90 ? 1.0f : 0.4f + 0.4f * power / 90.0f;
    }

    @Override
    public boolean canJump() {
        return canBeControlled();
    }

    @Override
    public void handleStartJump(int power) {}

    @Override
    public void handleStopJump() {}

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        if (isVehicle()) return false;
        return super.causeFallDamage(distance, multiplier, source);
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction callback) {
        super.positionRider(passenger, callback);
        passenger.fallDistance = 0;
    }
}
