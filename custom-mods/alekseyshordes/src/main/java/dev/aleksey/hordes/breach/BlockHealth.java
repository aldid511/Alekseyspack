package dev.aleksey.hordes.breach;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.defense.DefenseBlock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * How many hit points each block has against the horde. Read from datapack files at
 * data/<namespace>/alekseyshordes/block_hp/*.json, shaped like
 * {"values": {"minecraft:cobblestone": 200, "#minecraft:planks": 100}}.
 * Blocks not listed get hardness x 100. Unbreakable blocks and defense blocks return -1.
 */
public final class BlockHealth extends SimpleJsonResourceReloadListener {
    public static final BlockHealth INSTANCE = new BlockHealth();
    public static final int UNBREAKABLE = -1;

    private final Map<Block, Integer> byBlock = new HashMap<>();
    private final List<Map.Entry<TagKey<Block>, Integer>> byTag = new ArrayList<>();
    private final Map<BlockState, Integer> cache = new IdentityHashMap<>();

    private BlockHealth() {
        super(new Gson(), AlekseysHordes.MODID + "/block_hp");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        byBlock.clear();
        byTag.clear();
        cache.clear();
        files.keySet().stream().sorted().forEach(file -> {
            JsonObject root = files.get(file).getAsJsonObject();
            if (root.has("replace") && root.get("replace").getAsBoolean()) {
                byBlock.clear();
                byTag.clear();
            }
            for (var e : root.getAsJsonObject("values").entrySet()) {
                String key = e.getKey();
                int hp = e.getValue().getAsInt();
                if (key.startsWith("#")) {
                    ResourceLocation id = ResourceLocation.tryParse(key.substring(1));
                    if (id != null) byTag.add(Map.entry(TagKey.create(Registries.BLOCK, id), hp));
                } else {
                    ResourceLocation id = ResourceLocation.tryParse(key);
                    if (id != null && BuiltInRegistries.BLOCK.containsKey(id)) byBlock.put(BuiltInRegistries.BLOCK.get(id), hp);
                }
            }
        });
    }

    /** Hit points of this block, or {@link #UNBREAKABLE}. Air and other open blocks return 0. */
    public int hp(BlockState state) {
        if (state.isAir()) return 0;
        Integer cached = cache.get(state);
        if (cached != null) return cached;
        int hp = compute(state);
        cache.put(state, hp);
        return hp;
    }

    private int compute(BlockState state) {
        if (state.getBlock() instanceof DefenseBlock) return UNBREAKABLE;
        Integer fixed = byBlock.get(state.getBlock());
        if (fixed != null) return fixed;
        // Later files and later entries win, so walk the tag list backwards.
        for (int i = byTag.size() - 1; i >= 0; i--) {
            if (state.is(byTag.get(i).getKey())) return byTag.get(i).getValue();
        }
        float hardness = state.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        if (hardness < 0) return UNBREAKABLE;
        return Math.max(10, Math.round(hardness * 100));
    }
}
