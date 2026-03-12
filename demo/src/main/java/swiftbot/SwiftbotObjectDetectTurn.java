import swiftbot.*;

/**
 * Simple example that moves the SwiftBot forward and uses the ultrasound
 * sensor to detect objects. When an object is detected within a threshold
 * distance the bot will stop and turn right, then continue forward.
 */
public class SwiftbotObjectDetectTurn {
    static SwiftBotAPI swiftBot;

    public static void main(String[] args) throws InterruptedException {
        try {
            swiftBot = SwiftBotAPI.INSTANCE;
        } catch (Exception e) {
            System.out.println("I2C disabled or SwiftBot API not available.");
            System.exit(5);
        }

        System.out.println("Starting autonomous forward motion with object detection...");

        final int forwardSpeed = 60; // percent
        final int turnSpeed = 70; // percent for turning
        final int checkIntervalMs = 150; // how often to poll ultrasound
        final double thresholdCm = 20.0; // distance threshold in cm

        while (true) {
            try {
                // Move forward for a short bite so we can poll sensors regularly
                swiftBot.move(forwardSpeed, forwardSpeed, checkIntervalMs);

                // Read ultrasound distance
                double distance = swiftBot.useUltrasound();
                System.out.printf("Distance: %.2f cm\n", distance);

                if (distance > 0 && distance <= thresholdCm) {
                    System.out.println("Object detected nearby - executing right turn");

                    // Stop briefly
                    swiftBot.move(0, 0, 100);

                    // Turn right in-place: left wheel forwards, right wheel backwards
                    swiftBot.move(turnSpeed, -turnSpeed, 600);

                    // Small pause after turning before moving on
                    Thread.sleep(150);
                }
            } catch (Exception e) {
                System.out.println("Sensor or movement error: " + e.getMessage());
                e.printStackTrace();
                // short delay before retrying
                Thread.sleep(500);
            }
        }
    }
}
