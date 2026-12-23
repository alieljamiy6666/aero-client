package net.aeroclient.gui;

import java.io.IOException;
import java.util.List;

import net.aeroclient.benchmark.Benchmark;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.Mouse;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/**
 * The FPS Benchmark screen: what the test does, the newest result in big
 * numbers, and the earlier results with the settings they were run with, so a
 * change can be compared. Opens from the Aero menu, and by itself when a test
 * finishes.
 */
public class AeroBenchmarkScreen extends GuiScreen {

	private static final int ID_START = 0, ID_CLEAR = 1, ID_BACK = 2;
	private static final int ROW_H = 24;

	private final GuiScreen parent;
	private final boolean justFinished;
	private final Animation.Fader appear = new Animation.Fader(260.0F);
	private final ScrollArea scroll = new ScrollArea();
	private float panelX, panelY, panelW, panelH, listTop;
	private GuiButton clearButton;
	private long clearArmedAt;

	/** parent: where Back goes (null closes the menu); justFinished: a test just ended, so its result is highlighted. */
	public AeroBenchmarkScreen(GuiScreen parent, boolean justFinished) {
		this.parent = parent;
		this.justFinished = justFinished;
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		this.panelW = Math.min(340, this.width - 16);
		int count = Benchmark.results().size();
		// only as tall as what it shows: the explanation, or the result and the earlier ones
		int wanted = count == 0 ? 78 : 98 + Math.max(1, count - 1) * ROW_H + 6;
		this.panelH = Math.min(wanted, this.height - 40);
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH - 28) / 2.0F);
		this.listTop = this.panelY + 98;
		this.scroll.setBounds(this.panelX + 10, this.listTop, this.panelW - 20, this.panelY + this.panelH - 6 - this.listTop);
		this.scroll.setContentHeight(Math.max(0, Benchmark.results().size() - 1) * ROW_H);
		int by = (int) (this.panelY + this.panelH) + 6;
		boolean canStart = Benchmark.canStart();
		GuiButton start = new GuiButton(ID_START, this.width / 2 - 154, by, 100, 20,
				canStart ? (Benchmark.results().isEmpty() ? "Start" : "Run Again") : "Needs a world"); // (fits the button)
		start.enabled = canStart;
		this.buttonList.add(start);
		this.clearButton = new GuiButton(ID_CLEAR, this.width / 2 - 50, by, 100, 20, "Clear Results");
		this.clearButton.enabled = !Benchmark.results().isEmpty();
		this.buttonList.add(this.clearButton);
		this.buttonList.add(new GuiButton(ID_BACK, this.width / 2 + 54, by, 100, 20, this.parent == null ? "Done" : "Back"));
		this.clearArmedAt = 0L;
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		switch (button.id) {
		case ID_START:
			Benchmark.start();
			break;
		case ID_CLEAR:
			if (this.clearArmedAt == 0L) {
				this.clearArmedAt = System.currentTimeMillis();
				button.displayString = "Click again";
			} else {
				Benchmark.clearResults();
				initGui();
			}
			break;
		default:
			this.mc.displayGuiScreen(this.parent);
			break;
		}
	}

	@Override
	public void updateScreen() {
		if (this.clearArmedAt != 0L && System.currentTimeMillis() - this.clearArmedAt > 3000L) {
			this.clearArmedAt = 0L;
			this.clearButton.displayString = "Clear Results";
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 1) {
			this.mc.displayGuiScreen(this.parent);
		}
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		this.scroll.scroll(Mouse.getEventDWheel());
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		if (mouseButton == 0 && this.scroll.mouseClicked(mouseX, mouseY)) {
			return;
		}
		super.mouseClicked(mouseX, mouseY, mouseButton);
	}

	@Override
	protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
		this.scroll.mouseDragged(mouseY);
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int state) {
		this.scroll.mouseReleased();
		super.mouseReleased(mouseX, mouseY, state);
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		AeroPanel.draw(this.panelX, this.panelY, this.panelW, this.panelH, a);
		float cx = this.width / 2.0F;
		TextUtil.drawCentered(this.fontRendererObj, "FPS Benchmark", cx, this.panelY + 10, Theme.withAlpha(0xFFFFFFFF, a));

		List<Benchmark.Result> results = Benchmark.results();
		if (results.isEmpty()) {
			String[] lines = { "A 20-second test: your camera turns once around while",
					"every frame is timed. Change a setting, run it again", "and compare. Start it in the world you play in." };
			for (int i = 0; i < lines.length; i++) {
				TextUtil.drawCentered(this.fontRendererObj, lines[i], cx, this.panelY + 32 + i * 11,
						Theme.withAlpha(Theme.textFaded, a));
			}
			super.drawScreen(mouseX, mouseY, partialTicks);
			return;
		}

		// the newest result, big
		Benchmark.Result last = results.get(0);
		String label = this.justFinished ? "YOUR RESULT" : "LAST RESULT";
		int labelColor = Theme.accentLight;
		if (results.size() > 1) {
			// compared with the run before it
			int d = Math.round(last.average) - Math.round(results.get(1).average);
			if (d != 0) {
				label += "  " + (d > 0 ? "+" : "") + d + " FPS vs the run before";
				labelColor = d > 0 ? Theme.success : Theme.danger;
			}
		}
		TextUtil.drawCentered(this.fontRendererObj, label, cx, this.panelY + 26, Theme.withAlpha(labelColor, a));
		drawBig(Math.round(last.average) + "", "average FPS", cx - 60, this.panelY + 40, Theme.accent, a);
		drawBig(Math.round(last.low) + "", "1% low FPS", cx + 60, this.panelY + 40, lowColor(last), a);
		TextUtil.drawCentered(this.fontRendererObj, last.setup, cx, this.panelY + 74, Theme.withAlpha(Theme.textFaded, a));
		RenderUtil.rect(this.panelX + 14, this.panelY + 89, this.panelX + this.panelW - 14, this.panelY + 90,
				Theme.withAlpha(0xFFFFFFFF, 0.08F * a));

		// earlier results
		this.scroll.begin();
		float y = this.listTop - this.scroll.offset();
		if (results.size() == 1) {
			TextUtil.drawCentered(this.fontRendererObj, "Earlier results will show here.", cx, y + 6,
					Theme.withAlpha(Theme.textFaded, 0.7F * a));
		}
		for (int i = 1; i < results.size(); i++) {
			Benchmark.Result r = results.get(i);
			float rx = this.panelX + 16, rw = this.panelW - 32;
			RenderUtil.roundedRect(rx, y + 1, rw, ROW_H - 3, 6.0F, Theme.withAlpha(0xFFFFFFFF, 0.04F * a));
			this.fontRendererObj.drawStringWithShadow(Math.round(r.average) + " FPS", rx + 8, y + 4,
					Theme.withAlpha(0xFFFFFFFF, a));
			this.fontRendererObj.drawStringWithShadow("low " + Math.round(r.low), rx + 62, y + 4,
					Theme.withAlpha(Theme.textFaded, a));
			String when = ago(r.time);
			this.fontRendererObj.drawStringWithShadow(when, rx + rw - 8 - this.fontRendererObj.getStringWidth(when), y + 4,
					Theme.withAlpha(0xFF6B7280, a));
			String setup = this.fontRendererObj.trimStringToWidth(r.setup, (int) rw - 16);
			this.fontRendererObj.drawString(setup, (int) rx + 8, (int) y + 13, Theme.withAlpha(0xFF6B7280, a));
			y += ROW_H;
		}
		this.scroll.end(a, mouseX, mouseY);
		super.drawScreen(mouseX, mouseY, partialTicks);
	}

	/** "just now", "5 min ago", "3 h ago" or "2 days ago". */
	private static String ago(long time) {
		long minutes = Math.max(0L, (System.currentTimeMillis() - time) / 60000L);
		if (minutes < 1) {
			return "just now";
		}
		if (minutes < 60) {
			return minutes + " min ago";
		}
		if (minutes < 48 * 60) {
			return (minutes / 60) + " h ago";
		}
		return (minutes / (24 * 60)) + " days ago";
	}

	/** Green if the slowest frames are close to the average (smooth), yellow or red if not (stutters). */
	private static int lowColor(Benchmark.Result r) {
		float ratio = r.average > 0.0F ? r.low / r.average : 1.0F;
		return ratio > 0.6F ? Theme.success : (ratio > 0.35F ? 0xFFFBBF24 : Theme.danger);
	}

	private void drawBig(String number, String caption, float centerX, float y, int color, float a) {
		net.lax1dude.eaglercraft.opengl.GlStateManager.pushMatrix();
		net.lax1dude.eaglercraft.opengl.GlStateManager.translate(centerX, y, 0.0F);
		net.lax1dude.eaglercraft.opengl.GlStateManager.scale(2.0F, 2.0F, 1.0F);
		TextUtil.drawCentered(this.fontRendererObj, number, 0.0F, 0.0F, Theme.withAlpha(color, a));
		net.lax1dude.eaglercraft.opengl.GlStateManager.popMatrix();
		TextUtil.drawCentered(this.fontRendererObj, caption, centerX, y + 19, Theme.withAlpha(Theme.textFaded, a));
	}
}
