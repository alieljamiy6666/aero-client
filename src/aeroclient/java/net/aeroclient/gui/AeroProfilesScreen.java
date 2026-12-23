package net.aeroclient.gui;

import java.io.IOException;
import java.util.List;

import net.aeroclient.config.ConfigManager;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.GuiYesNo;
import net.minecraft.client.gui.GuiYesNoCallback;

/**
 * Profiles: separate sets of module settings, like "PvP" or "Low-end PC".
 * Click a profile to switch to it, make new ones, delete them, and share them
 * as text (Export copies the active profile, Import adds one you pasted).
 * Auto-switch: give a profile a server, and it switches on by itself when
 * you join that server.
 */
public class AeroProfilesScreen extends GuiScreen implements GuiYesNoCallback {

	private static final int ID_DONE = 1, ID_CREATE = 2, ID_IMPORT = 3, ID_EXPORT = 4, ID_DELETE = 5, ID_THIS_SERVER = 6,
			ID_PROFILE = 100;

	private final GuiScreen parent;
	private final Animation.Fader appear = new Animation.Fader(300.0F);
	private GuiTextField nameField, importField, autoField;
	private String status = "";
	private int statusColor;
	private float panelX, panelY, panelW, panelH;
	private boolean compact; // short screens: everything a little closer, so the bottom buttons stay on the screen

	public AeroProfilesScreen(GuiScreen parent) {
		this.parent = parent;
	}

