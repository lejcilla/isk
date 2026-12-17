"""Rider roar (R) for the Caraxes-family dragons, authored for Drogon.

Keys are additive on top of whatever the dragon is doing, in Bedrock convention (degrees; +x pitches
down, jaw +x opens). `python3 tools/roar_anim.py` writes anim/roar.animation.json with two clips:
  animation.adult_caraxes.roar         neck, head, jaw: played in every state
  animation.adult_caraxes.roar_ground  chest lean, tail and wings: weighted by how grounded the dragon is
On the ground the game's limb IK keeps the wing palms planted, so the wings stay down on the ground.
"""
import json, math, os, re

# ---------------------------------------------------------------- authored roar
# positive x = pitch down, jaw +x = open. Times in seconds; the action lasts 2.5 s (50 ticks).
def J(v):  # jaw tremble while the roar is held
    return f"{v}+1.2*math.sin(query.life_time*1300)"

ROAR = {
    # chest leans forward and down over the forelimbs (arching), the shoulders counter-rotate so the wings stay planted
    "drogon3": {"rotation": [(0, [0, 0, 0]), (0.35, [-2.5, 0, 0]), (0.85, [7, 0, 0]), (2.9, [7, 0, 0]), (3.5, [0, 0, 0])]},
    # neck reaches forward and down, then the head lifts back up so it roars straight ahead
    "Neck":    {"rotation": [(0, [0, 0, 0]), (0.35, [-4, 0, 0]), (0.85, [9, 0, 0]), (1.45, [10, 6, 0]),
                             (2.15, [9, -6, 0]), (2.75, [10, 2.5, 0]), (3.1, [6, 0, 0]), (3.5, [0, 0, 0])]},
    "Neck2":   {"rotation": [(0, [0, 0, 0]), (0.35, [-2, 0, 0]), (0.85, [5, 0, 0]), (1.45, [5, 5, 0]),
                             (2.15, [4.5, -5, 0]), (2.75, [5, 2, 0]), (3.1, [3, 0, 0]), (3.5, [0, 0, 0])]},
    "Neck4":   {"rotation": [(0, [0, 0, 0]), (0.35, [-1, 0, 0]), (0.85, [-5, 0, 0]), (1.45, [-5, 3.5, 0]),
                             (2.15, [-4.5, -3.5, 0]), (2.75, [-5, 1.5, 0]), (3.1, [-3, 0, 0]), (3.5, [0, 0, 0])]},
    "drogon2": {"rotation": [(0, [0, 0, 0]), (0.35, [-4, 0, 0]), (0.85, [-15, 0, 0]), (1.45, [-16, -4, -3]),
                             (2.15, [-15, 4, 3]), (2.75, [-16, -1.5, -1]), (3.1, [-9, 0, 0]), (3.5, [0, 0, 0])]},
    "jaw":     {"rotation": [(0, [0, 0, 0]), (0.35, [7, 0, 0]), (0.8, [J(48), 0, 0]), (2.7, [J(45), 0, 0]),
                             (3.05, [24, 0, 0]), (3.4, [0, 0, 0])]},
    "tongue":  {"rotation": [(0, [0, 0, 0]), (0.8, [-6, 0, 0]), (2.7, [-6, 0, 0]), (3.3, [0, 0, 0])]},
    "tongue2": {"rotation": [(0, [0, 0, 0]), (0.8, [-8, 0, 0]), (2.7, [-8, 0, 0]), (3.3, [0, 0, 0])]},
    "Tail":    {"rotation": [(0, [0, 0, 0]), (0.85, [-2, 0, 0]), (2.9, [-2, 0, 0]), (3.5, [0, 0, 0])]},
    "Tail2":   {"rotation": [(0, [0, 0, 0]), (1.0, [3, 0, 0]), (2.9, [3, 0, 0]), (3.5, [0, 0, 0])]},
}

