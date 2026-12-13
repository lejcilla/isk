package com.bloodwyrm.caraxes.entity.ai;

import com.bloodwyrm.caraxes.DragonSizes;
import com.bloodwyrm.caraxes.config.CaraxesConfig;
import com.bloodwyrm.caraxes.entity.CaraxesEntity;
import com.bloodwyrm.caraxes.entity.FireBreath;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Fights the mind's target: closes in (walking, or flying when it is far or out of reach), turns to face it, and bites.
 * Smaller creatures may be seized in the jaws, shaken and flung away. At range, or against something it cannot reach,
 * it may breathe fire, but never through its owner or companions.
 */
public final class CombatGoal extends MindGoal {
    private enum Phase { NONE, SNAP, HOLD, SHAKE, TOSS }

    private Phase phase = Phase.NONE;
    private int phaseTicks;
    private int cooldown;
    private int fireCooldown;
    private int repath;
    private int stuck;
    private double lastDist;
    private Vec3 lastTargetPos = Vec3.ZERO;
    private LivingEntity prey;

    public CombatGoal(CaraxesEntity dragon) {
        super(dragon, EnumSet.of(Flag.MOVE, Flag.LOOK), Activity.COMBAT);
    }

    @Override
    public boolean canUse() {
        return super.canUse() && this.d.getTarget() != null;
    }

    @Override
    public boolean canContinueToUse() {
        // a bite or a shake in progress is finished before it lets go
        return this.phase != Phase.NONE && this.d.isAlive() && !this.d.isRidden() || super.canContinueToUse() && this.d.getTarget() != null;
    }

    @Override
    public void start() {
        this.phase = Phase.NONE;
        this.cooldown = 10;
        this.fireCooldown = 40 + this.d.getRandom().nextInt(40);
        this.repath = 0;
        this.stuck = 0;
        this.lastDist = Double.MAX_VALUE;
        TargetReason why = this.mind().reason();
        if (why == TargetReason.RIVAL || why == TargetReason.INTRUDER && !this.d.isTame()) {
            this.d.roar();
        }
    }

    @Override
    public void stop() {
        if (this.prey != null && this.d.getHeldPrey() == this.prey) {
            this.release(false);
        }
        this.prey = null;
        this.phase = Phase.NONE;
        this.d.stopFire();
        this.d.stopTravel();
        if (this.d.getAction() != DragonAction.ROAR) {
            this.d.setAction(DragonAction.NONE, 0);
        }
    }

    @Override
    public void tick() {
        if (this.cooldown > 0) {
            this.cooldown--;
        }
        if (this.fireCooldown > 0) {
            this.fireCooldown--;
        }
        if (this.phase == Phase.HOLD || this.phase == Phase.SHAKE || this.phase == Phase.TOSS) {
            this.tickHold();
            return;
        }

        LivingEntity t = this.d.getTarget();
        if (t == null) {
            this.phase = Phase.NONE;
            return;
        }

        this.d.getLookControl().setLookAt(t, 12.0F, 50.0F);
        double dist = this.flat(t.position());
        double reach = this.d.biteReach(t);
        double dy = t.getY() - this.d.getY();
        boolean heightOk = dy > -3.5 && dy < 4.6 * DragonSizes.mouthUp(this.d) + 2.5;
        if (this.phase == Phase.SNAP) {
            this.tickSnap(t, dist, reach);
            return;
        }

        boolean inReach = dist <= reach * 0.9 && heightOk;
        if (this.d.isBreathingFire() && !this.d.isFlying()) {
            // it stands and breathes; walking on would carry its head over the flames
            this.d.stopTravel();
            this.lastDist = dist;
            return;
        }
        if (this.d.isFlying()) {
            // come down near it rather than fight from the air
            if (--this.repath <= 0) {
                this.repath = 20;
                this.d.travelTo(this.shortOf(t.position(), reach * 0.7), 1.4, CaraxesEntity.Urgency.URGENT);
            }
        } else if (!inReach) {
            if (--this.repath <= 0 || t.position().distanceToSqr(this.lastTargetPos) > 9.0) {
                this.repath = 12;
                this.lastTargetPos = t.position();
                float aggression = this.personality().aggression();
                double speed = this.mind().reason() == TargetReason.OWNER_WARNING ? 0.9 : 1.3 + 0.3 * aggression;
                this.d.travelTo(this.shortOf(t.position(), reach * 0.6), speed, CaraxesEntity.Urgency.URGENT);
            }
        } else {
            this.d.stopTravel();
            float b = this.bearing(t.position());
            if (Math.abs(b) > 22.0F) {
                // in a fight it pivots to keep its jaws towards the enemy
                float turn = Mth.clamp(b, -5.0F, 5.0F);
                this.d.setYRot(this.d.getYRot() + turn);
                this.d.yBodyRot = this.d.getYRot();
            }
            if (Math.abs(b) < 32.0F && this.cooldown <= 0 && !this.d.isBreathingFire()) {
                this.phase = Phase.SNAP;
                this.phaseTicks = 0;
                this.d.setAction(DragonAction.SNAP, 18);
            }
        }

        // can it get at it at all?
        boolean progress = inReach || dist < this.lastDist - 0.05;
        this.lastDist = dist;
        this.stuck = progress ? 0 : this.stuck + 1;
        this.considerFire(t, dist, reach, heightOk);
        if (this.stuck > 240 && !this.d.isBreathingFire()) {
            // out of its reach: it gives up on this one for now
            this.mind().setCooldown(t, 600);
            this.mind().clearCombat();
        }
    }

