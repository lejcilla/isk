package com.bloodwyrm.caraxes.entity.ai;

import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Goes to have a closer look at something new: a creature, a noise. A cautious dragon stops further off. */
public final class InvestigateGoal extends MindGoal {
    private int ticks;
    private int check;
    private int linger;
    private boolean arrived;

    public InvestigateGoal(CaraxesEntity dragon) {
        super(dragon, EnumSet.of(Flag.MOVE), Activity.INVESTIGATE);
    }

    @Override
    public void start() {
        this.ticks = 0;
        this.check = 0;
        this.arrived = false;
        this.linger = 60 + this.d.getRandom().nextInt(100);
    }

    @Override
    public void stop() {
        this.d.stopTravel();
    }

    @Override
    public void tick() {
        Vec3 at = this.mind().investigatePos();
        LivingEntity who = this.mind().investigateTarget();
        if (at == null || ++this.ticks > 700) {
            this.mind().finish(Activity.INVESTIGATE);
            return;
        }
        Personality p = this.personality();
        double stopAt = this.d.getBbWidth() * 0.5 + 4.0 + p.caution() * 8.0 + (who != null ? who.getBbWidth() * 0.5 : 0.0);
        double dist = this.flat(at);
        if (!this.arrived) {
            if (dist > stopAt) {
                if (--this.check <= 0) {
                    this.check = 20;
                    this.d.travelTo(this.shortOf(at, stopAt * 0.8), 0.8, CaraxesEntity.Urgency.CASUAL);
                }
                return;
            }
            this.arrived = true;
            this.d.stopTravel();
            this.d.sniff();
        }
        if (who != null) {
            this.mind().lookAt(who, 20);
        } else {
            this.mind().lookAt(at, 20);
        }
        this.turnToward(at, 0.5);
        if (this.linger % 50 == 0) {
            this.d.sniff();
        }
        if (--this.linger <= 0) {
            this.mind().finish(Activity.INVESTIGATE);
        }
    }
}
