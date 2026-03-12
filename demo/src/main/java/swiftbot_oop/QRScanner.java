import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

import swiftbot.SwiftBotAPI;

public class QRScanner {

    private SwiftBotAPI swiftBot;
    private Scanner scanner;

    public QRScanner(SwiftBotAPI swiftBot) {
        this.swiftBot = swiftBot;
        this.scanner = new Scanner(System.in);
    }

    public List<String> scanAndValidateQRCodes() {
        while (true) {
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
                            break;
                        }
                    }
                } catch (Exception ignored) {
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
                continue; 
            }

            String[] parts = decodedMessage.split("&", -1);
            if (parts.length > 5) {
                System.out.println("[WARNING] input contains " + parts.length + " values - trimming to process only the first 5 valid codes.");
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

                if (val.length() < 1 || val.length() > 2) {
                    System.out.println("Ignored '" + raw + "': Invalid length (must be 1 or 2 characters)");
                    continue;
                }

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

            if (validCodes.isEmpty()) {
                System.out.println("SEVERE: No valid codes found in QR payload.");
                System.out.print("Press ENTER to try a new scan...");
                this.scanner.nextLine();
                continue; 
            }

            return validCodes;
        }
    }
}
