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
       "rubber silicon sulfur aluminum saltpeter apatite mystical_flower basalt armadillo",
    3: "iron copper nether_quartz glowstone redstone obsidian prismarine zombie skeleton creeper spider "
       "rabbit sculk phantom tin bronze zinc brass silver lead manasteel sky_stone certus_quartz blizz blitz basalz",
    4: "gold lapis_lazuli end experience blaze ghast enderman steel nickel constantan electrum invar "
       "uranium signalum lumium osmium fluorite fluix energized_steel blazing_crystal refined_glowstone "
       "refined_obsidian elementium breeze soulium",
    5: "diamond emerald netherite wither_skeleton enderium terrasteel niotic_crystal spirited_crystal "
       "uraninite draconium",
}
CHANCE = {"elemental": 0.5, 1: 0.4, 2: 0.3, 3: 0.2, 4: 0.15, 5: 0.1}
RANK = {"elemental": 0, 1: 1, 2: 2, 3: 3, 4: 4, 5: 5}
# Every crop Mystical Agriculture 1.21 registers (ModCrops). Seeds and essences of crops that
# are not in TREE (and not inferium) can't be obtained here, so they are hidden from EMI.
ALL_CROPS = """air aluminum amethyst amethyst_bronze apatite aquamarine armadillo basalt basalz blaze
blazing_crystal blitz blizz brass breeze bronze certus_quartz chicken coal cobalt compressed_iron
conductive_alloy constantan copper copper_alloy coral cow creeper cyanite dark_steel deepslate diamond
dirt draconium dye earth electrum elementium emerald end end_steel enderium enderman energetic_alloy
energized_steel experience fiery_ingot fire fish fluix fluorite flux_infused_gem flux_infused_ingot
ghast glowstone gold grains_of_infinity graphite hepatizon honey hop_graphite ice inferium invar
iridium iron ironwood knightmetal lapis_lazuli lead limestone lumium manasteel manyullyn marble menril
mystical_flower nature nether nether_quartz netherite nickel niotic_crystal obsidian osmium peridot
phantom pig pig_iron platinum prismarine pulsating_alloy quartz_enriched_iron queens_slime rabbit
redstone redstone_alloy refined_glowstone refined_obsidian rock_crystal rose_gold rubber ruby
saltpeter sapphire sculk sheep signalum silicon silver skeleton sky_stone slime slimesteel soularium
soulium spider spirited_crystal squid starmetal steel steeleaf stone sulfur terrasteel tin turtle
uraninite uranium vibrant_alloy water wither_skeleton wood yellorium zinc zombie""".split()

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
    "mystical_flower": ("nature", "honey"),
    "basalt": ("nether", "stone"),
    "aluminum": ("stone", "ice"),
    "armadillo": ("turtle", "earth"),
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
    "sculk": ("deepslate", "squid"),
    "phantom": ("skeleton", "air"),
    "tin": ("copper", "silicon"),
    "bronze": ("copper", "tin"),
    "zinc": ("copper", "dirt"),
    "brass": ("copper", "zinc"),
    "silver": ("iron", "ice"),
    "lead": ("iron", "earth"),
    "sky_stone": ("silicon", "air"),
    "certus_quartz": ("nether_quartz", "silicon"),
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
    "uranium": ("lead", "redstone"),
    "osmium": ("iron", "tin"),
    "breeze": ("blaze", "air"),
    "soulium": ("zombie", "nether"),
    "fluorite": ("certus_quartz", "water"),
    "fluix": ("certus_quartz", "redstone"),
    "energized_steel": ("iron", "gold"),
    "blazing_crystal": ("blaze", "nether_quartz"),
    "refined_glowstone": ("glowstone", "osmium"),
    "refined_obsidian": ("obsidian", "osmium"),
    # Tier 5
    "diamond": ("gold", "obsidian"),
    "emerald": ("diamond", "lapis_lazuli"),
    "netherite": ("diamond", "blaze"),
    "wither_skeleton": ("skeleton", "blaze"),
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
    hidden = [c for c in ALL_CROPS if c not in TREE and c != "inferium"]
    ids = [f"mysticalagriculture:{c}_{kind}" for c in hidden for kind in ("seeds", "essence")]
    js = ["// GENERATED by scripts/gen-ma-mutations.py: do not edit by hand.",
          "// Hides Mystical Agriculture seeds/essences that have no breeding route in this pack.",
          "RecipeViewerEvents.removeEntries('item', function (event) {",
          "  var ids = " + json.dumps(ids, indent=4).replace("\n]", "\n  ]") + ";",
          "  for (var i = 0; i < ids.length; i++) {",
          "    event.remove(ids[i]);",
          "  }",
          "});", ""]
    cs = root / "packs/tech/kubejs/client_scripts"
    cs.mkdir(exist_ok=True)
    (cs / "hide_ma_crops.js").write_text("\n".join(js))
    (root / "docs/ma-crop-tree.md").write_text("\n".join(lines) + "\n")
    print(f"wrote {len(TREE)} mutations to {out.relative_to(root)} and docs/ma-crop-tree.md")

if __name__ == "__main__":
    main()
