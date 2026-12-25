"""Writes GeckoLib animation JSON for every horde zombie, blighted and regular.

Same conventions as gen_anims.py: angles as the sketch model is posed (x>0 tips a part forward;
for arms and legs, negative x swings them forward/up; for forearms and shins, negative x bends the
elbow forward and positive x bends the knee back). Values are ADDED to the rest pose.
Bones: root, torso, head, jaw, arm_r, fore_r, arm_l, fore_l, leg_r, shin_r, leg_l, shin_l.

Attack timings (seconds) must match BlightedKind.java: the hit lands at "hit".
Run: python3 gen_blighted.py <out dir>
"""
import json, sys, os

def rot(x=0, y=0, z=0):
    return [round(x, 2), round(-y, 2), round(-z, 2)]

def kf(frames, fn):
    return {f"{t:.3f}".rstrip('0').rstrip('.') if t else "0.0": fn(*v) for t, v in frames}

def bone(rotation=None, position=None, scale=None):
    out = {}
    if rotation: out["rotation"] = kf(rotation, rot)
    if position: out["position"] = kf(position, lambda x=0, y=0, z=0: [x, y, z])
    if scale: out["scale"] = kf(scale, lambda s: [s, s, s])
    return out

def loop(length, **bones):
    return dict(loop=True, length=length, bones=bones)

def once(length, **bones):
    return dict(loop=False, length=length, bones=bones)

def write(name, anims, out):
    data = {"format_version": "1.8.0", "animations": {}}
    for k, a in anims.items():
        data["animations"][f"animation.{name}.{k}"] = {"loop": a["loop"], "animation_length": a["length"], "bones": a["bones"]}
    with open(os.path.join(out, f"{name}.animation.json"), "w") as f:
        json.dump(data, f, indent=1)

def cycle(length, a, b, phase=0.0):
    """Two-key swing a<->b over a loop, starting at a (phase shifts by half a cycle)."""
    if phase:
        a, b = b, a
    return [(0, a), (length / 2, b), (length, a)]

# ------------------------------------------------------------------ walker
def walker():
    A = {}
    A["idle"] = loop(3.2,
        torso=bone(rotation=[(0, (0, 0, 0)), (1.6, (3, 2, -2)), (3.2, (0, 0, 0))]),
        head=bone(rotation=[(0, (0, 0, 0)), (0.9, (4, -10, 3)), (1.0, (2, -4, 0)), (2.2, (-3, 6, -4)), (3.2, (0, 0, 0))]),
        jaw=bone(rotation=[(0, (0,)), (1.2, (10,)), (1.6, (2,)), (2.4, (8,)), (3.2, (0,))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (1.6, (6, 0, 3)), (3.2, (0, 0, 0))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (1.6, (-4, 0, -3)), (3.2, (0, 0, 0))]),
        fore_r=bone(rotation=[(0, (0,)), (1.6, (-8,)), (3.2, (0,))]),
        fore_l=bone(rotation=[(0, (-6,)), (1.6, (0,)), (3.2, (-6,))]),
    )
    W = 1.5  # dragging shamble, right leg limps
    A["walk"] = loop(W,
        root=bone(position=[(0, (0, 0)), (W / 4, (0, -0.8)), (W / 2, (0, 0)), (3 * W / 4, (0, -1.3)), (W, (0, 0))]),
        leg_r=bone(rotation=cycle(W, (-18,), (16,))),
        leg_l=bone(rotation=cycle(W, (22,), (-22,))),
        shin_r=bone(rotation=[(0, (6,)), (W / 2, (4,)), (3 * W / 4, (18,)), (W, (6,))]),
        shin_l=bone(rotation=[(0, (4,)), (W / 4, (26,)), (W / 2, (6,)), (W, (4,))]),
        torso=bone(rotation=[(0, (0, 5, 4)), (W / 2, (2, -5, -6)), (W, (0, 5, 4))]),
        head=bone(rotation=[(0, (0, -4, -5)), (W / 2, (3, 5, 6)), (W, (0, -4, -5))]),
        arm_r=bone(rotation=cycle(W, (6, 0, 0), (-8, 0, 2))),
        arm_l=bone(rotation=cycle(W, (-10, 0, 0), (8, 0, -2))),
        fore_r=bone(rotation=cycle(W, (-4,), (-12,))),
        fore_l=bone(rotation=cycle(W, (-14,), (-4,))),
        jaw=bone(rotation=[(0, (4,)), (W / 2, (10,)), (W, (4,))]),
    )
    # Lunges, grabs with both hands and bites. Hit at 0.5 s.
    A["bite"] = once(1.0,
        torso=bone(rotation=[(0, (0, 0)), (0.3, (-8, 0)), (0.5, (22, 0)), (0.7, (18, 0)), (1.0, (0, 0))]),
        head=bone(rotation=[(0, (0,)), (0.3, (-22,)), (0.5, (14,)), (0.7, (10,)), (1.0, (0,))]),
        jaw=bone(rotation=[(0, (0,)), (0.3, (40,)), (0.45, (40,)), (0.5, (0,)), (0.65, (12,)), (1.0, (0,))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.3, (-55, 0, -14)), (0.5, (-40, 0, 10)), (0.75, (-35, 0, 8)), (1.0, (0, 0, 0))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.3, (-75, 0, 14)), (0.5, (-62, 0, -10)), (0.75, (-55, 0, -8)), (1.0, (0, 0, 0))]),
        fore_r=bone(rotation=[(0, (0,)), (0.3, (-5,)), (0.5, (-38,)), (0.75, (-32,)), (1.0, (0,))]),
        fore_l=bone(rotation=[(0, (0,)), (0.3, (-5,)), (0.5, (-38,)), (0.75, (-32,)), (1.0, (0,))]),
        root=bone(position=[(0, (0, 0, 0)), (0.3, (0, 0, -1)), (0.5, (0, -0.5, 2.5)), (1.0, (0, 0, 0))]),
    )
    # Big overhand claw with the right arm. Hit at 0.4 s.
    A["claw"] = once(0.8,
        torso=bone(rotation=[(0, (0, 0)), (0.25, (-6, -22)), (0.4, (16, 20)), (0.55, (12, 16)), (0.8, (0, 0))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.25, (-110, 0, -35)), (0.4, (10, 0, 25)), (0.55, (15, 0, 20)), (0.8, (0, 0, 0))]),
        fore_r=bone(rotation=[(0, (0,)), (0.25, (-50,)), (0.4, (-5,)), (0.8, (0,))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.25, (12, 0, 8)), (0.4, (-10, 0, -6)), (0.8, (0, 0, 0))]),
        head=bone(rotation=[(0, (0, 0)), (0.25, (-12, -10)), (0.4, (8, 12)), (0.8, (0, 0))]),
        jaw=bone(rotation=[(0, (0,)), (0.25, (30,)), (0.4, (18,)), (0.8, (0,))]),
    )
    # Woken up / spotted you: head snaps back, jaw wide (1.2 s).
    A["alert"] = once(1.2,
        torso=bone(rotation=[(0, (0,)), (0.3, (-14,)), (0.9, (-12,)), (1.2, (0,))]),
        head=bone(rotation=[(0, (0, 0)), (0.2, (-30, 8)), (0.5, (-30, -8)), (0.9, (-28, 0)), (1.2, (0, 0))]),
        jaw=bone(rotation=[(0, (0,)), (0.2, (45,)), (0.9, (45,)), (1.2, (0,))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.3, (20, 0, -25)), (0.9, (20, 0, -25)), (1.2, (0, 0, 0))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.3, (30, 0, 25)), (0.9, (30, 0, 25)), (1.2, (0, 0, 0))]),
    )
    return A

