#!/usr/bin/env python3
"""Generates the FTB Quests book for the tech pack from scripts/quests/book.py.

Usage: python3 scripts/gen-quests.py [--ids path/to/index.json]
Writes packs/tech/config/ftbquests/quests/ (old files there are replaced).

Quest ids are derived from chapter + quest key, so they stay stable when you edit text or move quests.
Never rename a quest key after players have started, or their progress on it is lost.
--ids takes a JSON map of known item ids ("ns:path": name) and fails on unknown ones.
"""
import hashlib, json, pathlib, shutil, sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "scripts" / "quests"))
import book  # noqa: E402
import layout as hand_layout  # noqa: E402
import pixelart  # noqa: E402

OUT = ROOT / "packs/tech/config/ftbquests/quests"
ART = ROOT / "packs/tech/kubejs/assets/alekseyspack/textures/quests"
ART_NS = "alekseyspack:textures/quests"
# Items registered at runtime (no lang key to check against).
DYNAMIC_PREFIXES = ("minecraft:", "mysticalagriculture:")


def qid(*parts):
    # FTB Quests parses ids with Long.parseLong(hex, 16), which rejects anything
    # above 7FFFFFFFFFFFFFFF and then silently gives the object a random id (so its
    # lang entries never match). Keep the top bit clear.
    n = int(hashlib.sha1("/".join(parts).encode()).hexdigest()[:16], 16) & 0x7FFFFFFFFFFFFFFF
    return f"{n:016X}"


def s(text):
    return '"' + text.replace("\\", "\\\\").replace('"', '\\"') + '"'


def dump(value, indent=0):
    """Minimal SNBT writer for dicts, lists, strings, ints, floats and bools."""
    pad = "\t" * indent
    if isinstance(value, dict):
        if not value:
            return "{ }"
        lines = ["{"]
        for k in sorted(value):
            lines.append(f"{pad}\t{k}: {dump(value[k], indent + 1)}")
        lines.append(pad + "}")
        return "\n".join(lines)
    if isinstance(value, list):
        if not value:
            return "[ ]"
        lines = ["["]
        for v in value:
            lines.append(f"{pad}\t{dump(v, indent + 1)}")
        lines.append(pad + "]")
        return "\n".join(lines)
    if isinstance(value, bool):
        return "true" if value else "false"
    if isinstance(value, Long):
        return f"{int(value)}L"
    if isinstance(value, int):
        return str(value)
    if isinstance(value, float):
        return f"{value}d"
    return s(str(value))


class Long(int):
    pass


def item_stack(id):
    return {"count": 1, "id": id}


def layout(quests):
    """Column = dependency depth inside the chapter, rows stacked and centred."""
    keys = {q.key for q in quests}
    depth = {}

    def d(q):
        if q.key not in depth:
            local = [p for p in q.deps if p in keys]
            depth[q.key] = 0 if not local else 1 + max(d(by_key[p]) for p in local)
        return depth[q.key]

    by_key = {q.key: q for q in quests}
    cols = {}
    for q in quests:
        cols.setdefault(d(q), []).append(q)
    pos = {}
    for col, qs in cols.items():
        n = len(qs)
        for i, q in enumerate(qs):
            pos[q.key] = (col * 2.0, (i - (n - 1) / 2) * 1.75)
    return pos


def chapter_art(filename, title, spec, pos):
    """Renders the banner and section labels for a chapter and returns FTB Quests image entries."""
    color = spec.get("color", "777777")
    name = title.split(". ", 1)[-1]
    images = []
    xs = [p[0] for p in pos.values()]
    ys = [p[1] for p in pos.values()]
    label_ys = [l[2] for l in spec.get("labels", [])]
    top = min(ys + label_ys)

    img = pixelart.banner(name, color, spec.get("subtitle", ""))
    img.save(ART / f"{filename}_banner.png")
    h = 2.4
    w = h * img.width / img.height
    images.append({"image": f"{ART_NS}/{filename}_banner.png", "x": (min(xs) + max(xs)) / 2, "y": round(top - 2.3, 2),
                   "width": round(w, 2), "height": h, "rotation": 0.0, "order": 1})
    for n, (text, x, y) in enumerate(spec.get("labels", [])):
        img = pixelart.label(text, color)
        img.save(ART / f"{filename}_label{n}.png")
        h = 0.75
        images.append({"image": f"{ART_NS}/{filename}_label{n}.png", "x": float(x), "y": float(y),
                       "width": round(h * img.width / img.height, 2), "height": h, "rotation": 0.0, "order": 1})
    return images


