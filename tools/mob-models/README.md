# Mob models (sketch + GeckoLib export)

Blocky mob models are written as code in `mobs.js` (cuboids, 1 unit = 1 Minecraft pixel,
procedural pixel textures from `lib.js`). The same model is used for sketches and for the real mob.

Setup: `npm i three@0.170` here, then serve this folder: `python3 -m http.server 8765`.

- Sketch render: `node shot.js '[["mob=gravewarden&view=84&ty=36","out/g.png",760,760]]'`
- Export to GeckoLib: `mkdir -p exp && node export.js gravewarden exp`
  writes `exp/gravewarden.geo.json`, `gravewarden.png`, `gravewarden_glowmask.png`
  (glowing pixels, used by GeckoLib's AutoGlowingGeoLayer).
- Animations: `python3 gen_anims.py exp/gravewarden.animation.json`
- Check the export the way GeckoLib loads it (optionally with an animation frame):
  `node vshot.js "verify.html?mob=gravewarden&anim=slam&t=0.9" out/check.png`

Copy the four files into
`custom-mods/alekseyshordes/src/main/resources/assets/alekseyshordes/{geo,animations,textures}/entity/`.

Named groups (`root`, `torso`, `head`, `jaw`, `arm_r`, ...) become the animated bones.
Textures are random per run only through fixed seeds, so re-exporting gives the same texture
unless the model code changes.
