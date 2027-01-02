package dev.aleksey.hordes.blight;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.crops.MedCrops;
import dev.aleksey.hordes.hotzone.HotZoneConfig;
import dev.aleksey.hordes.mob.BlightedKind;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * /hordeblight (op level 2).
 * - /hordeblight kit     samples, culture, fertilizer and everything else to try the whole chain
 * - /hordeblight check   for the server test: recipes, drop numbers and the farmland
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class BlightCommand {
    private static final List<String> RECIPES = List.of("blight_culture", "blight_sample", "blight_fertilizer",
            "antiviral_injector", "bone_knit_serum", "combat_stim");
    private static final List<String> KIT = List.of("alekseyshordes:blight_sample 8", "alekseyshordes:blight_culture 4",
            "alekseyshordes:blight_fertilizer 16", "minecraft:rotten_flesh 32", "farmersdelight:organic_compost 8",
            "alekseyssurvival:auto_injector 6", "alekseyssurvival:antiviral_compound 4", "alekseyssurvival:bone_compound 4",
            "alekseyssurvival:medical_alcohol 8", "alekseyshordes:regenerative_aloe 4", "alekseyshordes:opiate_poppy 4",
            "alekseyshordes:sage_seeds 16", "minecraft:iron_hoe 1", "minecraft:dirt 32");

    private BlightCommand() {}

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hordeblight").requires(s -> s.hasPermission(2))
                .then(Commands.literal("kit").executes(c -> kit(c.getSource().getPlayerOrException())))
                .then(Commands.literal("check").executes(c -> check(c.getSource()))));
    }

    private static int kit(ServerPlayer p) {
        for (String spec : KIT) {
            String[] part = spec.split(" ");
            var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(part[0]));
            ItemHandlerHelper.giveItemToPlayer(p, new ItemStack(item, Integer.parseInt(part[1])));
        }
        return 1;
    }

    private static int check(CommandSourceStack src) {
        List<String> bad = new ArrayList<>();
        ServerLevel level = src.getServer().overworld();
        var recipes = src.getServer().getRecipeManager();
        for (String id : RECIPES) {
            if (recipes.byKey(AlekseysHordes.id(id)).isEmpty()) bad.add("no recipe " + id);
        }
        RandomSource rnd = RandomSource.create(7);
        int brute = 0;
        for (int i = 0; i < 1000; i++) brute += Blight.samples(BlightedKind.BRUTE, rnd);
        if (Math.abs(brute - 10 * HotZoneConfig.STRONG_SAMPLE.get()) > 60) bad.add("brute samples " + brute + " of 1000");
        if (Blight.samples(BlightedKind.WALKER, rnd) != 0) bad.add("a walker carries samples");
        if (Blight.samples(BlightedKind.JUGGERNAUT, rnd) != HotZoneConfig.JUGGERNAUT_SAMPLES.get()) bad.add("juggernaut samples");
        for (String spec : KIT) {
            if (!BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(spec.split(" ")[0]))) bad.add("no item " + spec);
        }
        farm(level, bad);
        String out = bad.isEmpty() ? "blight check passed: " + RECIPES.size() + " recipes, brute " + brute + "/1000, farmland"
                : "blight check FAILED: " + String.join(", ", bad);
        src.sendSuccess(() -> Component.literal(out), false);
        return bad.isEmpty() ? 1 : 0;
    }

    /** A herb in a closed dark box high over spawn: it must stay there and grow. The box is taken away again. */
    private static void farm(ServerLevel level, List<String> bad) {
        BlockPos soil = level.getSharedSpawnPos().atY(level.getMaxBuildHeight() - 8);
        level.getChunk(soil);
        for (BlockPos p : BlockPos.betweenClosed(soil.offset(-1, -1, -1), soil.offset(1, 2, 1))) level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
        level.setBlock(soil, Blight.FARMLAND.get().defaultBlockState(), 2);
        var herb = BuiltInRegistries.BLOCK.get(AlekseysHordes.id("sage_crop"));
        BlockPos above = soil.above();
        level.setBlock(above, herb.defaultBlockState(), 2);
        if (!(herb instanceof MedCrops.MedCrop crop)) {
            bad.add("no sage crop");
        } else {
            if (!herb.defaultBlockState().canSurvive(level, above)) bad.add("a herb does not live in the dark");
            RandomSource rnd = RandomSource.create(11);
            for (int i = 0; i < 400; i++) level.getBlockState(soil).randomTick(level, soil, rnd);
            BlockState now = level.getBlockState(above);
            // the light engine may not have caught up with the box, so only the bonus is sure to have happened
            if (!now.is(herb) || !crop.isMaxAge(now)) bad.add("the herb did not grow: " + now);
        }
        for (BlockPos p : BlockPos.betweenClosed(soil.offset(-1, -1, -1), soil.offset(1, 2, 1))) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
    }
}
