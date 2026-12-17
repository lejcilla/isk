package com.bloodwyrm.caraxes.entity;

import com.bloodwyrm.caraxes.DragonSizes;
import com.bloodwyrm.caraxes.config.CaraxesConfig;
import com.bloodwyrm.caraxes.entity.ai.Activity;
import com.bloodwyrm.caraxes.entity.ai.CombatGoal;
import com.bloodwyrm.caraxes.entity.ai.DragonAction;
import com.bloodwyrm.caraxes.entity.ai.DragonCommand;
import com.bloodwyrm.caraxes.entity.ai.DragonLookGoal;
import com.bloodwyrm.caraxes.entity.ai.DragonMind;
import com.bloodwyrm.caraxes.entity.ai.EncounterGoal;
import com.bloodwyrm.caraxes.entity.ai.FleeGoal;
import com.bloodwyrm.caraxes.entity.ai.FollowOwnerGoal;
import com.bloodwyrm.caraxes.entity.ai.IdleGoal;
import com.bloodwyrm.caraxes.entity.ai.InvestigateGoal;
import com.bloodwyrm.caraxes.entity.ai.Mood;
import com.bloodwyrm.caraxes.entity.ai.Personality;
import com.bloodwyrm.caraxes.entity.ai.RestGoal;
import com.bloodwyrm.caraxes.entity.ai.SocialGoal;
import com.bloodwyrm.caraxes.entity.ai.StayGoal;
import com.bloodwyrm.caraxes.network.CaraxesNetwork;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Entity.MoveFunction;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;

