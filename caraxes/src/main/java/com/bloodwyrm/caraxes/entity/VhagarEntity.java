package com.bloodwyrm.caraxes.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Vhagar: the oldest and largest of the living dragons. Tougher and harder-hitting than the others, but heavy:
 * she walks and flies a little slower and turns wider.
 */
public class VhagarEntity extends CaraxesEntity {
    public VhagarEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.xpReward = 120;
    }

    public static Builder createVhagarAttributes() {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 700.0)
            .add(Attributes.MOVEMENT_SPEED, 0.3)
            .add(Attributes.FOLLOW_RANGE, 64.0)
            .add(Attributes.ARMOR, 16.0)
            .add(Attributes.ARMOR_TOUGHNESS, 6.0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
            .add(Attributes.ATTACK_DAMAGE, 20.0);
    }

    @Override
    protected float walkSpeedScale() {
        return 0.85F;
    }

    @Override
    protected double flightSpeedScale() {
        return 0.85;
    }

    @Override
    protected double agilityScale() {
        return 0.75;
    }

    @Override
    protected float turnRateScale() {
        return 0.7F;
    }

    /** Seat height on her back (server side; the client refines it from the animated model every frame). */
    @Override
    public double getPassengersRidingOffset() {
        return this.isFlying() ? 28.6 : 24.45;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(105.0, 0.0, 105.0).expandTowards(0.0, 90.0, 0.0).expandTowards(0.0, -50.0, 0.0);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSq) {
        double range = 384.0 * getViewScale();
        return distanceSq < range * range;
    }
}
