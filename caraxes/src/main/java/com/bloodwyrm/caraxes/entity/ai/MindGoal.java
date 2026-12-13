package com.bloodwyrm.caraxes.entity.ai;

import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import java.util.EnumSet;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/** A goal that carries out one or more of the activities the {@link DragonMind} chose. */
abstract class MindGoal extends Goal {
    protected final CaraxesEntity d;
    private final Activity[] activities;

    MindGoal(CaraxesEntity dragon, EnumSet<Flag> flags, Activity... activities) {
        this.d = dragon;
        this.activities = activities;
        this.setFlags(flags);
    }

    protected boolean active() {
        Activity a = this.d.mind().activity();
        for (Activity x : this.activities) {
            if (a == x) {
                return true;
            }
        }
        return false;
    }

    protected boolean free() {
        return this.d.isAlive() && !this.d.isRidden() && !this.d.isAsleep() && !this.d.debugNoWander;
    }

    @Override
    public boolean canUse() {
        return this.active() && this.free();
    }

    @Override
    public boolean canContinueToUse() {
        return this.active() && this.free();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    protected DragonMind mind() {
        return this.d.mind();
    }

    protected Personality personality() {
        return this.d.mind().personality();
    }

    /** Horizontal distance between the two bodies' edges. */
    protected double gap(Entity e) {
        return Math.max(0.0, this.flat(e.position()) - (this.d.getBbWidth() + e.getBbWidth()) * 0.5);
    }

    protected double flat(Vec3 p) {
        double dx = p.x - this.d.getX();
        double dz = p.z - this.d.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** A point {@code keep} blocks short of {@code target}, on the dragon's side of it. */
    protected Vec3 shortOf(Vec3 target, double keep) {
        Vec3 to = new Vec3(this.d.getX() - target.x, 0.0, this.d.getZ() - target.z);
        double len = to.length();
        if (len < 1.0E-3) {
            return target;
        }
        return target.add(to.scale(Math.min(keep, len) / len));
    }

    /** A point {@code dist} blocks from the dragon, straight away from {@code from}. */
    protected Vec3 away(Vec3 from, double dist) {
        Vec3 to = new Vec3(this.d.getX() - from.x, 0.0, this.d.getZ() - from.z);
        if (to.lengthSqr() < 1.0E-3) {
            float a = this.d.getRandom().nextFloat() * Mth.TWO_PI;
            to = new Vec3(Mth.cos(a), 0.0, Mth.sin(a));
        }
        to = to.normalize();
        // a little to one side, so it does not always bolt in a dead straight line
        double side = (this.d.getRandom().nextDouble() - 0.5) * 0.6;
        Vec3 dir = new Vec3(to.x - to.z * side, 0.0, to.z + to.x * side).normalize();
        Vec3 p = this.d.position().add(dir.scale(dist));
        int y = this.d.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(p.x), Mth.floor(p.z));
        return new Vec3(p.x, y, p.z);
    }

    /** Yaw difference (degrees) between where it faces and {@code p}. */
    protected float bearing(Vec3 p) {
        float yaw = (float)(Mth.atan2(p.z - this.d.getZ(), p.x - this.d.getX()) * (180.0 / Math.PI)) - 90.0F;
        return Mth.wrapDegrees(yaw - this.d.getYRot());
    }

    /**
     * Faces something behind or beside it the way an animal does: a few slow steps round in an arc, never a spin on the
     * spot.
     */
    protected void turnToward(Vec3 p, double speed) {
        float b = this.bearing(p);
        if (Math.abs(b) < 25.0F) {
            return;
        }
        float yaw = this.d.getYRot() + Mth.clamp(b, -70.0F, 70.0F);
        double r = 3.0 + this.d.getBbWidth() * 0.5;
        double x = this.d.getX() - Mth.sin(yaw * Mth.DEG_TO_RAD) * r;
        double z = this.d.getZ() + Mth.cos(yaw * Mth.DEG_TO_RAD) * r;
        this.d.getMoveControl().setWantedPosition(x, this.d.getY(), z, speed);
    }
}
