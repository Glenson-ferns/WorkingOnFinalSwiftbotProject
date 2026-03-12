package swiftbot;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Scanner;
import javax.imageio.ImageIO;

public class Task_9_Dance {
    private static final int MOTOR_OFFSET = 3;
    static SwiftBotAPI swiftBot;
    static List<String> sessionHistory = new ArrayList<>();

    public static void main(String[] args) {
        try {
            swiftBot = SwiftBotAPI.INSTANCE;
        } catch (Exception e) {
            System.out.println("I2C disabled or SwiftBotAPI unavailable!");
            System.exit(5);
        }

        System.out.println("========================================");
        System.out.println("        SwiftBot Main Program           ");
        System.out.println("========================================");
        
        while (true) {
            // STEP 1: Transition into Object Detection patrol
            System.out.println("\nBeginning Object Detection Phase...");
            runObjectDetection();

            // STEP 2: Scan QR codes and execute dance sequences
            runQRDance();

            // STEP 3: Prompt user to continue or quit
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
                
                // Wait for user input from buttons
                while (!actionTaken[0]) {
                    Thread.sleep(100);
                    // Loop until a button is pressed
                }
            } catch (Exception e) {
                System.out.println("Button input error: " + e.getMessage());
                // Fallback exit if buttons fail
                quitApp[0] = true;
            } finally {
                try {
                    swiftBot.disableButton(Button.X);
                    swiftBot.disableButton(Button.Y);
                } catch (Exception ignored) {}
            }

            if (quitApp[0]) {
                terminateSession();
                break; // exits the while loop
            }
        }
    }

    public static void terminateSession() {
        System.out.println("\n--- Session Terminating ---");
        if (sessionHistory.isEmpty()) {
            System.out.println("No valid codes were processed during this session.");
        } else {
            // Sort history in ascending order and confirm visually
            List<String> original = new ArrayList<>(sessionHistory);
            Collections.sort(sessionHistory);
            System.out.println("Original: " + original);
            System.out.println("Sorted: " + sessionHistory);
            
            // Write to file
            try {
                File logFile = new File("dance_log.txt");
                FileWriter writer = new FileWriter(logFile, false); // false to replace previous
                for (String code : sessionHistory) {
                    writer.write(code + "\n");
                }
                writer.close();
                System.out.println("Log saved to absolute path: " + logFile.getAbsolutePath());
            } catch (IOException e) {
                System.out.println("Failed to write log file: " + e.getMessage());
            }
        }
        System.out.println("Exiting application.");
    }


    public static void runQRDance() {
        System.out.println("\n--- Starting QR Scanning & Dance Phase ---");
        List<String> codes = scanAndValidateQRCodes(swiftBot);
        System.out.println("VALID CODES: " + codes);

        for (String hex : codes) {
            // Keep track of all valid codes processed during this session
            sessionHistory.add(hex);
            
            int dec = hexToDecimal(hex);
            String oct = decimalToOctal(dec); 
            String bin = decimalToBinary(dec);

            int speed = calculateSpeedFromOctalString(oct);
            int[] rgb = calculateLEDColours(dec);
            long duration = calculateDurationFromHex(hex);

            printPreDanceSummary(hex, oct, dec, bin, speed, rgb);

            try {
                swiftBot.fillUnderlights(rgb);
                executeDanceSequence(swiftBot, bin, speed, duration);
                swiftBot.disableUnderlights();
            } catch (Exception moveEx) {
                System.out.println("ERROR: failed to execute movement or lighting: " + moveEx.getMessage());
                moveEx.printStackTrace();
            }
        }
        System.out.println("--- QR Dance Phase Complete ---");
    }

    public static double getSafeUltrasoundReading(SwiftBotAPI swiftBot) {
        for (int i = 0; i < 3; i++) {
            try {
                Thread.sleep(150);
                double distance = swiftBot.useUltrasound();
                return distance;
            } catch (Exception e) {
                // Ignore exception, will loop again
            }
        }
        System.out.println("Sensor timeout, assuming path is clear");
        return 100.0; // Return a safe distance if it fails 3 times
    }

    public static void runObjectDetection() {
        System.out.println("\n--- Starting Object Detection Phase ---");
        System.out.println("SwiftBot will now drive forward and search for a dark object.");
        
        int[] green = {0, 255, 0};
        swiftBot.fillUnderlights(green);
        
        int leftSpeed = 65;  
        int rightSpeed = 65 - MOTOR_OFFSET; 
        System.out.println("Driving forward continuously...");
        swiftBot.startMove(leftSpeed, rightSpeed);
        
        while (true) {
            try {
                // Ultrasound check
                double distance = getSafeUltrasoundReading(swiftBot); 
                System.out.println("Distance to object: " + distance + " cm");

                if (distance > 0 && distance < 50.0) { // Changed from 5.0 to 50.0 cm to mirror friend's code
                    System.out.println("OBJECT DETECTED BY ULTRASOUND (Closer than 50cm)!");
                    System.out.println("Stopping the SwiftBot completely...");
                    swiftBot.stopMove();
                    break; 
                }

                try { Thread.sleep(400); } catch(Exception e) {} // Mirroring friend's physical delay to stop sensor crashes

                BufferedImage image = swiftBot.takeStill(ImageSize.SQUARE_240x240);

                if (image == null) {
                    System.out.println("ERROR: Image is null");
                    continue;
                }

                boolean detected = isObjectInImage(image);

                if (detected) {
                    System.out.println("OBJECT DETECTED BY CAMERA!");
                    swiftBot.stopMove();

                    int[] red = {255, 0, 0};
                    swiftBot.fillUnderlights(red);

                    saveImage(image);

                    Thread.sleep(500);

                    System.out.println("Stopping the SwiftBot completely as requested...");
                    break;
                } else {
                    System.out.println("No object detected yet. Continuing scan...");
                }

            } catch (Exception e) {
                System.out.println("Error: " + e.getMessage());
                swiftBot.stopMove();
                try {
                    Thread.sleep(500);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }
            }
        }
        System.out.println("--- Object Detection Phase Complete ---");
    }

    // --- Object Detection Helper Methods ---

    public static boolean isObjectInImage(BufferedImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        int startY = h / 2; 
        int totalPixels = w * (h - startY);

        long sum = 0;
        for (int y = startY; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int rgb = image.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                sum += (r + g + b) / 3;
            }
        }
        int avgBrightness = (int)(sum / totalPixels);

        int darkCount = 0;
        int darkThreshold = 70; 

        for (int y = startY; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int rgb = image.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                int brightness = (r + g + b) / 3;
                
                if (brightness > 0 && brightness < darkThreshold) {
                    darkCount++;
                }
            }
        }

        int darkPercent = (darkCount * 100) / totalPixels;
        System.out.println("  Avg brightness: " + avgBrightness
                + " | Dark pixels: " + darkCount + "/" + totalPixels
                + " (" + darkPercent + "%)");

        return darkPercent >= 35;
    }

    public static void saveImage(BufferedImage image) {
        try {
            String name = "object_" + System.currentTimeMillis() + ".png";
            ImageIO.write(image, "png", new File("/data/home/pi/" + name));
            System.out.println("Image saved: " + name);
        } catch (Exception e) {
            System.out.println("Error saving image.");
        }
    }

    // --- QR and Conversion Helper Methods ---

    public static int hexToDecimal(String hex) {
        if (hex == null || hex.isEmpty()) {
            return 0;
        }
        String s = hex.trim().toUpperCase();
        int decimal = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            int value;
            if (c >= '0' && c <= '9') {
                value = c - '0';
            } else {
                value = 10 + (c - 'A');
            }
            decimal = decimal * 16 + value;
        }
        return decimal;
    }

    public static String decimalToOctal(int decimal) {
        if (decimal == 0) return "0";
        if (decimal < 0) return "-" + decimalToOctal(-decimal);

        StringBuilder sb = new StringBuilder();
        while (decimal > 0) {
            int rem = decimal % 8;
            sb.append((char) ('0' + rem));
            decimal = decimal / 8;
        }
        return sb.reverse().toString();
    }

    public static String decimalToBinary(int decimal) {
        if (decimal == 0) return "0";
        if (decimal < 0) return "-" + decimalToBinary(-decimal);

        StringBuilder sb = new StringBuilder();
        while (decimal > 0) {
            int rem = decimal % 2;
            sb.append((char) ('0' + rem));
            decimal = decimal / 2;
        }
        return sb.reverse().toString();
    }

    public static List<String> scanAndValidateQRCodes(SwiftBotAPI swiftBot) {
        while (true) {
            String decodedMessage = "";
            int attempts = 0;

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
                Scanner scanner = new Scanner(System.in);
                scanner.nextLine();
                continue; 
            }

            return validCodes;
        }
    }

    public static int calculateSpeedFromOctalString(String octalString) {
        if (octalString == null) return 50; 
        String s = octalString.trim();

        int parsed = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') break;
            int digit = c - '0';
            parsed = parsed * 10 + digit;
        }

        if (parsed < 50) parsed += 50;
        if (parsed > 100) {
            parsed = 100;
            System.out.println("[CAPPED FOR SAFTEY] Speed exceeded maximum limit and was capped at 100.");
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
        if (hex == null) return 1000L;
        int len = hex.trim().length();
        if (len == 1) return 1000L;
        if (len == 2) return 500L;
        return 1000L;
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

    public static void executeDanceSequence(SwiftBotAPI swiftBot, String binary, int speed, long duration) {
        if (binary == null) return;

        boolean ultrasoundFailedLogged = false;

        for (int idx = binary.length() - 1; idx >= 0; idx--) {
            char step = binary.charAt(idx);

            if (step == '0') {
                System.out.println("Digit '0' -> SPINNING");
                try {
                    swiftBot.move(speed, -speed, (int) duration);
                } catch (Exception e) {
                    System.out.println("ERROR: failed to execute spin move: " + e.getMessage());
                }

            } else if (step == '1') {
                System.out.println("Digit '1' -> FORWARD");
                double distance = getSafeUltrasoundReading(swiftBot);

                if (distance > 0.0 && distance < 15.0) {
                    try {
                        System.out.println("Obstacle detected! Turning right and restarting sequence step...");
                        swiftBot.move(speed, -speed, 500); // 500ms right turn
                        idx++; // RESTART THIS STEP by incrementing idx (it will be decremented by loop)
                        continue; // Skip the forward move for now and re-evaluate
                    } catch (Exception turnEx) {
                        System.out.println("ERROR: failed to execute emergency turn: " + turnEx.getMessage());
                    }
                }

                try {
                    swiftBot.move(speed, speed - MOTOR_OFFSET, (int) duration);
                } catch (Exception forwardEx) {
                    System.out.println("ERROR: failed to execute forward move: " + forwardEx.getMessage());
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