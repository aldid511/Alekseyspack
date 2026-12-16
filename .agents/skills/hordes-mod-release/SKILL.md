---
name: hordes-mod-release
description: >-
  Use this skill when modifying, compiling, testing, or releasing the custom
  NeoForge Java 21 mod Aleksey's Hordes in custom-mods/alekseyshordes/.
---

# Aleksey's Hordes Mod Development & Release

`custom-mods/alekseyshordes/` (`dev.aleksey.hordes`) powers the Horde pack's Swarm group AI, shared wall-breach A*, skyscraper den sleepers, Gravewarden GeckoLib boss, Tarkov/Triage medical bridge, defense blocks/HUD, and T1–T5 combat kits.

## Key Subsystem Seams

- **`Swarm` ↔ `Sleepers` handoff:**
  - `Sleepers.isInactive(entity)` returns `true` for `ASLEEP`, `WAKING`, `DORMANT`, `ROAMING`, and `SHUFFLING` den mobs so `Swarm` skips them.
  - When a roamer spots a player (`Sleepers.spot`) or is promoted by Gravewarden's `den_alert` scream, `Sleepers` switches it to `HUNTING` and calls `((SwarmMob) m).ah$setSeen(now, playerPos)`.
  - When `Swarm.loseTrack` fires after 20 s (`LOSE_TRACK = 400` ticks) unseen, it calls `Sleepers.lostTrack(mob)` so den sleepers return to corner-lurking (`ROAMING`) on their current floor.
- **Triage reflection (`med/TriageBridge.java`):** Talks to `com.claudemods.triage` strictly via reflection so `alekseyshordes` compiles cleanly without Triage on the Gradle compile classpath.

## Build & Release Steps

1. **Always compile locally** before committing or opening a PR:
   ```bash
   (cd custom-mods/alekseyshordes && ./gradlew build --stacktrace)
   ```
2. **Conflict-free versioning rule:**
   - Parallel `/swarm` workers must **not** edit `custom-mods/alekseyshordes/gradle.properties` (`mod_version`) or run `packwiz refresh`.
   - Bump `mod_version` once during final integration / `@verifier` sign-off. When merged to `main`, `.github/workflows/custom-mods.yml` publishes `alekseyshordes-v<mod_version>` as a GitHub Release and updates `mods/aleksey-s-hordes.pw.toml` + `index.toml`.
