"""Generate the Horde gun overrides for TaCZ.

Reads TaCZ's default gun data (JSON5 with // comments), writes the gun values to kubejs/data/tacz and the bayonet looks
to our gun pack. Balance rules (numbers at the top, tiers come from GearTuning.java):

  * Shotguns (bullet_amount > 1): the SHOTGUN_FALLOFF steps (hard hitting to 12 blocks, gone by 18), and each pellet
    passes through one zombie into a second.
  * Assault rifles: the M4A1 is the yardstick and stays as TaCZ has it; AR_CHARACTER sets the others apart from it.
  * Speed, drag and drop: the real muzzle velocity of the gun (MUZZLE_MPS) and the real bullet of the cartridge
    (CALIBERS), fitted to TaCZ's speed, friction and gravity by ballistics.py.
  * Damage at range (not shotguns) follows the energy the bullet has left: TaCZ's close damage until a tenth of the
    energy is gone, then a tenth less, and so on, out to DAMAGE_BLOCKS.
  * Armor piercing (extra_damage.armor_ignore) and penetration (bullet.pierce) come from the real bullet mass,
    diameter and muzzle velocity in CALIBERS and MUZZLE_MPS, not from the gun tier. Explosive rounds are left alone.
    pierce is the total number of zombies one bullet can hit: 1 stops in the first, 3 passes through two into a third.
  * FMJ magazines: one more zombie, and FMJ_AP of the remaining armor ignored (TaCZ's own FMJ only adds pierce
    to guns that already have 3 or more).
  * Ranked bayonets (BAYONETS): loot only (no recipe, handed out by CrateLoot.java), fixed stats. They reuse TaCZ's
    own models and icons by reference. Names and tooltips are in the mod's lang file, because a lang file in this
    pack could hide TaCZ's.
  * Headshots: H4+ guns get head_shot_multiplier of at least HEAD_HEAVY; shotguns at least HEAD_SHOTGUN.
    The guns in HEAD_EARLY get their own multiplier.

Usage: python3 tools/gunpack/gen_gunpack.py <tacz_default_gun_dir> <out_dir>
       python3 tools/gunpack/gen_gunpack.py --retune
  tacz_default_gun_dir = the folder holding the *_data.json files (device: .../tacz/tacz_default_gun/data/tacz/data/guns)
  out_dir              = tacz/aa_horde_gunpack, which holds only gunpack.meta.json and assets. Everything under data/
                         goes to DATA (kubejs/data/tacz) instead: TaCZ reads gun packs in whatever order the disk lists
                         them (GunPackLoader.scanExtensions), so a pack can't be sure to beat tacz_default_gun on Linux.
                         A datapack, which KubeJS makes of kubejs/data, always sits above every gun pack.
Run with -I so nothing in the current folder can shadow a module (it still finds ballistics.py next to it).
"""
import copy
import json
import math
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))    # -I leaves the script's own folder out
import ballistics

DAMAGE_BLOCKS = 300
MIN_REACH = 200
HEAD_HEAVY = 2.0
# Early pistol-calibre guns that felt weak next to melee (played 0.7.78): a headshot boost, body damage unchanged.
HEAD_EARLY = {"m1866": 2.5, "p320": 2.25, "glock_17": 2.25}
HEAD_SHOTGUN = 1.8
HEAVY_TIER = 4
# (up to this many blocks, share of TaCZ's close damage). Sharp but late (played 0.7.79: too weak past a few blocks).
SHOTGUN_FALLOFF = [(5, 1.25), (12, 1.0), (14, 0.8), (16, 0.55), (18, 0.35), ("infinite", 0.15)]
# Zombies one buckshot pellet can hit. Real pellet energy would give 1; 2 is for the play target of 2-3 kills in 1-2 shots.
SHOTGUN_PIERCE = 2

