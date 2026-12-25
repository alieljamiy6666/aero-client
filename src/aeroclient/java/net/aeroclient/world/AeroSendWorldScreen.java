package net.aeroclient.world;

import java.util.ArrayList;
import java.util.List;

import net.aeroclient.gui.AeroPanel;
import net.aeroclient.social.Social;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.TextUtil;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/** Send a world: pick one of your friends who is online. They're asked first, and can say no. */
public class AeroSendWorldScreen extends GuiScreen {

	private static final int ID_BACK = 1, ID_FRIEND = 100, MAX_SHOWN = 8;

	private final GuiScreen parent;
	private final String world, shown;
	private final Animation.Fader appear = new Animation.Fader(250.0F);
	private final List<String> online = new ArrayList<>();
	private float panelX, panelY, panelW, panelH;

	public AeroSendWorldScreen(GuiScreen parent, String world, String shown) {
		this.parent = parent;
		this.world = world;
		this.shown = shown;
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		this.online.clear();
		if (Social.available()) {
			for (Social.Friend f : Social.friends) {
				if (f.online && this.online.size() < MAX_SHOWN) {
					this.online.add(f.name);
				}
			}
		}
		int rows = Math.max(1, (this.online.size() + 1) / 2);
		this.panelW = Math.min(260, this.width - 16);
		this.panelH = 74 + rows * 24 + 30;
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH) / 2.0F);
		int cx = this.width / 2, y = (int) this.panelY + 66;
		for (int i = 0; i < this.online.size(); i++) {
			this.buttonList.add(new GuiButton(ID_FRIEND + i, cx - 100 + (i % 2) * 102, y + (i / 2) * 24, 98, 20,
					TextUtil.trim(this.fontRendererObj, this.online.get(i), 90)));
		}
		this.buttonList.add(new GuiButton(ID_BACK, cx - 50, (int) (this.panelY + this.panelH) - 26, 100, 20, "Back"));
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		if (button.id == ID_BACK) {
			this.mc.displayGuiScreen(this.parent);
		} else if (button.id >= ID_FRIEND && button.id < ID_FRIEND + this.online.size()) {
			WorldTransfer.send(this.parent, this.online.get(button.id - ID_FRIEND), this.world, this.shown);
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) {
		if (keyCode == 1) {
			this.mc.displayGuiScreen(this.parent);
		}
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		AeroPanel.draw(this.panelX, this.panelY, this.panelW, this.panelH, a);
		float cx = this.width / 2.0F;
		int w = (int) this.panelW - 20;
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, "Send \"" + this.shown + "\"", cx, this.panelY + 9, w, Theme.accentLight);
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, "to a friend who is online. They're asked first.", cx,
				this.panelY + 22, w, Theme.textFaded);
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, "Through the built-in network: no IPs are shared.", cx,
				this.panelY + 33, w, Theme.textFaded);
		String note = !Social.available() ? "Log in to your Aero account to send worlds."
				: this.online.isEmpty() ? "None of your friends are online right now." : WorldTransfer.busy() ? WorldTransfer.status() : "";
		if (!note.isEmpty()) {
			TextUtil.drawCenteredTrimmed(this.fontRendererObj, note, cx, this.panelY + 50, w, Theme.text);
		}
		super.drawScreen(mouseX, mouseY, partialTicks);
	}
}
