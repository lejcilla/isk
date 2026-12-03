package com.bloodwyrm.caraxes.entity;

import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;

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
}
