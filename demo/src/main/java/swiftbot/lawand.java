package swiftbot;
import swiftbot.Button;
import swiftbot.SwiftBotAPI;

public class lawand {
    public static void main(String[] args) {
		SwiftBotAPI api = SwiftBotAPI.INSTANCE;

        System.out.println("Press Button Y on the SwiftBot");
		
		api.enableButton(Button.Y, () -> {
			api.toggleButtonLight(Button.Y);
			System.out.println("Button Y has been pressed!");
			
			api.disableButton(Button.Y);
		});

        System.out.println("SwiftBot done!");
 
	}
}