# Assault rifles that should feel different from the M4A1 (7 damage, 800 rpm, 0.55 up / 0.35 sideways kick, 0.2 weight
# on the aim time). Only the listed fields change. pitch and yaw are the biggest kick of the recoil curve.
AR_CHARACTER = {
    "ak12": {"rpm": 700, "pitch": 0.35},                                   # the tame modern AK
    "hk416d": {"damage": 7.5, "rpm": 750, "pitch": 0.45},                  # heavier, steadier M4
    "mk18": {"damage": 7, "rpm": 850, "pitch": 0.75, "aim_time": 0.14},    # short M4: quick to aim, jumpy
    "scar_l": {"damage": 8.5, "rpm": 625, "pitch": 0.35},                  # slow, flat shooting
    "aug": {"damage": 7.5, "rpm": 700, "pitch": 0.3},                      # accurate bullpup
    "type_81": {"rpm": 550, "pitch": 0.35},                                # an AK that kicks little and fires slowly
    "mcx_spear_lt": {"damage": 9, "rpm": 650},                             # heavy .300 rounds, no bullet hose
}

# The cartridge. Real bullet: mass (g), diameter (mm), AP factor, drag table and ballistic coefficient (lb/in2).
# The AP factor is 1 for ordinary ball; 5.7 and 4.6 fire hard-cored bullets designed to defeat body armor, so their
# energy counts for more against armor. Where the coefficients come from:
#   SIG = SIG Sauer ballistics data 2024; SCHV = 196800revolutionsperminute.blogspot.com, "A comparison of SCHV
#   cartridges"; Lapua = catalog 2024; Hawks = chuckhawks.com rifle trajectory table; Buddy = ballistic-buddy.com;
#   Hornady = worked out from the speeds at 0, 50 and 100 yards on hornady.com; est. = no published figure found.
CALIBERS = {
    "tacz:12g": (3.5, 8.4, 1.0, "GS", 0.071),          # one 00 buckshot pellet: a plain sphere
    "tacz:22wmr": (2.6, 5.7, 1.0, "G1", 0.100),        # Hawks, 40 gr
    "tacz:45acp": (14.9, 11.5, 1.0, "G1", 0.205),      # SIG, 230 gr FMJ
    "tacz:9mm": (8.0, 9.03, 1.0, "G1", 0.165),         # SIG, 124 gr FMJ
    "tacz:357mag": (10.2, 9.07, 1.0, "G1", 0.145),     # SIG 125 gr FMJ (.115), scaled to 158 gr by weight
    "tacz:50ae": (19.4, 12.7, 1.0, "G1", 0.120),       # Hornady, 300 gr XTP
    "tacz:500mag": (25.9, 12.7, 1.0, "G1", 0.164),     # Hornady 300 gr FTX (.123), scaled to 400 gr by weight
    "tacz:45_70": (26.2, 11.6, 1.0, "G1", 0.214),      # Hawks, 405 gr
    "tacz:57x28": (2.02, 5.7, 3.0, "G1", 0.155),       # est., 31 gr
    "tacz:46x30": (2.0, 4.65, 2.5, "G1", 0.180),       # est., 31 gr
    "tacz:300blk": (8.1, 7.82, 1.0, "G1", 0.313),      # SIG, 125 gr FMJ
    "tacz:762x39": (7.97, 7.9, 1.0, "G7", 0.156),      # SCHV, M43
    "tacz:545x39": (3.43, 5.6, 1.0, "G7", 0.168),      # SCHV, 7N6
    "tacz:556x45": (4.0, 5.7, 1.0, "G7", 0.151),       # SCHV, M855
    "tacz:58x42": (4.6, 6.0, 1.0, "G7", 0.191),        # SCHV, DBP-10
    "tacz:308": (9.5, 7.82, 1.0, "G1", 0.398),         # Buddy, M80 147 gr
    "tacz:30_06": (9.7, 7.82, 1.0, "G1", 0.400),       # SIG, 150 gr
    "tacz:762x54": (9.6, 7.92, 1.0, "G1", 0.390),      # est. from M80, 148 gr
    "tacz:792x57": (12.8, 8.2, 1.0, "G1", 0.426),      # Hawks, 200 gr
    "tacz:338": (16.2, 8.6, 1.0, "G1", 0.625),         # Lapua, 250 gr Lock Base
    "tacz:50bmg": (42.8, 12.95, 1.0, "G1", 0.670),     # est., M33 660 gr
}

