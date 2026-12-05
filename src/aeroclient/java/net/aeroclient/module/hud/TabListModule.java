package net.aeroclient.module.hud;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;

/**
 * Changes the player list you see while holding Tab: each player's ping as a
 * number (like "42") instead of the little bars, the header and footer text
 * hidden, and the whole list bigger or smaller.
 */
public class TabListModule extends Module {

	private static final int YELLOW = 0xFFFACC15, ORANGE = 0xFFFB923C;
	private static TabListModule instance;

	private final BooleanSetting numbers = add(new BooleanSetting("Ping as Numbers",
			"Show each player's ping in milliseconds instead of bars.", true));
	private final BooleanSetting hideHeaderFooter = add(new BooleanSetting("Hide Header & Footer",
			"Hide the text the server puts above and below the list.", false));
	private final NumberSetting scale = add(new NumberSetting("Scale (%)", "How big the list is.", 100, 50, 150, 5));

	public TabListModule() {
		super("Tab List Editor", "Ping as numbers, hide the header and footer, resize the Tab list.", Category.HUD, 0);
		instance = this;
	}

	private static boolean on() {
		return instance != null && instance.isEnabled();
	}

	/** How wide the ping column is: wider for numbers. */
	public static int pingWidth(int normal) {
		if (!on() || !instance.numbers.isOn()) {
			return normal;
		}
		return Minecraft.getMinecraft().fontRendererObj.getStringWidth("9999") + 3;
	}

	public static boolean hideHeaderFooter() {
		return on() && instance.hideHeaderFooter.isOn();
	}

	/** How big the list is drawn (1 = normal). */
	public static float scale() {
		return on() ? instance.scale.get().floatValue() / 100.0F : 1.0F;
	}

	/**
	 * Draws the ping as a number, right-aligned to "right" at height y. Returns
	 * false (draw the normal bars) when the module or the setting is off.
	 */
	public static boolean drawPingNumber(int right, int y, int ping) {
		if (!on() || !instance.numbers.isOn()) {
			return false;
		}
		FontRenderer font = Minecraft.getMinecraft().fontRendererObj;
		String text = ping < 0 ? "?" : String.valueOf(Math.min(ping, 9999));
		int color = ping < 0 ? 0xFF9CA3AF
				: (ping < 80 ? 0xFF4ADE80 : (ping < 150 ? YELLOW : (ping < 300 ? ORANGE : 0xFFF87171)));
		font.drawStringWithShadow(text, right - 1 - font.getStringWidth(text), y, color);
		return true;
	}
}
