import java.util.List;

import swiftbot.Button;
import swiftbot.SwiftBotAPI;

public class Main {
    static SwiftBotAPI swiftBot;

    public static void main(String[] args) {
        try {
            swiftBot = SwiftBotAPI.INSTANCE;
        } catch (Exception e) {
            System.out.println("I2C disabled or SwiftBotAPI unavailable!");
            System.exit(5);
        }

        SessionLogger logger = new SessionLogger();
        QRScanner scanner = new QRScanner(swiftBot);
        DanceRoutine dance = new DanceRoutine(swiftBot);
        PatrolMode patrol = new PatrolMode(swiftBot);

        System.out.println("========================================");
        System.out.println("        SwiftBot Main Program           ");
        System.out.println("========================================");

        while (true) {
            System.out.println("\n--- Starting QR Scanning & Dance Phase ---");
            List<String> codes = scanner.scanAndValidateQRCodes();
            System.out.println("VALID CODES: " + codes);

            for (String hex : codes) {
                logger.addCodeToHistory(hex);

                int decimal = NumberConverter.hexToDecimal(hex);
                String octal = NumberConverter.decimalToOctal(decimal);
                String binary = NumberConverter.decimalToBinary(decimal);

                int speed = DanceRoutine.calculateSpeedFromOctalString(octal);
                int[] rgb = DanceRoutine.calculateLEDColours(decimal);
                long duration = DanceRoutine.calculateDurationFromHex(hex);

                DanceRoutine.printPreDanceSummary(hex, octal, decimal, binary, speed, rgb);

                try {
                    swiftBot.fillUnderlights(rgb);
                    dance.executeDanceSequence(binary, speed, duration);
                    swiftBot.disableUnderlights();
                } catch (Exception moveEx) {
                    System.out.println("ERROR: failed to execute movement or lighting: " + moveEx.getMessage());
                    moveEx.printStackTrace();
                }
            }
            System.out.println("--- QR Dance Phase Complete ---");

            System.out.println("\nBeginning Object Detection Phase...");
            patrol.runObjectDetection();

            System.out.println("\nSequence Complete!");
            System.out.println("Press Button Y (on robot) to scan again and patrol, or Button X to log and quit.");

            final boolean[] actionTaken = {false};
            final boolean[] quitApp = {false};

            try {
                swiftBot.enableButton(Button.Y, () -> {
                    System.out.println("\nButton Y pressed. Starting new cycle...");
                    actionTaken[0] = true;
                });

                swiftBot.enableButton(Button.X, () -> {
                    System.out.println("\nButton X pressed. Terminating session...");
                    actionTaken[0] = true;
                    quitApp[0] = true;
                });

                while (!actionTaken[0]) {
                    Thread.sleep(100);
                }
            } catch (Exception e) {
                System.out.println("Button input error: " + e.getMessage());
                quitApp[0] = true;
            } finally {
                try {
                    swiftBot.disableButton(Button.X);
                    swiftBot.disableButton(Button.Y);
                } catch (Exception ignored) {}
            }

            if (quitApp[0]) {
                logger.terminateSession();
                break;
            }
        }
    }
}
