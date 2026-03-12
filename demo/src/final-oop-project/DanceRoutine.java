import swiftbot.SwiftBotAPI;

/**
 * DanceRoutine handles all of the robot's dance-related behaviour.
 *
 * It converts number values (hex, octal, decimal, binary) into motor speeds,
 * LED colours, and move durations — then uses those to drive the robot through
 * a sequence of moves read from a binary string.
 */
public class DanceRoutine {

    // The SwiftBot API is stored here so the whole class can use it to control the robot
    private SwiftBotAPI swiftBot;

    /**
     * Constructor — receives the SwiftBot instance from Main and stores it.
     * This class cannot work without a valid SwiftBot reference.
     */
    public DanceRoutine(SwiftBotAPI swiftBot) {
        this.swiftBot = swiftBot;
    }

    /**
     * Converts an octal string into a usable motor speed between 50 and 100.
     *
     * - If the value is below 50, 50 is added so the robot actually moves.
     * - If it exceeds 100, it is capped at 100 to stay within a safe range.
     * - If the input is null or not a number, a default speed of 50 is returned.
     */
    public static int calculateSpeedFromOctalString(String octalString) {
        // Null input means we have nothing to work with, so use the default speed
        if (octalString == null) return 50;

        int parsed;
        try {
            parsed = Integer.parseInt(octalString.trim());
        } catch (NumberFormatException e) {
            // The string wasn't a valid number, fall back to the default speed
            return 50;
        }

        // Speed must be at least 50 or the motors won't spin
        if (parsed < 50) parsed += 50;

        // Speed must not exceed 100 — the robot's maximum safe value
        if (parsed > 100) {
            parsed = 100;
            System.out.println("[CAPPED FOR SAFETY] Speed exceeded maximum limit and was capped at 100.");
        }
        return parsed;
    }

    /**
     * Calculates the three LED colour channels (red, green, blue) from a decimal number.
     *
     * Each channel is derived differently so the colour changes meaningfully with the input:
     * - Red   = the decimal value directly
     * - Green = a scaled remainder to give variation
     * - Blue  = whichever of red or green is larger
     * All values are clamped to 255 because that is the maximum brightness for each channel.
     */
    public static int[] calculateLEDColours(int decimal) {
        int red   = decimal;
        int green = (decimal % 80) * 3;
        int blue  = Math.max(red, green); // blue mirrors the dominant colour channel

        // Clamp each channel so it stays within the valid 0–255 range
        if (red   > 255) red   = 255;
        if (green > 255) green = 255;
        if (blue  > 255) blue  = 255;

        return new int[] { red, green, blue };
    }

    /**
     * Decides how long each dance move should last based on the hex string's length.
     *
     * A 2-character hex code (e.g. "FF") produces a snappier 250 ms move.
     * A 1-character hex code (e.g. "A") produces a slower 500 ms move.
     * This makes longer hex values result in faster, shorter movements.
     */
    public static long calculateDurationFromHex(String hex) {
        if (hex == null) return 500L; // nothing to check, use the default duration
        if (hex.trim().length() == 2) return 250L; // 2-char hex → short, fast move
        return 500L; // 1-char hex → longer move
    }

    /**
     * Prints a summary table to the console before each dance move is performed.
     *
     * This shows how the original hex input was converted into each number format,
     * and what speed and LED colour the program calculated from those values.
     * Useful for verifying that the conversion pipeline is working correctly.
     */
    public static void printPreDanceSummary(String hex, String octal, int decimal,
                                             String binary, int speed, int[] rgb) {
        // Safely read each colour channel — default to 0 if the array is too short
        int red   = (rgb != null && rgb.length > 0) ? rgb[0] : 0;
        int green = (rgb != null && rgb.length > 1) ? rgb[1] : 0;
        int blue  = (rgb != null && rgb.length > 2) ? rgb[2] : 0;

        System.out.println("\n--- Verification Pipeline ---");
        System.out.println("Original Hexadecimal: " + hex);
        System.out.println("-> Decimal Conversion: " + decimal);
        System.out.println("-> Octal Conversion: " + octal);
        System.out.println("-> Binary Conversion: " + binary);
        System.out.println("Parameter -> Speed: " + speed);
        System.out.println("Parameter -> LED RGB: (Red " + red + ", Green " + green + ", Blue " + blue + ")");
        System.out.println("-----------------------------");
    }

    /**
     * Runs the dance sequence by reading the binary string from right to left.
     *
     * Each digit maps to a specific robot move:
     *   '0' → spin in place (left motor forward, right motor backward)
     *   '1' → move forward, but first check the ultrasound sensor for obstacles
     *
     * If an obstacle is closer than 15 cm, the robot turns right instead of going forward.
     * A short 200 ms pause is added between every move so the robot doesn't rush.
     */
    public void executeDanceSequence(String binary, int speed, long duration) {
        if (binary == null) return; // nothing to execute if there is no binary string

        // Track whether an ultrasound error has already been reported to avoid repetitive messages
        boolean ultrasoundFailedLogged = false;

        // Read digits from right to left — the least significant bit drives the first move
        for (int i = binary.length() - 1; i >= 0; i--) {
            char step = binary.charAt(i);

            if (step == '0') {
                // '0' means spin: left wheel goes forward, right wheel goes backward
                System.out.println("Digit '0' -> SPINNING");
                try {
                    this.swiftBot.move(speed, -speed, (int) duration);
                } catch (Exception e) {
                    System.out.println("ERROR: failed to execute spin move: " + e.getMessage());
                }

            } else if (step == '1') {
                // '1' means move forward, but only if it is safe to do so
                System.out.println("Digit '1' -> FORWARD");

                // Assume no obstacle until the sensor tells us otherwise
                double distance = Double.POSITIVE_INFINITY;
                try {
                    distance = this.swiftBot.useUltrasound();
                } catch (Exception e) {
                    // Log the ultrasound failure once and continue — the robot will still try to move
                    if (!ultrasoundFailedLogged) {
                        System.out.println("Ultrasound read failed, proceeding with caution: " + e.getMessage());
                        ultrasoundFailedLogged = true;
                    }
                }

                if (distance > 0.0 && distance < 15.0) {
                    // Something is too close — turn right to avoid it instead of driving into it
                    System.out.println("Obstacle within 15cm! Turning right...");
                    try {
                        this.swiftBot.move(speed, -speed, 300);
                    } catch (Exception e) {
                        System.out.println("ERROR: failed to execute emergency turn: " + e.getMessage());
                    }
                } else {
                    // Path is clear — drive forward for the calculated duration
                    try {
                        this.swiftBot.move(speed, speed, (int) duration);
                    } catch (Exception e) {
                        System.out.println("ERROR: failed to execute forward move: " + e.getMessage());
                    }
                }

            } else {
                // Any character that isn't '0' or '1' is not a valid dance step
                System.out.println("Ignored unknown dance token: '" + step + "'");
            }

            // Brief pause between moves so each action is distinct and the robot doesn't stutter
            try {
                Thread.sleep(200);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                System.out.println("Dance sequence interrupted");
                return;
            }
        }
    }
}
