#!/usr/bin/env python3
"""Master loot chart: every container's items, chances and amounts per horde tier and danger, as one HTML page.
Run again after changing the pools: python3 tools/loot/chart.py [out.html]. Needs java 21; report.sh's gson.jar is reused."""
import json, os, re, subprocess, sys, tempfile, urllib.request

HERE = os.path.dirname(os.path.abspath(__file__))
MAIN = os.path.join(HERE, "../../custom-mods/alekseyshordes/src/main")
SAMPLES = 100_000

SECTIONS = [("Military", ["military_crate", "rifle_case", "gun_safe", "ammo_box", "ordnance_crate", "airdrop_crate"]),
            ("Supplies", ["medical_chest", "ration_crate", "parts_crate", "tool_chest", "cooler", "duffel_bag"]),
            ("Homes and offices", ["kitchen_cabinet", "fridge", "medicine_cabinet", "dresser", "wardrobe", "locker", "filing_cabinet", "trash_pile"]),
            ("Plain supply crates", ["supply_crate_weapons", "supply_crate_medical", "supply_crate_food", "supply_crate_utility"]),
            ("Scraps (the many ordinary boxes)", ["scraps", "scraps_food", "scraps_meds", "scraps_tools"])]

# names the game takes from other mods or the gun pack; everything else is the id with capitals
NAMES = {
    "gun:glock_17": "Glock 17", "gun:db_short": "Sawed-off double barrel", "gun:db_long": "Double barrel shotgun", "gun:taurus943": "Taurus 943", "gun:taurus500": "Taurus 500",
    "gun:m1911": "M1911", "gun:p320": "P320", "gun:m1866": "M1866 lever rifle", "gun:cz75": "CZ 75", "gun:deagle": "Desert Eagle", "gun:deagle_golden": "Golden Desert Eagle",
    "gun:hk_mk23": "HK Mk23", "gun:m1897": "M1897 shotgun", "gun:m870": "M870 shotgun", "gun:m9a4": "M9A4", "gun:rhino357": "Rhino .357", "gun:springfield1873": "Springfield 1873",
    "gun:timeless50": "Timeless .50", "gun:b93r": "Beretta 93R", "gun:hk_mp5a5": "MP5A5", "gun:hk_mp7a1": "MP7", "gun:m1014": "M1014 shotgun", "gun:p90": "P90", "gun:spas_12": "SPAS-12",
    "gun:tec_9": "TEC-9", "gun:ump45": "UMP45", "gun:uzi": "Uzi", "gun:vector45": "Vector .45", "gun:aa12": "AA-12", "gun:ak12": "AK-12", "gun:ak47": "AK-47", "gun:ak74m": "AK-74M",
    "gun:aug": "AUG", "gun:fn_fal": "FN FAL", "gun:g36k": "G36K", "gun:hcar": "HCAR", "gun:hk416d": "HK416D", "gun:hk_g3": "G3", "gun:lonetrail": "Lone Trail", "gun:m16a1": "M16A1",
    "gun:m16a4": "M16A4", "gun:m4a1": "M4A1", "gun:mcx_spear_lt": "MCX Spear LT", "gun:mk18": "Mk18", "gun:qbz_191": "QBZ-191", "gun:qbz_95": "QBZ-95", "gun:qr_24": "QR-24",
    "gun:scar_l": "SCAR-L", "gun:spr15hb": "SPR-15 HB", "gun:type_81": "Type 81", "gun:urgi": "URG-I", "gun:kar98": "Kar98k", "gun:m249": "M249", "gun:m320": "M320 grenade launcher",
    "gun:mk14": "Mk14 EBR", "gun:rpk": "RPK", "gun:scar_h": "SCAR-H", "gun:scar_mk20": "SCAR Mk20", "gun:sks_tactical": "SKS Tactical", "gun:svd": "SVD", "gun:ai_awp": "AWP",
    "gun:m107": "M107 .50 cal", "gun:m700": "M700", "gun:m95": "M95 .50 cal", "gun:mrad": "MRAD", "gun:pkm": "PKM", "gun:rpg7": "RPG-7", "gun:fn_evolys": "FN Evolys",
    "gun:hm50b": "HM50B", "gun:minigun": "Minigun",
    "ammo:12g": "12 gauge", "ammo:22wmr": ".22 WMR", "ammo:308": ".308", "ammo:30_06": ".30-06", "ammo:338": ".338", "ammo:357mag": ".357 Magnum", "ammo:45acp": ".45 ACP",
    "ammo:46x30": "4.6x30mm", "ammo:50ae": ".50 AE", "ammo:50bmg": ".50 BMG", "ammo:545x39": "5.45x39mm", "ammo:556x45": "5.56x45mm", "ammo:57x28": "5.7x28mm",
    "ammo:58x42": "5.8x42mm", "ammo:762x39": "7.62x39mm", "ammo:762x54": "7.62x54mmR", "ammo:792x57": "7.92x57mm", "ammo:9mm": "9mm", "ammo:40mm": "40mm grenade", "ammo:rpg_rocket": "RPG rocket",
    "ammo:300blk": ".300 Blackout", "ammo:45_70": ".45-70", "ammo:500mag": ".500 Magnum",
    "part:sight_rmr_dot": "RMR red dot sight", "part:sight_t2": "T2 red dot sight", "part:laser_compact": "Compact laser", "part:scope_acog_ta31": "ACOG scope",
    "part:scope_elcan_4x": "Elcan 4x scope", "part:scope_standard_8x": "8x scope", "part:scope_mk5hd": "Mk5HD scope", "part:grip_magpul_afg": "Angled foregrip",
    "part:muzzle_brake_cyclone_d2": "Cyclone muzzle brake", "part:muzzle_silencer_ursus": "Ursus suppressor", "part:muzzle_silencer_phantom_s1": "Phantom suppressor",
    "part:muzzle_silencer_vulture": "Vulture suppressor", "part:ammo_mod_slug": "Slug rounds mod", "part:ammo_mod_hp": "Hollow point mod", "part:ammo_mod_fmj": "Full metal jacket mod",
    "part:ammo_mod_i": "Incendiary rounds mod", "part:ammo_mod_he": "Explosive rounds mod",
}


