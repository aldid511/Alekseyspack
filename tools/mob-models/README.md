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

## Blighted zombies (walker, runner, brute)

Same models as the sketches, exported in rig mode (`setRig(true)`, always on in export.html): named bones,
arms and legs split at elbow/knee (`fore_*`, `shin_*`), a `jaw` bone (not on the hooded runner) and a neutral
rest pose (`rigArmRot` / `rigLegRot` in mobs.js). Sketch renders stay as before; add `&rig=1` to see the rig.

```
for m in blighted_walker blighted_runner blighted_brute; do node export.js $m exp; done
python3 gen_blighted.py exp
```

Animations: idle, walk (runner also run), two attacks each, alert, and one sleep pose per den `SleepPose`.
Attack hit frames must match `BlightedKind.java`. `vsheet.js` renders many verify.html frames in one browser.

## Regular zombies (walker, runner, brute, screamer)

`regular.js` holds the plain, non-blighted zombies, from Aleksey's approved drawings; `export.html` loads it. No glow, and the same bones
as the blighted ones, plus `skirt_f` and `skirt_b` on the screamer. Faces are 10x10 pixel maps at the top of the file, finer than the body
(`opts.tex` in `box`), and the lower two rows are the jaw. `gen_blighted.py` writes their animations too and moves the skirt with the legs.
Compare with a drawing in plain daylight: `verify.html?mob=regular_walker&light=neutral`.

```
for m in walker runner brute screamer; do node export.js regular_$m exp; done
python3 gen_blighted.py exp
```
