package com.bloodwyrm.caraxes.entity.ai;

import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import java.util.EnumSet;
import net.minecraft.world.phys.Vec3;

/**
 * Standing about, or watching something it noticed. If what it watches is behind it, it turns round with a few slow
 * steps in an arc rather than spinning in place.
 */
public final class IdleGoal extends MindGoal {
    private int turning;

    public IdleGoal(CaraxesEntity dragon) {
        super(dragon, EnumSet.of(Flag.MOVE), Activity.IDLE, Activity.WATCH);
    }

    @Override
    public void start() {
        this.turning = 0;
        if (!this.d.isFlying()) {
            this.d.stopTravel();
        } else {
            this.d.landSoon();
        }
    }

    @Override
    public void tick() {
        if (this.d.isFlying()) {
            return;
        }
        Vec3 focus = this.mind().focusPos();
        if (focus == null) {
            this.turning = 0;
            return;
        }
        float b = Math.abs(this.bearing(focus));
        if (this.turning > 0) {
            this.turning--;
            if (b > 25.0F) {
                this.turnToward(focus, 0.45);
            } else {
                this.turning = 0;
            }
        } else if (b > 80.0F && this.d.getRandom().nextInt(10) == 0) {
            this.turning = 60;
        }
    }
}