# ------------------------------------------------------------------ runner
def runner():
    A = {}
    A["idle"] = loop(1.6,
        torso=bone(rotation=[(0, (0,)), (0.4, (4,)), (0.8, (0,)), (1.2, (4,)), (1.6, (0,))]),
        head=bone(rotation=[(0, (0, 0, 0)), (0.5, (0, 0, 0)), (0.55, (6, 20, 8)), (1.0, (6, 20, 8)), (1.05, (-4, -12, 0)), (1.6, (0, 0, 0))]),
        arm_r=bone(rotation=[(0, (0,)), (0.8, (-6,)), (1.6, (0,))]),
        arm_l=bone(rotation=[(0, (-4,)), (0.8, (2,)), (1.6, (-4,))]),
        fore_r=bone(rotation=[(0, (-20,)), (0.8, (-28,)), (1.6, (-20,))]),
        fore_l=bone(rotation=[(0, (-24,)), (0.8, (-16,)), (1.6, (-24,))]),
        leg_r=bone(rotation=[(0, (-10,)), (1.6, (-10,))]),
        shin_r=bone(rotation=[(0, (14,)), (1.6, (14,))]),
        leg_l=bone(rotation=[(0, (8,)), (1.6, (8,))]),
        shin_l=bone(rotation=[(0, (6,)), (1.6, (6,))]),
    )
    W = 1.0  # prowl
    A["walk"] = loop(W,
        root=bone(position=[(0, (0, 0)), (W / 4, (0, -1)), (W / 2, (0, 0)), (3 * W / 4, (0, -1)), (W, (0, 0))]),
        leg_r=bone(rotation=cycle(W, (-24,), (20,))),
        leg_l=bone(rotation=cycle(W, (20,), (-24,))),
        shin_r=bone(rotation=[(0, (10,)), (W / 2, (6,)), (3 * W / 4, (34,)), (W, (10,))]),
        shin_l=bone(rotation=[(0, (6,)), (W / 4, (34,)), (W / 2, (10,)), (W, (6,))]),
        torso=bone(rotation=[(0, (4, 5, 0)), (W / 2, (4, -5, 0)), (W, (4, 5, 0))]),
        head=bone(rotation=[(0, (-4, -5, 0)), (W / 2, (-4, 5, 0)), (W, (-4, -5, 0))]),
        arm_r=bone(rotation=cycle(W, (18,), (-20,))),
        arm_l=bone(rotation=cycle(W, (-20,), (18,))),
        fore_r=bone(rotation=[(0, (-24,)), (W, (-24,))]),
        fore_l=bone(rotation=[(0, (-24,)), (W, (-24,))]),
    )
    R = 0.45  # flat-out sprint, low and fast
    A["run"] = loop(R,
        root=bone(position=[(0, (0, -1)), (R / 4, (0, -2.5)), (R / 2, (0, -1)), (3 * R / 4, (0, -2.5)), (R, (0, -1))]),
        torso=bone(rotation=[(0, (14, 6)), (R / 2, (16, -6)), (R, (14, 6))]),
        head=bone(rotation=[(0, (-14,)), (R / 2, (-16,)), (R, (-14,))]),
        leg_r=bone(rotation=cycle(R, (-52,), (40,))),
        leg_l=bone(rotation=cycle(R, (40,), (-52,))),
        shin_r=bone(rotation=[(0, (20,)), (R / 2, (14,)), (3 * R / 4, (70,)), (R, (20,))]),
        shin_l=bone(rotation=[(0, (14,)), (R / 4, (70,)), (R / 2, (20,)), (R, (14,))]),
        arm_r=bone(rotation=cycle(R, (50, 0, 0), (-45, 0, 0))),
        arm_l=bone(rotation=cycle(R, (-45, 0, 0), (50, 0, 0))),
        fore_r=bone(rotation=cycle(R, (-10,), (-55,))),
        fore_l=bone(rotation=cycle(R, (-55,), (-10,))),
    )
    # Fast double slash, right then left. Hit at 0.25 s.
    A["slash"] = once(0.6,
        torso=bone(rotation=[(0, (0, 0)), (0.1, (-6, -25)), (0.22, (10, 22)), (0.35, (12, -20)), (0.6, (0, 0))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.1, (-120, 0, -40)), (0.22, (0, 0, 30)), (0.6, (0, 0, 0))]),
        fore_r=bone(rotation=[(0, (0,)), (0.1, (-40,)), (0.22, (0,)), (0.6, (0,))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.18, (-120, 0, 40)), (0.35, (0, 0, -30)), (0.6, (0, 0, 0))]),
        fore_l=bone(rotation=[(0, (0,)), (0.18, (-40,)), (0.35, (0,)), (0.6, (0,))]),
        head=bone(rotation=[(0, (0,)), (0.1, (-10,)), (0.35, (6,)), (0.6, (0,))]),
    )
    # Crouch, then leap with both claws forward. Hit at 0.45 s.
    A["pounce"] = once(0.9,
        root=bone(position=[(0, (0, 0, 0)), (0.25, (0, -3, -1)), (0.45, (0, 2, 6)), (0.6, (0, 0, 4)), (0.9, (0, 0, 0))]),
        torso=bone(rotation=[(0, (0,)), (0.25, (20,)), (0.45, (-10,)), (0.6, (14,)), (0.9, (0,))]),
        head=bone(rotation=[(0, (0,)), (0.25, (-25,)), (0.45, (0,)), (0.9, (0,))]),
        leg_r=bone(rotation=[(0, (0,)), (0.25, (-50,)), (0.45, (30,)), (0.6, (-20,)), (0.9, (0,))]),
        leg_l=bone(rotation=[(0, (0,)), (0.25, (-50,)), (0.45, (35,)), (0.6, (-10,)), (0.9, (0,))]),
        shin_r=bone(rotation=[(0, (0,)), (0.25, (80,)), (0.45, (10,)), (0.6, (40,)), (0.9, (0,))]),
        shin_l=bone(rotation=[(0, (0,)), (0.25, (80,)), (0.45, (15,)), (0.6, (30,)), (0.9, (0,))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.25, (40, 0, -15)), (0.45, (-130, 0, 10)), (0.6, (-90, 0, 5)), (0.9, (0, 0, 0))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.25, (40, 0, 15)), (0.45, (-130, 0, -10)), (0.6, (-90, 0, -5)), (0.9, (0, 0, 0))]),
        fore_r=bone(rotation=[(0, (0,)), (0.45, (-10,)), (0.6, (-40,)), (0.9, (0,))]),
        fore_l=bone(rotation=[(0, (0,)), (0.45, (-10,)), (0.6, (-40,)), (0.9, (0,))]),
    )
    A["alert"] = once(0.8,
        torso=bone(rotation=[(0, (0,)), (0.15, (-18,)), (0.6, (-14,)), (0.8, (0,))]),
        head=bone(rotation=[(0, (0, 0)), (0.12, (-35, 15)), (0.3, (-35, -15)), (0.6, (-30, 0)), (0.8, (0, 0))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.15, (10, 0, -35)), (0.6, (10, 0, -35)), (0.8, (0, 0, 0))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.15, (10, 0, 35)), (0.6, (10, 0, 35)), (0.8, (0, 0, 0))]),
    )
    return A

# ------------------------------------------------------------------ brute
def brute():
    A = {}
    A["idle"] = loop(3.6,
        torso=bone(rotation=[(0, (0,)), (1.8, (-4,)), (3.6, (0,))]),
        root=bone(position=[(0, (0, 0)), (1.8, (0, 0.6)), (3.6, (0, 0))]),
        head=bone(rotation=[(0, (0, 0)), (1.2, (-3, -8)), (2.4, (-3, 8)), (3.6, (0, 0))]),
        jaw=bone(rotation=[(0, (4,)), (1.8, (12,)), (3.6, (4,))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (1.8, (0, 0, -4)), (3.6, (0, 0, 0))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (1.8, (0, 0, 4)), (3.6, (0, 0, 0))]),
        fore_r=bone(rotation=[(0, (-10,)), (1.8, (-16,)), (3.6, (-10,))]),
        fore_l=bone(rotation=[(0, (-6,)), (1.8, (-12,)), (3.6, (-6,))]),
    )
    W = 1.8  # heavy stomp, knuckles swinging
    A["walk"] = loop(W,
        root=bone(position=[(0, (0, 0)), (W / 4, (0, -1.6)), (W / 2, (0, 0)), (3 * W / 4, (0, -1.6)), (W, (0, 0))]),
        leg_r=bone(rotation=cycle(W, (-22,), (20,))),
        leg_l=bone(rotation=cycle(W, (20,), (-22,))),
        shin_r=bone(rotation=[(0, (8,)), (W / 2, (4,)), (3 * W / 4, (30,)), (W, (8,))]),
        shin_l=bone(rotation=[(0, (4,)), (W / 4, (30,)), (W / 2, (8,)), (W, (4,))]),
        torso=bone(rotation=[(0, (0, 7, 5)), (W / 2, (0, -7, -5)), (W, (0, 7, 5))]),
        head=bone(rotation=[(0, (0, -5, -4)), (W / 2, (0, 5, 4)), (W, (0, -5, -4))]),
        arm_r=bone(rotation=cycle(W, (14, 0, 0), (-16, 0, 0))),
        arm_l=bone(rotation=cycle(W, (-16, 0, 0), (14, 0, 0))),
        fore_r=bone(rotation=cycle(W, (-6,), (-20,))),
        fore_l=bone(rotation=cycle(W, (-20,), (-6,))),
    )
    # Both fists overhead, slams down. Hit at 0.75 s.
    A["smash"] = once(1.4,
        torso=bone(rotation=[(0, (0,)), (0.55, (-24,)), (0.75, (30,)), (1.05, (26,)), (1.4, (0,))]),
        head=bone(rotation=[(0, (0,)), (0.55, (-18,)), (0.75, (12,)), (1.4, (0,))]),
        jaw=bone(rotation=[(0, (0,)), (0.55, (35,)), (0.75, (12,)), (1.4, (0,))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.55, (-160, 0, 18)), (0.65, (-168, 0, 18)), (0.75, (-40, 0, 12)), (1.05, (-35, 0, 10)), (1.4, (0, 0, 0))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.55, (-140, 0, -18)), (0.65, (-148, 0, -18)), (0.75, (-20, 0, -12)), (1.05, (-15, 0, -10)), (1.4, (0, 0, 0))]),
        fore_r=bone(rotation=[(0, (0,)), (0.55, (-30,)), (0.75, (0,)), (1.4, (0,))]),
        fore_l=bone(rotation=[(0, (0,)), (0.55, (-30,)), (0.75, (0,)), (1.4, (0,))]),
        root=bone(position=[(0, (0, 0)), (0.55, (0, 1)), (0.75, (0, -3)), (1.05, (0, -2.5)), (1.4, (0, 0))]),
        leg_r=bone(rotation=[(0, (0,)), (0.75, (-18,)), (1.4, (0,))]),
        leg_l=bone(rotation=[(0, (0,)), (0.75, (12,)), (1.4, (0,))]),
        shin_r=bone(rotation=[(0, (0,)), (0.75, (26,)), (1.4, (0,))]),
    )
    # Cocks the right arm across the body and backhands outward. Hit at 0.5 s.
    A["backhand"] = once(1.0,
        torso=bone(rotation=[(0, (0, 0)), (0.35, (6, 35)), (0.5, (10, -30)), (0.7, (8, -26)), (1.0, (0, 0))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.35, (-70, 0, 60)), (0.5, (-80, 0, -50)), (0.7, (-60, 0, -45)), (1.0, (0, 0, 0))]),
        fore_r=bone(rotation=[(0, (0,)), (0.35, (-40,)), (0.5, (-5,)), (1.0, (0,))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.35, (10, 0, 15)), (0.5, (-10, 0, -10)), (1.0, (0, 0, 0))]),
        head=bone(rotation=[(0, (0, 0)), (0.35, (0, 20)), (0.5, (6, -20)), (1.0, (0, 0))]),
        jaw=bone(rotation=[(0, (0,)), (0.35, (25,)), (0.5, (10,)), (1.0, (0,))]),
    )
    # Chest-up roar on alert (1.6 s).
    A["alert"] = once(1.6,
        torso=bone(rotation=[(0, (0,)), (0.4, (-22,)), (1.2, (-24,)), (1.6, (0,))]),
        head=bone(rotation=[(0, (0, 0)), (0.4, (-30, 0)), (0.7, (-30, 10)), (1.0, (-30, -10)), (1.2, (-30, 0)), (1.6, (0, 0))]),
        jaw=bone(rotation=[(0, (0,)), (0.4, (45,)), (1.2, (45,)), (1.6, (0,))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.4, (-30, 0, -40)), (1.2, (-30, 0, -40)), (1.6, (0, 0, 0))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.4, (-30, 0, 40)), (1.2, (-30, 0, 40)), (1.6, (0, 0, 0))]),
        fore_r=bone(rotation=[(0, (0,)), (0.4, (-50,)), (1.2, (-50,)), (1.6, (0,))]),
        fore_l=bone(rotation=[(0, (0,)), (0.4, (-50,)), (1.2, (-50,)), (1.6, (0,))]),
    )
    return A

