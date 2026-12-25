package dev.aleksey.hordes.story;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.defense.DefenseRegistry;
import dev.aleksey.hordes.director.DirectorConfig;
import dev.aleksey.hordes.director.HordeState;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * No Home Block is hardcore: from the first horde night on, a player who dies without a placed Home Block stays dead and
 * becomes a spectator. {@code /horde revive} brings them back in a world with cheats. Worlds from before the day 21
 * calendar never switch this on by themselves ({@link HordeState#story}), and creative players are exempt.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class Hardcore {
    private Hardcore() {}

    /** A horde night starts by the calendar: from now on it counts. */
    public static void begin(HordeState st) {
        if (!st.story || st.hardcore || !DirectorConfig.homelessHardcore()) return;
        st.hardcore = true;
        st.touch();
    }

    /** Whether a Home Block stands for this player: their own or their team's. Players on no team share every Home Block. */
    public static boolean sheltered(ServerPlayer player) {
        PlayerTeam team = player.getTeam();
        for (DefenseRegistry.Entry e : DefenseRegistry.get(player.server).entries()) {
            if (!e.kind().isHome() || e.owner().equals(DefenseRegistry.TEST_OWNER)) continue;
            if (team == null || e.owner().equals(player.getUUID()) || team == teamOf(player.server, e.owner())) return true;
        }
        return false;
    }

    private static PlayerTeam teamOf(MinecraftServer server, UUID id) {
        var cache = server.getProfileCache();
        return cache == null ? null : cache.get(id).map(p -> server.getScoreboard().getPlayersTeam(p.getName())).orElse(null);
    }

    /** Would dying now be the end for this player? */
    public static boolean deathIsFinal(ServerPlayer player) {
        return HordeState.get(player.server).hardcore && DirectorConfig.homelessHardcore()
                && !player.isCreative() && !player.isSpectator() && !sheltered(player);
    }

    /** Tells everybody without a Home Block that the next death is the last one. */
    public static void warnHomeless(MinecraftServer server, HordeState st) {
        if (!st.hardcore) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (deathIsFinal(p)) warn(p);
    }

    private static void warn(ServerPlayer p) {
        p.sendSystemMessage(Component.translatable("message.alekseyshordes.homeless").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && !DefenseRegistry.get(p.server).hasLost(p.getUUID()) && deathIsFinal(p)) warn(p);
    }

    /** Last, so a death that something else called off does not count. {@code Respawn} makes them a spectator. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !deathIsFinal(p)) return;
        DefenseRegistry.get(p.server).markLost(p.getUUID());
        p.server.getPlayerList().broadcastSystemMessage(Component.translatable("message.alekseyshordes.final_death", p.getDisplayName())
                .withStyle(ChatFormatting.DARK_RED), false);
    }
}
