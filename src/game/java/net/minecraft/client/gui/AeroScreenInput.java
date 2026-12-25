package net.minecraft.client.gui;

import java.io.IOException;

/**
 * Aero Client: lets the controller press keys and click in any menu (the menu methods for that are protected, so
 * this sits in the same package).
 */
public final class AeroScreenInput {

	private AeroScreenInput() {
	}

	public static void key(GuiScreen s, char c, int keyCode) {
		try {
			s.keyTyped(c, keyCode);
		} catch (IOException e) {
		}
	}

	public static void press(GuiScreen s, int x, int y, int button) {
		try {
			s.mouseClicked(x, y, button);
		} catch (IOException e) {
		}
	}

	public static void drag(GuiScreen s, int x, int y, int button, long held) {
		s.mouseClickMove(x, y, button, held);
	}

	public static void release(GuiScreen s, int x, int y, int button) {
		s.mouseReleased(x, y, button);
	}
}
