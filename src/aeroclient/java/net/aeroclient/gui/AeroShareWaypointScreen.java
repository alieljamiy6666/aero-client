package net.aeroclient.gui;

import java.util.ArrayList;
import java.util.List;

import net.aeroclient.module.utility.WaypointsModule;
import net.aeroclient.social.Party;
import net.aeroclient.social.SharedWaypoints;
import net.aeroclient.social.Social;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.TextUtil;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/** Share a waypoint: with your party, or with one friend (online friends first). */
public class AeroShareWaypointScreen extends GuiScreen {

	private static final int ID_BACK = 1, ID_PARTY = 2, ID_FRIEND = 100, MAX_SHOWN = 8;

	private final GuiScreen parent;
	private final WaypointsModule.Waypoint waypoint;
	private final Animation.Fader appear = new Animation.Fader(250.0F);
	private final List<String> names = new ArrayList<>();
	private float panelX, panelY, panelW, panelH;

	public AeroShareWaypointScreen(GuiScreen parent, WaypointsModule.Waypoint waypoint) {
		this.parent = parent;
		this.waypoint = waypoint;
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		this.names.clear();
		if (Social.available()) {
			for (int pass = 0; pass < 2; pass++) { // online first
				for (Social.Friend f : Social.friends) {
					if (f.online == (pass == 0) && this.names.size() < MAX_SHOWN) {
						this.names.add(f.name);
					}
				}
			}
		}
		boolean party = Party.inParty();
		int rows = Math.max(1, (this.names.size() + 1) / 2);
		this.panelW = Math.min(260, this.width - 16);
		this.panelH = 52 + (party ? 26 : 0) + rows * 24 + 30;
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH) / 2.0F);
		int cx = this.width / 2, y = (int) this.panelY + 44;
		if (party) {
			this.buttonList.add(new GuiButton(ID_PARTY, cx - 100, y, 200, 20, "My Party (" + Party.members().size() + ")"));
			y += 26;
		}
		for (int i = 0; i < this.names.size(); i++) {
			Social.Friend f = Social.friend(this.names.get(i));
			String label = TextUtil.trim(this.fontRendererObj, this.names.get(i), 84) + (f != null && f.online ? "" : " \u00b7");
			this.buttonList.add(new GuiButton(ID_FRIEND + i, cx - 100 + (i % 2) * 102, y + (i / 2) * 24, 98, 20, label));
		}
		this.buttonList.add(new GuiButton(ID_BACK, cx - 50, (int) (this.panelY + this.panelH) - 26, 100, 20, "Back"));
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		if (button.id == ID_BACK) {
			this.mc.displayGuiScreen(this.parent);
		} else if (button.id == ID_PARTY) {
			SharedWaypoints.sendToParty(this.waypoint);
			this.mc.displayGuiScreen(this.parent);
		} else if (button.id >= ID_FRIEND && button.id < ID_FRIEND + this.names.size()) {
			SharedWaypoints.sendToFriend(this.names.get(button.id - ID_FRIEND), this.waypoint);
			this.mc.displayGuiScreen(this.parent);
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
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, "Share \"" + this.waypoint.name + "\"", cx, this.panelY + 9, w,
				Theme.accentLight);
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, this.waypoint.x + ", " + this.waypoint.y + ", " + this.waypoint.z + " ("
				+ SharedWaypoints.dimensionName(this.waypoint.dimension) + ")", cx, this.panelY + 21, w, Theme.textFaded);
		String note = !Social.available() ? "Log in to your Aero account to share waypoints."
				: this.names.isEmpty() && !Party.inParty() ? "Add friends in Social to share with them." : "Only this place is sent.";
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, note, cx, this.panelY + 32, w, Theme.textFaded);
		super.drawScreen(mouseX, mouseY, partialTicks);
	}
}
