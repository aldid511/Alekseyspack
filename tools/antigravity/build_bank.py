#!/usr/bin/env python3
"""Writes the Antigravity art bank: one folder per step, each complete on its own, so each can be its own chat.

  python3 tools/antigravity/build_bank.py <folder>

Style, item lists and rules live here once. Re-running updates instructions and never touches raw/, out/ or a regular.js
that exists already. Pictures for reference/ are in refs/.
"""
import csv, json, os, shutil, sys

HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.join(HERE, "..", "..")
OUT = sys.argv[1]

# Where a new step starts, and why. An existing step stays where refresh.py or a person put it.
WAIT = os.path.join("INACTIVE", "waiting")
STATUS = {
    "01-style-test": ("ACTIVE", "Do this first"),
    "02-medicine-icons": (WAIT, "Waits for the style from step 1"),
    "03-clothing-icons": (WAIT, "Waits for the style, and your yes to the clothing part of the plan"),
    "04-clothing-fabrics": (WAIT, "Waits for your yes to the clothing part of the plan"),
    "05-melee-weapon-icons": (WAIT, "Waits for the style, and the second melee step"),
    "06-regular-zombie-concepts": ("ACTIVE", "Ready"),
    "07-regular-zombie-models": (WAIT, "Waits for the drawings from step 6"),
    "08-street-clues": ("ACTIVE", "Ready"),
    "09-boss-portraits": (WAIT, "Only if you want a new face for the boss"),
}


def home(step):
    for place in ("ACTIVE", WAIT, os.path.join("INACTIVE", "finished")):
        if os.path.isdir(os.path.join(OUT, place, step)): return os.path.join(OUT, place, step)
    return os.path.join(OUT, STATUS[step][0], step)

GAME = """The game: a zombie survival game built on Minecraft, set in a dead Atlanta. Regular infected are ordinary dead people.
The blighted are their daemon-like elite. The mood is The Walking Dead mixed with Tarkov and S.T.A.L.K.E.R.: worn, dirty, serious."""

STYLE = """- Gritty and realistic objects, simplified: big clear shapes that still read when shrunk to 32 pixels.
- Muted colors: greys, tans, olive, rust. One stronger color per item at most, to tell it apart.
- Worn, used, a little dirty. Nothing shiny, cute or cartoonish.
- Thick, very dark brown outline (#17120F). Light from the top left. Three or four tones per material, no soft gradients."""

LEGAL = """- No real brand names, logos, team names or known game characters. Never copy art from another game or mod.
- No readable text or letters in any picture, unless TASK.md asks for it."""

RULES = """# Rules for this folder

You work on one step of the art for a game. TASK.md says what to make. This folder is complete: don't look for files outside it, and don't change any.

{game}

## Style
{style}

## Always
{legal}
- Don't use subagents. Work through the sheets one after another.
- If image generation fails with a limit error (429), stop, say which sheets are done, and wait. Don't switch to drawing with code instead.
- Don't edit sheet.py, step.json or items.csv. If something in them looks wrong, say so.
- Look at every picture yourself before you call it done. Say honestly what still looks weak.
"""

SHEET = """# {title}

{why}

## What to make
{sheets} in `raw/`, named {names}. {each} one square picture with a {g} by {g} grid of equal cells. `items.csv` says which item goes in which cell (counted row by row from the top left) and how it looks.{extra_make}

## How
1. Read `items.csv` and look at every picture in `reference/`. If there is an `approved-style.png`, match it exactly. It beats every other reference.
2. Make one sheet at a time with your image tool. Build the prompt from this frame and add the items in order, with their position (row 1: ..., row 2: ...):

> {frame}

3. Copy the picture to `raw/` under its name. If your tool saves it somewhere else first, find it and copy it.
4. Run:

```
python sheet.py
```

   It needs Pillow. If that's missing, run `pip install pillow` first.
5. Open `out/preview.png`. Redo a sheet when an item is wrong, in the wrong cell, cut off or hard to recognize. At most 3 tries per sheet, then keep the best and say what's wrong.

## Done when
- `python sheet.py --check` says all {n} files are fine.
- Someone who has never seen the list could name most items from `out/preview.png`.{extra_done}

End with a short note: what's finished, what looks weak, and the path of `out/preview.png`.
"""

