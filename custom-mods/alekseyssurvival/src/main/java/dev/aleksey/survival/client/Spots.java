package dev.aleksey.survival.client;

/** Screens of ours that can say where something of theirs is, such as "place top" or "bag 6 0 0": for the pictures test. */
public interface Spots {
    int[] spot(String[] what);
}
