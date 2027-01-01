package noppes.npcs.rework.smart;

/** Harry uses the ship's actual wheel. A pivot needs rudder without the brake,
 * which would damp the turn as well as the forward speed. */
final class FreightHelm {
    private int pivot;
    private double lastX, lastZ;

    void start(double x, double z) {
        pivot = 0;
        lastX = x;
        lastZ = z;
    }

    // Sampled alongside the fleet's 100-tick distance check. A stationary turn is progress.
    boolean turned(double x, double z) {
        double degrees = Math.toDegrees(Math.atan2(lastX * z - lastZ * x, lastX * x + lastZ * z));
        lastX = x;
        lastZ = z;
        return Math.abs(degrees) >= 1;
    }

    double[] drive(double error, double speed, double rate, double max, double ahead) {
        double off = Math.abs(error);
        if (off > 45 && pivot == 0) { pivot = error < 0 ? -1 : 1; }
        if (off < 14) { pivot = 0; }
        // Keep the chosen side through wraparound and the last of the hull's reverse drift.
        if (off > 170) { error = pivot * off; }
        double wheel = SeaWay.wheel(error, rate, max);
        if (speed < -0.0001) { wheel = -wheel; }
        if (pivot != 0) {
            if (Math.abs(speed) > 0.06) { return new double[] {0, 0, 1}; }
            return new double[] {0, wheel, 0};
        }
        return new double[] {off > 22 ? Math.min(ahead, 0.35) : ahead, wheel, 0};
    }
}
