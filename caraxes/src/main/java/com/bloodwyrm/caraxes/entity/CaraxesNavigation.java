package com.bloodwyrm.caraxes.entity;

import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.phys.Vec3;

final class CaraxesNavigation extends GroundPathNavigation {
    private final CaraxesEntity dragon;

    CaraxesNavigation(CaraxesEntity dragon, Level level) {
        super(dragon, level);
        this.dragon = dragon;
        this.setCanFloat(true);
    }

    protected PathFinder createPathFinder(int maxVisitedNodes) {
        return super.createPathFinder(maxVisitedNodes * 3);
    }

    @Nullable
    protected Path createPath(Set<BlockPos> targets, int regionOffset, boolean offsetUpward, int accuracy, float followRange) {
        this.dragon.planningPath = true;

        Path var6;
        try {
            var6 = super.createPath(targets, regionOffset, offsetUpward, accuracy, followRange);
        } finally {
            this.dragon.planningPath = false;
        }

        return var6;
    }

    /**
     * Counts a waypoint as passed once it is within reach of the body, not only when its centre is right over it, so a
     * dragon several blocks wide does not keep turning back for nodes under its own belly.
     */
    @Override
    protected void followThePath() {
        if (this.path != null && !this.path.isDone() && this.path.getNextNodeIndex() < this.path.getNodeCount() - 1) {
            Vec3 next = this.path.getNextEntityPos(this.mob);
            double accept = Math.max(this.mob.getBbWidth() * 0.5, 1.5) + 0.75;
            double dx = next.x - this.mob.getX();
            double dz = next.z - this.mob.getZ();
            if (dx * dx + dz * dz < accept * accept && Math.abs(next.y - this.mob.getY()) < 1.5) {
                this.path.advance();
            }
        }

        super.followThePath();
    }
}
