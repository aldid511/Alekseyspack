package dev.aleksey.hordes.compat;

import com.mojang.logging.LogUtils;
import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.mining.MineLift;
import java.lang.reflect.Method;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.slf4j.Logger;

/**
 * The Immersive Engineering excavator is a quarry too: the hammer only forms it in the mining dimension. IE is only
 * known by name here, so our mod builds and runs without it.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class ExcavatorLock {
    private ExcavatorLock() {}

    private static final Logger LOG = LogUtils.getLogger();
    private static final String HANDLER = "blusunrize.immersiveengineering.api.multiblocks.MultiblockHandler$";

    @SubscribeEvent
    public static void onSetup(FMLCommonSetupEvent event) {
        if (!ModList.get().isLoaded("immersiveengineering")) return;
        try {
            Class<? extends Event> form = Class.forName(HANDLER + "MultiblockFormEvent").asSubclass(Event.class);
            Method multiblock = form.getMethod("getMultiblock");
            Method name = Class.forName(HANDLER + "IMultiblock").getMethod("getUniqueName");
            if (!ICancellableEvent.class.isAssignableFrom(form) || !PlayerEvent.class.isAssignableFrom(form)) {
                throw new NoSuchMethodException("the form event can't be cancelled or has no player");
            }
            listen(form, multiblock, name);
            LOG.info("Excavator lock active");
        } catch (ReflectiveOperationException e) {
            LOG.error("alekseyshordes: the excavator is not limited to the mining dimension: {}", e.toString());
        }
    }

    private static <T extends Event> void listen(Class<T> form, Method multiblock, Method name) {
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, form, e -> {
            Player p = ((PlayerEvent) e).getEntity();
            if (p.isCreative() || p.level().dimension() == MineLift.MINING) return;
            try {
                if (!name.invoke(multiblock.invoke(e)).toString().equals("immersiveengineering:excavator")) return;
            } catch (ReflectiveOperationException x) {
                return;
            }
            ((ICancellableEvent) e).setCanceled(true);
            if (!p.level().isClientSide()) {
                p.displayClientMessage(Component.translatable("message.alekseyshordes.quarry_locked").withStyle(ChatFormatting.RED), true);
            }
        });
    }
}