def build(known_ids):
    unknown = set()
    all_keys = {}
    for filename, _, _, quests in book.CHAPTERS:
        for q in quests:
            assert q.key not in all_keys, f"duplicate quest key {q.key}"
            all_keys[q.key] = filename

    def check_id(id):
        if known_ids is not None and not id.startswith(DYNAMIC_PREFIXES) and id not in known_ids:
            unknown.add(id)
        return id

    for d in (OUT, ART):
        if d.exists():
            shutil.rmtree(d)
    ART.mkdir(parents=True)
    (OUT / "chapters").mkdir(parents=True)
    (OUT / "lang").mkdir(parents=True)
    all_lang = {}

    chapter_lang = {}
    for order, (filename, title, icon, quests) in enumerate(book.CHAPTERS):
        cid = qid("chapter", filename)
        chapter_lang[f"chapter.{cid}.title"] = title
        pos = layout(quests)
        spec = hand_layout.CHAPTERS.get(filename, {})
        keys = {q.key for q in quests}
        for k in spec.get("pos", {}):
            assert k in keys, f"{filename}: layout names unknown quest {k}"
        missing = keys - set(spec.get("pos", {}))
        if spec and missing:
            print(f"warning: {filename}: no hand position for {sorted(missing)}, using auto layout for them")
        pos.update({k: (float(x), float(y)) for k, (x, y) in spec.get("pos", {}).items()})
        images = chapter_art(filename, title, spec, pos) if spec else []
        lang = {}
        out_quests = []
        for q in quests:
            id = qid(filename, q.key)
            deps = [qid(all_keys[p], p) for p in q.deps]
            tasks = []
            for n, t in enumerate(q.tasks):
                task = {"id": qid(filename, q.key, "task", str(n)), "type": t["type"]}
                if t["type"] == "item":
                    task["item"] = item_stack(check_id(t["id"]))
                    if t["count"] > 1:
                        task["count"] = Long(t["count"])
                    if t.get("consume"):
                        task["consume_items"] = True
                elif t["type"] == "kill":
                    task["entity"] = t["entity"]
                    task["value"] = Long(t["count"])
                elif t["type"] == "dimension":
                    task["dimension"] = t["dimension"]
                tasks.append(task)
            rewards = []
            auto = book.coin_reward(order, q)
            pxp = book.prestige_xp(order, q)
            extra = ([{"type": "coins", "amount": auto}] if auto else []) + (
                [{"type": "command", "command": "/prestige addxp %d" % pxp}] if pxp else [])
            for n, r in enumerate(q.rewards + extra):
                rew = {"id": qid(filename, q.key, "reward", str(n)), "type": r["type"]}
                if r["type"] == "item":
                    rew["item"] = item_stack(check_id(r["id"]))
                    if r["count"] > 1:
                        rew["count"] = r["count"]
                elif r["type"] == "xp_levels":
                    rew["xp_levels"] = r["levels"]
                elif r["type"] == "command":
                    rew["command"] = r["command"]
                    rew["permission_level"] = 2
                    rew["silent"] = True
                elif r["type"] == "coins":
                    rew["type"] = "questshop:coins"
                    rew["amount"] = r["amount"]
                elif r["type"] == "shop_unlock":
                    rew["type"] = "questshop:category"
                    rew["category"] = "alekseyspack:" + r["category"]
                rewards.append(rew)
            x, y = pos[q.key]
            quest = {"id": id, "tasks": tasks, "x": float(x), "y": float(y)}
            if deps:
                quest["dependencies"] = deps
            if rewards:
                quest["rewards"] = rewards
            if q.shape:
                quest["shape"] = q.shape
            if q.size:
                quest["size"] = float(q.size)
            if q.optional:
                quest["optional"] = True
            if q.any_dep:
                quest["dependency_requirement"] = "one_completed"
            if q.icon:
                quest["icon"] = {"id": check_id(q.icon)}
            out_quests.append(quest)
            lang[f"quest.{id}.title"] = q.title
            if q.subtitle:
                lang[f"quest.{id}.quest_subtitle"] = q.subtitle
            if q.desc:
                lang[f"quest.{id}.quest_desc"] = q.desc.split("\n")
        chapter = {
            "default_hide_dependency_lines": False,
            "default_quest_shape": "",
            "filename": filename,
            "group": "",
            "icon": {"id": check_id(icon)},
            "id": cid,
            "order_index": order,
            "quest_links": [],
            "quests": out_quests,
        }
        if images:
            chapter["images"] = images
        (OUT / f"chapters/{filename}.snbt").write_text(dump(chapter) + "\n")
        all_lang.update(lang)

    data = {
        "default_autoclaim_rewards": "disabled",
        "default_consume_items": False,
        "default_quest_shape": "circle",
        "detection_delay": 20,
        "icon": {"id": "exdeorum:crook"},
        "lock_message": "",
        "progression_mode": "linear",
        "show_lock_icons": True,
        "version": 13,
    }
    (OUT / "data.snbt").write_text(dump(data) + "\n")
    (OUT / "chapter_groups.snbt").write_text(dump({"chapter_groups": []}) + "\n")
    # FTB Quests 2101.1.x reads one file per language: lang/<locale>.snbt (not a lang/<locale>/ folder).
    all_lang.update(chapter_lang)
    all_lang["file.0000000000000001.title"] = "Alekseyspack: Skyblock"
    (OUT / "lang/en_us.snbt").write_text(dump(all_lang) + "\n")

    if unknown:
        print("Unknown item ids:\n  " + "\n  ".join(sorted(unknown)))
        sys.exit(1)
    n = sum(len(c[3]) for c in book.CHAPTERS)
    print(f"wrote {len(book.CHAPTERS)} chapters, {n} quests to {OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    ids = None
    if "--ids" in sys.argv:
        ids = set(json.load(open(sys.argv[sys.argv.index("--ids") + 1])))
    build(ids)