# ------------------------------------------------------------------ den sleep poses
# One loop per SleepPose (den sleepers). The mob plays it while asleep; when it wakes, the base controller
# blends from this pose back to standing over the get-up time, so lying zombies visibly rise.
# r: rest values from mobs.js: hunch, rest arm pitch (right, left), body depth, half shoulder width, leg length.
def sleeps(r):
    h, ar, al = r["hunch"], r["arm_r"], r["arm_l"]
    hang_r, hang_l = -h - ar, -h - al          # add to the rest pose so the arm hangs straight down
    L = 4.0
    breathe = lambda base: [(0, (base,)), (L / 2, (base - 2,)), (L, (base,))]
    A = {}
    A["sleep_back"] = loop(L,
        root=bone(rotation=[(0, (-90, 0, 0)), (L, (-90, 0, 0))], position=[(0, (0, r["depth"] / 2, 0)), (L, (0, r["depth"] / 2, 0))]),
        torso=bone(rotation=breathe(-h)),
        head=bone(rotation=[(0, (-6, 25, 0)), (L, (-6, 25, 0))]),
        jaw=bone(rotation=[(0, (25,)), (L / 2, (30,)), (L, (25,))]),
        arm_r=bone(rotation=[(0, (-ar - 10, 0, 35)), (L, (-ar - 10, 0, 35))]),
        arm_l=bone(rotation=[(0, (-al + 15, 0, -20)), (L, (-al + 15, 0, -20))]),
        fore_r=bone(rotation=[(0, (-20,)), (L, (-20,))]),
        fore_l=bone(rotation=[(0, (-5,)), (L, (-5,))]),
        leg_r=bone(rotation=[(0, (0, 0, 8)), (L, (0, 0, 8))]),
        leg_l=bone(rotation=[(0, (-20, 0, -6)), (L, (-20, 0, -6))]),
        shin_l=bone(rotation=[(0, (30,)), (L, (30,))]),
    )
    A["sleep_face"] = loop(L,
        root=bone(rotation=[(0, (90, 0, 0)), (L, (90, 0, 0))], position=[(0, (0, r["depth"] / 2 + 1, 0)), (L, (0, r["depth"] / 2 + 1, 0))]),
        torso=bone(rotation=breathe(-h)),
        head=bone(rotation=[(0, (-30, -35, 0)), (L, (-30, -35, 0))]),
        arm_r=bone(rotation=[(0, (-ar - 170, 0, 10)), (L, (-ar - 170, 0, 10))]),
        arm_l=bone(rotation=[(0, (-al, 0, -15)), (L, (-al, 0, -15))]),
        fore_r=bone(rotation=[(0, (-30,)), (L, (-30,))]),
        leg_r=bone(rotation=[(0, (0, 0, 6)), (L, (0, 0, 6))]),
        leg_l=bone(rotation=[(0, (10, 0, -8)), (L, (10, 0, -8))]),
    )
    A["sleep_side"] = loop(L,
        root=bone(rotation=[(0, (0, 0, 88)), (L, (0, 0, 88))], position=[(0, (0, r["shoulder"], 0)), (L, (0, r["shoulder"], 0))]),
        torso=bone(rotation=breathe(-h + 20)),
        head=bone(rotation=[(0, (10, 0, -20)), (L, (10, 0, -20))]),
        arm_r=bone(rotation=[(0, (-ar - 70, 0, 0)), (L, (-ar - 70, 0, 0))]),
        arm_l=bone(rotation=[(0, (-al - 40, 0, 0)), (L, (-al - 40, 0, 0))]),
        fore_r=bone(rotation=[(0, (-40,)), (L, (-40,))]),
        fore_l=bone(rotation=[(0, (-50,)), (L, (-50,))]),
        leg_r=bone(rotation=[(0, (-45,)), (L, (-45,))]),
        shin_r=bone(rotation=[(0, (60,)), (L, (60,))]),
        leg_l=bone(rotation=[(0, (-25,)), (L, (-25,))]),
        shin_l=bone(rotation=[(0, (40,)), (L, (40,))]),
    )
    lh = r["legH"]
    A["sleep_slumped"] = loop(L,
        root=bone(position=[(0, (0, -lh * 0.85, -2)), (L, (0, -lh * 0.85, -2))]),
        leg_r=bone(rotation=[(0, (-85, 0, 10)), (L, (-85, 0, 10))]),
        leg_l=bone(rotation=[(0, (-70, 0, -12)), (L, (-70, 0, -12))]),
        shin_r=bone(rotation=[(0, (10,)), (L, (10,))]),
        shin_l=bone(rotation=[(0, (35,)), (L, (35,))]),
        torso=bone(rotation=breathe(-h - 18)),
        head=bone(rotation=[(0, (38, 0, 14)), (L, (38, 0, 14))]),
        jaw=bone(rotation=[(0, (20,)), (L, (20,))]),
        arm_r=bone(rotation=[(0, (hang_r + 18, 0, 18)), (L, (hang_r + 18, 0, 18))]),
        arm_l=bone(rotation=[(0, (hang_l - 20, 0, -8)), (L, (hang_l - 20, 0, -8))]),
        fore_l=bone(rotation=[(0, (-35,)), (L, (-35,))]),
    )
    A["sleep_hunched"] = loop(L,
        root=bone(position=[(0, (0, -1.5, 0)), (L, (0, -1.5, 0))]),
        leg_r=bone(rotation=[(0, (-18,)), (L, (-18,))]),
        leg_l=bone(rotation=[(0, (-10,)), (L, (-10,))]),
        shin_r=bone(rotation=[(0, (28,)), (L, (28,))]),
        shin_l=bone(rotation=[(0, (20,)), (L, (20,))]),
        torso=bone(rotation=[(0, (26, 0, 0)), (L / 2, (29, 0, 3)), (L, (26, 0, 0))]),
        head=bone(rotation=[(0, (30,)), (L, (30,))]),
        arm_r=bone(rotation=[(0, (hang_r - 26, 0, 5)), (L, (hang_r - 26, 0, 5))]),
        arm_l=bone(rotation=[(0, (hang_l - 26, 0, -5)), (L, (hang_l - 26, 0, -5))]),
    )
    A["sleep_standing"] = loop(6.0,
        torso=bone(rotation=[(0, (6, 0, -3)), (3.0, (8, 0, 3)), (6.0, (6, 0, -3))]),
        head=bone(rotation=[(0, (40, 0, 10)), (3.0, (40, 0, -6)), (6.0, (40, 0, 10))]),
        jaw=bone(rotation=[(0, (15,)), (6.0, (15,))]),
        arm_r=bone(rotation=[(0, (hang_r - 6, 0, 4)), (3.0, (hang_r - 3, 0, 4)), (6.0, (hang_r - 6, 0, 4))]),
        arm_l=bone(rotation=[(0, (hang_l - 6, 0, -4)), (3.0, (hang_l - 9, 0, -4)), (6.0, (hang_l - 6, 0, -4))]),
        leg_r=bone(rotation=[(0, (-6,)), (6.0, (-6,))]),
        shin_r=bone(rotation=[(0, (12,)), (6.0, (12,))]),
    )
    return A

