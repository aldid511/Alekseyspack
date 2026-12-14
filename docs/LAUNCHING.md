# Launching the packs

Use **[Prism Launcher](https://prismlauncher.org/)** (free, open source, Windows/macOS/Linux, works with a normal
Microsoft account). The CurseForge app and the Modrinth App can also import the exports below, but Prism is the
easiest for both routes.

Both packs need **Minecraft 1.21.1 + NeoForge** (version pinned in each `pack.toml`) and **Java 21**
(Prism downloads it for you). Give each instance 6–8 GB of RAM: *Edit → Settings → Java*.

## Route A: auto-update from GitHub (best while we're building the packs)

Every time you press Play, the instance pulls the latest mods/configs/scripts from the `main` branch.

1. In Prism: **Add Instance → Vanilla → 1.21.1**, then under *Mod loader* pick **NeoForge** (same version as in `pack.toml`).
   Name it e.g. `Alekseyspack Tech`.
2. Download [`packwiz-installer-bootstrap.jar`](https://github.com/packwiz/packwiz-installer-bootstrap/releases/latest)
   and put it in the instance's **`.minecraft`** folder (*right-click instance → Folder*, then open `.minecraft`, or `minecraft` on some setups).
3. *Edit instance → Settings → Custom commands*, tick the box, and set **Pre-launch command** to

   Tech pack:
   ```
   "$INST_JAVA" -jar packwiz-installer-bootstrap.jar https://raw.githubusercontent.com/aldid511/Alekseyspack/main/packs/tech/pack.toml
   ```
   Horde pack:
   ```
   "$INST_JAVA" -jar packwiz-installer-bootstrap.jar https://raw.githubusercontent.com/aldid511/Alekseyspack/main/packs/horde/pack.toml
   ```
4. Press Play. A small window downloads the mods, then the game starts.

If a CurseForge mod's author blocks third-party downloads, the installer shows a link: download that jar in your
browser, drop it where it says, and launch again. Only happens once per mod version.

To test a branch instead of `main`, swap `main` in the URL for the branch name.

## Route B: import a built pack file (best for sharing / a frozen version)

1. Get a build: **Actions → Build packs → latest run → Artifacts → `modpacks`**, or a **Release** once we tag one.
2. In Prism: **Add Instance → Import** and pick `alekseyspack-tech-<ver>.mrpack` (or the `-curseforge.zip` if there's
   no `.mrpack`). Prism sets up Minecraft, NeoForge and the mods.

This copy doesn't change until you import a newer file.

## Multiplayer server

On a server with Java 21:

1. Install the NeoForge server (installer from neoforged.net, `--installServer`), same NeoForge version as `pack.toml`.
2. Put `packwiz-installer-bootstrap.jar` next to it and run, before each server start:
   ```
   java -jar packwiz-installer-bootstrap.jar -g -s server https://raw.githubusercontent.com/aldid511/Alekseyspack/main/packs/horde/pack.toml
   ```
   `-s server` skips client-only mods (minimaps, Sodium, etc.).
3. Start the server as usual. Players join with a Route A or Route B client on the same pack version.
