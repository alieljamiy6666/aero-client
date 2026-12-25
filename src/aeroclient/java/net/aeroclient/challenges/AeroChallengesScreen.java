package net.aeroclient.challenges;

import java.io.IOException;

import net.aeroclient.challenges.Challenges.Challenge;
import net.aeroclient.cosmetics.LayerAeroCosmetics;
import net.aeroclient.gui.AeroPanel;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/**
 * Challenges: today's three daily challenges and your streak, the seasonal event (if one is on) with its free hat,
 * and your badges.
 */
public class AeroChallengesScreen extends GuiScreen {

	private static final int ID_DONE = 1, ID_TRACKER = 2, TAB_H = 16;
	private static final String[] TIERS = { "Easy", "Medium", "Hard" };
	private static final int[] TIER_COLORS = { 0xFF4ADE80, 0xFFFACC15, 0xFFF87171 };

	private static int tab;

	private final GuiScreen parent;
	private final Animation.Fader appear = new Animation.Fader(250.0F);
	private float panelX, panelY, panelW, panelH;

	public AeroChallengesScreen(GuiScreen parent) {
		this.parent = parent;
	}

	/** Opens on the event's tab (from the main menu's event button). */
	public AeroChallengesScreen(GuiScreen parent, boolean eventTab) {
		this.parent = parent;
		if (eventTab && SeasonalEvent.current() != null) {
			tab = 1;
		}
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	private String[] tabs() {
		return SeasonalEvent.current() != null ? new String[] { "Today", SeasonalEvent.current().name, "Badges" }
				: new String[] { "Today", "Badges" };
	}

	/** The tab's meaning: 0 today, 1 event, 2 badges. */
	private int kind(int t) {
		return SeasonalEvent.current() != null ? t : (t == 0 ? 0 : 2);
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		if (tab >= tabs().length) {
			tab = 0;
		}
		this.panelW = Math.min(340, this.width - 12);
		this.panelH = Math.min(this.height - 34, 236);
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH - 26) / 2.0F);
		int by = (int) (this.panelY + this.panelH) + 4, cx = this.width / 2;
		this.buttonList.add(new GuiButton(ID_DONE, cx + 2, by, 98, 20, "Done"));
		this.buttonList.add(new GuiButton(ID_TRACKER, cx - 100, by, 98, 20, trackerLabel()));
	}

	private static String trackerLabel() {
		return ChallengeTrackerModule.shown() ? "Tracker: On" : "Tracker: Off";
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		if (button.id == ID_DONE) {
			this.mc.displayGuiScreen(this.parent);
		} else if (button.id == ID_TRACKER) {
			ChallengeTrackerModule.flip();
			button.displayString = trackerLabel();
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 1) {
			this.mc.displayGuiScreen(this.parent);
		}
	}

	private float tabX(int i) {
		return this.panelX + 10 + i * ((this.panelW - 20) / tabs().length);
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		super.mouseClicked(mouseX, mouseY, mouseButton);
		float tw = (this.panelW - 20) / tabs().length;
		for (int i = 0; i < tabs().length; i++) {
			if (mouseX >= tabX(i) && mouseX < tabX(i) + tw - 3 && mouseY >= this.panelY + 24 && mouseY < this.panelY + 24 + TAB_H) {
				tab = i;
			}
		}
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		float x = this.panelX, y = this.panelY, w = this.panelW;
		AeroPanel.draw(x, y, w, this.panelH, a);
		this.fontRendererObj.drawStringWithShadow("Challenges", x + 10, y + 8, Theme.accentLight);
		String[] tabs = tabs();
		float tw = (w - 20) / tabs.length;
		for (int i = 0; i < tabs.length; i++) {
			boolean on = i == tab;
			boolean over = mouseX >= tabX(i) && mouseX < tabX(i) + tw - 3 && mouseY >= y + 24 && mouseY < y + 24 + TAB_H;
			RenderUtil.roundedRect(tabX(i), y + 24, tw - 3, TAB_H, 6.0F, on ? Theme.accent : over ? 0xFF2A3342 : 0xFF1B2230);
			TextUtil.drawCentered(this.fontRendererObj, TextUtil.trim(this.fontRendererObj, tabs[i], (int) tw - 8),
					tabX(i) + (tw - 3) / 2.0F, y + 28, on ? 0xFFFFFFFF : Theme.text);
		}
		switch (kind(tab)) {
		case 0:
			drawToday(x, y + 46, w);
			break;
		case 1:
			drawEvent(x, y + 46, w, a);
			break;
		default:
			drawBadges(x, y + 46, w, mouseX, mouseY);
			break;
		}
		super.drawScreen(mouseX, mouseY, partialTicks);
	}

	private void drawRow(float x, float y, float w, String tag, int tagColor, Challenge c, int have, boolean done) {
		RenderUtil.roundedRect(x, y, w, 30, 6.0F, done ? 0xFF15302A : 0xFF1B2230);
		if (tag != null) {
			RenderUtil.roundedRect(x + 6, y + 6, 42, 11, 5.0F, Theme.withAlpha(tagColor, 0.25F));
			TextUtil.drawCentered(this.fontRendererObj, tag, x + 27, y + 8, tagColor);
		}
		float tx = tag != null ? x + 54 : x + 8;
		TextUtil.drawTrimmed(this.fontRendererObj, c.title, tx, y + 7, (int) (x + w - tx - 52), done ? Theme.success : Theme.text);
		String count = done ? "Done!" : have + " / " + c.target;
		this.fontRendererObj.drawString(count, (int) (x + w - 8 - this.fontRendererObj.getStringWidth(count)), (int) y + 7,
				done ? Theme.success : Theme.textFaded);
		float bw = w - (tx - x) - 8, p = Math.min(1.0F, have / (float) c.target);
		RenderUtil.roundedRect(tx, y + 20, bw, 4, 2.0F, 0xFF0E131A);
		if (p > 0) {
			RenderUtil.roundedRect(tx, y + 20, Math.max(4, bw * p), 4, 2.0F, done ? Theme.success : Theme.accent);
		}
	}

	private void drawToday(float x, float y, float w) {
		Challenge[] today = Challenges.today();
		for (int i = 0; i < 3; i++) {
			drawRow(x + 10, y + i * 34, w - 20, TIERS[i], TIER_COLORS[i], today[i], Challenges.dailyProgress(i), Challenges.dailyDone(i));
		}
		long ms = Challenges.msUntilTomorrow();
		long h = ms / 3600000L, m = ms / 60000L % 60L;
		int s = Challenges.streak();
		float ty = y + 3 * 34 + 6;
		this.fontRendererObj.drawString("Streak: " + s + (s == 1 ? " day" : " days") + " in a row", (int) x + 12, (int) ty,
				s > 0 ? 0xFFFDBA74 : Theme.textFaded);
		String next = "New challenges in " + (h > 0 ? h + "h " : "") + m + "m";
		this.fontRendererObj.drawString(next, (int) (x + w - 12 - this.fontRendererObj.getStringWidth(next)), (int) ty, Theme.textFaded);
		TextUtil.drawCentered(this.fontRendererObj, "They count in your worlds, friends' worlds and servers.", x + w / 2.0F, ty + 16,
				Theme.textFaded);
		TextUtil.drawCentered(this.fontRendererObj, "Finish all 3 every day to grow your streak.", x + w / 2.0F, ty + 27, Theme.textFaded);
	}

	private void drawEvent(float x, float y, float w, float a) {
		SeasonalEvent ev = SeasonalEvent.current();
		if (ev == null) {
			return;
		}
		// the reward hat, turning slowly
		float hx = x + 40, hy = y + 26;
		RenderUtil.roundedRect(x + 10, y, 60, 52, 8.0F, 0xFF1B2230);
		GlStateManager.pushMatrix();
		GlStateManager.translate(hx, hy + 8, 120.0F);
		GlStateManager.scale(-40.0F, 40.0F, 40.0F);
		GlStateManager.rotate(-20.0F, 1.0F, 0.0F, 0.0F);
		GlStateManager.rotate((System.currentTimeMillis() % 8000L) * 0.045F, 0.0F, 1.0F, 0.0F);
		// (hats sit on top of the head: lower them into view; the pumpkin covers the head, so less)
		GlStateManager.translate(0.0F, "Pumpkin Head".equals(ev.reward) ? 0.22F : 0.5F, 0.0F);
		GlStateManager.clear(256);
		GlStateManager.enableDepth();
		GlStateManager.disableTexture2D();
		GlStateManager.disableCull();
		LayerAeroCosmetics.drawHat(ev.reward, this.mc.player == null ? 0 : this.mc.player.ticksExisted);
		GlStateManager.enableCull();
		GlStateManager.enableTexture2D();
		GlStateManager.disableDepth();
		GlStateManager.popMatrix();
		boolean have = Challenges.unlocked(ev.reward);
		this.fontRendererObj.drawStringWithShadow(ev.name, x + 78, y + 4, Theme.accentLight);
		this.fontRendererObj.drawString(ev.until(), (int) x + 78, (int) y + 16, Theme.textFaded);
		TextUtil.drawTrimmed(this.fontRendererObj, have ? "You unlocked the " + ev.reward + "!" : "Reward: the " + ev.reward
				+ " (free, yours to keep)", x + 78, y + 30, (int) w - 88, have ? Theme.success : Theme.text);
		Challenge[] cs = ev.challenges();
		for (int i = 0; i < 3; i++) {
			drawRow(x + 10, y + 58 + i * 34, w - 20, null, 0, cs[i], Challenges.eventProgress(i), Challenges.eventDone(i));
		}
	}

	private void drawBadges(float x, float y, float w, int mouseX, int mouseY) {
		Badges.Badge[] all = Badges.ALL;
		int cols = 4;
		float cw = (w - 20 - (cols - 1) * 4) / cols, ch = 40;
		String hover = null;
		for (int i = 0; i < all.length; i++) {
			float bx = x + 10 + (i % cols) * (cw + 4), by = y + (i / cols) * (ch + 4);
			Badges.Badge b = all[i];
			float p = b.progress();
			boolean got = p >= 1.0F;
			RenderUtil.roundedRect(bx, by, cw, ch, 6.0F, got ? 0xFF1E3A5F : 0xFF1B2230);
			RenderUtil.circle(bx + cw / 2.0F, by + 11, 7.0F, got ? 0xFFFACC15 : 0xFF3A4658);
			TextUtil.drawCentered(this.fontRendererObj, b.name.substring(0, 1), bx + cw / 2.0F, by + 7, got ? 0xFF3B2A05 : 0xFF8B949E);
			TextUtil.drawCentered(this.fontRendererObj, TextUtil.trim(this.fontRendererObj, b.name, (int) cw - 4), bx + cw / 2.0F, by + 21,
					got ? Theme.text : Theme.textFaded);
			if (!got) {
				RenderUtil.roundedRect(bx + 6, by + 33, cw - 12, 3, 1.5F, 0xFF0E131A);
				if (p > 0) {
					RenderUtil.roundedRect(bx + 6, by + 33, Math.max(3, (cw - 12) * p), 3, 1.5F, Theme.accent);
				}
			}
			if (mouseX >= bx && mouseX < bx + cw && mouseY >= by && mouseY < by + ch) {
				hover = b.desc + (got ? "  (earned)" : "  (" + Math.round(p * 100) + "%)");
			}
		}
		int earnedEvents = 0;
		for (SeasonalEvent e : SeasonalEvent.ALL) {
			for (int yr = 2026; yr <= 2040; yr++) {
				if (Challenges.hasBadge(e.key + "-" + yr)) {
					earnedEvents++;
				}
			}
		}
		float ty = y + ((all.length + cols - 1) / cols) * (ch + 4) + 2;
		String line = hover != null ? hover : "Event badges: " + earnedEvents + ". Point at a badge to see how to earn it.";
		TextUtil.drawCentered(this.fontRendererObj, TextUtil.trim(this.fontRendererObj, line, (int) w - 16), x + w / 2.0F, ty,
				hover != null ? Theme.text : Theme.textFaded);
	}
}
