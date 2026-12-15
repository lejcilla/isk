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
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.ChatFormatting;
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
import net.minecraft.sounds.SoundSource;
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
    /** Client: where the fire jet points this tick (the head turns to it), set while breathing fire. */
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
    /** The rider holds Jump in flight: it beats its wings hard and flies fast, gliding only when it heads down. */
    private static final EntityDataAccessor<Boolean> POWER_FLIGHT = SynchedEntityData.defineId(CaraxesEntity.class, EntityDataSerializers.BOOLEAN);
    /** Entity events for the client: wings stretched after a rest, a sniff, an annoyed snort. */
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
    /** Ticks of fire the dragon's own AI still wants to breathe. */
    public int aiFireTicks;
    /** What the dragon's own fire is aimed at, if anything. */
    @Nullable
    private Entity aiFireAim;
    private int actionTicks;
    /** Client: tick the current {@link DragonAction} started, and the last behaviour event. */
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

    public CaraxesEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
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

    protected void registerGoals() {
        // the mind picks one activity at a time; each goal below only carries out its own one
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
        return (Boolean)this.entityData.get(ASLEEP);
    }

    private void setAsleep(boolean value) {
        this.entityData.set(ASLEEP, value);
    }

    /** Lies down to sleep (used by the rest goal; the night-time sleep goal does the same). */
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

    /** A player close to its body or head; sneaking players have to come closer to be noticed. */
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
                this.serverPrepTicks++;
                if (this.aiTakeoff) {
                    this.getNavigation().stop();
                    if (this.isVehicle() || this.isFlying()) {
                        this.aiTakeoff = false;
                        this.setPreparingTakeoff(false);
                    } else if (this.serverPrepTicks >= 32) {
                        this.aiTakeoff = false;
                        this.setPreparingTakeoff(false);
                        this.setFlying(true);
                        this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.85, 0.0));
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
    }

    public float getStepHeight() {
        return this.planningPath ? 4.2F : super.getStepHeight();
    }

    public int getMaxFallDistance() {
        return 6;
    }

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
                // only worth taking off for a goal that is far, or up/down a cliff it cannot climb
                double far = goal.distSqr(this.blockPosition());
                boolean cliff = Math.abs(goal.getY() - this.getY()) > MAX_CLIMB + 1.0 && far > 64.0;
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
            && server.isPositionEntityTicking(
                BlockPos.containing(target.x * 1.15 - this.getX() * 0.15, this.getY(), target.z * 1.15 - this.getZ() * 0.15)
            )) {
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
                    Mth.floor(box.minX),
                    Mth.floor(box.minY),
                    Mth.floor(box.minZ),
                    Mth.floor(box.maxX),
                    Mth.floor(box.maxY),
                    Mth.floor(box.maxZ)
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
            if (this.getY() < this.climbTopY + 0.05 && (this.horizontalCollision || this.climbTicks > 24)) {
                Vec3 dm = this.getDeltaMovement();
                this.setDeltaMovement(dm.x, Math.max(dm.y, 0.32), dm.z);
            } else {
                this.climbTicks = 0;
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
            // keeping company with someone in the air: hold their height, a little above
            wantY = Math.max(groundY + 6.0, target.y + 3.0);
            speed = Math.min(cruise * 1.3, 0.05 + hd * 0.05);
        }
        double vy = Mth.clamp((wantY - this.getY()) * 0.06, arriving ? -0.45 : -0.3, 0.45);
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
                rider.displayClientMessage(Component.translatable("message.caraxes.exhausted", new Object[]{this.getDisplayName()}), true);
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
        ItemStack stack = player.getItemInHand(hand);
        boolean client = this.level().isClientSide;
        // Shift + right-click with a book: what is this dragon like?
        if (stack.is(Items.BOOK) && player.isSecondaryUseActive()) {
            if (!client) {
                this.describeTo(player);
            }

            return InteractionResult.sidedSuccess(client);
        }

        if (!client) {
            if (this.isAsleep()) {
                this.mind().onDisturbed(player);
            }

            this.wakeUp(400);
        }

        // Shift + right-click with an empty hand: the owner gives a command (free roam -> follow -> stay)
        if (this.isTame() && this.isOwnedBy(player) && player.isSecondaryUseActive() && stack.isEmpty() && !this.isVehicle()) {
            if (!client && hand == InteractionHand.MAIN_HAND) {
                this.giveCommand(player);
            }

            return InteractionResult.sidedSuccess(client);
        }

        boolean meat = RAW_MEAT.contains(stack.getItem());
        if (meat && !this.isTame()) {
            if (!client) {
                if (this.getTarget() == player || this.mind().isFleeing() || this.mind().mood() == Mood.ANGRY) {
                    // too wound up to take food from anyone
                    this.level().broadcastEntityEvent(this, EVENT_SNORT);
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
                    player.displayClientMessage(Component.translatable("message.caraxes.tamed", new Object[]{this.getDisplayName()}), true);
                } else {
                    this.level().broadcastEntityEvent(this, (byte)6);
                }
            }

            return InteractionResult.sidedSuccess(client);
        } else if (!meat || !this.isTame() || !(this.getHealth() < this.getMaxHealth()) && !(this.getStamina() < 100.0F)) {
            if (this.isTame() && this.isOwnedBy(player) && !player.isSecondaryUseActive() && !this.isVehicle() && stack.isEmpty()) {
                if (!client) {
                    if (this.getTarget() == player) {
                        // still cross with its rider: not now
                        this.level().broadcastEntityEvent(this, EVENT_SNORT);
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

    /** Chance that one piece of meat wins a wild dragon over: friendlier and more familiar dragons come round sooner. */
    private float tameChance(Player player) {
        Personality p = this.mind().personality();
        float chance = 0.2F + 0.25F * p.friendliness() + 0.35F * this.mind().familiarity(player) - 0.12F * p.independence();
        return Mth.clamp(chance, 0.12F, 0.65F);
    }

    private void giveCommand(Player player) {
        DragonCommand next = this.getCommand().next();
        float will = this.mind().willingness();
        // a stubborn or cross dragon may ignore an order, but never twice in a row
        if (!this.refusedLast && will < 0.55F && this.random.nextFloat() > will + 0.4F) {
            this.refusedLast = true;
            this.level().broadcastEntityEvent(this, EVENT_SNORT);
            this.mind().lookAt(player, 40);
            player.displayClientMessage(Component.translatable("message.caraxes.refuses", this.getDisplayName()), true);
            return;
        }

        this.refusedLast = false;
        this.setCommand(next);
        this.mind().lookAt(player, 40);
        player.displayClientMessage(
            Component.translatable("message.caraxes.command", this.getDisplayName(), Component.translatable(next.key()).withStyle(ChatFormatting.GOLD)), true
        );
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

    public void handleEntityEvent(byte id) {
        if (id == EVENT_STRETCH || id == EVENT_SNIFF || id == EVENT_SNORT) {
            this.clientEvent = id;
            this.clientEventTick = this.tickCount;
            if (id == EVENT_SNORT) {
                for (int i = 0; i < 6; i++) {
                    Vec3 m = this.clientMouth != null && this.tickCount - this.clientMouthTick <= 3 ? this.clientMouth : this.headPoint();
                    this.level().addParticle(ParticleTypes.SMOKE, m.x, m.y, m.z, this.random.nextGaussian() * 0.03, 0.04, this.random.nextGaussian() * 0.03);
                }
            }
        } else if (id != 7 && id != 6) {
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
            this.mind().onHurt(source.getEntity(), amount);
        }

        return hurt;
    }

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
                    .addParticle(ParticleTypes.CLOUD, x, this.getY() + 0.2, z, sx * side * 0.18, 0.02 + this.random.nextDouble() * 0.04, sz * side * 0.18);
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
        return (this.isFlying() ? 5.07 : 3.95) * DragonSizes.seat(this);
    }

    protected void positionRider(Entity passenger, MoveFunction callback) {
        if (this.hasPassenger(passenger) && this.isPrey(passenger)) {
            // seized in the jaws: hangs from the mouth
            Vec3 m = this.level().isClientSide && this.clientMouth != null && this.tickCount - this.clientMouthTick <= 3 ? this.clientMouth : this.headPoint();
            callback.accept(passenger, m.x, m.y - passenger.getBbHeight() * 0.55, m.z);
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

    // ---- mind, commands and moods -----------------------------------------------------------------------------------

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

    /** The mood as the client sees it. */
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

    /** Starts a head/jaw action for {@code ticks} ticks (0 = until changed). */
    public void setAction(DragonAction action, int ticks) {
        this.entityData.set(ACTION, (byte)action.ordinal());
        this.actionTicks = ticks;
    }

    /** Ridden by a player (as opposed to carrying prey in its jaws). */
    public boolean isRidden() {
        return this.getFirstPassenger() instanceof Player;
    }

    public boolean isPrey(Entity passenger) {
        return !(passenger instanceof Player);
    }

    @Nullable
    public LivingEntity getHeldPrey() {
        return this.getFirstPassenger() instanceof LivingEntity living && this.isPrey(living) ? living : null;
    }

    /** How big this dragon is next to Caraxes' standard size. */
    public float sizeFactor() {
        return DragonSizes.hitbox(DragonSizes.nameOf(this));
    }

    /** Damage of one full bite: bigger dragons have bigger jaws. */
    public float biteDamage() {
        return (float)(this.getAttributeValue(Attributes.ATTACK_DAMAGE) * Mth.clamp(Math.sqrt(this.sizeFactor()), 0.7, 1.6));
    }

    /** Roughly where its jaws are: well ahead of the body at the end of the neck. */
    public Vec3 headPoint() {
        float yaw = this.yHeadRot * (float) (Math.PI / 180.0);
        double mf = DragonSizes.mouthForward(this);
        double forward = 10.0 * mf;
        return this.position().add(-Mth.sin(yaw) * forward, 4.6 * DragonSizes.mouthUp(this), Mth.cos(yaw) * forward);
    }

    /** Horizontal distance from its centre at which its jaws reach {@code target}. */
    public double biteReach(Entity target) {
        return 10.0 * DragonSizes.mouthForward(this) + target.getBbWidth() * 0.5 + 1.5;
    }

    /** Its posture says "keep away": fighting, roaring, breathing fire, or holding prey. */
    public boolean isMenacing() {
        DragonAction a = this.getAction();
        return this.isBreathingFire() || a == DragonAction.ROAR || a == DragonAction.WARN || a.holding() || a == DragonAction.TOSS
            || this.getTarget() != null || this.getMood() == Mood.ANGRY;
    }

    /** Turns to {@code e}, lowers its head and growls: a warning before it bites. */
    public void warn(Entity e) {
        if (this.level().isClientSide || this.warnCooldown > 0 || this.isAsleep()) {
            return;
        }

        this.warnCooldown = 50;
        this.mind().lookAt(e, 60);
        this.getLookControl().setLookAt(e, 10.0F, 40.0F);
        if (this.getAction() == DragonAction.NONE) {
            this.setAction(DragonAction.WARN, 34);
        }

        this.playSound(SoundEvents.POLAR_BEAR_WARNING, 2.5F, 0.42F + this.random.nextFloat() * 0.08F);
        this.gameEvent(net.minecraft.world.level.gameevent.GameEvent.ENTITY_ROAR);
    }

    /** Its rider asks for a roar (a tap of the fire key): not while it breathes fire or is already roaring. */
    public void riderRoar() {
        if (!this.level().isClientSide && !this.isBreathingFire() && this.getAction() != DragonAction.ROAR) {
            this.roar();
        }
    }

    /** A full roar, heard far away. */
    public void roar() {
        if (this.level().isClientSide) {
            return;
        }

        this.setAction(DragonAction.ROAR, 50);
        this.playSound(SoundEvents.ENDER_DRAGON_GROWL, 4.0F, 0.75F + this.random.nextFloat() * 0.15F);
        for (CaraxesEntity other : this.level().getEntitiesOfClass(CaraxesEntity.class, this.getBoundingBox().inflate(48.0), o -> o != this)) {
            other.mind().onSound(this.getEyePosition(), 0.45F);
        }
    }

    public void playSound(SoundEvent sound, float volume, float pitch) {
        this.level().playSound(null, this.getX(), this.getY() + 3.0, this.getZ(), sound, this.getSoundSource(), volume, pitch);
    }

    /** Breathe fire on its own for {@code ticks} ticks, aimed where its head looks. */
    public void breatheFire(int ticks) {
        this.breatheFire(ticks, null);
    }

    /** Breathe fire on its own for {@code ticks} ticks at {@code at} (or where its head looks when null). */
    public void breatheFire(int ticks, @Nullable Entity at) {
        if (!this.level().isClientSide && !this.isRidden() && !this.isAsleep()) {
            this.aiFireTicks = ticks + FireBreath.WINDUP;
            this.aiFireAim = at;
            this.setBreathingFire(true);
        }
    }

    /**
     * Points the head at what it breathes fire on. The look control aims from the body's eyes, but the jet leaves the
     * mouth at the end of a long neck, so seen from the mouth that aim passes over anything close by. Head yaw and
     * pitch are synced, so the flames drawn on clients follow the same line.
     */
    private void aimFire(Entity at) {
        Vec3 to = at.getBoundingBox().getCenter().subtract(this.fireOrigin());
        double flat = Math.sqrt(to.x * to.x + to.z * to.z);
        if (flat < 1.0E-3) {
            return;
        }
        float headYaw = (float)(Mth.atan2(to.z, to.x) * (180.0 / Math.PI)) - 90.0F;
        float max = this.getMaxHeadYRot();
        float off = Mth.clamp(Mth.wrapDegrees(headYaw - this.yBodyRot), -max, max);
        this.setYHeadRot(this.yBodyRot + off);
        this.setXRot(Mth.clamp((float)(-Mth.atan2(to.y, flat) * (180.0 / Math.PI)), -40.0F, 75.0F));
    }

    /**
     * Where the head swings from when it breathes fire: the jet leaves the mouth {@code 7 * mouthForward} further along
     * the aim (see {@link FireBreath#approxMouth}), so aiming from here puts the target straight ahead of the mouth.
     */
    public Vec3 fireOrigin() {
        float yaw = this.yBodyRot * (float) (Math.PI / 180.0);
        Vec3 fwd = new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
        return this.position().add(fwd.scale(8.0 * DragonSizes.mouthForward(this))).add(0.0, 4.3 * DragonSizes.mouthUp(this), 0.0);
    }

    /** Whether {@code e} is in front of its mouth and within the jet's range (not already under its jaws). */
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
        this.level().broadcastEntityEvent(this, EVENT_STRETCH);
    }

    public void sniff() {
        this.level().broadcastEntityEvent(this, EVENT_SNIFF);
    }

    private void tickMind() {
        if (this.aiFireTicks > 0 && --this.aiFireTicks == 0 && !this.isRidden()) {
            this.setBreathingFire(false);
        }
        if (this.aiFireTicks <= 0 || this.isRidden() || this.aiFireAim != null && !this.aiFireAim.isAlive()) {
            this.aiFireAim = null;
        } else if (this.aiFireAim != null) {
            this.aimFire(this.aiFireAim);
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
            // woke up after a proper sleep: a long stretch of the wings
            if (this.sleptTicks > 200) {
                this.stretch();
            }

            this.sleptTicks = 0;
        }

        // a creature left in its jaws (after a reload, or when the fight ended): let it drop
        if (!this.getAction().holding() && this.getAction() != DragonAction.TOSS) {
            for (Entity e : this.getPassengers()) {
                if (this.isPrey(e)) {
                    e.stopRiding();
                }
            }
        }

        if (this.isNoAi() || this.debugDrive || !this.isAlive()) {
            return;
        }

        this.mind().tick();
        if (this.isRidden()) {
            this.mind().onRidden();
        }

        // someone walking up to it while it rests is a disturbance; repeated ones annoy it
        if (this.disturbCooldown > 0) {
            this.disturbCooldown--;
        } else if (this.tickCount % 10 == 0 && (this.isAsleep() || this.mind().activity() == Activity.REST) && !this.isVehicle()) {
            Player near = this.playerNear(4.5 + this.getBbWidth() * 0.5, 2.5);
            if (near != null && !near.isCreative()) {
                this.disturbCooldown = 160;
                if (this.isAsleep() && this.random.nextFloat() < 0.6F) {
                    this.wakeUp(400);
                }

                this.mind().onDisturbed(near);
            }
        }
    }

    // ---- getting about ----------------------------------------------------------------------------------------------

    /** How badly it needs to get somewhere: decides how soon it takes to the air instead of walking. */
    public enum Urgency {
        CASUAL(64.0),
        NORMAL(40.0),
        URGENT(22.0);

        final double flyBeyond;

        Urgency(double flyBeyond) {
            this.flyBeyond = flyBeyond;
        }
    }

    /**
     * Gets it to {@code pos} the way an animal would: it walks when it can, and only flies when the place is far away, up
     * a cliff or across water it cannot walk around. Keeps its current path while the goal hardly moves, so it does not
     * recalculate every tick or keep changing its mind.
     *
     * @return whether it is on its way
     */
    public boolean travelTo(Vec3 pos, double speed, Urgency urgency) {
        if (this.isRidden() || this.level().isClientSide) {
            return false;
        }

        if (this.isFlying()) {
            this.aiKeepAir = false;
            if (this.aiFlightTarget == null || this.aiFlightTarget.distanceToSqr(pos) > 9.0) {
                this.aiFlightTarget = this.landingSpotNear(pos, 10);
                this.aiFlightTicks = Math.min(this.aiFlightTicks, 600);
            }

            return true;
        } else if (this.isPreparingTakeoff()) {
            return this.aiTakeoff;
        }

        double dx = pos.x - this.getX();
        double dz = pos.z - this.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        PathNavigation nav = this.getNavigation();
        double slack = Math.max(1.5, dist * 0.12);
        if (this.travelGoal != null && this.travelGoal.distanceToSqr(pos) < slack * slack) {
            if (nav.isInProgress() && this.tickCount - this.travelTick < 80) {
                nav.setSpeedModifier(speed);
                return true;
            } else if (this.tickCount - this.travelTick < 20) {
                // just tried this and got nowhere: do not hammer the pathfinder
                return nav.isInProgress();
            }
        }

        this.travelGoal = pos;
        this.travelTick = this.tickCount;
        boolean mayFly = this.wantsToFly() && !this.isLeashed() && (this.aiLandCooldown <= 0 || urgency == Urgency.URGENT || dist > 96.0);
        if (mayFly && dist > urgency.flyBeyond * 1.5) {
            this.startAiFlight(this.landingSpotNear(pos, 10));
            if (this.isPreparingTakeoff()) {
                return true;
            }
        }

        Path path = nav.createPath(BlockPos.containing(pos), 1);
        if (path != null) {
            Node end = path.getEndNode();
            double left = end == null ? dist : Math.sqrt(end.distanceToSqr(BlockPos.containing(pos)));
            boolean reaches = path.canReach() || left < 3.0;
            boolean detour = path.getNodeCount() > dist * 2.5 + 16.0;
            boolean cliff = !reaches && Math.abs(pos.y - this.getY()) > 5.0;
            if (mayFly && dist > 12.0 && (!reaches && (left > 10.0 || cliff) || dist > urgency.flyBeyond || detour && dist > 24.0)) {
                this.startAiFlight(this.landingSpotNear(pos, 10));
                if (this.isPreparingTakeoff()) {
                    return true;
                }
            }

            return nav.moveTo(path, speed);
        } else if (mayFly && dist > 10.0) {
            this.startAiFlight(this.landingSpotNear(pos, 10));
            return this.isPreparingTakeoff();
        } else {
            return false;
        }
    }

    /** Keeps company in the air with something that flies (its owner on another dragon, or with elytra). */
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

    /** Brings an AI flight down at a good spot near where it is now. */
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

    /**
     * Finds a sensible place to come down near {@code pos}: dry, open, level ground with room for its body, not water,
     * not treetops.
     */
    public Vec3 landingSpotNear(Vec3 pos, int radius) {
        Vec3 spot = this.findLandingSpot(pos, radius);
        return spot != null ? spot : pos;
    }

    @Nullable
    public Vec3 findLandingSpot(Vec3 pos, int radius) {
        Level lvl = this.level();
        Vec3 best = null;
        double bestScore = Double.MAX_VALUE;
        double half = this.getBbWidth() * 0.5;
        for (int i = 0; i < 25; i++) {
            double ox = 0.0;
            double oz = 0.0;
            if (i > 0) {
                double ring = radius * (i <= 8 ? 0.35 : i <= 16 ? 0.7 : 1.0);
                double ang = i * 0.785398 + (i > 8 ? 0.39 : 0.0);
                ox = Math.cos(ang) * ring;
                oz = Math.sin(ang) * ring;
            }

            int x = Mth.floor(pos.x + ox);
            int z = Mth.floor(pos.z + oz);
            if (!lvl.hasChunkAt(new BlockPos(x, 0, z))) {
                continue;
            }

            int y = lvl.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (y <= lvl.getMinBuildHeight() + 1) {
                continue;
            }

            BlockPos ground = new BlockPos(x, y - 1, z);
            BlockState gs = lvl.getBlockState(ground);
            if (!lvl.getFluidState(ground).isEmpty() || !lvl.getFluidState(ground.above()).isEmpty() || gs.is(BlockTags.LEAVES)
                || gs.getCollisionShape(lvl, ground).isEmpty()) {
                continue;
            }

            // level enough under the whole body, and nothing in the way above it
            boolean level = true;
            for (int c = 0; c < 4 && level; c++) {
                int cx = Mth.floor(x + 0.5 + (c < 2 ? -half : half));
                int cz = Mth.floor(z + 0.5 + (c % 2 == 0 ? -half : half));
                int cy = lvl.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
                level = Math.abs(cy - y) <= 2;
            }

            if (!level) {
                continue;
            }

            AABB room = this.getBoundingBox().move(x + 0.5 - this.getX(), y + 0.05 - this.getY(), z + 0.5 - this.getZ()).deflate(0.25, 0.0, 0.25);
            if (!lvl.noCollision(this, room)) {
                continue;
            }

            double score = Math.sqrt(ox * ox + oz * oz) + Math.abs(y - pos.y) * 0.5;
            if (score < bestScore) {
                bestScore = score;
                best = new Vec3(x + 0.5, y, z + 0.5);
                if (i == 0) {
                    break;
                }
            }
        }

        return best;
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

            // holding Jump in the air: hard wingbeats and a fast flight (told to the server so everyone sees it)
            boolean power = this.isFlying() && RiderInput.ascend && !this.isExhausted();
            if (power != this.isPowerFlying()) {
                this.setPowerFlight(power);
                CaraxesNetwork.sendPowerFlight(this, power);
            }

            if (this.isPreparingTakeoff()) {
                if (this.isFlying()) {
                    this.setPreparingTakeoff(false);
                } else if (++this.prepTicks >= 32 || !this.onGround()) {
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
                    player.displayClientMessage(Component.translatable("message.caraxes.too_tired", new Object[]{this.getDisplayName()}), true);
                    this.tiredMessageCooldown = 40;
                }
            }
        }
    }

    private void launch() {
        this.setPreparingTakeoff(false);
        this.setFlying(true);
        this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.85, 0.0));
        CaraxesNetwork.sendFlight(this, true);
    }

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

    protected float getRiddenSpeed(Player player) {
        return (RiderInput.boost ? 0.24F : 0.075F) * this.walkSpeedScale();
    }

    /** Per-dragon tuning hooks: 1 for the standard dragons. */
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
        return 1.0F;
    }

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
                        // just landed: walk for a while before thinking of flying again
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

        public boolean canUse() {
            return this.dragon.getRandom().nextInt(reducedTickDelay(80)) == 0
                && this.dragon.canSleepNow()
                && this.calm()
                && this.dragon.playerNear(10.0, 10.0) == null;
        }

        public boolean canContinueToUse() {
            if (!this.dragon.canSleepNow() || this.dragon.mind().activity() == Activity.COMBAT || this.dragon.mind().isFleeing()) {
                return false;
            } else if (--this.checkTimer <= 0) {
                this.checkTimer = 5;
                Player near = this.dragon.playerNear(3.5, 2.0);
                if (near != null) {
                    // woken by someone walking right up to it
                    this.dragon.mind().onDisturbed(near);
                    return false;
                }

                return true;
            } else {
                return true;
            }
        }

        public void start() {
            this.checkTimer = 0;
            this.dragon.fallAsleep();
        }

        public void stop() {
            this.dragon.wakeUp(600);
        }

        public void tick() {
            this.dragon.getNavigation().stop();
        }
    }
}
