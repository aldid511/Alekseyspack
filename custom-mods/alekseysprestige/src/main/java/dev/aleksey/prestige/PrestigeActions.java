package dev.aleksey.prestige;

import dev.aleksey.prestige.data.PlayerPrestige;
import dev.aleksey.prestige.data.PrestigeData;
import dev.aleksey.prestige.island.IslandPlacer;
import dev.aleksey.prestige.net.PrestigeSync;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The prestige itself: pay out points, wipe the run, reset quests, and move to a fresh island. */
public final class PrestigeActions {
    private static final Logger LOGGER = LoggerFactory.getLogger(AlekseysPrestige.MODID);

    /** Island preset the fresh island uses until the preset perks exist. */
    private static final String PRESET = "Classic";
    /** Fresh islands go in a line, this far apart, away from the Skyblock Builder spawn spiral. */
    private static final int ISLAND_SPACING = 1000;
    private static final int ISLAND_Z = 4000;
    private static final int ISLAND_Y = 64;

    private PrestigeActions() {}

    public static void prestige(ServerPlayer player) {
        MinecraftServer server = player.server;
        PrestigeData data = PrestigeData.get(server);
        PlayerPrestige s = data.of(player.getUUID());
        if (s.pendingPoints < 1) {
            player.displayClientMessage(Component.literal("Fill the prestige bar at least once before you prestige."), false);
            return;
        }

        // Place the island first, so a failure leaves the run untouched.
        ServerLevel level = server.overworld();
        int slot = data.islandCounter + 1;
        IslandPlacer.Placed placed;
        try {
            placed = IslandPlacer.place(level, new BlockPos(slot * ISLAND_SPACING, ISLAND_Y, ISLAND_Z), PRESET);
        } catch (Exception e) {
            LOGGER.error("Prestige island failed", e);
            player.displayClientMessage(Component.literal("Prestige failed: could not build a new island (" + e.getMessage() + "). Nothing was changed."), false);
            return;
        }
        data.islandCounter = slot;

        long earned = s.earnedPreview();
        s.points += earned;
        s.rank++;
        s.pendingPoints = 0;
        s.xp = 0;
        data.setDirty();

        // Wipe the run.
        player.getInventory().clearContent();
        player.getEnderChestInventory().clearContent();
        player.setExperienceLevels(0);
        player.setExperiencePoints(0);
        player.removeAllEffects();
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);

        // Reset the quest book (FTB Quests) for this player's team.
        try {
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                    "ftbquests change_progress " + player.getGameProfile().getName() + " reset-all");
        } catch (Exception e) {
            LOGGER.error("Quest reset failed", e);
        }

        BlockPos spawn = placed.spawn();
        player.setRespawnPosition(level.dimension(), spawn, placed.yaw(), true, false);
        player.teleportTo(level, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, placed.yaw(), 0f);

        player.sendSystemMessage(Component.literal("Prestige complete! +" + earned + " prestige points. Rank " + s.rank + "."));
        PrestigeSync.send(player);
    }
}
