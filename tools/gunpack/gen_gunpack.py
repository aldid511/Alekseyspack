"""Generate the Horde gun-pack override for TaCZ.

Reads TaCZ's default gun data (JSON5 with // comments), writes a folder pack that overrides only the
guns it changes. Balance rules (numbers at the top, tiers come from GearTuning.java):

  * Shotguns (bullet_amount > 1): 125% out to 4 blocks, then falling by a step per block from 100% at 4 to 50% at 8, 15% beyond.
  * Slow bullets (speed <= SLOW_SPEED): each step's damage is scaled by FALLOFF[i] / FALLOFF[0].
  * Armor piercing: H4+ guns get extra_damage.armor_ignore of at least AP_ARMOR_IGNORE.
  * Penetration: H3+ guns get bullet.pierce of at least 2 (H3) or 3 (H4+), so bullets pass through several zombies.
  * Headshots: H4+ guns get head_shot_multiplier of at least HEAD_HEAVY; shotguns at least HEAD_SHOTGUN.

Usage: python3 tools/gunpack/gen_gunpack.py <tacz_default_gun_dir> <out_dir>
  tacz_default_gun_dir = the folder holding the *_data.json files (device: .../tacz/tacz_default_gun/data/tacz/data/guns)
  out_dir              = tacz/zz_horde_gunpack. The name starts with zz so it loads after tacz_default_gun
                         (TaCZ reads gun packs in name order, so a later pack wins). Layout matches the default pack:
                         gunpack.meta.json plus data/tacz/data/guns/<id>_data.json.
Run with -I so nothing in the current folder can shadow a module.
"""
import copy
import json
import os
import re
import sys

FALLOFF = [1.0, 0.6, 0.35, 0.2]
SLOW_SPEED = 250
AP_ARMOR_IGNORE = 0.5
HEAD_HEAVY = 2.0
HEAD_SHOTGUN = 1.8
HEAVY_TIER = 4
SHOTGUN_CLOSE_BLOCKS = 4
SHOTGUN_MID_BLOCKS = 8
SHOTGUN_CLOSE_MULT = 1.25
SHOTGUN_FAR_MULT = 0.15
PIERCE_TIER = 3       # H3+ rifles
PIERCE_RIFLE = 2      # entities a bullet passes through, H3 rifles
PIERCE_HEAVY = 3      # H4+ DMRs, LMGs and snipers

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
TIERS_JAVA = os.path.join(ROOT, "custom-mods", "alekseyshordes", "src", "main", "java",
                          "dev", "aleksey", "hordes", "gear", "GearTuning.java")


def strip_json5(text):
    """Remove // and /* */ comments outside strings, and trailing commas, so json can parse it."""
    out, in_str, i = [], False, 0
    while i < len(text):
        c = text[i]
        if in_str:
            out.append(c)
            if c == "\\" and i + 1 < len(text):
                out.append(text[i + 1])
                i += 2
                continue
            if c == '"':
                in_str = False
        elif c == '"':
            in_str = True
            out.append(c)
        elif c == "/" and text[i:i + 2] == "//":
            while i < len(text) and text[i] != "\n":
                i += 1
            continue
        elif c == "/" and text[i:i + 2] == "/*":
            end = text.find("*/", i + 2)
            i = len(text) if end < 0 else end + 2
            out.append(" ")
            continue
        else:
            out.append(c)
        i += 1
    return re.sub(r",\s*([}\]])", r"\1", "".join(out))


def load_tiers():
    with open(TIERS_JAVA, encoding="utf-8") as f:
        src = f.read()
    return {m.group(1): int(m.group(2))
            for m in re.finditer(r'Map\.entry\("tacz:([a-z0-9_]+)",\s*(\d)\)', src)}


def apply_rules(gun, tier):
    g = copy.deepcopy(gun)
    bullet = g.setdefault("bullet", {})
    extra = bullet.setdefault("extra_damage", {})
    pellets = bullet.get("bullet_amount", 1)
    speed = bullet.get("speed", 0)
    if pellets > 1:
        # Shotguns: very strong up close, gone within a few blocks.
        steps = extra.get("damage_adjust")
        if isinstance(steps, list) and steps and "damage" in steps[0]:
            base = steps[0]["damage"]
            # 125% out to 4 blocks, then one step per block falling linearly from 100% at 4 to 50% at 8.
            steps = [{"distance": SHOTGUN_CLOSE_BLOCKS, "damage": round(base * SHOTGUN_CLOSE_MULT, 3)}]
            span = SHOTGUN_MID_BLOCKS - SHOTGUN_CLOSE_BLOCKS
            for d in range(SHOTGUN_CLOSE_BLOCKS + 1, SHOTGUN_MID_BLOCKS + 1):
                mult = 1.0 - 0.5 * (d - SHOTGUN_CLOSE_BLOCKS) / span
                steps.append({"distance": d, "damage": round(base * mult, 3)})
            steps.append({"distance": "infinite", "damage": round(base * SHOTGUN_FAR_MULT, 3)})
            extra["damage_adjust"] = steps
    elif speed <= SLOW_SPEED:
        steps = extra.get("damage_adjust")
        if isinstance(steps, list):
            for i, step in enumerate(steps[:len(FALLOFF)]):
                if "damage" in step:
                    step["damage"] = round(step["damage"] * FALLOFF[i] / FALLOFF[0], 3)
    if "pierce" in bullet and tier >= PIERCE_TIER:
        bullet["pierce"] = max(bullet["pierce"], PIERCE_HEAVY if tier >= HEAVY_TIER else PIERCE_RIFLE)
    if tier >= HEAVY_TIER:
        extra["armor_ignore"] = max(extra.get("armor_ignore", 0.0), AP_ARMOR_IGNORE)
        extra["head_shot_multiplier"] = max(extra.get("head_shot_multiplier", 1.0), HEAD_HEAVY)
    if pellets > 1:
        extra["head_shot_multiplier"] = max(extra.get("head_shot_multiplier", 1.0), HEAD_SHOTGUN)
    return g


def main():
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    src, out = sys.argv[1], sys.argv[2]
    tiers = load_tiers()
    dst = os.path.join(out, "data", "tacz", "data", "guns")
    os.makedirs(dst, exist_ok=True)
    count = 0
    for name in sorted(os.listdir(src)):
        if not name.endswith("_data.json"):
            continue
        gun_id = name[:-len("_data.json")]
        with open(os.path.join(src, name), encoding="utf-8") as f:
            gun = json.loads(strip_json5(f.read()))
        new = apply_rules(gun, tiers.get(gun_id, 1))
        with open(os.path.join(dst, name), "w", encoding="utf-8") as f:
            json.dump(new, f, indent=2)
            f.write("\n")
        count += 1
    with open(os.path.join(out, "gunpack.meta.json"), "w", encoding="utf-8") as f:
        json.dump({"namespace": "tacz",
                   "dependencies": {"minecraft": "[1.21.1]"}}, f, indent=2)
        f.write("\n")
    print(f"wrote {count} gun overrides to {out}")


if __name__ == "__main__":
    main()
