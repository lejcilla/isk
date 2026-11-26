package com.antinatural.entity;

import com.antinatural.item.SkillItem;
import com.antinatural.network.ModNetwork;
import com.antinatural.registry.ModItems;
import com.antinatural.util.RiderInput;
import net.minecraft.core.BlockPos;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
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
import net.minecraft.world.entity.ai.goal.target.NonTameRandomTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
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
 * Port of dat:robust_dragon. Six growth stages, 22 colour variants, tameable with cooked meat,
 * rideable from the young stage, controllable and able to fly and breathe fire once saddled.
 */
public class RobustDragon extends TamableAnimal implements GeoEntity, AbilityMount {
    public static final String[] VARIANTS = {
            "autumn_orange", "albino", "albino_floss", "bronze_jade", "brown", "celestial_blue", "cream_gold",
            "cream_gold_white_forehead", "dream_blue", "emerald_green", "end_purple", "forest_green", "ice_blue",
            "moss_green", "pale_faced", "pale_gray", "pale_white", "prisma_blue", "red_and_black", "royal_red",
            "scarlet_black", "undead_blue"};

    public static final Ingredient FOOD = Ingredient.of(Items.COOKED_COD, Items.COOKED_SALMON, Items.COOKED_BEEF,
            Items.COOKED_PORKCHOP, Items.COOKED_CHICKEN, Items.COOKED_MUTTON, Items.COOKED_RABBIT);

