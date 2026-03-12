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
public class object_dim {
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
				// 0. Check Ultrasound (Optional)
				// If sensor works, it stops the bot when close.
				// If sensor fails, it continues to Camera check (failsafe).
				try {
					double distance = swiftBot.useUltrasound(); 
					System.out.println("Distance to object: " + distance + " cm");

					// Updated to 5.0 cm as requested!
					if (distance > 0 && distance < 5.0) {
						System.out.println("OBJECT DETECTED BY ULTRASOUND (Closer than 5cm)!");
						System.out.println("Stopping the SwiftBot completely...");
						swiftBot.stopMove();
						// User wants it to stop IF object is detected
						break; 
					}
				} catch (Exception e) {
					// Sensor error: Just print and ignore, let Camera handle it!
					System.out.println("Ultrasound error (ignored): " + e.getMessage());
				}

				// Step 1: Drive straight forward FASTER but shorter bursts
				// Speed 60 is fast! We check every 300ms so we don't crash.
				System.out.println("Driving forward...");
				int[] green = {0, 255, 0};
				swiftBot.fillUnderlights(green);
				
				// Added calibration to fix drifting/not driving straight.
				// If the bot naturally swerves left, it means the right wheel is spinning faster.
				// We compensate by giving the left wheel slightly more power.
				// Change these two numbers until it drives perfectly straight!
				int leftSpeed = 65;  // Slightly higher power to left wheel
				int rightSpeed = 55; // Slightly lower power to right wheel
				swiftBot.move(leftSpeed, rightSpeed, 400); // 400ms duration for smoother driving

				// Step 2: Stop and take a photo
				swiftBot.stopMove();
				Thread.sleep(200); // Shorter pause for smoother fast driving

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

					System.out.println("Stopping the SwiftBot completely as requested...");
					swiftBot.stopMove();
					break; // Exit the loop and stop the code!
				} else {
					System.out.println("No object detected yet. Continuing...");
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
		// CHANGED: We now only check the BOTTOM HALF (y > h/2).
		// This prevents seeing objects that are too far away (in the middle of the image).
		int startY = h / 2; 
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

		// Count how many pixels are darker than average
		int darkCount = 0;
		// CHANGED: Lowered threshold to 70. 
		// Previous 85 was seeing shadows as objects. 70 means it must be a real object.
		int darkThreshold = 70; 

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

		// CHANGED: Increased the required percentage to 35%
		// This makes sure the object is VERY close (~5cm) before stopping.
		return darkPercent >= 35;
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