	/** A position in the panel: the usual one, or the closer one on short screens. */
	private int at(int usual, int onShortScreens) {
		return this.compact ? onShortScreens : usual;
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		this.panelW = Math.min(300, this.width - 16);
		this.compact = this.height < 290;
		this.panelH = this.compact ? 238 : 258;
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH - 28) / 2.0F);
		int left = (int) this.panelX + 10, inner = (int) this.panelW - 20;
		int top = (int) this.panelY;

		List<String> names = ConfigManager.getProfileNames();
		int colW = (inner - 4) / 2;
		for (int i = 0; i < names.size(); i++) {
			String name = names.get(i);
			boolean active = name.equals(ConfigManager.getActiveProfile());
			boolean auto = !ConfigManager.getAutoServer(name).isEmpty();
			String label = name + (active && auto ? " (active, auto)" : active ? " (active)" : auto ? " (auto)" : "");
			GuiButton b = new GuiButton(ID_PROFILE + i, left + (i % 2) * (colW + 4), top + 34 + (i / 2) * (this.compact ? 22 : 24), colW, 20,
					TextUtil.trim(this.fontRendererObj, label, colW - 8));
			this.buttonList.add(b);
		}

		int fieldW = inner - 84;
		this.nameField = new GuiTextField(0, this.fontRendererObj, left + 1, top + at(136, 130), fieldW - 2, 18);
		this.nameField.setMaxStringLength(ConfigManager.MAX_PROFILE_NAME);
		this.importField = new GuiTextField(1, this.fontRendererObj, left + 1, top + at(162, 152), fieldW - 2, 18);
		this.importField.setMaxStringLength(32767);
		this.buttonList.add(new GuiButton(ID_CREATE, left + fieldW + 4, top + at(135, 129), 80, 20, "Create"));
		this.buttonList.add(new GuiButton(ID_IMPORT, left + fieldW + 4, top + at(161, 151), 80, 20, "Import"));
		this.autoField = new GuiTextField(2, this.fontRendererObj, left + 1, top + at(198, 185), fieldW - 2, 18);
		this.autoField.setMaxStringLength(200);
		this.autoField.setText(ConfigManager.getAutoServer(ConfigManager.getActiveProfile()));
		this.buttonList.add(new GuiButton(ID_THIS_SERVER, left + fieldW + 4, top + at(197, 184), 80, 20, "This Server"));

		int third = (inner - 8) / 3;
		this.buttonList.add(new GuiButton(ID_EXPORT, left, top + at(232, 214), third, 20, "Export"));
		GuiButton delete = new GuiButton(ID_DELETE, left + third + 4, top + at(232, 214), third, 20, "Delete");
		delete.enabled = names.size() > 1;
		this.buttonList.add(delete);
		this.buttonList.add(new GuiButton(ID_DONE, left + (third + 4) * 2, top + at(232, 214), third, 20, "Done"));
	}

	private void setStatus(String text, boolean good) {
		this.status = text;
		this.statusColor = good ? Theme.success : Theme.danger;
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		if (button.id >= ID_PROFILE) {
			List<String> names = ConfigManager.getProfileNames();
			int i = button.id - ID_PROFILE;
			if (i < names.size()) {
				ConfigManager.switchProfile(names.get(i));
				setStatus("Switched to " + names.get(i), true);
				refresh();
			}
			return;
		}
		switch (button.id) {
		case ID_CREATE: {
			String problem = ConfigManager.createProfile(this.nameField.getText(), true);
			if (problem == null) {
				setStatus("Made \"" + this.nameField.getText().trim() + "\" (a copy of your current settings)", true);
				this.nameField.setText("");
				refresh();
			} else {
				setStatus(problem, false);
			}
			break;
		}
		case ID_IMPORT:
			try {
				String name = ConfigManager.importProfile(this.importField.getText());
				setStatus("Imported as \"" + name + "\". Click it to use it.", true);
				this.importField.setText("");
				refresh();
			} catch (IllegalArgumentException e) {
				setStatus(e.getMessage(), false);
			}
			break;
		case ID_THIS_SERVER: {
			net.minecraft.client.multiplayer.ServerData data = this.mc.getCurrentServerData();
			if (data == null || this.mc.isSingleplayer() || data.serverIP == null) {
				setStatus("Join a server first, or type its address", false);
			} else {
				this.autoField.setText(data.serverIP);
				autoChanged();
			}
			break;
		}
		case ID_EXPORT:
			setClipboardString(ConfigManager.exportProfile(ConfigManager.getActiveProfile()));
			setStatus("Copied \"" + ConfigManager.getActiveProfile() + "\" - paste it anywhere to share it", true);
			break;
		case ID_DELETE:
			this.mc.displayGuiScreen(new GuiYesNo(this, "Delete the profile \"" + ConfigManager.getActiveProfile() + "\"?",
					"This can't be undone.", 0));
			break;
		case ID_DONE:
			this.mc.displayGuiScreen(this.parent);
			break;
		default:
			break;
		}
	}

	@Override
	public void confirmClicked(boolean result, int id) {
		if (result) {
			String name = ConfigManager.getActiveProfile();
			if (ConfigManager.deleteProfile(name)) {
				setStatus("Deleted \"" + name + "\"", true);
			}
		}
		this.mc.displayGuiScreen(this);
	}

	/** The auto-switch server was typed or filled in: save it for the active profile. */
	private void autoChanged() {
		String profile = ConfigManager.getActiveProfile(), text = this.autoField.getText().trim();
		if (!text.equals(ConfigManager.getAutoServer(profile))) {
			ConfigManager.setAutoServer(profile, text);
			setStatus(text.isEmpty() ? "\"" + profile + "\" won't switch by itself"
					: "\"" + profile + "\" switches on by itself on " + text, true);
			refreshKeepAuto();
		}
	}

	private void refreshKeepAuto() {
		String auto = this.autoField.getText();
		boolean focused = this.autoField.isFocused();
		refresh();
		this.autoField.setText(auto);
		this.autoField.setFocused(focused);
	}

	/** Rebuilds the buttons (profile names changed) but keeps whatever was typed. */
	private void refresh() {
		String name = this.nameField.getText(), imported = this.importField.getText();
		initGui();
		this.nameField.setText(name);
		this.importField.setText(imported);
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (this.nameField.textboxKeyTyped(typedChar, keyCode) || this.importField.textboxKeyTyped(typedChar, keyCode)) {
			return;
		}
		if (this.autoField.textboxKeyTyped(typedChar, keyCode)) {
			autoChanged();
			return;
		}
		if (keyCode == 1) { // Escape goes back to where you came from (like Done), not out to the game
			this.mc.displayGuiScreen(this.parent);
			return;
		}
		super.keyTyped(typedChar, keyCode);
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		super.mouseClicked(mouseX, mouseY, mouseButton);
		this.nameField.mouseClicked(mouseX, mouseY, mouseButton);
		this.importField.mouseClicked(mouseX, mouseY, mouseButton);
		this.autoField.mouseClicked(mouseX, mouseY, mouseButton);
	}

	@Override
	public void updateScreen() {
		this.nameField.updateCursorCounter();
		this.importField.updateCursorCounter();
		this.autoField.updateCursorCounter();
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		float x = this.panelX, y = this.panelY, w = this.panelW, h = this.panelH;

		RenderUtil.shadow(x, y + 2, w, h, 10, 12, Theme.withAlpha(0xFF000000, 0.5F * a));
		RenderUtil.roundedRect(x, y, w, h, 10, Theme.withAlpha(0xFF2B3646, a));
		RenderUtil.roundedRectGradient(x + 1, y + 1, w - 2, h - 2, 9, Theme.withAlpha(0xFF151B24, 0.97F * a),
				Theme.withAlpha(0xFF0E1218, 0.97F * a));

		TextUtil.drawCentered(this.fontRendererObj, "Profiles", this.width / 2.0F, y + 8, Theme.accentLight);
		TextUtil.drawCentered(this.fontRendererObj, "Click one to switch. Your changes save on their own.",
				this.width / 2.0F, y + 20, Theme.textFaded);

		float labelY = y + at(126, 120);
		this.fontRendererObj.drawStringWithShadow("New profile (copies your current settings):", x + 11, labelY, Theme.textFaded);
		this.nameField.drawTextBox();
		this.importField.drawTextBox();
		if (this.importField.getText().isEmpty() && !this.importField.isFocused()) {
			this.fontRendererObj.drawStringWithShadow("Paste a shared profile here (Ctrl+V)", x + 15, y + at(167, 157), 0xFF6B7280);
		}
		this.fontRendererObj.drawStringWithShadow(TextUtil.trim(this.fontRendererObj,
				"Auto-switch: use \"" + ConfigManager.getActiveProfile() + "\" when I join", (int) w - 22), x + 11, y + at(187, 175),
				Theme.textFaded);
		this.autoField.drawTextBox();
		if (this.autoField.getText().isEmpty() && !this.autoField.isFocused()) {
			this.fontRendererObj.drawStringWithShadow("A server address (empty = off)", x + 15, y + at(203, 190), 0xFF6B7280);
		}
		if (!this.status.isEmpty()) {
			TextUtil.drawCenteredTrimmed(this.fontRendererObj, this.status, this.width / 2.0F, y + at(220, 205), (int) w - 20,
					this.statusColor);
		}
		super.drawScreen(mouseX, mouseY, partialTicks);
	}
}