# The gun: approximate real muzzle velocity (m/s) of each gun with its usual barrel. Guns marked "est." are fictional or have
# no published figure, so theirs is estimated from the caliber and barrel length. A gun that gets a second cartridge
# needs a second speed here: the speed belongs to the barrel and the cartridge together.
MUZZLE_MPS = {
    "aa12": 380, "db_long": 390, "db_short": 340, "m1014": 385, "m1897": 385, "m870": 385, "spas_12": 385,
    "taurus943": 330,
    "hk_mk23": 270, "m1866": 300, "m1911": 253, "p320": 250, "ump45": 285, "vector45": 265,     # m1866: est.
    "b93r": 375, "cz75": 365, "m9a4": 370, "glock_17": 365, "hk_mp5a5": 400, "tec_9": 360, "uzi": 400,
    "deagle_golden": 430, "rhino357": 410,
    "deagle": 448, "timeless50": 440,                                                           # timeless50: est.
    "taurus500": 500,
    "springfield1873": 411,
    "p90": 715,
    "hk_mp7a1": 720,
    "mcx_spear_lt": 655,                                                                        # est. (short barrel)
    "ak47": 715, "type_81": 730, "rpk": 745, "sks_tactical": 735,
    "ak12": 890, "ak74m": 900, "qr_24": 880,                                                    # qr_24: est.
    "mk18": 762, "g36k": 850, "scar_l": 870, "hk416d": 878, "m4a1": 878, "urgi": 899, "m249": 915,
    "spr15hb": 930, "aug": 940, "m16a4": 948, "m16a1": 960,
    "qbz_191": 900, "qbz_95": 930,                                                              # qbz_191: est.
    "fn_evolys": 800, "hk_g3": 800, "scar_h": 802, "fn_fal": 840, "scar_mk20": 845,             # fn_evolys: est.
    "mk14": 853, "minigun": 853,
    "lonetrail": 700, "hcar": 790, "m700": 870,                                                 # lonetrail, hcar: est.
    "pkm": 825, "svd": 830,
    "kar98": 760,
    "ai_awp": 900, "mrad": 905,
    "hm50b": 850, "m107": 853, "m95": 854,                                                      # hm50b: est.
}
EXPLOSIVE_AMMO = {"tacz:40mm", "tacz:rpg_rocket"}

# Zombies hit by one bullet, by muzzle energy per mm of bullet diameter (J/mm).
PIERCE_STEPS = [(1000, 7), (600, 5), (350, 4), (180, 3), (35, 2), (0, 1)]
# armor_ignore = d / (d + AP_HALF), where d is muzzle energy per mm2 of bullet cross-section times the AP factor.
AP_HALF = 60.0
FMJ_AP = 0.35

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
DATA = os.path.join(ROOT, "kubejs", "data", "tacz")      # server data: guns, attachments, tags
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


# Loot-only bayonets: id -> (TaCZ look it borrows, damage, reach bonus, arc degrees, knockback). M9 is 6, 6H3 is 5.
BAYONETS = {
    "horde_bayonet_rusted": ("bayonet_6h3", 7, 2.0, 45, 0.4),
    "horde_bayonet_surplus": ("bayonet_6h3", 10, 2.0, 45, 0.5),
    "horde_bayonet_tempered": ("bayonet_m9", 14, 2.25, 50, 0.6),
    "horde_bayonet_warden": ("bayonet_m9", 22, 2.5, 60, 0.8),
}
# Guns that take the ranked bayonets: the tags TaCZ's AR and AK families use, plus the two pump shotguns so the
# early ranks have a gun to go on.
BAYONET_TAGS = ["bayonet_ar", "bayonet_ak"]
BAYONET_SHOTGUNS = ["m870", "m1897"]


def read_json5(path):
    with open(path, encoding="utf-8") as f:
        return json.loads(strip_json5(f.read()))


def write_json(path, value):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(value, f, indent=2)
        f.write("\n")