    private static final EntityDataAccessor<Integer> DATA_VARIANT = SynchedEntityData.defineId(RobustDragon.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STAGE = SynchedEntityData.defineId(RobustDragon.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_GROWTH = SynchedEntityData.defineId(RobustDragon.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_SADDLED = SynchedEntityData.defineId(RobustDragon.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_FLYING = SynchedEntityData.defineId(RobustDragon.class, EntityDataSerializers.BOOLEAN);

    // ---- animations
    private static final String BABY = "animation.robust_dragon.baby.";
    private static final String YOUNG = "animation.robust_dragon.young.";
    private static final String ADULT = "animation.robust_dragon.adult.";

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

    public RobustDragon(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
        setMaxUpStep(1.25f);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return TamableAnimal.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 16.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.FLYING_SPEED, 0.6);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_VARIANT, 0);
        entityData.define(DATA_STAGE, 0);
        entityData.define(DATA_GROWTH, 0f);
        entityData.define(DATA_SADDLED, false);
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
        goalSelector.addGoal(5, new FollowOwnerGoal(this, 1.1, 10.0f, 2.0f, false));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 1.0));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 6.0f));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        targetSelector.addGoal(3, new HurtByTargetGoal(this).setAlertOthers());
        targetSelector.addGoal(4, new NonTameRandomTargetGoal<>(this, Player.class, false,
                p -> getStage().ordinal() >= DragonStage.YOUNG.ordinal()));
    }

    // ------------------------------------------------------------------ data

    public int getVariant() { return entityData.get(DATA_VARIANT); }
    public void setVariant(int v) { entityData.set(DATA_VARIANT, Mth.clamp(v, 0, VARIANTS.length - 1)); }
    public String getVariantName() { return VARIANTS[Mth.clamp(getVariant(), 0, VARIANTS.length - 1)]; }
    public DragonStage getStage() { return DragonStage.byId(entityData.get(DATA_STAGE)); }
    public float getGrowth() { return entityData.get(DATA_GROWTH); }
    public boolean isSaddled() { return entityData.get(DATA_SADDLED); }
    public void setSaddled(boolean s) { entityData.set(DATA_SADDLED, s); }
    public boolean isFlying() { return entityData.get(DATA_FLYING); }

    public void setStage(DragonStage stage, boolean heal) {
        entityData.set(DATA_STAGE, stage.ordinal());
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(stage.health);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(stage.attack);
        setMaxUpStep(stage.geo == DragonStage.Geo.BABY ? 1.0f : 1.5f);
        if (heal) setHealth(getMaxHealth());
        if (!stage.canBeRidden()) {
            setSaddled(false);
        }
        refreshDimensions();
    }

    public void addGrowth(float amount) {
        DragonStage stage = getStage();
        if (stage == DragonStage.ELDER) return;
        float g = getGrowth() + amount;
        if (g >= 1f) {
            g = 0f;
            setStage(stage.next(), true);
            level().broadcastEntityEvent(this, (byte) 7);
            playSound(SoundEvents.ENDER_DRAGON_GROWL, 0.6f, stage.geo == DragonStage.Geo.BABY ? 1.6f : 1.0f);
        }
        entityData.set(DATA_GROWTH, Mth.clamp(g, 0f, 1f));
    }

    /** Render/collision scale for the current stage (Bedrock "scale_by_age"). */
    public float getModelScale() {
        DragonStage s = getStage();
        return Mth.lerp(getGrowth(), s.scaleFrom, s.scaleTo);
    }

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
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_STAGE.equals(key) || DATA_GROWTH.equals(key)) refreshDimensions();
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        DragonStage.Geo g = getStage().geo;
        float s = getModelScale();
        return EntityDimensions.scalable(Math.max(0.4f, g.width * s), Math.max(0.4f, g.height * s));
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions dims) {
        return dims.height * 0.8f;
    }

    // ------------------------------------------------------------------ spawning

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                                  @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        setVariant(random.nextInt(VARIANTS.length));
        setStage(DragonStage.BABY, true);
        return super.finalizeSpawn(level, difficulty, reason, data, tag);
    }

    /** Bedrock "dat:dragon_spawn_handler": a wild young adult, adult or elder (used by nests). */
    public void setupWildNestDragon(RandomSource random) {
        setVariant(random.nextInt(VARIANTS.length));
        DragonStage[] pick = {DragonStage.YOUNG_ADULT, DragonStage.ADULT, DragonStage.ELDER};
        setStage(pick[random.nextInt(pick.length)], true);
        setPersistenceRequired();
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
                heal(stack.is(Items.COOKED_COD) || stack.is(Items.COOKED_SALMON) ? 5 : 10);
                gameEvent(net.minecraft.world.level.gameevent.GameEvent.EAT, this);
                return InteractionResult.SUCCESS;
            }
            if (getStage() != DragonStage.ELDER) {
                consume(player, stack);
                addGrowth(getStage().feedGrowth());
                ((ServerLevel) level()).sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + getBbHeight() * 0.6, getZ(),
                        8, getBbWidth() * 0.4, getBbHeight() * 0.3, getBbWidth() * 0.4, 0.0);
                return InteractionResult.SUCCESS;
            }
        }

        if (isTame() && isOwnedBy(player)) {
            if (stack.is(ModItems.DRAGON_SADDLE.get()) && !isSaddled() && getStage().canBeRidden()) {
                setSaddled(true);
                consume(player, stack);
                level().playSound(null, this, SoundEvents.HORSE_SADDLE, SoundSource.NEUTRAL, 1.0f, 0.8f);
                return InteractionResult.SUCCESS;
            }
            if (stack.is(Items.SHEARS) && isSaddled()) {
                setSaddled(false);
                spawnAtLocation(ModItems.DRAGON_SADDLE.get());
                level().playSound(null, this, SoundEvents.SHEEP_SHEAR, SoundSource.NEUTRAL, 1.0f, 1.0f);
                return InteractionResult.SUCCESS;
            }
            if (player.isSecondaryUseActive() || !getStage().canBeRidden()) {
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
        if (isSaddled() && isTame() && getFirstPassenger() instanceof Player p) return p;
        return null;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().isEmpty();
    }

    @Override
    public double getPassengersRidingOffset() {
        return getStage().geo.seatY * getModelScale();
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction callback) {
        if (!hasPassenger(passenger)) return;
        DragonStage.Geo g = getStage().geo;
        float s = getModelScale();
        float yaw = yBodyRot * Mth.DEG_TO_RAD;
        double fwd = g.seatForward * s;
        double x = getX() - Mth.sin(yaw) * fwd;
        double z = getZ() + Mth.cos(yaw) * fwd;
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
            if (!isFlying() && RiderInput.ascend && getStage().canFly() && takeoffCooldown <= 0) {
                setFlying(true);
                setDeltaMovement(getDeltaMovement().add(0, 0.5, 0));
                ModNetwork.sendFlight(this, true);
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
                    if (level().isClientSide) ModNetwork.sendFlight(this, false);
                }
                calculateEntityAnimation(true);
            }
            return;
        }
        super.travel(input);
    }

    private Vec3 riderFlight(Player rider, Vec3 input) {
        float speed = getStage().flySpeed * (hasEffect(MobEffects.MOVEMENT_SPEED) ? 1.35f : 1.0f);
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
        float speed = getStage().flySpeed * 0.6f;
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
            if (distanceToSqr(target) < 24 * 24 && breathTicks <= 0 && breathCooldown <= 0 && random.nextInt(40) == 0) {
                startBreath(null);
            }
            return;
        }
        if (flightTarget == null || distanceToSqr(flightTarget) < 16 || random.nextInt(200) == 0) {
            double x = getX() + (random.nextDouble() - 0.5) * 64;
            double z = getZ() + (random.nextDouble() - 0.5) * 64;
            int ground = level().getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
            flightTarget = new Vec3(x, ground + 12 + random.nextInt(14), z);
        }
    }

    public void takeOff() {
        if (isFlying() || !getStage().canFly()) return;
        setFlying(true);
        setDeltaMovement(getDeltaMovement().add(0, 0.6, 0));
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    // ------------------------------------------------------------------ abilities

    @Override
    public void useSkill(Player rider, SkillItem.Skill skill) {
        if (!isTame() || !isOwnedBy(rider)) return;
        switch (skill) {
            case PRIMARY, DRACARYS -> {
                if (isSaddled()) startBreath(rider);
            }
            case SECONDARY, ROAR -> roar();
            default -> { }
        }
    }

    public void roar() {
        DragonStage.Geo g = getStage().geo;
        triggerAnim("action", g == DragonStage.Geo.BABY ? "roar_baby" : g == DragonStage.Geo.YOUNG ? "roar_young" : "roar_adult");
        playSound(SoundEvents.ENDER_DRAGON_GROWL, g == DragonStage.Geo.BABY ? 0.5f : 1.5f, g == DragonStage.Geo.BABY ? 1.7f : 0.9f);
    }

    private int breathTotal() {
        return switch (getStage().geo) { case BABY -> 64; case YOUNG -> 107; case ADULT -> 130; };
    }

    private int breathStart() {
        return switch (getStage().geo) { case BABY -> 15; case YOUNG -> 35; case ADULT -> 40; };
    }

    private int breathEnd() {
        return switch (getStage().geo) { case BABY -> 50; case YOUNG -> 90; case ADULT -> 100; };
    }

    public void startBreath(@Nullable Player rider) {
        if (breathTicks > 0 || breathCooldown > 0) return;
        DragonStage.Geo g = getStage().geo;
        triggerAnim("action", g == DragonStage.Geo.BABY ? "dracarys_baby" : g == DragonStage.Geo.YOUNG ? "dracarys_young" : "dracarys_adult");
        breathTicks = breathTotal();
        breathRider = rider;
    }

    public Vec3 getMouthPos() {
        DragonStage.Geo g = getStage().geo;
        float s = getModelScale();
        float yaw = yBodyRot * Mth.DEG_TO_RAD;
        return position().add(-Mth.sin(yaw) * g.mouthForward * s, g.mouthY * s, Mth.cos(yaw) * g.mouthForward * s);
    }

    private void tickBreath() {
        if (breathCooldown > 0) breathCooldown--;
        if (breathTicks <= 0) return;
        int t = breathTotal() - breathTicks;
        breathTicks--;
        if (breathTicks == 0) {
            breathCooldown = 20;
            breathRider = null;
        }
        if (t < breathStart() || t > breathEnd() || t % 2 != 0) return;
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
        dir = dir.add(random.nextGaussian() * 0.04, random.nextGaussian() * 0.04, random.nextGaussian() * 0.04).normalize();
        DragonFireBreath fire = new DragonFireBreath(level(), this, dir, getStage().attack * 0.4f + 2f);
        fire.setPos(mouth.x, mouth.y, mouth.z);
        level().addFreshEntity(fire);
        if (t % 6 == 0) {
            level().playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.0f, 0.6f + random.nextFloat() * 0.3f);
        }
    }

    // ------------------------------------------------------------------ ticking

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;
        if (takeoffCooldown > 0) takeoffCooldown--;
        DragonStage stage = getStage();
        if (stage.growthSeconds > 0 && tickCount % 20 == 0) addGrowth(1f / stage.growthSeconds);
        tickBreath();

        if (isFlying() && getControllingPassenger() == null) {
            navigation.stop();
            updateAiFlight();
        } else if (!isFlying() && !isTame() && stage.canFly() && onGround() && !isVehicle()
                && getTarget() == null && random.nextInt(1600) == 0) {
            takeOff();
        }

        // wild dragons breathe fire at targets they cannot reach
        LivingEntity target = getTarget();
        if (!isTame() && target != null && !isFlying() && stage.ordinal() >= DragonStage.YOUNG.ordinal()
                && distanceToSqr(target) > 36 && distanceToSqr(target) < 400 && hasLineOfSight(target)
                && random.nextInt(80) == 0) {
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
            level().playLocalSound(getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.NEUTRAL,
                    0.4f + getModelScale() * 0.4f, 1.3f - Math.min(0.6f, getModelScale() * 0.3f), false);
        }
    }

    // ------------------------------------------------------------------ sounds

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return getStage().geo == DragonStage.Geo.BABY ? SoundEvents.PARROT_IMITATE_ENDER_DRAGON : null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return getStage().geo == DragonStage.Geo.BABY ? SoundEvents.PARROT_HURT : SoundEvents.ENDER_DRAGON_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return getStage().geo == DragonStage.Geo.BABY ? SoundEvents.PARROT_DEATH : SoundEvents.RAVAGER_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 0.4f + getModelScale() * 0.3f;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 300;
    }

    // ------------------------------------------------------------------ save

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Variant", getVariant());
        tag.putInt("Stage", getStage().ordinal());
        tag.putFloat("Growth", getGrowth());
        tag.putBoolean("Saddled", isSaddled());
        tag.putBoolean("Flying", isFlying());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setVariant(tag.getInt("Variant"));
        float hp = getHealth();
        setStage(DragonStage.byId(tag.getInt("Stage")), false);
        setHealth(hp);
        entityData.set(DATA_GROWTH, tag.getFloat("Growth"));
        setSaddled(tag.getBoolean("Saddled"));
        setFlying(tag.getBoolean("Flying"));
    }

    @Override
    protected void dropEquipment() {
        super.dropEquipment();
        if (isSaddled()) spawnAtLocation(ModItems.DRAGON_SADDLE.get());
    }

    // ------------------------------------------------------------------ GeckoLib

    private static RawAnimation loop(String name) {
        return RawAnimation.begin().thenLoop(name);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "movement", 6, this::movementState));
        controllers.add(new AnimationController<>(this, "eyes", 0, state -> state.setAndContinue(loop(switch (getStage().geo) {
            case BABY -> BABY + "base_open_eye";
            default -> YOUNG + "open_eyes_base";
        }))));
        controllers.add(new AnimationController<>(this, "blink", 0, state -> state.setAndContinue(loop(switch (getStage().geo) {
            case BABY -> BABY + "blink_natural_action";
            default -> YOUNG + "blink_natural_action";
        }))));
        controllers.add(new AnimationController<>(this, "saddle", 0, state -> {
            if (!isSaddled()) return PlayState.STOP;
            return switch (getStage()) {
                case ADULT -> state.setAndContinue(loop("animation.robust_dragon.saddle_scale___adult"));
                case ELDER -> state.setAndContinue(loop("animation.robust_dragon.saddle_scale___elder"));
                default -> PlayState.STOP;
            };
        }));
        controllers.add(new AnimationController<>(this, "action", 4, state -> PlayState.STOP)
                .triggerableAnim("dracarys_baby", RawAnimation.begin().thenPlay(BABY + "dracarys"))
                .triggerableAnim("dracarys_young", RawAnimation.begin().thenPlay(YOUNG + "dracarys"))
                .triggerableAnim("dracarys_adult", RawAnimation.begin().thenPlay(ADULT + "dracarys"))
                .triggerableAnim("roar_baby", RawAnimation.begin().thenPlay(BABY + "roar"))
                .triggerableAnim("roar_young", RawAnimation.begin().thenPlay(YOUNG + "roar"))
                .triggerableAnim("roar_adult", RawAnimation.begin().thenPlay(ADULT + "roar"))
                .triggerableAnim("bite_young", RawAnimation.begin().thenPlay(YOUNG + "bite")));
    }

    private PlayState movementState(AnimationState<RobustDragon> state) {
        DragonStage.Geo geo = getStage().geo;
        boolean night = level().isNight();
        double dy = getY() - yo;
        double dh = Math.sqrt((getX() - xo) * (getX() - xo) + (getZ() - zo) * (getZ() - zo));

        if (geo == DragonStage.Geo.BABY) {
            if (isInSittingPose()) return state.setAndContinue(loop(BABY + (night ? "sleep" : "sit")));
            if (isFlying() || (!onGround() && !isInWater() && dy < -0.15)) {
                return state.setAndContinue(loop(BABY + (dy >= 0 ? "fly" : "glide")));
            }
            return state.setAndContinue(loop(BABY + (state.isMoving() ? "walk" : "idle")));
        }

        String p = geo == DragonStage.Geo.YOUNG ? YOUNG : ADULT;
        if (isInSittingPose()) return state.setAndContinue(loop(p + (night ? "sleeping" : "sitting")));
        if (isFlying()) {
            if (takeoffAnimTicks > 0) return state.setAndContinue(loop(p + (dh > 0.2 ? "running_takeoff" : "takeoff")));
            if (dy > 0.12) return state.setAndContinue(loop(p + "flying_up"));
            if (dy < -0.4) return state.setAndContinue(loop(p + "diving"));
            if (dh < 0.1) return state.setAndContinue(loop(p + "hovering"));
            if (dy < -0.08) return state.setAndContinue(loop(p + "gliding"));
            return state.setAndContinue(loop(p + "flying"));
        }
        if (landingAnimTicks > 0) return state.setAndContinue(loop(p + "landing"));
        return state.setAndContinue(loop(p + (state.isMoving() ? "walking" : "standing")));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && getStage().geo == DragonStage.Geo.YOUNG) triggerAnim("action", "bite_young");
        return hit;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() != null && source.getEntity() == getFirstPassenger()) return false;
        return super.hurt(source, amount);
    }

    public BlockPos getBlockPosBelow() {
        return blockPosition().below();
    }
}
