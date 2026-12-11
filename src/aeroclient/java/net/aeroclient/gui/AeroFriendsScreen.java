package net.aeroclient.gui;

import java.io.IOException;
import java.util.List;

import net.aeroclient.module.utility.FriendsModule;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.Mouse;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;

/** Your friends: add players by name and remove them. Green dots show who's on your server now. */
public class AeroFriendsScreen extends GuiScreen {

	private static final int ID_DONE = 1, ID_ADD = 2, ID_ROW = 100, ROW_H = 18;

	private final GuiScreen parent;
	private final Animation.Fader appear = new Animation.Fader(250.0F);
	private GuiTextField nameField;
	private List<String> list;
	private int scroll, rows;
	private float panelX, panelY, panelW, panelH;
	private String status = "";
	private int statusColor = Theme.success;

	public AeroFriendsScreen(GuiScreen parent) {
		this.parent = parent;
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	public void initGui() {
		String typed = this.nameField == null ? "" : this.nameField.getText();
		this.buttonList.clear();
		this.list = FriendsModule.get().list();
		this.panelW = Math.min(280, this.width - 16);
		this.rows = Math.max(3, Math.min(8, (this.height - 120) / ROW_H));
		this.panelH = 40 + this.rows * ROW_H + 64;
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH) / 2.0F);
		this.scroll = Math.max(0, Math.min(this.scroll, this.list.size() - this.rows));
		int left = (int) this.panelX + 10, right = (int) (this.panelX + this.panelW) - 10;
		for (int r = 0; r < this.rows && this.scroll + r < this.list.size(); r++) {
			this.buttonList.add(new GuiButton(ID_ROW + this.scroll + r, right - 56, (int) this.panelY + 38 + r * ROW_H, 56, 16, "Remove"));
		}
		int bottom = (int) (this.panelY + this.panelH);
		this.nameField = new GuiTextField(0, this.fontRendererObj, left + 1, bottom - 54, right - left - 72, 18);
		this.nameField.setMaxStringLength(16);
		this.nameField.setText(typed);
		this.nameField.setFocused(true);
		this.buttonList.add(new GuiButton(ID_ADD, right - 66, bottom - 55, 66, 20, "Add"));
		this.buttonList.add(new GuiButton(ID_DONE, this.width / 2 - 50, bottom - 26, 100, 20, "Done"));
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		FriendsModule m = FriendsModule.get();
		if (button.id == ID_DONE) {
			this.mc.displayGuiScreen(this.parent);
		} else if (button.id == ID_ADD) {
			String problem = m.add(this.nameField.getText());
			if (problem == null) {
				this.status = "Added " + this.nameField.getText().trim();
				this.statusColor = Theme.success;
				this.nameField.setText("");
				this.scroll = Integer.MAX_VALUE;
			} else {
				this.status = problem;
				this.statusColor = Theme.danger;
			}
			initGui();
		} else if (button.id >= ID_ROW && button.id - ID_ROW < this.list.size()) {
			String name = this.list.get(button.id - ID_ROW);
			m.remove(name);
			this.status = "Removed " + name;
			this.statusColor = Theme.textFaded;
			initGui();
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 28 || keyCode == 156) {
			actionPerformed(new GuiButton(ID_ADD, 0, 0, ""));
			return;
		}
		if (this.nameField.textboxKeyTyped(typedChar, keyCode)) {
			return;
		}
		super.keyTyped(typedChar, keyCode);
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		super.mouseClicked(mouseX, mouseY, mouseButton);
		this.nameField.mouseClicked(mouseX, mouseY, mouseButton);
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		if (wheel != 0 && this.list.size() > this.rows) {
			this.scroll = Math.max(0, Math.min(this.list.size() - this.rows, this.scroll + (wheel > 0 ? -1 : 1)));
			initGui();
		}
	}

	@Override
	public void updateScreen() {
		this.nameField.updateCursorCounter();
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		float x = this.panelX, y = this.panelY, w = this.panelW, h = this.panelH;
		AeroPanel.draw(x, y, w, h, a);
		TextUtil.drawCentered(this.fontRendererObj, "Friends", this.width / 2.0F, y + 8, Theme.accentLight);
		TextUtil.drawCentered(this.fontRendererObj, this.list.isEmpty() ? "No friends added yet. Type a name below."
				: this.list.size() + (this.list.size() == 1 ? " friend" : " friends") + ". Green = on your server now.",
				this.width / 2.0F, y + 20, Theme.textFaded);
		FriendsModule m = FriendsModule.get();
		for (int r = 0; r < this.rows && this.scroll + r < this.list.size(); r++) {
			String name = this.list.get(this.scroll + r);
			float ry = y + 38 + r * ROW_H;
			RenderUtil.roundedRect(x + 8, ry - 1, w - 16, ROW_H - 1, 5.0F, Theme.withAlpha(0xFF1B2330, a));
			boolean on = m.isOnline(name);
			RenderUtil.roundedRect(x + 13, ry + 5, 6, 6, 3.0F, on ? Theme.success : 0xFF4B5563);
			TextUtil.drawTrimmed(this.fontRendererObj, name, x + 24, ry + 4, (int) w - 100, on ? Theme.text : Theme.textFaded);
		}
		this.nameField.drawTextBox();
		if (this.nameField.getText().isEmpty() && !this.nameField.isFocused()) {
			this.fontRendererObj.drawStringWithShadow("Player name", x + 15, y + h - 49, 0xFF6B7280);
		}
		if (!this.status.isEmpty()) {
			TextUtil.drawCentered(this.fontRendererObj, this.status, this.width / 2.0F, y + h - 33, this.statusColor);
		}
		super.drawScreen(mouseX, mouseY, partialTicks);
	}
}
