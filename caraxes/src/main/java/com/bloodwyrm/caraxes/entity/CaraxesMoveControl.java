package com.bloodwyrm.caraxes.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;

final class CaraxesMoveControl extends MoveControl {
    private static final float TURN_WALKING = 6.0F;
    private static final float TURN_STANDING = 10.0F;

    CaraxesMoveControl(CaraxesEntity dragon) {
        super(dragon);
    }

    public void tick() {
        if (this.operation != MoveControl.Operation.MOVE_TO) {
            super.tick();
        } else {
            this.operation = MoveControl.Operation.WAIT;
            double dx = this.wantedX - this.mob.getX();
            double dz = this.wantedZ - this.mob.getZ();
            double distSq = dx * dx + dz * dz;
            if (distSq < 0.04) {
                this.mob.setZza(0.0F);
                this.mob.setSpeed(0.0F);
            } else {
                float targetYaw = (float)(Mth.atan2(dz, dx) * 180.0 / (float) Math.PI) - 90.0F;
                float diff = Math.abs(Mth.wrapDegrees(targetYaw - this.mob.getYRot()));
                float turn = diff > 60.0F ? 10.0F : 6.0F;
                this.mob.setYRot(this.rotlerp(this.mob.getYRot(), targetYaw, turn));
                float align = Mth.clamp(1.0F - (diff - 25.0F) / 65.0F, 0.0F, 1.0F);
                float speed = (float)(this.speedModifier * this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED) * 0.22);
                this.mob.setSpeed(speed * align);
            }
        }
    }
}