# ------------------------------------------------------------------ world walkers
def world_walker():
    """Blighted walker idle/walk/alert plus slow, readable world-walker attacks and a hurt flinch.
    Times must match BlightedKind.java (hit tick = hit seconds * 20)."""
    A = walker()
    # Aleksey 2026-12-19: world walkers use the Blighted walker bite and claw (same timings); the slow attacks below stay unused.
    # Grab and bite: rears back, both hands reach, jaw snaps at 0.9 s.
    A["grab_bite"] = once(1.6,
        torso=bone(rotation=[(0, (0, 0)), (0.6, (-14, 0)), (0.9, (26, 0)), (1.1, (22, 0)), (1.6, (0, 0))]),
        head=bone(rotation=[(0, (0,)), (0.6, (-26,)), (0.9, (16,)), (1.1, (12,)), (1.6, (0,))]),
        jaw=bone(rotation=[(0, (0,)), (0.6, (45,)), (0.85, (45,)), (0.9, (0,)), (1.1, (14,)), (1.6, (0,))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.6, (-40, 0, -22)), (0.9, (-70, 0, 8)), (1.2, (-60, 0, 6)), (1.6, (0, 0, 0))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.6, (-55, 0, 22)), (0.9, (-80, 0, -8)), (1.2, (-70, 0, -6)), (1.6, (0, 0, 0))]),
        fore_r=bone(rotation=[(0, (0,)), (0.6, (-20,)), (0.9, (-30,)), (1.6, (0,))]),
        fore_l=bone(rotation=[(0, (0,)), (0.6, (-20,)), (0.9, (-30,)), (1.6, (0,))]),
        root=bone(position=[(0, (0, 0, 0)), (0.6, (0, 0, -1)), (0.9, (0, -0.4, 2)), (1.6, (0, 0, 0))]),
    )
    # Wide backhand swipe with the right arm, hit at 0.7 s.
    A["swipe"] = once(1.4,
        torso=bone(rotation=[(0, (0, 0)), (0.55, (-4, 34)), (0.7, (8, -30)), (0.9, (6, -24)), (1.4, (0, 0))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.55, (-40, 0, -85)), (0.7, (-30, 0, 70)), (0.9, (-20, 0, 60)), (1.4, (0, 0, 0))]),
        fore_r=bone(rotation=[(0, (0,)), (0.55, (-40,)), (0.7, (-4,)), (1.4, (0,))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.55, (10, 0, 14)), (0.7, (-14, 0, -10)), (1.4, (0, 0, 0))]),
        head=bone(rotation=[(0, (0, 0)), (0.55, (-6, 22)), (0.7, (6, -22)), (1.4, (0, 0))]),
        jaw=bone(rotation=[(0, (0,)), (0.55, (24,)), (0.7, (10,)), (1.4, (0,))]),
    )
    # Crouch and spring: both arms out, root surges forward, hit at 1.1 s.
    A["lunge"] = once(1.8,
        torso=bone(rotation=[(0, (0, 0)), (0.7, (24, 0)), (1.1, (34, 0)), (1.4, (26, 0)), (1.8, (0, 0))]),
        head=bone(rotation=[(0, (0,)), (0.7, (-30,)), (1.1, (4,)), (1.8, (0,))]),
        jaw=bone(rotation=[(0, (0,)), (0.7, (30,)), (1.1, (42,)), (1.4, (10,)), (1.8, (0,))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.7, (24, 0, -12)), (1.1, (-88, 0, 6)), (1.5, (-70, 0, 4)), (1.8, (0, 0, 0))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.7, (24, 0, 12)), (1.1, (-92, 0, -6)), (1.5, (-74, 0, -4)), (1.8, (0, 0, 0))]),
        leg_r=bone(rotation=[(0, (0,)), (0.7, (-34,)), (1.1, (28,)), (1.8, (0,))]),
        leg_l=bone(rotation=[(0, (0,)), (0.7, (30,)), (1.1, (-30,)), (1.8, (0,))]),
        shin_r=bone(rotation=[(0, (0,)), (0.7, (40,)), (1.1, (10,)), (1.8, (0,))]),
        shin_l=bone(rotation=[(0, (0,)), (0.7, (36,)), (1.1, (6,)), (1.8, (0,))]),
        root=bone(position=[(0, (0, 0, 0)), (0.7, (0, -2.4, -1.5)), (1.1, (0, -0.6, 4)), (1.5, (0, 0, 2.5)), (1.8, (0, 0, 0))]),
    )
    # Two-fisted overhead slam, hit at 1.0 s.
    A["slam"] = once(1.8,
        torso=bone(rotation=[(0, (0, 0)), (0.9, (-20, 0)), (1.0, (30, 0)), (1.3, (28, 0)), (1.8, (0, 0))]),
        head=bone(rotation=[(0, (0,)), (0.9, (-22,)), (1.0, (14,)), (1.8, (0,))]),
        jaw=bone(rotation=[(0, (0,)), (0.9, (40,)), (1.0, (6,)), (1.8, (0,))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.9, (-160, 0, -10)), (1.0, (-20, 0, 6)), (1.4, (-18, 0, 6)), (1.8, (0, 0, 0))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.9, (-165, 0, 10)), (1.0, (-24, 0, -6)), (1.4, (-20, 0, -6)), (1.8, (0, 0, 0))]),
        fore_r=bone(rotation=[(0, (0,)), (0.9, (-30,)), (1.0, (-6,)), (1.8, (0,))]),
        fore_l=bone(rotation=[(0, (0,)), (0.9, (-30,)), (1.0, (-6,)), (1.8, (0,))]),
        root=bone(position=[(0, (0, 0, 0)), (0.9, (0, 0.4, -0.6)), (1.0, (0, -1.2, 1.2)), (1.8, (0, 0, 0))]),
    )
    # Hit reaction: flinch back and flail (0.5 s).
    A["hurt"] = once(0.5,
        torso=bone(rotation=[(0, (0, 0)), (0.1, (-14, 6)), (0.5, (0, 0))]),
        head=bone(rotation=[(0, (0, 0)), (0.1, (-20, -10)), (0.5, (0, 0))]),
        jaw=bone(rotation=[(0, (0,)), (0.1, (30,)), (0.5, (0,))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.1, (14, 0, -24)), (0.5, (0, 0, 0))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.1, (18, 0, 24)), (0.5, (0, 0, 0))]),
    )
    return A


# ------------------------------------------------------------------ regular infected
# The plain dead: heavier and clumsier than the blighted. Attacks keep the blighted timings; hit ticks must match BlightedKind.java.
def _hurt(k=1.0):
    return once(0.5,
        torso=bone(rotation=[(0, (0, 0)), (0.1, (-14 * k, 6 * k)), (0.5, (0, 0))]),
        head=bone(rotation=[(0, (0, 0)), (0.1, (-20 * k, -10 * k)), (0.5, (0, 0))]),
        jaw=bone(rotation=[(0, (0,)), (0.1, (30 * k,)), (0.5, (0,))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.1, (14 * k, 0, -24 * k)), (0.5, (0, 0, 0))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.1, (18 * k, 0, 24 * k)), (0.5, (0, 0, 0))]),
    )

def regular_walker():
    A = walker()
    W = 2.0  # one dead leg dragged behind, the body falls into each good step
    A["walk"] = loop(W,
        root=bone(position=[(0, (0, 0)), (W * .25, (0, -0.5)), (W * .5, (0, 0)), (W * .75, (0, -1.6)), (W, (0, 0))],
                  rotation=[(0, (0, 4, 0)), (W * .5, (0, -5, 0)), (W, (0, 4, 0))]),
        leg_r=bone(rotation=[(0, (-20,)), (W * .5, (18,)), (W, (-20,))]),
        shin_r=bone(rotation=[(0, (4,)), (W * .5, (6,)), (W * .75, (30,)), (W, (4,))]),
        leg_l=bone(rotation=[(0, (24, 0, -6)), (W * .5, (-10, 0, -6)), (W, (24, 0, -6))]),
        shin_l=bone(rotation=[(0, (3,)), (W * .3, (9,)), (W * .5, (2,)), (W, (3,))]),
        torso=bone(rotation=[(0, (2, 6, 5)), (W * .5, (7, -4, -8)), (W * .75, (3, 0, -3)), (W, (2, 6, 5))]),
        head=bone(rotation=[(0, (2, -4, -8)), (W * .5, (8, 4, 9)), (W * .75, (0, 6, 6)), (W, (2, -4, -8))]),
        arm_r=bone(rotation=[(0, (10, 0, 0)), (W * .5, (-6, 0, 3)), (W, (10, 0, 0))]),
        arm_l=bone(rotation=[(0, (-14, 0, 0)), (W * .5, (4, 0, -4)), (W, (-14, 0, 0))]),
        fore_r=bone(rotation=[(0, (-4,)), (W * .5, (-14,)), (W, (-4,))]),
        fore_l=bone(rotation=[(0, (-18,)), (W * .5, (-6,)), (W, (-18,))]),
        jaw=bone(rotation=[(0, (4,)), (W * .5, (14,)), (W, (4,))]),
    )
    A["hurt"] = _hurt()
    return A

def regular_runner():
    A = runner()
    R = 0.5  # sprint without any care for its own body: head thrown forward, arms loose
    A["run"] = loop(R,
        root=bone(position=[(0, (0, -1)), (R / 4, (0, -2.2)), (R / 2, (0, -1)), (3 * R / 4, (0, -2.2)), (R, (0, -1))]),
        torso=bone(rotation=[(0, (8, 9, 4)), (R / 2, (12, -9, -4)), (R, (8, 9, 4))]),
        head=bone(rotation=[(0, (-10, -8, -6)), (R / 2, (-6, 8, 8)), (R, (-10, -8, -6))]),
        leg_r=bone(rotation=cycle(R, (-50,), (38,))),
        leg_l=bone(rotation=cycle(R, (38,), (-50,))),
        shin_r=bone(rotation=[(0, (18,)), (R / 2, (14,)), (3 * R / 4, (68,)), (R, (18,))]),
        shin_l=bone(rotation=[(0, (14,)), (R / 4, (68,)), (R / 2, (18,)), (R, (14,))]),
        arm_r=bone(rotation=[(0, (55, 0, -8)), (R / 2, (-30, 0, 6)), (R, (55, 0, -8))]),
        arm_l=bone(rotation=[(0, (-60, 0, 10)), (R / 2, (30, 0, 14)), (R, (-60, 0, 10))]),
        fore_r=bone(rotation=cycle(R, (-6,), (-30,))),
        fore_l=bone(rotation=cycle(R, (-40,), (-4,))),
        jaw=bone(rotation=[(0, (22,)), (R / 2, (30,)), (R, (22,))]),
    )
    for k, open_ in (("slash", 30), ("pounce", 40), ("alert", 42)):
        L = A[k]["length"]
        A[k]["bones"]["jaw"] = bone(rotation=[(0, (0,)), (L * .25, (open_,)), (L * .7, (open_ * .6,)), (L, (0,))])
    A["hurt"] = _hurt()
    return A

def regular_brute():
    A = brute()
    W = 2.2  # heavy, wide steps, the whole upper body rolls from side to side
    A["walk"] = loop(W,
        root=bone(position=[(0, (0, 0)), (W / 4, (0, -1.4)), (W / 2, (0, 0)), (3 * W / 4, (0, -1.4)), (W, (0, 0))]),
        leg_r=bone(rotation=[(0, (-20, 0, 4)), (W / 2, (18, 0, 4)), (W, (-20, 0, 4))]),
        leg_l=bone(rotation=[(0, (18, 0, -4)), (W / 2, (-20, 0, -4)), (W, (18, 0, -4))]),
        shin_r=bone(rotation=[(0, (6,)), (W / 2, (4,)), (3 * W / 4, (28,)), (W, (6,))]),
        shin_l=bone(rotation=[(0, (4,)), (W / 4, (28,)), (W / 2, (6,)), (W, (4,))]),
        torso=bone(rotation=[(0, (3, 4, 9)), (W / 2, (3, -4, -9)), (W, (3, 4, 9))]),
        head=bone(rotation=[(0, (4, -3, -9)), (W / 2, (4, 3, 9)), (W, (4, -3, -9))]),
        arm_r=bone(rotation=cycle(W, (10, 0, 0), (-10, 0, 0))),
        arm_l=bone(rotation=cycle(W, (-10, 0, 0), (10, 0, 0))),
        fore_r=bone(rotation=cycle(W, (-8,), (-16,))),
        fore_l=bone(rotation=cycle(W, (-16,), (-8,))),
        jaw=bone(rotation=[(0, (4,)), (W / 2, (10,)), (W, (4,))]),
    )
    A["hurt"] = _hurt(0.4)
    return A

