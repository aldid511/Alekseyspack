package dev.aleksey.survival.world;

/** A mob whose model has its own way of falling over. The others are tipped on their side, as Minecraft does. */
public interface LiesDown {
    /** Client side, on a model that is only drawn: play the fall, or lie there already. */
    void lieDown(boolean already);
}
