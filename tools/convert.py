"""Convert the AntiNaturaL Bedrock add-on resources into Forge 1.20.1 / GeckoLib resources.

Usage: python3 -I convert.py <extracted addon dir> <mod resources dir>
"""
import gzip
import io
import json
import os
import re
import shutil
import struct
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import nbtle  # noqa: E402
from PIL import Image  # noqa: E402

SRC = sys.argv[1]
OUT = sys.argv[2]
BP = os.path.join(SRC, "AntiNaturaL BP")
RP = os.path.join(SRC, "AntiNaturaL RP")
NS = "antinatural"
ASSETS = os.path.join(OUT, "assets", NS)
DATA = os.path.join(OUT, "data", NS)


def load(p):
    s = open(p, encoding="utf-8-sig").read()
    s = re.sub(r"(?m)^\s*//.*$", "", s)
    return json.loads(s)


def dump(obj, path, indent=None):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=indent, separators=None if indent else (",", ":"))


def copy(src, dst):
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    shutil.copyfile(src, dst)


# --------------------------------------------------------------------------- textures

def square_png(src, dst, size=None):
    """Item icons in Java must be square; pad/resize Bedrock icons that are not."""
    im = Image.open(src).convert("RGBA")
    w, h = im.size
    if w == h and (size is None or w == size) and (w & (w - 1)) == 0:
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        im.save(dst)
        return
    side = max(w, h)
    canvas = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    canvas.paste(im, ((side - w) // 2, (side - h) // 2))
    # power-of-two sizes keep the block/item atlas mipmaps intact
    target = size or (32 if side <= 32 else 64)
    resample = Image.NEAREST if side <= 96 else Image.LANCZOS
    canvas = canvas.resize((target, target), resample)
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    canvas.save(dst)


DRAGON_VARIANTS = [
    "autumn_orange", "albino", "albino_floss", "bronze_jade", "brown", "celestial_blue", "cream_gold",
    "cream_gold_white_forehead", "dream_blue", "emerald_green", "end_purple", "forest_green", "ice_blue",
    "moss_green", "pale_faced", "pale_gray", "pale_white", "prisma_blue", "red_and_black", "royal_red",
    "scarlet_black", "undead_blue",
]


def convert_entity_textures():
    desc = load(os.path.join(RP, "entity/robust_dragon.json"))["minecraft:client_entity"]["description"]
    tex = desc["textures"]
    for stage in ["baby", "young", "young_saddled", "adult", "adult_saddled"]:
        for v in DRAGON_VARIANTS:
            key = f"{stage}_{v}"
            path = tex.get(key)
            src = os.path.join(RP, path + ".png") if path else None
            if not src or not os.path.exists(src):
                # fall back to the unsaddled texture, then to autumn orange
                alt = tex.get(key.replace("_saddled", ""))
                src = os.path.join(RP, alt + ".png") if alt else None
                if not src or not os.path.exists(src):
                    src = os.path.join(RP, tex[f"{stage}_autumn_orange"] + ".png")
                print("  dragon texture fallback:", key, "->", os.path.basename(src))
            copy(src, os.path.join(ASSETS, f"textures/entity/robust_dragon/{stage}_{v}.png"))

    copy(os.path.join(RP, "textures/entity/robust_dragon_egg/scarlet_black_egg.png"),
         os.path.join(ASSETS, "textures/entity/robust_dragon_egg/scarlet_black.png"))
    copy(os.path.join(RP, "textures/entity/incubator/incubator_empty.png"),
         os.path.join(ASSETS, "textures/entity/incubator/empty.png"))
    copy(os.path.join(RP, "textures/entity/incubator/incubator_scarlet_black_egg.png"),
         os.path.join(ASSETS, "textures/entity/incubator/scarlet_black.png"))

    for age in ["adult", "baby"]:
        d = os.path.join(RP, "textures/entity/direwolf", age)
        for f in os.listdir(d):
            copy(os.path.join(d, f), os.path.join(ASSETS, f"textures/entity/direwolf/{age}/{f.lower()}"))

    d = os.path.join(RP, "textures/entity/unicorn")
    for f in os.listdir(d):
        copy(os.path.join(d, f), os.path.join(ASSETS, f"textures/entity/unicorn/{f.lower()}"))


ITEM_ICONS = {
    "robust_dragon_spawn_egg": "robust_dragon_spawn_egg",
    "direwolf_spawn_egg": "direwolf_spawn_egg",
    "unicorn_spawn_egg": "unicorn_spawn_egg",
    "scarlet_black_robust_dragon_egg": "scarlet_black_robust_dragon_egg",
    "dragon_saddle": "dragon_saddle",
    "dracarys_skill": "dracarys_skill",
    "soves_skill": "soves_skill",
    "whip": "whip6",
    "incubator_item": "incubator_item",
    "dragonglass_dagger": "dragonglass_dagger",
    "dragonglass_shard": "dragonglass_shard",
    "unicorn_walk_skill": "walk_skill_unicorn",
    "unicorn_gallop_skill": "gallop_skill_unicorn",
    "unicorn_cram_skill": "unicorn_cram_skill",
    "unicorn_kick_skill": "kick_skill_unicorn",
    "unicorn_horn_attack_skill": "unicorn_horn_attack_skill",
    "unicorn_prepare_horn_skill": "prepare_horn_attack_skill",
    "empty_unicorn_skill": "empty_zorse_skill",
    "reins": "reins",
    "unicorn_horn": "unicorn_horn",
    "weirwood_sapling": "weirwood_sapling_placer",
}

BLOCK_TEXTURES = [
    "nest_block_burned", "nest_block_dry", "nest_block_embers", "stripped_weirwood_log_side",
    "stripped_weirwood_log_top", "weirwood_carved_log", "weirwood_leaves", "weirwood_log_side",
    "weirwood_log_top", "weirwood_planks", "weirwood_sapling",
]


def convert_item_block_textures():
    for item, icon in ITEM_ICONS.items():
        square_png(os.path.join(RP, f"textures/items/{icon}.png"), os.path.join(ASSETS, f"textures/item/{item}.png"))
    for b in BLOCK_TEXTURES:
        copy(os.path.join(RP, f"textures/blocks/{b}.png"), os.path.join(ASSETS, f"textures/block/{b}.png"))
    for f in os.listdir(os.path.join(RP, "textures/particles/dat/dragon_fire")):
        pass
    # mod logo for the mods list
    square_png(os.path.join(BP, "pack_icon.png"), os.path.join(OUT, "logo.png"), 128)


# --------------------------------------------------------------------------- geometry

def convert_geo(src_name, dst_name):
    d = load(os.path.join(RP, "models/entity", src_name))
    d["format_version"] = "1.12.0"
    for g in d["minecraft:geometry"]:
        for b in g.get("bones", []):
            for c in b.get("cubes", []):
                uv = c.get("uv")
                if isinstance(uv, dict):
                    for face, fd in list(uv.items()):
                        fd.pop("uv_rotation", None)
                        fd.pop("material_instance", None)
            b.pop("binding", None)
            b.pop("texture_meshes", None)
    dump(d, os.path.join(ASSETS, "geo", dst_name))


# --------------------------------------------------------------------------- animations

MOLANG_REPLACEMENTS = [
    (r"\bq\.", "query."),
    (r"\bv\.", "variable."),
    (r"\bMath\.", "math."),
    (r"query\.head_x_rotation(\s*\(\s*\d*\s*\))?", "variable.head_x_rotation"),
    (r"query\.target_x_rotation(\s*\(\s*\d*\s*\))?", "variable.head_x_rotation"),
    (r"query\.body_y_rotation(\s*\(\s*\d*\s*\))?", "0"),
]
ALLOWED_IDENT = re.compile(r"^(math\.[a-z_]+|query\.anim_time|query\.life_time|variable\.(tilt|updown|uphill_pitch|head_x_rotation))$")


def fix_expr(v):
    if isinstance(v, (int, float)):
        return v
    if isinstance(v, str):
        s = v.strip().rstrip(";")
        try:
            return float(s)
        except ValueError:
            pass
        for pat, rep in MOLANG_REPLACEMENTS:
            s = re.sub(pat, rep, s)
        s = s.replace("Math.", "math.")
        for ident in re.findall(r"[A-Za-z_][A-Za-z_0-9]*(?:\.[A-Za-z_][A-Za-z_0-9]*)+", s):
            if not ALLOWED_IDENT.match(ident.lower()):
                print("    unsupported molang identifier, zeroed:", ident, "in", v)
                s = s.replace(ident, "0")
        return s
    return v


def fix_vec(v):
    """Bedrock allows a single value for all axes; GeckoLib wants a 3-element array."""
    if isinstance(v, list):
        if len(v) == 1:
            v = v * 3
        return [fix_expr(x) for x in v]
    if isinstance(v, dict):
        out = {}
        for k, x in v.items():
            if k in ("pre", "post"):
                out[k] = fix_vec(x)
            elif k == "lerp_mode":
                out[k] = x
            else:
                out[k] = x
        return out
    e = fix_expr(v)
    return [e, e, e]


def fix_channel(ch):
    if isinstance(ch, dict) and ch and all(re.match(r"^-?[0-9.]+$", k) for k in ch.keys()):
        out = {}
        for t, kv in ch.items():
            key = str(float(t)) if "." not in t else t
            out[key] = fix_vec(kv)
        return out
    return fix_vec(ch)


def fix_animation(a):
    a = dict(a)
    a.pop("timeline", None)
    a.pop("anim_time_update", None)
    a.pop("blend_weight", None)
    a.pop("start_delay", None)
    a.pop("loop_delay", None)
    a.pop("override_previous_animation", None)
    if isinstance(a.get("animation_length"), str):
        a.pop("animation_length")
    a.pop("sound_effects", None)
    a.pop("particle_effects", None)
    bones = {}
    for bname, bd in a.get("bones", {}).items():
        nb = {}
        for chan in ("rotation", "position", "scale"):
            if chan in bd:
                nb[chan] = fix_channel(bd[chan])
        bones[bname] = nb
    a["bones"] = bones
    if "loop" in a and isinstance(a["loop"], str) and a["loop"] not in ("hold_on_last_frame",):
        a["loop"] = a["loop"].lower() == "true"
    return a


def anim_file(*sources, only=None, rename=None):
    """Merge animations from several Bedrock files. only: dict file -> list of names to take."""
    merged = {}
    for src in sources:
        d = load(os.path.join(RP, "animations", src))
        for name, a in d["animations"].items():
            if only and src in only and name not in only[src]:
                continue
            merged[(rename or {}).get(name, name)] = fix_animation(a)
    return {"format_version": "1.8.0", "animations": merged}


def convert_animations():
    out = os.path.join(ASSETS, "animations")
    dump(anim_file("robust_dragon_baby.animation.json"), os.path.join(out, "robust_dragon_baby.animation.json"))
    dump(anim_file("robust_dragon_young.animation.json", "saddle_scale__decider_shit_idk.animation.json"),
         os.path.join(out, "robust_dragon_young.animation.json"))
    dump(anim_file("robust_dragon_adult.animation.json", "robust_dragon_young.animation.json",
                   "saddle_scale__decider_shit_idk.animation.json",
                   only={"robust_dragon_young.animation.json": ["animation.robust_dragon.young.blink_natural_action",
                                                               "animation.robust_dragon.young.open_eyes_base"]}),
         os.path.join(out, "robust_dragon_adult.animation.json"))
    dump(anim_file("robust_dragon_egg.animation.json", "dragon_egg.animation.json"),
         os.path.join(out, "dragon_egg.animation.json"))
    dump(anim_file("incubator.animation.json"), os.path.join(out, "incubator.animation.json"))
    dump(anim_file("adult_direwolf.animation.json", "direwolf.animation.json",
                   only={"direwolf.animation.json": ["animation.direwolf.blink", "animation.direwolf.base_open_eyes"]}),
         os.path.join(out, "adult_direwolf.animation.json"))
    dump(anim_file("baby_direwolf.animation.json"), os.path.join(out, "baby_direwolf.animation.json"))
    dump(anim_file("unicorn.animation.json"), os.path.join(out, "unicorn.animation.json"))


def convert_models():
    convert_geo("drogon_baby.geo.json", "robust_dragon_baby.geo.json")
    convert_geo("robust_dragon_young.geo.json", "robust_dragon_young.geo.json")
    convert_geo("robust_dragon_adult.geo.json", "robust_dragon_adult.geo.json")
    convert_geo("robust_dragon_egg.geo.json", "dragon_egg.geo.json")
    convert_geo("incubator.geo.json", "incubator.geo.json")
    convert_geo("adult_direwolf.geo.json", "adult_direwolf.geo.json")
    convert_geo("baby_direwolf.geo.json", "baby_direwolf.geo.json")
    convert_geo("unicorn.geo.json", "unicorn.geo.json")


# --------------------------------------------------------------------------- sounds

def convert_sounds():
    sd = load(os.path.join(RP, "sounds/sound_definitions.json"))["sound_definitions"]
    out = {}
    for name, d in sd.items():
        key = name  # direwolf.howl etc.
        sounds = []
        for s in d["sounds"]:
            if isinstance(s, str):
                s = {"name": s}
            fn = os.path.basename(s["name"])
            copy(os.path.join(RP, "sounds", fn + ".ogg"), os.path.join(ASSETS, "sounds/direwolf", fn.split(".", 1)[1] + ".ogg"))
            entry = {"name": f"{NS}:direwolf/{fn.split('.', 1)[1]}"}
            if "volume" in s:
                entry["volume"] = max(0.3, float(s["volume"]) * 4)
            if "pitch" in s:
                entry["pitch"] = s["pitch"]
            sounds.append(entry)
        out[key] = {"subtitle": f"subtitles.{NS}.{key}", "sounds": sounds}
    dump(out, os.path.join(ASSETS, "sounds.json"), indent=2)


# --------------------------------------------------------------------------- structures

DATA_VERSION = 3465  # 1.20.1


class W:
    def __init__(self):
        self.b = io.BytesIO()

    def raw(self, fmt, v):
        self.b.write(struct.pack(">" + fmt, v))

    def string(self, s):
        e = s.encode("utf-8")
        self.raw("H", len(e))
        self.b.write(e)


def tag_of(v):
    if isinstance(v, bool):
        return 1
    if isinstance(v, int):
        return 3
    if isinstance(v, float):
        return 6
    if isinstance(v, str):
        return 8
    if isinstance(v, list):
        return 9
    if isinstance(v, dict):
        return 10
    raise TypeError(v)


def write_payload(w, v, t=None):
    t = t or tag_of(v)
    if t == 1:
        w.raw("b", int(v))
    elif t == 3:
        w.raw("i", v)
    elif t == 5:
        w.raw("f", v)
    elif t == 6:
        w.raw("d", v)
    elif t == 8:
        w.string(v)
    elif t == 9:
        et = tag_of(v[0]) if v else 0
        w.raw("b", et)
        w.raw("i", len(v))
        for x in v:
            write_payload(w, x, et)
    elif t == 10:
        for k, x in v.items():
            if isinstance(x, tuple):  # explicit (tag, value)
                tt, xv = x
            else:
                tt, xv = tag_of(x), x
            w.raw("b", tt)
            w.string(k)
            write_payload(w, xv, tt)
        w.raw("b", 0)


def write_nbt_gz(obj, path):
    w = W()
    w.raw("b", 10)
    w.string("")
    write_payload(w, obj, 10)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with gzip.open(path, "wb") as f:
        f.write(w.b.getvalue())


STAIR_DIR = {0: "east", 1: "west", 2: "south", 3: "north"}


def map_block(name, states, bed):
    """Return (java_name, properties) or None to skip."""
    n = name.split(":", 1)[1]
    ns = name.split(":", 1)[0]
    if ns in ("heart", "dat"):
        if n == "weirwood_log":
            return f"{NS}:weirwood_log", {"axis": "y"}
        if n == "weirwood_leaves":
            return f"{NS}:weirwood_leaves", {"persistent": "true", "distance": "1", "waterlogged": "false"}
        return f"{NS}:{n}", {}
    if n == "air":
        return None
    if n in ("cobblestone_slab", "normal_stone_slab", "cobblestone_double_slab", "normal_stone_double_slab"):
        base = "cobblestone_slab" if "cobblestone" in n else "stone_slab"
        if "double" in n:
            typ = "double"
        else:
            typ = "top" if states.get("minecraft:vertical_half") == "top" else "bottom"
        return f"minecraft:{base}", {"type": typ, "waterlogged": "false"}
    if n == "stone_stairs":
        return "minecraft:stone_stairs", {
            "facing": STAIR_DIR[states.get("weirdo_direction", 0)],
            "half": "top" if states.get("upside_down_bit") else "bottom",
            "shape": "straight", "waterlogged": "false"}
    if n == "skeleton_skull":
        rot = int(round((bed or {}).get("Rotation", 0) / 22.5)) % 16
        return "minecraft:skeleton_skull", {"rotation": str(rot)}
    if n == "chest":
        return "minecraft:chest", {"facing": states.get("minecraft:cardinal_direction", "north"), "type": "single",
                                   "waterlogged": "false"}
    if n == "short_grass":
        return "minecraft:grass", {}
    if n == "grass_block":
        return "minecraft:grass_block", {"snowy": "false"}
    return f"minecraft:{n}", {}


def convert_structure(src, dst, keep_air=False, nest_spawner_out=None):
    d = nbtle.plain(nbtle.read_le(open(os.path.join(BP, "structures", src + ".mcstructure"), "rb").read()))
    sx, sy, sz = d["size"]
    st = d["structure"]
    idx = st["block_indices"][0]
    pal = st["palette"]["default"]["block_palette"]
    bpd = st["palette"]["default"].get("block_position_data", {})
    jpal = []
    jkey = {}
    blocks = []
    for x in range(sx):
        for y in range(sy):
            for z in range(sz):
                i = (x * sy + y) * sz + z
                pi = idx[i]
                if pi < 0:
                    continue
                p = pal[pi]
                bed = bpd.get(str(i), {}).get("block_entity_data")
                m = map_block(p["name"], p.get("states", {}), bed)
                if m is None:
                    continue
                name, props = m
                key = (name, tuple(sorted(props.items())))
                if key not in jkey:
                    jkey[key] = len(jpal)
                    e = {"Name": name}
                    if props:
                        e["Properties"] = dict(sorted(props.items()))
                    jpal.append(e)
                blk = {"pos": [x, y, z], "state": jkey[key]}
                if name == "minecraft:chest":
                    blk["nbt"] = {"id": "minecraft:chest", "LootTable": f"{NS}:chests/dragon_nest", "Items": []}
                if name == "minecraft:skeleton_skull":
                    blk["nbt"] = {"id": "minecraft:skull"}
                blocks.append(blk)
    if not blocks:
        raise SystemExit("empty structure " + src)
    ox, oy, oz = d["structure_world_origin"]
    spawners = []
    for e in st.get("entities", []):
        if e.get("identifier") == "dat:nest_spawner":
            px, py, pz = e["Pos"]
            spawners.append([px - ox, py - oy, pz - oz])
    obj = {
        "DataVersion": DATA_VERSION,
        "size": [sx, sy, sz],
        "palette": jpal,
        "blocks": blocks,
        "entities": [],
    }
    # lists of ints / doubles need explicit typing
    obj["size"] = (9, [sx, sy, sz])
    write_nbt_gz_struct(obj, os.path.join(DATA, "structures", dst + ".nbt"))
    print(f"  structure {dst}: size {sx}x{sy}x{sz}, {len(blocks)} blocks, palette {len(jpal)}, spawners {spawners}")
    return spawners


def write_nbt_gz_struct(obj, path):
    obj = dict(obj)
    obj["size"] = obj["size"][1]
    write_nbt_gz(obj, path)


def main():
    if os.path.exists(os.path.join(OUT, "assets")):
        shutil.rmtree(os.path.join(OUT, "assets"))
    for sub in ("structures",):
        p = os.path.join(DATA, sub)
        if os.path.exists(p):
            shutil.rmtree(p)
    print("textures")
    convert_entity_textures()
    convert_item_block_textures()
    print("models")
    convert_models()
    print("animations")
    convert_animations()
    print("sounds")
    convert_sounds()
    print("structures")
    convert_structure("weirwoodv3", "weirwood_tree")
    sp = convert_structure("wild_dragon_nest", "wild_dragon_nest")
    with open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "nest_spawner_pos.json"), "w") as f:
        json.dump(sp, f)


main()
