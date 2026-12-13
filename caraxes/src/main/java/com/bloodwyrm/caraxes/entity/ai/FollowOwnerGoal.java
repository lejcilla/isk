package com.bloodwyrm.caraxes.entity.ai;

import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import java.util.EnumSet;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Follows its owner at a dragon's distance: walks after them when they walk, keeps company in the air when they fly,
 * and only takes off itself when they have got far away or out of walking reach.
 */
public final class FollowOwnerGoal extends MindGoal {
    private boolean moving;
    private int check;
    private int airTicks;

    public FollowOwnerGoal(CaraxesEntity dragon) {
        super(dragon, EnumSet.of(Flag.MOVE), Activity.FOLLOW);
    }

    @Override
    public void start() {
        this.moving = false;
        this.check = 0;
        this.airTicks = 0;
    }

    @Override
    public void stop() {
        this.d.stopTravel();
        this.moving = false;
    }

    private static boolean airborne(LivingEntity owner) {
        if (owner.isFallFlying()) {
            return true;
        }
        if (owner.getVehicle() instanceof CaraxesEntity mount && mount.isFlying()) {
            return true;
        }
        if (owner instanceof Player p && p.getAbilities().flying) {
            int ground = owner.level().getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(owner.getX()), Mth.floor(owner.getZ()));
            return owner.getY() - ground > 8.0;
        }
        return false;
    }

    @Override
    public void tick() {
        LivingEntity owner = this.d.getOwner();
        if (owner == null || !owner.isAlive() || owner.level() != this.d.level()) {
            // the owner is away: wait where it is
            if (this.moving) {
                this.d.stopTravel();
                this.moving = false;
            }
            return;
        }
        Personality p = this.personality();
        double near = 6.0 + this.d.getBbWidth() * 0.5 + (1.0F - p.sociability()) * 4.0;
        double far = near + 5.0 + p.independence() * 8.0;
        double dist = this.flat(owner.position());
        if (this.d.getRandom().nextInt(80) == 0) {
            this.mind().lookAt(owner, 40);
        }

        if (airborne(owner) && dist < 200.0) {
            // keep company in the air, a little behind and to the side
            if (++this.airTicks > 10 || this.d.isFlying()) {
                float yaw = owner.getYRot() * Mth.DEG_TO_RAD;
                double side = (this.d.getId() % 2 == 0 ? 1.0 : -1.0) * (8.0 + this.d.getBbWidth());
                Vec3 spot = owner.position().add(Mth.sin(yaw) * 10.0 + Mth.cos(yaw) * side, 0.0, -Mth.cos(yaw) * 10.0 + Mth.sin(yaw) * side);
                this.d.flyAlong(spot);
                this.moving = true;
            }
            return;
        }
        this.airTicks = 0;

        if (--this.check > 0) {
            return;
        }
        this.check = 10;
        if (dist > 128.0 && owner.onGround() && !this.d.isFlying()) {
            this.teleportNear(owner);
            return;
        }
        if (this.d.isFlying()) {
            // the owner landed: come down near them
            this.d.travelTo(this.shortOf(owner.position(), near), 1.2, CaraxesEntity.Urgency.NORMAL);
            this.moving = true;
        } else if (dist > far || this.moving && dist > near) {
            double speed = dist > 24.0 ? 1.45 : 1.1;
            CaraxesEntity.Urgency u = dist > 40.0 ? CaraxesEntity.Urgency.NORMAL : CaraxesEntity.Urgency.CASUAL;
            this.moving = this.d.travelTo(this.shortOf(owner.position(), near * 0.8), speed, u) || this.moving;
        } else if (this.moving) {
            this.d.stopTravel();
            this.moving = false;
        }
    }

    private void teleportNear(LivingEntity owner) {
        Vec3 spot = this.d.landingSpotNear(this.shortOf(owner.position(), 10.0), 12);
        if (spot.distanceToSqr(owner.position()) < 40.0 * 40.0 && this.d.level().noCollision(this.d, this.d.getBoundingBox().move(spot.subtract(this.d.position())))) {
            this.d.moveTo(spot.x, spot.y, spot.z, this.d.getYRot(), this.d.getXRot());
            this.d.stopTravel();
            this.moving = false;
        } else if (!this.d.isTravelling()) {
            this.d.travelTo(owner.position(), 1.4, CaraxesEntity.Urgency.URGENT);
        }
    }

}
