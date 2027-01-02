package dev.aleksey.hordes.hotzone;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/**
 * Posted on the game event bus once, the moment the last zombie of a hot zone dies. This is where its portal opens:
 * {@link HotZone#portalSpot()}. After a restart, ask {@link HotZone#cleared()} instead.
 */
public final class HotZoneClearedEvent extends Event {
    public final ServerLevel level;
    public final HotZone zone;

    HotZoneClearedEvent(ServerLevel level, HotZone zone) {
        this.level = level;
        this.zone = zone;
    }
}
