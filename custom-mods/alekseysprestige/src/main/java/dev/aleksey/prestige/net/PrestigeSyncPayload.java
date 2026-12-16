package dev.aleksey.prestige.net;

import dev.aleksey.prestige.AlekseysPrestige;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: the player's own prestige numbers, for the HUD bar and the prestige window. */
public record PrestigeSyncPayload(long xp, long xpNeeded, int rank, long points, int pending,
                                  int highestTier, int currentTier, long earnedPreview, int[] perks)
        implements CustomPacketPayload {
    public static final Type<PrestigeSyncPayload> TYPE = new Type<>(AlekseysPrestige.id("sync"));

    public static final StreamCodec<ByteBuf, PrestigeSyncPayload> CODEC =
            StreamCodec.of(PrestigeSyncPayload::write, PrestigeSyncPayload::read);

    private static void write(ByteBuf buf, PrestigeSyncPayload p) {
        buf.writeLong(p.xp);
        buf.writeLong(p.xpNeeded);
        buf.writeInt(p.rank);
        buf.writeLong(p.points);
        buf.writeInt(p.pending);
        buf.writeInt(p.highestTier);
        buf.writeInt(p.currentTier);
        buf.writeLong(p.earnedPreview);
        buf.writeInt(p.perks.length);
        for (int level : p.perks) buf.writeInt(level);
    }

    private static PrestigeSyncPayload read(ByteBuf buf) {
        long xp = buf.readLong();
        long needed = buf.readLong();
        int rank = buf.readInt();
        long points = buf.readLong();
        int pending = buf.readInt();
        int highest = buf.readInt();
        int current = buf.readInt();
        long earned = buf.readLong();
        int[] perks = new int[buf.readInt()];
        for (int i = 0; i < perks.length; i++) perks[i] = buf.readInt();
        return new PrestigeSyncPayload(xp, needed, rank, points, pending, highest, current, earned, perks);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
