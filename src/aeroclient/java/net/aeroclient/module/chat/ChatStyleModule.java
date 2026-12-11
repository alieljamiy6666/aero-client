package net.aeroclient.module.chat;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.ModeSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.theme.Theme;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;

/**
 * How the chat box looks: the background behind each line (or none), how
 * dark it is, text shadow, and a thin accent bar down the left side.
 */
public class ChatStyleModule extends Module {

	private static ChatStyleModule instance;

	private final ModeSetting background = add(new ModeSetting("Background", "The box behind chat lines.", "Box",
			"Box", "None"));
	private final NumberSetting opacity = add(new NumberSetting("Background Opacity", "How dark the box is (%).", 45, 0, 100, 5));
	private final BooleanSetting shadow = add(new BooleanSetting("Text Shadow", "Draw a shadow under chat text.", true));
	private final BooleanSetting accentBar = add(new BooleanSetting("Accent Bar", "A thin blue bar down the left of chat.", true));

	public ChatStyleModule() {
		super("Chat Style", "Background, text shadow and an accent bar for chat.", Category.CHAT, 0);
		instance = this;
		this.opacity.visibleWhen(() -> "Box".equals(this.background.get()));
	}

	private static boolean on() {
		return instance != null && instance.isEnabled();
	}

	/** Draws the background behind one chat line (alpha 0-255 is the line's fade). */
	public static void drawBackground(int x0, int y0, int x1, int y1, int alpha) {
		if (!on()) {
			Gui.drawRect(x0, y0, x1, y1, alpha / 2 << 24); // vanilla
			return;
		}
		if ("Box".equals(instance.background.get())) {
			int a = Math.round(alpha * instance.opacity.getFloat() / 100.0F);
			if (a > 0) {
				Gui.drawRect(x0, y0, x1, y1, a << 24 | 0x0B0F17);
			}
		}
		if (instance.accentBar.isOn()) {
			Gui.drawRect(x0, y0, x0 + 1, y1, Theme.withAlpha(Theme.accent, alpha / 255.0F * 0.9F));
		}
	}

	/** Draws a chat line's text. */
	public static void drawText(FontRenderer font, String s, float x, float y, int color) {
		if (on() && !instance.shadow.isOn()) {
			font.drawString(s, x, y, color, false);
		} else {
			font.drawStringWithShadow(s, x, y, color);
		}
	}
}
