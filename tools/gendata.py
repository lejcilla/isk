"""Generate blockstates, models, lang, loot tables, recipes, tags and worldgen JSON for the port."""
import json
import os
import shutil
import sys

RES = sys.argv[1]
RP = sys.argv[2]
NS = "antinatural"
A = os.path.join(RES, "assets", NS)
D = os.path.join(RES, "data", NS)


def w(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write("\n")


def r(p):
    return f"{NS}:{p}"


# ---------------------------------------------------------------- blockstates & models
def cube_all(name, tex=None, render_type=None):
    m = {"parent": "minecraft:block/cube_all", "textures": {"all": r(f"block/{tex or name}")}}
    if render_type:
        m["render_type"] = render_type
    w(f"{A}/models/block/{name}.json", m)
    w(f"{A}/blockstates/{name}.json", {"variants": {"": {"model": r(f"block/{name}")}}})


def log(name, side, top):
    w(f"{A}/models/block/{name}.json", {"parent": "minecraft:block/cube_column",
                                       "textures": {"end": r(f"block/{top}"), "side": r(f"block/{side}")}})
    w(f"{A}/models/block/{name}_horizontal.json", {"parent": "minecraft:block/cube_column_horizontal",
                                                  "textures": {"end": r(f"block/{top}"), "side": r(f"block/{side}")}})
    w(f"{A}/blockstates/{name}.json", {"variants": {
        "axis=y": {"model": r(f"block/{name}")},
        "axis=z": {"model": r(f"block/{name}_horizontal"), "x": 90},
        "axis=x": {"model": r(f"block/{name}_horizontal"), "x": 90, "y": 90}}})


cube_all("weirwood_planks")
cube_all("weirwood_leaves", render_type="minecraft:cutout_mipped")
cube_all("nest_block_dry")
cube_all("nest_block_embers")
cube_all("nest_block_burned")
log("weirwood_log", "weirwood_log_side", "weirwood_log_top")
log("stripped_weirwood_log", "stripped_weirwood_log_side", "stripped_weirwood_log_top")
w(f"{A}/models/block/carved_weirwood_log.json", {"parent": "minecraft:block/orientable_with_bottom", "textures": {
    "top": r("block/weirwood_log_top"), "bottom": r("block/weirwood_log_top"),
    "side": r("block/weirwood_log_side"), "front": r("block/weirwood_carved_log")}})
w(f"{A}/blockstates/carved_weirwood_log.json", {"variants": {
    "facing=north": {"model": r("block/carved_weirwood_log")},
    "facing=east": {"model": r("block/carved_weirwood_log"), "y": 90},
    "facing=south": {"model": r("block/carved_weirwood_log"), "y": 180},
    "facing=west": {"model": r("block/carved_weirwood_log"), "y": 270}}})
w(f"{A}/models/block/weirwood_sapling.json", {"parent": "minecraft:block/cross", "render_type": "minecraft:cutout",
                                             "textures": {"cross": r("block/weirwood_sapling")}})
w(f"{A}/blockstates/weirwood_sapling.json", {"variants": {"stage=0": {"model": r("block/weirwood_sapling")},
                                                         "stage=1": {"model": r("block/weirwood_sapling")}}})

BLOCK_ITEMS = ["weirwood_log", "stripped_weirwood_log", "carved_weirwood_log", "weirwood_planks", "weirwood_leaves",
               "nest_block_dry", "nest_block_embers", "nest_block_burned"]
for b in BLOCK_ITEMS:
    w(f"{A}/models/item/{b}.json", {"parent": r(f"block/{b}")})
shutil.copyfile(os.path.join(RP, "textures/items/weirwood_sapling_placer.png"), f"{A}/textures/item/weirwood_sapling.png")
w(f"{A}/models/item/weirwood_sapling.json", {"parent": "minecraft:item/generated", "textures": {"layer0": r("item/weirwood_sapling")}})

ITEMS = ["robust_dragon_spawn_egg", "direwolf_spawn_egg", "unicorn_spawn_egg", "scarlet_black_robust_dragon_egg", "dragon_saddle",
         "dracarys_skill", "soves_skill", "whip", "incubator_item", "dragonglass_shard", "unicorn_walk_skill",
         "unicorn_gallop_skill", "unicorn_cram_skill", "unicorn_kick_skill", "unicorn_horn_attack_skill",
         "unicorn_prepare_horn_skill", "empty_unicorn_skill", "reins", "unicorn_horn"]
for i in ITEMS:
    w(f"{A}/models/item/{i}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": r(f"item/{i}")}})
