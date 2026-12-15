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

OUT = ROOT / "packs/tech/config/ftbquests/quests"
# Items registered at runtime (no lang key to check against).
DYNAMIC_PREFIXES = ("minecraft:", "mysticalagriculture:")


def qid(*parts):
    return hashlib.sha1("/".join(parts).encode()).hexdigest()[:16].upper()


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

    if OUT.exists():
        shutil.rmtree(OUT)
    (OUT / "chapters").mkdir(parents=True)
    (OUT / "lang/en_us/chapters").mkdir(parents=True)

    chapter_lang = {}
    for order, (filename, title, icon, quests) in enumerate(book.CHAPTERS):
        cid = qid("chapter", filename)
        chapter_lang[f"chapter.{cid}.title"] = title
        pos = layout(quests)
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
                elif t["type"] == "kill":
                    task["entity"] = t["entity"]
                    task["value"] = Long(t["count"])
                elif t["type"] == "dimension":
                    task["dimension"] = t["dimension"]
                tasks.append(task)
            rewards = []
            for n, r in enumerate(q.rewards):
                rew = {"id": qid(filename, q.key, "reward", str(n)), "type": r["type"]}
                if r["type"] == "item":
                    rew["item"] = item_stack(check_id(r["id"]))
                    if r["count"] > 1:
                        rew["count"] = r["count"]
                elif r["type"] == "xp_levels":
                    rew["xp_levels"] = r["levels"]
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
        (OUT / f"chapters/{filename}.snbt").write_text(dump(chapter) + "\n")
        (OUT / f"lang/en_us/chapters/{filename}.snbt").write_text(dump(lang) + "\n")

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
    (OUT / "lang/en_us/chapter.snbt").write_text(dump(chapter_lang) + "\n")
    (OUT / "lang/en_us/file.snbt").write_text(dump({"file.0000000000000001.title": "Alekseyspack: Skyblock"}) + "\n")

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
