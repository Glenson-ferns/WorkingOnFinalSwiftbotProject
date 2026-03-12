import java.util.ArrayList;

import swiftbot.Button;
import swiftbot.SwiftBotAPI;

/**
 * Main is the entry point for the SwiftBot program.
 *
 * The program runs a repeating loop with three phases:
 *   1. QR Scan & Dance  — scan valid hex codes from a QR code, convert them,
 *                         and drive the robot through a matching dance sequence.
 *   2. Patrol           — drive forward, checking for obstacles via ultrasound
 *                         and camera, then stop when one is found.
 *   3. Button choice    — Button Y restarts the whole loop; Button X saves a
 *                         log file and exits the program.
 */
public class Main {

    // Shared SwiftBot instance used by all phases of the program
    static SwiftBotAPI swiftBot;

    public static void main(String[] args) {
        // Try to connect to the robot hardware — exit immediately if unavailable
        try {
            swiftBot = SwiftBotAPI.INSTANCE;
        } catch (Exception e) {
            System.out.println("I2C disabled or SwiftBotAPI unavailable!");
            System.exit(5);
        }

        // Create one instance of each component and pass the shared swiftBot where needed
        SessionLogger logger  = new SessionLogger();
        QRScanner     scanner = new QRScanner(swiftBot);
        DanceRoutine  dance   = new DanceRoutine(swiftBot);
        PatrolMode    patrol  = new PatrolMode(swiftBot);

        System.out.println("========================================");
        System.out.println("        SwiftBot Main Program           ");
        System.out.println("========================================");

        // Keep running cycles until the user presses Button X to quit
        while (true) {

            // ---------------------------------------------------------------
            // Phase 1: Scan QR codes and execute a dance for each valid code
            // ---------------------------------------------------------------
            System.out.println("\n--- Starting QR Scanning & Dance Phase ---");
            ArrayList<String> codes = scanner.scanAndValidateQRCodes();
            System.out.println("VALID CODES: " + codes);

            for (int i = 0; i < codes.size(); i++) {
                String hex = codes.get(i);

                // Record this code in the session history for the final log
                logger.addCodeToHistory(hex);

                // Convert the hex code into every required format
                int    decimal  = NumberConverter.hexToDecimal(hex);
                String octal    = NumberConverter.decimalToOctal(decimal);
                String binary   = NumberConverter.decimalToBinary(decimal);

                // Derive dance parameters from the converted values
                int    speed    = DanceRoutine.calculateSpeedFromOctalString(octal);
                int[]  rgb      = DanceRoutine.calculateLEDColours(decimal);
                long   duration = DanceRoutine.calculateDurationFromHex(hex);

                // Print the conversion table so results can be verified
                DanceRoutine.printPreDanceSummary(hex, octal, decimal, binary, speed, rgb);

                // Light the underlights with the derived colour, run the dance, then turn off the lights
                try {
                    swiftBot.fillUnderlights(rgb);
                    dance.executeDanceSequence(binary, speed, duration);
                    swiftBot.disableUnderlights();
                } catch (Exception e) {
                    System.out.println("ERROR: failed to execute movement or lighting: " + e.getMessage());
                    e.printStackTrace();
                }
            }
            System.out.println("--- QR Dance Phase Complete ---");

            // ---------------------------------------------------------------
            // Phase 2: Patrol — drive forward and scan for obstacles
            // ---------------------------------------------------------------
            System.out.println("\nBeginning Object Detection Phase...");
            patrol.runObjectDetection();

            // ---------------------------------------------------------------
            // Phase 3: Wait for the user to choose what happens next
            // ---------------------------------------------------------------
            System.out.println("\nSequence Complete!");
            System.out.println("Press Button Y (on robot) to scan again and patrol, or Button X to log and quit.");

            // Arrays are used here because lambda callbacks can only write to final variables
            final boolean[] actionTaken = {false};
            final boolean[] quitApp     = {false};

            try {
                // Button Y: mark the action as taken so the loop restarts
                swiftBot.enableButton(Button.Y, () -> {
                    System.out.println("\nButton Y pressed. Starting new cycle...");
                    actionTaken[0] = true;
                });

                // Button X: mark the action as taken and signal the program to quit
                swiftBot.enableButton(Button.X, () -> {
                    System.out.println("\nButton X pressed. Terminating session...");
                    actionTaken[0] = true;
                    quitApp[0]     = true;
                });

                // Poll every 100 ms until one of the buttons is pressed
                while (!actionTaken[0]) {
                    Thread.sleep(100);
                }
            } catch (Exception e) {
                System.out.println("Button input error: " + e.getMessage());
                quitApp[0] = true;
            } finally {
                // Always unregister the button callbacks before moving on
                try {
                    swiftBot.disableButton(Button.X);
                    swiftBot.disableButton(Button.Y);
                } catch (Exception ignored) {}
            }

            // If Button X was pressed, save the log and break out of the main loop
            if (quitApp[0]) {
                logger.terminateSession();
                break;
            }
        }
    }
}
