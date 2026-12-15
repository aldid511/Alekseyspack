#!/usr/bin/env python3
"""Builds the tech pack's Skyblock Builder island presets.

Writes structure files to packs/tech/config/skyblockbuilder/templates/islands/*.nbt and the
template list to packs/tech/config/skyblockbuilder/templates.json5. Run: python3 scripts/islands/gen_islands.py
Coordinates: x east, y up, z south. Spawns are where the player's feet go.
"""
import gzip, io, json, pathlib, struct

ROOT = pathlib.Path(__file__).resolve().parents[2]
OUT = ROOT / "packs/tech/config/skyblockbuilder"
DATA_VERSION = 3955  # Minecraft 1.21.1

# ---------------------------------------------------------------- tiny NBT writer
TAG_END, TAG_BYTE, TAG_INT, TAG_STRING, TAG_LIST, TAG_COMPOUND = 0, 1, 3, 8, 9, 10


class Int(int):
    pass


class Byte(int):
    pass


def _name(buf, name):
    b = name.encode()
    buf.write(struct.pack(">H", len(b)) + b)


def _tag_type(v):
    if isinstance(v, dict):
        return TAG_COMPOUND
    if isinstance(v, list):
        return TAG_LIST
    if isinstance(v, str):
        return TAG_STRING
    if isinstance(v, Byte):
        return TAG_BYTE
    if isinstance(v, int):
        return TAG_INT
    raise TypeError(v)


def _payload(buf, v):
    t = _tag_type(v)
    if t == TAG_COMPOUND:
        for k, x in v.items():
            buf.write(bytes([_tag_type(x)]))
            _name(buf, k)
            _payload(buf, x)
        buf.write(bytes([TAG_END]))
    elif t == TAG_LIST:
        et = _tag_type(v[0]) if v else TAG_END
        buf.write(bytes([et]) + struct.pack(">i", len(v)))
        for x in v:
            _payload(buf, x)
    elif t == TAG_STRING:
        _name(buf, v)
    elif t == TAG_BYTE:
        buf.write(struct.pack(">b", v))
    elif t == TAG_INT:
        buf.write(struct.pack(">i", v))


def write_nbt(path, root):
    buf = io.BytesIO()
    buf.write(bytes([TAG_COMPOUND]))
    _name(buf, "")
    _payload(buf, root)
    path.write_bytes(gzip.compress(buf.getvalue(), mtime=0))


# ---------------------------------------------------------------- island building
class Island:
    def __init__(self):
        self.blocks = {}
        self.nbt = {}

    def chest(self, x, y, z, items, facing="north"):
        """A chest with items: list of (item id, count)."""
        self.set(x, y, z, "minecraft:chest", facing=facing, type="single", waterlogged=False)
        self.nbt[(x, y, z)] = {"id": "minecraft:chest", "Items": [
            {"Slot": Byte(n), "id": id, "count": Int(c)} for n, (id, c) in enumerate(items)]}

    def set(self, x, y, z, block, **props):
        self.blocks[(x, y, z)] = (block, tuple(sorted((k, str(v).lower()) for k, v in props.items())))

    def fill(self, x0, y0, z0, x1, y1, z1, block, **props):
        for x in range(min(x0, x1), max(x0, x1) + 1):
            for y in range(min(y0, y1), max(y0, y1) + 1):
                for z in range(min(z0, z1), max(z0, z1) + 1):
                    self.set(x, y, z, block, **props)

    def oak(self, x, y, z, height=5, log="minecraft:oak_log", leaves="minecraft:oak_leaves"):
        """A hand-shaped oak: trunk from y, two wide leaf layers, two narrow ones on top."""
        top = y + height - 1
        for dy, r in ((-2, 2), (-1, 2), (0, 1), (1, 1)):
            ly = top + dy
            for dx in range(-r, r + 1):
                for dz in range(-r, r + 1):
                    corner = abs(dx) == r and abs(dz) == r
                    # trim corners on the wide layers and all corners on the very top
                    if corner and (r == 2 and (dx + dz + ly) % 2 == 0 or dy == 1):
                        continue
                    if (x + dx, ly, z + dz) not in self.blocks:
                        self.set(x + dx, ly, z + dz, leaves, persistent=False, distance=1)
        for ty in range(y, top + 1):
            self.set(x, ty, z, log, axis="y")

    def structure(self):
        xs = [p[0] for p in self.blocks]; ys = [p[1] for p in self.blocks]; zs = [p[2] for p in self.blocks]
        mn = (min(xs), min(ys), min(zs))
        size = [max(xs) - mn[0] + 1, max(ys) - mn[1] + 1, max(zs) - mn[2] + 1]
        palette, index, blocks = [], {}, []
        for (x, y, z), state in sorted(self.blocks.items(), key=lambda kv: (kv[0][1], kv[0][2], kv[0][0])):
            if state not in index:
                index[state] = len(palette)
                entry = {"Name": state[0]}
                if state[1]:
                    entry["Properties"] = dict(state[1])
                palette.append(entry)
            b = {"pos": [Int(x - mn[0]), Int(y - mn[1]), Int(z - mn[2])], "state": Int(index[state])}
            if (x, y, z) in self.nbt:
                b["nbt"] = self.nbt[(x, y, z)]
            blocks.append(b)
        return mn, {"DataVersion": Int(DATA_VERSION), "size": [Int(s) for s in size], "palette": palette,
                    "blocks": blocks, "entities": []}


