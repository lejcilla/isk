package com.bloodwyrm.caraxes.client.render;

import com.bloodwyrm.caraxes.client.anim.CaraxesAnimator;
import com.bloodwyrm.caraxes.client.anim.LocomotionRig;
import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class GroundFooting {
    private static final int SCAN_DEPTH = 11;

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

    static double surface(Level level, double x, double y, double z, MutableBlockPos pos) {
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        int top = Mth.floor(y);
        int open = 0;

        for (int by = top; by >= top - 11; by--) {
            pos.set(bx, by, bz);
            BlockState state = level.getBlockState(pos);
            VoxelShape shape = state.is(BlockTags.LEAVES) ? Shapes.empty() : state.getCollisionShape(level, pos);
            if (shape.isEmpty()) {
                open++;
            } else {
                if (open >= 2 || open >= 1 && by == top - 1) {
                    return (double)by + shape.max(Axis.Y);
                }

                open = 0;
            }
        }

        return Double.NaN;
    }
}
