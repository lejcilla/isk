package com.bloodwyrm.caraxes.entity.ai;

import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Seeks out a dragon it is fond of and stays near it; or, for a solitary one, gets away from a crowd. */
public final class SocialGoal extends MindGoal {
    private int check;
    private int ticks;
    private Vec3 dest;

    public SocialGoal(CaraxesEntity dragon) {
        super(dragon, EnumSet.of(Flag.MOVE), Activity.SOCIALIZE, Activity.SOLITUDE);
    }

    @Override
    public void start() {
        this.check = 0;
        this.ticks = 0;
        this.dest = null;
    }

    @Override
    public void stop() {
        this.d.stopTravel();
    }

    @Override
    public void tick() {
        this.ticks++;
        if (this.mind().activity() == Activity.SOCIALIZE) {
            this.socialize();
        } else {
            this.solitude();
        }
    }

    private void socialize() {
        CaraxesEntity c = this.mind().companion();
        if (c == null || !c.isAlive()) {
            this.mind().finish(Activity.SOCIALIZE);
            return;
        }
        if (--this.check > 0) {
            return;
        }
        this.check = 20;
        double gap = this.gap(c);
        if (gap > 12.0) {
            this.d.travelTo(this.shortOf(c.position(), 6.0 + (this.d.getBbWidth() + c.getBbWidth()) * 0.5), 1.0, CaraxesEntity.Urgency.CASUAL);
        } else {
            this.d.stopTravel();
            if (this.d.getRandom().nextInt(4) == 0) {
                this.mind().lookAt(c, 40);
            }
            this.mind().addFamiliarity(c, 0.004F);
        }
    }

    private void solitude() {
        if (--this.check > 0) {
            return;
        }
        this.check = 20;
        // the middle of whatever crowds it
        double x = 0.0;
        double z = 0.0;
        int n = 0;
        for (CaraxesEntity c : this.mind().dragonsNear()) {
            if (this.gap(c) < 24.0) {
                x += c.getX();
                z += c.getZ();
                n++;
            }
        }
        LivingEntity avoid = this.mind().avoidTarget();
        if (avoid != null && avoid.isAlive() && this.gap(avoid) < 24.0) {
            x += avoid.getX() * 2.0;
            z += avoid.getZ() * 2.0;
            n += 2;
        }
        if (n == 0 || this.ticks > 900) {
            if (!this.d.isTravelling()) {
                this.mind().finish(Activity.SOLITUDE);
            }
            return;
        }
        Vec3 crowd = new Vec3(x / n, this.d.getY(), z / n);
        if (this.dest == null || !this.d.isTravelling()) {
            this.dest = this.away(crowd, 28.0);
            this.d.travelTo(this.dest, 1.0, CaraxesEntity.Urgency.CASUAL);
        }
    }
}
