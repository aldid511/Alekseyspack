package dev.aleksey.hordes.hud;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.defense.DefenseBlockEntity;
import dev.aleksey.hordes.defense.DefenseKind;
import dev.aleksey.hordes.defense.DefenseRegistry;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Keeps each player's HUD up to date: a health panel for their Home Block and refractories,
 * and an "under attack" alert when one of them is hit (at most once every 10 seconds per block).
 */
public final class DefenseHud {
    private static final int UPDATE_TICKS = 10;
    private static final int ATTACK_FLAG_TICKS = 60;
    private static final int ALERT_COOLDOWN_TICKS = 200;

    /** Last known health per defense block, for blocks in unloaded chunks. */
    private static final Map<Long, Integer> lastHealth = new HashMap<>();
    /** Game time of the last hit per defense block. */
    private static final Map<Long, Long> lastHit = new HashMap<>();
    /** Game time of the last alert per defense block. */
    private static final Map<Long, Long> lastAlert = new HashMap<>();
    /** Alerts waiting to go out with the next update, per owner. */
    private static final Map<UUID, String> pendingAlert = new HashMap<>();
    /** Last panel sent per player, to only send changes. */
    private static final Map<UUID, List<DefenseStatusPayload.Line>> lastSent = new HashMap<>();

    private DefenseHud() {}

    /** Called by a defense block entity whenever it takes damage. */
    public static void onDamaged(ServerLevel level, BlockPos pos, UUID owner, DefenseKind kind, int health) {
        long key = pos.asLong();
        long now = level.getGameTime();
        lastHealth.put(key, health);
        lastHit.put(key, now);
        Long alerted = lastAlert.get(key);
        if (owner != null && (alerted == null || now - alerted >= ALERT_COOLDOWN_TICKS)) {
            lastAlert.put(key, now);
            pendingAlert.put(owner, kind.id());
        }
    }

    public static void onHealthChanged(BlockPos pos, int health) {
        lastHealth.put(pos.asLong(), health);
    }

    @EventBusSubscriber(modid = AlekseysHordes.MODID)
    public static final class GameEvents {
        @SubscribeEvent
        public static void onTick(ServerTickEvent.Post event) {
            MinecraftServer server = event.getServer();
            long now = server.overworld().getGameTime();
            if (now % UPDATE_TICKS != 0 && pendingAlert.isEmpty()) return;
            DefenseRegistry registry = DefenseRegistry.get(server);
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                UUID id = player.getUUID();
                List<DefenseStatusPayload.Line> lines = new ArrayList<>();
                registry.ownedBy(id).stream()
                        .sorted(Comparator.comparingInt(e -> e.kind().ordinal()))
                        .forEach(e -> {
                            long key = e.pos().asLong();
                            int health = lastHealth.getOrDefault(key, e.kind().maxHealth());
                            ServerLevel level = server.getLevel(e.dimension());
                            if (level != null && level.isLoaded(e.pos())
                                    && level.getBlockEntity(e.pos()) instanceof DefenseBlockEntity be) {
                                health = be.health();
                                lastHealth.put(key, health);
                            }
                            Long hit = lastHit.get(key);
                            boolean attacked = hit != null && now - hit < ATTACK_FLAG_TICKS;
                            lines.add(new DefenseStatusPayload.Line(e.kind().id(), health, e.kind().maxHealth(), attacked));
                        });
                String alert = pendingAlert.remove(id);
                if (alert == null && lines.equals(lastSent.get(id))) continue;
                lastSent.put(id, lines);
                PacketDistributor.sendToPlayer(player, new DefenseStatusPayload(lines, alert == null ? "" : alert));
            }
            pendingAlert.clear();
        }
    }

    @EventBusSubscriber(modid = AlekseysHordes.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").optional().playToClient(DefenseStatusPayload.TYPE, DefenseStatusPayload.CODEC,
                    (payload, context) -> context.enqueueWork(() -> HudState.update(payload)));
            event.registrar("1").optional().playToClient(HordeStatusPayload.TYPE, HordeStatusPayload.CODEC,
                    (payload, context) -> context.enqueueWork(() -> HudState.updateHorde(payload)));
            event.registrar("1").optional().playToClient(StressPayload.TYPE, StressPayload.CODEC,
                    (payload, context) -> context.enqueueWork(() -> HudState.updateStress(payload)));
        }
    }
}
