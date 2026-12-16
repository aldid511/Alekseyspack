# Launching Alekseyspack: Horde

Use **[Prism Launcher](https://prismlauncher.org/)** (free, open source, Windows/macOS/Linux). The CurseForge app and Modrinth App can also import the exports below, but Prism is the easiest for auto-updating.

Needs **Minecraft 1.21.1 + NeoForge** (version pinned in `pack.toml`) and **Java 21** (Prism downloads it for you). Give the instance 6–8 GB of RAM: *Edit → Settings → Java*.

## Route A: auto-update from GitHub (best while developing)

Every time you press Play, the instance pulls the latest mods/configs/scripts from the `main` branch.

1. In Prism: **Add Instance → Vanilla → 1.21.1**, then under *Mod loader* pick **NeoForge** (same version as in `pack.toml`). Name it e.g. `Horde pack`.
2. Download [`packwiz-installer-bootstrap.jar`](https://github.com/packwiz/packwiz-installer-bootstrap/releases/latest) and put it in the instance's **`.minecraft`** folder (*right-click instance → Folder*, then open `.minecraft` or `minecraft`).
3. *Edit instance → Settings → Custom commands*, tick the box, and set **Pre-launch command** to:
   ```text
   "$INST_JAVA" -Djava.net.preferIPv6Addresses=true -jar packwiz-installer-bootstrap.jar https://raw.githubusercontent.com/aldid511/Alekseyspack/main/pack.toml
   ```
   `-Djava.net.preferIPv6Addresses=true` makes the updater use IPv6 when the network has it (on the home PC GitHub serves files at ~1.6 MB/s+ over IPv6 vs ~15 KB/s over IPv4). Without IPv6 it falls back to IPv4 automatically.
4. Press Play. A small window downloads the mods, then the game starts.

To test a branch instead of `main`, swap `main` in the URL for the branch name.

## Route B: import a built pack file (best for sharing / a frozen version)

1. Get a build: **Actions → Build pack → latest run → Artifacts → `modpack`**, or a **Release** once tagged.
2. In Prism: **Add Instance → Import** and pick `alekseyspack-horde-<ver>.mrpack` (or `-curseforge.zip`).

## Multiplayer server

On a server with Java 21:

1. Install the NeoForge server (installer from neoforged.net, `--installServer`), same NeoForge version as `pack.toml`.
2. Put `packwiz-installer-bootstrap.jar` next to it and run, before each server start:
   ```text
   java -jar packwiz-installer-bootstrap.jar -g -s server https://raw.githubusercontent.com/aldid511/Alekseyspack/main/pack.toml
   ```
   `-s server` skips client-only mods (minimaps, Sodium, Entity Culling, etc.).
3. Start the server as usual.

## Test worlds

The pack ships two ready-made test worlds under `saves/`:

| World folder | World name | What's in it |
|---|---|---|
| `HordeTest` | `Horde Test` | Superflat plains. 2-high cobblestone ring with a gold block in the middle (Home Block spot) and a red pad 20 blocks south for spawning mobs. `/function test_world:setup` rebuilds the arena. |
| `GravewardenCity` | `Gravewarden City Assault` | Lost Cities dimension (`lostcities:lostcity`), creative, T5 kit, 24-floor construction skyscraper den (`/function test_world:den`, `/function test_world:assault`, `/function test_world:den_sleep`). |

* **Auto-join on Play:** *Edit instance → Settings → Game / Minecraft* → tick **Enable Auto-join** → **Singleplayer world** → `HordeTest` or `GravewardenCity`.
* **Reset to a fresh copy:** delete the world in Singleplayer; the next pack update puts a fresh copy back (`preserve = true` prevents overwriting a world you've played in).
