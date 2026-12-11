package net.aeroclient.gui;

import java.io.IOException;

import net.aeroclient.module.utility.ServerNotesModule;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;

/** The notes for one server. Enter and the arrow keys move between lines; it saves by itself. */
public class AeroServerNotesScreen extends GuiScreen {

	private static final int ID_DONE = 1, LINE_H = 14;

	private final GuiScreen parent;
	private final String serverName, address;
	private final Animation.Fader appear = new Animation.Fader(250.0F);
	private final GuiTextField[] lines = new GuiTextField[ServerNotesModule.LINES];
	private int focused;
	private float panelX, panelY, panelW, panelH;

	public AeroServerNotesScreen(GuiScreen parent, String serverName, String address) {
		this.parent = parent;
		this.serverName = serverName == null || serverName.isEmpty() ? address : serverName;
		this.address = address;
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		String[] saved = ServerNotesModule.get().read(this.address);
		this.panelW = Math.min(320, this.width - 16);
		this.panelH = 36 + ServerNotesModule.LINES * LINE_H + 36;
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH) / 2.0F);
		for (int i = 0; i < this.lines.length; i++) {
			String keep = this.lines[i] == null ? saved[i] : this.lines[i].getText();
			GuiTextField f = new GuiTextField(i, this.fontRendererObj, (int) this.panelX + 14,
					(int) this.panelY + 32 + i * LINE_H, (int) this.panelW - 28, LINE_H);
			f.setEnableBackgroundDrawing(false);
			f.setMaxStringLength(ServerNotesModule.LINE_LENGTH);
			f.setText(keep);
			f.setFocused(i == this.focused);
			this.lines[i] = f;
		}
		this.buttonList.add(new GuiButton(ID_DONE, this.width / 2 - 50, (int) (this.panelY + this.panelH) - 26, 100, 20, "Done"));
	}

	private void save() {
		String[] out = new String[this.lines.length];
		for (int i = 0; i < out.length; i++) {
			out[i] = this.lines[i].getText();
		}
		ServerNotesModule.get().write(this.address, out);
	}

	private void focus(int i) {
		i = Math.max(0, Math.min(this.lines.length - 1, i));
		this.lines[this.focused].setFocused(false);
		this.focused = i;
		this.lines[i].setFocused(true);
		this.lines[i].setCursorPositionEnd();
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		if (button.id == ID_DONE) {
			save();
			this.mc.displayGuiScreen(this.parent);
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 1) {
			save();
			this.mc.displayGuiScreen(this.parent);
		} else if (keyCode == 200) {
			focus(this.focused - 1);
		} else if (keyCode == 208 || keyCode == 28 || keyCode == 156) {
			focus(this.focused + 1);
		} else if (keyCode == 14 && this.lines[this.focused].getText().isEmpty() && this.focused > 0) {
			focus(this.focused - 1);
		} else {
			this.lines[this.focused].textboxKeyTyped(typedChar, keyCode);
		}
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		super.mouseClicked(mouseX, mouseY, mouseButton);
		for (int i = 0; i < this.lines.length; i++) {
			int y = (int) this.panelY + 32 + i * LINE_H;
			if (mouseX >= this.panelX + 8 && mouseX < this.panelX + this.panelW - 8 && mouseY >= y - 2 && mouseY < y + LINE_H - 2) {
				focus(i);
				this.lines[i].mouseClicked(mouseX, mouseY, mouseButton);
			}
		}
	}

	@Override
	public void onGuiClosed() {
		save();
	}

	@Override
	public void updateScreen() {
		this.lines[this.focused].updateCursorCounter();
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		float x = this.panelX, y = this.panelY, w = this.panelW;
		AeroPanel.draw(x, y, w, this.panelH, a);
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, "Notes: " + this.serverName, this.width / 2.0F, y + 8,
				(int) w - 20, Theme.accentLight);
		TextUtil.drawCentered(this.fontRendererObj, "Point at the server in the server list to see them", this.width / 2.0F,
				y + 19, Theme.textFaded);
		AeroPanel.inset(x + 8, y + 29, w - 16, ServerNotesModule.LINES * LINE_H + 4, 6.0F, a);
		for (int i = 0; i < this.lines.length; i++) {
			float ly = y + 32 + i * LINE_H;
			if (i == this.focused) {
				RenderUtil.roundedRect(x + 10, ly - 2, w - 20, LINE_H, 3.0F, Theme.withAlpha(Theme.accent, 0.10F));
			}
			this.lines[i].drawTextBox();
		}
		super.drawScreen(mouseX, mouseY, partialTicks);
	}
}