    private void tickSnap(LivingEntity t, double dist, double reach) {
        this.phaseTicks++;
        if (this.phaseTicks == 4) {
            this.d.playSound(SoundEvents.RAVAGER_ATTACK, 1.6F, 0.55F + this.d.getRandom().nextFloat() * 0.1F);
        }
        if (this.phaseTicks == 8) {
            boolean hit = dist <= reach * 1.1 && Math.abs(this.bearing(t.position())) < 50.0F && t.isAlive();
            if (hit) {
                this.d.playSound(SoundEvents.EVOKER_FANGS_ATTACK, 1.8F, 0.5F + this.d.getRandom().nextFloat() * 0.1F);
                if (this.canGrab(t)) {
                    this.grab(t);
                    return;
                }
                TargetReason why = this.mind().reason();
                float dmg = this.d.biteDamage() * (why == TargetReason.OWNER_WARNING ? 0.15F : 1.0F);
                if (t.hurt(this.d.damageSources().mobAttack(this.d), dmg)) {
                    float yaw = this.d.yHeadRot * Mth.DEG_TO_RAD;
                    double push = why == TargetReason.OWNER_WARNING ? 0.6 : 0.9 + 0.3 * this.d.sizeFactor();
                    if (!(t instanceof CaraxesEntity)) {
                        t.knockback(push, Mth.sin(yaw), -Mth.cos(yaw));
                    }
                }
                this.mind().onBite(t);
            }
        }
        if (this.phaseTicks >= 16) {
            this.phase = Phase.NONE;
            Personality p = this.personality();
            this.cooldown = 14 + (int)(22.0F * (1.0F - p.aggression())) + this.d.getRandom().nextInt(10);
        }
    }

    private boolean canGrab(LivingEntity t) {
        if (!CaraxesConfig.aiGrabPrey() || t instanceof Player || t instanceof CaraxesEntity || t instanceof EnderDragon || t instanceof WitherBoss
            || t.isPassenger() || t.isVehicle() || this.d.isVehicle() || this.d.isFlying()) {
            return false;
        }
        TargetReason why = this.mind().reason();
        if (why == TargetReason.OWNER_WARNING) {
            return false;
        }
        float size = this.d.sizeFactor();
        if (t.getBbWidth() > 1.5F * size || t.getBbHeight() > 2.6F * size || t.getMaxHealth() > 120.0F) {
            return false;
        }
        Personality p = this.personality();
        return this.d.getRandom().nextFloat() < 0.35F + 0.35F * p.aggression();
    }

    private void grab(LivingEntity t) {
        if (!t.startRiding(this.d, true)) {
            return;
        }
        this.prey = t;
        this.phase = Phase.HOLD;
        this.phaseTicks = 0;
        this.d.setAction(DragonAction.HOLD, 0);
        t.hurt(this.d.damageSources().mobAttack(this.d), this.d.biteDamage() * 0.5F);
        this.mind().onBite(t);
    }

    private void tickHold() {
        this.phaseTicks++;
        LivingEntity p = this.prey;
        if (p == null || p.isRemoved() || this.d.getHeldPrey() != p) {
            // it got free
            this.prey = null;
            this.phase = Phase.NONE;
            this.d.setAction(DragonAction.NONE, 0);
            this.cooldown = 20;
            return;
        }
        switch (this.phase) {
            case HOLD -> {
                if (this.phaseTicks >= 10) {
                    this.phase = Phase.SHAKE;
                    this.phaseTicks = 0;
                    this.d.setAction(DragonAction.SHAKE, 0);
                }
            }
            case SHAKE -> {
                if (this.phaseTicks % 11 == 0) {
                    this.d.playSound(SoundEvents.RAVAGER_ATTACK, 1.4F, 0.6F + this.d.getRandom().nextFloat() * 0.15F);
                    if (p.isAlive()) {
                        p.hurt(this.d.damageSources().mobAttack(this.d), this.d.biteDamage() * 0.45F);
                    }
                    if (this.d.level() instanceof ServerLevel server) {
                        server.sendParticles(ParticleTypes.DAMAGE_INDICATOR, p.getX(), p.getY(0.5), p.getZ(), 3, 0.2, 0.2, 0.2, 0.1);
                    }
                }
                if (this.phaseTicks >= 36 || !p.isAlive() && this.phaseTicks > 6) {
                    this.phase = Phase.TOSS;
                    this.phaseTicks = 0;
                    this.d.setAction(DragonAction.TOSS, 18);
                }
            }
            case TOSS -> {
                if (this.phaseTicks == 6) {
                    this.release(true);
                }
                if (this.phaseTicks >= 16) {
                    this.phase = Phase.NONE;
                    this.d.setAction(DragonAction.NONE, 0);
                    this.cooldown = 30;
                }
            }
            default -> {
            }
        }
    }