public class CaraxesEntity extends PathfinderMob implements OwnableEntity {
   public static final float HITBOX_WIDTH = 3.5F;
   public static final float HITBOX_HEIGHT = 3.9F;
   private static final EntityDataAccessor<String> PREVIEW_ANIMATION = SynchedEntityData.defineId(CaraxesEntity.class, EntityDataSerializers.STRING);
   private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(CaraxesEntity.class, EntityDataSerializers.OPTIONAL_UUID);
   private static final EntityDataAccessor<Boolean> FLYING = SynchedEntityData.defineId(CaraxesEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Float> STAMINA = SynchedEntityData.defineId(CaraxesEntity.class, EntityDataSerializers.FLOAT);
   private static final EntityDataAccessor<Boolean> FIRE_BREATH = SynchedEntityData.defineId(CaraxesEntity.class, EntityDataSerializers.BOOLEAN);
   public int fireTicks;
   @Nullable
   public Vec3 clientFireDir;
   public Vec3 clientMouth;
   public int clientMouthTick;
   private static final EntityDataAccessor<Boolean> EXHAUSTED = SynchedEntityData.defineId(CaraxesEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> ASLEEP = SynchedEntityData.defineId(CaraxesEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> TAKEOFF_PREP = SynchedEntityData.defineId(CaraxesEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Byte> COMMAND = SynchedEntityData.defineId(CaraxesEntity.class, EntityDataSerializers.BYTE);
   private static final EntityDataAccessor<Byte> MOOD = SynchedEntityData.defineId(CaraxesEntity.class, EntityDataSerializers.BYTE);
   private static final EntityDataAccessor<Byte> ACTION = SynchedEntityData.defineId(CaraxesEntity.class, EntityDataSerializers.BYTE);
   private static final EntityDataAccessor<Boolean> POWER_FLIGHT = SynchedEntityData.defineId(CaraxesEntity.class, EntityDataSerializers.BOOLEAN);
   public static final byte EVENT_STRETCH = 60;
   public static final byte EVENT_SNIFF = 61;
   public static final byte EVENT_SNORT = 62;
   public static final int TAKEOFF_PREP_TICKS = 48;
   private static final double WAKE_RADIUS = 12.0;
   private static final double SNEAK_WAKE_RADIUS = 5.0;
   private static final double SLEEP_RADIUS = 16.0;
   private static final double HEAD_FORWARD = 12.0;
   public static final float MAX_STAMINA = 100.0F;
   public static final float RECOVERED_STAMINA = 30.0F;
   public static final float TAKEOFF_STAMINA = 12.0F;
   public static final Set<Item> RAW_MEAT = Set.of(Items.BEEF, Items.PORKCHOP, Items.MUTTON, Items.CHICKEN, Items.RABBIT);
   public static final double SEAT_FORWARD = -0.25;
   public static final double SEAT_HEIGHT_GROUND = 3.95;
   public static final double SEAT_HEIGHT_FLYING = 5.07;
   public double clientSeatForward = Double.NaN;
   public double clientSeatUp;
   public int clientSeatTick;
   public double clientSeatTime;
   public final float[] clientTailLift = new float[5];
   public double clientTailTime = -1.0;
   private static final float CRAWL_SPEED = 0.15F;
   private static final float CRAWL_SPRINT_SPEED = 0.24F;
   public static final double MAX_CLIMB = 4.2;
   private static final double CLIMB_RISE = 0.32;
   boolean planningPath;
   private int climbTicks;
   private double climbTopY;
   private int crushCooldown;
   @Nullable
   private Vec3 aiFlightTarget;
   private boolean aiTakeoff;
   private int aiFlightTicks;
   private int aiAirBlocked;
   private double sidestepDir = 1.0;
   private int sidestepTicks;
   private int stuckTicks;
   private double stuckX;
   private double stuckZ;
   public static final double PITCH_PIVOT_UP = 4.5;
   public static final double PITCH_PIVOT_FORWARD = 0.5;
   public Object clientAnimationState;
   public boolean debugDrive;
   public boolean debugNoWander;
   private int flightTicks;
   private int takeoffCooldown;
   private int tiredMessageCooldown;
   private int prepTicks;
   private int serverPrepTicks;
   public int clientPrepAge;
   private int sleepCooldown = 200;
   private double lastX;
   private double lastY;
   private double lastZ;
   private boolean hasLastPos;
   private double moveH;
   private double moveY;
   private final FlightControl.FlightState flightState = new FlightControl.FlightState();
   private float flightPitch;
   private float flightPitchO;
   private float flightRoll;
   private float flightRollO;
   private boolean attitudePrimed;
   private double attLastX;
   private double attLastY;
   private double attLastZ;
   private float attLastYaw;
   private double attVX;
   private double attVY;
   private double attVZ;
   @Nullable
   private DragonMind mind;
   public int aiFireTicks;
   @Nullable
   private Entity aiFireAim;
   private int actionTicks;
   public int clientActionTick;
   public byte clientEvent;
   public int clientEventTick = -1000;
   private int aiLandCooldown;
   private boolean aiKeepAir;
   @Nullable
   private Vec3 travelGoal;
   private int travelTick = -1000;
   private int warnCooldown;
   private int disturbCooldown;
   private boolean refusedLast;
   private int sleptTicks;

   private final DragonPart[] parts;
   @Nullable
   private AABB[] partBoxes;
   /** Set by DragonClash when one of the parts was stopped by another dragon this move. */
   public boolean partBlocked;

   public CaraxesEntity(EntityType<? extends PathfinderMob> type, Level level) {
      super(type, level);
      this.parts = new DragonPart[DragonBody.COUNT];
      for (int i = 0; i < DragonBody.COUNT; i++) {
         this.parts[i] = new DragonPart(this, DragonBody.NAMES[i]);
      }
      this.setId(ENTITY_COUNTER.getAndAdd(this.parts.length + 1) + 1);
      this.setMaxUpStep(2.1F);
      this.xpReward = 50;
      this.moveControl = new CaraxesMoveControl(this);
      this.setPathfindingMalus(BlockPathTypes.WATER, 8.0F);
      this.setPathfindingMalus(BlockPathTypes.LEAVES, 4.0F);
      this.noCulling = true;
   }

   public static Builder createAttributes() {
      return Mob.createMobAttributes()
         .add(Attributes.MAX_HEALTH, 400.0)
         .add(Attributes.MOVEMENT_SPEED, 0.35)
         .add(Attributes.FOLLOW_RANGE, 48.0)
         .add(Attributes.ARMOR, 10.0)
         .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
         .add(Attributes.ATTACK_DAMAGE, 12.0);
   }

   @Override
   protected void registerGoals() {
      this.goalSelector.addGoal(0, new FloatGoal(this));
      this.goalSelector.addGoal(1, new CaraxesEntity.SleepGoal(this));
      this.goalSelector.addGoal(2, new CombatGoal(this));
      this.goalSelector.addGoal(2, new FleeGoal(this));
      this.goalSelector.addGoal(3, new FollowOwnerGoal(this));
      this.goalSelector.addGoal(3, new StayGoal(this));
      this.goalSelector.addGoal(4, new EncounterGoal(this));
      this.goalSelector.addGoal(4, new InvestigateGoal(this));
      this.goalSelector.addGoal(4, new SocialGoal(this));
      this.goalSelector.addGoal(5, new RestGoal(this));
      this.goalSelector.addGoal(5, new DragonWanderGoal(this));
      this.goalSelector.addGoal(5, new IdleGoal(this));
      this.goalSelector.addGoal(6, new DragonLookGoal(this));
      this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 24.0F));
      this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
   }

   @Override
   protected BodyRotationControl createBodyControl() {
      return new DragonBodyControl(this);
   }

   @Override
   protected void defineSynchedData() {
      super.defineSynchedData();
      this.entityData.define(PREVIEW_ANIMATION, "");
      this.entityData.define(OWNER, Optional.empty());
      this.entityData.define(FLYING, false);
      this.entityData.define(STAMINA, 100.0F);
      this.entityData.define(EXHAUSTED, false);
      this.entityData.define(FIRE_BREATH, false);
      this.entityData.define(ASLEEP, false);
      this.entityData.define(TAKEOFF_PREP, false);
      this.entityData.define(COMMAND, (byte)0);
      this.entityData.define(MOOD, (byte)0);
      this.entityData.define(ACTION, (byte)0);
      this.entityData.define(POWER_FLIGHT, false);
   }

   public boolean isPowerFlying() {
      return this.entityData.get(POWER_FLIGHT);
   }

   public void setPowerFlight(boolean value) {
      if (this.isPowerFlying() != value) {
         this.entityData.set(POWER_FLIGHT, value);
      }
   }

   @Override
   public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
      super.onSyncedDataUpdated(key);
      if (ACTION.equals(key)) {
         this.clientActionTick = this.tickCount;
      }
   }

   public boolean isAsleep() {
      return this.entityData.get(ASLEEP);
   }

   private void setAsleep(boolean value) {
      this.entityData.set(ASLEEP, value);
   }

   public void fallAsleep() {
      if (!this.isAsleep()) {
         this.getNavigation().stop();
         this.setAsleep(true);
         this.sleptTicks = 0;
      }
   }

   public boolean isSleepyTime() {
      return this.level().isNight();
   }

   public void wakeUp(int stayAwakeTicks) {
      this.sleepCooldown = Math.max(this.sleepCooldown, stayAwakeTicks);
      if (this.isAsleep()) {
         this.setAsleep(false);
      }
   }

   private boolean canSleepNow() {
      return this.sleepCooldown <= 0
         && this.level().isNight()
         && !this.isVehicle()
         && !this.isFlying()
         && !this.isPreparingTakeoff()
         && this.onGround()
         && !this.isInWaterOrBubble()
         && !this.isBreathingFire()
         && this.getTarget() == null;
   }

   @Nullable
   public Player playerNear(double radius, double sneakRadius) {
      float yaw = this.yBodyRot * (float) (Math.PI / 180.0);
      double headX = this.getX() - (double)Mth.sin(yaw) * 8.0;
      double headZ = this.getZ() + (double)Mth.cos(yaw) * 8.0;
      Player p = this.playerNear(this.getX(), this.getZ(), radius, sneakRadius);
      return p != null ? p : this.playerNear(headX, headZ, radius, sneakRadius);
   }

   @Nullable
   private Player playerNear(double x, double z, double radius, double sneakRadius) {
      double y = this.getY() + 2.0;
      double sneakSq = sneakRadius * sneakRadius;
      return this.level().getNearestPlayer(x, y, z, radius, e -> {
         if (e instanceof Player p && !p.isSpectator() && (!p.isCrouching() || p.distanceToSqr(x, y, z) < sneakSq)) {
            return true;
         }

         return false;
      });
   }

   public boolean isPreparingTakeoff() {
      return this.entityData.get(TAKEOFF_PREP);
   }

   public void setPreparingTakeoff(boolean value) {
      this.entityData.set(TAKEOFF_PREP, value);
      this.prepTicks = 0;
      this.serverPrepTicks = 0;
      if (value) {
         this.wakeUp(400);
      }
   }

   public float getStamina() {
      return this.entityData.get(STAMINA);
   }

   public void setStamina(float value) {
      this.entityData.set(STAMINA, Mth.clamp(value, 0.0F, 100.0F));
   }

   public boolean isExhausted() {
      return this.entityData.get(EXHAUSTED);
   }

   private void setExhausted(boolean value) {
      this.entityData.set(EXHAUSTED, value);
   }

   public boolean canTakeOff() {
      return !this.isExhausted() && this.getStamina() >= 12.0F;
   }

   @Override
   public boolean isMultipartEntity() {
      return true;
   }

   @Override
   public net.minecraftforge.entity.PartEntity<?>[] getParts() {
      return this.parts;
   }

   @Override
   public void setId(int id) {
      super.setId(id);
      if (this.parts != null) {
         for (int i = 0; i < this.parts.length; i++) {
            this.parts[i].setId(id + i + 1);
         }
      }
   }

   /** The boxes of the wings, neck, head, tail and torso where they are now (null before the first update). */
   @Nullable
   public AABB[] partBoxes() {
      return this.partBoxes;
   }

   public boolean spreadWings() {
      return this.isFlying() || this.isPreparingTakeoff() || this.airTicks > 10 && !this.isInWater() && !this.isPassenger();
   }

   /** Ticks off the ground (a step down or a hop does not spread the wings). */
   private int airTicks;

   public void updateParts() {
      if (this.parts == null) {
         return;
      }
      AABB[] boxes = DragonBody.boxes(this, this.getX(), this.getY(), this.getZ(), this.yBodyRot, this.spreadWings());
      this.partBoxes = boxes;
      for (int i = 0; i < this.parts.length; i++) {
         this.parts[i].place(boxes[i]);
      }
   }

   @Override
   public void setPos(double x, double y, double z) {
      super.setPos(x, y, z);
      if (this.parts != null) {
         this.updateParts();
      }
   }

   /** A big heavy animal: players and other creatures cannot push it around. */
   @Override
   public boolean isPushable() {
      return false;
   }

   @Override
   public void tick() {
      float yawBefore = this.getYRot();
      float bodyBefore = this.yBodyRot;
      float headBefore = this.yHeadRot;
      super.tick();
      if (this.tiredMessageCooldown > 0) {
         this.tiredMessageCooldown--;
      }

      this.updateAttitude();
      if (this.chaseTicks > 0) {
         this.chaseTicks--;
      }
      this.airTicks = this.onGround() ? 0 : this.airTicks + 1;
      if (!this.level().isClientSide) {
         this.tickStamina();
         if (this.sleepCooldown > 0) {
            this.sleepCooldown--;
         }

         if (this.isPreparingTakeoff()) {
            this.serverPrepTicks++;
            if (this.aiTakeoff) {
               this.getNavigation().stop();
               if (this.isVehicle() || this.isFlying()) {
                  this.aiTakeoff = false;
                  this.setPreparingTakeoff(false);
               } else if (this.serverPrepTicks >= TAKEOFF_TICKS) {
                  this.aiTakeoff = false;
                  this.setPreparingTakeoff(false);
                  this.setFlying(true);
                  this.setDeltaMovement(this.getDeltaMovement().add(0.0, TAKEOFF_LIFT, 0.0));
               }
            } else if (this.serverPrepTicks > 88 || !this.isVehicle() || this.isFlying()) {
               this.setPreparingTakeoff(false);
            }
         }

         if (this.aiFlightTarget != null && !this.isFlying() && !this.isPreparingTakeoff()) {
            this.aiFlightTarget = null;
         }

         if (this.isPowerFlying() && (!this.isFlying() || !this.isRidden() || this.isExhausted())) {
            this.setPowerFlight(false);
         }

         this.checkStuck();
         this.tickMind();
         if (--this.crushCooldown <= 0) {
            this.crushCooldown = 2;
            this.crushFoliage();
         }
      } else {
         this.tickTakeoffDust();
      }

      FireBreath.tick(this);
      // a dragon cannot swing its wings, neck or tail into another dragon by turning either
      if (this.isControlledByLocalInstance() && CaraxesConfig.solidDragons() && Math.abs(Mth.wrapDegrees(this.yBodyRot - bodyBefore)) > 0.01F) {
         boolean spread = this.spreadWings();
         if (DragonClash.overlapsOthers(this, DragonBody.boxes(this, this.getX(), this.getY(), this.getZ(), this.yBodyRot, spread))
            && !DragonClash.overlapsOthers(this, DragonBody.boxes(this, this.getX(), this.getY(), this.getZ(), bodyBefore, spread))) {
            this.setYRot(yawBefore);
            this.yBodyRot = bodyBefore;
            if (this.isVehicle()) {
               this.yHeadRot = headBefore;
            }
         }
      }
      this.updateParts();
      DragonClash.separate(this);
      DragonClash.riderShove(this);
   }

   /** Dragons are solid to each other: one cannot walk or fly through another. */
   @Override
   public boolean canCollideWith(Entity other) {
      return DragonClash.collides(this, other) || super.canCollideWith(other);
   }

   @Override
   public void move(MoverType type, Vec3 movement) {
      Vec3 wanted = movement;
      if (type == MoverType.SELF || type == MoverType.PLAYER) {
         if (this.partBoxes == null) {
            this.updateParts();
         }
         movement = DragonClash.clipParts(this, movement);
      }
      super.move(type, movement);
      if (type == MoverType.SELF || type == MoverType.PLAYER) {
         DragonClash.afterMove(this, wanted);
      }
   }

   @Override
   public float getStepHeight() {
      return this.planningPath ? 4.2F : super.getStepHeight();
   }

   @Override
   public int getMaxFallDistance() {
      return 6;
   }

   @Override
   protected PathNavigation createNavigation(Level level) {
      return new CaraxesNavigation(this, level);
   }

   private void checkStuck() {
      boolean trying = this.getNavigation().isInProgress() && !this.isVehicle() && !this.isFlying() && this.onGround();
      double dx = this.getX() - this.stuckX;
      double dz = this.getZ() - this.stuckZ;
      if (!trying || dx * dx + dz * dz > 1.0) {
         this.stuckTicks = 0;
         this.stuckX = this.getX();
         this.stuckZ = this.getZ();
      } else if (++this.stuckTicks > 60) {
         BlockPos goal = this.getNavigation().getTargetPos();
         this.getNavigation().stop();
         this.stuckTicks = 0;
         this.travelGoal = null;
         if (goal != null && this.wantsToFly()) {
            double far = goal.distSqr(this.blockPosition());
            boolean cliff = Math.abs((double)goal.getY() - this.getY()) > 5.2 && far > 64.0;
            if (far > (this.aiLandCooldown > 0 ? 1600.0 : 400.0) || cliff) {
               this.startAiFlight(this.landingSpotNear(Vec3.atBottomCenterOf(goal), 10));
            }
         }
      }
   }

   public boolean isClimbing() {
      return this.climbTicks > 0;
   }

   public boolean wantsToFly() {
      return this.canTakeOff() && this.getStamina() > 55.0F && !this.isInWaterOrBubble();
   }

   public boolean goTo(Vec3 pos, double speed, boolean allowFlight) {
      Path path = this.getNavigation().createPath(BlockPos.containing(pos), 1);
      if (path != null && path.canReach()) {
         return this.getNavigation().moveTo(path, speed);
      } else if (allowFlight && pos.distanceTo(this.position()) > 12.0 && this.wantsToFly()) {
         this.startAiFlight(pos);
         return this.isPreparingTakeoff();
      } else {
         return false;
      }
   }

   public void startAiFlight(Vec3 target) {
      if (!this.level().isClientSide
         && this.onGround()
         && this.canTakeOff()
         && !this.isVehicle()
         && !this.isFlying()
         && !this.isPreparingTakeoff()
         && this.level() instanceof ServerLevel server
         && server.isPositionEntityTicking(BlockPos.containing(target.x, this.getY(), target.z))
         && server.isPositionEntityTicking(BlockPos.containing(target.x * 1.15 - this.getX() * 0.15, this.getY(), target.z * 1.15 - this.getZ() * 0.15))) {
         this.aiFlightTarget = target;
         this.aiKeepAir = false;
         this.aiFlightTicks = 0;
         this.aiAirBlocked = 0;
         this.getNavigation().stop();
         this.setPreparingTakeoff(true);
         this.aiTakeoff = true;
      }
   }

   private void crushFoliage() {
      if (!this.isAsleep() && ForgeEventFactory.getMobGriefingEvent(this.level(), this)) {
         double mx = this.getX() - this.xo;
         double mz = this.getZ() - this.zo;
         boolean moving = mx * mx + mz * mz > 1.0E-4 || this.isFlying() || this.horizontalCollision || this.isPreparingTakeoff();
         if (moving) {
            AABB box = this.getBoundingBox().inflate(0.6, 0.3, 0.6).expandTowards(mx * 4.0, 0.0, mz * 4.0);
            int broken = 0;

            for (BlockPos pos : BlockPos.betweenClosed(
               Mth.floor(box.minX), Mth.floor(box.minY), Mth.floor(box.minZ), Mth.floor(box.maxX), Mth.floor(box.maxY), Mth.floor(box.maxZ)
            )) {
               if (this.level().getBlockState(pos).is(BlockTags.LEAVES)) {
                  this.level().destroyBlock(pos, broken < 4, this);
                  if (++broken >= 40) {
                     break;
                  }
               }
            }
         }
      }
   }

   private void scramble(Vec3 input) {
      if (this.sidestepTicks > 0) {
         this.sidestepTicks--;
      }

      if (this.climbTicks > 0) {
         this.climbTicks--;
         if (!(this.getY() < this.climbTopY + 0.05) || !this.horizontalCollision && this.climbTicks <= 24) {
            this.climbTicks = 0;
         } else {
            Vec3 dm = this.getDeltaMovement();
            this.setDeltaMovement(dm.x, Math.max(dm.y, 0.32), dm.z);
         }
      } else if (this.onGround() && this.horizontalCollision && input.z > 0.01) {
         double top = this.wallTopAhead(this.stuckTicks > 30 ? 1 : 3);
         double h = top - this.getY();
         if (!Double.isNaN(top) && h > (double)this.maxUpStep() && h <= 4.2) {
            this.climbTopY = top;
            this.climbTicks = 30;
            Vec3 dm = this.getDeltaMovement();
            this.setDeltaMovement(dm.x, 0.32, dm.z);
         } else {
            this.sidestep();
         }
      }
   }

   private void sidestep() {
      float yaw = this.getYRot() * (float) (Math.PI / 180.0);
      double fx = (double)(-Mth.sin(yaw));
      double fz = (double)Mth.cos(yaw);
      double lx = (double)Mth.cos(yaw);
      double lz = (double)Mth.sin(yaw);
      double reach = (double)this.getBbWidth() / 2.0 + 0.5;
      int y0 = Mth.floor(this.getY() + 0.01);
      int left = 0;
      int right = 0;
      MutableBlockPos pos = new MutableBlockPos();

      for (int i = 0; i < 4; i++) {
         double side = 0.45 + 0.45 * (double)i;

         for (int dy = 1; dy <= 3; dy++) {
            if (this.blocks(pos.set(this.getX() + fx * reach + lx * side, (double)(y0 + dy), this.getZ() + fz * reach + lz * side))) {
               left++;
            }

            if (this.blocks(pos.set(this.getX() + fx * reach - lx * side, (double)(y0 + dy), this.getZ() + fz * reach - lz * side))) {
               right++;
            }
         }
      }

      if (left + right > 0 && Math.min(left, right) <= 3) {
         double dir;
         if (left != right && this.sidestepTicks <= 0) {
            dir = left < right ? 1.0 : -1.0;
         } else {
            dir = this.sidestepDir;
         }

         this.sidestepDir = dir;
         this.sidestepTicks = 10;
         Vec3 dm = this.getDeltaMovement();
         this.setDeltaMovement(dm.x + lx * dir * 0.09, dm.y, dm.z + lz * dir * 0.09);
      }
   }

   private boolean blocks(BlockPos pos) {
      BlockState state = this.level().getBlockState(pos);
      return state.is(BlockTags.LEAVES) && ForgeEventFactory.getMobGriefingEvent(this.level(), this)
         ? false
         : !state.getCollisionShape(this.level(), pos).isEmpty();
   }

   private double wallTopAhead(int minColumns) {
      float yaw = this.getYRot() * (float) (Math.PI / 180.0);
      double fx = (double)(-Mth.sin(yaw));
      double fz = (double)Mth.cos(yaw);
      double lx = (double)Mth.cos(yaw);
      double lz = (double)Mth.sin(yaw);
      double reach = (double)this.getBbWidth() / 2.0 + 0.6;
      int y0 = Mth.floor(this.getY() + 0.01);
      double best = Double.NaN;
      int walls = 0;
      MutableBlockPos pos = new MutableBlockPos();

      for (double side : new double[]{-1.4, -0.7, 0.0, 0.7, 1.4}) {
         int bx = Mth.floor(this.getX() + fx * reach + lx * side);
         int bz = Mth.floor(this.getZ() + fz * reach + lz * side);
         int y = y0;
         if (!this.solid(pos.set(bx, y0, bz))) {
            if (!this.solid(pos.set(bx, y0 + 1, bz))) {
               continue;
            }

            y = y0 + 1;
         }

         while (y < y0 + 6 && this.solid(pos.set(bx, y, bz))) {
            y++;
         }

         for (int k = 0; k < 4; k++) {
            if (this.solid(pos.set(bx, y + k, bz))) {
               return Double.NaN;
            }
         }

         BlockPos below = new BlockPos(bx, y - 1, bz);
         double top = (double)(y - 1) + this.level().getBlockState(below).getCollisionShape(this.level(), below).max(Axis.Y);
         best = Double.isNaN(best) ? top : Math.max(best, top);
         walls++;
      }

      return walls >= minColumns ? best : Double.NaN;
   }

   private boolean solid(BlockPos pos) {
      return this.blocks(pos);
   }

   private Vec3 aiFlight(Vec3 target) {
      Vec3 cur = this.getDeltaMovement();
      double dx = target.x - this.getX();
      double dz = target.z - this.getZ();
      double hd = Math.sqrt(dx * dx + dz * dz);
      float gd = FlightControl.groundDistance(this.level(), this.getX(), this.getY(), this.getZ());
      double groundY = this.getY() - (double)gd;
      double ux = hd > 0.001 ? dx / hd : 0.0;
      double uz = hd > 0.001 ? dz / hd : 0.0;

      for (double ahead : new double[]{8.0, 16.0, 26.0}) {
         if (ahead < hd + 4.0) {
            int ax = Mth.floor(this.getX() + ux * ahead);
            int az = Mth.floor(this.getZ() + uz * ahead);
            groundY = Math.max(groundY, (double)this.level().getHeight(Types.MOTION_BLOCKING, ax, az));
         }
      }

      if (this.horizontalCollision) {
         this.aiAirBlocked++;
      } else {
         this.aiAirBlocked = Math.max(0, this.aiAirBlocked - 2);
      }

      if (this.aiAirBlocked > 60) {
         this.aiFlightTicks = Math.max(this.aiFlightTicks, 1201);
      }

      boolean arriving = !this.aiKeepAir && (hd < 7.0 || this.aiFlightTicks > 1200);
      double cruise = CaraxesConfig.cruiseSpeed() * 0.6;
      double speed = arriving ? Math.min(cruise, 0.06 + hd * 0.05) : Math.min(cruise, 0.25 + hd * 0.04);
      double alt = arriving ? -2.0 : Mth.clamp(hd * 0.3, 6.0, 16.0);
      double wantY = groundY + alt;
      if (this.aiKeepAir) {
         wantY = Math.max(groundY + 6.0, target.y + 3.0);
         speed = Math.min(cruise * 1.3, 0.05 + hd * 0.05);
      }

      double vy = Mth.clamp((wantY - this.getY()) * 0.09, arriving ? -0.45 : -0.3, gd < 8.0F && !arriving ? 0.75 : 0.5);
      if (this.horizontalCollision && this.aiAirBlocked <= 60) {
         vy = 0.35;
      }

      Vec3 next = FlightControl.steer(cur, new Vec3(ux * speed, vy, uz * speed), 0.1);
      next = FlightControl.softLanding(next, gd);
      if (hd > 1.5) {
         float yaw = (float)(Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
         float turn = Mth.clamp(Mth.wrapDegrees(yaw - this.getYRot()), -5.0F, 5.0F);
         this.setYRot(this.getYRot() + turn);
         this.yBodyRot = this.yHeadRot = this.getYRot();
      }

      this.aiFlightTicks++;
      return next;
   }

   public boolean isBreathingFire() {
      return this.entityData.get(FIRE_BREATH);
   }

   public void setBreathingFire(boolean value) {
      this.entityData.set(FIRE_BREATH, value);
   }

   private void tickStamina() {
      if (this.hasLastPos) {
         double dx = this.getX() - this.lastX;
         double dz = this.getZ() - this.lastZ;
         double dy = this.getY() - this.lastY;
         double h = Math.sqrt(dx * dx + dz * dz);
         if (h < 12.0 && Math.abs(dy) < 12.0) {
            this.moveH = this.moveH + (h - this.moveH) * 0.35;
            this.moveY = this.moveY + (dy - this.moveY) * 0.35;
         }
      }

      this.lastX = this.getX();
      this.lastY = this.getY();
      this.lastZ = this.getZ();
      this.hasLastPos = true;
      float before = this.getStamina();
      float delta = FlightControl.staminaDelta(this.isFlying(), this.isInWater(), this.moveH, this.moveY);
      float after = Mth.clamp(before + delta, 0.0F, 100.0F);
      if (after != before) {
         this.setStamina(after);
      }

      if (!this.isExhausted() && after <= 0.0F) {
         this.setExhausted(true);
         if (this.getControllingPassenger() instanceof Player rider) {
            rider.displayClientMessage(Component.translatable("message.caraxes.exhausted", this.getDisplayName()), true);
         }
      } else if (this.isExhausted() && after >= 30.0F) {
         this.setExhausted(false);
      }
   }

   public String getPreviewAnimation() {
      return this.entityData.get(PREVIEW_ANIMATION);
   }

   public void setPreviewAnimation(String name) {
      this.entityData.set(PREVIEW_ANIMATION, name == null ? "" : name);
   }

   public boolean isTame() {
      return this.entityData.get(OWNER).isPresent();
   }

   @Nullable
   @Override
   public UUID getOwnerUUID() {
      return this.entityData.get(OWNER).orElse(null);
   }

   public void setOwnerUUID(@Nullable UUID owner) {
      this.entityData.set(OWNER, Optional.ofNullable(owner));
   }

   public boolean isOwnedBy(Player player) {
      return player.getUUID().equals(this.getOwnerUUID());
   }

   @Override
   protected InteractionResult mobInteract(Player player, InteractionHand hand) {
      ItemStack stack = player.getItemInHand(hand);
      boolean client = this.level().isClientSide;
      if (stack.is(Items.BOOK) && player.isSecondaryUseActive()) {
         if (!client) {
            this.describeTo(player);
         }

         return InteractionResult.sidedSuccess(client);
      } else {
         if (!client) {
            if (this.isAsleep()) {
               this.mind().onDisturbed(player);
            }

            this.wakeUp(400);
         }

         if (this.isTame() && this.isOwnedBy(player) && player.isSecondaryUseActive() && stack.isEmpty() && !this.isVehicle()) {
            if (!client && hand == InteractionHand.MAIN_HAND) {
               this.giveCommand(player);
            }

            return InteractionResult.sidedSuccess(client);
         } else {
            boolean meat = RAW_MEAT.contains(stack.getItem());
            if (meat && !this.isTame()) {
               if (!client) {
                  if (this.getTarget() == player || this.mind().isFleeing() || this.mind().mood() == Mood.ANGRY) {
                     this.level().broadcastEntityEvent(this, (byte)62);
                     this.warn(player);
                     return InteractionResult.CONSUME;
                  }

                  if (!player.getAbilities().instabuild) {
                     stack.shrink(1);
                  }

                  this.mind().onFed(player);
                  if (this.random.nextFloat() < this.tameChance(player)) {
                     this.setOwnerUUID(player.getUUID());
                     this.navigation.stop();
                     this.mind().onTamed(player);
                     this.level().broadcastEntityEvent(this, (byte)7);
                     player.displayClientMessage(Component.translatable("message.caraxes.tamed", this.getDisplayName()), true);
                  } else {
                     this.level().broadcastEntityEvent(this, (byte)6);
                  }
               }

               return InteractionResult.sidedSuccess(client);
            } else if (!meat || !this.isTame() || !(this.getHealth() < this.getMaxHealth()) && !(this.getStamina() < 100.0F)) {
               if (this.isTame() && this.isOwnedBy(player) && !player.isSecondaryUseActive() && !this.isVehicle() && stack.isEmpty()) {
                  if (!client) {
                     if (this.getTarget() == player) {
                        this.level().broadcastEntityEvent(this, (byte)62);
                        return InteractionResult.CONSUME;
                     }

                     this.setPreviewAnimation("");
                     this.navigation.stop();
                     this.mind().clearCombat();
                     player.startRiding(this);
                  }

                  return InteractionResult.sidedSuccess(client);
               } else {
                  return super.mobInteract(player, hand);
               }
            } else {
               if (!client) {
                  if (!player.getAbilities().instabuild) {
                     stack.shrink(1);
                  }

                  this.heal(25.0F);
                  this.setStamina(this.getStamina() + 30.0F);
                  this.mind().onFed(player);
                  this.level().broadcastEntityEvent(this, (byte)7);
               }

               return InteractionResult.sidedSuccess(client);
            }
         }
      }
   }

   private float tameChance(Player player) {
      Personality p = this.mind().personality();
      float chance = 0.2F + 0.25F * p.friendliness() + 0.35F * this.mind().familiarity(player) - 0.12F * p.independence();
      return Mth.clamp(chance, 0.12F, 0.65F);
   }

   private void giveCommand(Player player) {
      DragonCommand next = this.getCommand().next();
      float will = this.mind().willingness();
      if (!this.refusedLast && will < 0.55F && this.random.nextFloat() > will + 0.4F) {
         this.refusedLast = true;
         this.level().broadcastEntityEvent(this, (byte)62);
         this.mind().lookAt(player, 40);
         player.displayClientMessage(Component.translatable("message.caraxes.refuses", this.getDisplayName()), true);
      } else {
         this.refusedLast = false;
         this.setCommand(next);
         this.mind().lookAt(player, 40);
         player.displayClientMessage(
            Component.translatable("message.caraxes.command", this.getDisplayName(), Component.translatable(next.key()).withStyle(ChatFormatting.GOLD)), true
         );
      }
   }

   private void describeTo(Player player) {
      DragonMind m = this.mind();
      Personality p = m.personality();
      Component traits = Component.literal(p.describe()).withStyle(ChatFormatting.GOLD);
      player.sendSystemMessage(Component.translatable("message.caraxes.info.traits", this.getDisplayName(), traits));
      Component mood = Component.translatable(m.mood().key()).withStyle(ChatFormatting.AQUA);
      if (this.isTame()) {
         Component cmd = Component.translatable(this.getCommand().key()).withStyle(ChatFormatting.AQUA);
         player.sendSystemMessage(Component.translatable("message.caraxes.info.tame", mood, cmd, Math.round(m.bond() * 100.0F)));
      } else {
         player.sendSystemMessage(Component.translatable("message.caraxes.info.wild", mood, Math.round(m.familiarity(player) * 100.0F)));
      }
   }

   @Override
   public void handleEntityEvent(byte id) {
      if (id != 60 && id != 61 && id != 62) {
         if (id == 7 || id == 6) {
            ParticleOptions p = id == 7 ? ParticleTypes.HEART : ParticleTypes.SMOKE;

            for (int i = 0; i < 12; i++) {
               this.level()
                  .addParticle(
                     p,
                     this.getRandomX(1.2),
                     this.getY() + 3.5 + this.random.nextDouble() * 2.5,
                     this.getRandomZ(1.2),
                     this.random.nextGaussian() * 0.02,
                     this.random.nextGaussian() * 0.02,
                     this.random.nextGaussian() * 0.02
                  );
            }
         } else {
            super.handleEntityEvent(id);
         }
      } else {
         this.clientEvent = id;
         this.clientEventTick = this.tickCount;
         if (id == 62) {
            for (int i = 0; i < 6; i++) {
               Vec3 m = this.clientMouth != null && this.tickCount - this.clientMouthTick <= 3 ? this.clientMouth : this.headPoint();
               this.level().addParticle(ParticleTypes.SMOKE, m.x, m.y, m.z, this.random.nextGaussian() * 0.03, 0.04, this.random.nextGaussian() * 0.03);
            }
         }
      }
   }

   @Override
   public boolean hurt(DamageSource source, float amount) {
      boolean hurt = super.hurt(source, amount);
      if (hurt && !this.level().isClientSide) {
         this.wakeUp(1200);
         this.mind().onHurt(source.getEntity(), amount);
         // a wild dragon a player hits turns on that player
         if (source.getEntity() instanceof Player attacker
            && attacker != this.getControllingPassenger()
            && !this.isTame()
            && !this.isRidden()
            && this.isAlive()
            && CaraxesConfig.wildDragonsFightBack()) {
            this.mind().retaliate(attacker);
         } else if (source.getEntity() instanceof LivingEntity dragon
            && !(dragon instanceof CaraxesEntity)
            && DragonClash.isDragon(dragon)
            && !this.isRidden()
            && this.isAlive()
            && CaraxesConfig.dragonFireHurtsDragons()) {
            // burnt or bitten by one of the Fire & Steel dragons
            this.mind().retaliate(dragon);
         }
      }

      return hurt;
   }

   private void tickTakeoffDust() {
      if (!this.isPreparingTakeoff()) {
         this.clientPrepAge = 0;
      } else if (++this.clientPrepAge > 2 && this.onGround()) {
         float yaw = this.yBodyRot * (float) (Math.PI / 180.0);
         double sx = (double)Mth.cos(yaw);
         double sz = (double)Mth.sin(yaw);

         for (int i = 0; i < 3; i++) {
            double side = this.random.nextBoolean() ? 1.0 : -1.0;
            double dist = 3.0 + this.random.nextDouble() * 7.0;
            double x = this.getX() + sx * dist * side + (this.random.nextDouble() - 0.5) * 3.0;
            double z = this.getZ() + sz * dist * side + (this.random.nextDouble() - 0.5) * 3.0;
            this.level().addParticle(ParticleTypes.CLOUD, x, this.getY() + 0.2, z, sx * side * 0.18, 0.02 + this.random.nextDouble() * 0.04, sz * side * 0.18);
         }
      }
   }

   public boolean isFlying() {
      return this.entityData.get(FLYING);
   }

   public void setFlying(boolean flying) {
      this.entityData.set(FLYING, flying);
      this.setNoGravity(flying);
      this.flightTicks = 0;
      this.flightState.reset();
      if (!flying) {
         this.takeoffCooldown = 20;
      }
   }

   @Nullable
   @Override
   public LivingEntity getControllingPassenger() {
      return this.isTame() && this.getFirstPassenger() instanceof Player p && this.isOwnedBy(p) ? p : null;
   }

   @Override
   protected boolean canAddPassenger(Entity passenger) {
      return this.getPassengers().isEmpty();
   }

   @Override
   public double getPassengersRidingOffset() {
      return (this.isFlying() ? 5.07 : 3.95) * DragonSizes.seat(this);
   }

   @Override
   protected void positionRider(Entity passenger, MoveFunction callback) {
      if (this.hasPassenger(passenger) && this.isPrey(passenger)) {
         Vec3 m = this.level().isClientSide && this.clientMouth != null && this.tickCount - this.clientMouthTick <= 3 ? this.clientMouth : this.headPoint();
         callback.accept(passenger, m.x, m.y - (double)passenger.getBbHeight() * 0.55, m.z);
         passenger.fallDistance = 0.0F;
      } else if (this.hasPassenger(passenger)) {
         double forward = DragonSizes.seatForward(this);
         double up = this.getPassengersRidingOffset();
         if (this.level().isClientSide && !Double.isNaN(this.clientSeatForward) && this.tickCount - this.clientSeatTick < 5) {
            forward = this.clientSeatForward;
            up = this.clientSeatUp;
         }

         Vec3 seat = this.bodyPoint(forward, up, this.yBodyRot, this.flightPitch, this.flightRoll);
         callback.accept(passenger, seat.x, seat.y + passenger.getMyRidingOffset(), seat.z);
         passenger.fallDistance = 0.0F;
         if (passenger instanceof LivingEntity living) {
            living.yBodyRot = this.yBodyRot;
         }
      }
   }

   public Vec3 bodyPoint(double forward, double up, float yawDeg, float pitchDeg, float rollDeg) {
      return this.position().add(FlightControl.bodyOffset(forward, up, yawDeg, pitchDeg, rollDeg, 0.5, 4.5));
   }

   public float getFlightPitch(float partialTicks) {
      return Mth.lerp(partialTicks, this.flightPitchO, this.flightPitch);
   }

   public float getFlightRoll(float partialTicks) {
      return Mth.lerp(partialTicks, this.flightRollO, this.flightRoll);
   }

   private void updateAttitude() {
      this.flightPitchO = this.flightPitch;
      this.flightRollO = this.flightRoll;
      double dx = 0.0;
      double dy = 0.0;
      double dz = 0.0;
      float dyaw = 0.0F;
      if (this.attitudePrimed) {
         dx = this.getX() - this.attLastX;
         dy = this.getY() - this.attLastY;
         dz = this.getZ() - this.attLastZ;
         dyaw = Mth.wrapDegrees(this.getYRot() - this.attLastYaw);
         if (dx * dx + dy * dy + dz * dz > 144.0) {
            dz = 0.0;
            dy = 0.0;
            dx = 0.0;
            dyaw = 0.0F;
         }
      }

      this.attLastX = this.getX();
      this.attLastY = this.getY();
      this.attLastZ = this.getZ();
      this.attLastYaw = this.getYRot();
      this.attitudePrimed = true;
      this.attVX = this.attVX + (dx - this.attVX) * 0.25;
      this.attVY = this.attVY + (dy - this.attVY) * 0.25;
      this.attVZ = this.attVZ + (dz - this.attVZ) * 0.25;
      float targetPitch = 0.0F;
      float targetRoll = 0.0F;
      if (this.isFlying() && !this.onGround() && this.isAlive()) {
         double h = Math.sqrt(this.attVX * this.attVX + this.attVZ * this.attVZ);
         double speed = Math.sqrt(h * h + this.attVY * this.attVY);
         float follow = smoothstep((float)((speed - 0.6) / 0.9));
         float pathPitch = (float)(-Math.toDegrees(Math.atan2(this.attVY, h)));
         targetPitch = Mth.clamp(pathPitch, -90.0F, 90.0F) * follow;
         float bankWeight = smoothstep((float)((speed - 0.3) / 1.0));
         targetRoll = Mth.clamp(dyaw * 3.5F, -65.0F, 65.0F) * bankWeight;
      }

      float maxDown = 90.0F;
      float maxUp = 90.0F;
      float maxRoll = 65.0F;
      if (Math.abs(targetPitch) > 5.0F || Math.abs(targetRoll) > 5.0F || Math.abs(this.flightPitch) > 5.0F || Math.abs(this.flightRoll) > 5.0F) {
         double room = (double)FlightControl.groundDistance(this.level(), this.getX(), this.getY(), this.getZ()) + 4.5 - 0.5;
         maxDown = (float)Math.toDegrees(Math.asin(Mth.clamp(room / 13.0, 0.0, 1.0)));
         maxUp = (float)Math.toDegrees(Math.asin(Mth.clamp(room / 24.0, 0.0, 1.0)));
         maxRoll = Math.min(65.0F, (float)Math.toDegrees(Math.asin(Mth.clamp(room / 30.0, 0.0, 1.0))));
      }

      targetPitch = Mth.clamp(targetPitch, -maxUp, maxDown);
      targetRoll = Mth.clamp(targetRoll, -maxRoll, maxRoll);
      this.flightPitch = Mth.clamp(approach(this.flightPitch, targetPitch, 0.12F, 5.0F), -maxUp - 5.0F, maxDown + 5.0F);
      this.flightRoll = Mth.clamp(approach(this.flightRoll, targetRoll, 0.1F, 4.0F), -maxRoll - 5.0F, maxRoll + 5.0F);
   }

   private static float smoothstep(float x) {
      x = Mth.clamp(x, 0.0F, 1.0F);
      return x * x * (3.0F - 2.0F * x);
   }

   private static float approach(float cur, float target, float rate, float maxStep) {
      return cur + Mth.clamp((target - cur) * rate, -maxStep, maxStep);
   }

   public DragonMind mind() {
      if (this.mind == null) {
         this.mind = new DragonMind(this);
      }

      return this.mind;
   }

   @Nullable
   @Override
   public LivingEntity getOwner() {
      UUID id = this.getOwnerUUID();
      if (id == null) {
         return null;
      } else if (this.level() instanceof ServerLevel server) {
         return server.getEntity(id) instanceof LivingEntity living ? living : null;
      } else {
         return this.level().getPlayerByUUID(id);
      }
   }

   public DragonCommand getCommand() {
      return DragonCommand.byId(this.entityData.get(COMMAND));
   }

   public void setCommand(DragonCommand command) {
      this.entityData.set(COMMAND, (byte)command.ordinal());
      if (!this.level().isClientSide) {
         this.getNavigation().stop();
         this.travelGoal = null;
         this.mind().onCommand(command);
      }
   }

   public Mood getMood() {
      return Mood.byId(this.entityData.get(MOOD));
   }

   public void syncMood(Mood mood) {
      if (this.getMood() != mood) {
         this.entityData.set(MOOD, (byte)mood.ordinal());
      }
   }

   public DragonAction getAction() {
      return DragonAction.byId(this.entityData.get(ACTION));
   }

   public void setAction(DragonAction action, int ticks) {
      this.entityData.set(ACTION, (byte)action.ordinal());
      this.actionTicks = ticks;
   }

   public boolean isRidden() {
      return this.getFirstPassenger() instanceof Player;
   }

   public boolean isPrey(Entity passenger) {
      return !(passenger instanceof Player);
   }

   @Nullable
   public LivingEntity getHeldPrey() {
      if (this.getFirstPassenger() instanceof LivingEntity living && this.isPrey(living)) {
         return living;
      }

      return null;
   }

   public float sizeFactor() {
      return DragonSizes.hitbox(DragonSizes.nameOf((Entity)this));
   }

   public float biteDamage() {
      return (float)(this.getAttributeValue(Attributes.ATTACK_DAMAGE) * Mth.clamp(Math.sqrt((double)this.sizeFactor()), 0.7, 1.6));
   }

   public Vec3 headPoint() {
      float yaw = this.yHeadRot * (float) (Math.PI / 180.0);
      double mf = DragonSizes.mouthForward(this);
      double forward = 10.0 * mf;
      return this.position().add((double)(-Mth.sin(yaw)) * forward, 4.6 * DragonSizes.mouthUp(this), (double)Mth.cos(yaw) * forward);
   }

   public double biteReach(Entity target) {
      return 10.0 * DragonSizes.mouthForward(this) + (double)target.getBbWidth() * 0.5 + 1.5;
   }

   public boolean isMenacing() {
      DragonAction a = this.getAction();
      return this.isBreathingFire()
         || a == DragonAction.ROAR
         || a == DragonAction.WARN
         || a.holding()
         || a == DragonAction.TOSS
         || this.getTarget() != null
         || this.getMood() == Mood.ANGRY;
   }

   public void warn(Entity e) {
      if (!this.level().isClientSide && this.warnCooldown <= 0 && !this.isAsleep()) {
         this.warnCooldown = 50;
         this.mind().lookAt(e, 60);
         this.getLookControl().setLookAt(e, 10.0F, 40.0F);
         if (this.getAction() == DragonAction.NONE) {
            this.setAction(DragonAction.WARN, 34);
         }

         this.playSound(SoundEvents.POLAR_BEAR_WARNING, 2.5F, 0.42F + this.random.nextFloat() * 0.08F);
         this.gameEvent(GameEvent.ENTITY_ROAR);
      }
   }

   public void riderRoar() {
      if (!this.level().isClientSide && !this.isBreathingFire() && this.getAction() != DragonAction.ROAR) {
         this.roar();
      }
   }

   public void roar() {
      if (!this.level().isClientSide) {
         this.setAction(DragonAction.ROAR, 50);
         this.playSound(SoundEvents.ENDER_DRAGON_GROWL, 4.0F, 0.75F + this.random.nextFloat() * 0.15F);

         for (CaraxesEntity other : this.level().getEntitiesOfClass(CaraxesEntity.class, this.getBoundingBox().inflate(48.0), o -> o != this)) {
            other.mind().onSound(this.getEyePosition(), 0.45F);
         }
      }
   }

   @Override
   public void playSound(SoundEvent sound, float volume, float pitch) {
      this.level().playSound(null, this.getX(), this.getY() + 3.0, this.getZ(), sound, this.getSoundSource(), volume, pitch);
   }

   public void breatheFire(int ticks) {
      this.breatheFire(ticks, null);
   }

   public void breatheFire(int ticks, @Nullable Entity at) {
      if (!this.level().isClientSide && !this.isRidden() && !this.isAsleep()) {
         this.aiFireTicks = ticks + 12;
         this.aiFireAim = at;
         this.setBreathingFire(true);
      }
   }

   private void aimFire(Entity at) {
      Vec3 to = at.getBoundingBox().getCenter().subtract(this.fireOrigin());
      double flat = Math.sqrt(to.x * to.x + to.z * to.z);
      if (!(flat < 0.001)) {
         float headYaw = (float)(Mth.atan2(to.z, to.x) * (180.0 / Math.PI)) - 90.0F;
         float max = (float)this.getMaxHeadYRot();
         float off = Mth.clamp(Mth.wrapDegrees(headYaw - this.yBodyRot), -max, max);
         this.setYHeadRot(this.yBodyRot + off);
         this.setXRot(Mth.clamp((float)(-Mth.atan2(to.y, flat) * (180.0 / Math.PI)), -40.0F, 75.0F));
      }
   }

   public Vec3 fireOrigin() {
      float yaw = this.yBodyRot * (float) (Math.PI / 180.0);
      Vec3 fwd = new Vec3((double)(-Mth.sin(yaw)), 0.0, (double)Mth.cos(yaw));
      return this.position().add(fwd.scale(8.0 * DragonSizes.mouthForward(this))).add(0.0, 4.3 * DragonSizes.mouthUp(this), 0.0);
   }

   public boolean fireCanReach(Entity e) {
      double d = e.getBoundingBox().getCenter().distanceTo(this.fireOrigin());
      double neck = 7.0 * DragonSizes.mouthForward(this);
      return d > neck + 1.5 && d < neck + CaraxesConfig.fireRange() * FireBreath.style(this).range() * 0.8;
   }

   public void stopFire() {
      this.aiFireTicks = 0;
      this.aiFireAim = null;
      if (!this.isRidden() && this.isBreathingFire()) {
         this.setBreathingFire(false);
      }
   }

   public void stretch() {
      this.level().broadcastEntityEvent(this, (byte)60);
   }

   public void sniff() {
      this.level().broadcastEntityEvent(this, (byte)61);
   }

   private void tickMind() {
      if (this.aiFireTicks > 0 && --this.aiFireTicks == 0 && !this.isRidden()) {
         this.setBreathingFire(false);
      }

      if (this.aiFireTicks > 0 && !this.isRidden() && (this.aiFireAim == null || this.aiFireAim.isAlive())) {
         if (this.aiFireAim != null) {
            this.aimFire(this.aiFireAim);
         }
      } else {
         this.aiFireAim = null;
      }

      if (this.actionTicks > 0 && --this.actionTicks == 0) {
         this.entityData.set(ACTION, (byte)0);
      }

      if (this.aiLandCooldown > 0) {
         this.aiLandCooldown--;
      }

      if (this.warnCooldown > 0) {
         this.warnCooldown--;
      }

      if (this.isAsleep()) {
         this.sleptTicks++;
      } else if (this.sleptTicks > 0) {
         if (this.sleptTicks > 200) {
            this.stretch();
         }

         this.sleptTicks = 0;
      }

      if (!this.getAction().holding() && this.getAction() != DragonAction.TOSS) {
         for (Entity e : this.getPassengers()) {
            if (this.isPrey(e)) {
               e.stopRiding();
            }
         }
      }

      if (!this.isNoAi() && !this.debugDrive && this.isAlive()) {
         this.mind().tick();
         if (this.isRidden()) {
            this.mind().onRidden();
         }

         if (this.disturbCooldown > 0) {
            this.disturbCooldown--;
         } else if (this.tickCount % 10 == 0 && (this.isAsleep() || this.mind().activity() == Activity.REST) && !this.isVehicle()) {
            Player near = this.playerNear(4.5 + (double)this.getBbWidth() * 0.5, 2.5);
            if (near != null && !near.isCreative()) {
               this.disturbCooldown = 160;
               if (this.isAsleep() && this.random.nextFloat() < 0.6F) {
                  this.wakeUp(400);
               }

               this.mind().onDisturbed(near);
            }
         }
      }
   }

   public boolean travelTo(Vec3 pos, double speed, CaraxesEntity.Urgency urgency) {
      if (this.isRidden() || this.level().isClientSide) {
         return false;
      } else if (this.isFlying()) {
         this.aiKeepAir = false;
         if (this.aiFlightTarget == null || this.aiFlightTarget.distanceToSqr(pos) > 9.0) {
            this.aiFlightTarget = this.landingSpotNear(pos, 10);
            this.aiFlightTicks = Math.min(this.aiFlightTicks, 600);
         }

         return true;
      } else if (this.isPreparingTakeoff()) {
         return this.aiTakeoff;
      } else {
         double dx = pos.x - this.getX();
         double dz = pos.z - this.getZ();
         double dist = Math.sqrt(dx * dx + dz * dz);
         PathNavigation nav = this.getNavigation();
         double slack = Math.max(1.5, dist * 0.12);
         if (this.travelGoal != null && this.travelGoal.distanceToSqr(pos) < slack * slack) {
            if (nav.isInProgress() && this.tickCount - this.travelTick < 80) {
               nav.setSpeedModifier(speed);
               return true;
            }

            if (this.tickCount - this.travelTick < 20) {
               return nav.isInProgress();
            }
         }

         this.travelGoal = pos;
         this.travelTick = this.tickCount;
         boolean chase = urgency == CaraxesEntity.Urgency.CHASE;
         boolean mayFly = this.wantsToFly() && !this.isLeashed() && (this.aiLandCooldown <= 0 || urgency == CaraxesEntity.Urgency.URGENT || chase || dist > 96.0);
         if (mayFly && dist > urgency.flyBeyond * 1.5) {
            this.startAiFlight(this.landingSpotNear(pos, 10));
            if (this.isPreparingTakeoff()) {
               return true;
            }
         }

         Path path = nav.createPath(BlockPos.containing(pos), 1);
         if (path != null) {
            Node end = path.getEndNode();
            double left = end == null ? dist : Math.sqrt((double)end.distanceToSqr(BlockPos.containing(pos)));
            boolean reaches = path.canReach() || left < 3.0;
            boolean detour = (double)path.getNodeCount() > dist * 2.5 + 16.0;
            boolean cliff = !reaches && Math.abs(pos.y - this.getY()) > 5.0;
            if (mayFly && dist > 12.0 && (!reaches && (left > 10.0 || cliff) || !chase && (dist > urgency.flyBeyond || detour && dist > 24.0))) {
               this.startAiFlight(this.landingSpotNear(pos, 10));
               if (this.isPreparingTakeoff()) {
                  return true;
               }
            }

            return nav.moveTo(path, speed);
         } else if (mayFly && dist > (chase ? 24.0 : 10.0)) {
            this.startAiFlight(this.landingSpotNear(pos, 10));
            return this.isPreparingTakeoff();
         } else {
            return false;
         }
      }
   }

   public void flyAlong(Vec3 pos) {
      if (this.isFlying() && !this.isRidden()) {
         this.aiFlightTarget = pos;
         this.aiKeepAir = true;
         this.aiFlightTicks = 0;
      } else if (this.onGround() && !this.isPreparingTakeoff() && this.wantsToFly()) {
         this.startAiFlight(pos);
         this.aiKeepAir = true;
      }
   }

   public void landSoon() {
      if (this.isFlying() && !this.isRidden()) {
         this.aiKeepAir = false;
         Vec3 ahead = this.position().add(this.getDeltaMovement().multiply(20.0, 0.0, 20.0));
         this.aiFlightTarget = this.landingSpotNear(ahead, 14);
         this.aiFlightTicks = Math.max(this.aiFlightTicks, 0);
      }
   }

   public void stopTravel() {
      this.getNavigation().stop();
      this.travelGoal = null;
   }

   public boolean isTravelling() {
      return this.getNavigation().isInProgress() || this.isPreparingTakeoff() || this.isFlying() && this.aiFlightTarget != null;
   }

   public boolean landedRecently() {
      return this.aiLandCooldown > 0;
   }

   public Vec3 landingSpotNear(Vec3 pos, int radius) {
      Vec3 spot = this.findLandingSpot(pos, radius);
      return spot != null ? spot : pos;
   }

   @Nullable
   public Vec3 findLandingSpot(Vec3 pos, int radius) {
      Level lvl = this.level();
      Vec3 best = null;
      double bestScore = Double.MAX_VALUE;
      double half = (double)this.getBbWidth() * 0.5;

      for (int i = 0; i < 25; i++) {
         double ox = 0.0;
         double oz = 0.0;
         if (i > 0) {
            double ring = (double)radius * (i <= 8 ? 0.35 : (i <= 16 ? 0.7 : 1.0));
            double ang = (double)i * 0.785398 + (i > 8 ? 0.39 : 0.0);
            ox = Math.cos(ang) * ring;
            oz = Math.sin(ang) * ring;
         }

         int x = Mth.floor(pos.x + ox);
         int z = Mth.floor(pos.z + oz);
         if (lvl.hasChunkAt(new BlockPos(x, 0, z))) {
            int y = lvl.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (y > lvl.getMinBuildHeight() + 1) {
               BlockPos ground = new BlockPos(x, y - 1, z);
               BlockState gs = lvl.getBlockState(ground);
               if (lvl.getFluidState(ground).isEmpty()
                  && lvl.getFluidState(ground.above()).isEmpty()
                  && !gs.is(BlockTags.LEAVES)
                  && !gs.getCollisionShape(lvl, ground).isEmpty()) {
                  boolean level = true;

                  for (int c = 0; c < 4 && level; c++) {
                     int cx = Mth.floor((double)x + 0.5 + (c < 2 ? -half : half));
                     int cz = Mth.floor((double)z + 0.5 + (c % 2 == 0 ? -half : half));
                     int cy = lvl.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
                     level = Math.abs(cy - y) <= 2;
                  }

                  if (level) {
                     AABB room = this.getBoundingBox()
                        .move((double)x + 0.5 - this.getX(), (double)y + 0.05 - this.getY(), (double)z + 0.5 - this.getZ())
                        .deflate(0.25, 0.0, 0.25);
                     if (lvl.noCollision(this, room)) {
                        double score = Math.sqrt(ox * ox + oz * oz) + Math.abs((double)y - pos.y) * 0.5;
                        if (score < bestScore) {
                           bestScore = score;
                           best = new Vec3((double)x + 0.5, (double)y, (double)z + 0.5);
                           if (i == 0) {
                              break;
                           }
                        }
                     }
                  }
               }
            }
         }
      }

      return best;
   }

   @Override
   public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
      float yaw = this.yBodyRot * (float) (Math.PI / 180.0);
      double sx = (double)Mth.cos(yaw);
      double sz = (double)Mth.sin(yaw);

      double reach = 2.5;
      if (this.partBoxes != null) {
         for (AABB b : this.partBoxes) {
            reach = Math.max(reach, Math.max(Math.abs(b.maxX - this.getX()), Math.abs(b.minX - this.getX())));
            reach = Math.max(reach, Math.max(Math.abs(b.maxZ - this.getZ()), Math.abs(b.minZ - this.getZ())));
         }
         reach = Math.min(reach, this.getBbWidth() * 0.5 + 12.0);
      }
      double torso = this.getBbWidth() * 0.5;
      for (double dist : new double[]{torso + 1.2, torso + 2.5, torso + 4.0, reach + 1.0, 4.5, 3.5, 2.5}) {
         for (int side : new int[]{1, -1}) {
            double x = this.getX() + sx * dist * (double)side;
            double z = this.getZ() + sz * dist * (double)side;

            for (int dy = 1; dy >= -2; dy--) {
               BlockPos pos = BlockPos.containing(x, this.getY() + (double)dy, z);
               Vec3 spot = DismountHelper.findSafeDismountLocation(passenger.getType(), this.level(), pos, true);
               if (spot != null) {
                  return spot;
               }
            }
         }
      }

      return super.getDismountLocationForPassenger(passenger);
   }

   @Override
   public boolean isImmobile() {
      return super.isImmobile() || this.isVehicle() && this.getControllingPassenger() != null;
   }

   @Override
   protected void tickRidden(Player player, Vec3 input) {
      super.tickRidden(player, input);
      float turn = Mth.wrapDegrees(player.getYRot() - this.getYRot());
      float maxTurn = CaraxesConfig.turnRate() * this.turnRateScale();
      float groundTurn = 8.0F * this.turnRateScale();
      float yaw = this.getYRot() + (this.isFlying() ? Mth.clamp(turn * 0.35F, -maxTurn, maxTurn) : Mth.clamp(turn, -groundTurn, groundTurn));
      float headPitch = this.isFlying() ? Mth.clamp((player.getXRot() - this.flightPitch) * 0.5F, -40.0F, 40.0F) : player.getXRot() * 0.5F;
      this.setRot(yaw, headPitch);
      this.yRotO = this.yBodyRot = this.yHeadRot = this.getYRot();
      if (this.isControlledByLocalInstance() && this.level().isClientSide) {
         if (this.takeoffCooldown > 0) {
            this.takeoffCooldown--;
         }

         boolean power = this.isFlying() && RiderInput.ascend && !this.isExhausted();
         if (power != this.isPowerFlying()) {
            this.setPowerFlight(power);
            CaraxesNetwork.sendPowerFlight(this, power);
         }

         if (this.isPreparingTakeoff()) {
            if (this.isFlying()) {
               this.setPreparingTakeoff(false);
            } else if (++this.prepTicks >= TAKEOFF_TICKS || !this.onGround()) {
               this.launch();
            }
         } else if (!this.isFlying() && RiderInput.ascend && this.takeoffCooldown <= 0) {
            if (this.canTakeOff()) {
               if (this.onGround()) {
                  this.setPreparingTakeoff(true);
                  CaraxesNetwork.sendTakeoffPrep(this);
               } else {
                  this.launch();
               }
            } else if (this.tiredMessageCooldown <= 0) {
               player.displayClientMessage(Component.translatable("message.caraxes.too_tired", this.getDisplayName()), true);
               this.tiredMessageCooldown = 40;
            }
         }
      }
   }

   /** How long the dragon beats its wings on the ground before it lifts off, and how hard it jumps up. */
   public static final int TAKEOFF_TICKS = 9;
   public static final double TAKEOFF_LIFT = 1.15;

   private void launch() {
      this.setPreparingTakeoff(false);
      this.setFlying(true);
      this.setDeltaMovement(this.getDeltaMovement().add(0.0, TAKEOFF_LIFT, 0.0));
      CaraxesNetwork.sendFlight(this, true);
   }

   @Override
   protected Vec3 getRiddenInput(Player player, Vec3 travel) {
      if (this.isPreparingTakeoff()) {
         return Vec3.ZERO;
      } else {
         float strafe = player.xxa * 0.3F;
         float forward = player.zza;
         if (forward <= 0.0F) {
            forward *= 0.3F;
         }

         return new Vec3((double)strafe, 0.0, (double)forward);
      }
   }

   @Override
   protected float getRiddenSpeed(Player player) {
      return (RiderInput.boost ? 0.24F : 0.075F) * this.walkSpeedScale();
   }

   protected float walkSpeedScale() {
      return 1.0F;
   }

   protected double flightSpeedScale() {
      return 1.0;
   }

   protected double agilityScale() {
      return 1.0;
   }

   protected float turnRateScale() {
      return this.chaseTicks > 0 ? 1.8F : 1.0F;
   }

   /** Ticks left of running after something (turns faster meanwhile); set by the combat AI. */
   public int chaseTicks;

   @Override
   public void travel(Vec3 input) {
      if (this.debugDrive && !this.isVehicle() && !this.isFlying()) {
         this.getNavigation().stop();
         this.yBodyRot = this.yHeadRot = this.getYRot();
         this.setSpeed(0.15F);
         input = new Vec3(0.0, 0.0, 1.0);
         this.scramble(input);
         super.travel(input);
      } else if (this.isFlying() && this.isAlive()) {
         if (this.isControlledByLocalInstance()) {
            Vec3 motion = this.getControllingPassenger() instanceof Player p
               ? this.riderFlight(p)
               : (this.aiFlightTarget != null && !this.isExhausted() && !this.isVehicle() ? this.aiFlight(this.aiFlightTarget) : this.riderlessDescent());
            this.setDeltaMovement(motion);
            this.move(MoverType.SELF, motion);
            this.flightTicks++;
            if (this.onGround() && this.flightTicks > 10 && motion.y <= 0.05) {
               this.setFlying(false);
               if (this.level().isClientSide) {
                  CaraxesNetwork.sendFlight(this, false);
               } else if (!this.isVehicle()) {
                  this.aiLandCooldown = 200;
                  this.aiFlightTarget = null;
                  this.aiKeepAir = false;
               }
            }

            this.calculateEntityAnimation(true);
         }
      } else {
         if (this.isAlive() && this.isControlledByLocalInstance() && !this.isInWater()) {
            this.scramble(this.isVehicle() ? input : new Vec3(0.0, 0.0, (double)this.zza));
         }

         super.travel(input);
      }
   }

   private Vec3 riderFlight(Player rider) {
      return FlightControl.riderFlight(
         this.getDeltaMovement(),
         (double)rider.zza,
         (double)rider.xxa,
         rider.getXRot(),
         this.getYRot(),
         RiderInput.ascend,
         RiderInput.descend,
         RiderInput.boost,
         this.getStamina() / 100.0F,
         this.isExhausted(),
         FlightControl.groundDistance(this.level(), this.getX(), this.getY(), this.getZ()),
         this.flightState,
         this.flightSpeedScale(),
         this.agilityScale()
      );
   }

   private Vec3 riderlessDescent() {
      return FlightControl.riderlessDescent(this.getDeltaMovement(), FlightControl.groundDistance(this.level(), this.getX(), this.getY(), this.getZ()));
   }

   @Override
   public void addAdditionalSaveData(CompoundTag tag) {
      super.addAdditionalSaveData(tag);
      if (!this.getPreviewAnimation().isEmpty()) {
         tag.putString("PreviewAnimation", this.getPreviewAnimation());
      }

      if (this.getOwnerUUID() != null) {
         tag.putUUID("Owner", this.getOwnerUUID());
      }

      tag.putBoolean("Flying", this.isFlying());
      tag.putFloat("Stamina", this.getStamina());
      tag.putBoolean("Exhausted", this.isExhausted());
      tag.putByte("Command", (byte)this.getCommand().ordinal());
      tag.put("Mind", this.mind().save());
   }

   @Override
   public void readAdditionalSaveData(CompoundTag tag) {
      super.readAdditionalSaveData(tag);
      this.setPreviewAnimation(tag.getString("PreviewAnimation"));
      if (tag.hasUUID("Owner")) {
         this.setOwnerUUID(tag.getUUID("Owner"));
      }

      if (tag.getBoolean("Flying")) {
         this.setFlying(true);
      }

      if (tag.contains("Stamina")) {
         this.setStamina(tag.getFloat("Stamina"));
      }

      this.setExhausted(tag.getBoolean("Exhausted"));
      this.entityData.set(COMMAND, tag.getByte("Command"));
      if (tag.contains("Mind")) {
         this.mind().load(tag.getCompound("Mind"));
      }
   }

   @Override
   public int getMaxHeadYRot() {
      return 34;
   }

   @Override
   public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
      return false;
   }

