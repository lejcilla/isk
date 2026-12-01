package com.bloodwyrm.caraxes.entity;

import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;

/**
 * Ground navigation for a very large animal. Paths are planned knowing he can scramble up walls of up to four
 * blocks (CaraxesEntity#scramble) and drop down six, with a bigger search budget than vanilla gives mobs, so he
 * finds his way over broken ground instead of walking into the first wall.
 */
final class CaraxesNavigation extends GroundPathNavigation {
   private final CaraxesEntity dragon;

   CaraxesNavigation(CaraxesEntity dragon, Level level) {
      super(dragon, level);
      this.dragon = dragon;
      this.setCanFloat(true);
   }

   @Override
   protected PathFinder createPathFinder(int maxVisitedNodes) {
      return super.createPathFinder(maxVisitedNodes * 3);
   }

   @Nullable
   @Override
   protected Path createPath(Set<BlockPos> targets, int regionOffset, boolean offsetUpward, int accuracy, float followRange) {
      this.dragon.planningPath = true;

      try {
         return super.createPath(targets, regionOffset, offsetUpward, accuracy, followRange);
      } finally {
         this.dragon.planningPath = false;
      }
   }
}
