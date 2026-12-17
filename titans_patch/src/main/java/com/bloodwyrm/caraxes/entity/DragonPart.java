package com.bloodwyrm.caraxes.entity;

import com.bloodwyrm.caraxes.config.CaraxesConfig;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.entity.PartEntity;

/** One solid piece of a dragon (wing, neck, tail, ...). Blocks movement like a block; hits and clicks go to the dragon. */
public class DragonPart extends PartEntity<CaraxesEntity> {
    public final String name;

    public DragonPart(CaraxesEntity parent, String name) {
        super(parent);
        this.name = name;
        this.noPhysics = true;
        this.blocksBuilding = true;
    }

    public void place(AABB box) {
        double x = (box.minX + box.maxX) * 0.5;
        double z = (box.minZ + box.maxZ) * 0.5;
        this.xo = this.xOld = this.getX();
        this.yo = this.yOld = this.getY();
        this.zo = this.zOld = this.getZ();
        this.setPosRaw(x, box.minY, z);
        this.setBoundingBox(box);
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public boolean isPickable() {
        return this.getParent().isAlive();
    }

    @Override
    public boolean canBeCollidedWith() {
        return this.getParent().isAlive() && CaraxesConfig.solidDragons();
    }

    /** The rider and prey (passengers of the dragon) neither bump into nor aim at the dragon's own parts. */
    @Override
    public Entity getRootVehicle() {
        return this.getParent().getRootVehicle();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Entity by = source.getEntity();
        if (by != null && (by.getVehicle() == this.getParent() || by == this.getParent())) {
            return false;
        }
        return !this.isInvulnerableTo(source) && this.getParent().hurt(source, amount);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player.getVehicle() == this.getParent()) {
            return InteractionResult.PASS;
        }
        return this.getParent().interact(player, hand);
    }

    @Override
    public boolean is(Entity e) {
        return this == e || this.getParent() == e;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean ignoreExplosion() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void push(Entity other) {
    }

    @Override
    public void push(double x, double y, double z) {
    }

    @Nullable
    @Override
    public ItemStack getPickResult() {
        return this.getParent().getPickResult();
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        AABB b = this.getBoundingBox();
        return EntityDimensions.scalable((float)Math.max(0.1, b.getXsize()), (float)Math.max(0.1, b.getYsize()));
    }

    @Override
    public void refreshDimensions() {
    }
}
