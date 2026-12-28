package dev.aleksey.hordes.compat.top;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.breach.BlockDamage;
import dev.aleksey.hordes.breach.BlockHealth;
import java.util.function.Function;
import mcjty.theoneprobe.api.IProbeHitData;
import mcjty.theoneprobe.api.IProbeInfo;
import mcjty.theoneprobe.api.IProbeInfoProvider;
import mcjty.theoneprobe.api.ITheOneProbe;
import mcjty.theoneprobe.api.ProbeMode;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Adds a "Block HP 340 / 400" line to The One Probe's block popup. Runs on the server, where damage is known. */
public class BlockHpProbe implements Function<ITheOneProbe, Void>, IProbeInfoProvider {
    @Override
    public Void apply(ITheOneProbe probe) {
        probe.registerProvider(this);
        return null;
    }

    @Override
    public ResourceLocation getID() {
        return AlekseysHordes.id("block_hp");
    }

    @Override
    public void addProbeInfo(ProbeMode mode, IProbeInfo info, Player player, Level world, BlockState state, IProbeHitData data) {
        if (!(world instanceof ServerLevel level)) return;
        int max = BlockHealth.INSTANCE.hp(state);
        if (max <= 0) return;
        int left = BlockDamage.remaining(level, data.getPos());
        float f = left / (float) max;
        ChatFormatting color = f > 0.6f ? ChatFormatting.GREEN : f > 0.3f ? ChatFormatting.YELLOW : ChatFormatting.RED;
        info.mcText(Component.literal("Block HP " + left + " / " + max).withStyle(color));
    }
}
