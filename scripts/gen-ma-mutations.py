#!/usr/bin/env python3
"""Generates AgriCraft ReReloaded mutation files for the Mystical Agriculture crop tree.

Edit TREE below, then run: python3 scripts/gen-ma-mutations.py
Output: packs/tech/kubejs/data/alekseyspack/agricraft/mutations/*.json (old files are replaced)
and docs/ma-crop-tree.md.
Crops whose material mod is not installed are skipped by AgriCraft at runtime.
"""
import json, pathlib, shutil

# MA tier of every crop used (from MysticalAgriculture ModCrops, 1.21 branch).
TIER = {
    "elemental": "air earth fire water",
    1: "inferium stone dirt wood ice deepslate",
    2: "nature dye nether coal coral honey amethyst pig chicken cow sheep squid fish slime turtle "
       "rubber silicon sulfur aluminum saltpeter apatite mystical_flower basalt",
    3: "iron copper nether_quartz glowstone redstone obsidian prismarine zombie skeleton creeper spider "
       "rabbit tin bronze zinc brass silver lead manasteel sky_stone certus_quartz blizz blitz basalz",
    4: "gold lapis_lazuli end experience blaze ghast enderman steel nickel constantan electrum invar "
       "uranium signalum lumium osmium fluorite fluix energized_steel blazing_crystal refined_glowstone "
       "refined_obsidian elementium",
    5: "diamond emerald netherite wither_skeleton enderium terrasteel niotic_crystal spirited_crystal "
       "uraninite draconium",
}
CHANCE = {"elemental": 0.5, 1: 0.4, 2: 0.3, 3: 0.2, 4: 0.15, 5: 0.1}
RANK = {"elemental": 0, 1: 1, 2: 2, 3: 3, 4: 4, 5: 5}
VANILLA = {"wheat", "potato", "carrot", "beetroot", "sugar_cane", "pumpkin", "melon", "cactus", "nether_wart"}

# child: (parent1, parent2). Bare names are MA crops unless in VANILLA.
# Inferium seeds stay craftable; every other MA resource seed only comes from this tree.
TREE = {
    # Elemental: inferium crossed with a vanilla crop from the sieve
    "air": ("inferium", "wheat"),
    "earth": ("inferium", "potato"),
    "water": ("inferium", "sugar_cane"),
    "fire": ("inferium", "beetroot"),
    # Tier 1
    "stone": ("earth", "fire"),
    "dirt": ("earth", "water"),
    "wood": ("earth", "air"),
    "ice": ("water", "air"),
    "deepslate": ("stone", "earth"),
    # Tier 2
    "nature": ("wood", "dirt"),
    "dye": ("nature", "water"),
    "coal": ("wood", "fire"),
    "nether": ("stone", "fire"),
    "coral": ("nature", "ice"),
    "honey": ("nature", "air"),
    "amethyst": ("stone", "water"),
    "pig": ("nature", "carrot"),
    "chicken": ("nature", "wheat"),
    "cow": ("nature", "potato"),
    "sheep": ("nature", "beetroot"),
    "squid": ("water", "ice"),
    "fish": ("coral", "water"),
    "slime": ("nature", "earth"),
    "turtle": ("fish", "earth"),
    "rubber": ("wood", "nature"),
    "silicon": ("stone", "air"),
    "sulfur": ("nether", "fire"),
    "saltpeter": ("stone", "dirt"),
    "apatite": ("stone", "nature"),
    "mystical_flower": ("nature", "honey"),
    "basalt": ("nether", "stone"),
    "aluminum": ("stone", "ice"),
    # Tier 3
    "iron": ("stone", "coal"),
    "copper": ("earth", "coal"),
    "nether_quartz": ("nether", "amethyst"),
    "glowstone": ("nether", "honey"),
    "redstone": ("nether", "earth"),
    "obsidian": ("deepslate", "nether"),
    "prismarine": ("coral", "squid"),
    "zombie": ("pig", "nether"),
    "skeleton": ("cow", "nether"),
    "creeper": ("nature", "sulfur"),
    "spider": ("slime", "nature"),
    "rabbit": ("pig", "chicken"),
    "tin": ("copper", "silicon"),
    "bronze": ("copper", "tin"),
    "zinc": ("copper", "dirt"),
    "brass": ("copper", "zinc"),
    "silver": ("iron", "ice"),
    "lead": ("iron", "earth"),
    "manasteel": ("iron", "mystical_flower"),
    "sky_stone": ("silicon", "air"),
    "certus_quartz": ("nether_quartz", "silicon"),
    "blizz": ("ice", "nether"),
    "blitz": ("air", "nether"),
    "basalz": ("basalt", "earth"),
    # Tier 4
    "gold": ("iron", "glowstone"),
    "lapis_lazuli": ("iron", "dye"),
    "end": ("obsidian", "nether_quartz"),
    "experience": ("zombie", "skeleton"),
    "blaze": ("fire", "glowstone"),
    "ghast": ("skeleton", "nether"),
    "enderman": ("end", "zombie"),
    "steel": ("iron", "coal"),
    "nickel": ("iron", "silver"),
    "constantan": ("copper", "nickel"),
    "electrum": ("gold", "silver"),
    "invar": ("iron", "nickel"),
    "uranium": ("lead", "redstone"),
    "signalum": ("silver", "redstone"),
    "lumium": ("tin", "glowstone"),
    "osmium": ("iron", "tin"),
    "fluorite": ("certus_quartz", "water"),
    "fluix": ("certus_quartz", "redstone"),
    "energized_steel": ("iron", "gold"),
    "blazing_crystal": ("blaze", "nether_quartz"),
    "refined_glowstone": ("glowstone", "osmium"),
    "refined_obsidian": ("obsidian", "osmium"),
    "elementium": ("manasteel", "end"),
    # Tier 5
    "diamond": ("gold", "obsidian"),
    "emerald": ("diamond", "lapis_lazuli"),
    "netherite": ("diamond", "blaze"),
    "wither_skeleton": ("skeleton", "blaze"),
    "enderium": ("end", "lead"),
    "terrasteel": ("elementium", "diamond"),
    "niotic_crystal": ("diamond", "blazing_crystal"),
    "spirited_crystal": ("emerald", "niotic_crystal"),
    "uraninite": ("uranium", "niotic_crystal"),
    "draconium": ("end", "diamond"),
}

