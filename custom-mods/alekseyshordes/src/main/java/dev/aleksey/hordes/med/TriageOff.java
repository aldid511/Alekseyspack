package dev.aleksey.hordes.med;

import dev.aleksey.hordes.AlekseysHordes;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * What is left of Triage with its body system off (see TriageBodyMixin): its medicines restore
 * vanilla hearts, and injuries saved before the switch are wiped when the player joins.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class TriageOff {
    /** Health points (half hearts) each Triage medicine restores. Kinds not listed do nothing. */
    private static final Map<String, Float> HEAL = Map.ofEntries(
            Map.entry("BANDAGE", 4f), Map.entry("TOURNIQUET", 2f), Map.entry("SPLINT", 4f),
            Map.entry("ANTISEPTIC", 2f), Map.entry("SALVE", 4f), Map.entry("PAINKILLER", 2f),
            Map.entry("MORPHINE", 4f), Map.entry("EPINEPHRINE", 4f), Map.entry("TRANSFUSION", 6f),
            Map.entry("MEDKIT", 12f), Map.entry("SURGERY", 16f));

    private TriageOff() {}

    static float heal(Enum<?> kind) {
        return HEAL.getOrDefault(kind.name(), 0f);
    }

    /** True if this medicine would give this player any health back. */
    static boolean useful(ServerPlayer p, Enum<?> kind) {
        return !p.isCreative() && heal(kind) > 0f && p.getHealth() < p.getMaxHealth();
    }

    // After Triage's own login handler, so the body the client gets last is the clean one.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !ModList.get().isLoaded("triage")) return;
        float health = p.getHealth();
        var src = p.createCommandSourceStack().withPermission(4).withSuppressedOutput();
        p.server.getCommands().performPrefixedCommand(src, "triage reset");
        p.setHealth(health); // a relog is not a free heal
    }
}
