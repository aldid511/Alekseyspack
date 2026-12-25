# Command Menu

A searchable, tabbed menu of commands for any NeoForge 1.21.1 pack. Client only, MIT. Nothing in it is about one pack.

Open it with **F6**, `/menu`, or the button on the title screen.

```
/menu
```

`/menu <codeword>` runs one entry; extra words fill its blanks (`/menu week 3`).

## Using it with your own mod

Put a `commandmenu.json` at the root of the mod's jar (`src/main/resources/commandmenu.json`). The mod then gets its own tab in **every pack**, named after the mod.

```json
{"roots": ["mycommand"], "entries": [{"code": "heal", "name": "Heal", "desc": "Full health.", "run": "mycommand heal"}]}
```

`roots` are the mod's command names. Every form of them that no entry describes is listed automatically (read from the game, so only in a world), with its usage and a field for each value.

## Using it in a pack

Add the jar, then put `.json` files in `config/commandmenu/`. A file is its own tab, or with `"mod": "modid"` a section of that mod's tab. Files are read every time the menu opens.

```json
{"tab": "Admin", "order": 60, "entries": [
  {"code": "time", "name": "Time of day", "desc": "Set the clock.", "run": "time set {time=day|noon|18000}"},
  {"code": "pt-fort", "name": "Fort test", "desc": "A fresh flat world with the fort.",
   "world": "flat", "gamemode": "creative", "check": "Turrets fire.",
   "run": ["gamerule doMobSpawning false", "wait 40", "function mypack:fort"]}
]}
```

| key | meaning |
|---|---|
| `code` | the codeword: unique, `a-z 0-9 - _` |
| `name`, `desc` | what it is called and what it does |
| `run` | one command or a list; `wait 40` pauses 40 ticks (2 s) |
| `{name=default}` | a blank to fill in; `{name=a\|b\|c}` is a choice |
| `check` | what to look for (shown with the details) |
| `world` | `flat` or `normal`: offers "New world + run" with cheats on |
| `gamemode` | game mode of that new world (default `creative`) |
| `confirm` | `true` asks before running |

A command that does not exist in the current world (mod missing, no permission) is greyed out.
