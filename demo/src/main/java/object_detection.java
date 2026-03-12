import swiftbot.*;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * Simple object detection.
 * Drives straight forward. Takes a photo each loop.
 * If a dark object is in the photo, it stops, saves the image, and turns right.
 * Then resumes driving straight.
 */
public class object_detection {
	static SwiftBotAPI swiftBot;

	public static void main(String[] args) throws InterruptedException {
		try {
			swiftBot = SwiftBotAPI.INSTANCE;
		} catch (Exception e) {
			System.out.println("\nI2C disabled!");
			System.exit(5);
		}

		System.out.println("Starting object detection...");

		// Keep running until user presses Ctrl+C
		while (true) {
			try {
				// Step 1: Drive straight forward for 1 second
				System.out.println("Driving forward...");
				int[] green = {0, 255, 0};
				swiftBot.fillUnderlights(green);
				swiftBot.move(40, 40, 1000);

				// Step 2: Stop and take a photo
				swiftBot.stopMove();
				Thread.sleep(300);

				BufferedImage image = swiftBot.takeStill(ImageSize.SQUARE_240x240);

				if (image == null) {
					System.out.println("ERROR: Image is null");
					continue;
				}

				// Step 3: Check if there is a dark object in the photo
				boolean detected = isObjectInImage(image);

				if (detected) {
					// Object found!
					System.out.println("OBJECT DETECTED!");

					// Turn on red lights
					int[] red = {255, 0, 0};
					swiftBot.fillUnderlights(red);

					// Save the image
					saveImage(image);

					// Wait a moment
					Thread.sleep(500);

					// Back up slightly before turning
					System.out.println("Object too close! Backing up...");
					swiftBot.move(-50, -50, 500);

					// Turn right a larger amount to avoid the object
					System.out.println("Turning right to avoid...");
					swiftBot.move(60, -60, 800);

					System.out.println("Resuming...");
				} else {
					System.out.println("No object detected. Continuing...");
				}

			} catch (Exception e) {
				System.out.println("Error: " + e.getMessage());
				swiftBot.stopMove();
				Thread.sleep(500);
			}
		}
	}

	/*
	 * Checks if there is a dark object in the image.
	 * Looks at the bottom half only (what is in front of the bot).
	 * Compares each pixel brightness to the average.
	 * If many pixels are much darker than average, an object is there.
	 */
	public static boolean isObjectInImage(BufferedImage image) {
		int w = image.getWidth();
		int h = image.getHeight();
		int startY = h / 3; // Check bottom two-thirds to see objects further ahead
		int totalPixels = w * (h - startY);

		// Calculate average brightness of bottom half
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

		// Count how many pixels are much darker than average
		int darkCount = 0;
		// Absolute threshold increased to 85. This will detect much more!
		// It will see gray/dark-ish objects instead of just pitch-black ones.
		int darkThreshold = 85; 

		for (int y = startY; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int rgb = image.getRGB(x, y);
				int r = (rgb >> 16) & 0xFF;
				int g = (rgb >> 8) & 0xFF;
				int b = rgb & 0xFF;
				int brightness = (r + g + b) / 3;
				
				// Optional: Ignore completely black pixels (e.g. 0,0,0) as they might be camera border artifacts
				if (brightness > 0 && brightness < darkThreshold) {
					darkCount++;
				}
			}
		}

		int darkPercent = (darkCount * 100) / totalPixels;
		System.out.println("  Avg brightness: " + avgBrightness
				+ " | Dark pixels: " + darkCount + "/" + totalPixels
				+ " (" + darkPercent + "%)");

		// Lowered threshold to 4% - catches even smaller physical objects
		return darkPercent >= 4;
	}

	/*
	 * Saves the image to a file. Same approach as DoesMySwiftBotWork testCamera.
	 */
	public static void saveImage(BufferedImage image) {
		try {
			String name = "object_" + System.currentTimeMillis() + ".png";
			ImageIO.write(image, "png", new File("/data/home/pi/" + name));
			System.out.println("Image saved: " + name);
		} catch (Exception e) {
			System.out.println("Error saving image.");
		}
	}
}
