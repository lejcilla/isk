package com.antinatural.entity;

import com.antinatural.item.DragonEggItem;
import com.antinatural.registry.ModEntities;
import com.antinatural.registry.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.UUID;

/**
 * Port of dat:robust_dragon_egg. An owned egg hatches into a tamed baby dragon after 10 seconds
 * once it is set on fire (Bedrock behaviour), or by itself if it came out of an incubator.
 * Right-click with an empty hand to pick an egg up.
 */
public class DragonEgg extends Mob implements GeoEntity {
    private static final EntityDataAccessor<Integer> DATA_VARIANT = SynchedEntityData.defineId(DragonEgg.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_HATCHING = SynchedEntityData.defineId(DragonEgg.class, EntityDataSerializers.BOOLEAN);
    private static final int HATCH_TIME = 200;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    @Nullable private UUID owner;
    private boolean incubated;
    private int hatchTicks;

    public DragonEgg(EntityType<? extends Mob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 11.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_VARIANT, 20);
        entityData.define(DATA_HATCHING, false);
    }

    public int getVariant() { return entityData.get(DATA_VARIANT); }
    public void setVariant(int v) { entityData.set(DATA_VARIANT, v); }
    public boolean isHatching() { return entityData.get(DATA_HATCHING); }
    public void setOwnerUUID(@Nullable UUID uuid) { this.owner = uuid; }
    public void setIncubated(boolean incubated) { this.incubated = incubated; }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE)) {
            startHatching();
            return false;
        }
        return super.hurt(source, amount);
    }

    private void startHatching() {
        if (owner != null && !isHatching()) {
            entityData.set(DATA_HATCHING, true);
            hatchTicks = 0;
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (isHatching() && random.nextInt(4) == 0) {
                level().addParticle(ParticleTypes.FLAME, getRandomX(0.4), getRandomY(), getRandomZ(0.4), 0, 0.02, 0);
            }
            return;
        }
        if (incubated && owner != null && !isHatching()) startHatching();
        if (isOnFire() || level().getBlockState(blockPosition()).is(Blocks.FIRE) || level().getBlockState(blockPosition()).is(Blocks.SOUL_FIRE)) {
            startHatching();
        }
        if (isHatching() && ++hatchTicks >= HATCH_TIME) hatch();
    }

    private void hatch() {
        if (!(level() instanceof ServerLevel server)) return;
        RobustDragon dragon = ModEntities.ROBUST_DRAGON.get().create(server);
        if (dragon == null) return;
        dragon.moveTo(getX(), getY(), getZ(), getYRot(), 0);
        dragon.finalizeSpawn(server, server.getCurrentDifficultyAt(blockPosition()), MobSpawnType.CONVERSION, null, null);
        dragon.setVariant(getVariant());
        if (owner != null) {
            dragon.setTame(true);
            dragon.setOwnerUUID(owner);
            Player p = server.getPlayerByUUID(owner);
            if (p != null) dragon.tame(p);
        }
        if (hasCustomName()) dragon.setCustomName(getCustomName());
        server.addFreshEntityWithPassengers(dragon);
        server.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE, getSoundSource(), 0.6f, 1.4f);
        server.playSound(null, blockPosition(), SoundEvents.TURTLE_EGG_HATCH, getSoundSource(), 1.0f, 0.8f);
        server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.4, getZ(), 1, 0, 0, 0, 0);
        discard();
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player.getItemInHand(hand).isEmpty() && !isHatching()) {
            if (!level().isClientSide) {
                ItemStack stack = new ItemStack(ModItems.SCARLET_BLACK_ROBUST_DRAGON_EGG.get());
                if (incubated) stack.getOrCreateTag().putBoolean(DragonEggItem.TAG_INCUBATED, true);
                if (!player.addItem(stack)) spawnAtLocation(stack);
                playSound(SoundEvents.ITEM_PICKUP, 0.5f, 1.0f);
                discard();
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public boolean isPushable() { return false; }

    @Override
    public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {}

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Variant", getVariant());
        tag.putBoolean("Hatching", isHatching());
        tag.putInt("HatchTicks", hatchTicks);
        tag.putBoolean("Incubated", incubated);
        if (owner != null) tag.putUUID("EggOwner", owner);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Variant")) setVariant(tag.getInt("Variant"));
        entityData.set(DATA_HATCHING, tag.getBoolean("Hatching"));
        hatchTicks = tag.getInt("HatchTicks");
        incubated = tag.getBoolean("Incubated");
        owner = tag.hasUUID("EggOwner") ? tag.getUUID("EggOwner") : null;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "egg", 0, state -> isHatching()
                ? state.setAndContinue(RawAnimation.begin().thenLoop("animation.robust_dragon_egg.hatch"))
                : PlayState.STOP));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public boolean canBeLeashed(Player player) { return false; }

    @Override
    public boolean isAffectedByPotions() { return false; }

    @Override
    public boolean canBeAffected(net.minecraft.world.effect.MobEffectInstance effect) { return false; }

    @Override
    protected void doPush(net.minecraft.world.entity.Entity entity) {}

    @Override
    public void knockback(double strength, double x, double z) {}

    @Override
    public LivingEntity.Fallsounds getFallSounds() { return new LivingEntity.Fallsounds(SoundEvents.STONE_FALL, SoundEvents.STONE_FALL); }
}
