package dev.aleksey.prestige.island;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Places a fresh island from the pack's Skyblock Builder templates and works out where the player
 * stands on it. Reads config/skyblockbuilder/templates.json5 and the .nbt files next to it, so the
 * islands are the same ones the pack already ships.
 */
public final class IslandPlacer {
    private IslandPlacer() {}

    /** Where a placed island's player spawn is, and which way they face (degrees). */
    public record Placed(BlockPos spawn, float yaw) {}

    public static Placed place(ServerLevel level, BlockPos origin, String presetName) throws IOException {
        Path dir = FMLPaths.GAMEDIR.get().resolve("config/skyblockbuilder");
        String json = Files.readString(dir.resolve("templates.json5"));
        StringBuilder clean = new StringBuilder();
        for (String line : json.split("\n")) {
            if (!line.trim().startsWith("//")) clean.append(line).append('\n');
        }
        JsonObject root = JsonParser.parseString(clean.toString()).getAsJsonObject();

        JsonObject entry = null;
        for (JsonElement e : root.getAsJsonArray("templateList")) {
            JsonObject o = e.getAsJsonObject();
            if (o.get("name").getAsString().equalsIgnoreCase(presetName)) {
                entry = o;
                break;
            }
        }
        if (entry == null) throw new IOException("No island preset named " + presetName);

        String file = entry.get("file").getAsString();
        String spawnKey = entry.get("spawns").getAsString();
        JsonObject refs = root.getAsJsonObject("spawnPointReferences").getAsJsonObject(spawnKey);
        Map.Entry<String, JsonElement> first = refs.entrySet().iterator().next();
        JsonArray rel = first.getValue().getAsJsonArray().get(0).getAsJsonArray();
        float yaw = switch (first.getKey()) {
            case "north" -> 180f;
            case "east" -> -90f;
            case "west" -> 90f;
            default -> 0f;
        };

        CompoundTag tag = NbtIo.readCompressed(dir.resolve("templates/islands").resolve(file), NbtAccounter.unlimitedHeap());
        StructureTemplate template = level.getStructureManager().readStructure(tag);
        boolean ok = template.placeInWorld(level, origin, origin, new StructurePlaceSettings(), level.getRandom(), 2);
        if (!ok) throw new IOException("Could not place island " + file);

        BlockPos spawn = origin.offset(rel.get(0).getAsInt(), rel.get(1).getAsInt(), rel.get(2).getAsInt());
        return new Placed(spawn, yaw);
    }
}
