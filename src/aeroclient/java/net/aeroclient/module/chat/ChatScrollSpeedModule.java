package net.aeroclient.module.chat;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.NumberSetting;

/** How many chat lines one turn of the mouse wheel scrolls (Minecraft uses 7, or 1 with Shift). */
public class ChatScrollSpeedModule extends Module {

	private static ChatScrollSpeedModule instance;

	private final NumberSetting lines = add(new NumberSetting("Lines Per Scroll", "Lines per turn of the wheel.", 3, 1, 20, 1));
	private final NumberSetting shiftLines = add(new NumberSetting("With Shift", "Lines per turn while holding Shift.", 1, 1, 20, 1));

	public ChatScrollSpeedModule() {
		super("Chat Scroll Speed", "How many lines the mouse wheel scrolls in chat.", Category.CHAT, 0);
		instance = this;
	}

	/** Lines to scroll for one wheel step. */
	public static int lines(boolean shift) {
		if (instance == null || !instance.isEnabled()) {
			return shift ? 1 : 7;
		}
		return (shift ? instance.shiftLines : instance.lines).getInt();
	}
}
