package dev.aleksey.hordes.command;

import com.mojang.brigadier.CommandDispatcher;
import dev.aleksey.hordes.landmark.CityStructure;
import dev.aleksey.hordes.landmark.GroundWork;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/**
 * /hordevillage [town | suburb | trailers | roadside]: builds ruins around you, on the ground, whatever the land is
 * like; it takes the trees away first. /hordecity: the middle of a city, 3 x 3 blocks, without the den tower, on ground
 * it levels first. Op level 2. The buildings come from tools/structures/town.
 */
public final class VillageCommand {
    private VillageCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("hordecity").requires(s -> s.hasPermission(2)).executes(c -> place(c.getSource(), "city")));
        d.register(Commands.literal("hordevillage").requires(s -> s.hasPermission(2))
                .executes(c -> place(c.getSource(), "town_main"))
                .then(Commands.literal("town").executes(c -> place(c.getSource(), "town_main")))
                .then(Commands.literal("suburb").executes(c -> place(c.getSource(), "town_suburb")))
                .then(Commands.literal("trailers").executes(c -> place(c.getSource(), "town_trailer_park")))
                .then(Commands.literal("roadside").executes(c -> place(c.getSource(), "town_roadside"))));
    }

    private static int place(CommandSourceStack src, String structure) {
        ServerLevel level = src.getLevel();
        ChunkPos chunk = new ChunkPos(BlockPos.containing(src.getPosition()));
        boolean city = structure.equals("city");
        if (city) CityStructure.preparedGround = GroundWork.levelCity(level, chunk.getMiddleBlockX(), chunk.getMiddleBlockZ());
        else GroundWork.clearTrees(level, chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), structure.equals("town_roadside") ? 40 : 90);
        try {
            src.getServer().getCommands().performPrefixedCommand(src, "place structure alekseyshordes:" + structure);
        } finally {
            CityStructure.preparedGround = null;
        }
        return 1;
    }
}
