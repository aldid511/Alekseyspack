package dev.aleksey.hordes.atlanta;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModRegistry;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The map of Atlanta comes in 16 pieces of 2,048 blocks, four by four, numbered row by row from the north west. Certain
 * loot containers hold the pieces nobody has read yet. Reading one uses it up and adds it to the reader's own map, so
 * each group has one map player.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class MapPieces extends SavedData {
    public static final int SIDE = 4, COUNT = SIDE * SIDE, ALL = (1 << COUNT) - 1;
    /** Chance that a container of this pool holds a piece. My estimates, not played. */
    private static final Map<String, Double> CHANCE = Map.of("airdrop_crate", 1.0, "military_crate", 0.15, "filing_cabinet", 0.10,
            "rifle_case", 0.10, "gun_safe", 0.10, "duffel_bag", 0.08, "ammo_box", 0.05, "dresser", 0.04, "locker", 0.08);
    private static final double SUPPLY_CRATE = 0.08;
    /** After this many of those containers without one, the next holds one. */
    private static final int PITY = 14;
    private static final String NAME = "alekseyshordes_map_pieces", KEY = "Piece";

    /** One bit per piece: what each player has read. */
    private final Map<UUID, Integer> players = new HashMap<>();
    /** The map everybody shared up to 0.7.78. A player without an entry of their own starts with it. */
    private int shared;
    private int dry;

    public static MapPieces get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(MapPieces::new, MapPieces::load), NAME);
    }

    private static MapPieces load(CompoundTag tag, HolderLookup.Provider registries) {
        MapPieces m = new MapPieces();
        m.read(tag);
        return m;
    }

    private void read(CompoundTag tag) {
        players.clear();
        shared = tag.getInt("Known") & ALL;
        CompoundTag each = tag.getCompound("Players");
        for (String id : each.getAllKeys()) players.put(UUID.fromString(id), each.getInt(id) & ALL);
        dry = tag.getInt("Dry");
    }

    /** Puts back what save() gave, after a test. */
    public void restore(MinecraftServer server, CompoundTag tag) {
        read(tag);
        setDirty();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) send(p, false);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("Known", shared);
        CompoundTag each = new CompoundTag();
        players.forEach((id, mask) -> each.putInt(id.toString(), mask));
        tag.put("Players", each);
        tag.putInt("Dry", dry);
        return tag;
    }

    public int known(UUID player) { return players.getOrDefault(player, shared); }

    /** The pieces anybody has read: containers stop holding these. */
    public int found() { return players.values().stream().reduce(shared, (a, b) -> a | b); }

    public void set(MinecraftServer server, UUID player, int mask) {
        players.put(player, mask & ALL);
        dry = 0;
        setDirty();
        ServerPlayer p = server.getPlayerList().getPlayer(player);
        if (p != null) send(p, false);
    }

    /** False if it was on that player's map already. */
    public boolean learn(MinecraftServer server, UUID player, int piece) {
        if ((known(player) & 1 << piece) != 0) return false;
        set(server, player, known(player) | 1 << piece);
        return true;
    }

    /** Nobody knows any piece. For the test commands. */
    public void forget(MinecraftServer server) {
        players.clear();
        shared = dry = 0;
        setDirty();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) send(p, false);
    }

    /** A, B, C, D from west to east, 1 to 4 from north to south. */
    public static String label(int piece) { return "" + (char) ('A' + piece % SIDE) + (piece / SIDE + 1); }

    public static ItemStack stack(int piece) {
        ItemStack s = new ItemStack(ModRegistry.MAP_PIECE.get());
        CompoundTag tag = new CompoundTag();
        tag.putInt(KEY, piece);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return s;
    }

    public static int piece(ItemStack stack) {
        return Math.floorMod(stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(KEY), COUNT);
    }

    /** The chance that a container of this pool holds a piece, 0 for most. */
    public static double chance(String table) { return table.startsWith("supply_crate_") ? SUPPLY_CRATE : CHANCE.getOrDefault(table, 0.0); }

    /** What a container being filled adds to its loot: usually nothing. */
    public static ItemStack offer(ServerLevel level, String table, RandomSource random) {
        double chance = chance(table);
        if (chance == 0 || level != level.getServer().overworld() || !AtlantaSpawn.isAtlanta(level)) return ItemStack.EMPTY;
        MapPieces m = get(level.getServer());
        int found = m.found(), missing = COUNT - Integer.bitCount(found);
        if (missing == 0) return ItemStack.EMPTY;
        m.setDirty();
        if (random.nextDouble() >= chance && ++m.dry <= PITY) return ItemStack.EMPTY;
        m.dry = 0;
        int nth = random.nextInt(missing);
        for (int i = 0; i < COUNT; i++) if ((found & 1 << i) == 0 && nth-- == 0) return stack(i);
        return ItemStack.EMPTY;
    }

    /** Sends the player what is on the map, and with open shows it. */
    public static void send(ServerPlayer player, boolean open) {
        if (player.connection == null || !player.connection.hasChannel(MapPayload.TYPE)) return;
        int mask = AtlantaSpawn.isAtlanta(player.server.overworld()) ? get(player.server).known(player.getUUID()) : -1;
        PacketDistributor.sendToPlayer(player, new MapPayload(mask, open));
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) send(p, false);
    }
}
