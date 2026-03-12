import swiftbot.*;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.ArrayList;
import java.util.Scanner;

/**
 * Utility class for SwiftBot movement helper functions and number conversions.
 *
 * This file contains three pure-algorithm conversion methods (no built-in
 * parsing/formatting methods used) and a QR scanning routine used elsewhere.
 */
public class QRandConversion {

    /**
     * Convert a hexadecimal string (uppercase or lowercase) to its decimal integer
     * value using Horner's method. This implementation does NOT use any built-in
     * parsing utilities and performs the conversion with pure arithmetic.
     *
     * Steps (Horner's method):
     *  - Normalize the input to uppercase and iterate left-to-right.
     *  - For each hex digit, compute its integer value (0-15).
     *  - Multiply the accumulated decimal by 16 and add the digit value.
     *
     * Example: "1A" -> ((0 * 16) + 1) * 16 + 10 = 26
     *
     * @param hex a validated hexadecimal string (characters 0-9, A-F)
     * @return the decimal integer value
     */
    public static int hexToDecimal(String hex) {
        if (hex == null || hex.isEmpty()) {
            return 0; // defensive
        }

        String s = hex.trim().toUpperCase();
        int decimal = 0;

        // Horner's method: for each digit d, decimal = decimal * 16 + value(d)
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            int value;
            if (c >= '0' && c <= '9') {
                // '0' -> 0, '9' -> 9
                value = c - '0';
            } else {
                // 'A' -> 10, 'F' -> 15
                value = 10 + (c - 'A');
            }
            // multiply accumulated result by base (16) and add current digit
            decimal = decimal * 16 + value;
        }
        return decimal;
    }

    /**
     * Convert a non-negative decimal integer to its octal string representation
     * using repeated division and remainder (mod 8). Does not use built-in
     * conversion methods.
     *
     * Algorithm:
     *  - If decimal == 0 return "0".
     *  - While decimal > 0: remainder = decimal % 8, append remainder as next
     *    least-significant digit, then decimal = decimal / 8.
     *  - Reverse the collected digits to obtain the octal string.
     *
     * @param decimal non-negative integer to convert
     * @return octal representation as a String
     */
    public static String decimalToOctal(int decimal) {
        // Edge case: zero
        if (decimal == 0) return "0";

        // Handle negative numbers explicitly: convert absolute value and prefix '-'
        if (decimal < 0) {
            return "-" + decimalToOctal(-decimal);
        }

        StringBuilder sb = new StringBuilder();
        // Collect octal digits (least-significant first)
        while (decimal > 0) {
            int rem = decimal % 8; // remainder in 0..7
            sb.append((char) ('0' + rem)); // convert digit to char
            decimal = decimal / 8; // integer division
        }
        // Reverse to obtain most-significant first
        return sb.reverse().toString();
    }

    /**
     * Convert a non-negative decimal integer to its binary string representation
     * using repeated division and remainder (mod 2). Does not use built-in
     * conversion methods.
     *
     * Algorithm:
     *  - If decimal == 0 return "0".
     *  - While decimal > 0: remainder = decimal % 2, append remainder as next
     *    least-significant bit, then decimal = decimal / 2.
     *  - Reverse the collected bits to obtain the binary string.
     *
     * @param decimal non-negative integer to convert
     * @return binary representation as a String
     */
    public static String decimalToBinary(int decimal) {
        if (decimal == 0) return "0";

        if (decimal < 0) {
            return "-" + decimalToBinary(-decimal);
        }

        StringBuilder sb = new StringBuilder();
        // Collect binary digits (least-significant first)
        while (decimal > 0) {
            int rem = decimal % 2; // remainder 0 or 1
            sb.append((char) ('0' + rem));
            decimal = decimal / 2;
        }
        return sb.reverse().toString();
    }

    // --- Existing QR scan runner moved into this class ---
    public static void main(String[] args) {
        try {
            SwiftBotAPI swiftBot = SwiftBotAPI.INSTANCE;
            List<String> codes = scanAndValidateQRCodes(swiftBot);
            System.out.println("VALID CODES: " + codes);

            // For each validated hex code, convert and print Decimal, Octal, Binary
            for (String hex : codes) {
                int dec = hexToDecimal(hex);
                String oct = decimalToOctal(dec);
                String bin = decimalToBinary(dec);
                System.out.println("HEX: " + hex + " -> Decimal: " + dec + ", Octal: " + oct + ", Binary: " + bin);
            }
        } catch (Exception e) {
            System.out.println("I2C disabled or SwiftBotAPI unavailable!");
            System.exit(5);
        }
    }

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