def regular_screamer():
    """Stiff and upright, long arms hanging, the head never quite still. Everything ends in the scream."""
    A = {}
    A["idle"] = loop(4.0,
        torso=bone(rotation=[(0, (0, 0, 0)), (2.0, (4, 3, 3)), (4.0, (0, 0, 0))]),
        head=bone(rotation=[(0, (0, 0, 0)), (1.2, (6, -8, 10)), (1.25, (0, 14, -8)), (1.35, (6, -6, 9)), (3.0, (8, 6, -6)), (4.0, (0, 0, 0))]),
        jaw=bone(rotation=[(0, (0,)), (2.0, (8,)), (4.0, (0,))]),
        arm_r=bone(rotation=[(0, (0, 0, 14)), (2.0, (4, 0, 11)), (4.0, (0, 0, 14))]),
        arm_l=bone(rotation=[(0, (0, 0, -14)), (2.0, (-4, 0, -11)), (4.0, (0, 0, -14))]),
        fore_r=bone(rotation=[(0, (-6,)), (2.0, (-12,)), (4.0, (-6,))]),
        fore_l=bone(rotation=[(0, (-12,)), (2.0, (-6,)), (4.0, (-12,))]),
    )
    W = 1.3  # short stiff steps under the dress
    A["walk"] = loop(W,
        root=bone(position=[(0, (0, 0)), (W / 4, (0, -0.5)), (W / 2, (0, 0)), (3 * W / 4, (0, -0.5)), (W, (0, 0))]),
        leg_r=bone(rotation=cycle(W, (-20,), (18,))),
        leg_l=bone(rotation=cycle(W, (18,), (-20,))),
        shin_r=bone(rotation=[(0, (3,)), (W / 2, (2,)), (3 * W / 4, (14,)), (W, (3,))]),
        shin_l=bone(rotation=[(0, (2,)), (W / 4, (14,)), (W / 2, (3,)), (W, (2,))]),
        torso=bone(rotation=[(0, (8, 5, 2)), (W / 2, (8, -5, -2)), (W, (8, 5, 2))]),
        head=bone(rotation=[(0, (4, -5, -7)), (W / 2, (4, 5, 7)), (W, (4, -5, -7))]),
        arm_r=bone(rotation=[(0, (10, 0, 12)), (W / 2, (-12, 0, 12)), (W, (10, 0, 12))]),
        arm_l=bone(rotation=[(0, (-12, 0, -12)), (W / 2, (10, 0, -12)), (W, (-12, 0, -12))]),
        fore_r=bone(rotation=cycle(W, (-6,), (-18,))),
        fore_l=bone(rotation=cycle(W, (-18,), (-6,))),
        jaw=bone(rotation=[(0, (2,)), (W / 2, (8,)), (W, (2,))]),
    )
    # Quick rake with one long arm. Hit at 0.4 s.
    A["claw"] = once(0.9,
        torso=bone(rotation=[(0, (0, 0)), (0.25, (-6, 25)), (0.4, (14, -26)), (0.9, (0, 0))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.25, (-95, 0, -30)), (0.4, (-45, 0, 30)), (0.9, (0, 0, 0))]),
        fore_r=bone(rotation=[(0, (0,)), (0.25, (-40,)), (0.4, (-4,)), (0.9, (0,))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.4, (12, 0, 10)), (0.9, (0, 0, 0))]),
        head=bone(rotation=[(0, (0, 0)), (0.25, (-10, 14)), (0.4, (12, -14)), (0.9, (0, 0))]),
        jaw=bone(rotation=[(0, (0,)), (0.25, (18,)), (0.9, (0,))]),
    )
    # One long breath you can see (0.9 s), then the scream (0.9 to 2.6 s): chest out, arms thrown back, shaking.
    shake = [(0.9 + i * 0.1, (-16 + (4 if i % 2 else -2), (3 if i % 2 else -3), 0)) for i in range(17)]
    A["scream"] = once(3.0,
        torso=bone(rotation=[(0, (0,)), (0.8, (-16,)), (0.95, (18,)), (2.5, (14,)), (3.0, (0,))]),
        head=bone(rotation=[(0, (0, 0, 0)), (0.7, (24, 0, 0))] + shake + [(3.0, (0, 0, 0))]),
        jaw=bone(rotation=[(0, (0,)), (0.7, (-14,)), (0.95, (34,)), (2.5, (30,)), (3.0, (0,))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.8, (-24, 0, 16)), (0.95, (42, 0, -34)), (2.5, (38, 0, -30)), (3.0, (0, 0, 0))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.8, (-24, 0, -16)), (0.95, (42, 0, 34)), (2.5, (38, 0, 30)), (3.0, (0, 0, 0))]),
        fore_r=bone(rotation=[(0, (0,)), (0.8, (-50,)), (0.95, (-8,)), (3.0, (0,))]),
        fore_l=bone(rotation=[(0, (0,)), (0.8, (-50,)), (0.95, (-8,)), (3.0, (0,))]),
        root=bone(position=[(0, (0, 0, 0)), (0.8, (0, 0.4, -0.6)), (0.95, (0, -0.4, 0.8)), (3.0, (0, 0, 0))]),
    )
    # Spotted you: the head snaps round and tips to one side.
    A["alert"] = once(1.0,
        torso=bone(rotation=[(0, (0,)), (0.15, (-8,)), (0.7, (-6,)), (1.0, (0,))]),
        head=bone(rotation=[(0, (0, 0, 0)), (0.12, (10, 0, 26)), (0.7, (10, 0, 26)), (1.0, (0, 0, 0))]),
        jaw=bone(rotation=[(0, (0,)), (0.3, (16,)), (0.7, (16,)), (1.0, (0,))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.15, (-14, 0, -10)), (0.7, (-14, 0, -10)), (1.0, (0, 0, 0))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.15, (-14, 0, 10)), (0.7, (-14, 0, 10)), (1.0, (0, 0, 0))]),
    )
    A["hurt"] = _hurt(0.8)
    return A

def skirt(anims):
    """Skirt bones for every animation that moves the legs: the front panel follows the leg furthest forward, the back one the furthest back."""
    def at(track, t):
        ks = sorted((float(k), v[0]) for k, v in track.items())
        if t <= ks[0][0]: return ks[0][1]
        for (t0, a), (t1, b) in zip(ks, ks[1:]):
            if t <= t1: return a + (b - a) * (t - t0) / (t1 - t0)
        return ks[-1][1]
    for a in anims.values():
        legs = [a["bones"][l]["rotation"] for l in ("leg_r", "leg_l") if "rotation" in a["bones"].get(l, {})]
        if not legs: continue
        still = {"0.0": [0, 0, 0]}
        while len(legs) < 2: legs.append(still)
        times = {float(k) for l in legs for k in l}
        times |= {(s + e) / 2 for s, e in zip(sorted(times), sorted(times)[1:])}
        a["bones"]["skirt_f"] = bone(rotation=[(t, (min(0, *(at(l, t) for l in legs)),)) for t in sorted(times)])
        a["bones"]["skirt_b"] = bone(rotation=[(t, (max(0, *(at(l, t) for l in legs)),)) for t in sorted(times)])


# ------------------------------------------------------------------ horde roster, part 2
# These share the walker's idle / walk / alert (all use the same humanoid bones) and add their own attacks.
# Weapon arm is arm_l (model side +1). Hit ticks must match BlightedKind.java.
def _base(*keys):
    w = walker()
    return {k: w[k] for k in keys}

def armored():
    A = _base("idle", "walk", "alert")
    # Overhead rebar club. Hit at 0.6 s.
    A["club"] = once(1.1,
        torso=bone(rotation=[(0, (0, 0)), (0.4, (-12, 14)), (0.6, (18, -12)), (0.85, (14, -8)), (1.1, (0, 0))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.4, (-100, 0, 12)), (0.6, (-8, 0, -4)), (0.85, (-4, 0, -4)), (1.1, (0, 0, 0))]),
        fore_l=bone(rotation=[(0, (0,)), (0.4, (-45,)), (0.6, (0,)), (1.1, (0,))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.4, (20, 0, 8)), (0.6, (-10, 0, -6)), (1.1, (0, 0, 0))]),
        head=bone(rotation=[(0, (0,)), (0.4, (-10,)), (0.6, (8,)), (1.1, (0,))]),
        jaw=bone(rotation=[(0, (0,)), (0.4, (25,)), (0.6, (8,)), (1.1, (0,))]),
    )
    # Plate-first shoulder shove, knocks back. Hit at 0.35 s.
    A["shove"] = once(0.9,
        torso=bone(rotation=[(0, (0, 0)), (0.2, (-6, 18)), (0.35, (22, -14)), (0.55, (18, -10)), (0.9, (0, 0))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.2, (-30, 0, 20)), (0.35, (-30, 0, -22)), (0.9, (0, 0, 0))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.35, (-10, 0, 8)), (0.9, (0, 0, 0))]),
        root=bone(position=[(0, (0, 0, 0)), (0.2, (0, 0, -1)), (0.35, (0, -0.5, 3)), (0.9, (0, 0, 0))]),
        head=bone(rotation=[(0, (0,)), (0.35, (12,)), (0.9, (0,))]),
    )
    return A

