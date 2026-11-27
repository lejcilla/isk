package com.titans.entity;

import com.titans.RiderInput;
import com.titans.network.TitansNetwork;
import com.titans.registry.TitansSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Titans black dragon: one full-grown dragon with the Ice and Fire model and the AntiNaturaL animations
 * and behaviour (tame with cooked meat, ride, fly, breathe fire).
 */
public class BlackDragon extends TamableAnimal implements GeoEntity {
    /** Hitbox in blocks. */
    public static final float WIDTH = 4.5f, HEIGHT = 5.3f;
    /** Render scale of the Ice and Fire model (Ice and Fire adults render at 6.7-10). */
    public static final float MODEL_SCALE = 6.0f;
    private static final float SEAT_Y = 5.3f, SEAT_FORWARD = 2.0f;
    private static final float MOUTH_Y = 2.8f, MOUTH_FORWARD = 11.7f;
    private static final float FLY_SPEED = 1.0f;
    private static final int BREATH_TOTAL = 130, BREATH_START = 40, BREATH_END = 100;

    public static final Ingredient FOOD = Ingredient.of(Items.COOKED_COD, Items.COOKED_SALMON, Items.COOKED_BEEF,
            Items.COOKED_PORKCHOP, Items.COOKED_CHICKEN, Items.COOKED_MUTTON, Items.COOKED_RABBIT);

    private static final EntityDataAccessor<Boolean> DATA_FLYING = SynchedEntityData.defineId(BlackDragon.class, EntityDataSerializers.BOOLEAN);

    private static final String ANIM = "animation.titans.black_dragon.";

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    // ---- server state
    private int breathTicks;
    private int breathCooldown;
    @Nullable private Player breathRider;
    @Nullable private Vec3 flightTarget;
    private boolean landing;
    private int flightTicks;
    private int takeoffCooldown;

    // ---- client animation helpers (also read by the GeckoLib model for Molang variables)
    public float smoothedYawSpeed;
    public float tilt;
    public float updown;
    public int takeoffAnimTicks;
    public int landingAnimTicks;
    private boolean lastFlying;