ICON_FRAME = ("A sheet of {k} separate game item icons in a strict {g} by {g} grid of equal square cells, one item per cell, each centered and filling about 75% of its cell, "
              "with empty space all around it so nothing touches or crosses into another cell. The whole background is one flat pure magenta (#FF00FF), with no grid lines, no frames, "
              "no shadows on the background, no text and no labels. No pink or purple in the items. Style: gritty, realistic but simplified post-apocalyptic survival game icons, "
              "thick dark brown outlines, light from the top left, muted worn colors, three or four flat tones per material, readable when very small. Same scale, angle and lighting for all items.")

MED = """bandage|Bandage|rolled off-white cloth bandage, loose end, faint stain
splint|Splint|two wooden sticks tied together with cloth strips
tourniquet|Tourniquet|black strap loop with a short windlass rod
antiseptic|Antiseptic|small brown glass bottle with a cloth stopper, amber liquid
painkillers|Painkillers|small open pill bottle, two white pills in front
antibiotics|Antibiotics|blister pack with green and white capsules
morphine|Morphine|single-use metal syrette with a needle and cap
saline|Saline|clear drip bag with a coiled tube
medkit|Medkit|worn olive pouch with a white cross, slightly open
surgical_kit|Surgical kit|open steel tray with scalpel, clamp and thread
herbal_salve|Herbal salve|small wooden bowl with thick green paste
herbal_antibiotics|Herbal antibiotics|corked jar with garlic cloves and yarrow in cloudy liquid
poppy_tea|Poppy tea|dented tin cup of dark red tea, one petal
sterile_gauze|Sterile gauze|square white gauze pad in a half-torn paper pack
wound_gel|Wound gel|squeezed metal tube, light green gel at the tip
plaster_cast|Plaster cast|thick white cast shaped for a forearm
hemostatic_dressing|Hemostatic dressing|vacuum-packed dressing, tan with a dark red stripe
antiviral_injector|Antiviral injector|chunky auto-injector, dark grey, glowing green window
bone_knit_serum|Bone knit serum|chunky auto-injector, dark grey, bone-white window
combat_stim|Combat stim|chunky auto-injector, dark grey, orange window
calming_injector|Calming injector|chunky auto-injector, dark grey, pale blue window
blight_sample|Blight sample|sealed glass vial with metal caps, black tissue with glowing green veins inside
blight_culture|Blight culture|round glass dish, green and black growth spreading in it
herb_filter|Herb filter|round metal filter canister, dried green leaves behind the grid
herb_mask|Herb mask|worn half-face cloth and rubber mask with one round filter
cigarette|Cigarette|one hand-rolled cigarette, glowing tip, thin smoke
packaged_cigarette|Cigarette pack|crumpled plain pack, two cigarettes sticking out
vodka|Vodka|clear bottle with a plain torn label and red cap
coffee|Coffee|battered steel thermos with a cup of black coffee
hot_meal|Hot meal|open tin can with stew and a spoon
bandage_crate|Bandage crate|small wooden crate, white cross, bandages on top
antibiotic_crate|Antibiotic crate|small wooden crate, green cross, pill packs on top"""

