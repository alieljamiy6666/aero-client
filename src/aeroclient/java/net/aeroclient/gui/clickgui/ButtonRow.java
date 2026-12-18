package net.aeroclient.gui.clickgui;

import net.aeroclient.module.setting.ButtonSetting;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.minecraft.client.gui.FontRenderer;

/** A button in a module's settings (a {@link ButtonSetting}), like "Open Waypoints". */
final class ButtonRow extends SettingRow {

	private final ButtonSetting button;

	ButtonRow(SettingsPanel panel, ButtonSetting button) {
		super(panel, button.getName(), button.getDescription(), button); // kept for its tab, heading and search
		this.button = button;
	}

	@Override
	boolean isVisible() {
		return this.button.isVisible();
	}

	@Override
	float getHeight() {
		return 24.0F;
	}

	@Override
	boolean isOverLine(float mx, float my) {
		return Widgets.inside(mx, my, this.x, this.y + 3, this.w, 18);
	}

	@Override
	void draw(FontRenderer font, float mx, float my, float alpha) {
		boolean over = this.panel.isInteractive() && isOverLine(mx, my);
		float h = this.hover.update(over);
		if (over) {
			Widgets.handCursor();
		}
		RenderUtil.roundedRect(this.x, this.y + 3, this.w, 18, 9.0F,
				Widgets.fade(Theme.mix(0xFF2E3A4B, Theme.accent, 0.35F + 0.65F * h), alpha));
		RenderUtil.roundedRect(this.x + 1, this.y + 4, this.w - 2, 16, 8.0F,
				Widgets.fade(Theme.mix(0xFF121820, Theme.mix(0xFF121820, Theme.accent, 0.25F), h), alpha));
		Widgets.textCentered(font, this.label, this.x + this.w / 2.0F, this.y + 8, Theme.mix(Theme.accentLight, 0xFFFFFFFF, h),
				alpha);
	}

	@Override
	boolean mouseClicked(float mx, float my, int button) {
		if (button != 0 || !isOverLine(mx, my)) {
			return false;
		}
		Widgets.click(1.0F);
		this.button.press();
		return true;
	}
}
