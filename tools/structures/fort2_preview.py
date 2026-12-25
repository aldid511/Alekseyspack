"""Isometric picture of the tiered forts, seen from the south-east. Used by `fort2.py --preview out.png`."""
from PIL import Image, ImageDraw, ImageFont

from fort2 import R, SPOTS
from render import COLORS, shade

W, H = 6, 6                     # half width and height of one block, in pixels
PALETTE = dict(COLORS, **{
    'oak_log': (110, 88, 54), 'stripped_oak_log': (178, 144, 86), 'oak_planks': (162, 130, 78), 'spruce_log': (62, 42, 22),
    'deepslate_bricks': (72, 72, 74), 'obsidian': (28, 20, 44), 'polished_blackstone': (54, 48, 58),
    'polished_andesite': (132, 135, 134), 'stone': (126, 126, 126), 'dirt': (120, 86, 60), 'dirt_path': (150, 124, 68),
    'grass_block': (98, 140, 62), 'farmland': (88, 58, 34), 'water': (56, 98, 190), 'water_cauldron': (56, 98, 190),
    'hay_block': (190, 158, 32), 'gold_block': (246, 208, 62), 'barrel': (128, 94, 54), 'chest': (164, 116, 42),
    'ladder': (140, 110, 64), 'lantern': (250, 180, 80), 'torch': (255, 205, 90), 'sea_lantern': (190, 220, 212),
    'glass_pane': (175, 210, 225), 'razor_wire': (176, 178, 182), 'spikes': (150, 150, 155), 'oak_fence': (162, 130, 78),
    'cotton_crop': (232, 232, 220), 'aloe_crop': (96, 160, 90), 'yarrow_crop': (214, 200, 120), 'garlic_crop': (190, 200, 160), 'sage_crop': (124, 140, 108),
    'medicinal_poppy_crop': (200, 60, 60), 'tobacco_crop': (120, 150, 60), 'carrots': (226, 130, 40), 'potatoes': (110, 160, 60),
    'wheat': (210, 184, 86), 'red_bed': (170, 40, 40), 'white_bed': (230, 230, 230), 'blue_bed': (50, 60, 160),
    'solar_generator': (40, 60, 120), 'water_wheel': (120, 86, 50), 'brass_casing': (206, 160, 76), 'bell': (240, 200, 70),
    'sheetmetal_iron': (196, 198, 200), 'sheetmetal_steel': (104, 108, 114), 'loadout_locker': (84, 96, 78), 'field_hospital': (225, 225, 225), 'target': (226, 170, 160), 'campfire': (240, 140, 50), 'coal_block': (24, 24, 24),
    'capacitor_creative': (180, 90, 160), 'creative_energy_cube': (70, 190, 170), 'cogwheel': (150, 116, 70),
    'elite_energy_cube': (90, 150, 220), 'advanced_energy_cube': (220, 70, 70), 'ultimate_energy_cube': (180, 90, 220)})
LOW = {'torch', 'lantern', 'lever', 'stone_button', 'razor_wire', 'spikes', 'campfire', 'spruce_trapdoor', 'spruce_slab'}
SKIP = {'air', 'lever', 'stone_button'}


def name(block):
    return block.split('[')[0].split(':')[-1]


def panel(fort, t):
    g = {p: name(b) for p, b in fort.grid.items() if name(b) not in SKIP and p[1] >= -1}
    solid = {p for p, n in g.items() if n not in LOW}
    for x, y, z, _ in SPOTS[:t['count']]:
        g[x, y, z] = 'TURRET'
    e = R + 4
    img = Image.new('RGB', (4 * e * W + 20, 2 * e * H + 13 * H + 60), (232, 236, 240))
    d = ImageDraw.Draw(img)
    for (x, y, z), n in sorted(g.items(), key=lambda i: (i[0][0] + i[0][2], i[0][1])):
        if (x, y + 1, z) in solid and (x + 1, y, z) in solid and (x, y, z + 1) in solid:
            continue
        c = (220, 40, 40) if n == 'TURRET' else PALETTE.get(n, (140, 120, 110))
        cx = img.width // 2 + (x - z) * W
        cy = 13 * H + 40 + (x + z + 2 * e) * H // 2 - y * H
        k = H // 2 if n in LOW else H
        d.polygon([(cx - W, cy), (cx, cy + H // 2), (cx, cy + H // 2 + k), (cx - W, cy + k)], fill=shade(c, .8))
        d.polygon([(cx + W, cy), (cx, cy + H // 2), (cx, cy + H // 2 + k), (cx + W, cy + k)], fill=shade(c, .62))
        d.polygon([(cx, cy - H // 2), (cx + W, cy), (cx, cy + H // 2), (cx - W, cy)], fill=c)
    font = ImageFont.load_default(30)
    d.text((16, 10), '%s: %d %s turrets' % (t['label'], t['count'], t['turret'].title()), fill=(20, 20, 20), font=font)
    return img


def render(forts, tiers, path):
    imgs = [panel(forts[n], tiers[n]) for n in tiers]
    w, h = imgs[0].size
    cols = 2
    out = Image.new('RGB', (w * cols, h * ((len(imgs) + 1) // cols)), (232, 236, 240))
    for i, im in enumerate(imgs):
        out.paste(im, (w * (i % cols), h * (i // cols)))
    out.save(path)