w(f"{A}/models/item/dragonglass_dagger.json", {"parent": "minecraft:item/handheld", "textures": {"layer0": r("item/dragonglass_dagger")}})

# ---------------------------------------------------------------- lang
lang = {
    "itemGroup.antinatural": "AntiNaturaL",
    "block.antinatural.weirwood_log": "Weirwood Log",
    "block.antinatural.stripped_weirwood_log": "Stripped Weirwood Log",
    "block.antinatural.carved_weirwood_log": "Carved Weirwood Log",
    "block.antinatural.weirwood_planks": "Weirwood Planks",
    "block.antinatural.weirwood_leaves": "Weirwood Leaves",
    "block.antinatural.weirwood_sapling": "Weirwood Sapling",
    "block.antinatural.nest_block_dry": "Dry Nest Block",
    "block.antinatural.nest_block_embers": "Ember Nest Block",
    "block.antinatural.nest_block_burned": "Burned Nest Block",
    "item.antinatural.dragonglass_shard": "Dragonglass Shard",
    "item.antinatural.dragonglass_dagger": "Dragonglass Dagger",
    "item.antinatural.dragon_saddle": "Dragon Saddle",
    "item.antinatural.dragon_saddle.desc": "Use on a tamed young (or older) dragon to ride and steer it",
    "item.antinatural.reins": "Reins",
    "item.antinatural.reins.desc": "Equip on a tamed Unicorn to ride it and unlock its skills",
    "item.antinatural.whip": "Whip",
    "item.antinatural.unicorn_horn": "Unicorn Horn",
    "item.antinatural.scarlet_black_robust_dragon_egg": "Scarlet Black Robust Dragon Egg",
    "item.antinatural.dragon_egg.desc": "Place it, then set it on fire to hatch it",
    "item.antinatural.dragon_egg.incubated": "Incubated: hatches by itself once placed",
    "item.antinatural.incubator_item": "Dragon Egg Incubator",
    "item.antinatural.dracarys_skill": "Dracarys",
    "item.antinatural.soves_skill": "Roar",
    "item.antinatural.unicorn_walk_skill": "Walk",
    "item.antinatural.unicorn_gallop_skill": "Gallop",
    "item.antinatural.unicorn_cram_skill": "Cram",
    "item.antinatural.unicorn_kick_skill": "Kick",
    "item.antinatural.unicorn_prepare_horn_skill": "Prepare Horn Attack",
    "item.antinatural.unicorn_horn_attack_skill": "Horn Charge",
    "item.antinatural.empty_unicorn_skill": "Empty Slot",
    "item.antinatural.skill.desc": "Use while riding to trigger this skill",
    "item.antinatural.robust_dragon_spawn_egg": "Robust Dragon Spawn Egg",
    "item.antinatural.direwolf_spawn_egg": "Direwolf Spawn Egg",
    "item.antinatural.unicorn_spawn_egg": "Unicorn Spawn Egg",
    "entity.antinatural.robust_dragon": "Robust Dragon",
    "entity.antinatural.robust_dragon_egg": "Robust Dragon Egg",
    "entity.antinatural.incubator": "Dragon Egg Incubator",
    "entity.antinatural.dragon_fire_breath": "Dragon Fire",
    "entity.antinatural.direwolf": "Direwolf",
    "entity.antinatural.unicorn": "Unicorn",
    "key.categories.antinatural": "AntiNaturaL Mounts",
    "key.antinatural.ability_primary": "Mount ability (Dracarys / Horn charge / Howl)",
    "key.antinatural.ability_secondary": "Mount ability 2 (Roar / Kick / Growl)",
    "key.antinatural.descend": "Dragon: fly down",
    "message.antinatural.camera_distance": "Camera distance: %s blocks",
}
for s in ["idle", "growl", "howl", "run", "sleep", "fast_bite", "simple_bite", "stomp_bite", "side_bite", "pounce_bite"]:
    lang[f"subtitles.antinatural.direwolf.{s}"] = "Direwolf " + s.replace("_", " ")