CLOTHES = """beanie|Beanie|dark grey knitted hat
ball_cap|Ball cap|faded red cap, sweat stains, no logo
bike_helmet|Bike helmet|scratched blue bicycle helmet
hard_hat|Hard hat|yellow construction helmet, chipped
police_helmet|Police helmet|dark navy riot-duty helmet, no visor
riot_helmet|Riot helmet|black helmet with a scratched clear visor
light_combat_helmet|Light combat helmet|old green steel helmet
combat_helmet|Combat helmet|tan modern combat helmet with side rails
heavy_combat_helmet|Heavy combat helmet|dark grey helmet with ear and jaw guards
t_shirt|T-shirt|dirty off-white T-shirt
hoodie|Hoodie|grey hoodie, front pocket
denim_jacket|Denim jacket|faded blue denim jacket
leather_jacket|Leather jacket|worn brown leather jacket
police_shirt|Police shirt|dark navy uniform shirt, plain badge shape
work_jacket|Work jacket|orange work jacket with grey reflective bands
scrubs|Scrubs|teal hospital top, small blood stain
prison_shirt|Prison shirt|faded orange prison shirt
field_jacket|Field jacket|olive army jacket, four pockets
combat_shirt|Combat shirt|tan torso with camouflage sleeves
softshell|Softshell|dark grey tactical jacket with a high collar
chest_rig|Chest rig|olive straps with four magazine pouches
stab_vest|Stab vest|slim black vest, plain
light_carrier|Light carrier|slim tan plate carrier, few pouches
plate_carrier|Plate carrier|olive plate carrier with three magazine pouches
heavy_carrier|Heavy carrier|dark green carrier with side plates and shoulder pads
assault_carrier|Assault carrier|black carrier full of pouches, radio
riot_suit|Riot suit|full black riot armor, chest, arm and leg plates
heavy_riot_suit|Heavy riot suit|bulky dark grey full-body armor, thick collar
sweatpants|Sweatpants|grey sweatpants
jeans|Jeans|worn blue jeans, torn knee
cargo_pants|Cargo pants|khaki pants, big side pockets
police_pants|Police pants|dark navy pants with a belt
work_pants|Work pants|brown canvas pants, knee patches
field_pants|Field pants|olive army pants
combat_pants|Combat pants|camouflage pants with knee pads
heavy_combat_pants|Heavy combat pants|dark grey pants, hard knee and thigh plates
work_gloves|Work gloves|pair of tan leather work gloves
leather_gloves|Leather gloves|pair of thin brown leather gloves
mechanic_gloves|Mechanic gloves|pair of black and grey fabric gloves
tactical_gloves|Tactical gloves|pair of olive gloves with hard knuckles
armored_gloves|Armored gloves|pair of black gloves with metal finger plates
sneakers|Sneakers|pair of dirty white sneakers
hiking_boots|Hiking boots|pair of brown hiking boots, red laces
work_boots|Work boots|pair of tan boots with steel toes
combat_boots|Combat boots|pair of tall black boots
assault_boots|Assault boots|pair of dark tan boots with ankle guards
school_bag|School bag|small faded blue backpack
duffel|Duffel|long dark green duffel bag with a strap
daypack|Daypack|medium grey backpack
tourist_pack|Tourist pack|tall orange hiking backpack with a rolled mat
assault_pack|Assault pack|compact tan military backpack
field_pack|Field pack|huge olive military backpack, many pouches
steel_plate|Steel plate|curved dark steel armor plate, rust at the edges
ceramic_plate|Ceramic plate|curved beige ceramic plate with a crack
composite_plate|Composite plate|curved black layered plate
heavy_plate|Heavy plate|thick dark green armor plate with bolts"""

FABRIC = """white_cotton|White cotton|dirty off-white cotton weave
grey_fleece|Grey fleece|soft grey sweatshirt fabric
blue_denim|Blue denim|faded blue denim, diagonal weave
brown_leather|Brown leather|cracked worn brown leather
black_leather|Black leather|scuffed black leather
navy_uniform|Navy uniform|dark navy uniform cloth
teal_scrubs|Teal scrubs|thin teal hospital cloth
prison_orange|Prison orange|faded orange cotton
work_orange|Work orange|dirty bright orange work cloth
brown_canvas|Brown canvas|rough brown canvas
khaki|Khaki|khaki cotton
olive_cloth|Olive cloth|olive army cloth
woodland_camo|Woodland camouflage|own invented camouflage in olive, brown and black
urban_camo|Urban camouflage|own invented camouflage in three greys
black_nylon|Black nylon|coarse black nylon webbing
riot_plate|Riot plate|scratched dark grey hard plastic"""

MELEE = """kitchen_knife|Kitchen knife|kitchen knife, wooden handle, dried blood
shiv|Shiv|sharpened scrap metal, cloth-wrapped grip
combat_knife|Combat knife|dark military knife, partly toothed back
machete|Machete|long rusty machete
sword|Sword|plain steel sword, nicked edge
katana|Katana|curved sword, worn dark wrapped grip
baseball_bat|Baseball bat|scratched wooden bat, taped grip
nail_bat|Nail bat|wooden bat with bent nails
lead_pipe|Pipe|bent grey metal pipe
pipe_wrench|Pipe wrench|big red pipe wrench, chipped paint
police_baton|Police baton|black side-handle baton
crowbar|Crowbar|dark steel crowbar with chipped blue paint
fire_axe|Fire axe|red fire axe, long handle
sledgehammer|Sledgehammer|heavy hammer, long wooden handle
pitchfork|Pitchfork|farm pitchfork, three rusty prongs
sharpened_pole|Sharpened pole|long wooden pole, knife tied to the tip"""

