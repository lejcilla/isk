package com.bloodwyrm.caraxes.entity;

import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.Vec3;

final class DragonWanderGoal extends Goal {
    private static final double WALK_SPEED = 1.1;
    private static final float FLIGHT_CHANCE = 0.12F;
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
        return !this.dragon.isVehicle()
            && !this.dragon.debugNoWander
            && !this.dragon.isAsleep()
            && !this.dragon.isFlying()
            && !this.dragon.isPreparingTakeoff()
            && this.dragon.onGround()
            && this.dragon.getTarget() == null;
    }

    public boolean canUse() {
        if (this.free() && this.dragon.getRandom().nextInt(reducedTickDelay(90)) == 0) {
            if (!this.dragon.isTame() && this.dragon.wantsToFly() && this.dragon.getRandom().nextFloat() < 0.12F) {
                Vec3 far = this.farLandingSpot(40, 90);
                if (far != null) {
                    this.dragon.startAiFlight(far);
                    return false;
                }
            }

            Vec3 pos = LandRandomPos.getPos(this.dragon, 28, 8);
            if (pos != null && this.dragon.goTo(pos, 1.1, true) && !this.dragon.isPreparingTakeoff()) {
                this.target = pos;
                return true;
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    public void start() {
        this.lastPos = this.dragon.position();
        this.checkTimer = 0;
        this.noProgress = 0;
        this.ticks = 0;
    }

    public boolean canContinueToUse() {
        return this.target != null && this.free() && !this.dragon.getNavigation().isDone() && this.ticks < 1200;
    }

    public void tick() {
        this.ticks++;
        if (++this.checkTimer >= 20) {
            this.checkTimer = 0;
            double moved = this.dragon.position().distanceTo(this.lastPos);
            this.lastPos = this.dragon.position();
            this.noProgress = moved < 1.0 && !this.dragon.isClimbing() ? this.noProgress + 20 : 0;
            if (this.noProgress >= 60) {
                if (this.target.distanceTo(this.dragon.position()) > 8.0 && this.dragon.canTakeOff()) {
                    this.dragon.startAiFlight(this.target);
                }

                this.dragon.getNavigation().stop();
                this.target = null;
            }
        }
    }

    public void stop() {
        this.target = null;
        this.dragon.getNavigation().stop();
    }

    @Nullable
    private Vec3 farLandingSpot(int min, int max) {
        for (int attempt = 0; attempt < 6; attempt++) {
            double angle = this.dragon.getRandom().nextDouble() * Math.PI * 2.0;
            double dist = (double)min + this.dragon.getRandom().nextDouble() * (double)(max - min);
            int x = Mth.floor(this.dragon.getX() + Math.cos(angle) * dist);
            int z = Mth.floor(this.dragon.getZ() + Math.sin(angle) * dist);
            BlockPos column = new BlockPos(x, this.dragon.getBlockY(), z);
            Level y = this.dragon.level();
            if (y instanceof ServerLevel) {
                ServerLevel server = (ServerLevel)y;
                if (server.isPositionEntityTicking(column)) {
                    int yx = this.dragon.level().getHeight(Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    BlockPos ground = new BlockPos(x, yx - 1, z);
                    if (this.dragon.level().getFluidState(ground).isEmpty() && this.dragon.level().getFluidState(ground.above()).isEmpty()) {
                        return new Vec3((double)x + 0.5, (double)yx, (double)z + 0.5);
                    }
                }
            }
        }

        return null;
    }
}
