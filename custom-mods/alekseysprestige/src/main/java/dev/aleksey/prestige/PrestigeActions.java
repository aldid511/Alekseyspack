package dev.aleksey.prestige;

import dev.aleksey.prestige.data.PlayerPrestige;
import dev.aleksey.prestige.data.PrestigeData;
import dev.aleksey.prestige.island.IslandPlacer;
import dev.aleksey.prestige.net.PrestigeSync;
import dev.aleksey.prestige.perk.Perk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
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

        giveStartKit(player, s);
        player.sendSystemMessage(Component.literal("Prestige complete! +" + earned + " prestige points. Rank " + s.rank + "."));
        PrestigeSync.send(player);
    }

    /** Buys the next level of a perk if the player can afford it. */
    public static void buyPerk(ServerPlayer player, int ordinal) {
        Perk[] perks = Perk.values();
        if (ordinal < 0 || ordinal >= perks.length) return;
        Perk perk = perks[ordinal];
        PrestigeData data = PrestigeData.get(player.server);
        PlayerPrestige s = data.of(player.getUUID());
        int level = s.perks[ordinal];
        if (level >= perk.maxLevel()) return;
        int cost = perk.costOfNext(level);
        if (s.points < cost) {
            player.displayClientMessage(Component.literal("Not enough prestige points: " + perk.displayName + " costs " + cost + "."), true);
            return;
        }
        s.points -= cost;
        s.perks[ordinal] = level + 1;
        data.setDirty();
        PrestigeSync.send(player);
        player.displayClientMessage(Component.literal(perk.displayName + " is now level " + (level + 1) + "."), true);
    }

    /** Gives the Outfitter perks' starting items after a prestige. */
    private static void giveStartKit(ServerPlayer player, PlayerPrestige s) {
        switch (s.perk(Perk.TOOLBOX)) {
            case 1 -> give(player, Items.STONE_PICKAXE, 1, Items.STONE_AXE, 1, Items.STONE_SHOVEL, 1, Items.STONE_HOE, 1);
            case 2 -> give(player, Items.IRON_PICKAXE, 1, Items.IRON_AXE, 1, Items.IRON_SHOVEL, 1, Items.IRON_HOE, 1);
            case 3 -> give(player, Items.IRON_PICKAXE, 1, Items.IRON_AXE, 1, Items.IRON_SHOVEL, 1, Items.IRON_HOE, 1,
                    Items.COOKED_BEEF, 32);
            default -> { }
        }
        switch (s.perk(Perk.SEED_BAG)) {
            case 1 -> give(player, Items.OAK_SAPLING, 4, Items.BONE_MEAL, 8);
            case 2 -> give(player, Items.OAK_SAPLING, 8, Items.BONE_MEAL, 24, Items.WHEAT_SEEDS, 16);
            case 3 -> give(player, Items.OAK_SAPLING, 16, Items.BONE_MEAL, 64, Items.WHEAT_SEEDS, 32, Items.CARROT, 8);
            default -> { }
        }
    }

    /** Gives alternating (item, count) pairs. */
    private static void give(ServerPlayer player, Object... pairs) {
        for (int i = 0; i < pairs.length; i += 2) {
            ItemStack stack = new ItemStack((ItemLike) pairs[i], (Integer) pairs[i + 1]);
            if (!player.getInventory().add(stack)) player.drop(stack, false);
        }
    }
}
