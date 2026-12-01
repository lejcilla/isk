package com.bloodwyrm.caraxes.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;

/**
 * Walks like a heavy animal instead of a vanilla mob: he turns gradually (no snapping round on the spot), slows
 * down while the turn is sharp and walks on once he faces the way he wants to go. He never hops; walls up to
 * four blocks are climbed by CaraxesEntity#scramble, which this just keeps pushing into.
 */
final class CaraxesMoveControl extends MoveControl {
   /** Degrees per tick he can turn while walking and when standing (turning on the spot is quicker). */
   private static final float TURN_WALKING = 6.0F;
   private static final float TURN_STANDING = 10.0F;

   CaraxesMoveControl(CaraxesEntity dragon) {
      super(dragon);
   }

   @Override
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

      float targetYaw = (float)(Mth.atan2(dz, dx) * 180.0F / (float)Math.PI) - 90.0F;
      float diff = Math.abs(Mth.wrapDegrees(targetYaw - this.mob.getYRot()));
      float turn = diff > 60.0F ? TURN_STANDING : TURN_WALKING;
      this.mob.setYRot(this.rotlerp(this.mob.getYRot(), targetYaw, turn));
      // facing away: turn first; slightly off: keep walking while turning
      float align = Mth.clamp(1.0F - (diff - 25.0F) / 65.0F, 0.0F, 1.0F);
      float speed = (float)(this.speedModifier * this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED));
      this.mob.setSpeed(speed * align);
   }
}
