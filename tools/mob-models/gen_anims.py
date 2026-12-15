"""Writes GeckoLib animation JSON for the Gravewarden.

Angles are written the way the sketch model (mobs.js) is posed: x>0 tips a part forward
(toward the mob's face). They are converted to GeckoLib/Bedrock space on output: (x, -y, -z).
Every value is ADDED to the bone's rest pose from the model.
Run: python3 gen_anims.py <out.animation.json>
"""
import json, sys

def rot(x=0, y=0, z=0):
    return [round(x, 2), round(-y, 2), round(-z, 2)]

def kf(frames, fn):
    """frames: list of (time, values); fn converts values to a json vector."""
    return {f"{t:.3f}".rstrip('0').rstrip('.') if t else "0.0": fn(*v) for t, v in frames}

def bone(rotation=None, position=None, scale=None):
    out = {}
    if rotation: out["rotation"] = kf(rotation, rot)
    if position: out["position"] = kf(position, lambda x=0, y=0, z=0: [x, y, z])
    if scale: out["scale"] = kf(scale, lambda s: [s, s, s])
    return out

A = {}

A["idle"] = dict(loop=True, length=3.0, bones={
    "torso": bone(rotation=[(0, (0,)), (1.5, (3,)), (3.0, (0,))]),
    "head": bone(rotation=[(0, (0, 0)), (1.0, (-2, 4)), (2.0, (2, -4)), (3.0, (0, 0))]),
    "jaw": bone(rotation=[(0, (0,)), (1.5, (6,)), (3.0, (0,))]),
    "arm_r": bone(rotation=[(0, (0,)), (1.5, (-3,)), (3.0, (0,))]),
    "arm_l": bone(rotation=[(0, (0, 0, 0)), (1.5, (-4, 0, 3)), (3.0, (0, 0, 0))]),
    "claw_l": bone(rotation=[(0, (0,)), (0.75, (-8,)), (1.5, (0,)), (2.25, (-8,)), (3.0, (0,))]),
    "sacs": bone(scale=[(0, (1,)), (1.5, (1.08,)), (3.0, (1,))]),
})

W = 1.6  # heavy, slow stride
A["walk"] = dict(loop=True, length=W, bones={
    "root": bone(position=[(0, (0, 0)), (W/4, (0, -1.5)), (W/2, (0, 0)), (3*W/4, (0, -1.5)), (W, (0, 0))]),
    "leg_l": bone(rotation=[(0, (-24,)), (W/2, (22,)), (W, (-24,))]),
    "leg_r": bone(rotation=[(0, (22,)), (W/2, (-24,)), (W, (22,))]),
    "shin_l": bone(rotation=[(0, (10,)), (W/4, (28,)), (W/2, (2,)), (W, (10,))]),
    "shin_r": bone(rotation=[(0, (2,)), (W/2, (10,)), (3*W/4, (28,)), (W, (2,))]),
    "torso": bone(rotation=[(0, (0, 4, 3)), (W/2, (0, -4, -3)), (W, (0, 4, 3))]),
    "head": bone(rotation=[(0, (0, -3, -2)), (W/2, (0, 3, 2)), (W, (0, -3, -2))]),
    "arm_r": bone(rotation=[(0, (8,)), (W/2, (-10,)), (W, (8,))]),
    "arm_l": bone(rotation=[(0, (-16,)), (W/2, (14,)), (W, (-16,))]),
    "sacs": bone(scale=[(0, (1,)), (W/2, (1.05,)), (W, (1,))]),
})

# Overhead slam with the concrete fist. Server deals damage at 0.9 s (tick 18).
A["slam"] = dict(loop=False, length=1.6, bones={
    "arm_r": bone(rotation=[(0, (0, 0, 0)), (0.6, (-150, 0, 10)), (0.75, (-160, 0, 10)), (0.9, (-20, 0, 0)), (1.25, (-15, 0, 0)), (1.6, (0, 0, 0))]),
    "fist_r": bone(rotation=[(0, (0,)), (0.6, (20,)), (0.9, (-10,)), (1.6, (0,))]),
    "torso": bone(rotation=[(0, (0, 0)), (0.6, (-18, 12)), (0.9, (22, -6)), (1.25, (18, -4)), (1.6, (0, 0))]),
    "head": bone(rotation=[(0, (0,)), (0.6, (-15,)), (0.9, (10,)), (1.6, (0,))]),
    "jaw": bone(rotation=[(0, (0,)), (0.6, (25,)), (0.9, (8,)), (1.6, (0,))]),
    "root": bone(position=[(0, (0, 0)), (0.6, (0, 1)), (0.9, (0, -3)), (1.25, (0, -2.5)), (1.6, (0, 0))]),
    "leg_l": bone(rotation=[(0, (0,)), (0.9, (-20,)), (1.6, (0,))]),
    "leg_r": bone(rotation=[(0, (0,)), (0.9, (14,)), (1.6, (0,))]),
    "arm_l": bone(rotation=[(0, (0, 0, 0)), (0.6, (10, 0, 20)), (0.9, (-10, 0, 10)), (1.6, (0, 0, 0))]),
})

