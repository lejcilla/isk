package com.antinatural.registry;

import com.antinatural.AntiNatural;
import com.antinatural.item.DragonEggItem;
import com.antinatural.item.IncubatorItem;
import com.antinatural.item.LoreItem;
import com.antinatural.item.ModTiers;
import com.antinatural.item.SkillItem;
import com.antinatural.item.WhipItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.function.Supplier;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, AntiNatural.MODID);

    // blocks
    public static final RegistryObject<Item> WEIRWOOD_LOG = block(ModBlocks.WEIRWOOD_LOG);
    public static final RegistryObject<Item> STRIPPED_WEIRWOOD_LOG = block(ModBlocks.STRIPPED_WEIRWOOD_LOG);
    public static final RegistryObject<Item> CARVED_WEIRWOOD_LOG = block(ModBlocks.CARVED_WEIRWOOD_LOG);
    public static final RegistryObject<Item> WEIRWOOD_PLANKS = block(ModBlocks.WEIRWOOD_PLANKS);
    public static final RegistryObject<Item> WEIRWOOD_LEAVES = block(ModBlocks.WEIRWOOD_LEAVES);
    public static final RegistryObject<Item> WEIRWOOD_SAPLING = block(ModBlocks.WEIRWOOD_SAPLING);
    public static final RegistryObject<Item> NEST_BLOCK_DRY = block(ModBlocks.NEST_BLOCK_DRY);
    public static final RegistryObject<Item> NEST_BLOCK_EMBERS = block(ModBlocks.NEST_BLOCK_EMBERS);
    public static final RegistryObject<Item> NEST_BLOCK_BURNED = block(ModBlocks.NEST_BLOCK_BURNED);

    // materials and gear
    public static final RegistryObject<Item> DRAGONGLASS_SHARD = ITEMS.register("dragonglass_shard", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> DRAGONGLASS_DAGGER = ITEMS.register("dragonglass_dagger",
            () -> new SwordItem(ModTiers.DRAGONGLASS, 3, -2.0f, new Item.Properties().rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> DRAGON_SADDLE = ITEMS.register("dragon_saddle",
            () -> new LoreItem(new Item.Properties().stacksTo(1), "item.antinatural.dragon_saddle.desc"));
    public static final RegistryObject<Item> REINS = ITEMS.register("reins",
            () -> new LoreItem(new Item.Properties().stacksTo(1), "item.antinatural.reins.desc"));
    public static final RegistryObject<Item> WHIP = ITEMS.register("whip", () -> new WhipItem(new Item.Properties().stacksTo(1).durability(128)));
    public static final RegistryObject<Item> UNICORN_HORN = ITEMS.register("unicorn_horn", () -> new Item(new Item.Properties().rarity(Rarity.RARE)));

    // dragons
    public static final RegistryObject<Item> SCARLET_BLACK_ROBUST_DRAGON_EGG = ITEMS.register("scarlet_black_robust_dragon_egg",
            () -> new DragonEggItem(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC), 20));
    public static final RegistryObject<Item> INCUBATOR_ITEM = ITEMS.register("incubator_item", () -> new IncubatorItem(new Item.Properties().stacksTo(1)));

    // skills (also usable while riding, instead of the Bedrock hotbar swap)
    public static final RegistryObject<Item> DRACARYS_SKILL = skill("dracarys_skill", SkillItem.Skill.DRACARYS);
    public static final RegistryObject<Item> SOVES_SKILL = skill("soves_skill", SkillItem.Skill.ROAR);
    public static final RegistryObject<Item> UNICORN_WALK_SKILL = skill("unicorn_walk_skill", SkillItem.Skill.WALK);
    public static final RegistryObject<Item> UNICORN_GALLOP_SKILL = skill("unicorn_gallop_skill", SkillItem.Skill.GALLOP);
    public static final RegistryObject<Item> UNICORN_CRAM_SKILL = skill("unicorn_cram_skill", SkillItem.Skill.CRAM);
    public static final RegistryObject<Item> UNICORN_KICK_SKILL = skill("unicorn_kick_skill", SkillItem.Skill.KICK);
    public static final RegistryObject<Item> UNICORN_PREPARE_HORN_SKILL = skill("unicorn_prepare_horn_skill", SkillItem.Skill.HORN_CHARGE);
    public static final RegistryObject<Item> UNICORN_HORN_ATTACK_SKILL = skill("unicorn_horn_attack_skill", SkillItem.Skill.HORN_ATTACK);
    public static final RegistryObject<Item> EMPTY_UNICORN_SKILL = skill("empty_unicorn_skill", SkillItem.Skill.NONE);

    // spawn eggs (custom textures, so no tint)
    public static final RegistryObject<Item> ROBUST_DRAGON_SPAWN_EGG = ITEMS.register("robust_dragon_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.ROBUST_DRAGON, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final RegistryObject<Item> DIREWOLF_SPAWN_EGG = ITEMS.register("direwolf_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.DIREWOLF, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final RegistryObject<Item> UNICORN_SPAWN_EGG = ITEMS.register("unicorn_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.UNICORN, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));

    private static RegistryObject<Item> block(RegistryObject<? extends Block> block) {
        return ITEMS.register(block.getId().getPath(), () -> new BlockItem(block.get(), new Item.Properties()));
    }

    private static RegistryObject<Item> skill(String name, SkillItem.Skill skill) {
        return ITEMS.register(name, () -> new SkillItem(new Item.Properties().stacksTo(1), skill));
    }

    public static Supplier<Item>[] all() {
        @SuppressWarnings("unchecked")
        Supplier<Item>[] arr = ITEMS.getEntries().toArray(new Supplier[0]);
        return arr;
    }
}
