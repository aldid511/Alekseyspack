#!/usr/bin/env python3
"""Writes the shape of the overworld into the mod: how much sea, how flat, how many mountains.

python3 tools/worldgen/gen_terrain.py      then look at the result with the "World map" workflow (scripts/worldmap)

Vanilla makes its land from a few slow noises. We keep its noises and its landforms, and only bend three of them:
"continents" (sea to far inland) and "erosion" (mountains to flat land) and "ridges" (rivers to hilltops). Each curve maps vanilla's value to ours.
Vanilla's borders on the right-hand side: continents deep sea -0.455, sea -0.19, coast -0.11, inland 0.03, far 0.3;
erosion high mountains -0.78, mountains -0.375, hills -0.22, flat 0.05 to 0.45, broken cliffs to 0.55, swamps above.
The small bumps on top (base_3d_noise) are turned down on flat land.
The cities then pull these values to flat land where they stand: landmark/CityClimate.java.
"""
import json, os
DATA = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'custom-mods', 'alekseyshordes', 'src', 'main', 'resources', 'data')
NS = 'alekseyshordes:overworld/'

CONTINENTS = [(-1.25, -1.25), (-1.05, -1.06), (-0.8, -0.5), (-0.58, -0.2), (-0.5, -0.11), (-0.35, 0.03), (0.0, 0.2), (0.4, 0.4), (1.25, 1.0)]
EROSION = [(-1.25, -1.1), (-0.85, -0.78), (-0.57, -0.375), (-0.45, -0.1), (-0.3, 0.1), (0.0, 0.24), (0.35, 0.36), (0.62, 0.44), (0.74, 0.6), (1.25, 1.0)]

# rivers run where this is 0 and valleys follow them: a steeper middle makes both narrower
RIDGES = [(-1.25, -1.25), (-0.67, -0.67), (-0.3, -0.36), (-0.1, -0.18), (-0.03, -0.062), (0.0, 0.0), (0.03, 0.062), (0.1, 0.18), (0.3, 0.36), (0.67, 0.67), (1.25, 1.25)]

# share of vanilla's small bumps, by erosion: all of them in the mountains, few on flat land
BUMPS = [(-0.45, 1.0), (-0.2, 0.75), (0.1, 0.35), (0.6, 0.3)]
LIFT = 3        # blocks: without the bumps the land would sink into its own puddles


def dump(path, obj):
    path = os.path.join(DATA, path + '.json')
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f: f.write(json.dumps(obj, indent=2) + '\n')


def noise(name): return {'type': 'minecraft:flat_cache', 'argument': {'type': 'minecraft:shifted_noise', 'noise': name, 'shift_x': 'minecraft:shift_x', 'shift_y': 0.0, 'shift_z': 'minecraft:shift_z', 'xz_scale': 0.25, 'y_scale': 0.0}}


def curve(coordinate, points):
    """A smooth curve through the points that never turns back (slopes: harmonic mean of the two sides)."""
    s = [(b[1] - a[1]) / (b[0] - a[0]) for a, b in zip(points, points[1:])]
    slopes = [s[0]] + [2 * a * b / (a + b) for a, b in zip(s, s[1:])] + [s[-1]]
    return {'type': 'minecraft:flat_cache', 'argument': {'type': 'minecraft:spline', 'spline': {'coordinate': coordinate,
        'points': [{'location': x, 'value': y, 'derivative': round(d, 4)} for (x, y), d in zip(points, slopes)]}}}


def main():
    wild = {}
    for part, name, points in (('continents', 'minecraft:continentalness', CONTINENTS), ('erosion', 'minecraft:erosion', EROSION), ('ridges', 'minecraft:ridge', RIDGES)):
        dump(f'alekseyshordes/worldgen/density_function/overworld/vanilla_{part}', noise(name))
        wild[part] = f'{NS}vanilla_{part}'
        dump(f'alekseyshordes/worldgen/density_function/overworld/wild_{part}', curve(wild[part], points))
        wild[part] = f'{NS}wild_{part}'
    for part in wild:      # these replace vanilla's own files, which its height curves and its biomes read
        dump(f'minecraft/worldgen/density_function/overworld/{part}', {'type': 'minecraft:flat_cache', 'argument': {'type': 'alekseyshordes:city_climate', 'part': part, **wild}})
    blended = {'type': 'minecraft:old_blended_noise', 'xz_scale': 0.25, 'y_scale': 0.125, 'xz_factor': 80.0, 'y_factor': 160.0, 'smear_scale_multiplier': 8.0}
    dump('minecraft/worldgen/density_function/overworld/base_3d_noise', {'type': 'minecraft:mul', 'argument1': curve('minecraft:overworld/erosion', BUMPS), 'argument2': blended})
    dump('minecraft/worldgen/density_function/overworld/depth', {'type': 'minecraft:add',
        'argument1': {'type': 'minecraft:y_clamped_gradient', 'from_y': -64 + LIFT, 'to_y': 320 + LIFT, 'from_value': 1.5, 'to_value': -1.5}, 'argument2': 'minecraft:overworld/offset'})
    # vanilla's villages (ours are abandoned), but not inside our cities
    dump('minecraft/worldgen/structure_set/villages', {'structures': [{'structure': f'minecraft:village_{v}', 'weight': 1} for v in ('plains', 'desert', 'savanna', 'snowy', 'taiga')],
        'placement': {'type': 'alekseyshordes:den_spread', 'spacing': 34, 'separation': 8, 'salt': 10387312, 'min_distance': 0, 'avoid': [{'other_set': 'alekseyshordes:cities', 'chunk_count': 13}]}})
    # vanilla's lava lakes on the surface, but not in the streets
    dump('minecraft/worldgen/placed_feature/lake_lava_surface', {'feature': 'minecraft:lake_lava', 'placement': [
        {'type': 'minecraft:rarity_filter', 'chance': 200}, {'type': 'minecraft:in_square'}, {'type': 'minecraft:heightmap', 'heightmap': 'WORLD_SURFACE_WG'},
        {'type': 'alekseyshordes:outside_cities'}, {'type': 'minecraft:biome'}]})


if __name__ == '__main__': main()
