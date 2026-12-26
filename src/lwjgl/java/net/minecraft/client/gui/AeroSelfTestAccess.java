package net.minecraft.client.gui;

import java.util.List;

/**
 * TEST ONLY (desktop): lets the Aero self-test read a screen's buttons, which are protected. Never part of the web
 * game.
 */
public final class AeroSelfTestAccess {

	private AeroSelfTestAccess() {
	}

	public static List<GuiButton> buttons(GuiScreen screen) {
		return screen.buttonList;
	}

	public static int height(GuiButton button) {
		return button.height;
	}

	/** What's typed in the chat box. */
	public static String chatText(GuiChat chat) {
		return chat.inputField.getText();
	}
}
