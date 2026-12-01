package com.bloodwyrm.caraxes.client.render;

import com.bloodwyrm.caraxes.client.anim.CaraxesAnimator;
import com.bloodwyrm.caraxes.client.anim.LocomotionRig;
import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Runs LocomotionRig for one rendered frame: real terrain under each foot, entity motion and yaw. */
public final class GroundFooting {
   private static final int SCAN_DEPTH = 9;

   private GroundFooting() {
   }

   public static void apply(CaraxesEntity entity, BedrockModel model, float partialTick) {
      if (entity.clientAnimationState instanceof CaraxesAnimator.State state) {
         LocomotionRig.Frame f = new LocomotionRig.Frame();
         f.x = Mth.lerp((double)partialTick, entity.xo, entity.getX());
         f.y = Mth.lerp((double)partialTick, entity.yo, entity.getY());
         f.z = Mth.lerp((double)partialTick, entity.zo, entity.getZ());
         f.yaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
         f.vx = (entity.getX() - entity.xo) * 20.0;
         f.vz = (entity.getZ() - entity.zo) * 20.0;
         f.yawRate = Mth.wrapDegrees(entity.yBodyRot - entity.yBodyRotO) * 20.0F;
         f.inWater = entity.isInWater();
         Level level = entity.level();
         MutableBlockPos pos = new MutableBlockPos();
         LocomotionRig.Terrain terrain = (x, y, z) -> surface(level, x, y, z, pos);
         double now = ((double)entity.tickCount + (double)partialTick) / 20.0;
         LocomotionRig.apply(model, state, f, terrain, now);
      }
   }

   /**
    * Top of the first solid surface under (x, z), searching down from y. Anything solid at the start is skipped
    * (we are under a ceiling or inside the ledge), so a foot over a step finds the step's top. Plants without
    * collision (grass, flowers) are ignored. NaN if nothing is found within reach.
    */
   static double surface(Level level, double x, double y, double z, MutableBlockPos pos) {
      int bx = Mth.floor(x);
      int bz = Mth.floor(z);
      int top = Mth.floor(y);
      boolean open = false;

      for (int by = top; by >= top - SCAN_DEPTH; by--) {
         pos.set(bx, by, bz);
         VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
         if (shape.isEmpty()) {
            open = true;
         } else if (open) {
            double h = (double)by + shape.max(Axis.Y);
            return h <= y ? h : Double.NaN;
         }
      }

      return Double.NaN;
   }
}
