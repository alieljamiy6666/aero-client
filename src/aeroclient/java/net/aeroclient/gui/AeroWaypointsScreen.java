package net.aeroclient.gui;

import java.io.IOException;
import java.util.List;

import net.aeroclient.module.utility.WaypointsModule;
import net.aeroclient.module.utility.WaypointsModule.Waypoint;
import net.aeroclient.theme.Theme;
import net.aeroclient.theme.Animation;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.aeroclient.util.WorldMarker;
import net.lax1dude.eaglercraft.Mouse;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;

/**
 * Your waypoints for this world or server: add one where you're standing,
 * hide or show them, change their color (click the dot) and delete them.
 */
public class AeroWaypointsScreen extends GuiScreen {

	private static final int ID_DONE = 1, ID_ADD = 2, ID_TAKE = 3, ID_IGNORE = 4, ID_ROW = 100, ROW_H = 22;

	private final GuiScreen parent;
	private final Animation.Fader appear = new Animation.Fader(250.0F);
	private GuiTextField nameField;
	private List<Waypoint> list;
	private int scroll;
	private int rows;
	private float panelX, panelY, panelW, panelH;
	private String status = "";

	public AeroWaypointsScreen(GuiScreen parent) {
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
		WaypointsModule m = WaypointsModule.get();
		this.list = m.list();
		this.panelW = Math.min(340, this.width - 16);
		this.rows = Math.max(3, Math.min(7, (this.height - 120) / ROW_H));
		this.panelH = 44 + this.rows * ROW_H + 62;
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH) / 2.0F);
		this.scroll = Math.max(0, Math.min(this.scroll, this.list.size() - this.rows));
		int left = (int) this.panelX + 10, right = (int) (this.panelX + this.panelW) - 10;
		for (int r = 0; r < this.rows; r++) {
			int i = this.scroll + r;
			if (i >= this.list.size()) {
				break;
			}
			int y = (int) this.panelY + 40 + r * ROW_H;
			this.buttonList.add(new GuiButton(ID_ROW + i * 3 + 2, right - 118, y, 46, 18, "Share"));
			this.buttonList.add(new GuiButton(ID_ROW + i * 3, right - 70, y, 44, 18, this.list.get(i).visible ? "Hide" : "Show"));
			this.buttonList.add(new GuiButton(ID_ROW + i * 3 + 1, right - 22, y, 22, 18, "X"));
		}
		if (!net.aeroclient.social.SharedWaypoints.pending().isEmpty()) { // a waypoint a friend sent: add or ignore
			GuiButton take = new GuiButton(ID_TAKE, right - 96, (int) this.panelY + 17, 46, 16, "Add");
			take.enabled = WaypointsModule.get().worldKey() != null;
			this.buttonList.add(take);
			this.buttonList.add(new GuiButton(ID_IGNORE, right - 48, (int) this.panelY + 17, 48, 16, "Ignore"));
		}
		int bottom = (int) (this.panelY + this.panelH);
		this.nameField = new GuiTextField(0, this.fontRendererObj, left + 1, bottom - 52, right - left - 92, 18);
		this.nameField.setMaxStringLength(32);
		this.nameField.setText(typed);
		this.nameField.setFocused(true);
		this.buttonList.add(new GuiButton(ID_ADD, right - 86, bottom - 53, 86, 20, "Add Here"));
		this.buttonList.add(new GuiButton(ID_DONE, this.width / 2 - 50, bottom - 26, 100, 20, "Done"));
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		WaypointsModule m = WaypointsModule.get();
		if (button.id == ID_DONE) {
			this.mc.displayGuiScreen(this.parent);
			return;
		}
		if (button.id == ID_ADD) {
			if (this.mc.player == null) {
				return;
			}
			Waypoint w = m.addHere(this.nameField.getText());
			this.status = "Added \"" + w.name + "\" at " + w.x + ", " + w.y + ", " + w.z;
			this.nameField.setText("");
			this.scroll = Math.max(0, m.list().size() - this.rows);
			initGui();
			return;
		}
		if (button.id == ID_TAKE || button.id == ID_IGNORE) {
			java.util.List<net.aeroclient.social.SharedWaypoints.Shared> p = net.aeroclient.social.SharedWaypoints.pending();
			if (!p.isEmpty()) {
				net.aeroclient.social.SharedWaypoints.Shared s = p.get(0);
				if (button.id == ID_TAKE && net.aeroclient.social.SharedWaypoints.add(s)) {
					this.status = "Added \"" + s.name + "\" from " + s.from;
					this.scroll = Math.max(0, m.list().size() - this.rows);
				} else if (button.id == ID_IGNORE) {
					net.aeroclient.social.SharedWaypoints.ignore(s);
				}
			}
			initGui();
			return;
		}
		if (button.id >= ID_ROW) {
			int i = (button.id - ID_ROW) / 3;
			if (i >= this.list.size()) {
				return;
			}
			if ((button.id - ID_ROW) % 3 == 2) {
				this.mc.displayGuiScreen(new AeroShareWaypointScreen(this, this.list.get(i)));
				return;
			}
			if ((button.id - ID_ROW) % 3 == 0) {
				this.list.get(i).visible = !this.list.get(i).visible;
			} else {
				this.status = "Deleted \"" + this.list.get(i).name + "\"";
				this.list.remove(i);
			}
			m.store(this.list);
			initGui();
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 28 || keyCode == 156) { // Enter adds one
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
		// clicking a color dot gives the waypoint the next color
		for (int r = 0; r < this.rows; r++) {
			int i = this.scroll + r;
			if (i >= this.list.size()) {
				break;
			}
			float dx = this.panelX + 16, dy = this.panelY + 40 + r * ROW_H + 9;
			if (Math.abs(mouseX - dx) <= 6 && Math.abs(mouseY - dy) <= 6) {
				Waypoint w = this.list.get(i);
				int k = 0;
				for (int c = 0; c < WaypointsModule.COLORS.length; c++) {
					if (WaypointsModule.COLORS[c] == w.color) {
						k = c + 1;
					}
				}
				w.color = WaypointsModule.COLORS[k % WaypointsModule.COLORS.length];
				WaypointsModule.get().store(this.list);
			}
		}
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
		TextUtil.drawCentered(this.fontRendererObj, "Waypoints", this.width / 2.0F, y + 8, Theme.accentLight);
		String where = this.mc.player == null ? ""
				: this.mc.player.dimension == -1 ? "Nether" : this.mc.player.dimension == 1 ? "The End" : "Overworld";
		java.util.List<net.aeroclient.social.SharedWaypoints.Shared> shared = net.aeroclient.social.SharedWaypoints.pending();
		if (!shared.isEmpty()) { // a waypoint a friend sent, with Add and Ignore
			net.aeroclient.social.SharedWaypoints.Shared s = shared.get(0);
			RenderUtil.roundedRect(x + 8, y + 15, w - 16, 20, 5.0F, Theme.withAlpha(Theme.accent, 0.22F * a));
			String line = s.from + ": \"" + s.name + "\" " + s.x + ", " + s.y + ", " + s.z
					+ (shared.size() > 1 ? "  (+" + (shared.size() - 1) + ")" : "");
			TextUtil.drawTrimmed(this.fontRendererObj, line, x + 14, y + 21, (int) w - 130, Theme.text);
		} else {
			TextUtil.drawCentered(this.fontRendererObj,
					this.list.isEmpty() ? "None here yet. Type a name and click Add Here."
							: this.list.size() + (this.list.size() == 1 ? " waypoint" : " waypoints") + " on this world. You're in the " + where + ".",
					this.width / 2.0F, y + 20, Theme.textFaded);
		}

		for (int r = 0; r < this.rows; r++) {
			int i = this.scroll + r;
			if (i >= this.list.size()) {
				break;
			}
			Waypoint wp = this.list.get(i);
			float ry = y + 40 + r * ROW_H;
			RenderUtil.roundedRect(x + 8, ry - 1, w - 16, ROW_H - 2, 5.0F, Theme.withAlpha(0xFF1B2330, a));
			RenderUtil.roundedRect(x + 12, ry + 5, 8, 8, 4.0F, wp.visible ? wp.color : Theme.withAlpha(wp.color, 0.35F));
			boolean here = this.mc.player != null && wp.dimension == this.mc.player.dimension;
			String dist = here ? WorldMarker.formatDistance(WorldMarker.distance(this.mc, wp.x, wp.y, wp.z))
					: wp.dimension == -1 ? "Nether" : wp.dimension == 1 ? "End" : "Overworld";
			int textW = (int) (w - 16 - 30 - 124);
			TextUtil.drawTrimmed(this.fontRendererObj, wp.name, x + 26, ry + 1, textW, wp.visible ? Theme.text : Theme.textFaded);
			TextUtil.drawTrimmed(this.fontRendererObj, wp.x + ", " + wp.y + ", " + wp.z + "  ·  " + dist, x + 26, ry + 10,
					textW, Theme.textFaded);
		}
		if (this.list.size() > this.rows) {
			String more = (this.scroll + 1) + "-" + Math.min(this.list.size(), this.scroll + this.rows) + " of "
					+ this.list.size() + " (scroll for more)";
			TextUtil.drawCentered(this.fontRendererObj, more, this.width / 2.0F, y + 40 + this.rows * ROW_H + 1, 0xFF6B7280);
		}
		this.nameField.drawTextBox();
		if (this.nameField.getText().isEmpty() && !this.nameField.isFocused()) {
			this.fontRendererObj.drawStringWithShadow("Name (optional)", x + 15, y + h - 47, 0xFF6B7280);
		}
		if (!this.status.isEmpty()) {
			TextUtil.drawCentered(this.fontRendererObj, this.status, this.width / 2.0F, y + h - 32 + 0, Theme.success);
		}
		super.drawScreen(mouseX, mouseY, partialTicks);
	}
}
