package net.aeroclient.module.hud;

import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.HudModule;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.minecraft.client.gui.FontRenderer;

/**
 * Shows how far along you are breaking a block, as a percentage and a bar
 * under the crosshair, so you know when a slow block (obsidian, ores with a
 * bad pick) is almost done. It's the same progress the cracks on the block
 * show, just easier to read.
 */
public class BreakProgressModule extends HudModule {

	private static final float BAR_W = 60.0F, BAR_H = 3.0F;

	private final BooleanSetting bar = add(new BooleanSetting("Show Bar", "Show a bar under the percentage.", true));

	private int shownPercent = -1;
	private String text = "";

	public BreakProgressModule() {
		super("Break Progress", "Shows how far along breaking a block is.", 0, Anchor.CENTER, 0.0F, 0.07F);
	}

	private float progress() {
		if (isPreview() || this.mc.playerController == null) {
			return 0.63F;
		}
		return this.mc.playerController.getIsHittingBlock() ? this.mc.playerController.aeroBlockDamage() : 0.0F;
	}

	@Override
	protected boolean hasContent() {
		return isPreview() || progress() > 0.0F;
	}

	@Override
	protected float getContentWidth() {
		return this.bar.isOn() ? BAR_W : this.mc.fontRendererObj.getStringWidth("100%");
	}

	@Override
	protected float getContentHeight() {
		return this.bar.isOn() ? 9.0F + 2.0F + BAR_H : 9.0F;
	}

	@Override
	protected void renderContent(boolean editing) {
		float p = Math.max(0.0F, Math.min(1.0F, progress()));
		if (editing && p <= 0.0F) {
			p = 0.63F; // an example while moving it in the HUD editor
		}
		int percent = Math.round(p * 100.0F);
		if (percent != this.shownPercent) {
			this.shownPercent = percent;
			this.text = percent + "%";
		}
		FontRenderer font = this.mc.fontRendererObj;
		float w = getContentWidth();
		font.drawString(this.text, (w - font.getStringWidth(this.text)) / 2.0F, 0.0F, Theme.text, true);
		if (this.bar.isOn()) {
			float y = 11.0F;
			RenderUtil.roundedRect(0.0F, y, BAR_W, BAR_H, 1.5F, 0x60000000);
			if (p > 0.0F) {
				int color = Theme.mix(Theme.accent, Theme.success, p);
				RenderUtil.roundedRect(0.0F, y, Math.max(BAR_H, BAR_W * p), BAR_H, 1.5F, color);
			}
		}
	}
}