def write_bayonets(src, out):
    data = DATA
    for sort, (name, (look, damage, reach, arc, knockback)) in enumerate(BAYONETS.items(), 20):
        write_json(os.path.join(data, "data", "attachments", name + "_data.json"), {
            "weight": 0.34, "ads": {"addend": 0.03},
            "melee": {"distance": reach, "range_angle": arc, "damage": damage, "knockback": knockback, "prep": 0.1}})
        write_json(os.path.join(data, "index", "attachments", name + ".json"), {
            "name": f"attachment.alekseyshordes.{name}.name", "tooltip": f"attachment.alekseyshordes.{name}.tooltip",
            "display": f"tacz:{name}_display", "data": f"tacz:{name}_data", "type": "muzzle", "sort": sort})
        write_json(os.path.join(out, "assets", "tacz", "display", "attachments", name + "_display.json"), {
            "slot": f"tacz:attachment/slot/{look}", "model": f"tacz:attachment/{look}_geo",
            "texture": f"tacz:attachment/uv/{look}", "show_muzzle": True,
            "sounds": {"install": "tacz:attachments/bayonet_install",
                       "uninstall": "tacz:attachments/bayonet_uninstall"}})
    # Tag files keep TaCZ's own entries, so they are right whether TaCZ merges the two packs' files or takes ours.
    ids = ["tacz:" + name for name in BAYONETS]
    tags = BAYONET_TAGS + ["allow_attachments/" + gun for gun in BAYONET_SHOTGUNS]
    for tag in tags:
        rel = os.path.join("tacz_tags", "attachments", tag + ".json")
        stock = read_json5(os.path.join(src, "..", "..", rel))
        write_json(os.path.join(data, rel), stock + ids)


def penetration(gun_id, ammo):
    """(pierce, armor_ignore) of a gun from its caliber and real muzzle velocity."""
    mass, dia, ap_factor, _, _ = CALIBERS[ammo]
    energy = 0.5 * mass / 1000 * MUZZLE_MPS[gun_id] ** 2
    pierce = next(n for limit, n in PIERCE_STEPS if energy / dia >= limit)
    density = energy / (math.pi * dia * dia / 4) * ap_factor
    return pierce, round(density / (density + AP_HALF), 3)


def range_damage(close, muzzle, model, bc):
    """TaCZ's damage steps for a bullet that does `close` damage up close, from the energy it has left."""
    flight = ballistics.real_flight(muzzle, model, bc, DAMAGE_BLOCKS)
    steps, tenths = [], 10
    for blocks, (speed, _) in enumerate(flight):
        left = 10 * (speed / muzzle) ** 2
        while left < tenths - 1:
            steps.append({"distance": blocks, "damage": round(close * tenths / 10, 3)})
            tenths -= 1
    return steps + [{"distance": "infinite", "damage": round(close * tenths / 10, 3)}]


def fmj_rules(att):
    a = copy.deepcopy(att)
    a["pierce"] = {"function": "y = x + 1"}
    a["armor_ignore"] = {"function": f"y = x + (1 - x) * {FMJ_AP}"}
    return a


def set_kick(curve, peak):
    """Scale a recoil curve so that its biggest kick is `peak`."""
    now = max(abs(v) for key in curve for v in key["value"])
    for key in curve:
        key["value"] = [round(v * peak / now, 4) for v in key["value"]]


