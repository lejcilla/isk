package com.bloodwyrm.caraxes.entity.ai;

import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/** Turns the head to whatever the mind is paying attention to: a creature, a sound, another dragon. */
public final class DragonLookGoal extends Goal {
    private final CaraxesEntity d;

    public DragonLookGoal(CaraxesEntity dragon) {
        this.d = dragon;
        this.setFlags(EnumSet.of(Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return !this.d.isAsleep() && !this.d.isRidden() && this.d.mind().focusPos() != null;
    }

    @Override
    public boolean canContinueToUse() {
        return this.canUse();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        Vec3 p = this.d.mind().focusPos();
        if (p != null) {
            // a big head turns steadily, not with a snap
            this.d.getLookControl().setLookAt(p.x, p.y, p.z, 7.0F, 30.0F);
        }
    }
}
