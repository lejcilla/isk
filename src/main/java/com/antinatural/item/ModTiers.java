package com.antinatural.item;

import com.antinatural.registry.ModItems;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;

public enum ModTiers implements Tier {
    /** Bedrock: 200 durability, 6 attack damage, enchantability 10. */
    DRAGONGLASS;

    @Override public int getUses() { return 200; }
    @Override public float getSpeed() { return 6.0f; }
    @Override public float getAttackDamageBonus() { return 2.0f; }
    @Override public int getLevel() { return 2; }
    @Override public int getEnchantmentValue() { return 10; }
    @Override public Ingredient getRepairIngredient() { return Ingredient.of(ModItems.DRAGONGLASS_SHARD.get()); }
}