# Claw swipe across the body. Server deals damage at 0.45 s (tick 9).
A["swipe"] = dict(loop=False, length=0.9, bones={
    "torso": bone(rotation=[(0, (0, 0)), (0.3, (-4, 28)), (0.45, (10, -30)), (0.9, (0, 0))]),
    "arm_l": bone(rotation=[(0, (0, 0, 0)), (0.3, (-60, 0, 40)), (0.45, (-95, 0, -25)), (0.65, (-70, 0, -30)), (0.9, (0, 0, 0))]),
    "claw_l": bone(rotation=[(0, (0,)), (0.3, (-25,)), (0.45, (20,)), (0.9, (0,))]),
    "head": bone(rotation=[(0, (0, 0)), (0.3, (0, 15)), (0.45, (6, -15)), (0.9, (0, 0))]),
    "jaw": bone(rotation=[(0, (0,)), (0.45, (20,)), (0.9, (0,))]),
})

# Rears up, the back sacs swell and burst into walkers at 1.3 s (tick 26).
A["summon"] = dict(loop=False, length=2.0, bones={
    "torso": bone(rotation=[(0, (0,)), (0.8, (-22,)), (1.3, (-24,)), (1.5, (8,)), (2.0, (0,))]),
    "head": bone(rotation=[(0, (0,)), (0.8, (-25,)), (1.3, (-30,)), (2.0, (0,))]),
    "jaw": bone(rotation=[(0, (0,)), (0.8, (30,)), (1.3, (35,)), (2.0, (0,))]),
    "arm_r": bone(rotation=[(0, (0, 0, 0)), (0.8, (-30, 0, -25)), (1.5, (0, 0, 0))]),
    "arm_l": bone(rotation=[(0, (0, 0, 0)), (0.8, (-30, 0, 25)), (1.5, (0, 0, 0))]),
    "sacs": bone(scale=[(0, (1,)), (1.2, (1.5,)), (1.3, (0.4,)), (1.6, (0.4,)), (2.0, (1,))]),
})

A["roar"] = dict(loop=False, length=2.0, bones={
    "torso": bone(rotation=[(0, (0,)), (0.5, (-20,)), (1.6, (-22,)), (2.0, (0,))]),
    "head": bone(rotation=[(0, (0, 0)), (0.5, (-35, 0)), (0.9, (-35, 8)), (1.3, (-35, -8)), (1.6, (-35, 0)), (2.0, (0, 0))]),
    "jaw": bone(rotation=[(0, (0,)), (0.5, (38,)), (1.6, (38,)), (2.0, (0,))]),
    "arm_r": bone(rotation=[(0, (0, 0, 0)), (0.5, (-20, 0, -35)), (1.6, (-20, 0, -35)), (2.0, (0, 0, 0))]),
    "arm_l": bone(rotation=[(0, (0, 0, 0)), (0.5, (-20, 0, 35)), (1.6, (-20, 0, 35)), (2.0, (0, 0, 0))]),
})

# Falls forward onto its fist and stays down (played and held).
A["death"] = dict(loop="hold_on_last_frame", length=2.4, bones={
    "torso": bone(rotation=[(0, (0,)), (0.6, (-25,)), (1.6, (40,)), (2.4, (45,))]),
    "head": bone(rotation=[(0, (0,)), (0.6, (-30,)), (1.6, (20,)), (2.4, (25,))]),
    "jaw": bone(rotation=[(0, (0,)), (0.6, (35,)), (2.4, (30,))]),
    "leg_l": bone(rotation=[(0, (0,)), (1.6, (-60,)), (2.4, (-70,))]),
    "leg_r": bone(rotation=[(0, (0,)), (1.6, (-55,)), (2.4, (-65,))]),
    "shin_l": bone(rotation=[(0, (0,)), (1.6, (75,)), (2.4, (85,))]),
    "shin_r": bone(rotation=[(0, (0,)), (1.6, (70,)), (2.4, (80,))]),
    "root": bone(position=[(0, (0, 0)), (1.6, (0, -12)), (2.4, (0, -15))]),
    "arm_l": bone(rotation=[(0, (0, 0, 0)), (1.6, (-40, 0, 20)), (2.4, (-45, 0, 25))]),
    "sacs": bone(scale=[(0, (1,)), (1.6, (0.7,)), (2.4, (0.5,))]),
})

out = {"format_version": "1.8.0", "animations": {}}
for name, a in A.items():
    out["animations"][f"animation.gravewarden.{name}"] = {"loop": a["loop"], "animation_length": a["length"], "bones": a["bones"]}
json.dump(out, open(sys.argv[1], "w"), indent=1)
print("wrote", len(A), "animations")