def miner():
    A = _base("idle", "walk", "alert")
    # Overhead pickaxe chop. Hit at 0.5 s.
    A["pick_swing"] = once(1.0,
        torso=bone(rotation=[(0, (0, 0)), (0.35, (-14, 10)), (0.5, (20, -8)), (0.75, (16, -6)), (1.0, (0, 0))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.35, (-115, 0, 10)), (0.5, (-5, 0, -3)), (0.75, (0, 0, -3)), (1.0, (0, 0, 0))]),
        fore_l=bone(rotation=[(0, (0,)), (0.35, (-40,)), (0.5, (0,)), (1.0, (0,))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.35, (-30, 0, 10)), (0.5, (-20, 0, 0)), (1.0, (0, 0, 0))]),
        head=bone(rotation=[(0, (0,)), (0.35, (-12,)), (0.5, (10,)), (1.0, (0,))]),
    )
    # Quick short stab. Hit at 0.3 s.
    A["pick_jab"] = once(0.8,
        torso=bone(rotation=[(0, (0, 0)), (0.15, (-4, 8)), (0.3, (14, -10)), (0.8, (0, 0))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.15, (10, 0, 14)), (0.3, (-50, 0, -6)), (0.5, (-40, 0, -6)), (0.8, (0, 0, 0))]),
        fore_l=bone(rotation=[(0, (0,)), (0.15, (-60,)), (0.3, (-4,)), (0.8, (0,))]),
        root=bone(position=[(0, (0, 0, 0)), (0.3, (0, 0, 2)), (0.8, (0, 0, 0))]),
    )
    # Chipping at a wall or block (the breach goal plays this); loops while digging.
    A["dig"] = loop(0.8,
        torso=bone(rotation=[(0, (4, 6)), (0.4, (14, -4)), (0.8, (4, 6))]),
        arm_l=bone(rotation=[(0, (-110, 0, 6)), (0.4, (-30, 0, 0)), (0.8, (-110, 0, 6))]),
        fore_l=bone(rotation=[(0, (-35,)), (0.4, (-4,)), (0.8, (-35,))]),
        arm_r=bone(rotation=[(0, (-30, 0, 6)), (0.4, (-20, 0, 6)), (0.8, (-30, 0, 6))]),
        head=bone(rotation=[(0, (-8,)), (0.4, (8,)), (0.8, (-8,))]),
    )
    return A

def spitter():
    A = _base("idle", "walk", "alert")
    # Low claw swipe, the melee fallback. Hit at 0.4 s.
    A["claw"] = once(0.9,
        torso=bone(rotation=[(0, (0, 0)), (0.25, (-6, 25)), (0.4, (10, -28)), (0.9, (0, 0))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.25, (-50, 0, -35)), (0.4, (-30, 0, 30)), (0.9, (0, 0, 0))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.4, (-20, 0, -10)), (0.9, (0, 0, 0))]),
        head=bone(rotation=[(0, (0, 0)), (0.25, (-10, 14)), (0.4, (6, -16)), (0.9, (0, 0))]),
        jaw=bone(rotation=[(0, (0,)), (0.25, (35,)), (0.9, (0,))]),
    )
    # Throws its head back, swells the throat sac, then spits. Acid leaves at 0.55 s.
    A["spit"] = once(1.1,
        torso=bone(rotation=[(0, (0,)), (0.45, (-22,)), (0.55, (14,)), (0.8, (10,)), (1.1, (0,))]),
        head=bone(rotation=[(0, (0,)), (0.45, (-42,)), (0.55, (18,)), (0.8, (12,)), (1.1, (0,))]),
        jaw=bone(rotation=[(0, (0,)), (0.3, (30,)), (0.45, (55,)), (0.6, (50,)), (0.9, (10,)), (1.1, (0,))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.45, (-15, 0, -30)), (0.55, (10, 0, 0)), (1.1, (0, 0, 0))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.45, (-15, 0, 30)), (0.55, (10, 0, 0)), (1.1, (0, 0, 0))]),
    )
    return A

def bloater():
    A = _base("idle", "walk", "alert")
    # Flailing belly shove with both arms. Hit at 0.55 s.
    A["flail"] = once(1.2,
        torso=bone(rotation=[(0, (0, 0)), (0.4, (-10, 0)), (0.55, (16, 0)), (0.8, (12, 0)), (1.2, (0, 0))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.4, (-70, 0, -50)), (0.55, (-30, 0, 20)), (1.2, (0, 0, 0))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.4, (-70, 0, 50)), (0.55, (-30, 0, -20)), (1.2, (0, 0, 0))]),
        head=bone(rotation=[(0, (0,)), (0.4, (-14,)), (0.55, (10,)), (1.2, (0,))]),
        root=bone(position=[(0, (0, 0, 0)), (0.55, (0, 0, 2)), (1.2, (0, 0, 0))]),
    )
    # Fizz and swell for 1.5 s, shaking harder; the burst hits at 1.5 s (the entity is removed then).
    A["burst"] = once(1.6,
        torso=bone(rotation=[(0, (0, 0)), (0.5, (-4, 3)), (1.0, (-6, -4)), (1.5, (-8, 5))],
                   scale=[(0, (1,)), (0.5, (1.12,)), (1.0, (1.28,)), (1.5, (1.5,)), (1.6, (1.8,))]),
        head=bone(rotation=[(0, (0,)), (0.8, (-14,)), (1.5, (-24,))]),
        jaw=bone(rotation=[(0, (0,)), (0.8, (30,)), (1.5, (50,))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (1.5, (-10, 0, -55))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (1.5, (-10, 0, 55))]),
        root=bone(position=[(0, (0, 0)), (0.3, (0.4, 0)), (0.4, (-0.4, 0)), (0.5, (0.5, 0)), (0.6, (-0.5, 0)), (0.7, (0.6, 0)), (0.8, (-0.6, 0)), (1.5, (0.8, 0))]),
    )
    return A

def screamer():
    A = _base("idle", "walk", "alert")
    # Wild double claw. Hit at 0.3 s.
    A["claw"] = once(0.8,
        torso=bone(rotation=[(0, (0, 0)), (0.15, (-8, 20)), (0.3, (12, -20)), (0.8, (0, 0))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.15, (-90, 0, -30)), (0.3, (-20, 0, 25)), (0.8, (0, 0, 0))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.2, (-90, 0, 30)), (0.35, (-20, 0, -25)), (0.8, (0, 0, 0))]),
        head=bone(rotation=[(0, (0,)), (0.15, (-8,)), (0.3, (6,)), (0.8, (0,))]),
        jaw=bone(rotation=[(0, (0,)), (0.15, (40,)), (0.8, (0,))]),
    )
    # The scream: head thrown back, jaw wide, body trembling, arms out (2 s). Rally effect at 0.5 s.
    A["scream"] = once(2.0,
        torso=bone(rotation=[(0, (0, 0)), (0.4, (-12, 0)), (0.6, (-14, 3)), (0.8, (-14, -3)), (1.0, (-14, 3)), (1.2, (-14, -3)), (1.6, (-12, 0)), (2.0, (0, 0))]),
        head=bone(rotation=[(0, (0,)), (0.4, (-20,)), (1.7, (-18,)), (2.0, (0,))]),
        jaw=bone(rotation=[(0, (0,)), (0.4, (60,)), (1.7, (58,)), (2.0, (0,))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.4, (-20, 0, -38)), (1.7, (-20, 0, -38)), (2.0, (0, 0, 0))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.4, (-20, 0, 38)), (1.7, (-20, 0, 38)), (2.0, (0, 0, 0))]),
        root=bone(position=[(0, (0, 0)), (0.5, (0.3, 0)), (0.6, (-0.3, 0)), (0.7, (0.3, 0)), (0.8, (-0.3, 0)), (0.9, (0.3, 0)), (1.0, (-0.3, 0)), (1.7, (0.3, 0)), (2.0, (0, 0))]),
    )
    return A

def captain():
    A = _base("idle", "walk", "alert")
    # Diagonal saber slash. Hit at 0.45 s.
    A["saber"] = once(1.0,
        torso=bone(rotation=[(0, (0, 0)), (0.3, (-6, 26)), (0.45, (12, -24)), (0.65, (10, -18)), (1.0, (0, 0))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.3, (-105, 0, 40)), (0.45, (-35, 0, -30)), (0.65, (-30, 0, -30)), (1.0, (0, 0, 0))]),
        fore_l=bone(rotation=[(0, (0,)), (0.3, (-25,)), (0.45, (-4,)), (1.0, (0,))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.3, (20, 0, 14)), (0.45, (-10, 0, -8)), (1.0, (0, 0, 0))]),
        head=bone(rotation=[(0, (0, 0)), (0.3, (-4, 14)), (0.45, (6, -14)), (1.0, (0, 0))]),
    )
    # Straight lunging thrust, knocks back. Hit at 0.6 s.
    A["thrust"] = once(1.2,
        torso=bone(rotation=[(0, (0, 0)), (0.4, (-8, 20)), (0.6, (20, -6)), (0.85, (16, -4)), (1.2, (0, 0))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.4, (-50, 0, 20)), (0.6, (-85, 0, 0)), (0.85, (-80, 0, 0)), (1.2, (0, 0, 0))]),
        fore_l=bone(rotation=[(0, (0,)), (0.4, (-80,)), (0.6, (0,)), (1.2, (0,))]),
        leg_r=bone(rotation=[(0, (0,)), (0.4, (10,)), (0.6, (-30,)), (1.2, (0,))]),
        leg_l=bone(rotation=[(0, (0,)), (0.6, (20,)), (1.2, (0,))]),
        root=bone(position=[(0, (0, 0, 0)), (0.4, (0, 0, -1)), (0.6, (0, -1, 3.5)), (1.2, (0, 0, 0))]),
    )
    # Saber raised, rallying the squad (1.4 s). Buff applies at 0.6 s.
    A["rally"] = once(1.4,
        torso=bone(rotation=[(0, (0,)), (0.4, (-12,)), (1.1, (-12,)), (1.4, (0,))]),
        head=bone(rotation=[(0, (0,)), (0.4, (-24,)), (1.1, (-24,)), (1.4, (0,))]),
        jaw=bone(rotation=[(0, (0,)), (0.4, (35,)), (1.1, (35,)), (1.4, (0,))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.4, (-150, 0, 14)), (1.1, (-155, 0, 14)), (1.4, (0, 0, 0))]),
        fore_l=bone(rotation=[(0, (0,)), (0.4, (-10,)), (1.4, (0,))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.4, (-20, 0, -30)), (1.1, (-20, 0, -30)), (1.4, (0, 0, 0))]),
    )
    return A

