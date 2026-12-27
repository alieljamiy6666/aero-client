package net.minecraft.client.gui;

import java.io.IOException;

import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;

/**
 * Aero Client (Minecraft 1.20 batch 17): 1.20's Accessibility Settings: subtitles, view bobbing, chat opacity,
 * distortion effects, FOV effects, damage tilt, glint speed and strength, and hiding lightning flashes.
 */
public class GuiAeroAccessibility extends GuiScreen {
	private static final GameSettings.Options[] OPTIONS = { GameSettings.Options.SHOW_SUBTITLES, GameSettings.Options.VIEW_BOBBING,
			GameSettings.Options.AERO_DISTORTION, GameSettings.Options.AERO_FOV_EFFECTS, GameSettings.Options.AERO_DAMAGE_TILT,
			GameSettings.Options.AERO_HIDE_LIGHTNING, GameSettings.Options.AERO_GLINT_SPEED, GameSettings.Options.AERO_GLINT_STRENGTH,
			GameSettings.Options.CHAT_OPACITY };
	private final GuiScreen parent;
	private final GameSettings settings;
	private String title = "Accessibility Settings";

	public GuiAeroAccessibility(GuiScreen parent, GameSettings settings) {
		this.parent = parent;
		this.settings = settings;
	}

	public void initGui() {
		this.title = I18n.format("options.accessibility.title").replace("...", "");
		this.buttonList.clear();
		int i = 0;

		for (GameSettings.Options o : OPTIONS) {
			int x = this.width / 2 - 155 + i % 2 * 160, y = this.height / 6 - 12 + 24 * (i >> 1);

			if (o.getEnumFloat()) {
				this.buttonList.add(new GuiOptionSlider(o.returnEnumOrdinal(), x, y, o));
			} else {
				this.buttonList.add(new GuiOptionButton(o.returnEnumOrdinal(), x, y, o, this.settings.getKeyBinding(o)));
			}

			++i;
		}

		this.buttonList.add(new GuiButton(200, this.width / 2 - 100, this.height / 6 + 168, I18n.format("gui.done")));
	}

	protected void actionPerformed(GuiButton button) throws IOException {
		if (!button.enabled) {
			return;
		}

		if (button.id < 100 && button instanceof GuiOptionButton) {
			this.settings.setOptionValue(((GuiOptionButton) button).returnEnumOptions(), 1);
			button.displayString = this.settings.getKeyBinding(GameSettings.Options.getEnumOptions(button.id));
		}

		if (button.id == 200) {
			this.mc.gameSettings.saveOptions();
			this.mc.displayGuiScreen(this.parent);
		}
	}

	public void onGuiClosed() {
		this.mc.gameSettings.saveOptions();
	}

	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		this.drawCenteredString(this.fontRendererObj, this.title, this.width / 2, 15, 16777215);
		super.drawScreen(mouseX, mouseY, partialTicks);
	}
}
