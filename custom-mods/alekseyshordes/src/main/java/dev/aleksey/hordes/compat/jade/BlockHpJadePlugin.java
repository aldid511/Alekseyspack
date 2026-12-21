package dev.aleksey.hordes.compat.jade;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.breach.BlockDamage;
import dev.aleksey.hordes.breach.BlockHealth;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/** Adds a "Block HP 340 / 400" line to Jade's block tooltip (the popup at the top of the screen). */
@WailaPlugin
public class BlockHpJadePlugin implements IWailaPlugin {
    private static final ResourceLocation UID = AlekseysHordes.id("block_hp");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Data.INSTANCE, Block.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Component_.INSTANCE, Block.class);
    }

    /** Server side: the block's full and remaining hit points (damage is only known on the server). */
    public enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getLevel() instanceof ServerLevel level)) return;
            var pos = accessor.getPosition();
            int hp = BlockHealth.INSTANCE.hp(level.getBlockState(pos));
            if (hp <= 0) return;
            data.putInt("ah_hp_max", hp);
            data.putInt("ah_hp_left", BlockDamage.remaining(level, pos));
        }

        @Override
        public ResourceLocation getUid() { return UID; }
    }

    /** Client side: draws the line from the data the server sent. */
    public enum Component_ implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            int max = data.getInt("ah_hp_max");
            if (max <= 0) return;
            int left = data.getInt("ah_hp_left");
            float f = left / (float) max;
            net.minecraft.ChatFormatting color = f > 0.6f ? net.minecraft.ChatFormatting.GREEN : f > 0.3f ? net.minecraft.ChatFormatting.YELLOW : net.minecraft.ChatFormatting.RED;
            tooltip.add(Component.literal("Block HP " + left + " / " + max).withStyle(color));
        }

        @Override
        public ResourceLocation getUid() { return UID; }
    }
}
