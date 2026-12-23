#!/usr/bin/env python3
"""Writes saves/HordeShowcase/level.dat: an empty flat creative world. The mod fills it (see showcase/Showcase.java),
and fills it again after every mod update, so no region files are ever shipped."""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import nbtw
from nbtw import Byte, Int, Long, Float

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '../..'))
GROUND = -64 + 34  # top grass block: bedrock, 30 stone (room for basements), 3 dirt, grass
LAYERS = [('bedrock', 1), ('stone', 30), ('dirt', 3), ('grass_block', 1)]

flat = {'type': 'minecraft:flat', 'settings': {'biome': 'minecraft:plains', 'features': Byte(0), 'lakes': Byte(0), 'structure_overrides': [],
        'layers': [{'block': f'minecraft:{b}', 'height': Int(h)} for b, h in LAYERS]}}


def noise(settings, biomes):
    return {'type': 'minecraft:noise', 'settings': settings, 'biome_source': biomes}


RULES = {'doMobSpawning': 'false', 'doDaylightCycle': 'false', 'doWeatherCycle': 'false', 'doFireTick': 'false',
         'mobGriefing': 'false', 'keepInventory': 'true', 'doPatrolSpawning': 'false', 'doTraderSpawning': 'false',
         'spawnRadius': '0', 'commandBlockOutput': 'false'}

nbtw.write(f'{ROOT}/saves/HordeShowcase/level.dat', {'Data': {
    'DataVersion': Int(3955), 'version': Int(19133), 'Version': {'Id': Int(3955), 'Name': '1.21.1', 'Series': 'main', 'Snapshot': Byte(0)},
    'LevelName': 'Horde Showcase', 'GameType': Int(1), 'allowCommands': Byte(1), 'Difficulty': Byte(2), 'DifficultyLocked': Byte(0),
    'hardcore': Byte(0), 'initialized': Byte(1), 'Time': Long(0), 'DayTime': Long(6000), 'GameRules': RULES,
    'SpawnX': Int(0), 'SpawnY': Int(GROUND + 1), 'SpawnZ': Int(0), 'SpawnAngle': Float(-45),
    'clearWeatherTime': Int(0), 'raining': Byte(0), 'thundering': Byte(0), 'rainTime': Int(100000), 'thunderTime': Int(100000),
    'DataPacks': {'Enabled': ['vanilla', 'mod_data', 'file/showcase'], 'Disabled': []},
    'WorldGenSettings': {'seed': Long(4242), 'generate_features': Byte(0), 'bonus_chest': Byte(0), 'dimensions': {
        'minecraft:overworld': {'type': 'minecraft:overworld', 'generator': flat},
        'minecraft:the_nether': {'type': 'minecraft:the_nether', 'generator': noise('minecraft:nether', {'type': 'minecraft:multi_noise', 'preset': 'minecraft:nether'})},
        'minecraft:the_end': {'type': 'minecraft:the_end', 'generator': noise('minecraft:end', {'type': 'minecraft:the_end'})}}}}})
