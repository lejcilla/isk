package com.bloodwyrm.caraxes.entity.ai;

import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import java.util.EnumSet;
import net.minecraft.world.phys.Vec3;

/** Stays where it was told to; if a fight or a scare moved it, it walks back afterwards. It never wanders off. */
public final class StayGoal extends MindGoal {
    private int check;
    private boolean returning;

    public StayGoal(CaraxesEntity dragon) {
        super(dragon, EnumSet.of(Flag.MOVE), Activity.STAY);
    }

    @Override
    public void start() {
        this.check = 0;
        this.returning = false;
    }

    @Override
    public void stop() {
        this.d.stopTravel();
    }

    @Override
    public void tick() {
        Vec3 spot = this.mind().stayPos();
        if (spot == null || --this.check > 0) {
            return;
        }
        this.check = 20;
        double dist = this.flat(spot);
        if (this.d.isFlying() || dist > 4.0 + this.d.getBbWidth() * 0.5) {
            this.returning = this.d.travelTo(spot, 0.9, CaraxesEntity.Urgency.CASUAL);
        } else if (this.returning) {
            this.d.stopTravel();
            this.returning = false;
        }
    }
}
