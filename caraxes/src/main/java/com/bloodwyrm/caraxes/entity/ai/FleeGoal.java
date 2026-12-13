package com.bloodwyrm.caraxes.entity.ai;

import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import java.util.EnumSet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Gets away from what frightens it. A badly scared dragon takes to the air when it can; a tamed one runs to its owner
 * for safety (unless the owner is what it fears).
 */
public final class FleeGoal extends MindGoal {
    private Vec3 dest;
    private int check;

    public FleeGoal(CaraxesEntity dragon) {
        super(dragon, EnumSet.of(Flag.MOVE), Activity.FLEE);
    }

    @Override
    public boolean canUse() {
        return super.canUse() && this.mind().fleePos() != null;
    }

    @Override
    public void start() {
        this.d.stopFire();
        this.dest = null;
        this.check = 0;
        this.pick();
    }

    private void pick() {
        Vec3 from = this.mind().fleePos();
        if (from == null) {
            return;
        }
        Entity threat = this.mind().fleeFrom();
        LivingEntity owner = this.d.getOwner();
        if (owner != null && owner != threat && owner.distanceTo(this.d) < 64.0F && owner.distanceToSqr(from) > 100.0) {
            this.dest = this.shortOf(owner.position(), 6.0 + this.d.getBbWidth());
            return;
        }
        Personality p = this.personality();
        // the more frightened, the further it goes (and far enough to be worth flying)
        double dist = 26.0 + 30.0 * Math.min(1.0F, this.mind().fear() / 100.0F) * p.fearfulness();
        this.dest = this.away(from, dist);
    }

    @Override
    public void tick() {
        if (this.dest == null) {
            this.pick();
            return;
        }
        Vec3 from = this.mind().fleePos();
        if (--this.check <= 0) {
            this.check = 20;
            if (from != null && !this.d.isTravelling() && this.flat(from) < 30.0) {
                this.pick();
            }
            this.d.travelTo(this.dest, 1.6, CaraxesEntity.Urgency.URGENT);
        }
        if (from != null && this.d.getRandom().nextInt(40) == 0) {
            // glances back over its shoulder
            this.mind().lookAt(from, 15);
        }
    }

    @Override
    public void stop() {
        if (!this.d.isFlying()) {
            this.d.stopTravel();
        }
    }
}
