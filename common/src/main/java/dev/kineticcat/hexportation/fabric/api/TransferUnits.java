package dev.kineticcat.hexportation.fabric.api;

public final class TransferUnits {
    private TransferUnits() {}

    public static final int DROPLETS_PER_MILLIBUCKET = 81;

    public static long millibuckets(long droplets) {
        return droplets / DROPLETS_PER_MILLIBUCKET;
    }
}
