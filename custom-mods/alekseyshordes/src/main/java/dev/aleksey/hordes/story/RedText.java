package dev.aleksey.hordes.story;

import dev.aleksey.hordes.AlekseysHordes;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Red text above the hotbar that stays for about seven seconds; the game's own message fades after three. */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class RedText {
    private static final int EVERY = 40, TIMES = 3;

    private record Shown(String key, int left) {}
    private static final Map<UUID, Shown> SHOWN = new HashMap<>();

    private RedText() {}

    static void show(ServerPlayer player, String key) {
        send(player, key);
        SHOWN.put(player.getUUID(), new Shown(key, TIMES - 1));
    }

    private static void send(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.RED), true);
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        if (SHOWN.isEmpty() || event.getServer().getTickCount() % EVERY != 0) return;
        SHOWN.replaceAll((id, s) -> {
            ServerPlayer p = event.getServer().getPlayerList().getPlayer(id);
            if (p != null) send(p, s.key());
            return new Shown(s.key(), s.left() - 1);
        });
        SHOWN.values().removeIf(s -> s.left() <= 0);
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) { SHOWN.clear(); }
}
