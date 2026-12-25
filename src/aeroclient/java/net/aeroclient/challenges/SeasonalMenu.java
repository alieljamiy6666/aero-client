package net.aeroclient.challenges;

import net.aeroclient.AeroClient;
import net.aeroclient.module.Module;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.minecraft.client.gui.FontRenderer;

/**
 * The seasonal look of the main menu during an event: snow (winter), falling leaves (autumn), petals (spring) or
 * sunshine (summer), and a small banner at the top left that opens the event's challenges. Light to draw: a few
 * dozen small shapes, worked out from the time (nothing kept between frames).
 */
public final class SeasonalMenu {

	private static final int COUNT = 60;
	private static float bannerX, bannerY, bannerW, bannerH;

	private SeasonalMenu() {
	}

	private static boolean on() {
		Module m = AeroClient.MODULES == null ? null : AeroClient.MODULES.getModule(SeasonalEventsModule.class);
		return m != null && m.isEnabled() && SeasonalEvent.current() != null;
	}

	/** A number from 0 to 1 that's always the same for this flake. */
	private static float rnd(int i, int salt) {
		int h = i * 374761393 + salt * 668265263;
		h = (h ^ (h >>> 13)) * 1274126177;
		return ((h ^ (h >>> 16)) & 0xFFFF) / 65535.0F;
	}

	public static void draw(int w, int h) {
		if (!on() || !SeasonalEventsModule.effects()) {
			return;
		}
		int look = SeasonalEvent.current().look;
		float t = (System.currentTimeMillis() % 1000000L) / 1000.0F;
		if (look == 3) { // summer: warm light from the top right
			RenderUtil.gradient(0, 0, w, h * 0.6F, 0x00FFD166, 0x40FFD166, 0x00FFD166, 0x00FFD166, false);
		}
		RenderUtil.beginBatch(false);
		for (int i = 0; i < COUNT; i++) {
			float speed = 12 + rnd(i, 1) * 26, size = 1.0F + rnd(i, 2) * 2.2F;
			float y = (rnd(i, 3) * (h + 20) + t * speed) % (h + 20) - 10;
			float sway = (float) Math.sin(t * (0.6F + rnd(i, 4)) + i) * (look == 0 ? 6 : 14);
			float x = (rnd(i, 5) * (w + 40) + sway + (look == 1 ? t * 6 : 0)) % (w + 40) - 20;
			int c;
			switch (look) {
			case 0: // snow
				c = 0xCCFFFFFF;
				break;
			case 1: { // leaves: orange, red and brown
				int[] cs = { 0xDDE67E22, 0xDDC0392B, 0xDD8E5B2E, 0xDDF2A541 };
				c = cs[i % 4];
				size += 1.0F;
				break;
			}
			case 2: { // petals: pink, white and yellow
				int[] cs = { 0xDDFBCFE8, 0xDDFFFFFF, 0xDDFDE68A };
				c = cs[i % 3];
				break;
			}
			default: // summer: little floating lights
				c = 0x66FFF3C4;
				y = h - y; // going up
				break;
			}
			RenderUtil.batchRect(x, y, x + size, y + size, c);
		}
		RenderUtil.endBatch();
	}

	/** The event banner at the top left of the main menu. */
	public static void drawBanner(FontRenderer font, int screenWidth, int mouseX, int mouseY) {
		if (!on()) {
			bannerW = 0;
			return;
		}
		SeasonalEvent ev = SeasonalEvent.current();
		int done = (Challenges.eventDone(0) ? 1 : 0) + (Challenges.eventDone(1) ? 1 : 0) + (Challenges.eventDone(2) ? 1 : 0);
		String text = ev.name + " " + ev.until() + "  (" + done + "/3)";
		if (font.getStringWidth(text) + 16 > screenWidth - 140) { // small screens: leave room for the icons at the top right
			text = ev.name + " (" + done + "/3)";
		}
		bannerX = 6;
		bannerY = 6;
		bannerW = font.getStringWidth(text) + 16;
		bannerH = 16;
		boolean over = overBanner(mouseX, mouseY);
		RenderUtil.roundedRect(bannerX, bannerY, bannerW, bannerH, 7.0F, over ? 0xCC23324A : 0xAA141B26);
		RenderUtil.roundedOutline(bannerX, bannerY, bannerW, bannerH, 7.0F, 1.0F, Theme.withAlpha(Theme.accent, over ? 1.0F : 0.6F));
		font.drawStringWithShadow(text, bannerX + 8, bannerY + 4, over ? 0xFFFFFFFF : Theme.accentLight);
	}

	public static boolean overBanner(int mouseX, int mouseY) {
		return bannerW > 0 && mouseX >= bannerX && mouseX < bannerX + bannerW && mouseY >= bannerY && mouseY < bannerY + bannerH;
	}
}
