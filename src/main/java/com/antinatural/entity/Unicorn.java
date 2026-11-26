package com.antinatural.entity;

import com.antinatural.item.SkillItem;
import com.antinatural.registry.ModEntities;
import com.antinatural.registry.ModItems;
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
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.EatBlockGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.IForgeShearable;
import net.minecraftforge.event.ForgeEventFactory;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Port of dat:unicorn: a woolly, shearable unicorn. Tame it with a torchflower or pitcher plant,
 * put reins on it to ride it, and use the horn charge / kick abilities while riding.
 */
public class Unicorn extends AbstractMount implements GeoEntity, IForgeShearable {
    public static final String[] SKINS = {"black_base", "brown_base", "dark_base", "gray_base", "white_base"};
    /** Bedrock Array.wool order; index 0 is "no wool". */
    public static final String[] WOOL = {"null", "blue", "light_blue", "magenta", "brown", "red", "yellow", "pink", "cyan",
            "gray", "green", "light_gray", "lime", "orange", "purple", "white", "black"};
    private static final DyeColor[] WOOL_DYES = {DyeColor.WHITE, DyeColor.BLUE, DyeColor.LIGHT_BLUE, DyeColor.MAGENTA, DyeColor.BROWN,
            DyeColor.RED, DyeColor.YELLOW, DyeColor.PINK, DyeColor.CYAN, DyeColor.GRAY, DyeColor.GREEN, DyeColor.LIGHT_GRAY,
            DyeColor.LIME, DyeColor.ORANGE, DyeColor.PURPLE, DyeColor.WHITE, DyeColor.BLACK};

    public static final Ingredient TAME_ITEMS = Ingredient.of(Items.TORCHFLOWER, Items.PITCHER_PLANT);
    public static final Ingredient FOOD = Ingredient.of(Items.WHEAT, Items.CARROT, Items.APPLE, Items.GOLDEN_CARROT,
            Items.GOLDEN_APPLE, Items.HAY_BLOCK, Items.SUGAR);

    public static final int CHARGE_NONE = 0, CHARGE_PREPARE = 1, CHARGE_RUN = 2;
    private static final int PREPARE_TICKS = 50, RUN_TICKS = 40;

