import swiftbot.SwiftBotAPI;

public class DanceRoutine {

    private SwiftBotAPI swiftBot;

    public DanceRoutine(SwiftBotAPI swiftBot) {
        this.swiftBot = swiftBot;
    }

    public static int calculateSpeedFromOctalString(String octalString) {
        if (octalString == null) return 50;
        String s = octalString.trim();
        int parsed;
        try {
            parsed = Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 50;
        }

        if (parsed < 50) parsed += 50;
        if (parsed > 100) {
            parsed = 100;
            System.out.println("[CAPPED FOR SAFETY] Speed exceeded maximum limit and was capped at 100.");
        }
        return parsed;
    }

    public static int[] calculateLEDColours(int decimal) {
        int red = decimal;
        int green = (decimal % 80) * 3;
        int blue = Math.max(red, green);

        if (red > 255) red = 255;
        if (green > 255) green = 255;
        if (blue > 255) blue = 255;

        return new int[] { red, green, blue };
    }

    public static long calculateDurationFromHex(String hex) {
        if (hex == null) return 500L;
        int len = hex.trim().length();
        if (len == 2) return 250L;
        return 500L;
    }

    public static void printPreDanceSummary(String hex, String octal, int decimal, String binary, int speed, int[] rgb) {
        int red = (rgb != null && rgb.length > 0) ? rgb[0] : 0;
        int green = (rgb != null && rgb.length > 1) ? rgb[1] : 0;
        int blue = (rgb != null && rgb.length > 2) ? rgb[2] : 0;

        System.out.println("\n--- Verification Pipeline ---");
        System.out.println("Original Hexadecimal: " + hex);
        System.out.println("-> Decimal Conversion: " + decimal);
        System.out.println("-> Octal Conversion: " + octal);
        System.out.println("-> Binary Conversion: " + binary);
        System.out.println("Parameter -> Speed: " + speed);
        System.out.println("Parameter -> LED RGB: (Red " + red + ", Green " + green + ", Blue " + blue + ")");
        System.out.println("-----------------------------");
    }

    public void executeDanceSequence(String binary, int speed, long duration) {
        if (binary == null) return;

        boolean ultrasoundFailedLogged = false;

        for (int idx = binary.length() - 1; idx >= 0; idx--) {
            char step = binary.charAt(idx);

            if (step == '0') {
                System.out.println("Digit '0' -> SPINNING");
                try {
                    this.swiftBot.move(speed, -speed, (int) duration);
                } catch (Exception e) {
                    System.out.println("ERROR: failed to execute spin move: " + e.getMessage());
                }

            } else if (step == '1') {
                System.out.println("Digit '1' -> FORWARD");
                double distance = Double.POSITIVE_INFINITY;
                try {
                    distance = this.swiftBot.useUltrasound();
                } catch (Exception usEx) {
                    if (!ultrasoundFailedLogged) {
                        System.out.println("Ultrasound read failed, proceeding with caution: " + usEx.getMessage());
                        ultrasoundFailedLogged = true;
                    }
                    distance = Double.POSITIVE_INFINITY;
                }

                if (distance > 0.0 && distance < 15.0) {
                    System.out.println("Obstacle within 15cm! Turning right...");
                    try {
                        this.swiftBot.move(speed, -speed, 300); // right turn
                    } catch (Exception turnEx) {
                        System.out.println("ERROR: failed to execute emergency turn: " + turnEx.getMessage());
                    }
                } else {
                    // only move forward if path is clear
                    try {
                        this.swiftBot.move(speed, speed, (int) duration);
                    } catch (Exception forwardEx) {
                        System.out.println("ERROR: failed to execute forward move: " + forwardEx.getMessage());
                    }
                }

            } else {
                System.out.println("Ignored unknown dance token: '" + step + "'");
            }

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
