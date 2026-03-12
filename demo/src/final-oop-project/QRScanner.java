import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Scanner;

import swiftbot.SwiftBotAPI;

/**
 * QRScanner handles reading and validating QR codes from the robot's camera.
 *
 * A QR code payload is expected to contain up to 5 hex values separated by '&'
 * (e.g. "FF&A3&1B"). Each value must be 1 or 2 characters long and contain only
 * valid hex digits (0–9, A–F).
 *
 * The scanner keeps retrying until at least one valid code is found, so the
 * program never continues with an empty list.
 */
public class QRScanner {

    private SwiftBotAPI swiftBot;
    private Scanner scanner; // used to wait for the user to press ENTER after a failed scan

    /**
     * Constructor — receives the shared SwiftBot instance and sets up a
     * keyboard scanner for the retry prompt.
     */
    public QRScanner(SwiftBotAPI swiftBot) {
        this.swiftBot = swiftBot;
        this.scanner  = new Scanner(System.in);
    }

    /**
     * Repeatedly scans until at least one valid hex code is found, then returns
     * all valid codes as a list.
     *
     * The process for each attempt:
     *   1. Try to capture and decode a QR image up to 10 times (500 ms apart).
     *   2. Split the decoded message on '&' and check up to the first 5 tokens.
     *   3. Reject any token that is not 1–2 characters of valid hex.
     *   4. If no valid codes survive validation, prompt the user and retry from step 1.
     */
    public ArrayList<String> scanAndValidateQRCodes() {
        while (true) {

            // --- Attempt to capture and decode a QR code (up to 10 tries) ---
            String decodedMessage = "";
            int attempts = 0;

            while (attempts < 10) {
                try {
                    BufferedImage img = this.swiftBot.getQRImage();
                    if (img != null) {
                        decodedMessage = this.swiftBot.decodeQRImage(img);
                        if (decodedMessage != null && !decodedMessage.isEmpty()) {
                            System.out.println("SUCCESS: QR code found");
                            System.out.println("Decoded message: " + decodedMessage);
                            break; // stop retrying once we have a message
                        }
                    }
                } catch (Exception ignored) {
                    // Capture errors are expected when no QR code is in view — just retry
                }
                attempts++;
                try {
                    Thread.sleep(500); // wait half a second before the next attempt
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    System.out.println("Scan interrupted");
                    return new ArrayList<>();
                }
            }

            // If all 10 attempts failed, restart the outer loop and try again
            if (decodedMessage == null || decodedMessage.isEmpty()) {
                System.out.println("ERROR: No QR code detected after 10 attempts. Retrying full scan...");
                continue;
            }

            // --- Split the message and validate up to 5 tokens ---
            // The '-1' limit keeps empty trailing tokens so nothing is silently dropped
            String[] parts = decodedMessage.split("&", -1);
            if (parts.length > 5) {
                System.out.println("[WARNING] input contains " + parts.length
                        + " values - trimming to process only the first 5 valid codes.");
            }
            int limit = Math.min(parts.length, 5); // never process more than 5 codes

            ArrayList<String> validCodes = new ArrayList<>();
            for (int i = 0; i < limit; i++) {
                String raw = parts[i];
                if (raw == null) {
                    System.out.println("Ignored null value at index " + i);
                    continue;
                }
                String val = raw.trim().toUpperCase();

                // Reject anything that isn't 1 or 2 characters long
                if (val.length() < 1 || val.length() > 2) {
                    System.out.println("Ignored '" + raw + "': Invalid length (must be 1 or 2 characters)");
                    continue;
                }

                // Reject anything that contains non-hex characters
                if (!isValidHex(val)) {
                    System.out.println("Ignored '" + raw + "': Invalid hex characters");
                    continue;
                }

                validCodes.add(val);
            }

            // If nothing passed validation, prompt the user and scan again
            if (validCodes.isEmpty()) {
                System.out.println("SEVERE: No valid codes found in QR payload.");
                System.out.print("Press ENTER to try a new scan...");
                this.scanner.nextLine();
                continue;
            }

            // At least one valid code was found — return the list to Main
            return validCodes;
        }
    }

    /**
     * Returns true if every character in the string is a valid hex digit.
     * Accepts 0–9 and A–F (upper-case only — callers must normalise first).
     */
    private boolean isValidHex(String val) {
        for (int i = 0; i < val.length(); i++) {
            char c = val.charAt(i);
            boolean isHexDigit = (c >= '0' && c <= '9') || (c >= 'A' && c <= 'F');
            if (!isHexDigit) {
                return false; // one bad character is enough to reject the whole token
            }
        }
        return true;
    }
}
