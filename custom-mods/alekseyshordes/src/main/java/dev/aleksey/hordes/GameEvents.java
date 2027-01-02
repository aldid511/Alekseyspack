package dev.aleksey.hordes;

import dev.aleksey.hordes.command.DefenseCommands;
import dev.aleksey.hordes.defense.DefenseKind;
import dev.aleksey.hordes.defense.DefenseRegistry;
import dev.aleksey.hordes.defense.HomeRules;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class GameEvents {
    private static final String GOT_HOME_BLOCK = "alekseyshordes_got_home_block";

    private GameEvents() {}

    /** Every player gets one Home Block on first join; players who lost stay spectators. */
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        DefenseRegistry reg = DefenseRegistry.get(player.server);
        if (reg.hasLost(player.getUUID())) {
            DefenseRegistry.applyLoss(player);
            return;
        }
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!persisted.getBoolean(GOT_HOME_BLOCK)) {
            ItemStack home = new ItemStack(ModRegistry.DEFENSE_ITEMS.get(DefenseKind.HOME).get());
            HomeRules.give(player, home);
            persisted.putBoolean(GOT_HOME_BLOCK, true);
            player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        }
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        DefenseCommands.register(event.getDispatcher());
        dev.aleksey.hordes.command.KitCommand.register(event.getDispatcher());
        dev.aleksey.hordes.command.TestCommand.register(event.getDispatcher());
        dev.aleksey.hordes.command.DenCommand.register(event.getDispatcher());
        dev.aleksey.hordes.command.SleepCommand.register(event.getDispatcher());
        dev.aleksey.hordes.command.SwarmCommand.register(event.getDispatcher());
        dev.aleksey.hordes.command.HordeCommand.register(event.getDispatcher());
        dev.aleksey.hordes.command.VillageCommand.register(event.getDispatcher());
        dev.aleksey.hordes.command.ShowcaseCommand.register(event.getDispatcher());
        dev.aleksey.hordes.command.MapCommand.register(event.getDispatcher());
        dev.aleksey.hordes.hotzone.HotZoneServerCommand.register(event.getDispatcher());
    }
}