STYLETEST = """bandage|Bandage|rolled off-white cloth bandage, loose end
medkit|Medkit|worn olive pouch with a white cross
antiviral_injector|Antiviral injector|chunky auto-injector, dark grey, glowing green window
blight_sample|Blight sample|sealed glass vial, black tissue with glowing green veins
hoodie|Hoodie|grey hoodie, front pocket
jeans|Jeans|worn blue jeans, torn knee
combat_helmet|Combat helmet|tan modern combat helmet with side rails
plate_carrier|Plate carrier|olive plate carrier with three magazine pouches
work_gloves|Work gloves|pair of tan leather work gloves
sneakers|Sneakers|pair of dirty white sneakers
field_pack|Field pack|huge olive military backpack
crowbar|Crowbar|dark steel crowbar with chipped blue paint
combat_knife|Combat knife|dark military knife
nail_bat|Nail bat|wooden bat with bent nails
herbal_salve|Herbal salve|small wooden bowl with thick green paste
canned_stew|Canned stew|open tin can with stew and a spoon"""

STREET = """evac_poster|Evacuation poster|torn paper poster, crowd walking to a big shelter building, large arrow
shelter_poster|Shelter poster|torn paper poster, family under a roof symbol, faded blue
quarantine_poster|Quarantine poster|red and white warning poster, crossed-out hand symbol
mask_poster|Mask poster|yellowed health poster, face with a mask
missing_a|Missing person|creased photocopy, portrait of a woman, tear-off strips
missing_b|Missing child|creased photocopy, portrait of a boy, tear-off strips
wanted_blight|Blight warning|hand-drawn sheet, horned shadow with glowing eyes
beacon_drawing|Beacon drawing|hand-drawn sheet, tower with a tall rod and rays
planet_drawing|Planet drawing|hand-drawn sheet, black sun with a green ring
graffiti_arrow|Graffiti arrow|spray-painted white arrow with drips
graffiti_cross|Graffiti cross|spray-painted red X in a circle
graffiti_skull|Graffiti skull|spray-painted rough skull
graffiti_eye|Graffiti eye|spray-painted green eye with drips
blood_hand|Bloody handprint|dried dark red handprint, smeared down
blight_growth|Blight growth|black veins with green glow spreading over a surface
city_map|City map|folded paper map of an invented city, red pen circles"""

BODY_FRAME = ("Character concept sheet on a plain mid-grey background: {what}. Four views of the same character standing in a relaxed neutral pose, in a 2 by 2 grid: "
              "front (top left), left side (top right), back (bottom left), and a close-up of the head (bottom right). Blocky Minecraft-like body made of simple boxes with square "
              "pixel textures. Grim and serious, not cute. No text.")
REG = [("walker", "an ordinary dead office worker or neighbor, pale grey skin, dull milky eyes, stained shirt and jeans, slightly bent posture"),
       ("runner", "a thin dead jogger, wiry, torn running clothes, one bare foot, leaning forward, starved face"),
       ("brute", "a huge heavy dead construction worker, swollen arms and neck, torn work vest, no spikes, no chains"),
       ("screamer", "a gaunt dead woman in a stained dress, jaw torn wide open, swollen throat, long thin arms")]
FACES = [("neutral", "mouth closed, calm, looking straight at you, certain of winning"), ("speaking", "mouth half open, speaking slowly, head slightly tilted"),
         ("laughing", "mouth wide open, head tilted back, laughing"), ("dying", "one eye out, cracks across the face leaking green light, still smiling")]


