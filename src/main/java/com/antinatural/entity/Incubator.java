package com.antinatural.entity;

import com.antinatural.item.DragonEggItem;
import com.antinatural.registry.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Port of dat:incubator. Use a dragon egg on it to incubate it for 25 seconds; the egg then pops out
 * in front, marked as incubated (it will hatch by itself once placed). Hit it to pick it back up.
 */
public class Incubator extends Mob implements GeoEntity {
    public static final int EMPTY = 0, GROWING = 1;
    private static final EntityDataAccessor<Integer> DATA_STATE = SynchedEntityData.defineId(Incubator.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_VARIANT = SynchedEntityData.defineId(Incubator.class, EntityDataSerializers.INT);
    private static final int GROW_TIME = 25 * 20;

    private static final RawAnimation CLOSED = RawAnimation.begin().thenLoop("animation.incubator.decoratice");
    private static final RawAnimation INCUBATING = RawAnimation.begin().thenPlay("animation.incubator.open")
            .thenLoop("animation.incubator.dragon_egg_incubating");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int timer;

    public Incubator(EntityType<? extends Mob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_STATE, EMPTY);
        entityData.define(DATA_VARIANT, 0);
    }

    public int getState() { return entityData.get(DATA_STATE); }
    /** 0 = empty texture, 1 = scarlet black egg texture. */
    public int getTextureVariant() { return entityData.get(DATA_VARIANT); }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (getState() == EMPTY && stack.getItem() instanceof DragonEggItem) {
            if (!level().isClientSide) {
                if (!player.getAbilities().instabuild) stack.shrink(1);
                entityData.set(DATA_VARIANT, 1);
                entityData.set(DATA_STATE, GROWING);
                timer = 0;
                playSound(SoundEvents.ARMOR_EQUIP_GENERIC, 1.0f, 0.8f);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved()) return false;
        if (source.getEntity() instanceof Player player && getState() != GROWING) {
            if (!player.getAbilities().instabuild) spawnAtLocation(ModItems.INCUBATOR_ITEM.get());
            playSound(SoundEvents.ITEM_FRAME_BREAK, 1.0f, 1.0f);
            discard();
            return true;
        }
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (getState() != GROWING) return;
        if (level().isClientSide) {
            if (random.nextInt(6) == 0) level().addParticle(ParticleTypes.SMALL_FLAME, getRandomX(0.3), getY() + 0.9, getRandomZ(0.3), 0, 0.01, 0);
            return;
        }
        if (++timer >= GROW_TIME) finish();
    }

    private void finish() {
        ItemStack egg = new ItemStack(ModItems.SCARLET_BLACK_ROBUST_DRAGON_EGG.get());
        egg.getOrCreateTag().putBoolean(DragonEggItem.TAG_INCUBATED, true);
        float yaw = Math.round(getYRot() / 90f) * 90f * Mth.DEG_TO_RAD;
        ItemEntity item = new ItemEntity(level(), getX() - 2 * Mth.sin(yaw), getY() + 0.3, getZ() + 2 * Mth.cos(yaw), egg);
        item.setDefaultPickUpDelay();
        level().addFreshEntity(item);
        playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f, 0.6f);
        entityData.set(DATA_STATE, EMPTY);
        entityData.set(DATA_VARIANT, 0);
        timer = 0;
    }

    @Override public boolean isPushable() { return false; }
    @Override protected void doPush(Entity entity) {}
    @Override public void knockback(double strength, double x, double z) {}
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean canBeLeashed(Player player) { return false; }
    @Override public boolean isAffectedByPotions() { return false; }
    @Override protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {}

    @Override
    public void setYRot(float yaw) {
        super.setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("IncubatorState", getState());
        tag.putInt("IncubatorVariant", getTextureVariant());
        tag.putInt("IncubatorTimer", timer);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(DATA_STATE, tag.getInt("IncubatorState"));
        entityData.set(DATA_VARIANT, tag.getInt("IncubatorVariant"));
        timer = tag.getInt("IncubatorTimer");
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "lid", 5,
                state -> state.setAndContinue(getState() == GROWING ? INCUBATING : CLOSED)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
