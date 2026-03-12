import swiftbot.SwiftBotAPI;

/**
 * Simple ObjectDetector: drives in short bursts and stops when ultrasound
 * reports an object closer than the configured threshold (default 15 cm).
 *
 * Usage:
 *   ObjectDetector det = new ObjectDetector(SwiftBotAPI.INSTANCE);
 *   det.driveAndStopAt15();
 */
public class ObjectDetector {

    private SwiftBotAPI swiftBot;
    // Calibrated speeds (restored): left and right defaults
    private final int baseLeftSpeed = 55;
    private final int baseRightSpeed = 65;
    // Default correction left at zero so manual tuning via CLI won't be applied unexpectedly
    private int steeringCorrection = 0; // positive -> increase left, decrease right
    private final int burstMs = 400;

    public ObjectDetector(SwiftBotAPI swiftBot) {
        this.swiftBot = swiftBot;
    }

    /**
     * Adjust steering correction. Positive values make the left wheel faster
     * and the right wheel slower (useful to correct rightward drift).
     */
    public void setSteeringCorrection(int correction) {
        this.steeringCorrection = correction;
    }

    /**
     * Drive forward in short bursts and stop when an object is detected
     * closer than the given stopDistanceCm (uses ultrasound).
     */
    public void driveUntilDistance(double stopDistanceCm) {
        System.out.println("Starting ObjectDetector: stopping at " + stopDistanceCm + " cm");
        try {
            while (true) {
                try {   
                    double distance = this.swiftBot.useUltrasound();
                    System.out.println("Distance: " + distance + " cm");
                    if (distance > 0 && distance < stopDistanceCm) {
                        System.out.println("Object within " + stopDistanceCm + "cm — stopping.");
                        this.swiftBot.stopMove();
                        try { this.swiftBot.fillUnderlights(new int[]{255,0,0}); } catch (Exception ignored) {}
                        break;
                    }
                } catch (Exception e) {
                    System.out.println("Ultrasound error (ignored): " + e.getMessage());
                }

                // Drive forward a short burst and then check again
                try { this.swiftBot.fillUnderlights(new int[]{0,255,0}); } catch (Exception ignored) {}
                int left = clamp(baseLeftSpeed + steeringCorrection, -100, 100);
                int right = clamp(baseRightSpeed - steeringCorrection, -100, 100);
                try {
                    this.swiftBot.move(left, right, burstMs);
                    this.swiftBot.stopMove();
                } catch (Exception e) {
                    System.out.println("Drive error: " + e.getMessage());
                    this.swiftBot.stopMove();
                }

                Thread.sleep(200); // brief pause before next measurement
            }
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            System.out.println("ObjectDetector interrupted");
            try { this.swiftBot.stopMove(); } catch (Exception ignored) {}
        }
        System.out.println("ObjectDetector finished.");
    }

    private int clamp(int v, int min, int max) {
        if (v < min) return min;
        if (v > max) return max;
        return v;
    }

    /** Convenience method: stop at 15 cm. */
    public void driveAndStopAt15() {
        driveUntilDistance(15.0);
    }

    /**
     * Standalone entrypoint for quick testing. Attempts to obtain the
     * `SwiftBotAPI.INSTANCE` and runs `driveAndStopAt15()`.
     */
    public static void main(String[] args) {
        SwiftBotAPI swiftBot;
        try {
            swiftBot = SwiftBotAPI.INSTANCE;
        } catch (Exception e) {
            System.out.println("Could not access SwiftBotAPI: " + e.getMessage());
            System.out.println("Make sure the SwiftBot hardware or simulator is available and try running Main instead.");
            return;
        }

        ObjectDetector det = new ObjectDetector(swiftBot);
        // optional first arg: steering correction integer (positive corrects right drift)
        if (args.length > 0) {
            try {
                int corr = Integer.parseInt(args[0]);
                det.setSteeringCorrection(corr);
                System.out.println("Applied steering correction: " + corr);
            } catch (NumberFormatException nfe) {
                System.out.println("Invalid correction value: " + args[0]);
            }
        }
        det.driveAndStopAt15();
    }
}