ISLANDS = []


def island(name, file, desc, spawn, facing="south"):
    def deco(fn):
        isl = Island()
        fn(isl)
        ISLANDS.append((name, file, desc, isl, spawn, facing))
        return fn
    return deco


# 1. The classic: a tree on a patch of grass. Comfortable, the default.
@island("Classic", "classic.nbt", "A tree on a patch of grass. The usual start.", spawn=(0, 1, 2))
def classic(i):
    i.fill(-2, -2, -2, 2, -1, 2, "minecraft:dirt")
    i.fill(-2, 0, -2, 2, 0, 2, "minecraft:grass_block", snowy=False)
    for x, z in ((-2, -2), (2, -2), (-2, 2), (2, 2)):  # round the corners off
        for y in (-2, -1, 0):
            i.blocks.pop((x, y, z), None)
    i.fill(-1, -3, -1, 1, -3, 1, "minecraft:dirt")
    i.oak(0, 1, 0)


# 2. One block of dirt under a full tree. You spawn on a leaf ledge. Inspired by the old one-tree starts.
@island("Lone Tree", "lone_tree.nbt", "One dirt block and a tree. Don't fall.", spawn=(0, 7, 0))
def lone_tree(i):
    i.set(0, 0, 0, "minecraft:grass_block", snowy=False)
    i.oak(0, 1, 0, height=5)


# 3. Hard mode: a sapling and somewhere to stand. That's it.
@island("Sapling", "sapling.nbt", "Hard mode. Two blocks of dirt and a sapling. Good luck.", spawn=(1, 1, 0), facing="west")
def sapling(i):
    i.set(0, 0, 0, "minecraft:dirt")
    i.set(1, 0, 0, "minecraft:dirt")
    i.set(0, 1, 0, "minecraft:oak_sapling", stage=0)


# 4. Easy mode: bigger island with a little pond and some sand.
@island("Pond", "pond.nbt", "Easy mode. A bigger island with a pond and some sand.", spawn=(2, 1, 2))
def pond(i):
    for x in range(-3, 4):
        for z in range(-3, 4):
            if abs(x) == 3 and abs(z) == 3:
                continue
            depth = 3 if max(abs(x), abs(z)) <= 1 else 2
            i.fill(x, -depth, z, x, -1, z, "minecraft:dirt")
            i.set(x, 0, z, "minecraft:grass_block", snowy=False)
    # 2x2 pond, which is an infinite water source
    for x, z in ((1, -2), (2, -2), (1, -1), (2, -1)):
        i.set(x, 0, z, "minecraft:water", level=0)
        i.set(x, -1, z, "minecraft:sand")
    for x, z in ((0, -2), (3, -1), (3, -2), (0, -1)):
        i.set(x, 0, z, "minecraft:sand")
    i.oak(-1, 1, 1)


# 5. Old school: the L-shaped island from the original skyblock maps and the FTB skyblock packs that
#    followed (Infinity Evolved Skyblock and friends). Our own build of the idea: a chest with lava and ice.
@island("Old School", "old_school.nbt", "The L-shaped classic. A chest with lava and ice to get you going.",
        spawn=(4, 1, 1), facing="west")
def old_school(i):
    # L shape: a 6x3 arm going east and a 3x3 arm going south, three blocks deep, grass on top
    cells = [(x, z) for x in range(0, 6) for z in range(0, 3)] + [(x, z) for x in range(0, 3) for z in range(3, 6)]
    for x, z in cells:
        i.fill(x, -2, z, x, -1, z, "minecraft:dirt")
        i.set(x, 0, z, "minecraft:grass_block", snowy=False)
    i.oak(1, 1, 4)
    i.chest(5, 1, 0, [("minecraft:lava_bucket", 1), ("minecraft:ice", 2), ("minecraft:bone_meal", 4)], facing="west")


def main():
    islands_dir = OUT / "templates/islands"
    islands_dir.mkdir(parents=True, exist_ok=True)
    templates, spawns = [], {}
    for name, file, desc, isl, (sx, sy, sz), facing in ISLANDS:
        mn, nbt = isl.structure()
        write_nbt(islands_dir / file, nbt)
        key = file.removesuffix(".nbt")
        spawns[key] = {facing: [[sx - mn[0], sy - mn[1], sz - mn[2]]]}
        templates.append({"name": name, "desc": desc, "file": file, "spawns": key, "offset": [0, 0, 0],
                          "surroundingBlocks": "default", "spreads": "default"})
    config = {
        "mainSpawnIsland": None,
        "templateList": templates,
        "spawnPointReferences": spawns,
        "surroundingBlockReferences": {"default": {"blocks": [], "margin": 0}},
        "spreadReferences": {"default": []},
        "netherSpreads": [],
        "defaultOffset": 0,
    }
    (OUT / "templates.json5").write_text(
        "// Generated by scripts/islands/gen_islands.py. Edit that script, not this file.\n"
        + json.dumps(config, indent=2) + "\n")
    print(f"wrote {len(ISLANDS)} islands")


if __name__ == "__main__":
    main()
