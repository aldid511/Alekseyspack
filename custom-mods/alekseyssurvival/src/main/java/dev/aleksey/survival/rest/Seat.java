package dev.aleksey.survival.rest;

import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.body.Body;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * What you sit on: nothing to see, gone when you get up. An empty hand on a chair, stair or slab, or the Sit key on the
 * ground. Moving, jumping (client.Keys) and being hit stand you up.
 */
public class Seat extends Entity {
    private static final TagKey<Block> SEATS = TagKey.create(Registries.BLOCK, AlekseysSurvival.id("seats"));
    private static final double REACH = 3.5;
    /** Where the player stood before. */
    private Vec3 back;

    public Seat(EntityType<? extends Seat> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public void tick() {
        if (level().isClientSide()) return;
        if (getPassengers().isEmpty() || level().getBlockState(blockPosition().below()).isAir() && level().getBlockState(blockPosition()).isAir()) discard();
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) { return Vec3.ZERO; }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) { return back != null ? back : position().add(0, 0.1, 0); }

    private static boolean sit(ServerPlayer p, Vec3 at) {
        if (p.isPassenger() || Body.of(p).down() || p.isSpectator()) return false;
        Seat seat = new Seat(AlekseysSurvival.SEAT.get(), p.level());
        seat.back = p.position();
        seat.setPos(at);
        p.level().addFreshEntity(seat);
        return p.startRiding(seat, true);
    }

    public static void onGround(ServerPlayer p) {
        if (p.getVehicle() instanceof Seat) p.stopRiding();
        else if (p.onGround()) sit(p, p.position());
    }

    private static boolean seat(BlockState state) {
        if (!state.is(SEATS)) return false;
        if (state.hasProperty(StairBlock.HALF)) return state.getValue(StairBlock.HALF) == Half.BOTTOM;
        return !state.hasProperty(SlabBlock.TYPE) || state.getValue(SlabBlock.TYPE) == SlabType.BOTTOM;
    }

    /** From the client: the Sit key. */
    public record SitDown() implements CustomPacketPayload {
        public static final Type<SitDown> TYPE = new Type<>(AlekseysSurvival.id("sit"));
        public static final StreamCodec<ByteBuf, SitDown> CODEC = StreamCodec.unit(new SitDown());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    @EventBusSubscriber(modid = AlekseysSurvival.MODID)
    public static final class Events {
        @SubscribeEvent
        public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
            var p = event.getEntity();
            BlockPos pos = event.getPos();
            Level level = event.getLevel();
            if (event.getHand() != InteractionHand.MAIN_HAND || !p.getMainHandItem().isEmpty() || !p.getOffhandItem().isEmpty()
                    || p.isShiftKeyDown() || p.isPassenger() || !seat(level.getBlockState(pos))) return;
            Vec3 top = Vec3.atBottomCenterOf(pos).add(0, 0.5, 0);
            if (top.distanceTo(p.position()) > REACH || !level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                    || !level.getEntitiesOfClass(Seat.class, new net.minecraft.world.phys.AABB(pos)).isEmpty()) return;
            if (p instanceof ServerPlayer sp && !sit(sp, top)) return;
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }

        @SubscribeEvent
        public static void onHurt(LivingDamageEvent.Post event) {
            if (event.getEntity().getVehicle() instanceof Seat) event.getEntity().stopRiding();
        }
    }
}
