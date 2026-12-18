package net.aeroclient.gui;

import java.util.List;

import net.aeroclient.module.utility.RecentServersModule;
import net.aeroclient.module.utility.RecentServersModule.Recent;
import net.aeroclient.server.Servers;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.ServerData;

/** The last servers you played on, newest first, each with a Join button. */
public class AeroRecentServersScreen extends GuiScreen {

	private static final int ID_DONE = 1, ID_CLEAR = 2, ID_JOIN = 100, ROW_H = 24;

	private final GuiScreen parent;
	private final Animation.Fader appear = new Animation.Fader(250.0F);
	private List<Recent> list;
	private int rows;
	private float panelX, panelY, panelW, panelH;

	public AeroRecentServersScreen(GuiScreen parent) {
		this.parent = parent;
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		this.list = RecentServersModule.get().list();
		this.panelW = Math.min(320, this.width - 16);
		this.rows = Math.max(1, Math.min(this.list.size(), Math.min(8, (this.height - 90) / ROW_H)));
		this.panelH = 40 + Math.max(1, this.rows) * ROW_H + 34;
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH) / 2.0F);
		int right = (int) (this.panelX + this.panelW) - 10;
		for (int r = 0; r < this.rows && r < this.list.size(); r++) {
			this.buttonList.add(new GuiButton(ID_JOIN + r, right - 50, (int) this.panelY + 39 + r * ROW_H, 50, 20, "Join"));
		}
		int bottom = (int) (this.panelY + this.panelH) - 26;
		GuiButton clear = new GuiButton(ID_CLEAR, this.width / 2 - 104, bottom, 100, 20, "Clear List");
		clear.enabled = !this.list.isEmpty();
		this.buttonList.add(clear);
		this.buttonList.add(new GuiButton(ID_DONE, this.width / 2 + 4, bottom, 100, 20, "Done"));
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws java.io.IOException {
		if (keyCode == 1) { // Escape goes back to where you came from, not out to the game
			this.mc.displayGuiScreen(this.parent);
			return;
		}
		super.keyTyped(typedChar, keyCode);
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		if (button.id == ID_DONE) {
			this.mc.displayGuiScreen(this.parent);
		} else if (button.id == ID_CLEAR) {
			RecentServersModule.get().clear();
			initGui();
		} else if (button.id >= ID_JOIN && button.id - ID_JOIN < this.list.size()) {
			Recent r = this.list.get(button.id - ID_JOIN);
			Servers.connect(this.mc, new ServerData(r.name, r.address, false));
		}
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		float x = this.panelX, y = this.panelY, w = this.panelW;
		AeroPanel.draw(x, y, w, this.panelH, a);
		TextUtil.drawCentered(this.fontRendererObj, "Recent Servers", this.width / 2.0F, y + 8, Theme.accentLight);
		TextUtil.drawCentered(this.fontRendererObj, "The servers you played on last, newest first", this.width / 2.0F, y + 20,
				Theme.textFaded);
		if (this.list.isEmpty()) {
			TextUtil.drawCentered(this.fontRendererObj, "Join a server and it shows up here.", this.width / 2.0F, y + 46,
					Theme.textFaded);
		}
		for (int r = 0; r < this.rows && r < this.list.size(); r++) {
			Recent s = this.list.get(r);
			float ry = y + 38 + r * ROW_H;
			RenderUtil.roundedRect(x + 8, ry - 1, w - 16, ROW_H - 2, 5.0F, Theme.withAlpha(0xFF1B2330, a));
			TextUtil.drawTrimmed(this.fontRendererObj, s.name, x + 14, ry + 2, (int) w - 90, Theme.text);
			TextUtil.drawTrimmed(this.fontRendererObj, s.address + "  ·  " + RecentServersModule.ago(s.time), x + 14,
					ry + 12, (int) w - 90, Theme.textFaded);
		}
		super.drawScreen(mouseX, mouseY, partialTicks);
	}
}
