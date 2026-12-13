package com.bloodwyrm.caraxes.entity.ai;

import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import com.bloodwyrm.caraxes.entity.ai.DragonMind.Encounter;
import java.util.EnumSet;
import net.minecraft.world.phys.Vec3;

/**
 * Meeting another dragon it does not know well, the way the mind decided: watch it from a distance, go up and sniff it,
 * roar to make it back off, challenge it, or get out of its way.
 */
public final class EncounterGoal extends MindGoal {
    private int ticks;
    private int check;
    private boolean done;
    private boolean met;
    private int metAt;
    private Encounter mode;
    private Vec3 dest;

    public EncounterGoal(CaraxesEntity dragon) {
        super(dragon, EnumSet.of(Flag.MOVE), Activity.ENCOUNTER);
    }

    @Override
    public boolean canUse() {
        return super.canUse() && this.mind().encounterDragon() != null && this.mind().encounter() != null;
    }

    @Override
    public void start() {
        this.ticks = 0;
        this.check = 0;
        this.done = false;
        this.met = false;
        this.mode = this.mind().encounter();
        this.dest = null;
    }

    @Override
    public void stop() {
        this.d.stopTravel();
    }

    @Override
    public void tick() {
        CaraxesEntity o = this.mind().encounterDragon();
        Encounter e = this.mind().encounter();
        if (o == null || e == null || !o.isAlive() || this.done) {
            this.mind().finish(Activity.ENCOUNTER);
            return;
        }
        if (e != this.mode) {
            // it changed its mind (or was answered): start the new kind of meeting afresh
            this.mode = e;
            this.met = false;
            this.dest = null;
            this.check = 0;
        }
        this.ticks++;
        double gap = this.gap(o);
        Personality p = this.personality();
        if (e != Encounter.AVOID) {
            this.mind().lookAt(o, 20);
        }
        switch (e) {
            case OBSERVE -> {
                this.d.stopTravel();
                if (this.ticks > 80 && this.ticks % 20 == 0) {
                    DragonMind om = o.mind();
                    boolean hostile = o.getTarget() == this.d || om.encounterDragon() == this.d && (om.encounter() == Encounter.INTIMIDATE || om.encounter() == Encounter.CHALLENGE);
                    if (hostile) {
                        this.mind().escalate(p.courage() > 0.5F ? Encounter.INTIMIDATE : Encounter.AVOID);
                    } else if (this.d.getRandom().nextFloat() < 0.08F * (p.curiosity() + p.friendliness())) {
                        this.mind().escalate(Encounter.APPROACH);
                    } else if (this.ticks > 200) {
                        this.mind().encounterResult(o, Encounter.OBSERVE);
                        this.done = true;
                    }
                }
            }
            case APPROACH -> {
                if (!this.met) {
                    if (gap > 7.0) {
                        this.walkTo(o.position(), 6.0 + (this.d.getBbWidth() + o.getBbWidth()) * 0.5, 0.85);
                    } else {
                        this.d.stopTravel();
                        this.met = true;
                        this.metAt = this.ticks;
                        this.d.sniff();
                        o.mind().onApproached(this.d);
                    }
                } else if (this.ticks - this.metAt > 80 + this.d.getRandom().nextInt(4) * 20) {
                    this.mind().encounterResult(o, Encounter.APPROACH);
                    this.done = true;
                }
                if (this.ticks > 500) {
                    this.done = true;
                }
            }
            case INTIMIDATE, CHALLENGE -> {
                double stand = e == Encounter.CHALLENGE ? 12.0 : 10.0;
                if (!this.met) {
                    if (gap > stand + 3.0) {
                        this.walkTo(o.position(), stand + (this.d.getBbWidth() + o.getBbWidth()) * 0.5, 1.0);
                    } else {
                        this.d.stopTravel();
                        this.met = true;
                        this.metAt = this.ticks;
                        this.d.roar();
                        if (e == Encounter.INTIMIDATE) {
                            o.mind().onIntimidated(this.d);
                        }
                    }
                } else if (e == Encounter.CHALLENGE && this.ticks - this.metAt > 30) {
                    this.mind().escalate(Encounter.CHALLENGE);
                    this.done = true;
                } else if (this.ticks - this.metAt > 70) {
                    DragonMind om = o.mind();
                    boolean gaveWay = om.isFleeing() || om.encounterDragon() == this.d && om.encounter() == Encounter.AVOID;
                    boolean standing = om.encounterDragon() == this.d && (om.encounter() == Encounter.INTIMIDATE || om.encounter() == Encounter.CHALLENGE);
                    if (gaveWay) {
                        this.mind().intimidated(o, true);
                        this.done = true;
                    } else if (standing && p.aggression() > 0.55F && !this.d.isTame() && this.mind().anger() > 20.0F) {
                        this.mind().escalate(Encounter.CHALLENGE);
                        this.done = true;
                    } else if (standing) {
                        // neither gives way; this one turns aside first
                        this.mind().intimidated(o, false);
                        this.mind().escalate(Encounter.AVOID);
                    } else {
                        this.mind().intimidated(o, true);
                        this.done = true;
                    }
                }
                if (this.ticks > 600) {
                    this.done = true;
                }
            }
            case AVOID -> {
                if (gap > 30.0 || this.ticks > 600) {
                    this.done = true;
                } else if (--this.check <= 0) {
                    this.check = 30;
                    if (this.dest == null || this.flat(this.dest) < 4.0 || !this.d.isTravelling()) {
                        this.dest = this.away(o.position(), 26.0);
                    }
                    this.d.travelTo(this.dest, 1.1 + 0.3 * p.fearfulness(), CaraxesEntity.Urgency.CASUAL);
                }
            }
        }
    }

    private void walkTo(Vec3 target, double keep, double speed) {
        if (--this.check <= 0) {
            this.check = 15;
            this.d.travelTo(this.shortOf(target, keep), speed, CaraxesEntity.Urgency.CASUAL);
        }
    }
}