def apply_rules(gun, tier, gun_id):
    g = copy.deepcopy(gun)
    bullet = g.setdefault("bullet", {})
    extra = bullet.setdefault("extra_damage", {})
    pellets = bullet.get("bullet_amount", 1)
    explosive = gun["ammo"] in EXPLOSIVE_AMMO
    if pellets > 1:
        base = bullet["damage"]      # TaCZ's close damage
        extra["damage_adjust"] = [{"distance": d, "damage": round(base * m, 3)} for d, m in SHOTGUN_FALLOFF]
    character = AR_CHARACTER.get(gun_id, {})
    if "rpm" in character:
        g["rpm"] = character["rpm"]
    if "aim_time" in character:
        g["aim_time"] = character["aim_time"]
    for axis in ("pitch", "yaw"):
        if axis in character:
            set_kick(g["recoil"][axis], character[axis])
    if "damage" in character:
        bullet["damage"] = character["damage"]
        extra["damage_adjust"] = [{"distance": "infinite", "damage": character["damage"]}]    # range steps come below
    if not explosive:
        muzzle, (_, _, _, model, bc) = MUZZLE_MPS[gun_id], CALIBERS[gun["ammo"]]
        bullet["speed"] = round(muzzle / ballistics.SPEED_SETTING, 1)
        bullet["friction"], bullet["gravity"] = ballistics.fit(muzzle, model, bc)
        if pellets == 1:
            steps = extra.get("damage_adjust")
            close = steps[0]["damage"] if steps else bullet["damage"]
            extra["damage_adjust"] = range_damage(close, muzzle, model, bc)
            # TaCZ removes a bullet after `life` seconds: long enough to reach MIN_REACH blocks
            ticks = math.log(1 - MIN_REACH * bullet["friction"] / (muzzle / 20)) / math.log(1 - bullet["friction"])
            bullet["life"] = max(bullet["life"], math.ceil(ticks + 1) / 20)
        bullet["pierce"], extra["armor_ignore"] = penetration(gun_id, gun["ammo"])
        if pellets > 1:
            bullet["pierce"] = SHOTGUN_PIERCE
    if gun_id in HEAD_EARLY:
        extra["head_shot_multiplier"] = HEAD_EARLY[gun_id]
    if tier >= HEAVY_TIER:
        extra["head_shot_multiplier"] = max(extra.get("head_shot_multiplier", 1.0), HEAD_HEAVY)
    if pellets > 1:
        extra["head_shot_multiplier"] = max(extra.get("head_shot_multiplier", 1.0), HEAD_SHOTGUN)
    return g


def retune():
    """Apply the gun rules again to the gun files this script already wrote, for when TaCZ's files are not at hand. Every rule
    gives the same result on its own output; FMJ and the bayonets are left as they are (FMJ would compound)."""
    tiers = load_tiers()
    dst = os.path.join(DATA, "data", "guns")
    for name in sorted(os.listdir(dst)):
        gun_id = name[:-len("_data.json")]
        gun = read_json5(os.path.join(dst, name))
        write_json(os.path.join(dst, name), apply_rules(gun, tiers.get(gun_id, 1), gun_id))
    print(f"retuned {dst}")


def main():
    if sys.argv[1:] == ["--retune"]:
        return retune()
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    src, out = sys.argv[1], sys.argv[2]
    tiers = load_tiers()
    dst = os.path.join(DATA, "data", "guns")
    os.makedirs(dst, exist_ok=True)
    count = 0
    for name in sorted(os.listdir(src)):
        if not name.endswith("_data.json"):
            continue
        gun_id = name[:-len("_data.json")]
        with open(os.path.join(src, name), encoding="utf-8") as f:
            gun = json.loads(strip_json5(f.read()))
        new = apply_rules(gun, tiers.get(gun_id, 1), gun_id)
        with open(os.path.join(dst, name), "w", encoding="utf-8") as f:
            json.dump(new, f, indent=2)
            f.write("\n")
        count += 1
    fmj = os.path.join("attachments", "ammo_mod_fmj_data.json")
    with open(os.path.join(src, "..", fmj), encoding="utf-8") as f:
        att = json.loads(strip_json5(f.read()))
    os.makedirs(os.path.join(dst, "..", "attachments"), exist_ok=True)
    with open(os.path.join(dst, "..", fmj), "w", encoding="utf-8") as f:
        json.dump(fmj_rules(att), f, indent=2)
        f.write("\n")
    with open(os.path.join(out, "gunpack.meta.json"), "w", encoding="utf-8") as f:
        json.dump({"namespace": "tacz",
                   "dependencies": {"minecraft": "[1.21.1]"}}, f, indent=2)
        f.write("\n")
    write_bayonets(src, out)
    print(f"wrote {count} gun overrides and {len(BAYONETS)} bayonets to {out}")


if __name__ == "__main__":
    main()