    /** Lets go of the prey; with {@code fling} it is thrown aside with a toss of the head. */
    private void release(boolean fling) {
        LivingEntity p = this.prey;
        if (p == null) {
            return;
        }
        Vec3 mouth = this.d.headPoint();
        p.stopRiding();
        p.teleportTo(mouth.x, Math.max(mouth.y - p.getBbHeight() * 0.5, this.d.getY() + 0.5), mouth.z);
        if (fling) {
            float yaw = (this.d.yHeadRot + (this.d.getRandom().nextBoolean() ? 65.0F : -65.0F)) * Mth.DEG_TO_RAD;
            double force = 0.9 + 0.3 * this.d.sizeFactor();
            p.setDeltaMovement(-Mth.sin(yaw) * force, 0.55, Mth.cos(yaw) * force);
            p.hurtMarked = true;
            if (p.isAlive()) {
                p.hurt(this.d.damageSources().mobAttack(this.d), this.d.biteDamage() * 0.8F);
            }
            this.d.playSound(SoundEvents.ENDER_DRAGON_FLAP, 1.5F, 0.7F);
        }
        this.prey = null;
    }

    private void considerFire(LivingEntity t, double dist, double reach, boolean heightOk) {
        if (this.d.isBreathingFire()) {
            return;
        }
        if (!CaraxesConfig.aiFire() || this.fireCooldown > 0 || this.phase != Phase.NONE || this.d.isFlying()) {
            return;
        }
        TargetReason why = this.mind().reason();
        Personality p = this.personality();
        if (why == TargetReason.OWNER_WARNING) {
            return;
        }
        if (t instanceof Player && (why == TargetReason.INTRUDER || this.mind().anger() < 55.0F || p.aggression() < 0.45F)) {
            // only a furious, aggressive dragon burns people
            return;
        }
        double range = CaraxesConfig.fireRange() * FireBreath.style(this.d).range() * 0.75;
        if (dist > range + reach * 0.5) {
            return;
        }
        boolean flyer = t instanceof FlyingMob || !t.onGround() && !t.isInWater() && t.getY() - this.d.getY() > 6.0;
        boolean unreachable = !heightOk || flyer || this.stuck > 60 || t.isInWater() && !this.d.isInWater();
        boolean big = this.mind().danger(t) > 0.55F;
        int pack = this.enemiesNear(t);
        float rnd = this.d.getRandom().nextFloat();
        boolean want;
        if (unreachable) {
            want = true;
        } else if (dist > reach + 3.0) {
            want = rnd < 0.15F + 0.5F * p.aggression() + (big ? 0.25F : 0.0F) + (pack >= 3 ? 0.3F : 0.0F);
        } else {
            want = (big || pack >= 3) && rnd < 0.25F + 0.3F * p.aggression();
        }
        if (!want || !this.d.fireCanReach(t) || !this.lineIsClear(t)) {
            this.fireCooldown = 20;
            return;
        }
        this.d.getLookControl().setLookAt(t, 30.0F, 60.0F);
        this.d.breatheFire(30 + (int)(25.0F * p.aggression()), t);
        this.fireCooldown = 110 + this.d.getRandom().nextInt(90) - (int)(40.0F * p.aggression());
    }

    private int enemiesNear(LivingEntity t) {
        List<Mob> list = this.d.level().getEntitiesOfClass(Mob.class, t.getBoundingBox().inflate(7.0),
            m -> m.isAlive() && (m instanceof Enemy || m.getTarget() == this.d) && !this.mind().spares(m));
        return list.size();
    }

    /** Nothing of its own between its jaws and the target. */
    private boolean lineIsClear(LivingEntity t) {
        Vec3 from = this.d.headPoint();
        Vec3 to = t.getBoundingBox().getCenter();
        AABB box = new AABB(from, to).inflate(4.0);
        Vec3 dir = to.subtract(from);
        double len = dir.length();
        if (len < 1.0E-3) {
            return true;
        }
        dir = dir.scale(1.0 / len);
        for (Entity e : this.d.level().getEntities(this.d, box, e -> e instanceof LivingEntity && e != t && !this.d.hasPassenger(e))) {
            if (!this.mind().spares(e)) {
                continue;
            }
            Vec3 c = e.getBoundingBox().getCenter().subtract(from);
            double along = c.dot(dir);
            if (along > -2.0 && along < len + 10.0 && c.subtract(dir.scale(along)).length() < 3.0 + along * 0.25 + e.getBbWidth()) {
                return false;
            }
        }
        return true;
    }
}
