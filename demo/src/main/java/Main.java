import swiftbot.*;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.ArrayList;
import java.util.Scanner;

/**
 * Minimal runner demonstrating QR scan & validation module for SwiftBot.
 * The scanning logic attempts up to 10 decodes per scan cycle and validates
 * each parsed token as a 1- or 2-character hex string (0-9, A-F). Invalid
 * tokens are reported and ignored. The method blocks until at least one valid
 * code is obtained or the process is interrupted.
 */
public class Main {
    public static void main(String[] args) {
        try {
            SwiftBotAPI swiftBot = SwiftBotAPI.INSTANCE;
            List<String> codes = scanAndValidateQRCodes(swiftBot);
            System.out.println("VALID CODES: " + codes);
        } catch (Exception e) {
            System.out.println("I2C disabled or SwiftBotAPI unavailable!");
            System.exit(5);
        }
    }

    /**
     * Scans the SwiftBot camera up to 10 attempts (per scan cycle) to find and decode
     * a QR code, then validates the decoded payload according to choreography rules.
     *
     * Validation rules:
     * - The decoded payload is split on '&' and at most 5 values are considered.
     * - Each value is trimmed and upper-cased.
     * - Accept only values of length 1 or 2 containing only hex characters 0-9 or A-F.
     * - Invalid values are reported to the console and ignored.
     *
     * Behavior:
     * - If no QR is decoded within 10 attempts, the method retries the full scan loop.
     * - If all parsed values are invalid, a severe message is printed and the
     *   scanning loop restarts until at least one valid code is obtained.
     *
     * @param swiftBot the SwiftBotAPI instance to use for camera operations
     * @return a List of validated hex-string codes (each 1 or 2 chars, uppercase)
     */
    public static List<String> scanAndValidateQRCodes(SwiftBotAPI swiftBot) {
        while (true) {
            String decodedMessage = "";
            int attempts = 0;

            // Camera scanning loop: up to 10 attempts per scan cycle
            while (attempts < 10) {
                try {
                    BufferedImage img = swiftBot.getQRImage();
                    if (img != null) {
                        decodedMessage = swiftBot.decodeQRImage(img);
                        if (decodedMessage != null && !decodedMessage.isEmpty()) {
                            System.out.println("SUCCESS: QR code found");
                            System.out.println("Decoded message: " + decodedMessage);
                            break;
                        }
                    }
                } catch (Exception ignored) {
                    // Swallow per-attempt exceptions to avoid verbose logs; will retry
                }
                attempts++;
                try {
                    Thread.sleep(500);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    System.out.println("Scan interrupted");
                    return new ArrayList<>();
                }
            }

            if (decodedMessage == null || decodedMessage.isEmpty()) {
                System.out.println("ERROR: No QR code detected after 10 attempts. Retrying full scan...");
                continue; // restart full scan
            }

            // Parsing & capping
            String[] parts = decodedMessage.split("&", -1);
            if (parts.length > 5) {
                System.out.println("WARNING: More than 5 values detected - extra values will be ignored.");
            }
            int limit = Math.min(parts.length, 5);

            List<String> validCodes = new ArrayList<>();
            for (int i = 0; i < limit; i++) {
                String raw = parts[i];
                if (raw == null) {
                    System.out.println("Ignored null value at index " + i);
                    continue;
                }
                String val = raw.trim().toUpperCase();

                // Rule A: length 1 or 2
                if (val.length() < 1 || val.length() > 2) {
                    System.out.println("Ignored '" + raw + "': Invalid length (must be 1 or 2 characters)");
                    continue;
                }

                // Rule B: only 0-9 or A-F
                boolean ok = true;
                for (int j = 0; j < val.length(); j++) {
                    char c = val.charAt(j);
                    boolean isHex = (c >= '0' && c <= '9') || (c >= 'A' && c <= 'F');
                    if (!isHex) {
                        ok = false;
                        break;
                    }
                }
                if (!ok) {
                    System.out.println("Ignored '" + raw + "': Invalid hex characters");
                    continue;
                }
                validCodes.add(val);
            }

            // Final state evaluation
            if (validCodes.isEmpty()) {
                System.out.println("SEVERE: No valid codes found in QR payload.");
                System.out.print("Press ENTER to try a new scan...");
                Scanner scanner = new Scanner(System.in);
                scanner.nextLine();
                // Do not close the scanner because it would close System.in
                continue; // restart full scan after user input
            }

            return validCodes;
        }
    }
}
