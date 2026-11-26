package com.antinatural.entity;

import com.antinatural.item.SkillItem;
import com.antinatural.registry.ModEntities;
import com.antinatural.registry.ModSounds;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NonTameRandomTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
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

import java.util.EnumSet;

/** Port of dat:direwolf: a big tameable, rideable wolf with seven coat variants. */
public class Direwolf extends AbstractMount implements GeoEntity {
    public static final String[] VARIANTS = {"pale", "albino", "black", "ice", "white", "gray", "warm"};
    public static final Ingredient MEAT = Ingredient.of(Items.CHICKEN, Items.COOKED_CHICKEN, Items.BEEF, Items.COOKED_BEEF,
            Items.MUTTON, Items.COOKED_MUTTON, Items.PORKCHOP, Items.COOKED_PORKCHOP, Items.RABBIT, Items.COOKED_RABBIT,
            Items.ROTTEN_FLESH, Items.COD, Items.COOKED_COD, Items.SALMON, Items.COOKED_SALMON);

    private static final EntityDataAccessor<Integer> DATA_VARIANT = SynchedEntityData.defineId(Direwolf.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SLEEPING = SynchedEntityData.defineId(Direwolf.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_SIT_POSE = SynchedEntityData.defineId(Direwolf.class, EntityDataSerializers.INT);

    private static final String A = "animation.adult_direwolf.";
    private static final String B = "animation.baby_direwolf.";
    private static final String[] ADULT_BITES = {"fast_bite", "simple_bite", "stomp_bite", "side_bite", "pounce_bite"};

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public Direwolf(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
        setMaxUpStep(1.0625f);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return TamableAnimal.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ATTACK_DAMAGE, 10.0)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_VARIANT, 0);
        entityData.define(DATA_SLEEPING, false);
        entityData.define(DATA_SIT_POSE, 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new NapGoal());
        goalSelector.addGoal(2, new SitWhenOrderedToGoal(this));
        goalSelector.addGoal(3, new LeapAtTargetGoal(this, 0.4f));
        goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.6, true));
        goalSelector.addGoal(5, new FollowOwnerGoal(this, 1.3, 10.0f, 2.0f, false));
        goalSelector.addGoal(6, new BreedGoal(this, 1.0));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0f));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        targetSelector.addGoal(3, new HurtByTargetGoal(this).setAlertOthers());
        targetSelector.addGoal(5, new NonTameRandomTargetGoal<>(this, Sheep.class, false, null));
        targetSelector.addGoal(5, new NonTameRandomTargetGoal<>(this, Rabbit.class, false, null));
        targetSelector.addGoal(6, new NonTameRandomTargetGoal<>(this, AbstractSkeleton.class, false, null));
    }

    public int getVariant() { return entityData.get(DATA_VARIANT); }
    public void setVariant(int v) { entityData.set(DATA_VARIANT, Mth.clamp(v, 0, VARIANTS.length - 1)); }
    public String getVariantName() { return VARIANTS[getVariant()]; }
    public boolean isNapping() { return entityData.get(DATA_SLEEPING); }
    public void setNapping(boolean b) { entityData.set(DATA_SLEEPING, b); }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        // adult has Bedrock scale 1.3 (collision 1 x 1.2); babies 0.55 x 0.78
        return isBaby() ? EntityDimensions.scalable(0.55f, 0.78f) : super.getDimensions(pose).scale(1f / getScale());
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                                  @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        Holder<Biome> biome = level.getBiome(blockPosition());
        if (biome.is(Biomes.ICE_SPIKES) || biome.is(Biomes.FROZEN_PEAKS)) {
            setVariant(random.nextBoolean() ? 3 : 1);
        } else if (biome.value().coldEnoughToSnow(blockPosition())) {
            int[] snowy = {1, 3, 4, 4, 0};
            setVariant(snowy[random.nextInt(snowy.length)]);
        } else if (biome.is(BiomeTags.IS_TAIGA)) {
            int[] taiga = {0, 2, 5, 5, 6};
            setVariant(taiga[random.nextInt(taiga.length)]);
        } else {
            setVariant(random.nextInt(VARIANTS.length));
        }
        if (reason != MobSpawnType.BREEDING && random.nextInt(5) == 0) setAge(-24000);
        return super.finalizeSpawn(level, difficulty, reason, data, tag);
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return MEAT.test(stack);
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
        Direwolf baby = ModEntities.DIREWOLF.get().create(level);
        if (baby != null) {
            baby.setVariant(random.nextBoolean() ? getVariant() : ((Direwolf) other).getVariant());
            if (getOwnerUUID() != null) {
                baby.setOwnerUUID(getOwnerUUID());
                baby.setTame(true);
            }
        }
        return baby;
    }

    @Override
    public boolean canMate(net.minecraft.world.entity.animal.Animal other) {
        return other instanceof Direwolf d && isTame() && d.isTame() && !isInSittingPose() && !d.isInSittingPose()
                && getHealth() >= getMaxHealth() && super.canMate(other);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level().isClientSide) {
            boolean ok = isOwnedBy(player) || isTame() || (stack.is(Items.BONE) && !isTame());
            return ok ? InteractionResult.CONSUME : InteractionResult.PASS;
        }
        setNapping(false);
        if (isTame()) {
            if (isFood(stack) && getHealth() < getMaxHealth()) {
                if (!player.getAbilities().instabuild) stack.shrink(1);
                heal(stack.getItem().getFoodProperties(stack, this) != null ? stack.getItem().getFoodProperties(stack, this).getNutrition() : 3);
                return InteractionResult.SUCCESS;
            }
            if (isFood(stack)) return super.mobInteract(player, hand); // breeding / baby growth
            if (isOwnedBy(player)) {
                if (!isBaby() && !player.isSecondaryUseActive() && stack.isEmpty() && !isVehicle()) {
                    setOrderedToSit(false);
                    setInSittingPose(false);
                    player.startRiding(this);
                    return InteractionResult.SUCCESS;
                }
                setOrderedToSit(!isOrderedToSit());
                entityData.set(DATA_SIT_POSE, random.nextInt(10) < 6 ? 0 : 1);
                jumping = false;
                navigation.stop();
                setTarget(null);
                return InteractionResult.SUCCESS;
            }
        } else if (isFood(stack)) {
            return InteractionResult.PASS; // wild direwolves are tamed with bones, not fed
        } else if (stack.is(Items.BONE)) {
            if (!player.getAbilities().instabuild) stack.shrink(1);
            if (random.nextInt(3) == 0 && !ForgeEventFactory.onAnimalTame(this, player)) {
                tame(player);
                navigation.stop();
                setTarget(null);
                setOrderedToSit(true);
                level().broadcastEntityEvent(this, (byte) 7);
            } else {
                level().broadcastEntityEvent(this, (byte) 6);
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    protected boolean canBeControlled() {
        return isTame() && !isBaby();
    }

    @Override
    protected double jumpStrength() {
        return 0.75;
    }

    @Override
    public double getPassengersRidingOffset() {
        return getBbHeight() * 0.95;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        setNapping(false);
        if (source.getEntity() != null && source.getEntity() == getFirstPassenger()) return false;
        if (!level().isClientSide) setOrderedToSit(false);
        return super.hurt(source, amount);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) {
            if (isBaby()) {
                triggerAnim("attack", "baby_bite");
                playSound(ModSounds.DIREWOLF_FAST_BITE.get(), 0.8f, 1.4f);
            } else {
                int i = random.nextInt(ADULT_BITES.length);
                triggerAnim("attack", ADULT_BITES[i]);
                SoundEvent[] sounds = {ModSounds.DIREWOLF_FAST_BITE.get(), ModSounds.DIREWOLF_SIMPLE_BITE.get(),
                        ModSounds.DIREWOLF_STOMP_BITE.get(), ModSounds.DIREWOLF_SIDE_BITE.get(), ModSounds.DIREWOLF_POUNCE_BITE.get()};
                playSound(sounds[i], 1.0f, 1.0f);
            }
        }
        return hit;
    }

    @Override
    public void useSkill(Player rider, SkillItem.Skill skill) {
        switch (skill) {
            case PRIMARY -> howl();
            case SECONDARY, ROAR -> growl();
            default -> { }
        }
    }

    public void howl() {
        triggerAnim("voice", isBaby() ? "baby_howl" : "adult_howl");
        playSound(ModSounds.DIREWOLF_HOWL.get(), 3.0f, isBaby() ? 1.4f : 1.0f);
    }

    public void growl() {
        triggerAnim("voice", isBaby() ? "baby_growl" : "adult_growl");
        playSound(ModSounds.DIREWOLF_GROWL.get(), 1.5f, isBaby() ? 1.4f : 1.0f);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;
        LivingEntity target = getTarget();
        if (target != null && tickCount % 200 == 0 && random.nextInt(3) == 0) growl();
        if (!isTame() && target == null && level().isNight() && !isNapping() && random.nextInt(6000) == 0) howl();
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        if (isNapping()) return ModSounds.DIREWOLF_SLEEP.get();
        return random.nextInt(4) == 0 ? ModSounds.DIREWOLF_IDLE.get() : SoundEvents.WOLF_PANT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WOLF_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WOLF_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 0.6f;
    }

    @Override
    public float getVoicePitch() {
        return isBaby() ? 1.3f : 0.75f;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Variant", getVariant());
        tag.putInt("SitPose", entityData.get(DATA_SIT_POSE));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setVariant(tag.getInt("Variant"));
        entityData.set(DATA_SIT_POSE, tag.getInt("SitPose"));
    }

    /** Bedrock behavior.nap: wild wolves doze off at night when nothing is around. */
    private class NapGoal extends Goal {
        private int napTicks;

        NapGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return !isTame() && onGround() && !isInWater() && getTarget() == null && getLastHurtByMob() == null
                    && level().isNight() && random.nextInt(400) == 0;
        }

        @Override
        public boolean canContinueToUse() {
            return napTicks > 0 && getTarget() == null && getLastHurtByMob() == null && isNapping();
        }

        @Override
        public void start() {
            napTicks = 600 + random.nextInt(1200);
            navigation.stop();
            setNapping(true);
        }

        @Override
        public void tick() {
            napTicks--;
        }

        @Override
        public void stop() {
            setNapping(false);
        }
    }

    // ------------------------------------------------------------------ GeckoLib

    private static RawAnimation loop(String n) {
        return RawAnimation.begin().thenLoop(n);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "eyes", 0, state -> state.setAndContinue(
                loop(isBaby() ? B + "base_open_eyes" : "animation.direwolf.base_open_eyes"))));
        controllers.add(new AnimationController<>(this, "blink", 0, state -> state.setAndContinue(
                loop(isBaby() ? B + "blink" : "animation.direwolf.blink"))));
        controllers.add(new AnimationController<>(this, "movement", 5, this::movementState));
        AnimationController<Direwolf> attack = new AnimationController<>(this, "attack", 2, state -> PlayState.STOP);
        attack.triggerableAnim("baby_bite", RawAnimation.begin().thenPlay(B + "bite"));
        for (String bite : ADULT_BITES) attack.triggerableAnim(bite, RawAnimation.begin().thenPlay(A + bite));
        controllers.add(attack);
        controllers.add(new AnimationController<>(this, "voice", 4, state -> PlayState.STOP)
                .triggerableAnim("adult_howl", RawAnimation.begin().thenPlay(A + "howl"))
                .triggerableAnim("baby_howl", RawAnimation.begin().thenPlay(B + "howl"))
                .triggerableAnim("adult_growl", RawAnimation.begin().thenPlay(A + "growl"))
                .triggerableAnim("baby_growl", RawAnimation.begin().thenPlay(B + "growl")));
    }

    private PlayState movementState(AnimationState<Direwolf> state) {
        boolean baby = isBaby();
        String p = baby ? B : A;
        if (isNapping() || (isInSittingPose() && level().isNight())) return state.setAndContinue(loop(p + "sleep"));
        if (isInSittingPose()) {
            if (baby) return state.setAndContinue(loop(B + "sit"));
            return state.setAndContinue(loop(A + (entityData.get(DATA_SIT_POSE) == 0 ? "sit" : "lay")));
        }
        if (!baby && isVehicle() && !onGround() && !isInWater()) return state.setAndContinue(loop(A + "jump"));
        if (state.isMoving()) {
            boolean run = isAggressive() || getTarget() != null || isVehicle();
            if (isInWater()) run = false;
            return state.setAndContinue(loop(p + (run ? "run" : "walk")));
        }
        return state.setAndContinue(loop(p + "idle"));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
