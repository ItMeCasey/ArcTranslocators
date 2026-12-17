package com.itmecasey.arctranslocators;

/** How fast, how much and how far an Import plate moves things, by its upgrades. */
public final class Rates {
    public static final int MAX_SPEED = 4;
    public static final int MAX_CAPACITY = 4;
    public static final int MAX_RANGE = 2;

    private static final int[] INTERVALS = {20, 10, 5, 2, 1};
    private static final int[] ITEM_BATCH = {1, 4, 16, 32, 64};
    private static final int[] FLUID_BATCH = {250, 1000, 2000, 4000, 8000};
    private static final int[] FLUID_BUFFER = {4000, 8000, 16000, 32000, 64000};
    private static final int[] POWER_BASE = {250, 1000, 4000, 16000, 64000};
    private static final int[] POWER_BUFFER = {10_000, 40_000, 160_000, 640_000, 2_560_000};
    private static final int[] RANGES = {3, 5, 8};

    private Rates() {
    }

    private static int level(int value, int max) {
        return Math.max(0, Math.min(value, max));
    }

    /** Ticks between operations. */
    public static int interval(Kind kind, int speed) {
        return kind == Kind.POWER ? 1 : INTERVALS[level(speed, MAX_SPEED)];
    }

    /** The most one operation moves: items, mB or FE. */
    public static int batch(Kind kind, int speed, int capacity) {
        int cap = level(capacity, MAX_CAPACITY);
        return switch (kind) {
            case ITEM -> ITEM_BATCH[cap];
            case FLUID -> FLUID_BATCH[cap];
            case POWER -> POWER_BASE[cap] << level(speed, MAX_SPEED);
        };
    }

    public static int buffer(Kind kind, int capacity) {
        int cap = level(capacity, MAX_CAPACITY);
        return switch (kind) {
            case ITEM -> 64;
            case FLUID -> FLUID_BUFFER[cap];
            case POWER -> POWER_BUFFER[cap];
        };
    }

    public static int range(int upgrades) {
        return RANGES[level(upgrades, MAX_RANGE)];
    }

    public static boolean inRange(int dx, int dy, int dz, int upgrades) {
        int range = range(upgrades);
        return dx * dx + dy * dy + dz * dz <= range * range;
    }
}
