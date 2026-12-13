package com.bloodwyrm.caraxes.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;

/**
 * Walks like a big animal: it turns while it keeps walking, so a change of direction is an arc, not a spin on the spot.
 * When the point it wants lies inside its turning circle it slows down so the circle tightens, instead of orbiting it.
 */
final class CaraxesMoveControl extends MoveControl {
    /** Degrees per tick while walking; sharper turns are allowed a little more. */
    private static final float TURN = 3.2F;
    private static final float TURN_SHARP = 4.2F;
    /** Steady walking speed in blocks per tick for a given setSpeed value on ordinary ground. */
    private static final double SPEED_TO_BLOCKS = 2.2;

    private final CaraxesEntity dragon;

    CaraxesMoveControl(CaraxesEntity dragon) {
        super(dragon);
        this.dragon = dragon;
    }

    public void tick() {
        if (this.operation != MoveControl.Operation.MOVE_TO) {
            super.tick();
            return;
        }

        this.operation = MoveControl.Operation.WAIT;
        double dx = this.wantedX - this.mob.getX();
        double dz = this.wantedZ - this.mob.getZ();
        double distSq = dx * dx + dz * dz;
        if (distSq < 0.04) {
            this.mob.setZza(0.0F);
            this.mob.setSpeed(0.0F);
            return;
        }

        double dist = Math.sqrt(distSq);
        float targetYaw = (float)(Mth.atan2(dz, dx) * 180.0 / (float) Math.PI) - 90.0F;
        float diff = Math.abs(Mth.wrapDegrees(targetYaw - this.mob.getYRot()));
        float turn = (diff > 75.0F ? TURN_SHARP : TURN) * this.dragon.turnRateScale();
        float full = (float)(this.speedModifier * this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED) * 0.22);
        // slows into a sharp turn, but keeps walking through it
        float frac = diff <= 20.0F ? 1.0F : Math.max(0.42F, 1.0F - (diff - 20.0F) / 150.0F);
        if (diff > 6.0F) {
            // the circle through the target that touches its heading has radius d / (2 sin a); if its own turning
            // circle is wider than that it would walk round and round the spot, so it tightens it by slowing down
            double omega = Math.toRadians(turn);
            double needed = dist / (2.0 * Math.max(0.05, Math.sin(Math.toRadians(diff))));
            double radius = full * frac * SPEED_TO_BLOCKS / omega;
            if (radius > needed) {
                frac = (float)Math.max(0.12, needed * omega / (full * SPEED_TO_BLOCKS) * 0.9);
            }
        }

        this.mob.setYRot(this.rotlerp(this.mob.getYRot(), targetYaw, turn));
        this.mob.setSpeed(full * frac);
        // Mob.setSpeed also sets the forward input to the same small number, and ground acceleration is speed times
        // input, so a dragon's walk ended up proportional to speed squared (a crawl). Full input: the speed alone sets
        // the pace, about SPEED_TO_BLOCKS times the speed in blocks per tick.
        this.mob.setZza(1.0F);
    }
}
