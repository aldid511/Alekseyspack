package dev.aleksey.hordes.mining;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModRegistry;
import dev.aleksey.hordes.director.HordeState;
import dev.aleksey.hordes.director.NightPlan;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * The Mine Lift: right-click travels to the mining dimension (solid rock full of ore, no caves, no monsters) and back.
 * It works once the seven campaign weeks are survived. Quarry machines (tag alekseyshordes:quarries) can only be
 * placed in that dimension.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public class MineLift extends Block {
    public static final ResourceKey<Level> MINING = ResourceKey.create(Registries.DIMENSION, AlekseysHordes.id("mining"));
    public static final TagKey<Block> QUARRIES = TagKey.create(Registries.BLOCK, AlekseysHordes.id("quarries"));
    /** Persistent data key on the player: where they entered from. */
    private static final String HOME = "ah_lift_home";

    public MineLift(Properties props) { super(props); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel here)) return InteractionResult.SUCCESS;
        if (here.dimension() == MINING) up(sp); else down(sp, here, pos);
        return InteractionResult.CONSUME;
    }

    private static void down(ServerPlayer p, ServerLevel from, BlockPos lift) {
        if (!p.isCreative() && !NightPlan.isEndless(HordeState.get(p.server).week)) {
            p.displayClientMessage(Component.translatable("message.alekseyshordes.lift_locked", NightPlan.CAMPAIGN_WEEKS)
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        ServerLevel mine = p.server.getLevel(MINING);
        if (mine == null) return;
        CompoundTag home = new CompoundTag();
        home.putString("dim", from.dimension().location().toString());
        home.putDouble("x", p.getX());
        home.putDouble("y", p.getY());
        home.putDouble("z", p.getZ());
        p.getPersistentData().put(HOME, home);
        BlockPos top = surface(mine, lift);
        if (!mine.getBlockState(top.below()).is(ModRegistry.MINE_LIFT.get())) {
            if (mine.getBlockState(top).canBeReplaced()) mine.setBlock(top, ModRegistry.MINE_LIFT.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        BlockPos stand = surface(mine, lift.east());
        travel(p, mine, stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
    }

    private static void up(ServerPlayer p) {
        CompoundTag home = p.getPersistentData().getCompound(HOME);
        ServerLevel to = home.contains("dim") ? p.server.getLevel(ResourceKey.create(Registries.DIMENSION,
                net.minecraft.resources.ResourceLocation.parse(home.getString("dim")))) : null;
        if (to != null) {
            travel(p, to, home.getDouble("x"), home.getDouble("y"), home.getDouble("z"));
            return;
        }
        ServerLevel over = p.server.overworld();
        BlockPos spawn = surface(over, over.getSharedSpawnPos());
        travel(p, over, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5);
    }

    private static BlockPos surface(ServerLevel level, BlockPos pos) {
        level.getChunk(pos.getX() >> 4, pos.getZ() >> 4); // generate it first, or the height reads as the world bottom
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, pos);
    }

    private static void travel(ServerPlayer p, ServerLevel to, double x, double y, double z) {
        p.teleportTo(to, x, y, z, p.getYRot(), p.getXRot());
        to.playSound(null, p.blockPosition(), SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 1.0f, 0.5f);
    }

    /** Automated mining only runs in the mining dimension. */
    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!event.getPlacedBlock().is(QUARRIES) || !(event.getLevel() instanceof ServerLevel level) || level.dimension() == MINING) return;
        if (event.getEntity() instanceof Player p) {
            if (p.isCreative()) return;
            p.displayClientMessage(Component.translatable("message.alekseyshordes.quarry_locked").withStyle(ChatFormatting.RED), true);
        }
        event.setCanceled(true);
    }
}