def juggernaut():
    b = brute()
    A = {k: b[k] for k in ("idle", "walk", "alert")}
    # Sledgehammer in arm_l, riot shield in arm_r.
    # Two-hand-height overhead hammer smash. Hit at 0.8 s.
    A["hammer"] = once(1.5,
        torso=bone(rotation=[(0, (0,)), (0.6, (-20,)), (0.8, (28,)), (1.1, (24,)), (1.5, (0,))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.6, (-150, 0, 14)), (0.7, (-158, 0, 14)), (0.8, (-30, 0, 6)), (1.1, (-25, 0, 6)), (1.5, (0, 0, 0))]),
        fore_l=bone(rotation=[(0, (0,)), (0.6, (-25,)), (0.8, (0,)), (1.5, (0,))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.6, (-20, 0, -10)), (0.8, (10, 0, -6)), (1.5, (0, 0, 0))]),
        head=bone(rotation=[(0, (0,)), (0.6, (-14,)), (0.8, (10,)), (1.5, (0,))]),
        root=bone(position=[(0, (0, 0)), (0.6, (0, 1)), (0.8, (0, -3)), (1.1, (0, -2.5)), (1.5, (0, 0))]),
        leg_r=bone(rotation=[(0, (0,)), (0.8, (-16,)), (1.5, (0,))]),
        shin_r=bone(rotation=[(0, (0,)), (0.8, (22,)), (1.5, (0,))]),
    )
    # Shield bash: shield arm slams forward, shoulder behind it, big knockback. Hit at 0.5 s.
    A["shield_bash"] = once(1.1,
        torso=bone(rotation=[(0, (0, 0)), (0.3, (-4, -22)), (0.5, (16, 14)), (0.75, (12, 10)), (1.1, (0, 0))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.3, (-30, 0, 30)), (0.5, (-75, 0, -12)), (0.75, (-70, 0, -12)), (1.1, (0, 0, 0))]),
        fore_r=bone(rotation=[(0, (0,)), (0.3, (-50,)), (0.5, (-6,)), (1.1, (0,))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.3, (20, 0, -8)), (0.5, (-10, 0, 6)), (1.1, (0, 0, 0))]),
        root=bone(position=[(0, (0, 0, 0)), (0.3, (0, 0, -1)), (0.5, (0, -0.5, 2.5)), (1.1, (0, 0, 0))]),
        head=bone(rotation=[(0, (0,)), (0.5, (8,)), (1.1, (0,))]),
    )
    return A


# ------------------------------------------------------------------ blighted steed (horse fused with a lancer)
def steed():
    A = {}
    fr, fl, br, bl = "leg_fr", "leg_fl", "leg_br", "leg_bl"
    def legs(fr_a, fl_a, br_a, bl_a, keys):
        """keys: list of times; *_a lists of (leg, shin) per key."""
        out = {}
        for name, a in ((fr, fr_a), (fl, fl_a), (br, br_a), (bl, bl_a)):
            out[name] = bone(rotation=[(t, (v[0],)) for t, v in zip(keys, a)])
            out["shin_" + name[4:]] = bone(rotation=[(t, (v[1],)) for t, v in zip(keys, a)])
        return out
    A["idle"] = loop(3.0,
        body=bone(rotation=[(0, (0,)), (1.5, (-1.5,)), (3.0, (0,))]),
        neck=bone(rotation=[(0, (0,)), (1.0, (-4,)), (2.0, (3,)), (3.0, (0,))]),
        head=bone(rotation=[(0, (0, 0, 0)), (1.2, (-6, 8, 0)), (2.0, (4, -6, 0)), (3.0, (0, 0, 0))]),
        jaw=bone(rotation=[(0, (0,)), (1.5, (8,)), (3.0, (0,))]),
        tail=bone(rotation=[(0, (0, 0, 0)), (0.8, (6, 0, 16)), (1.6, (0, 0, -16)), (2.4, (6, 0, 12)), (3.0, (0, 0, 0))]),
        rtorso=bone(rotation=[(0, (0, 0, 0)), (1.5, (2, 4, 0)), (3.0, (0, 0, 0))]),
        rhead=bone(rotation=[(0, (0, 0, 0)), (1.0, (3, -12, 0)), (2.2, (-2, 10, 0)), (3.0, (0, 0, 0))]),
    )
    W = 1.4  # walk: diagonal pairs, rider sways
    h = [W/2, W, 3*W/2]
    A["walk"] = loop(W,
        root=bone(position=[(0, (0, 0)), (W/4, (0, -0.8)), (W/2, (0, 0)), (3*W/4, (0, -0.8)), (W, (0, 0))]),
        body=bone(rotation=[(0, (0, 0, 2)), (W/2, (0, 0, -2)), (W, (0, 0, 2))]),
        neck=bone(rotation=[(0, (4,)), (W/2, (-3,)), (W, (4,))]),
        head=bone(rotation=[(0, (-3, 0, 0)), (W/2, (3, 0, 0)), (W, (-3, 0, 0))]),
        tail=bone(rotation=[(0, (0, 0, 10)), (W/2, (0, 0, -10)), (W, (0, 0, 10))]),
        rtorso=bone(rotation=[(0, (0, 3, 0)), (W/2, (0, -3, 0)), (W, (0, 3, 0))]),
        leg_fr=bone(rotation=[(0, (-22,)), (W/2, (20,)), (W, (-22,))]), shin_fr=bone(rotation=[(0, (4,)), (W/4, (34,)), (W/2, (6,)), (W, (4,))]),
        leg_bl=bone(rotation=[(0, (-22,)), (W/2, (20,)), (W, (-22,))]), shin_bl=bone(rotation=[(0, (4,)), (W/4, (30,)), (W/2, (6,)), (W, (4,))]),
        leg_fl=bone(rotation=[(0, (20,)), (W/2, (-22,)), (W, (20,))]), shin_fl=bone(rotation=[(0, (6,)), (3*W/4, (34,)), (W, (6,))]),
        leg_br=bone(rotation=[(0, (20,)), (W/2, (-22,)), (W, (20,))]), shin_br=bone(rotation=[(0, (6,)), (3*W/4, (30,)), (W, (6,))]),
    )
    R = 0.55  # gallop with the lance couched
    A["run"] = loop(R,
        root=bone(position=[(0, (0, 1)), (R/4, (0, 3)), (R/2, (0, 1)), (3*R/4, (0, 3)), (R, (0, 1))]),
        body=bone(rotation=[(0, (6,)), (R/2, (-6,)), (R, (6,))]),
        neck=bone(rotation=[(0, (14,)), (R/2, (6,)), (R, (14,))]),
        head=bone(rotation=[(0, (8, 0, 0)), (R/2, (-2, 0, 0)), (R, (8, 0, 0))]),
        jaw=bone(rotation=[(0, (22,)), (R, (22,))]),
        tail=bone(rotation=[(0, (-30, 0, 4)), (R, (-30, 0, 4))]),
        rtorso=bone(rotation=[(0, (22,)), (R/2, (26,)), (R, (22,))]),
        rhead=bone(rotation=[(0, (-12,)), (R, (-12,))]),
        arm_r=bone(rotation=[(0, (-20, 0, 6)), (R, (-20, 0, 6))]),
        fore_r=bone(rotation=[(0, (-24,)), (R, (-24,))]),
        leg_fr=bone(rotation=[(0, (-48,)), (R/2, (30,)), (R, (-48,))]), shin_fr=bone(rotation=[(0, (10,)), (R/4, (60,)), (R/2, (30,)), (R, (10,))]),
        leg_fl=bone(rotation=[(0, (-40,)), (R/2, (36,)), (R, (-40,))]), shin_fl=bone(rotation=[(0, (14,)), (R/4, (64,)), (R/2, (24,)), (R, (14,))]),
        leg_br=bone(rotation=[(0, (34,)), (R/2, (-44,)), (R, (34,))]), shin_br=bone(rotation=[(0, (40,)), (R/2, (10,)), (3*R/4, (70,)), (R, (40,))]),
        leg_bl=bone(rotation=[(0, (40,)), (R/2, (-38,)), (R, (40,))]), shin_bl=bone(rotation=[(0, (34,)), (R/2, (12,)), (3*R/4, (66,)), (R, (34,))]),
    )
    # Lance thrust from the saddle. Hit at 0.4 s.
    A["lance"] = once(1.1,
        rtorso=bone(rotation=[(0, (0, 0)), (0.25, (-6, 22)), (0.4, (26, -6)), (0.7, (22, -4)), (1.1, (0, 0))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.25, (-18, 0, 14)), (0.4, (-45, 0, -6)), (0.7, (-40, 0, -6)), (1.1, (0, 0, 0))]),
        fore_r=bone(rotation=[(0, (0,)), (0.25, (-40,)), (0.4, (0,)), (1.1, (0,))]),
        neck=bone(rotation=[(0, (0,)), (0.4, (10,)), (1.1, (0,))]),
        body=bone(rotation=[(0, (0,)), (0.25, (-3,)), (0.4, (4,)), (1.1, (0,))]),
        rhead=bone(rotation=[(0, (0,)), (0.4, (-10,)), (1.1, (0,))]),
    )
    # Rears and stamps with the front hooves. Hit at 0.6 s.
    A["trample"] = once(1.3,
        body=bone(rotation=[(0, (0,)), (0.4, (-30,)), (0.5, (-32,)), (0.6, (6,)), (0.9, (4,)), (1.3, (0,))]),
        neck=bone(rotation=[(0, (0,)), (0.4, (12,)), (0.6, (14,)), (1.3, (0,))]),
        head=bone(rotation=[(0, (0,)), (0.4, (-14,)), (0.6, (14,)), (1.3, (0,))]),
        jaw=bone(rotation=[(0, (0,)), (0.4, (34,)), (0.6, (8,)), (1.3, (0,))]),
        leg_fr=bone(rotation=[(0, (0,)), (0.4, (-70,)), (0.5, (-74,)), (0.6, (-8,)), (1.3, (0,))]),
        leg_fl=bone(rotation=[(0, (0,)), (0.4, (-62,)), (0.5, (-68,)), (0.6, (-4,)), (1.3, (0,))]),
        shin_fr=bone(rotation=[(0, (0,)), (0.4, (60,)), (0.6, (0,)), (1.3, (0,))]),
        shin_fl=bone(rotation=[(0, (0,)), (0.4, (70,)), (0.6, (0,)), (1.3, (0,))]),
        rtorso=bone(rotation=[(0, (0,)), (0.4, (28,)), (0.6, (-6,)), (1.3, (0,))]),
        root=bone(position=[(0, (0, 0)), (0.6, (0, -1)), (1.3, (0, 0))]),
    )
    A["alert"] = once(1.2,
        body=bone(rotation=[(0, (0,)), (0.3, (-18,)), (0.9, (-16,)), (1.2, (0,))]),
        leg_fr=bone(rotation=[(0, (0,)), (0.3, (-40,)), (0.9, (-40,)), (1.2, (0,))]),
        leg_fl=bone(rotation=[(0, (0,)), (0.3, (-34,)), (0.9, (-34,)), (1.2, (0,))]),
        shin_fr=bone(rotation=[(0, (0,)), (0.3, (50,)), (0.9, (50,)), (1.2, (0,))]),
        shin_fl=bone(rotation=[(0, (0,)), (0.3, (50,)), (0.9, (50,)), (1.2, (0,))]),
        head=bone(rotation=[(0, (0,)), (0.3, (-20,)), (0.9, (-20,)), (1.2, (0,))]),
        jaw=bone(rotation=[(0, (0,)), (0.3, (40,)), (0.9, (40,)), (1.2, (0,))]),
        rtorso=bone(rotation=[(0, (0,)), (0.3, (14,)), (0.9, (14,)), (1.2, (0,))]),
    )
    # Horses sleep standing: head hung low, rider slumped, one hind leg rested.
    L = 4.0
    slump = loop(L,
        neck=bone(rotation=[(0, (-30,)), (L / 2, (-33,)), (L, (-30,))]),
        head=bone(rotation=[(0, (22,)), (L, (22,))]),
        jaw=bone(rotation=[(0, (14,)), (L, (14,))]),
        rtorso=bone(rotation=[(0, (30,)), (L / 2, (33,)), (L, (30,))]),
        rhead=bone(rotation=[(0, (34,)), (L, (34,))]),
        arm_r=bone(rotation=[(0, (40, 0, 0)), (L, (40, 0, 0))]),
        arm_l=bone(rotation=[(0, (50, 0, 0)), (L, (50, 0, 0))]),
        leg_bl=bone(rotation=[(0, (-12,)), (L, (-12,))]), shin_bl=bone(rotation=[(0, (22,)), (L, (22,))]),
        tail=bone(rotation=[(0, (0, 0, 4)), (L, (0, 0, 4))]),
    )
    for k in ("sleep_back", "sleep_face", "sleep_side", "sleep_slumped", "sleep_hunched", "sleep_standing"):
        A[k] = slump
    return A