    private static final EntityDataAccessor<Integer> DATA_SKIN = SynchedEntityData.defineId(Unicorn.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_WOOL = SynchedEntityData.defineId(Unicorn.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SHEARED = SynchedEntityData.defineId(Unicorn.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_REINS = SynchedEntityData.defineId(Unicorn.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_HORN = SynchedEntityData.defineId(Unicorn.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_CHARGE = SynchedEntityData.defineId(Unicorn.class, EntityDataSerializers.INT);

    private static final String U = "animation.unicorn.";
    private static final String[] IDLE_MOVES = {"natural_action_shake_head", "natural_action_shake_tail",
            "natural_action_shake_right_ear", "natural_action_shake_left_ear"};

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int chargeTicks;
    private int attackCooldown;
    private final Set<UUID> chargeHits = new HashSet<>();
    private int eatAnimTicks;
    // client
    public int idleMoveTicks;
    public int idleMoveIndex;

    public Unicorn(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
        setMaxUpStep(1.2f);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return TamableAnimal.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 25.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.ATTACK_KNOCKBACK, 1.5)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_SKIN, 0);
        entityData.define(DATA_WOOL, 15);
        entityData.define(DATA_SHEARED, false);
        entityData.define(DATA_REINS, false);
        entityData.define(DATA_HORN, true);
        entityData.define(DATA_CHARGE, CHARGE_NONE);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.4, true) {
            @Override
            public boolean canUse() {
                return attackCooldown <= 0 && getChargeState() == CHARGE_NONE && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return attackCooldown <= 0 && super.canContinueToUse();
            }
        });
        goalSelector.addGoal(3, new BreedGoal(this, 1.0));
        goalSelector.addGoal(4, new FollowParentGoal(this, 1.1));
        goalSelector.addGoal(5, new FollowOwnerGoal(this, 1.3, 10.0f, 2.0f, false));
        goalSelector.addGoal(6, new EatBlockGoal(this));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.9));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 6.0f));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        targetSelector.addGoal(3, new HurtByTargetGoal(this, Unicorn.class));
        targetSelector.addGoal(5, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                e -> !isTame() && attackCooldown <= 0 && !isBaby()));
        targetSelector.addGoal(6, new NearestAttackableTargetGoal<>(this, Monster.class, 10, true, false,
                e -> attackCooldown <= 0 && !isBaby()));
    }

    // ------------------------------------------------------------------ data

    public int getSkin() { return entityData.get(DATA_SKIN); }
    public String getSkinName() { return SKINS[Mth.clamp(getSkin(), 0, SKINS.length - 1)]; }
    public int getWool() { return entityData.get(DATA_WOOL); }
    public String getWoolName() { return WOOL[Mth.clamp(getWool(), 0, WOOL.length - 1)]; }
    public boolean isSheared() { return entityData.get(DATA_SHEARED); }
    public void setSheared(boolean b) { entityData.set(DATA_SHEARED, b); }
    public boolean hasReins() { return entityData.get(DATA_REINS); }
    public boolean hasHorn() { return entityData.get(DATA_HORN); }
    public int getChargeState() { return entityData.get(DATA_CHARGE); }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                                  @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        entityData.set(DATA_SKIN, random.nextInt(SKINS.length));
        entityData.set(DATA_WOOL, 1 + random.nextInt(WOOL.length - 1));
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(15 + random.nextInt(16));
        setHealth(getMaxHealth());
        if (reason != MobSpawnType.BREEDING && random.nextInt(6) == 0) setAge(-24000);
        return super.finalizeSpawn(level, difficulty, reason, data, tag);
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(Items.GOLDEN_CARROT) || stack.is(Items.GOLDEN_APPLE);
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
        Unicorn baby = ModEntities.UNICORN.get().create(level);
        if (baby != null && other instanceof Unicorn u) {
            baby.entityData.set(DATA_SKIN, random.nextBoolean() ? getSkin() : u.getSkin());
            baby.entityData.set(DATA_WOOL, random.nextBoolean() ? getWool() : u.getWool());
            if (getOwnerUUID() != null) {
                baby.setOwnerUUID(getOwnerUUID());
                baby.setTame(true);
            }
        }
        return baby;
    }

    @Override
    public boolean canMate(net.minecraft.world.entity.animal.Animal other) {
        return other instanceof Unicorn u && isTame() && u.isTame() && super.canMate(other);
    }

    // ------------------------------------------------------------------ interaction

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level().isClientSide) {
            boolean ok = TAME_ITEMS.test(stack) || FOOD.test(stack) || isFood(stack) || isOwnedBy(player)
                    || stack.is(Items.SHEARS) || stack.is(ModItems.REINS.get());
            return ok ? InteractionResult.CONSUME : InteractionResult.PASS;
        }
        if (!isTame() && TAME_ITEMS.test(stack)) {
            if (!player.getAbilities().instabuild) stack.shrink(1);
            if (random.nextInt(5) == 0 && !ForgeEventFactory.onAnimalTame(this, player)) {
                tame(player);
                setTarget(null);
                navigation.stop();
                level().broadcastEntityEvent(this, (byte) 7);
            } else {
                level().broadcastEntityEvent(this, (byte) 6);
            }
            return InteractionResult.SUCCESS;
        }
        if (isFood(stack)) return super.mobInteract(player, hand);
        if (FOOD.test(stack)) {
            boolean used = false;
            if (getHealth() < getMaxHealth()) {
                heal(healAmount(stack));
                used = true;
            }
            if (isBaby()) {
                ageUp(AgeableMob.getSpeedUpSecondsWhenFeeding(-getAge()), true);
                used = true;
            }
            if (used) {
                if (!player.getAbilities().instabuild) stack.shrink(1);
                playSound(SoundEvents.HORSE_EAT, 1.0f, 1.0f);
                return InteractionResult.SUCCESS;
            }
        }
        if (stack.is(Items.SHEARS) && player.isSecondaryUseActive() && isTame() && isOwnedBy(player)) {
            if (hasReins()) {
                entityData.set(DATA_REINS, false);
                spawnAtLocation(ModItems.REINS.get());
            } else if (hasHorn() && random.nextFloat() < 0.10f) {
                entityData.set(DATA_HORN, false);
                spawnAtLocation(ModItems.UNICORN_HORN.get());
            }
            playSound(SoundEvents.SHEEP_SHEAR, 1.0f, 1.0f);
            stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
            return InteractionResult.SUCCESS;
        }
        if (isTame() && isOwnedBy(player)) {
            if (stack.is(ModItems.REINS.get()) && !hasReins() && !isBaby()) {
                entityData.set(DATA_REINS, true);
                if (!player.getAbilities().instabuild) stack.shrink(1);
                level().playSound(null, this, SoundEvents.HORSE_SADDLE, SoundSource.NEUTRAL, 1.0f, 1.0f);
                return InteractionResult.SUCCESS;
            }
            if (player.isSecondaryUseActive() || !hasReins() || isBaby()) {
                if (stack.isEmpty()) {
                    setOrderedToSit(!isOrderedToSit());
                    navigation.stop();
                    setTarget(null);
                    return InteractionResult.SUCCESS;
                }
            } else if (stack.isEmpty() && !isVehicle()) {
                setOrderedToSit(false);
                setInSittingPose(false);
                player.startRiding(this);
                return InteractionResult.SUCCESS;
            }
        }
        return super.mobInteract(player, hand);
    }

    private static float healAmount(ItemStack stack) {
        if (stack.is(Items.HAY_BLOCK)) return 20;
        if (stack.is(Items.GOLDEN_APPLE)) return 10;
        if (stack.is(Items.GOLDEN_CARROT)) return 4;
        if (stack.is(Items.CARROT) || stack.is(Items.APPLE)) return 3;
        return 2;
    }

    @Override
    public boolean isShearable(@NotNull ItemStack item, Level level, BlockPos pos) {
        return isAlive() && !isSheared() && !isBaby() && getWool() > 0;
    }

    @Override
    public @NotNull List<ItemStack> onSheared(@Nullable Player player, @NotNull ItemStack item, Level level, BlockPos pos, int fortune) {
        level.playSound(null, this, SoundEvents.SHEEP_SHEAR, player == null ? SoundSource.BLOCKS : SoundSource.PLAYERS, 1.0f, 1.0f);
        gameEvent(net.minecraft.world.level.gameevent.GameEvent.SHEAR, player);
        if (level.isClientSide) return java.util.Collections.emptyList();
        setSheared(true);
        List<ItemStack> drops = new ArrayList<>();
        ItemLike wool = woolBlock(WOOL_DYES[Mth.clamp(getWool(), 0, WOOL_DYES.length - 1)]);
        int n = 1 + random.nextInt(3);
        for (int i = 0; i < n; i++) drops.add(new ItemStack(wool));
        return drops;
    }

    private static ItemLike woolBlock(DyeColor c) {
        return switch (c) {
            case ORANGE -> Blocks.ORANGE_WOOL; case MAGENTA -> Blocks.MAGENTA_WOOL; case LIGHT_BLUE -> Blocks.LIGHT_BLUE_WOOL;
            case YELLOW -> Blocks.YELLOW_WOOL; case LIME -> Blocks.LIME_WOOL; case PINK -> Blocks.PINK_WOOL;
            case GRAY -> Blocks.GRAY_WOOL; case LIGHT_GRAY -> Blocks.LIGHT_GRAY_WOOL; case CYAN -> Blocks.CYAN_WOOL;
            case PURPLE -> Blocks.PURPLE_WOOL; case BLUE -> Blocks.BLUE_WOOL; case BROWN -> Blocks.BROWN_WOOL;
            case GREEN -> Blocks.GREEN_WOOL; case RED -> Blocks.RED_WOOL; case BLACK -> Blocks.BLACK_WOOL;
            default -> Blocks.WHITE_WOOL;
        };
    }

    @Override
    public void ate() {
        super.ate();
        setSheared(false);
        if (isBaby()) ageUp(60);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 10) eatAnimTicks = 40;
        else super.handleEntityEvent(id);
    }

    // ------------------------------------------------------------------ riding & abilities

    @Override
    protected boolean canBeControlled() {
        return isTame() && hasReins() && !isBaby();
    }

    @Override
    protected double jumpStrength() {
        return 0.95;
    }

    @Override
    public double getPassengersRidingOffset() {
        return getBbHeight() * 0.78;
    }

    @Override
    protected Vec3 getRiddenInput(Player player, Vec3 travel) {
        int charge = getChargeState();
        if (charge == CHARGE_PREPARE) return Vec3.ZERO;
        if (charge == CHARGE_RUN) return new Vec3(0, 0, 1);
        return super.getRiddenInput(player, travel);
    }

    @Override
    protected float riddenSpeedFactor() {
        return getChargeState() == CHARGE_RUN ? 2.2f : 1.0f;
    }

    @Override
    public void useSkill(Player rider, SkillItem.Skill skill) {
        switch (skill) {
            case PRIMARY, HORN_CHARGE -> startCharge();
            case HORN_ATTACK -> {
                if (getChargeState() == CHARGE_NONE) {
                    entityData.set(DATA_CHARGE, CHARGE_RUN);
                    chargeTicks = RUN_TICKS;
                    chargeHits.clear();
                }
            }
            case SECONDARY, KICK -> kick();
            case GALLOP -> addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 1));
            case WALK -> removeEffect(MobEffects.MOVEMENT_SPEED);
            case CRAM -> triggerAnim("action", "cram");
            default -> { }
        }
    }

    public void startCharge() {
        if (getChargeState() != CHARGE_NONE || !hasHorn() || isBaby()) return;
        entityData.set(DATA_CHARGE, CHARGE_PREPARE);
        chargeTicks = PREPARE_TICKS;
        chargeHits.clear();
        playSound(SoundEvents.GOAT_PREPARE_RAM, 1.0f, 0.9f);
    }

    public void kick() {
        triggerAnim("action", "kick");
        playSound(SoundEvents.HORSE_ANGRY, 1.0f, 1.0f);
        Vec3 back = Vec3.directionFromRotation(0, yBodyRot).scale(-1.6);
        AABB box = getBoundingBox().move(back).inflate(0.4, 0, 0.4);
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, box, e -> e != this && !hasPassenger(e) && e.isAlive())) {
            if (isTame() && e instanceof TamableAnimal t && t.isOwnedBy(getOwner())) continue;
            e.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) + 3f);
            e.knockback(1.2, -back.x, -back.z);
        }
    }

    private void tickCharge() {
        int state = getChargeState();
        if (state == CHARGE_NONE) return;
        if (--chargeTicks > 0) {
            if (state == CHARGE_RUN) {
                LivingEntity target = getTarget();
                if (getControllingPassenger() == null && target != null) navigation.moveTo(target, 2.2);
                Vec3 fwd = Vec3.directionFromRotation(0, yBodyRot);
                AABB box = getBoundingBox().move(fwd.scale(0.9)).inflate(0.3, 0, 0.3);
                for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, box, e -> e != this && !hasPassenger(e) && e.isAlive())) {
                    if (!chargeHits.add(e.getUUID())) continue;
                    if (isTame() && (e == getOwner() || (e instanceof TamableAnimal t && t.isOwnedBy(getOwner())))) continue;
                    e.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 2f + 4f);
                    e.knockback(2.5, -fwd.x, -fwd.z);
                    e.setDeltaMovement(e.getDeltaMovement().add(0, 0.25, 0));
                    playSound(SoundEvents.GOAT_RAM_IMPACT, 1.0f, 1.0f);
                }
                if (tickCount % 4 == 0 && level() instanceof ServerLevel server) {
                    server.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.2, getZ(), 2, 0.3, 0.05, 0.3, 0.0);
                }
            }
            return;
        }
        if (state == CHARGE_PREPARE) {
            entityData.set(DATA_CHARGE, CHARGE_RUN);
            chargeTicks = RUN_TICKS;
        } else {
            entityData.set(DATA_CHARGE, CHARGE_NONE);
            triggerAnim("action", "horn_attack");
            attackCooldown = 40;
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (eatAnimTicks > 0) eatAnimTicks--;
        if (level().isClientSide) return;
        if (attackCooldown > 0) attackCooldown--;
        tickCharge();
        LivingEntity target = getTarget();
        if (isTame() && getControllingPassenger() == null && target != null && hasHorn() && getChargeState() == CHARGE_NONE
                && attackCooldown <= 0 && distanceToSqr(target) > 16 && distanceToSqr(target) < 49 && random.nextInt(20) == 0) {
            startCharge();
        }
        if (getChargeState() == CHARGE_PREPARE) navigation.stop();
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) {
            triggerAnim("action", hasHorn() ? "horn_attack" : "kick");
            if (!isTame()) attackCooldown = 600 + random.nextInt(200);
        }
        return hit;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() != null && source.getEntity() == getFirstPassenger()) return false;
        if (!level().isClientSide) setOrderedToSit(false);
        return super.hurt(source, amount);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (idleMoveTicks > 0) idleMoveTicks--;
            else if (random.nextInt(300) == 0) {
                idleMoveIndex = random.nextInt(IDLE_MOVES.length);
                idleMoveTicks = 40;
            }
        }
    }

    // ------------------------------------------------------------------ sounds

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return SoundEvents.HORSE_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.HORSE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.HORSE_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        playSound(isVehicle() ? SoundEvents.HORSE_GALLOP : SoundEvents.HORSE_STEP, 0.15f, 1.0f);
    }

    // ------------------------------------------------------------------ save

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Skin", getSkin());
        tag.putInt("Wool", getWool());
        tag.putBoolean("Sheared", isSheared());
        tag.putBoolean("Reins", hasReins());
        tag.putBoolean("Horn", hasHorn());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(DATA_SKIN, tag.getInt("Skin"));
        if (tag.contains("Wool")) entityData.set(DATA_WOOL, tag.getInt("Wool"));
        setSheared(tag.getBoolean("Sheared"));
        entityData.set(DATA_REINS, tag.getBoolean("Reins"));
        entityData.set(DATA_HORN, !tag.contains("Horn") || tag.getBoolean("Horn"));
    }

    @Override
    protected void dropEquipment() {
        super.dropEquipment();
        if (hasReins()) spawnAtLocation(ModItems.REINS.get());
    }

    // ------------------------------------------------------------------ GeckoLib

    private static RawAnimation loop(String n) {
        return RawAnimation.begin().thenLoop(U + n);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "movement", 5, this::movementState));
        controllers.add(new AnimationController<>(this, "idle_move", 5, state -> {
            if (idleMoveTicks <= 0 || state.isMoving() || isInSittingPose()) return PlayState.STOP;
            return state.setAndContinue(RawAnimation.begin().thenPlay(U + IDLE_MOVES[idleMoveIndex]));
        }));
        controllers.add(new AnimationController<>(this, "eyes", 0, state -> state.setAndContinue(loop("base_open_eyes"))));
        controllers.add(new AnimationController<>(this, "blink", 0, state -> isBaby() ? PlayState.STOP : state.setAndContinue(loop("blink"))));
        controllers.add(new AnimationController<>(this, "baby_size", 0, state -> isBaby() ? state.setAndContinue(loop("size_small")) : PlayState.STOP));
        controllers.add(new AnimationController<>(this, "baby_shape", 0, state -> isBaby()
                ? state.setAndContinue(RawAnimation.begin().thenPlayAndHold(U + "baby_transform")) : PlayState.STOP));
        controllers.add(new AnimationController<>(this, "action", 3, state -> PlayState.STOP)
                .triggerableAnim("horn_attack", RawAnimation.begin().thenPlay(U + "horn_attack"))
                .triggerableAnim("kick", RawAnimation.begin().thenPlay(U + "kick"))
                .triggerableAnim("cram", RawAnimation.begin().thenPlay(U + "Cram")));
    }

    private PlayState movementState(AnimationState<Unicorn> state) {
        int charge = getChargeState();
        if (charge == CHARGE_PREPARE) return state.setAndContinue(loop("prepare_horn_attack"));
        if (charge == CHARGE_RUN) return state.setAndContinue(loop("run_horn"));
        if (isInSittingPose()) return state.setAndContinue(loop(level().isNight() ? "sleep_laid" : "sit"));
        if (isInWater()) return state.setAndContinue(loop("swim"));
        if (isVehicle() && !onGround()) return state.setAndContinue(loop("fall_jump"));
        if (state.isMoving()) {
            double speed = Math.sqrt((getX() - xo) * (getX() - xo) + (getZ() - zo) * (getZ() - zo));
            return state.setAndContinue(loop(speed > 0.2 ? "gallop" : "walk"));
        }
        if (eatAnimTicks > 0) return state.setAndContinue(loop("eat"));
        return state.setAndContinue(loop("idle"));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
