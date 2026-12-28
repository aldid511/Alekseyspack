package dev.aleksey.hordes.atlanta;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModRegistry;
import java.util.Map;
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
 * loot containers hold the pieces nobody has read yet. Reading one adds it to the map, for everybody in the world.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class MapPieces extends SavedData {
    public static final int SIDE = 4, COUNT = SIDE * SIDE, ALL = (1 << COUNT) - 1;
    /** Chance that a container of this pool holds a piece. My estimates, not played. */
    private static final Map<String, Double> CHANCE = Map.of("airdrop_crate", 1.0, "military_crate", 0.15, "filing_cabinet", 0.10,
            "rifle_case", 0.10, "gun_safe", 0.10, "duffel_bag", 0.08, "ammo_box", 0.05, "dresser", 0.04);
    private static final double SUPPLY_CRATE = 0.08;
    /** After this many of those containers without one, the next holds one. */
    private static final int PITY = 14;
    private static final String NAME = "alekseyshordes_map_pieces", KEY = "Piece";

    /** One bit per piece. */
    private int known;
    private int dry;

    public static MapPieces get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(MapPieces::new, MapPieces::load), NAME);
    }

    private static MapPieces load(CompoundTag tag, HolderLookup.Provider registries) {
        MapPieces m = new MapPieces();
        m.known = tag.getInt("Known") & ALL;
        m.dry = tag.getInt("Dry");
        return m;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("Known", known);
        tag.putInt("Dry", dry);
        return tag;
    }

    public int known() { return known; }

    public void set(MinecraftServer server, int mask) {
        known = mask & ALL;
        dry = 0;
        setDirty();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) send(p, false);
    }

    /** False if it was on the map already. */
    public boolean learn(MinecraftServer server, int piece) {
        if ((known & 1 << piece) != 0) return false;
        set(server, known | 1 << piece);
        return true;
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
        int missing = COUNT - Integer.bitCount(m.known);
        if (missing == 0) return ItemStack.EMPTY;
        m.setDirty();
        if (random.nextDouble() >= chance && ++m.dry <= PITY) return ItemStack.EMPTY;
        m.dry = 0;
        int nth = random.nextInt(missing);
        for (int i = 0; i < COUNT; i++) if ((m.known & 1 << i) == 0 && nth-- == 0) return stack(i);
        return ItemStack.EMPTY;
    }

    /** Sends the player what is on the map, and with open shows it. */
    public static void send(ServerPlayer player, boolean open) {
        if (player.connection == null || !player.connection.hasChannel(MapPayload.TYPE)) return;
        int mask = AtlantaSpawn.isAtlanta(player.server.overworld()) ? get(player.server).known : -1;
        PacketDistributor.sendToPlayer(player, new MapPayload(mask, open));
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) send(p, false);
    }
}