tier_of = {n: t for t, names in TIER.items() for n in names.split()}

def ident(n):
    return f"minecraft:{n}" if n in VANILLA else f"mysticalagriculture:{n}"

def check():
    pairs = {}
    for child, parents in TREE.items():
        assert child in tier_of, f"{child}: no tier"
        for p in parents:
            assert p in VANILLA or p in TREE or p == "inferium", f"{child}: parent {p} is not obtainable"
        key = frozenset(parents)
        assert key not in pairs, f"{child} and {pairs.get(key)} share parents {sorted(parents)}"
        pairs[key] = child
        best = max(RANK[tier_of[p]] if p in tier_of else 0 for p in parents)
        assert best >= RANK[tier_of[child]] - 1, f"{child}: parents too low tier to make it"
    # every parent must be reachable from the roots (no cycles that start from nothing)
    have = set(VANILLA) | {"inferium"}
    changed = True
    while changed:
        changed = False
        for c, (a, b) in TREE.items():
            if c not in have and a in have and b in have:
                have.add(c); changed = True
    missing = set(TREE) - have
    assert not missing, f"unreachable: {sorted(missing)}"

def main():
    check()
    root = pathlib.Path(__file__).resolve().parent.parent
    out = root / "packs/tech/kubejs/data/alekseyspack/agricraft/mutations"
    if out.exists():
        shutil.rmtree(out)
    out.mkdir(parents=True)
    for child, (a, b) in TREE.items():
        data = {"child": ident(child), "parent1": ident(a), "parent2": ident(b),
                "chance": CHANCE[tier_of[child]]}
        (out / f"{child}.json").write_text(json.dumps(data, indent=2) + "\n")
    lines = ["# Mystical Agriculture crop tree", "",
             "Generated by scripts/gen-ma-mutations.py. Cross the two parents on AgriCraft crop sticks.",
             "Inferium seeds are crafted as normal; every other MA resource seed comes from this tree.", "",
             "| Tier | Crop | Parent 1 | Parent 2 | Chance |", "|---|---|---|---|---|"]
    for child, (a, b) in TREE.items():
        t = tier_of[child]
        lines.append(f"| {t} | {child} | {a} | {b} | {int(CHANCE[t]*100)}% |")
    (root / "docs/ma-crop-tree.md").write_text("\n".join(lines) + "\n")
    print(f"wrote {len(TREE)} mutations to {out.relative_to(root)} and docs/ma-crop-tree.md")

if __name__ == "__main__":
    main()
