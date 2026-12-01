package com.bloodwyrm.caraxes.entity;

import com.bloodwyrm.caraxes.config.CaraxesConfig;
import com.bloodwyrm.caraxes.network.CaraxesNetwork;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Entity.MoveFunction;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class CaraxesEntity extends PathfinderMob {
   public static final float HITBOX_WIDTH = 3.5F;
   public static final float HITBOX_HEIGHT = 3.9F;
   private static final EntityDataAccessor<String> PREVIEW_ANIMATION = SynchedEntityData.defineId(CaraxesEntity.class, EntityDataSerializers.STRING);
   private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(CaraxesEntity.class, EntityDataSerializers.OPTIONAL_UUID);
   private static final EntityDataAccessor<Boolean> FLYING = SynchedEntityData.defineId(CaraxesEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Float> STAMINA = SynchedEntityData.defineId(CaraxesEntity.class, EntityDataSerializers.FLOAT);
   private static final EntityDataAccessor<Boolean> FIRE_BREATH = SynchedEntityData.defineId(CaraxesEntity.class, EntityDataSerializers.BOOLEAN);
   public int fireTicks;
   public Vec3 clientMouth;
   public int clientMouthTick;
   private static final EntityDataAccessor<Boolean> EXHAUSTED = SynchedEntityData.defineId(CaraxesEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> ASLEEP = SynchedEntityData.defineId(CaraxesEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> TAKEOFF_PREP = SynchedEntityData.defineId(CaraxesEntity.class, EntityDataSerializers.BOOLEAN);
   /** Ticks Caraxes spends beating his wings on the ground before he lifts off. */
   public static final int TAKEOFF_PREP_TICKS = 48;
   /**
    * A player closer than this to his body or his head wakes him up (sneaking players can get closer).
    * He only falls asleep when nobody is within SLEEP_RADIUS, so someone standing just outside the wake
    * range does not keep waking him.
    */
   private static final double WAKE_RADIUS = 12.0;
   private static final double SNEAK_WAKE_RADIUS = 5.0;
   private static final double SLEEP_RADIUS = 16.0;
   /** Resting head position, blocks in front of the body origin. */
   private static final double HEAD_FORWARD = 12.0;
   public static final float MAX_STAMINA = 100.0F;
   public static final float RECOVERED_STAMINA = 30.0F;
   public static final float TAKEOFF_STAMINA = 12.0F;
   public static final Set<Item> RAW_MEAT = Set.of(Items.BEEF, Items.PORKCHOP, Items.MUTTON, Items.CHICKEN, Items.RABBIT);
   /**
    * Saddle point on top of the torso, just behind the wing shoulders (model z = +2 px, y = 42.75 px, scale 2).
    * The ground poses lower the body by 9 px, flight keeps it at rest height. The value passed to positionRider
    * is the back surface minus the player's sitting depth (0.27). The client replaces these with the animated
    * back position every frame (see SeatLocator), so the rider moves with the body.
    */
   public static final double SEAT_FORWARD = -0.25;
   public static final double SEAT_HEIGHT_GROUND = 3.95;
   public static final double SEAT_HEIGHT_FLYING = 5.07;
   public double clientSeatForward = Double.NaN;
   public double clientSeatUp;
   public int clientSeatTick;
   public double clientSeatTime;
   /** Client: how far each tail segment is lifted (degrees) to keep it on top of the terrain. */
   public final float[] clientTailLift = new float[5];
   public double clientTailTime = -1.0;
   private static final float CRAWL_SPEED = 0.15F;
   private static final float CRAWL_SPRINT_SPEED = 0.24F;
   /** Walls he can scramble up (above what he simply steps onto), in blocks. */
   public static final double MAX_CLIMB = 4.2;
   private static final double CLIMB_RISE = 0.32;
   /** Set by CaraxesNavigation while it plans a path, so the planner knows how high he can climb. */
   boolean planningPath;
   private int climbTicks;
   private double climbTopY;
   private int crushCooldown;
   /** Where he is flying to on his own (no rider), or null. */
   @Nullable
   private Vec3 aiFlightTarget;
   private boolean aiTakeoff;
   private int aiFlightTicks;
   private int aiAirBlocked;
   /** Which way he slides round an obstacle dead ahead (kept until it clears, so he does not dither). */
   private double sidestepDir = 1.0;
   private int sidestepTicks;
   private int stuckTicks;
   private double stuckX;
   private double stuckZ;
   public static final double PITCH_PIVOT_UP = 4.5;
   public static final double PITCH_PIVOT_FORWARD = 0.5;
   public Object clientAnimationState;
   /** Dev tests only: walk straight ahead as if a rider held forward. */
   public boolean debugDrive;
   /** Dev tests only: no wandering of his own. */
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

   public CaraxesEntity(EntityType<? extends PathfinderMob> type, Level level) {
      super(type, level);
      // He climbs up to two blocks (a two-block wall or ledge) without jumping; the client hides the step-up.
      this.setMaxUpStep(2.1F);
      this.xpReward = 50;
      this.moveControl = new CaraxesMoveControl(this);
      this.setPathfindingMalus(net.minecraft.world.level.pathfinder.BlockPathTypes.WATER, 8.0F);
      this.setPathfindingMalus(net.minecraft.world.level.pathfinder.BlockPathTypes.LEAVES, 4.0F);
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

   protected void registerGoals() {
      this.goalSelector.addGoal(0, new FloatGoal(this));
      this.goalSelector.addGoal(1, new CaraxesEntity.SleepGoal(this));
      this.goalSelector.addGoal(5, new DragonWanderGoal(this));
      this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 24.0F));
      this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
   }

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
   }

   public boolean isAsleep() {
      return (Boolean)this.entityData.get(ASLEEP);
   }

   private void setAsleep(boolean value) {
      this.entityData.set(ASLEEP, value);
   }

   /** Wakes him up and keeps him awake for a while. */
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

   private boolean isPlayerNear(double radius, double sneakRadius) {
      float yaw = this.yBodyRot * (float) (Math.PI / 180.0);
      double headX = this.getX() - (double)Mth.sin(yaw) * HEAD_FORWARD;
      double headZ = this.getZ() + (double)Mth.cos(yaw) * HEAD_FORWARD;
      return this.isPlayerNear(this.getX(), this.getZ(), radius, sneakRadius) || this.isPlayerNear(headX, headZ, radius, sneakRadius);
   }

   private boolean isPlayerNear(double x, double z, double radius, double sneakRadius) {
      double y = this.getY() + 2.0;
      double sneakSq = sneakRadius * sneakRadius;
      return this.level()
            .getNearestPlayer(
               x, y, z, radius, e -> e instanceof Player p && !p.isSpectator() && (!p.isCrouching() || p.distanceToSqr(x, y, z) < sneakSq)
            )
         != null;
   }

   public boolean isPreparingTakeoff() {
      return (Boolean)this.entityData.get(TAKEOFF_PREP);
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
      return (Float)this.entityData.get(STAMINA);
   }

   public void setStamina(float value) {
      this.entityData.set(STAMINA, Mth.clamp(value, 0.0F, 100.0F));
   }

   public boolean isExhausted() {
      return (Boolean)this.entityData.get(EXHAUSTED);
   }

   private void setExhausted(boolean value) {
      this.entityData.set(EXHAUSTED, value);
   }

   public boolean canTakeOff() {
      return !this.isExhausted() && this.getStamina() >= 12.0F;
   }

   public void tick() {
      super.tick();
      if (this.tiredMessageCooldown > 0) {
         this.tiredMessageCooldown--;
      }

      this.updateAttitude();
      if (!this.level().isClientSide) {
         this.tickStamina();
         if (this.sleepCooldown > 0) {
            this.sleepCooldown--;
         }

         if (this.isPreparingTakeoff()) {
            ++this.serverPrepTicks;
            if (this.aiTakeoff) {
               this.getNavigation().stop();
               if (this.isVehicle() || this.isFlying()) {
                  this.aiTakeoff = false;
                  this.setPreparingTakeoff(false);
               } else if (this.serverPrepTicks >= TAKEOFF_PREP_TICKS) {
                  this.aiTakeoff = false;
                  this.setPreparingTakeoff(false);
                  this.setFlying(true);
                  this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.6, 0.0));
               }
            } else if (this.serverPrepTicks > TAKEOFF_PREP_TICKS + 40 || !this.isVehicle() || this.isFlying()) {
               this.setPreparingTakeoff(false);
            }
         }

         if (this.aiFlightTarget != null && !this.isFlying() && !this.isPreparingTakeoff()) {
            this.aiFlightTarget = null;
         }

         this.checkStuck();
         if (--this.crushCooldown <= 0) {
            this.crushCooldown = 2;
            this.crushFoliage();
         }
      } else {
         this.tickTakeoffDust();
      }

      FireBreath.tick(this);
   }

   @Override
   public float getStepHeight() {
      // the path planner may route him up walls he scrambles up; real collisions only step 2 blocks
      return this.planningPath ? (float)MAX_CLIMB : super.getStepHeight();
   }

   @Override
   public int getMaxFallDistance() {
      return 6;
   }

   @Override
   protected net.minecraft.world.entity.ai.navigation.PathNavigation createNavigation(Level level) {
      return new CaraxesNavigation(this, level);
   }

   /**
    * Server: walking somewhere but not getting anywhere. After a second and a half he tries climbing whatever is
    * in front of him even if it is narrow; after three seconds he gives up on the route and flies to where he was
    * going if he can, otherwise drops the route so his goals choose again.
    */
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
         if (goal != null && this.wantsToFly() && goal.distSqr(this.blockPosition()) > 64.0) {
            this.startAiFlight(Vec3.atBottomCenterOf(goal));
         }
      }
   }

   /** True while he is heaving himself up a wall. */
   public boolean isClimbing() {
      return this.climbTicks > 0;
   }

   /** Whether he is rested enough to fly somewhere on his own. */
   public boolean wantsToFly() {
      return this.canTakeOff() && this.getStamina() > 55.0F && !this.isInWaterOrBubble();
   }

   /**
    * Heads for a spot on his own: walks if there is a route (climbing included), otherwise takes off and flies
    * there when allowed. Returns false if he can do neither.
    */
   public boolean goTo(Vec3 pos, double speed, boolean allowFlight) {
      net.minecraft.world.level.pathfinder.Path path = this.getNavigation().createPath(BlockPos.containing(pos), 1);
      if (path != null && path.canReach()) {
         return this.getNavigation().moveTo(path, speed);
      } else if (allowFlight && pos.distanceTo(this.position()) > 12.0 && this.wantsToFly()) {
         this.startAiFlight(pos);
         return this.isPreparingTakeoff();
      } else {
         return false;
      }
   }

   /** Beats his wings, takes off and flies to the target on his own, landing there. */
   public void startAiFlight(Vec3 target) {
      if (!this.level().isClientSide
         && this.onGround()
         && this.canTakeOff()
         && !this.isVehicle()
         && !this.isFlying()
         && !this.isPreparingTakeoff()
         && this.level() instanceof net.minecraft.server.level.ServerLevel server
         && server.isPositionEntityTicking(BlockPos.containing(target.x, this.getY(), target.z))
         && server.isPositionEntityTicking(BlockPos.containing(target.x * 1.15 - this.getX() * 0.15, this.getY(), target.z * 1.15 - this.getZ() * 0.15))) {
         this.aiFlightTarget = target;
         this.aiFlightTicks = 0;
         this.aiAirBlocked = 0;
         this.getNavigation().stop();
         this.setPreparingTakeoff(true);
         this.aiTakeoff = true;
      }
   }

   /**
    * Pushes through foliage: leaves he walks or flies into are crushed (needs the mobGriefing gamerule), so a
    * forest does not trap him. Server only.
    */
   private void crushFoliage() {
      if (this.isAsleep() || !net.minecraftforge.event.ForgeEventFactory.getMobGriefingEvent(this.level(), this)) {
         return;
      }

      double mx = this.getX() - this.xo;
      double mz = this.getZ() - this.zo;
      boolean moving = mx * mx + mz * mz > 1.0E-4 || this.isFlying() || this.horizontalCollision || this.isPreparingTakeoff();
      if (moving) {
         AABB box = this.getBoundingBox().inflate(0.6, 0.3, 0.6).expandTowards(mx * 4.0, 0.0, mz * 4.0);
         int broken = 0;

         for (BlockPos pos : BlockPos.betweenClosed(
            Mth.floor(box.minX), Mth.floor(box.minY), Mth.floor(box.minZ), Mth.floor(box.maxX), Mth.floor(box.maxY), Mth.floor(box.maxZ)
         )) {
            if (this.level().getBlockState(pos).is(net.minecraft.tags.BlockTags.LEAVES)) {
               this.level().destroyBlock(pos, broken < 4, this);
               if (++broken >= 40) {
                  break;
               }
            }
         }
      }
   }

   /**
    * Walls higher than his step but no more than MAX_CLIMB blocks: once he walks into one he heaves himself up it
    * (claws on the top, the body following) instead of stopping. Runs wherever his movement is simulated, so it
    * works ridden (client) and on his own (server).
    */
   private void scramble(Vec3 input) {
      if (this.sidestepTicks > 0) {
         this.sidestepTicks--;
      }

      if (this.climbTicks > 0) {
         this.climbTicks--;
         if (this.getY() < this.climbTopY + 0.05 && (this.horizontalCollision || this.climbTicks > 24)) {
            Vec3 dm = this.getDeltaMovement();
            this.setDeltaMovement(dm.x, Math.max(dm.y, CLIMB_RISE), dm.z);
         } else {
            this.climbTicks = 0;
         }
      } else if (this.onGround() && this.horizontalCollision && input.z > 0.01) {
         double top = this.wallTopAhead(this.stuckTicks > 30 ? 1 : 3);
         double h = top - this.getY();
         if (!Double.isNaN(top) && h > (double)this.maxUpStep() && h <= MAX_CLIMB) {
            this.climbTopY = top;
            this.climbTicks = 30;
            Vec3 dm = this.getDeltaMovement();
            this.setDeltaMovement(dm.x, CLIMB_RISE, dm.z);
         } else {
            this.sidestep();
         }
      }
   }

   /**
    * Blocked by something that only covers one side of him (a tree trunk, a corner, a boulder): slide round it
    * towards the open side instead of pushing into it.
    */
   private void sidestep() {
      float yaw = this.getYRot() * (float)(Math.PI / 180.0);
      double fx = (double)(-Mth.sin(yaw));
      double fz = (double)Mth.cos(yaw);
      double lx = (double)Mth.cos(yaw);
      double lz = (double)Mth.sin(yaw);
      double reach = (double)this.getBbWidth() / 2.0 + 0.5;
      int y0 = Mth.floor(this.getY() + 0.01);
      int left = 0;
      int right = 0;
      BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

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
            // dead centre (or already committed): keep going round the same side
            dir = this.sidestepDir;
         }

         this.sidestepDir = dir;
         this.sidestepTicks = 10;
         Vec3 dm = this.getDeltaMovement();
         this.setDeltaMovement(dm.x + lx * dir * 0.09, dm.y, dm.z + lz * dir * 0.09);
      }
   }

   /** Solid for walking purposes: leaves do not count while he can crush them. */
   private boolean blocks(BlockPos pos) {
      net.minecraft.world.level.block.state.BlockState state = this.level().getBlockState(pos);
      if (state.is(net.minecraft.tags.BlockTags.LEAVES) && net.minecraftforge.event.ForgeEventFactory.getMobGriefingEvent(this.level(), this)) {
         return false;
      }

      return !state.getCollisionShape(this.level(), pos).isEmpty();
   }

   /**
    * Top of the wall just in front of him (highest of three columns across his width), or NaN if there is no wall
    * or no room for him on top of it.
    */
   private double wallTopAhead(int minColumns) {
      float yaw = this.getYRot() * (float)(Math.PI / 180.0);
      double fx = (double)(-Mth.sin(yaw));
      double fz = (double)Mth.cos(yaw);
      double lx = (double)Mth.cos(yaw);
      double lz = (double)Mth.sin(yaw);
      double reach = (double)this.getBbWidth() / 2.0 + 0.6;
      int y0 = Mth.floor(this.getY() + 0.01);
      double best = Double.NaN;
      int walls = 0;
      BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

      for (double side : new double[]{-1.4, -0.7, 0.0, 0.7, 1.4}) {
         int bx = Mth.floor(this.getX() + fx * reach + lx * side);
         int bz = Mth.floor(this.getZ() + fz * reach + lz * side);
         int y = y0;
         if (!this.solid(pos.set(bx, y, bz))) {
            if (!this.solid(pos.set(bx, y + 1, bz))) {
               continue;
            }

            y++;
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
         double top = (double)(y - 1) + this.level().getBlockState(below).getCollisionShape(this.level(), below).max(net.minecraft.core.Direction.Axis.Y);
         best = Double.isNaN(best) ? top : Math.max(best, top);
         walls++;
      }

      // a lone pillar or trunk is something to walk round, not climb (unless he has been stuck on it a while)
      return walls >= minColumns ? best : Double.NaN;
   }

   private boolean solid(BlockPos pos) {
      return this.blocks(pos);
   }

   /** Flying on his own: cruise a safe height above the terrain towards the target, then come down onto it. */
   private Vec3 aiFlight(Vec3 target) {
      Vec3 cur = this.getDeltaMovement();
      double dx = target.x - this.getX();
      double dz = target.z - this.getZ();
      double hd = Math.sqrt(dx * dx + dz * dz);
      float gd = FlightControl.groundDistance(this.level(), this.getX(), this.getY(), this.getZ());
      double groundY = this.getY() - (double)gd;
      double ux = hd > 1.0E-3 ? dx / hd : 0.0;
      double uz = hd > 1.0E-3 ? dz / hd : 0.0;

      for (double ahead : new double[]{8.0, 16.0, 26.0}) {
         if (ahead < hd + 4.0) {
            int ax = Mth.floor(this.getX() + ux * ahead);
            int az = Mth.floor(this.getZ() + uz * ahead);
            groundY = Math.max(groundY, (double)this.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, ax, az));
         }
      }

      // blocked in the air (a trunk, a cliff face): climb over it, and give up on the target if it goes on
      if (this.horizontalCollision) {
         this.aiAirBlocked++;
      } else {
         this.aiAirBlocked = Math.max(0, this.aiAirBlocked - 2);
      }

      if (this.aiAirBlocked > 60) {
         this.aiFlightTicks = Math.max(this.aiFlightTicks, 1201);
      }

      boolean arriving = hd < 7.0 || this.aiFlightTicks > 1200;
      double cruise = CaraxesConfig.cruiseSpeed() * 0.6;
      double speed = arriving ? Math.min(cruise, 0.06 + hd * 0.05) : Math.min(cruise, 0.25 + hd * 0.04);
      double alt = arriving ? -2.0 : Mth.clamp(hd * 0.3, 6.0, 16.0);
      double vy = Mth.clamp((groundY + alt - this.getY()) * 0.06, arriving ? -0.45 : -0.3, 0.45);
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
      return (Boolean)this.entityData.get(FIRE_BREATH);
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
            rider.displayClientMessage(Component.translatable("message.caraxes.exhausted"), true);
         }
      } else if (this.isExhausted() && after >= 30.0F) {
         this.setExhausted(false);
      }
   }

   public String getPreviewAnimation() {
      return (String)this.entityData.get(PREVIEW_ANIMATION);
   }

   public void setPreviewAnimation(String name) {
      this.entityData.set(PREVIEW_ANIMATION, name == null ? "" : name);
   }

   public boolean isTame() {
      return ((Optional)this.entityData.get(OWNER)).isPresent();
   }

   @Nullable
   public UUID getOwnerUUID() {
      return (UUID)((Optional)this.entityData.get(OWNER)).orElse(null);
   }

   public void setOwnerUUID(@Nullable UUID owner) {
      this.entityData.set(OWNER, Optional.ofNullable(owner));
   }

   public boolean isOwnedBy(Player player) {
      return player.getUUID().equals(this.getOwnerUUID());
   }

   protected InteractionResult mobInteract(Player player, InteractionHand hand) {
      if (!this.level().isClientSide) {
         this.wakeUp(400);
      }

      ItemStack stack = player.getItemInHand(hand);
      boolean meat = RAW_MEAT.contains(stack.getItem());
      if (meat && !this.isTame()) {
         if (!this.level().isClientSide) {
            if (!player.getAbilities().instabuild) {
               stack.shrink(1);
            }

            if (this.random.nextInt(3) == 0) {
               this.setOwnerUUID(player.getUUID());
               this.navigation.stop();
               this.level().broadcastEntityEvent(this, (byte)7);
               player.displayClientMessage(Component.translatable("message.caraxes.tamed"), true);
            } else {
               this.level().broadcastEntityEvent(this, (byte)6);
            }
         }

         return InteractionResult.sidedSuccess(this.level().isClientSide);
      } else if (!meat || !this.isTame() || !(this.getHealth() < this.getMaxHealth()) && !(this.getStamina() < 100.0F)) {
         if (this.isTame() && this.isOwnedBy(player) && !player.isSecondaryUseActive() && !this.isVehicle() && stack.isEmpty()) {
            if (!this.level().isClientSide) {
               this.setPreviewAnimation("");
               this.navigation.stop();
               player.startRiding(this);
            }

            return InteractionResult.sidedSuccess(this.level().isClientSide);
         } else {
            return super.mobInteract(player, hand);
         }
      } else {
         if (!this.level().isClientSide) {
            if (!player.getAbilities().instabuild) {
               stack.shrink(1);
            }

            this.heal(25.0F);
            this.setStamina(this.getStamina() + 30.0F);
            this.level().broadcastEntityEvent(this, (byte)7);
         }

         return InteractionResult.sidedSuccess(this.level().isClientSide);
      }
   }

   public void handleEntityEvent(byte id) {
      if (id != 7 && id != 6) {
         super.handleEntityEvent(id);
      } else {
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
      }
   }

   public boolean hurt(DamageSource source, float amount) {
      boolean hurt = super.hurt(source, amount);
      if (hurt && !this.level().isClientSide) {
         this.wakeUp(1200);
      }

      return hurt;
   }

   /** Dust blown up from the ground by the wing beats before take-off (client only, cosmetic). */
   private void tickTakeoffDust() {
      if (!this.isPreparingTakeoff()) {
         this.clientPrepAge = 0;
      } else if (++this.clientPrepAge > 8 && this.onGround()) {
         float yaw = this.yBodyRot * (float) (Math.PI / 180.0);
         double sx = (double)Mth.cos(yaw);
         double sz = (double)Mth.sin(yaw);

         for (int i = 0; i < 3; i++) {
            double side = this.random.nextBoolean() ? 1.0 : -1.0;
            double dist = 3.0 + this.random.nextDouble() * 7.0;
            double x = this.getX() + sx * dist * side + (this.random.nextDouble() - 0.5) * 3.0;
            double z = this.getZ() + sz * dist * side + (this.random.nextDouble() - 0.5) * 3.0;
            this.level()
               .addParticle(
                  ParticleTypes.CLOUD, x, this.getY() + 0.2, z, sx * side * 0.18, 0.02 + this.random.nextDouble() * 0.04, sz * side * 0.18
               );
         }
      }
   }

   public boolean isFlying() {
      return (Boolean)this.entityData.get(FLYING);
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
   public LivingEntity getControllingPassenger() {
      return this.isTame() && this.getFirstPassenger() instanceof Player p && this.isOwnedBy(p) ? p : null;
   }

   protected boolean canAddPassenger(Entity passenger) {
      return this.getPassengers().isEmpty();
   }

   public double getPassengersRidingOffset() {
      return this.isFlying() ? SEAT_HEIGHT_FLYING : SEAT_HEIGHT_GROUND;
   }

   protected void positionRider(Entity passenger, MoveFunction callback) {
      if (this.hasPassenger(passenger)) {
         double forward = SEAT_FORWARD;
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
      this.attVX = this.attVX + (dx - this.attVX) * 0.5;
      this.attVY = this.attVY + (dy - this.attVY) * 0.5;
      this.attVZ = this.attVZ + (dz - this.attVZ) * 0.5;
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
      this.flightPitch = Mth.clamp(approach(this.flightPitch, targetPitch, 0.3F, 18.0F), -maxUp - 5.0F, maxDown + 5.0F);
      this.flightRoll = Mth.clamp(approach(this.flightRoll, targetRoll, 0.25F, 10.0F), -maxRoll - 5.0F, maxRoll + 5.0F);
   }

   private static float smoothstep(float x) {
      x = Mth.clamp(x, 0.0F, 1.0F);
      return x * x * (3.0F - 2.0F * x);
   }

   private static float approach(float cur, float target, float rate, float maxStep) {
      return cur + Mth.clamp((target - cur) * rate, -maxStep, maxStep);
   }

   public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
      float yaw = this.yBodyRot * (float) (Math.PI / 180.0);
      double sx = (double)Mth.cos(yaw);
      double sz = (double)Mth.sin(yaw);

      for (double dist : new double[]{4.5, 3.5, 2.5}) {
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

   public boolean isImmobile() {
      return super.isImmobile() || this.isVehicle() && this.getControllingPassenger() != null;
   }

   protected void tickRidden(Player player, Vec3 input) {
      super.tickRidden(player, input);
      float turn = Mth.wrapDegrees(player.getYRot() - this.getYRot());
      float maxTurn = CaraxesConfig.turnRate();
      float yaw = this.getYRot() + (this.isFlying() ? Mth.clamp(turn * 0.35F, -maxTurn, maxTurn) : Mth.clamp(turn, -8.0F, 8.0F));
      float headPitch = this.isFlying() ? Mth.clamp((player.getXRot() - this.flightPitch) * 0.5F, -40.0F, 40.0F) : player.getXRot() * 0.5F;
      this.setRot(yaw, headPitch);
      this.yRotO = this.yBodyRot = this.yHeadRot = this.getYRot();
      if (this.isControlledByLocalInstance() && this.level().isClientSide) {
         if (this.takeoffCooldown > 0) {
            this.takeoffCooldown--;
         }

         if (this.isPreparingTakeoff()) {
            if (this.isFlying()) {
               this.setPreparingTakeoff(false);
            } else if (++this.prepTicks >= TAKEOFF_PREP_TICKS || !this.onGround()) {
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
               player.displayClientMessage(Component.translatable("message.caraxes.too_tired"), true);
               this.tiredMessageCooldown = 40;
            }
         }
      }
   }

   private void launch() {
      this.setPreparingTakeoff(false);
      this.setFlying(true);
      this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.6, 0.0));
      CaraxesNetwork.sendFlight(this, true);
   }

   protected Vec3 getRiddenInput(Player player, Vec3 travel) {
      if (this.isPreparingTakeoff()) {
         return Vec3.ZERO;
      }

      float strafe = player.xxa * 0.3F;
      float forward = player.zza;
      if (forward <= 0.0F) {
         forward *= 0.3F;
      }

      return new Vec3((double)strafe, 0.0, (double)forward);
   }

   /**
    * Ground speed while ridden, walking on his hind legs and wing claws: about 6.6 blocks a second, or 10.5 with
    * the sprint key held (horizontal speed works out to roughly 2.2 blocks/second per 0.05 of this value).
    */
   protected float getRiddenSpeed(Player player) {
      return RiderInput.boost ? CRAWL_SPRINT_SPEED : CRAWL_SPEED;
   }

   public void travel(Vec3 input) {
      if (this.debugDrive && !this.isVehicle() && !this.isFlying()) {
         this.getNavigation().stop();
         this.yBodyRot = this.yHeadRot = this.getYRot();
         this.setSpeed(CRAWL_SPEED);
         input = new Vec3(0.0, 0.0, 1.0);
         this.scramble(input);
         super.travel(input);
         return;
      }

      if (!this.isFlying() || !this.isAlive()) {
         if (this.isAlive() && this.isControlledByLocalInstance() && !this.isInWater()) {
            this.scramble(this.isVehicle() ? input : new Vec3(0.0, 0.0, (double)this.zza));
         }

         super.travel(input);
      } else if (this.isControlledByLocalInstance()) {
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
            }
         }

         this.calculateEntityAnimation(true);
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
         this.flightState
      );
   }

   private Vec3 riderlessDescent() {
      return FlightControl.riderlessDescent(this.getDeltaMovement(), FlightControl.groundDistance(this.level(), this.getX(), this.getY(), this.getZ()));
   }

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
   }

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
   }

   /** Sleeps on the ground at night; any player coming close (or hurting him) wakes him up. */
   static final class SleepGoal extends Goal {
      private final CaraxesEntity dragon;
      private int checkTimer;

      SleepGoal(CaraxesEntity dragon) {
         this.dragon = dragon;
         this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
      }

      public boolean canUse() {
         return this.dragon.getRandom().nextInt(reducedTickDelay(80)) == 0
            && this.dragon.canSleepNow()
            && !this.dragon.isPlayerNear(SLEEP_RADIUS, SLEEP_RADIUS);
      }

      public boolean canContinueToUse() {
         if (!this.dragon.canSleepNow()) {
            return false;
         } else if (--this.checkTimer <= 0) {
            this.checkTimer = 5;
            return !this.dragon.isPlayerNear(WAKE_RADIUS, SNEAK_WAKE_RADIUS);
         } else {
            return true;
         }
      }

      public void start() {
         this.checkTimer = 0;
         this.dragon.getNavigation().stop();
         this.dragon.setAsleep(true);
      }

      public void stop() {
         this.dragon.wakeUp(600);
      }

      public void tick() {
         this.dragon.getNavigation().stop();
      }
   }

   public int getMaxHeadYRot() {
      return 34;
   }

   public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
      return false;
   }

   public boolean removeWhenFarAway(double distance) {
      return false;
   }

   public AABB getBoundingBoxForCulling() {
      return this.getBoundingBox().inflate(38.0, 0.0, 38.0).expandTowards(0.0, 40.0, 0.0).expandTowards(0.0, -24.0, 0.0);
   }

   public boolean shouldRenderAtSqrDistance(double distanceSq) {
      double range = 256.0 * getViewScale();
      return distanceSq < range * range;
   }
}
