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
   private static final float CRAWL_SPEED = 0.11F;
   private static final float CRAWL_SPRINT_SPEED = 0.16F;
   public static final double PITCH_PIVOT_UP = 4.5;
   public static final double PITCH_PIVOT_FORWARD = 0.5;
   public Object clientAnimationState;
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
   }

   public static Builder createAttributes() {
      return Mob.createMobAttributes()
         .add(Attributes.MAX_HEALTH, 400.0)
         .add(Attributes.MOVEMENT_SPEED, 0.25)
         .add(Attributes.FOLLOW_RANGE, 48.0)
         .add(Attributes.ARMOR, 10.0)
         .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
         .add(Attributes.ATTACK_DAMAGE, 12.0);
   }

   protected void registerGoals() {
      this.goalSelector.addGoal(0, new FloatGoal(this));
      this.goalSelector.addGoal(1, new CaraxesEntity.SleepGoal(this));
      this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6, 0.02F));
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

         if (this.isPreparingTakeoff() && (++this.serverPrepTicks > TAKEOFF_PREP_TICKS + 40 || !this.isVehicle() || this.isFlying())) {
            this.setPreparingTakeoff(false);
         }
      } else {
         this.tickTakeoffDust();
      }

      FireBreath.tick(this);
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
    * Ground speed while ridden. He is a heavy animal crawling on his hind legs and wing claws: about 3.4 blocks a
    * second, or 5 with the sprint key held (horizontal speed works out to roughly 1.56x this value per tick).
    */
   protected float getRiddenSpeed(Player player) {
      return RiderInput.boost ? CRAWL_SPRINT_SPEED : CRAWL_SPEED;
   }

   public void travel(Vec3 input) {
      if (!this.isFlying() || !this.isAlive()) {
         super.travel(input);
      } else if (this.isControlledByLocalInstance()) {
         Vec3 motion = this.getControllingPassenger() instanceof Player p ? this.riderFlight(p) : this.riderlessDescent();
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
