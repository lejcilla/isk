package com.bloodwyrm.caraxes.entity;

import com.bloodwyrm.caraxes.entity.ai.Activity;
import com.bloodwyrm.caraxes.entity.ai.Personality;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;

/**
 * Roams when the mind chose to: walks to a spot nearby, further for a dragon with wanderlust, closer to home for a
 * homebody or a tamed one. Only wild dragons with a taste for exploring sometimes fly off somewhere far.
 */
final class DragonWanderGoal extends Goal {
    private static final double WALK_SPEED = 1.0;
    private final CaraxesEntity dragon;
    private Vec3 target;
    private Vec3 lastPos;
    private int checkTimer;
    private int noProgress;
    private int ticks;

    DragonWanderGoal(CaraxesEntity dragon) {
        this.dragon = dragon;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    private boolean free() {
        return !this.dragon.isRidden()
            && !this.dragon.debugNoWander
            && !this.dragon.isAsleep()
            && this.dragon.getTarget() == null
            && this.dragon.mind().activity() == Activity.WANDER;
    }

    public boolean canUse() {
        if (!this.free() || this.dragon.isFlying() || this.dragon.isPreparingTakeoff() || !this.dragon.onGround()
            || this.dragon.getRandom().nextInt(reducedTickDelay(15)) != 0) {
            return false;
        }

        Personality p = this.dragon.mind().personality();
        if (!this.dragon.isTame() && this.dragon.wantsToFly() && !this.dragon.landedRecently() && p.wanderlust() > 0.5F
            && this.dragon.getRandom().nextFloat() < 0.18F * p.wanderlust()) {
            // an explorer sets off for somewhere far away
            Vec3 far = this.farLandingSpot(40, 90);
            if (far != null) {
                this.dragon.startAiFlight(far);
                if (this.dragon.isPreparingTakeoff()) {
                    this.target = far;
                    return true;
                }
            }
        }

        Vec3 pos = this.pickSpot(p);
        if (pos != null && this.dragon.travelTo(pos, WALK_SPEED, CaraxesEntity.Urgency.CASUAL)) {
            this.target = pos;
            return true;
        }

        this.dragon.mind().finish(Activity.WANDER);
        return false;
    }

    @Nullable
    private Vec3 pickSpot(Personality p) {
        int range = 14 + (int)(30.0F * p.wanderlust());
        Vec3 home = Vec3.atBottomCenterOf(this.dragon.mind().home());
        double leash = this.dragon.isTame() ? 32.0 + 32.0 * p.wanderlust() : 40.0 + 120.0 * p.wanderlust();
        if (this.dragon.position().distanceTo(home) > leash) {
            // strayed far enough: heads back towards familiar ground
            return DefaultRandomPos.getPosTowards(this.dragon, range, 7, home, Math.PI / 2.0);
        }

        return LandRandomPos.getPos(this.dragon, range, 8);
    }

    public void start() {
        this.lastPos = this.dragon.position();
        this.checkTimer = 0;
        this.noProgress = 0;
        this.ticks = 0;
    }

    public boolean canContinueToUse() {
        return this.target != null && this.free() && this.dragon.isTravelling() && this.ticks < 1600;
    }

    public void tick() {
        this.ticks++;
        if (this.dragon.isFlying() || this.dragon.isPreparingTakeoff()) {
            return;
        }

        if (++this.checkTimer >= 20) {
            this.checkTimer = 0;
            double moved = this.dragon.position().distanceTo(this.lastPos);
            this.lastPos = this.dragon.position();
            this.noProgress = moved < 1.0 && !this.dragon.isClimbing() ? this.noProgress + 20 : 0;
            if (this.noProgress >= 80) {
                // cannot get there: gives up on that spot rather than taking off for it
                this.dragon.stopTravel();
                this.target = null;
            }
        }
    }

    public void stop() {
        this.target = null;
        if (!this.dragon.isFlying()) {
            this.dragon.stopTravel();
        }

        if (this.dragon.mind().activity() == Activity.WANDER && !this.dragon.isFlying()) {
            this.dragon.mind().finish(Activity.WANDER);
        }
    }

    @Nullable
    private Vec3 farLandingSpot(int min, int max) {
        for (int attempt = 0; attempt < 6; attempt++) {
            double angle = this.dragon.getRandom().nextDouble() * Math.PI * 2.0;
            double dist = (double)min + this.dragon.getRandom().nextDouble() * (double)(max - min);
            int x = Mth.floor(this.dragon.getX() + Math.cos(angle) * dist);
            int z = Mth.floor(this.dragon.getZ() + Math.sin(angle) * dist);
            if (this.dragon.level() instanceof ServerLevel server && server.isPositionEntityTicking(new BlockPos(x, this.dragon.getBlockY(), z))) {
                Vec3 spot = this.dragon.findLandingSpot(new Vec3(x + 0.5, this.dragon.getY(), z + 0.5), 12);
                if (spot != null) {
                    return spot;
                }
            }
        }

        return null;
    }
}