# wings stay down on the ground: shoulders counter the chest lean, elbows lift a little (mantling) and the fingers fan out
WING_RIGHT = {
    "rightwing2": [(0, [0, 0, 0]), (0.35, [2.5, 0, 1]), (0.85, [-7, 0, 6]), (2.9, [-7, 0, 6]), (3.5, [0, 0, 0])],
    "rightwing4": [(0, [0, 0, 0]), (0.85, [0, 0, -4]), (2.9, [0, 0, -4]), (3.5, [0, 0, 0])],
    "rightwing13": [(0, [0, 0, 0]), (0.9, [0, 7, 0]), (2.9, [0, 7, 0]), (3.5, [0, 0, 0])],
    "rightwing5": [(0, [0, 0, 0]), (0.9, [0, 4.5, 0]), (2.9, [0, 4.5, 0]), (3.5, [0, 0, 0])],
    "rightwing1": [(0, [0, 0, 0]), (0.9, [0, 2, 0]), (2.9, [0, 2, 0]), (3.5, [0, 0, 0])],
}
ROAR_LENGTH = 3.5

# ---------------------------------------------------------------- molang
def molang(v, env):
    if isinstance(v, (int, float)): return float(v)
    s = v.strip()
    s2 = re.sub(r'(variable|query)\.(\w+)', lambda m: repr(float(env.get(m.group(2), 0.0))), s)
    s2 = s2.replace('math.sin', '_sin').replace('math.cos', '_cos').replace('math.max', 'max').replace('math.min', 'min')
    if not re.fullmatch(r"[0-9a-z_.+\-*/() ,e]*", s2): raise ValueError(s)
    return float(eval(s2, {"__builtins__": {}, "_sin": lambda d: math.sin(math.radians(d)),
                           "_cos": lambda d: math.cos(math.radians(d)), "max": max, "min": min}))

def catmull(keys, t, env):
    """keys: [(time, [x,y,z])] sampled like Bedrock catmullrom."""
    vals = [(k, [molang(c, env) for c in v]) for k, v in keys]
    if t <= vals[0][0]: return vals[0][1]
    if t >= vals[-1][0]: return vals[-1][1]
    for i in range(len(vals) - 1):
        if vals[i][0] <= t <= vals[i + 1][0]: break
    p0 = vals[max(i - 1, 0)][1]; p1 = vals[i][1]; p2 = vals[i + 1][1]; p3 = vals[min(i + 2, len(vals) - 1)][1]
    s = (t - vals[i][0]) / (vals[i + 1][0] - vals[i][0])
    return [0.5 * (2 * b + (-a + c) * s + (2 * a - 5 * b + 4 * c - d) * s * s + (-a + 3 * b - 3 * c + d) * s ** 3)
            for a, b, c, d in zip(p0, p1, p2, p3)]

def mirror(name): return name.replace("right", "left", 1)

def wing_keys(idle=None):
    out = {}
    for bone, keys in WING_RIGHT.items():
        out[bone] = {"rotation": keys}
        out[mirror(bone)] = {"rotation": [(t, [v[0], -v[1], -v[2]]) for t, v in keys]}
    return out

def to_bedrock_json(tracks, length):
    bones = {}
    for bone, chans in tracks.items():
        bones[bone] = {}
        for ch, keys in chans.items():
            bones[bone][ch] = {f"{t:g}": {"post": v, "lerp_mode": "catmullrom"} for t, v in keys}
    return {"loop": False, "animation_length": length, "bones": bones}


GROUND_BONES = {"drogon3", "Tail", "Tail2"}

if __name__ == "__main__":
    tracks = dict(ROAR)
    tracks.update(wing_keys())
    head = {b: v for b, v in tracks.items() if b not in GROUND_BONES and "wing" not in b}
    ground = {b: v for b, v in tracks.items() if b in GROUND_BONES or "wing" in b}
    out = {"format_version": "1.8.0", "animations": {
        "animation.adult_caraxes.roar": to_bedrock_json(head, ROAR_LENGTH),
        "animation.adult_caraxes.roar_ground": to_bedrock_json(ground, ROAR_LENGTH)}}
    path = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "anim", "roar.animation.json")
    with open(path, "w") as f:
        json.dump(out, f, indent=1)
    print("wrote", os.path.normpath(path))