# ------------------------------------------------------------------ death animations (played once, hold the last frame)
DEATH_STYLE = {"blighted_runner": "face", "blighted_miner": "face", "blighted_screamer": "face", "blighted_brute": "heavy",
               "blighted_juggernaut": "heavy", "tattered_walker": "face", "sodden_walker": "face"}

def death(name, r):
    """Dies in 0.85 s (under the 1 s the game keeps the body): 'back' staggers and falls backwards, 'face' falls forwards,
    'heavy' drops to the knees first then topples forwards. Root pivots at the feet; the lift keeps the body on the ground."""
    st, d, L = DEATH_STYLE.get(name, "back"), r["depth"], 0.85
    sign = -1 if st == "back" else 1
    lift = (0, d / 2 + (1 if sign > 0 else 0), 0)
    if st == "heavy":
        root = bone(rotation=[(0, (0,)), (0.4, (6,)), (0.85, (90,))],
                    position=[(0, (0, 0, 0)), (0.4, (0, -r["legH"] * 0.55, 1)), (0.85, lift)])
        legs = dict(leg_r=bone(rotation=[(0, (0,)), (0.4, (-70,)), (0.85, (-10,))]), leg_l=bone(rotation=[(0, (0,)), (0.4, (-60,)), (0.85, (-5,))]),
                    shin_r=bone(rotation=[(0, (0,)), (0.4, (95,)), (0.85, (20,))]), shin_l=bone(rotation=[(0, (0,)), (0.4, (90,)), (0.85, (15,))]))
    else:
        root = bone(rotation=[(0, (0,)), (0.25, (sign * -8,)), (0.85, (sign * 90,))],
                    position=[(0, (0, 0, 0)), (0.25, (0, 0, -sign * 1)), (0.85, lift)])
        legs = dict(leg_r=bone(rotation=[(0, (0,)), (0.25, (-24,)), (0.85, (-8,))]), leg_l=bone(rotation=[(0, (0,)), (0.25, (14,)), (0.85, (6,))]),
                    shin_r=bone(rotation=[(0, (0,)), (0.25, (36,)), (0.85, (10,))]), shin_l=bone(rotation=[(0, (0,)), (0.25, (20,)), (0.85, (8,))]))
    return once(L, root=root,
        torso=bone(rotation=[(0, (0, 0)), (0.25, (sign * -12, 6)), (0.85, (sign * -4, 4))]),
        head=bone(rotation=[(0, (0, 0, 0)), (0.25, (-sign * 18, 10, 0)), (0.85, (sign * 8, -14, 6))]),
        jaw=bone(rotation=[(0, (0,)), (0.25, (30,)), (0.85, (24,))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.25, (-40, 0, -35)), (0.85, (-10, 0, -50))]),
        arm_l=bone(rotation=[(0, (0, 0, 0)), (0.25, (-30, 0, 35)), (0.85, (-5, 0, 45))]),
        **legs)

def steed_death():
    """Collapses onto its side, rider thrown over its neck."""
    return once(0.9,
        root=bone(rotation=[(0, (0, 0, 0)), (0.3, (0, 0, 10)), (0.9, (0, 0, 84))], position=[(0, (0, 0, 0)), (0.9, (0, 7, 0))]),
        neck=bone(rotation=[(0, (0,)), (0.3, (-20,)), (0.9, (-10,))]),
        head=bone(rotation=[(0, (0,)), (0.9, (-20,))]),
        jaw=bone(rotation=[(0, (0,)), (0.3, (40,)), (0.9, (30,))]),
        leg_fr=bone(rotation=[(0, (0,)), (0.3, (-50,)), (0.9, (-20,))]), leg_fl=bone(rotation=[(0, (0,)), (0.3, (-40,)), (0.9, (10,))]),
        shin_fr=bone(rotation=[(0, (0,)), (0.3, (50,)), (0.9, (30,))]), shin_fl=bone(rotation=[(0, (0,)), (0.3, (60,)), (0.9, (30,))]),
        rtorso=bone(rotation=[(0, (0, 0)), (0.3, (-20, 0)), (0.9, (40, 20))]),
        rhead=bone(rotation=[(0, (0,)), (0.9, (-30,))]),
        arm_r=bone(rotation=[(0, (0, 0, 0)), (0.9, (-60, 0, -40))]), arm_l=bone(rotation=[(0, (0, 0, 0)), (0.9, (-40, 0, 40))]),
        tail=bone(rotation=[(0, (0, 0, 0)), (0.9, (-20, 0, 0))]))

REST = {
    "blighted_walker": dict(hunch=16, arm_r=-50, arm_l=-28, depth=4, shoulder=8, legH=12),
    "blighted_runner": dict(hunch=32, arm_r=-36, arm_l=-36, depth=3, shoulder=6, legH=13),
    "blighted_brute": dict(hunch=22, arm_r=-20, arm_l=-45, depth=8, shoulder=14, legH=13),
    "blighted_armored": dict(hunch=10, arm_r=-38, arm_l=-52, depth=5, shoulder=9, legH=12),
    "blighted_miner": dict(hunch=18, arm_r=-30, arm_l=-45, depth=4, shoulder=8, legH=12),
    "blighted_spitter": dict(hunch=38, arm_r=-25, arm_l=-25, depth=4, shoulder=8, legH=10),
    "blighted_bloater": dict(hunch=4, arm_r=-10, arm_l=-10, depth=12, shoulder=14, legH=9),
    "blighted_screamer": dict(hunch=-8, arm_r=-8, arm_l=-8, depth=3, shoulder=7, legH=15),
    "blighted_juggernaut": dict(hunch=14, arm_r=-28, arm_l=-40, depth=9, shoulder=16, legH=14),
    "blighted_steed": dict(hunch=0, arm_r=0, arm_l=0, depth=0, shoulder=0, legH=0),
    "blighted_captain": dict(hunch=4, arm_r=-14, arm_l=-42, depth=5, shoulder=9, legH=12),
}
NEW = dict(blighted_armored=armored, blighted_miner=miner, blighted_spitter=spitter, blighted_bloater=bloater,
           blighted_screamer=screamer, blighted_captain=captain, blighted_juggernaut=juggernaut, blighted_steed=steed)
# World walkers (natural spawns) reuse the Blighted walker animations with an upright rest pose.
WORLD = ["parched_walker", "tattered_walker", "frostbitten_walker", "sodden_walker"]
for _n in WORLD:
    REST[_n] = dict(hunch=8, arm_r=-45, arm_l=-30, depth=4, shoulder=8, legH=12)

REGULAR = dict(regular_walker=regular_walker, regular_runner=regular_runner, regular_brute=regular_brute, regular_screamer=regular_screamer)
REST["regular_walker"] = dict(hunch=12, arm_r=-40, arm_l=-20, depth=4, shoulder=8, legH=12)
REST["regular_runner"] = dict(hunch=28, arm_r=-36, arm_l=-36, depth=3, shoulder=6, legH=13)
REST["regular_brute"] = dict(hunch=20, arm_r=-24, arm_l=-34, depth=8, shoulder=13, legH=13)
REST["regular_screamer"] = dict(hunch=-6, arm_r=-10, arm_l=-10, depth=3, shoulder=7, legH=15)

if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "exp"
    for name, fn in [("blighted_walker", walker), ("blighted_runner", runner), ("blighted_brute", brute)] + [(n, world_walker) for n in WORLD] + list(NEW.items()) + list(REGULAR.items()):
        A = fn()
        if name == "blighted_steed":
            A["death"] = steed_death()
        else:
            A.update(sleeps(REST[name]))
            A["death"] = death(name, REST[name])
        if name in ("blighted_runner", "blighted_screamer", "blighted_juggernaut"):  # no jaw bone
            for a in A.values(): a["bones"].pop("jaw", None)
        if name in REGULAR:  # their jaw is the whole lower face, so it opens less far
            for a in A.values():
                for v in a["bones"].get("jaw", {}).get("rotation", {}).values(): v[0] = round(v[0] * 0.55, 2)
        if name == "regular_screamer": skirt(A)
        write(name, A, out)
        print(name, ", ".join(A.keys()))
