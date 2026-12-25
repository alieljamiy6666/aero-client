package net.aeroclient.stats;

import java.text.SimpleDateFormat;
import java.util.Date;

import net.aeroclient.gui.AeroPanel;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/** The card after you leave a world: what you did this time, in six tiles. */
public class AeroSessionRecapScreen extends GuiScreen {

	private final GuiScreen next;
	private final SessionRecap.Stats stats;
	private final Animation.Fader appear = new Animation.Fader(350.0F);
	private final String[] values = new String[6], labels = { "Played", "Walked", "Blocks Mined", "Blocks Placed",
			"Mobs Defeated", "Deaths" };
	private float panelX, panelY, panelW, panelH;

	public AeroSessionRecapScreen(GuiScreen next, SessionRecap.Stats stats) {
		this.next = next;
		this.stats = stats;
		long min = stats.minutes();
		this.values[0] = min >= 60 ? (min / 60) + "h " + (min % 60) + "m" : min + " min";
		this.values[1] = stats.distance >= 1000.0D ? ((int) (stats.distance / 100.0D)) / 10.0D + " km" : (int) stats.distance + " m";
		this.values[2] = String.valueOf(stats.mined);
		this.values[3] = String.valueOf(stats.placed);
		this.values[4] = String.valueOf(stats.mobs);
		this.values[5] = String.valueOf(stats.deaths);
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		this.panelW = Math.min(300, this.width - 16);
		this.panelH = Math.min(this.height - 8, 176);
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH) / 2.0F);
		this.buttonList.add(new GuiButton(1, this.width / 2 - 60, (int) (this.panelY + this.panelH) - 26, 120, 20, "Continue"));
	}

	/** Same as Continue (for tests). */
	public void continueNow() {
		this.mc.displayGuiScreen(this.next);
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		if (button.id == 1) {
			this.mc.displayGuiScreen(this.next);
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) {
		if (keyCode == 1 || keyCode == 28 || keyCode == 156) {
			this.mc.displayGuiScreen(this.next);
		}
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		float x = this.panelX, y = this.panelY + (1.0F - a) * 10.0F, w = this.panelW;
		AeroPanel.draw(x, y, w, this.panelH, a);
		float cx = this.width / 2.0F;
		TextUtil.drawCentered(this.fontRendererObj, "Session Recap", cx, y + 8, Theme.accentLight);
		String sub = this.stats.place + " \u00b7 " + new SimpleDateFormat("MMM d").format(new Date(this.stats.startMs))
				+ (this.stats.levels > 0 ? " \u00b7 +" + this.stats.levels + " levels" : "");
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, sub, cx, y + 20, (int) w - 20, Theme.textFaded);
		int cols = 3;
		float gap = 6, tileW = (w - 20 - gap * (cols - 1)) / cols, tileH = 44;
		for (int i = 0; i < 6; i++) {
			float tx = x + 10 + (i % cols) * (tileW + gap), ty = y + 36 + (i / cols) * (tileH + gap);
			float t = Math.max(0.0F, Math.min(1.0F, a * 1.6F - i * 0.08F));
			RenderUtil.roundedRect(tx, ty, tileW, tileH, 7.0F, Theme.withAlpha(0xFF1B2330, 0.95F * t));
			RenderUtil.roundedRect(tx, ty, 3, tileH, 1.5F, Theme.withAlpha(Theme.accent, t));
			GlStateManager.pushMatrix();
			GlStateManager.translate(tx + tileW / 2.0F, ty + 9, 0);
			GlStateManager.scale(1.6F, 1.6F, 1.0F);
			String v = this.values[i];
			this.fontRendererObj.drawStringWithShadow(v, -this.fontRendererObj.getStringWidth(v) / 2.0F, 0,
					Theme.withAlpha(0xFFF4F7FB, Math.max(0.05F, t)));
			GlStateManager.popMatrix();
			TextUtil.drawCenteredTrimmed(this.fontRendererObj, this.labels[i], tx + tileW / 2.0F, ty + 30, (int) tileW - 6,
					Theme.withAlpha(Theme.textFaded, Math.max(0.05F, t)));
		}
		super.drawScreen(mouseX, mouseY, partialTicks);
	}
}