w(f"{A}/lang/en_us.json", lang)

# ---------------------------------------------------------------- loot tables
def self_drop(name):
    w(f"{D}/loot_tables/blocks/{name}.json", {"type": "minecraft:block", "pools": [{
        "rolls": 1, "bonus_rolls": 0, "entries": [{"type": "minecraft:item", "name": r(name)}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


for b in ["weirwood_log", "stripped_weirwood_log", "carved_weirwood_log", "weirwood_planks", "weirwood_sapling",
          "nest_block_dry", "nest_block_embers", "nest_block_burned"]:
    self_drop(b)

SHEARS_OR_SILK = {"condition": "minecraft:any_of", "terms": [
    {"condition": "minecraft:match_tool", "predicate": {"items": ["minecraft:shears"]}},
    {"condition": "minecraft:match_tool", "predicate": {"enchantments": [{"enchantment": "minecraft:silk_touch", "levels": {"min": 1}}]}}]}
w(f"{D}/loot_tables/blocks/weirwood_leaves.json", {"type": "minecraft:block", "pools": [
    {"rolls": 1, "bonus_rolls": 0, "entries": [{"type": "minecraft:alternatives", "children": [
        {"type": "minecraft:item", "name": r("weirwood_leaves"), "conditions": [SHEARS_OR_SILK]},
        {"type": "minecraft:item", "name": r("weirwood_sapling"), "conditions": [
            {"condition": "minecraft:survives_explosion"},
            {"condition": "minecraft:table_bonus", "enchantment": "minecraft:fortune", "chances": [0.10, 0.125, 0.166, 0.2]}]}]}]},
    {"rolls": 1, "bonus_rolls": 0, "conditions": [{"condition": "minecraft:inverted", "term": SHEARS_OR_SILK}],
     "entries": [{"type": "minecraft:item", "name": "minecraft:stick", "conditions": [
         {"condition": "minecraft:table_bonus", "enchantment": "minecraft:fortune", "chances": [0.30, 0.35, 0.40, 0.50]}],
         "functions": [{"function": "minecraft:explosion_decay"}]}]}]})

w(f"{D}/loot_tables/entities/robust_dragon.json", {"type": "minecraft:entity", "pools": [{"rolls": 1, "entries": [{
    "type": "minecraft:item", "name": "minecraft:bone", "functions": [
        {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 0, "max": 2}},
        {"function": "minecraft:looting_enchant", "count": {"type": "minecraft:uniform", "min": 0, "max": 1}}]}]}]})
w(f"{D}/loot_tables/entities/direwolf.json", {"type": "minecraft:entity", "pools": []})
w(f"{D}/loot_tables/entities/unicorn.json", {"type": "minecraft:entity", "pools": [{"rolls": 1, "entries": [{
    "type": "minecraft:item", "name": "minecraft:mutton", "functions": [
        {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 2}},
        {"function": "minecraft:furnace_smelt", "conditions": [{"condition": "minecraft:entity_properties", "entity": "this",
                                                               "predicate": {"flags": {"is_on_fire": True}}}]},
        {"function": "minecraft:looting_enchant", "count": {"type": "minecraft:uniform", "min": 0, "max": 1}}]}]}]})
for e in ["robust_dragon_egg", "incubator"]:
    w(f"{D}/loot_tables/entities/{e}.json", {"type": "minecraft:entity", "pools": []})


def item_entry(name, weight, lo=1, hi=1):
    e = {"type": "minecraft:item", "name": name, "weight": weight}
    if hi > 1:
        e["functions"] = [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": lo, "max": hi}}]
    return e


w(f"{D}/loot_tables/chests/dragon_nest.json", {"type": "minecraft:chest", "pools": [
    {"rolls": {"type": "minecraft:uniform", "min": 3, "max": 6}, "entries": [
        item_entry("minecraft:bone", 20, 2, 6), item_entry("minecraft:gold_nugget", 15, 3, 9),
        item_entry("minecraft:gold_ingot", 8, 1, 3), item_entry("minecraft:iron_ingot", 10, 1, 4),
        item_entry("minecraft:coal", 10, 2, 6), item_entry("minecraft:obsidian", 6, 1, 3),
        item_entry(r("dragonglass_shard"), 8, 1, 3), item_entry("minecraft:leather", 8, 1, 4),
        item_entry("minecraft:cooked_beef", 8, 1, 4), item_entry("minecraft:emerald", 3, 1, 2),
        item_entry("minecraft:diamond", 2, 1, 1)]},
    {"rolls": 1, "entries": [item_entry(r("dragon_saddle"), 1), {"type": "minecraft:empty", "weight": 4}]},
    {"rolls": 1, "entries": [item_entry(r("scarlet_black_robust_dragon_egg"), 1), {"type": "minecraft:empty", "weight": 9}]}]})

# ---------------------------------------------------------------- recipes
def shapeless(name, ingredients, result, count=1):
    w(f"{D}/recipes/{name}.json", {"type": "minecraft:crafting_shapeless", "category": "misc",
                                  "ingredients": [{"item": i} for i in ingredients],
                                  "result": {"item": result, "count": count}})


def shaped(name, pattern, key, result, count=1, category="misc"):
    w(f"{D}/recipes/{name}.json", {"type": "minecraft:crafting_shaped", "category": category, "pattern": pattern,
                                  "key": {k: {"item": v} for k, v in key.items()},
                                  "result": {"item": result, "count": count}})


shapeless("weirwood_planks", [r("weirwood_log")], r("weirwood_planks"), 4)
shapeless("weirwood_planks_from_stripped", [r("stripped_weirwood_log")], r("weirwood_planks"), 4)
shapeless("weirwood_planks_from_carved", [r("carved_weirwood_log")], r("weirwood_planks"), 4)
shaped("weirwood_sapling", ["L", "S"], {"L": r("weirwood_leaves"), "S": "minecraft:stick"}, r("weirwood_sapling"))
shaped("dragon_saddle", ["LLL", "LLL", "III"], {"L": "minecraft:leather", "I": "minecraft:iron_ingot"}, r("dragon_saddle"))
# not in the Bedrock pre-release (creative only there); added so they can be obtained in survival
shaped("dragonglass_dagger", ["S", "S", "T"], {"S": r("dragonglass_shard"), "T": "minecraft:stick"}, r("dragonglass_dagger"), category="equipment")
shapeless("reins", ["minecraft:lead", "minecraft:leather", "minecraft:leather"], r("reins"))
shaped("whip", ["  S", " S ", "T  "], {"S": "minecraft:string", "T": "minecraft:stick"}, r("whip"))
shaped("incubator_item", ["IGI", "IFI", "III"], {"I": "minecraft:iron_ingot", "G": "minecraft:glass", "F": "minecraft:furnace"},
       r("incubator_item"))
for kind, t in [("smelting", 200), ("blasting", 100)]:
    w(f"{D}/recipes/dragonglass_shard_from_obsidian_{kind}.json", {
        "type": f"minecraft:{kind}", "category": "misc", "ingredient": {"item": "minecraft:obsidian"},
        "result": r("dragonglass_shard"), "experience": 0.5, "cookingtime": t})

# ---------------------------------------------------------------- tags
MC = os.path.join(RES, "data", "minecraft")
FORGE = os.path.join(RES, "data", "forge")


def tag(base, kind, name, values):
    w(f"{base}/tags/{kind}/{name}.json", {"replace": False, "values": values})


logs = [r("weirwood_log"), r("stripped_weirwood_log"), r("carved_weirwood_log")]
tag(D, "blocks", "weirwood_logs", logs)
tag(D, "items", "weirwood_logs", logs)
tag(MC, "blocks", "logs_that_burn", [f"#{NS}:weirwood_logs"])
tag(MC, "items", "logs_that_burn", [f"#{NS}:weirwood_logs"])
tag(MC, "blocks", "planks", [r("weirwood_planks")])
tag(MC, "items", "planks", [r("weirwood_planks")])
tag(MC, "blocks", "leaves", [r("weirwood_leaves")])
tag(MC, "items", "leaves", [r("weirwood_leaves")])
tag(MC, "blocks", "saplings", [r("weirwood_sapling")])
tag(MC, "items", "saplings", [r("weirwood_sapling")])
tag(MC, "blocks", "mineable/axe", logs + [r("weirwood_planks")])
tag(MC, "blocks", "mineable/hoe", [r("weirwood_leaves")])
tag(MC, "blocks", "mineable/pickaxe", [r("nest_block_dry"), r("nest_block_embers"), r("nest_block_burned")])
tag(MC, "items", "swords", [r("dragonglass_dagger")])

# biome tags for spawns / features
tag(D, "worldgen/biome", "has_weirwood", ["#minecraft:is_forest", "#minecraft:is_taiga"])
tag(D, "worldgen/biome", "has_dragon_nest", ["#minecraft:is_overworld"])
tag(D, "worldgen/biome", "spawns_direwolf", ["#minecraft:is_taiga", "minecraft:snowy_plains", "minecraft:grove",
                                              "minecraft:snowy_slopes", "minecraft:ice_spikes"])
tag(D, "worldgen/biome", "spawns_unicorn", ["minecraft:meadow", "minecraft:flower_forest", "minecraft:cherry_grove",
                                             "minecraft:sunflower_plains"])

# ---------------------------------------------------------------- worldgen
w(f"{D}/worldgen/configured_feature/weirwood_tree.json", {"type": r("weirwood_tree"), "config": {}})
w(f"{D}/worldgen/configured_feature/wild_dragon_nest.json", {"type": r("wild_dragon_nest"), "config": {}})
w(f"{D}/worldgen/placed_feature/weirwood_tree.json", {"feature": r("weirwood_tree"), "placement": [
    {"type": "minecraft:rarity_filter", "chance": 90},
    {"type": "minecraft:in_square"},
    {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"},
    {"type": "minecraft:biome"}]})
w(f"{D}/worldgen/placed_feature/wild_dragon_nest.json", {"feature": r("wild_dragon_nest"), "placement": [
    {"type": "minecraft:rarity_filter", "chance": 350},
    {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"},
    {"type": "minecraft:biome"}]})
w(f"{D}/forge/biome_modifier/add_weirwood_tree.json", {"type": "forge:add_features", "biomes": f"#{NS}:has_weirwood",
                                                      "features": r("weirwood_tree"), "step": "vegetal_decoration"})
w(f"{D}/forge/biome_modifier/add_wild_dragon_nest.json", {"type": "forge:add_features", "biomes": f"#{NS}:has_dragon_nest",
                                                         "features": r("wild_dragon_nest"), "step": "surface_structures"})
w(f"{D}/forge/biome_modifier/spawn_direwolf.json", {"type": "forge:add_spawns", "biomes": f"#{NS}:spawns_direwolf",
                                                   "spawners": {"type": r("direwolf"), "weight": 4, "minCount": 2, "maxCount": 4}})
w(f"{D}/forge/biome_modifier/spawn_unicorn.json", {"type": "forge:add_spawns", "biomes": f"#{NS}:spawns_unicorn",
                                                  "spawners": {"type": r("unicorn"), "weight": 3, "minCount": 1, "maxCount": 3}})
print("data generated")