def name(key, lang):
    if key in NAMES: return NAMES[key]
    kind, id = key.split(":", 1)
    if kind == "alekseyshordes":
        for k in (f"item.{kind}.{id}", f"block.{kind}.{id}"):
            if k in lang: return lang[k]
    if kind == "part" and f"attachment.alekseyshordes.{id}.name" in lang: return re.sub("§.", "", lang[f"attachment.alekseyshordes.{id}.name"])
    words = id.replace("_", " ")
    return words[0].upper() + words[1:]


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else "loot-chart.html"
    tmp = os.path.join(tempfile.gettempdir(), "loot-report")
    os.makedirs(tmp + "/out", exist_ok=True)
    gson = tmp + "/gson.jar"
    if not os.path.exists(gson): urllib.request.urlretrieve("https://repo1.maven.org/maven2/com/google/code/gson/gson/2.10.1/gson-2.10.1.jar", gson)
    subprocess.run(["javac", "-d", tmp + "/out", "-cp", gson, f"{MAIN}/java/dev/aleksey/hordes/loot/LootRoller.java", f"{HERE}/Chart.java"], check=True)
    raw = subprocess.run(["java", "-cp", os.pathsep.join([tmp + "/out", gson]), "Chart", f"{MAIN}/resources/data/alekseyshordes/scavenge", str(SAMPLES)],
                         check=True, capture_output=True, text=True).stdout
    data = json.loads(raw)
    lang = json.load(open(f"{MAIN}/resources/assets/alekseyshordes/lang/en_us.json"))
    listed = [t for _, ids in SECTIONS for t in ids]
    missing = set(data["tables"]) ^ set(listed)
    if missing: sys.exit(f"SECTIONS in chart.py and the pools differ: {sorted(missing)}")
    data["sections"] = SECTIONS
    data["boxes"] = {t: lang.get(f"container.alekseyshordes.{t}") or lang.get(f"block.alekseyshordes.{t}") or t for t in listed}
    data["names"] = {r[0]: name(r[0], lang) for v in data["data"].values() for r in v["rows"]}
    del data["tables"]
    page = open(f"{HERE}/chart.html", encoding="utf-8").read().replace("/*DATA*/null", json.dumps(data, separators=(",", ":")).replace("</", "<\\/"))
    with open(out, "w", encoding="utf-8") as f: f.write(page)
    print(out, len(page) // 1024, "KB")


if __name__ == "__main__":
    main()
