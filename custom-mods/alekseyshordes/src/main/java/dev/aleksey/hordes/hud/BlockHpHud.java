package dev.aleksey.hordes.hud;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.breach.BlockDamage;
import dev.aleksey.hordes.breach.BlockHealth;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Tells each player the hit points of the block they look at (the client shows them under the crosshair). */
public final class BlockHpHud {
    private static final Map<UUID, int[]> LAST = new HashMap<>();

    private BlockHpHud() {}

    @EventBusSubscriber(modid = AlekseysHordes.MODID)
    public static final class Server {
        @SubscribeEvent
        public static void onTick(PlayerTickEvent.Post event) {
            if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 5 != 0) return;
            int left = 0, max = 0;
            HitResult hit = p.pick(6.0, 1.0f, false);
            if (hit instanceof BlockHitResult bhr && hit.getType() == HitResult.Type.BLOCK && p.level() instanceof ServerLevel level) {
                var pos = bhr.getBlockPos();
                int hp = BlockHealth.INSTANCE.hp(level.getBlockState(pos));
                if (hp > 0) {
                    max = hp;
                    left = BlockDamage.remaining(level, pos);
                }
            }
            int[] last = LAST.get(p.getUUID());
            if (last != null && last[0] == left && last[1] == max) return;
            LAST.put(p.getUUID(), new int[] {left, max});
            PacketDistributor.sendToPlayer(p, new BlockHpPayload(left, max));
        }
    }

    @EventBusSubscriber(modid = AlekseysHordes.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").optional().playToClient(BlockHpPayload.TYPE, BlockHpPayload.CODEC,
                    (payload, context) -> context.enqueueWork(() -> HudState.updateBlockHp(payload)));
        }
    }
}
