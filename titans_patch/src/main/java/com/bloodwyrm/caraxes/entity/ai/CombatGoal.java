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
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class CombatGoal extends MindGoal {
   private CombatGoal.Phase phase = CombatGoal.Phase.NONE;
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
      return this.phase != CombatGoal.Phase.NONE && this.d.isAlive() && !this.d.isRidden() || super.canContinueToUse() && this.d.getTarget() != null;
   }

   @Override
   public void start() {
      this.phase = CombatGoal.Phase.NONE;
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
      this.phase = CombatGoal.Phase.NONE;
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

      if (this.phase != CombatGoal.Phase.HOLD && this.phase != CombatGoal.Phase.SHAKE && this.phase != CombatGoal.Phase.TOSS) {
         LivingEntity t = this.d.getTarget();
         if (t == null) {
            this.phase = CombatGoal.Phase.NONE;
         } else {
            this.d.getLookControl().setLookAt(t, 12.0F, 50.0F);
            double dist = this.flat(t.position());
            double reach = this.d.biteReach(t);
            double dy = t.getY() - this.d.getY();
            boolean heightOk = dy > -3.5 && dy < 4.6 * DragonSizes.mouthUp(this.d) + 2.5;
            // something on the ground is run down on foot (and burnt), not chased through the air
            boolean airTarget = t instanceof FlyingMob || t.isFallFlying() || !t.onGround() && !t.isInWater() && !t.isPassenger() && t.getY() - this.d.getY() > 6.0;
            double rvx = t.getX() - t.xo;
            double rvz = t.getZ() - t.zo;
            // the target is running away: keep running after it, biting on the move
            boolean runningOff = !this.d.isFlying() && !airTarget && this.mind().reason() != TargetReason.OWNER_WARNING
               && rvx * (t.getX() - this.d.getX()) + rvz * (t.getZ() - this.d.getZ()) > 0.0 && rvx * rvx + rvz * rvz > 0.004;
            if (this.phase == CombatGoal.Phase.SNAP) {
               if (runningOff) {
                  this.runAfter(t, this.onTrack(t, rvx, rvz, reach), reach, true);
               }
               this.tickSnap(t, dist, reach);
            } else {
               boolean inReach = dist <= reach * 0.9 && heightOk;
               // stands still to burn something close; keeps running after it while burning it from afar
               if (this.d.isBreathingFire() && !this.d.isFlying() && dist <= reach * 1.5) {
                  this.d.stopTravel();
                  this.lastDist = dist;
               } else {
                  if (this.d.isFlying()) {
                     if (--this.repath <= 0) {
                        this.repath = airTarget ? 20 : 8;
                        // a target on the ground: come down next to it and fight on foot
                        this.d.travelTo(this.shortOf(t.position(), reach * 0.7), 1.4, airTarget ? CaraxesEntity.Urgency.URGENT : CaraxesEntity.Urgency.CHASE);
                     }
                  } else if (!inReach || runningOff) {
                     boolean far = dist > reach * 1.3 || runningOff;
                     if (this.mind().reason() != TargetReason.OWNER_WARNING) {
                        this.d.chaseTicks = 20;
                     }
                     if (--this.repath <= 0 || t.position().distanceToSqr(this.lastTargetPos) > 4.0) {
                        this.repath = 6;
                        this.lastTargetPos = t.position();
                        float aggression = this.personality().aggression();
                        // runs after it: a fast walk when it is far, slowing down to strike
                        double speed = this.mind().reason() == TargetReason.OWNER_WARNING
                           ? 0.9
                           : (far ? 2.8 + 0.5 * (double)aggression : 1.7 + 0.3 * (double)aggression);
                        // aims where a runner is going, so it keeps running instead of stopping short
                        Vec3 aim = runningOff ? this.onTrack(t, rvx, rvz, reach) : t.position();
                        this.d.travelTo(runningOff ? aim : this.shortOf(aim, reach * 0.6), speed, airTarget ? CaraxesEntity.Urgency.URGENT : CaraxesEntity.Urgency.CHASE);
                     }
                     if (inReach && Math.abs(this.bearing(t.position())) < 32.0F && this.cooldown <= 0 && !this.d.isBreathingFire()) {
                        this.phase = CombatGoal.Phase.SNAP;
                        this.phaseTicks = 0;
                        this.d.setAction(DragonAction.SNAP, 18);
                     }
                  } else {
                     this.d.stopTravel();
                     float b = this.bearing(t.position());
                     if (Math.abs(b) > 22.0F) {
                        float turn = Mth.clamp(b, -10.0F, 10.0F);
                        this.d.setYRot(this.d.getYRot() + turn);
                        this.d.yBodyRot = this.d.getYRot();
                     }

                     if (Math.abs(b) < 32.0F && this.cooldown <= 0 && !this.d.isBreathingFire()) {
                        this.phase = CombatGoal.Phase.SNAP;
                        this.phaseTicks = 0;
                        this.d.setAction(DragonAction.SNAP, 18);
                     }
                  }

                  boolean progress = inReach || dist < this.lastDist - 0.05;
                  this.lastDist = dist;
                  this.stuck = progress ? 0 : this.stuck + 1;
                  this.considerFire(t, dist, reach, heightOk);
                  if (this.stuck > 240 && !this.d.isBreathingFire()) {
                     this.mind().setCooldown(t, 600);
                     this.mind().clearCombat();
                  }
               }
            }
         }
      } else {
         this.tickHold();
      }
   }

   /** A spot on the runner's track, just behind it, that puts it in front of the jaws. */
   private Vec3 onTrack(LivingEntity t, double vx, double vz, double reach) {
      double v = Math.sqrt(vx * vx + vz * vz);
      if (v < 1.0E-4) {
         return t.position();
      }
      double back = reach * 0.6 - v * 12.0;
      return t.position().add(-vx / v * back, 0.0, -vz / v * back);
   }

   private void runAfter(LivingEntity t, Vec3 aim, double reach, boolean far) {
      this.d.chaseTicks = 20;
      if (--this.repath <= 0 || t.position().distanceToSqr(this.lastTargetPos) > 4.0) {
         this.repath = 6;
         this.lastTargetPos = t.position();
         float aggression = this.personality().aggression();
         this.d.travelTo(aim, far ? 2.8 + 0.5 * (double)aggression : 1.7 + 0.3 * (double)aggression, CaraxesEntity.Urgency.CHASE);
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
               float yaw = this.d.yHeadRot * (float) (Math.PI / 180.0);
               double push = why == TargetReason.OWNER_WARNING ? 0.6 : 0.9 + 0.3 * (double)this.d.sizeFactor();
               if (!(t instanceof CaraxesEntity)) {
                  t.knockback(push, (double)Mth.sin(yaw), (double)(-Mth.cos(yaw)));
               }
            }

            this.mind().onBite(t);
         }
      }

      if (this.phaseTicks >= 16) {
         this.phase = CombatGoal.Phase.NONE;
         Personality p = this.personality();
         this.cooldown = 14 + (int)(22.0F * (1.0F - p.aggression())) + this.d.getRandom().nextInt(10);
      }
   }

   private boolean canGrab(LivingEntity t) {
      if (CaraxesConfig.aiGrabPrey()
         && !(t instanceof Player)
         && !(t instanceof CaraxesEntity)
         && !(t instanceof EnderDragon)
         && !(t instanceof WitherBoss)
         && !t.isPassenger()
         && !t.isVehicle()
         && !this.d.isVehicle()
         && !this.d.isFlying()) {
         TargetReason why = this.mind().reason();
         if (why == TargetReason.OWNER_WARNING) {
            return false;
         } else {
            float size = this.d.sizeFactor();
            if (!(t.getBbWidth() > 1.5F * size) && !(t.getBbHeight() > 2.6F * size) && !(t.getMaxHealth() > 120.0F)) {
               Personality p = this.personality();
               return this.d.getRandom().nextFloat() < 0.35F + 0.35F * p.aggression();
            } else {
               return false;
            }
         }
      } else {
         return false;
      }
   }

   private void grab(LivingEntity t) {
      if (t.startRiding(this.d, true)) {
         this.prey = t;
         this.phase = CombatGoal.Phase.HOLD;
         this.phaseTicks = 0;
         this.d.setAction(DragonAction.HOLD, 0);
         t.hurt(this.d.damageSources().mobAttack(this.d), this.d.biteDamage() * 0.5F);
         this.mind().onBite(t);
      }
   }

   private void tickHold() {
      this.phaseTicks++;
      LivingEntity p = this.prey;
      if (p != null && !p.isRemoved() && this.d.getHeldPrey() == p) {
         switch (this.phase) {
            case HOLD:
               if (this.phaseTicks >= 10) {
                  this.phase = CombatGoal.Phase.SHAKE;
                  this.phaseTicks = 0;
                  this.d.setAction(DragonAction.SHAKE, 0);
               }
               break;
            case SHAKE:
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
                  this.phase = CombatGoal.Phase.TOSS;
                  this.phaseTicks = 0;
                  this.d.setAction(DragonAction.TOSS, 18);
               }
               break;
            case TOSS:
               if (this.phaseTicks == 6) {
                  this.release(true);
               }

               if (this.phaseTicks >= 16) {
                  this.phase = CombatGoal.Phase.NONE;
                  this.d.setAction(DragonAction.NONE, 0);
                  this.cooldown = 30;
               }
         }
      } else {
         this.prey = null;
         this.phase = CombatGoal.Phase.NONE;
         this.d.setAction(DragonAction.NONE, 0);
         this.cooldown = 20;
      }
   }

   private void release(boolean fling) {
      LivingEntity p = this.prey;
      if (p != null) {
         Vec3 mouth = this.d.headPoint();
         p.stopRiding();
         p.teleportTo(mouth.x, Math.max(mouth.y - (double)p.getBbHeight() * 0.5, this.d.getY() + 0.5), mouth.z);
         if (fling) {
            float yaw = (this.d.yHeadRot + (this.d.getRandom().nextBoolean() ? 65.0F : -65.0F)) * (float) (Math.PI / 180.0);
            double force = 0.9 + 0.3 * (double)this.d.sizeFactor();
            p.setDeltaMovement((double)(-Mth.sin(yaw)) * force, 0.55, (double)Mth.cos(yaw) * force);
            p.hurtMarked = true;
            if (p.isAlive()) {
               p.hurt(this.d.damageSources().mobAttack(this.d), this.d.biteDamage() * 0.8F);
            }

            this.d.playSound(SoundEvents.ENDER_DRAGON_FLAP, 1.5F, 0.7F);
         }

         this.prey = null;
      }
   }

   private void considerFire(LivingEntity t, double dist, double reach, boolean heightOk) {
      if (!this.d.isBreathingFire()) {
         if (CaraxesConfig.aiFire() && this.fireCooldown <= 0 && this.phase == CombatGoal.Phase.NONE && !this.d.isFlying()) {
            TargetReason why = this.mind().reason();
            Personality p = this.personality();
            if (why != TargetReason.OWNER_WARNING) {
               double range = CaraxesConfig.fireRange() * FireBreath.style(this.d).range() * 0.75;
               if (!(dist > range + reach * 0.5)) {
                  boolean flyer = t instanceof FlyingMob || !t.onGround() && !t.isInWater() && t.getY() - this.d.getY() > 6.0;
                  boolean unreachable = !heightOk || flyer || this.stuck > 40 || t.isInWater() && !this.d.isInWater();
                  boolean big = this.mind().danger(t) > 0.55F;
                  int pack = this.enemiesNear(t);
                  // running away from the dragon
                  double vx = t.getX() - t.xo;
                  double vz = t.getZ() - t.zo;
                  double ax = t.getX() - this.d.getX();
                  double az = t.getZ() - this.d.getZ();
                  boolean fleeing = vx * ax + vz * az > 0.0 && vx * vx + vz * vz > 0.004;
                  float rnd = this.d.getRandom().nextFloat();
                  boolean want;
                  if (unreachable) {
                     want = true;
                  } else if (dist > reach + 2.0) {
                     want = rnd < 0.5F + 0.35F * p.aggression() + (fleeing ? 0.3F : 0.0F) + (big ? 0.25F : 0.0F) + (pack >= 3 ? 0.3F : 0.0F);
                  } else {
                     want = (big || pack >= 3) && rnd < 0.25F + 0.3F * p.aggression();
                  }

                  if (want && this.d.fireCanReach(t) && this.lineIsClear(t)) {
                     this.d.getLookControl().setLookAt(t, 30.0F, 60.0F);
                     int burst = 30 + (int)(25.0F * p.aggression());
                     this.d.breatheFire(burst, t);
                     this.fireCooldown = burst + 12 + 60 + this.d.getRandom().nextInt(50) - (int)(20.0F * p.aggression());
                  } else {
                     this.fireCooldown = 10;
                  }
               }
            }
         }
      }
   }

   private int enemiesNear(LivingEntity t) {
      List<Mob> list = this.d
         .level()
         .getEntitiesOfClass(
            Mob.class, t.getBoundingBox().inflate(7.0), m -> m.isAlive() && (m instanceof Enemy || m.getTarget() == this.d) && !this.mind().spares(m)
         );
      return list.size();
   }

   private boolean lineIsClear(LivingEntity t) {
      Vec3 from = this.d.headPoint();
      Vec3 to = t.getBoundingBox().getCenter();
      AABB box = new AABB(from, to).inflate(4.0);
      Vec3 dir = to.subtract(from);
      double len = dir.length();
      if (len < 0.001) {
         return true;
      } else {
         dir = dir.scale(1.0 / len);

         for (Entity e : this.d.level().getEntities(this.d, box, ex -> ex instanceof LivingEntity && ex != t && !this.d.hasPassenger(ex))) {
            if (this.mind().spares(e)) {
               Vec3 c = e.getBoundingBox().getCenter().subtract(from);
               double along = c.dot(dir);
               if (along > -2.0 && along < len + 10.0 && c.subtract(dir.scale(along)).length() < 3.0 + along * 0.25 + (double)e.getBbWidth()) {
                  return false;
               }
            }
         }

         return true;
      }
   }

   private static enum Phase {
      NONE,
      SNAP,
      HOLD,
      SHAKE,
      TOSS;
   }
}
