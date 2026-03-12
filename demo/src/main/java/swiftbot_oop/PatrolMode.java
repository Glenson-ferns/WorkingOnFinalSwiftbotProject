import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

import swiftbot.ImageSize;
import swiftbot.SwiftBotAPI;

public class PatrolMode {

    private SwiftBotAPI swiftBot;

    public PatrolMode(SwiftBotAPI swiftBot) {
        this.swiftBot = swiftBot;
    }

    public void runObjectDetection() {
        System.out.println("\n--- Starting Object Detection Phase ---");
        System.out.println("SwiftBot will now drive forward and search for a dark object.");

        while (true) {
            try {
                // Ultrasound check
                try {
                    double distance = this.swiftBot.useUltrasound();
                    System.out.println("Distance to object: " + distance + " cm");

                    if (distance > 0 && distance < 15.0) {
                        System.out.println("OBJECT DETECTED BY ULTRASOUND (Closer than 5cm)!");
                        System.out.println("Stopping the SwiftBot...");
                        this.swiftBot.stopMove();
                        Thread.sleep(300);
                        System.out.println("Turning right...");
                        this.swiftBot.move(65, -65, 400);
                        this.swiftBot.stopMove();
                        break;
                    }
                } catch (Exception e) {
                    System.out.println("Ultrasound error (ignored): " + e.getMessage());
                }

                // Drive forward
                System.out.println("Driving forward...");
                int[] green = {0, 255, 0};
                this.swiftBot.fillUnderlights(green);

                int leftSpeed = 65;
                int rightSpeed = 55;
                this.swiftBot.move(leftSpeed, rightSpeed, 400);

                this.swiftBot.stopMove();
                Thread.sleep(200);

                BufferedImage image = this.swiftBot.takeStill(ImageSize.SQUARE_240x240);

                if (image == null) {
                    System.out.println("ERROR: Image is null");
                    continue;
                }

                boolean detected = isObjectInImage(image);

                if (detected) {
                    System.out.println("OBJECT DETECTED BY CAMERA!");

                    int[] red = {255, 0, 0};
                    this.swiftBot.fillUnderlights(red);

                    saveImage(image);

                    System.out.println("Stopping the SwiftBot...");
                    this.swiftBot.stopMove();
                    Thread.sleep(300);
                    System.out.println("Turning right...");
                    this.swiftBot.move(65, -65, 400);
                    this.swiftBot.stopMove();
                    break;
                } else {
                    System.out.println("No object detected yet. Continuing...");
                }

            } catch (Exception e) {
                System.out.println("Error: " + e.getMessage());
                this.swiftBot.stopMove();
                try {
                    Thread.sleep(500);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }
            }
        }
        System.out.println("--- Object Detection Phase Complete ---");
    }

    public boolean isObjectInImage(BufferedImage image) {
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
        int avgBrightness = (int) (sum / totalPixels);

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

    public void saveImage(BufferedImage image) {
        try {
            String name = "object_" + System.currentTimeMillis() + ".png";
            ImageIO.write(image, "png", new File("/data/home/pi/" + name));
            System.out.println("Image saved: " + name);
        } catch (Exception e) {
            System.out.println("Error saving image.");
        }
    }
}