def rows(text, per):
    return [dict(sheet=i // per + 1, cell=i % per + 1, id=a, name=b, looks=c) for i, (a, b, c) in enumerate(l.split("|") for l in text.splitlines())]


def step(folder, title, why, items, cfg, frame, refs=(), extra_make="", extra_done="", style=STYLE):
    d = home(folder); [os.makedirs(os.path.join(d, x), exist_ok=True) for x in ("raw", "out", "reference")]
    g = cfg["grid"]; n = max(i["sheet"] for i in items)
    names = ", ".join(f"`sheet{k}.png`" for k in range(1, n + 1))
    write(d, "AGENTS.md", RULES.format(game=GAME, style=style, legal=LEGAL))
    write(d, "TASK.md", SHEET.format(title=title, why=why, sheets=f"{n} picture{'s' * (n > 1)}", names=names, g=g, each="It is" if n == 1 else "Each is", n=len(items), frame=frame,
                                     extra_make=extra_make, extra_done=extra_done))
    if g == 1:
        t = open(os.path.join(d, "TASK.md"), encoding="utf-8").read()
        t = t.replace("Each is one square picture with a 1 by 1 grid of equal cells. `items.csv` says which item goes in which cell (counted row by row from the top left) and how it looks.",
                      "Each is one square picture. `items.csv` says what each one shows.").replace(" and add the items in order, with their position (row 1: ..., row 2: ...)", ", with the description from `items.csv` in place of [DESCRIPTION]")
        write(d, "TASK.md", t)
    write(d, os.path.join("raw", "PICTURES-GO-HERE.txt"), f"The finished pictures go here: {names.replace('`', '')}\n")
    write(d, "step.json", json.dumps(cfg, indent=2))
    with open(os.path.join(d, "items.csv"), "w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, ["sheet", "cell", "id", "name", "looks"]); w.writeheader(); w.writerows(items)
    shutil.copy(os.path.join(HERE, "files", "sheet.py"), d)
    for r in refs: shutil.copy(os.path.join(HERE, "refs", r), os.path.join(d, "reference"))


def write(d, name, text):
    os.makedirs(d, exist_ok=True)
    with open(os.path.join(d, name), "w", encoding="utf-8", newline="\n") as f: f.write(text)


ICON = dict(mode="icon", grid=4, size=32, colors=20, outline=True)
F = ICON_FRAME.format(k=16, g=4)
APPROVED = "\n- It looks like it belongs with `reference/approved-style.png`."
NEED = " **Before you start:** `reference/approved-style.png` must be there. If it isn't, stop and ask for it."

step("01-style-test", "Step 1: Style test", "One sheet that decides the look of every icon after it. The person picks a version, and all other steps copy it.",
     rows(STYLETEST, 16), ICON, F, ["current-icons.png"],
     " `reference/current-icons.png` shows the 16-pixel art the game has today: keep its mood, but make the new icons clearer and more detailed.",
     "\n- You made 3 versions of the sheet with slightly different styles (A: closest to the frame, B: grittier and darker, C: cleaner and simpler). Save them as `raw/version-a.png`, `raw/version-b.png` "
     "and `raw/version-c.png`. For each one, copy it to `raw/sheet1.png`, run sheet.py, and rename `out/preview.png` to `out/preview-a.png`, `-b` or `-c`.\n- You asked the person which version they want, and saved that one as `out/approved-style.png`.")
step("02-medicine-icons", "Step 2: Medicine icons", "Icons for the game's own medicine system: wounds, infection, stress and the blight samples the late medicines need." + NEED,
     rows(MED, 16), ICON, F, ["current-icons.png"], "", APPROVED)
step("03-clothing-icons", "Step 3: Clothing and armor icons", "Clothes give the player pockets and protection, so each piece must be recognizable at a glance." + NEED,
     rows(CLOTHES, 16), ICON, F, [], " Sheet 4 has only 8 items: use the top two rows and leave the rest plain magenta. Show clothes flat and empty, as if laid on a table, never worn by a person.", APPROVED)
step("04-clothing-fabrics", "Step 4: Fabric samples", "A script wraps these samples around the player and the zombies, so clothes look right when worn.",
     rows(FABRIC, 16), dict(mode="tile", grid=4, size=32, colors=24),
     "A sheet of 16 flat square material samples in a strict 4 by 4 grid that fills the whole picture edge to edge, no gaps and no frames. Each cell is completely filled with one material seen straight from the front: "
     "even lighting, no folds, no seams, no buttons, no objects, no text. The pattern has the same density everywhere in its cell. Muted, worn, slightly dirty colors, pixel-art friendly, clearly different from cell to cell.", [], "",
     "\n- In the preview every sample is shown repeated 2 by 2, and no hard line is visible where the copies meet.")
step("05-melee-weapon-icons", "Step 5: Melee weapon icons", "Melee is the quiet way to loot. These are the 16 weapons." + NEED,
     rows(MELEE, 16), ICON, F, [], " Every weapon lies diagonally: grip at the bottom left, head or tip at the top right. The game needs that direction.", APPROVED)
step("06-regular-zombie-concepts", "Step 6: Regular zombie concepts", "Our zombie models are all blighted elites. The common zombies need plainer looks: dead people, not monsters.",
     [dict(sheet=i + 1, cell=1, id="regular_" + a, name="Regular " + a, looks=b) for i, (a, b) in enumerate(REG)], dict(mode="whole", grid=1, size=1024),
     BODY_FRAME.format(what="[DESCRIPTION]"), ["blighted-zombies.png"],
     " `reference/blighted-zombies.png` shows the elites: use the same blocky build, but no glowing eyes, no orange or green growths, no spikes and no exposed ribs.",
     "\n- All four clearly belong together, and none could be mistaken for a blighted.", style="- Blocky, square pixel textures, like the reference.\n- Greys, tans and faded clothes. Dull milky eyes. Blood is dark and dry.\n- Serious and scary, never goofy: heavy brow, deep sockets, no big square eyes.")
step("08-street-clues", "Step 8: Posters, graffiti and clues", "Things on the walls that tell the story without words: the evacuation downtown, the beacon, the planet.",
     rows(STREET, 16), dict(mode="icon", grid=4, size=64, colors=48, quantize=1, outline=False, keep_rim=["blight_growth"]),
     ICON_FRAME.format(k=16, g=4).replace("game item icons", "flat wall decals, posters and paper sheets seen straight from the front").replace("thick dark brown outlines, light from the top left, ", "").replace("Same scale, angle and lighting for all items.", "Where writing would be, use scribbled lines that can't be read."),
     [], "", "\n- No real letters or words are readable.", style="- Faded paper, spray paint with drips, dried blood. Muted colors.\n- Flat, seen straight from the front, bold enough to read at 64 pixels.")
step("09-boss-portraits", "Step 9: The Gatekeeper's portraits (later)", "The boss speaks to the player from a dialogue box with his portrait. The game already has a first face. This step is for a possible full redesign, so run it only when the person asks.",
     [dict(sheet=i + 1, cell=1, id="gatekeeper_" + a, name="Gatekeeper, " + a, looks=b) for i, (a, b) in enumerate(FACES)], dict(mode="whole", grid=1, size=768, cutout=True),
     "Portrait of a daemonic undead gatekeeper, head and shoulders, turned slightly to the right, [DESCRIPTION]. Massive horned rotting skull with a heavy jaw, a glowing green crack in the forehead like a door left ajar, small glowing green "
     "eyes in deep sockets, a rusted iron collar with gate bars around the neck, spiked shoulders. Hand-painted game portrait, bold dark outlines, green light from the right and faint red light from the left. The whole background is one flat "
     "pure magenta (#FF00FF), nothing cropped at the top, no text. No pink or purple on him.", ["gatekeeper-now.png"],
     " First make 3 different designs of the neutral face and ask the person to pick one. Then use the picked picture as the reference for the other three, so it stays the same character.",
     "\n- All four show the same character at the same size and angle.", style="- Hand-painted portrait with bold dark outlines, meant to break out of a dark dialogue box with a cream edge.\n- Deep, calm and certain. A daemon, never a cartoon devil.\n- Our own character: he must not look like Thanos or anyone else known.")

# Step 7 is code, not pictures
d = home("07-regular-zombie-models"); os.makedirs(os.path.join(d, "reference"), exist_ok=True); os.makedirs(os.path.join(d, "out"), exist_ok=True)
write(d, "AGENTS.md", RULES.replace("- If image generation fails with a limit error (429), stop, say which sheets are done, and wait. Don't switch to drawing with code instead.\n", "").replace("Work through the sheets one after another.", "Work on one model after another.")
      .replace("- Don't edit sheet.py, step.json or items.csv. If something in them looks wrong, say so.", "- Only edit regular.js. lib.js and mobs.js are copies of the game's files, so changes to them get lost.")
      .format(game=GAME, legal=LEGAL, style="- Boxes only, 1 unit = 1 Minecraft pixel. A person is about 32 units tall.\n- Greys, tans and faded clothes. Dull milky eyes that don't glow.\n- Serious and scary, never goofy: heavy brow, deep sockets, no big square eyes."))
write(d, "TASK.md", """# Step 7: Regular zombie models

Build the four regular zombies as 3D models in code. Our game turns this code into real mobs.

**Before you start:** the concept pictures from step 6 (`regular_walker.png`, `regular_runner.png`, `regular_brute.png`, `regular_screamer.png`) should be in `reference/`. If they're missing, ask for them.

## What to make
In `regular.js`: `MOBS.regular_walker` (an example is there, improve it), `MOBS.regular_runner`, `MOBS.regular_brute` and `MOBS.regular_screamer`. The concept picture shows the screamer in a dress the color of her skin: give her a faded dark blue dress instead, so it stands out.

## How
1. Read `regular.js`, then `humanoid`, `box`, `part`, `head`, `torso`, `arm` and `leg` in `lib.js`. In `mobs.js` look at `MOBS.runner`, `MOBS.brute` and `MOBS.screamer`: they are the blighted versions. Keep about their body sizes, because our animations fit them.
2. Run these in this folder, one time each:

```
npm install
```

```
python -m http.server 8766
```

3. Open this in your browser after every change and look at it. It shows each model from the front, side, back and at an angle:

`http://localhost:8766/view.html?mob=regular_walker,regular_runner,regular_brute,regular_screamer`

4. Check the pose the game uses by adding `&rig=1`. Arms and legs must still connect.

## Rules for the code
- Always use `dead(...)` from `regular.js`, never `humanoid(...)` directly. It gives the dull eyes.
- Never use `P.glow`, `blight`, `blightSpots`, `veins`, spikes or `ribs`. Those belong to the blighted.
- Give extra body parts (hair, a vest, a hard hat) to `m.head`, `m.torso` or `m.arms`, so they move with the body.
- `rigArmRot` must be set for every model.

## Done when
- All four show up without errors in the browser console, with and without `&rig=1`.
- A picture of that page is saved as `out/preview.png`.
- From 20 blocks away you could tell the four apart by shape alone.

End with a short note: what's finished, what looks weak, and the path of `out/preview.png`.
""")
M = os.path.join(ROOT, "tools", "mob-models")
for f in ("lib.js", "mobs.js", "package.json"): shutil.copy(os.path.join(M, f), d)
shutil.copy(os.path.join(HERE, "files", "view.html"), d)
if not os.path.exists(os.path.join(d, "regular.js")): shutil.copy(os.path.join(HERE, "files", "regular.js"), d)
shutil.copy(os.path.join(HERE, "refs", "blighted-zombies.png"), os.path.join(d, "reference"))

os.makedirs(os.path.join(OUT, "INACTIVE", "finished"), exist_ok=True)
for k in STATUS:
    write(os.path.join(OUT, "INPUT", k), "PUT-RESULTS-HERE.txt", "Copy the out folder and the raw folder of this step in here.\n" if k[:2] != "07" else "Copy regular.js and the out folder of this step in here.\n")
shutil.copy(os.path.join(HERE, "files", "refresh.py"), OUT)
WHAT = {"01": ("The look for all icons. You pick 1 of 3", 3), "02": ("32 medicine icons", 2), "03": ("56 clothes, bags and armor plates", 4), "04": ("16 fabrics for worn clothes", 1),
        "05": ("16 melee weapons", 1), "06": ("4 plain zombies as drawings", 4), "07": ("Those 4 zombies as 3D models, in code", 0), "08": ("16 posters, graffiti and clues", 1), "09": ("A new face for the Gatekeeper", 6)}
table = "\n".join(f"| {k} | {WHAT[k[:2]][0]} | {WHAT[k[:2]][1] or 'none'} | {v[0].split(os.sep)[0]} | {v[1]} |" for k, v in STATUS.items())
write(OUT, "README.md", f"""# Horde art bank

- **ACTIVE**: ready to run. Pull from here.
- **INACTIVE/waiting**: not yet. The table below says what each one waits for.
- **INACTIVE/finished**: done.
- **INPUT**: put your Antigravity results here, in the folder with the step's name.

## Run a step
1. In Antigravity, create a project and add one folder from ACTIVE. One folder is one chat.
2. Paste this:

```
Read AGENTS.md and TASK.md in this folder and do the task.
```

3. Look at `out/preview.png`. If you want changes, say so in the same chat.
4. Copy the step's `out` and `raw` folders into `INPUT/<step name>`. For step 7, copy `regular.js` and `out`.
5. Open a terminal in this master folder and run:

```
python refresh.py
```

It hands the results on to the steps that need them and moves folders between ACTIVE and INACTIVE.

6. Tell Claude what's in INPUT. Claude checks it and puts it into the game. Nothing here changes the game by itself.

## Steps at the start
| Step | What you get | Pictures | Starts in | Why |
|---|---|---|---|---|
{table}

Picture counts are for one try each. Expect to redo some. You can also move a folder to ACTIVE yourself, but steps 2, 3 and 5 need the approved style first.
""")
print("written to", OUT)
