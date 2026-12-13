package com.bloodwyrm.caraxes.entity.ai;

import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.phys.Vec3;

/**
 * Rests: first goes somewhere it feels safe (home, near a companion, dry ground), then lies still; at night, or when it
 * is worn out, it falls asleep. Getting up after a long rest it stretches its wings.
 */
public final class RestGoal extends MindGoal {
    private Vec3 spot;
    private int check;
    private int rested;
    private int ticks;

    public RestGoal(CaraxesEntity dragon) {
        super(dragon, EnumSet.of(Flag.MOVE, Flag.JUMP), Activity.REST);
    }

    @Override
    protected boolean free() {
        // unlike the others, this one keeps going while it sleeps
        return this.d.isAlive() && !this.d.isRidden() && !this.d.debugNoWander;
    }

    @Override
    public boolean canUse() {
        return super.canUse() && !this.d.isAsleep();
    }

    @Override
    public void start() {
        this.spot = this.chooseSpot();
        this.check = 0;
        this.rested = 0;
        this.ticks = 0;
    }

    private Vec3 chooseSpot() {
        Personality p = this.personality();
        CaraxesEntity friend = this.mind().favourite();
        if (friend != null && p.sociability() > 0.5F && this.gap(friend) > 10.0 && this.gap(friend) < 40.0) {
            return this.shortOf(friend.position(), 6.0 + (this.d.getBbWidth() + friend.getBbWidth()) * 0.5);
        }
        BlockPos home = this.mind().home();
        double toHome = this.flat(Vec3.atBottomCenterOf(home));
        if (p.wanderlust() < 0.5F && toHome > 10.0 && toHome < 48.0) {
            // homebodies go back to their usual place to rest
            return this.d.landingSpotNear(Vec3.atBottomCenterOf(home), 8);
        }
        BlockPos below = this.d.blockPosition().below();
        boolean poor = this.d.isInWater() || this.d.level().getBlockState(below).is(BlockTags.LEAVES) || this.d.isFlying();
        return poor ? this.d.landingSpotNear(this.d.position(), 14) : null;
    }

    @Override
    public void stop() {
        if (this.d.isAsleep()) {
            this.d.wakeUp(300);
        } else if (this.rested > 300) {
            this.d.stretch();
        }
        this.d.stopTravel();
    }

    @Override
    public void tick() {
        this.ticks++;
        if (this.spot != null) {
            if (this.flat(this.spot) > 4.0 + this.d.getBbWidth() * 0.5 && this.ticks < 600) {
                if (--this.check <= 0) {
                    this.check = 20;
                    this.d.travelTo(this.spot, 0.8, CaraxesEntity.Urgency.CASUAL);
                }
                return;
            }
            this.spot = null;
            this.d.stopTravel();
        }
        if (this.d.isFlying() || !this.d.onGround()) {
            return;
        }
        this.rested++;
        if (!this.d.isAsleep() && this.rested > 100 && this.rested % 20 == 0 && this.mind().canRest()) {
            Personality p = this.personality();
            boolean sleepy = this.d.isSleepyTime() || this.d.isExhausted() || p.laziness() > 0.6F && this.d.getRandom().nextFloat() < 0.05F;
            if (sleepy && this.d.playerNear(10.0, 6.0) == null) {
                this.d.fallAsleep();
            }
        }
    }
}