    public BlackDragon(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
        setMaxUpStep(2.0f);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return TamableAnimal.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 300.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 16.0)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.FLYING_SPEED, 0.6);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_FLYING, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.25, true) {
            @Override
            public boolean canUse() {
                return !isFlying() && super.canUse();
            }
        });
        goalSelector.addGoal(4, new TemptGoal(this, 1.2, FOOD, false));
        goalSelector.addGoal(5, new FollowOwnerGoal(this, 1.1, 14.0f, 4.0f, false));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 1.0));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12.0f));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        targetSelector.addGoal(3, new HurtByTargetGoal(this).setAlertOthers());
    }

    // ------------------------------------------------------------------ data

    public boolean isFlying() { return entityData.get(DATA_FLYING); }

    public void setFlying(boolean flying) {
        entityData.set(DATA_FLYING, flying);
        setNoGravity(flying);
        flightTicks = 0;
        if (!flying) {
            flightTarget = null;
            landing = false;
            takeoffCooldown = 20;
        }
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions dims) {
        return dims.height * 0.8f;
    }

    /** The wings reach far past the hitbox; keep the dragon rendered while any of it is on screen. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(24.0, 10.0, 24.0);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
        return null;
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return false;
    }

    // ------------------------------------------------------------------ interaction

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean food = FOOD.test(stack);
        if (level().isClientSide) {
            boolean handled = food || (isTame() && isOwnedBy(player));
            return handled ? InteractionResult.CONSUME : InteractionResult.PASS;
        }

        if (food) {
            if (!isTame()) {
                consume(player, stack);
                if (random.nextFloat() < 0.5f && !ForgeEventFactory.onAnimalTame(this, player)) {
                    tame(player);
                    navigation.stop();
                    setTarget(null);
                    setOrderedToSit(false);
                    level().broadcastEntityEvent(this, (byte) 7);
                } else {
                    level().broadcastEntityEvent(this, (byte) 6);
                }
                return InteractionResult.SUCCESS;
            }
            if (getHealth() < getMaxHealth()) {
                consume(player, stack);
                heal(stack.is(Items.COOKED_COD) || stack.is(Items.COOKED_SALMON) ? 10 : 20);
                gameEvent(GameEvent.EAT, this);
                ((ServerLevel) level()).sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + getBbHeight() * 0.6, getZ(),
                        8, getBbWidth() * 0.4, getBbHeight() * 0.3, getBbWidth() * 0.4, 0.0);
                return InteractionResult.SUCCESS;
            }
        }

        if (isTame() && isOwnedBy(player)) {
            if (player.isSecondaryUseActive()) {
                if (isFlying()) return InteractionResult.PASS;
                setOrderedToSit(!isOrderedToSit());
                jumping = false;
                navigation.stop();
                setTarget(null);
                return InteractionResult.SUCCESS;
            }
            if (stack.isEmpty() && !isVehicle()) {
                setOrderedToSit(false);
                setInSittingPose(false);
                player.startRiding(this);
                return InteractionResult.SUCCESS;
            }
        }
        return super.mobInteract(player, hand);
    }

    private static void consume(Player player, ItemStack stack) {
        if (!player.getAbilities().instabuild) stack.shrink(1);
    }

    // ------------------------------------------------------------------ riding

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        if (isTame() && getFirstPassenger() instanceof Player p) return p;
        return null;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().isEmpty();
    }

    @Override
    public double getPassengersRidingOffset() {
        return SEAT_Y;
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction callback) {
        if (!hasPassenger(passenger)) return;
        float yaw = yBodyRot * Mth.DEG_TO_RAD;
        double x = getX() - Mth.sin(yaw) * SEAT_FORWARD;
        double z = getZ() + Mth.cos(yaw) * SEAT_FORWARD;
        double y = getY() + getPassengersRidingOffset() + passenger.getMyRidingOffset();
        callback.accept(passenger, x, y, z);
        passenger.fallDistance = 0;
    }

    @Override
    public boolean isImmobile() {
        return super.isImmobile() || (isVehicle() && getControllingPassenger() != null);
    }

    @Override
    protected void tickRidden(Player player, Vec3 input) {
        super.tickRidden(player, input);
        setRot(player.getYRot(), player.getXRot() * 0.5f);
        yRotO = yBodyRot = yHeadRot = getYRot();
        if (isControlledByLocalInstance() && level().isClientSide) {
            if (!isFlying() && RiderInput.ascend && takeoffCooldown <= 0) {
                setFlying(true);
                setDeltaMovement(getDeltaMovement().add(0, 0.5, 0));
                TitansNetwork.sendFlight(this, true);
            }
        }
    }

    @Override
    protected Vec3 getRiddenInput(Player player, Vec3 travel) {
        float strafe = player.xxa * 0.5f;
        float forward = player.zza;
        if (forward <= 0) forward *= 0.25f;
        return new Vec3(strafe, 0, forward);
    }

    @Override
    protected float getRiddenSpeed(Player player) {
        return (float) getAttributeValue(Attributes.MOVEMENT_SPEED) * 0.9f;
    }

    @Override
    public void travel(Vec3 input) {
        if (isFlying() && isAlive()) {
            if (isControlledByLocalInstance()) {
                LivingEntity rider = getControllingPassenger();
                Vec3 motion = rider instanceof Player p ? riderFlight(p, input) : aiFlight();
                setDeltaMovement(motion);
                move(MoverType.SELF, motion);
                flightTicks++;
                if (onGround() && flightTicks > 10 && motion.y <= 0.05) {
                    setFlying(false);
                    if (level().isClientSide) TitansNetwork.sendFlight(this, false);
                }
                calculateEntityAnimation(true);
            }
            return;
        }
        super.travel(input);
    }

    private Vec3 riderFlight(Player rider, Vec3 input) {
        float speed = FLY_SPEED * (hasEffect(MobEffects.MOVEMENT_SPEED) ? 1.35f : 1.0f);
        Vec3 look = rider.getLookAngle();
        Vec3 desired = Vec3.ZERO;
        if (input.z > 0) desired = look.scale(speed * input.z);
        if (input.x != 0) {
            float yaw = getYRot() * Mth.DEG_TO_RAD;
            desired = desired.add(new Vec3(Mth.cos(yaw), 0, Mth.sin(yaw)).scale(input.x * speed * 0.6));
        }
        if (RiderInput.ascend) desired = desired.add(0, speed * 0.45, 0);
        if (RiderInput.descend) desired = desired.add(0, -speed * 0.6, 0);
        Vec3 cur = getDeltaMovement();
        Vec3 m = cur.add(desired.subtract(cur).scale(0.12));
        if (desired.lengthSqr() < 1.0E-4) m = m.multiply(0.9, 0.8, 0.9);
        return m;
    }

    private Vec3 aiFlight() {
        Vec3 target = flightTarget;
        Vec3 cur = getDeltaMovement();
        if (target == null) return cur.multiply(0.9, 0.8, 0.9).add(0, -0.02, 0);
        Vec3 to = target.subtract(position());
        double dist = to.length();
        float speed = FLY_SPEED * 0.6f;
        Vec3 desired = dist < 0.001 ? Vec3.ZERO : to.scale(Math.min(speed, dist) / dist);
        Vec3 m = cur.add(desired.subtract(cur).scale(0.08));
        if (m.horizontalDistanceSqr() > 1.0E-3) {
            float yaw = (float) (Mth.atan2(m.z, m.x) * Mth.RAD_TO_DEG) - 90f;
            setYRot(Mth.approachDegrees(getYRot(), yaw, 6f));
            yBodyRot = yHeadRot = getYRot();
        }
        return m;
    }

    private void updateAiFlight() {
        boolean wantsLand = landing || isTame() || isOrderedToSit() || flightTicks > 20 * 45;
        if (wantsLand) {
            landing = true;
            int ground = level().getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(getX()), Mth.floor(getZ()));
            flightTarget = new Vec3(getX(), ground, getZ());
            return;
        }
        LivingEntity target = getTarget();
        if (target != null && target.isAlive()) {
            flightTarget = target.position().add(0, 6 + getBbHeight(), 0);
            if (distanceToSqr(target) < 32 * 32 && breathTicks <= 0 && breathCooldown <= 0 && random.nextInt(40) == 0) {
                startBreath(null);
            }
            return;
        }
        if (flightTarget == null || distanceToSqr(flightTarget) < 16 || random.nextInt(200) == 0) {
            double x = getX() + (random.nextDouble() - 0.5) * 96;
            double z = getZ() + (random.nextDouble() - 0.5) * 96;
            int ground = level().getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
            flightTarget = new Vec3(x, ground + 16 + random.nextInt(16), z);
        }
    }

    public void takeOff() {
        if (isFlying()) return;
        setFlying(true);
        setDeltaMovement(getDeltaMovement().add(0, 0.6, 0));
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    // ------------------------------------------------------------------ abilities

    /** Called from the rider's ability keys (R = fire breath, G = roar). */
    public void useAbility(Player rider, boolean breath) {
        if (!isTame() || !isOwnedBy(rider)) return;
        if (breath) startBreath(rider);
        else roar();
    }

    public void roar() {
        triggerAnim("action", "roar");
        playSound(TitansSounds.DRAGON_ROAR.get(), 3.0f, 1.0f);
    }

    public void startBreath(@Nullable Player rider) {
        if (breathTicks > 0 || breathCooldown > 0) return;
        triggerAnim("action", "dracarys");
        breathTicks = BREATH_TOTAL;
        breathRider = rider;
    }

    public Vec3 getMouthPos() {
        float yaw = yBodyRot * Mth.DEG_TO_RAD;
        return position().add(-Mth.sin(yaw) * MOUTH_FORWARD, MOUTH_Y, Mth.cos(yaw) * MOUTH_FORWARD);
    }

    private void tickBreath() {
        if (breathCooldown > 0) breathCooldown--;
        if (breathTicks <= 0) return;
        int t = BREATH_TOTAL - breathTicks;
        breathTicks--;
        if (breathTicks == 0) {
            breathCooldown = 20;
            breathRider = null;
        }
        if (t < BREATH_START || t > BREATH_END || t % 2 != 0) return;
        Vec3 mouth = getMouthPos();
        Vec3 dir;
        LivingEntity target = getTarget();
        if (breathRider != null && breathRider.getVehicle() == this) {
            dir = breathRider.getLookAngle();
        } else if (target != null && target.isAlive()) {
            dir = target.getEyePosition().subtract(mouth).normalize();
        } else {
            dir = Vec3.directionFromRotation(getXRot() + 20f, yBodyRot);
        }
        for (int i = 0; i < 2; i++) {
            Vec3 d = dir.add(random.nextGaussian() * 0.05, random.nextGaussian() * 0.05, random.nextGaussian() * 0.05).normalize();
            DragonFireBreath fire = new DragonFireBreath(level(), this, d, 8f);
            fire.setPos(mouth.x, mouth.y, mouth.z);
            level().addFreshEntity(fire);
        }
        if (t % 6 == 0) {
            level().playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 2.0f, 0.5f + random.nextFloat() * 0.3f);
        }
    }

    // ------------------------------------------------------------------ ticking

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;
        if (takeoffCooldown > 0) takeoffCooldown--;
        tickBreath();

        if (isFlying() && getControllingPassenger() == null) {
            navigation.stop();
            updateAiFlight();
        } else if (!isFlying() && !isTame() && onGround() && !isVehicle() && getTarget() == null && random.nextInt(1600) == 0) {
            takeOff();
        }

        // breathe fire at targets it cannot reach
        LivingEntity target = getTarget();
        if (target != null && !isFlying() && distanceToSqr(target) > 64 && distanceToSqr(target) < 900 && hasLineOfSight(target)
                && random.nextInt(60) == 0) {
            getLookControl().setLookAt(target, 30f, 30f);
            startBreath(null);
        }
    }

    @Override
    public void tick() {
        super.tick();
        for (Entity p : getPassengers()) p.fallDistance = 0;
        if (level().isClientSide) clientAnimTick();
    }

    private void clientAnimTick() {
        boolean flying = isFlying();
        if (flying && !lastFlying) takeoffAnimTicks = 20;
        if (!flying && lastFlying) landingAnimTicks = 20;
        lastFlying = flying;
        if (takeoffAnimTicks > 0) takeoffAnimTicks--;
        if (landingAnimTicks > 0) landingAnimTicks--;
        float yawSpeed = Mth.wrapDegrees(getYRot() - yRotO) * 20f;
        smoothedYawSpeed = Mth.lerp(0.2f, smoothedYawSpeed, yawSpeed);
        tilt = Mth.clamp(-smoothedYawSpeed * 0.35f, -45f, 45f);
        Entity rider = getFirstPassenger();
        float pitch = rider != null ? rider.getXRot() : getXRot();
        updown = -pitch * 0.5f;
        if (flying && tickCount % 22 == 0) {
            level().playLocalSound(getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.NEUTRAL, 2.0f, 0.7f, false);
        }
    }

    /** Sleeping (sitting at night) uses the closed-eye texture. */
    public boolean isSleepingPose() {
        return isInSittingPose() && level().isNight();
    }

    // ------------------------------------------------------------------ sounds

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return isSleepingPose() ? null : TitansSounds.DRAGON_IDLE.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return TitansSounds.DRAGON_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return TitansSounds.DRAGON_DEATH.get();
    }

    @Override
    protected float getSoundVolume() {
        return 2.5f;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 400;
    }

    // ------------------------------------------------------------------ save

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Flying", isFlying());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setFlying(tag.getBoolean("Flying"));
    }

    // ------------------------------------------------------------------ GeckoLib

    private static RawAnimation loop(String name) {
        return RawAnimation.begin().thenLoop(ANIM + name);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "movement", 6, this::movementState));
        controllers.add(new AnimationController<>(this, "action", 4, state -> PlayState.STOP)
                .triggerableAnim("dracarys", RawAnimation.begin().thenPlay(ANIM + "dracarys"))
                .triggerableAnim("roar", RawAnimation.begin().thenPlay(ANIM + "roar")));
    }

    private PlayState movementState(AnimationState<BlackDragon> state) {
        double dy = getY() - yo;
        double dh = Math.sqrt((getX() - xo) * (getX() - xo) + (getZ() - zo) * (getZ() - zo));
        if (isInSittingPose()) return state.setAndContinue(loop(level().isNight() ? "sleeping" : "sitting"));
        if (isFlying()) {
            if (takeoffAnimTicks > 0) return state.setAndContinue(loop(dh > 0.2 ? "running_takeoff" : "takeoff"));
            if (dy > 0.12) return state.setAndContinue(loop("flying_up"));
            if (dy < -0.4) return state.setAndContinue(loop("diving"));
            if (dh < 0.1) return state.setAndContinue(loop("hovering"));
            if (dy < -0.08) return state.setAndContinue(loop("gliding"));
            return state.setAndContinue(loop("flying"));
        }
        if (landingAnimTicks > 0) return state.setAndContinue(loop("landing"));
        return state.setAndContinue(loop(state.isMoving() ? "walking" : "standing"));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() != null && source.getEntity() == getFirstPassenger()) return false;
        return super.hurt(source, amount);
    }
}