   @Override
   public boolean removeWhenFarAway(double distance) {
      return false;
   }

   @Override
   public AABB getBoundingBoxForCulling() {
      return this.getBoundingBox().inflate(38.0, 0.0, 38.0).expandTowards(0.0, 40.0, 0.0).expandTowards(0.0, -24.0, 0.0);
   }

   @Override
   public boolean shouldRenderAtSqrDistance(double distanceSq) {
      double range = 256.0 * getViewScale();
      return distanceSq < range * range;
   }

   static final class SleepGoal extends Goal {
      private final CaraxesEntity dragon;
      private int checkTimer;

      SleepGoal(CaraxesEntity dragon) {
         this.dragon = dragon;
         this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
      }

      private boolean calm() {
         Activity a = this.dragon.mind().activity();
         return this.dragon.mind().canRest() && (a == Activity.REST || a == Activity.IDLE || a == Activity.STAY || a == Activity.WANDER);
      }

      @Override
      public boolean canUse() {
         return this.dragon.getRandom().nextInt(reducedTickDelay(80)) == 0
            && this.dragon.canSleepNow()
            && this.calm()
            && this.dragon.playerNear(10.0, 10.0) == null;
      }

      @Override
      public boolean canContinueToUse() {
         if (!this.dragon.canSleepNow() || this.dragon.mind().activity() == Activity.COMBAT || this.dragon.mind().isFleeing()) {
            return false;
         } else if (--this.checkTimer <= 0) {
            this.checkTimer = 5;
            Player near = this.dragon.playerNear(3.5, 2.0);
            if (near != null) {
               this.dragon.mind().onDisturbed(near);
               return false;
            } else {
               return true;
            }
         } else {
            return true;
         }
      }

      @Override
      public void start() {
         this.checkTimer = 0;
         this.dragon.fallAsleep();
      }

      @Override
      public void stop() {
         this.dragon.wakeUp(600);
      }

      @Override
      public void tick() {
         this.dragon.getNavigation().stop();
      }
   }

   public static enum Urgency {
      CASUAL(64.0),
      NORMAL(40.0),
      URGENT(22.0),
      /** Running after prey on the ground: only takes to the air if it cannot get there on foot. */
      CHASE(1.0E9);

      final double flyBeyond;

      private Urgency(double flyBeyond) {
         this.flyBeyond = flyBeyond;
      }
   }
}
