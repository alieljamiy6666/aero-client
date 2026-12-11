package net.aeroclient.module.chat;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.NumberSetting;

/**
 * Chat size with more room than Minecraft's own sliders: a smaller or bigger
 * text size, a wider box, and taller history when chat is open or closed.
 * Turning it off goes back to the sizes in Minecraft's Chat Settings.
 */
public class ChatSizeModule extends Module {

	private static ChatSizeModule instance;

	private final NumberSetting scale = add(new NumberSetting("Text Size", "Chat text size (%).", 100, 50, 150, 5));
	private final NumberSetting width = add(new NumberSetting("Width", "How wide chat is, in pixels.", 320, 100, 600, 10));
	private final NumberSetting openHeight = add(new NumberSetting("Height (Open)", "How tall chat is while it's open.", 180, 40, 400, 10));
	private final NumberSetting closedHeight = add(new NumberSetting("Height (Closed)", "How tall chat is while you play.", 90, 20, 300, 10));

	public ChatSizeModule() {
		super("Chat Size", "Chat text size, width and height, with more range.", Category.CHAT, 0);
		instance = this;
		this.scale.onChange(v -> refresh());
		this.width.onChange(v -> refresh());
	}

	@Override
	protected void onEnable() {
		refresh();
	}

	@Override
	protected void onDisable() {
		refresh();
	}

	/** Chat lines are wrapped to the width, so they're laid out again. */
	private void refresh() {
		if (this.mc.ingameGUI != null) {
			this.mc.ingameGUI.getChatGUI().refreshChat();
		}
	}

	private static boolean on() {
		return instance != null && instance.isEnabled();
	}

	public static float scale(float vanilla) {
		return on() ? instance.scale.getFloat() / 100.0F : vanilla;
	}

	public static int width(int vanilla) {
		return on() ? instance.width.getInt() : vanilla;
	}

	public static int height(int vanilla, boolean open) {
		return on() ? (open ? instance.openHeight : instance.closedHeight).getInt() : vanilla;
	}
}
