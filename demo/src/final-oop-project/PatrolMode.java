import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

import swiftbot.ImageSize;
import swiftbot.SwiftBotAPI;

/**
 * PatrolMode drives the robot forward and searches for a dark object.
 *
 * Detection uses two methods in order:
 *   1. Ultrasound — if something is closer than 15 cm the robot stops immediately.
 *   2. Camera     — a photo is taken and analysed; if more than 35% of the lower
 *                   half of the image is dark, an object is considered found.
 *
 * When an object is found by either method, the robot stops, turns right, and
 * the patrol ends.
 */
public class PatrolMode {

    // The SwiftBot instance is stored here so the whole class can control the robot
    private SwiftBotAPI swiftBot;

    /**
     * Constructor — receives the shared SwiftBot instance from Main.
     */
    public PatrolMode(SwiftBotAPI swiftBot) {
        this.swiftBot = swiftBot;
    }

    /**
     * Runs the patrol loop: check ultrasound → drive forward → check camera.
     * The loop continues until an object is detected by either sensor.
     */
    public void runObjectDetection() {
        System.out.println("\n--- Starting Object Detection Phase ---");
        System.out.println("SwiftBot will now drive forward and search for a dark object.");

        while (true) {
            try {
                // --- Step 1: Ultrasound check ---
                // If something is closer than 15 cm, stop and turn right immediately
                // without even taking a photo.
                try {
                    double distance = this.swiftBot.useUltrasound();
                    System.out.println("Distance to object: " + distance + " cm");

                    if (distance > 0 && distance < 10.0) {
                        System.out.println("OBJECT DETECTED BY ULTRASOUND (Closer than 10cm)!");
                        System.out.println("Stopping the SwiftBot...");
                        this.swiftBot.stopMove();
                        Thread.sleep(300);
                        System.out.println("Turning right...");
                        this.swiftBot.move(65, -65, 400); // left wheel forward, right wheel backward = turn right
                        this.swiftBot.stopMove();
                        break; // exit the patrol loop
                    }
                } catch (Exception e) {
                    // Ultrasound failure is non-fatal — continue with the camera check
                    System.out.println("Ultrasound error (ignored): " + e.getMessage());
                }

                // --- Step 2: Drive forward a short burst ---
                // Green underlights signal that the robot is actively patrolling
                System.out.println("Driving forward...");
                int[] green = {0, 255, 0};
                this.swiftBot.fillUnderlights(green);
                this.swiftBot.move(65, 55, 400); // slight speed difference corrects for motor variation
                this.swiftBot.stopMove();
                Thread.sleep(200); // brief pause so the robot is still when the photo is taken

                // --- Step 3: Camera check ---
                // Take a 240x240 photo and analyse the lower half for dark pixels
                BufferedImage image = this.swiftBot.takeStill(ImageSize.SQUARE_240x240);
                if (image == null) {
                    System.out.println("ERROR: Image is null");
                    continue; // skip this iteration and try again
                }

                if (isObjectInImage(image)) {
                    System.out.println("OBJECT DETECTED BY CAMERA!");

                    // Switch underlights to red to indicate detection
                    int[] red = {255, 0, 0};
                    this.swiftBot.fillUnderlights(red);
                    saveImage(image); // save the photo as evidence

                    System.out.println("Stopping the SwiftBot...");
                    this.swiftBot.stopMove();
                    Thread.sleep(300);
                    System.out.println("Turning right...");
                    this.swiftBot.move(65, -65, 400);
                    this.swiftBot.stopMove();
                    break; // exit the patrol loop
                } else {
                    System.out.println("No object detected yet. Continuing...");
                }

            } catch (Exception e) {
                // Any unexpected error: stop the robot safely and wait before retrying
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

    /**
     * Analyses the lower half of an image and returns true if it looks like
     * a dark object is present.
     *
     * Only the lower half of the frame is checked because the floor is at the
     * bottom and a dark object on the floor will appear there first.
     *
     * A pixel is counted as 'dark' if its average brightness is between 1 and 69
     * (0 is excluded because pure black is often just a sensor error).
     * If at least 35% of those pixels are dark, the method returns true.
     */
    public boolean isObjectInImage(BufferedImage image) {
        int w           = image.getWidth();
        int h           = image.getHeight();
        int startY      = h / 2;            // only look at the bottom half of the frame
        int totalPixels = w * (h - startY); // total number of pixels being analysed

        // First pass: calculate the average brightness of the lower half
        long brightnessSum = 0;
        for (int y = startY; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int rgb = image.getRGB(x, y);
                int r   = (rgb >> 16) & 0xFF; // extract red channel
                int g   = (rgb >> 8)  & 0xFF; // extract green channel
                int b   =  rgb        & 0xFF; // extract blue channel
                brightnessSum += (r + g + b) / 3;
            }
        }
        int avgBrightness = (int) (brightnessSum / totalPixels);

        // Second pass: count pixels darker than the threshold
        int darkCount     = 0;
        int darkThreshold = 70; // pixels below this brightness are considered dark
        for (int y = startY; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int rgb        = image.getRGB(x, y);
                int r          = (rgb >> 16) & 0xFF;
                int g          = (rgb >> 8)  & 0xFF;
                int b          =  rgb        & 0xFF;
                int brightness = (r + g + b) / 3;
                // brightness > 0 skips pure-black pixels which are likely sensor noise
                if (brightness > 0 && brightness < darkThreshold) {
                    darkCount++;
                }
            }
        }

        int darkPercent = (darkCount * 100) / totalPixels;
        System.out.println("  Avg brightness: " + avgBrightness
                + " | Dark pixels: " + darkCount + "/" + totalPixels
                + " (" + darkPercent + "%)");

        // 35% or more dark pixels in the lower half means an object is likely present
        return darkPercent >= 35;
    }

    /**
     * Saves the captured image to the Pi's home directory with a timestamp in the filename.
     * This provides a record of what the robot saw when it detected an object.
     */
    public void saveImage(BufferedImage image) {
        try {
            String fileName = "object_" + System.currentTimeMillis() + ".png";
            ImageIO.write(image, "png", new File("/data/home/pi/" + fileName));
            System.out.println("Image saved: " + fileName);
        } catch (Exception e) {
            System.out.println("Error saving image.");
        }
    }
}
