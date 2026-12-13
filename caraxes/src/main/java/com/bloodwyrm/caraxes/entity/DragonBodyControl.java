package com.bloodwyrm.caraxes.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.control.BodyRotationControl;

/**
 * The vanilla body control swings a standing mob's body round to wherever its head looks within half a second, which on
 * a dragon looks like spinning on the spot. Here the head does the looking; the body only shuffles round slowly when the
 * head has been held far to one side for a while, and keeps its heading in step so walking off does not snap it back.
 */
final class DragonBodyControl extends BodyRotationControl {
    private static final float SHUFFLE = 1.1F;
    private final CaraxesEntity dragon;
    private int sideTicks;

    DragonBodyControl(CaraxesEntity dragon) {
        super(dragon);
        this.dragon = dragon;
    }

    @Override
    public void clientTick() {
        CaraxesEntity d = this.dragon;
        if (d.isVehicle() && d.getControllingPassenger() != null || d.isFlying()) {
            super.clientTick();
            return;
        }

        double dx = d.getX() - d.xo;
        double dz = d.getZ() - d.zo;
        int maxHead = d.getMaxHeadYRot();
        if (dx * dx + dz * dz > 2.5E-7) {
            this.sideTicks = 0;
            d.yBodyRot = d.getYRot();
            d.yHeadRot = Mth.rotateIfNecessary(d.yHeadRot, d.yBodyRot, (float)maxHead);
            return;
        }

        if (d.isAsleep()) {
            return;
        }

        float off = Mth.wrapDegrees(d.yHeadRot - d.yBodyRot);
        if (Math.abs(off) > maxHead * 0.7F) {
            this.sideTicks++;
        } else if (Math.abs(off) < 8.0F) {
            this.sideTicks = 0;
        }

        if (this.sideTicks > 25) {
            d.yBodyRot += Mth.clamp(off, -SHUFFLE, SHUFFLE);
        }

        d.yHeadRot = Mth.rotateIfNecessary(d.yHeadRot, d.yBodyRot, (float)maxHead);
        if (!d.level().isClientSide) {
            // standing: its heading is where its body points
            d.setYRot(d.yBodyRot);
        }
    }
}
