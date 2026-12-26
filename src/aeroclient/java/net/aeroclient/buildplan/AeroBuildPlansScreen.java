package net.aeroclient.buildplan;

import java.io.IOException;
import java.util.List;

import net.aeroclient.gui.AeroPanel;
import net.aeroclient.social.Media;
import net.aeroclient.social.Party;
import net.aeroclient.social.Social;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.toast.Toasts;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/**
 * Build Plans: mark two corners and save a build; show a saved plan as a ghost where you look, turn it, move it, send it
 * to your party; and your saved plans (show or delete). Big buttons, so it works on touch screens too.
 */
public class AeroBuildPlansScreen extends GuiScreen {

	private static final int C1 = 1, C2 = 2, SAVE = 3, TURN = 4, UP = 5, DOWN = 6, HERE = 7, SEND = 8, STOP = 9, DONE = 10;
	private static final int SHOW = 100, DELETE = 200, ROW_H = 22;

	private final GuiScreen parent;
	private final Animation.Fader appear = new Animation.Fader(220.0F);
	private float px, py, pw, ph, listTop;
	private int scroll, rows;
	private String confirmDelete;
	private List<String> plans;

	public AeroBuildPlansScreen(GuiScreen parent) {
		this.parent = parent;
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	private static BuildPlansModule m() {
		return BuildPlansModule.get();
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		this.plans = BuildPlansModule.list();
		this.pw = Math.min(360, this.width - 12);
		this.ph = Math.min(this.height - 32, 250);
		this.px = this.width / 2.0F - this.pw / 2.0F;
		this.py = Math.max(4, (this.height - this.ph - 26) / 2.0F);
		int x = (int) this.px + 10, w = (int) this.pw - 20, y = (int) this.py + 24;
		boolean ok = BuildPlansModule.allowed();
		int third = (w - 8) / 3;
		add(C1, x, y, third, "Corner 1", ok);
		add(C2, x + third + 4, y, third, "Corner 2", ok);
		add(SAVE, x + (third + 4) * 2, y, w - (third + 4) * 2, "Save Plan", ok && m().corner1 != null && m().corner2 != null);
		y += 36;
		boolean showing = m().placed != null;
		int sixth = (w - 20) / 6;
		add(TURN, x, y, sixth, "Turn", showing);
		add(UP, x + (sixth + 4), y, sixth, "Up", showing);
		add(DOWN, x + (sixth + 4) * 2, y, sixth, "Down", showing);
		add(HERE, x + (sixth + 4) * 3, y, sixth, "Here", showing && ok);
		add(SEND, x + (sixth + 4) * 4, y, sixth, "Party", showing && Party.inParty());
		add(STOP, x + (sixth + 4) * 5, y, w - (sixth + 4) * 5, "Hide", showing);
		this.listTop = y + 36;
		this.rows = Math.max(1, (int) ((this.py + this.ph - 6 - this.listTop) / ROW_H));
		this.scroll = Math.max(0, Math.min(this.scroll, this.plans.size() - this.rows));
		for (int i = 0; i < this.rows && i + this.scroll < this.plans.size(); i++) {
			String name = this.plans.get(i + this.scroll);
			int ry = (int) this.listTop + i * ROW_H;
			add(SHOW + i, x + w - 104, ry + 1, 52, "Show", ok);
			add(DELETE + i, x + w - 48, ry + 1, 48, name.equals(this.confirmDelete) ? "Sure?" : "Delete", true);
		}
		this.buttonList.add(new GuiButton(DONE, this.width / 2 - 60, (int) (this.py + this.ph) + 4, 120, 20, "Done"));
	}

	private void add(int id, int x, int y, int w, String label, boolean enabled) {
		GuiButton b = new GuiButton(id, x, y, w, 20, label);
		b.enabled = enabled;
		this.buttonList.add(b);
	}

	@Override
	protected void actionPerformed(GuiButton b) {
		BuildPlansModule m = m();
		switch (b.id) {
		case C1:
			m.markCorner(1);
			break;
		case C2:
			m.markCorner(2);
			break;
		case SAVE:
			if (m.saveMarked() != null) {
				m.corner1 = m.corner2 = null;
			}
			break;
		case TURN:
			m.turn();
			break;
		case UP:
			m.nudge(0, 1, 0);
			break;
		case DOWN:
			m.nudge(0, -1, 0);
			break;
		case HERE:
			m.place(m.placed, false);
			break;
		case SEND:
			sendToParty();
			break;
		case STOP:
			m.clearPlaced();
			break;
		case DONE:
			this.mc.displayGuiScreen(this.parent);
			return;
		default:
			if (b.id >= SHOW && b.id < SHOW + 50) {
				BuildPlan p = BuildPlansModule.load(this.plans.get(b.id - SHOW + this.scroll));
				if (p == null) {
					Toasts.error("That plan didn't open", "The file may be damaged.");
				} else {
					m.place(p, false);
					Toasts.info("Showing " + p.name, "Build along with the ghost. Turn and move it here.");
				}
			} else if (b.id >= DELETE && b.id < DELETE + 50) {
				String name = this.plans.get(b.id - DELETE + this.scroll);
				if (name.equals(this.confirmDelete)) {
					BuildPlansModule.delete(name);
					this.confirmDelete = null;
				} else {
					this.confirmDelete = name;
				}
			}
			break;
		}
		initGui();
	}

	/** Sends the plan (where it's placed now) to everyone in your party, in your chat with each of them. */
	private void sendToParty() {
		BuildPlan p = m().placedForSending();
		if (p == null || !Party.inParty()) {
			return;
		}
		byte[] data = p.toBytes();
		int sent = 0;
		for (Party.Member mem : Party.members()) {
			if (mem.name.equalsIgnoreCase(Party.me())) {
				continue;
			}
			sent++;
			final String who = mem.name;
			Media.send(Social.dmKey(who), "plan", "application/x-aero-plan", data, 0, 0, 0, (ok, msg) -> {
				if (!ok) {
					Toasts.error("Didn't reach " + who, msg);
				}
			});
		}
		if (sent == 0) {
			Toasts.info("Nobody else in your party yet", "Invite friends to your party first.");
		} else {
			Toasts.success("Plan sent", "Your party sees it in the same spot (tap Show It in your chat).");
		}
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		AeroPanel.draw(this.px, this.py, this.pw, this.ph, a);
		BuildPlansModule m = m();
		float x = this.px + 10, w = this.pw - 20;
		this.fontRendererObj.drawStringWithShadow("Build Plans", x, this.py + 8, Theme.accentLight);
		String hint = BuildPlansModule.allowed() ? "Look at a corner of your build, tap Corner 1, then the opposite corner"
				: BuildPlansModule.notAllowed();
		TextUtil.drawTrimmed(this.fontRendererObj, hint, x + 70, this.py + 8, (int) w - 70, BuildPlansModule.allowed() ? Theme.textFaded
				: Theme.danger);
		String c = "Corner 1: " + pos(m.corner1) + "    Corner 2: " + pos(m.corner2);
		TextUtil.drawTrimmed(this.fontRendererObj, c, x, this.py + 47, (int) w, Theme.textFaded);
		String showing;
		if (m.placed == null) {
			showing = "No plan showing: tap Show on one below";
		} else {
			int[] pr = m.progress();
			showing = "Showing " + m.placed.name + ":  " + pr[0] + " of " + pr[1] + " blocks placed" + (pr[2] > 0 ? ", " + pr[2] + " wrong" : "");
		}
		TextUtil.drawTrimmed(this.fontRendererObj, showing, x, this.py + 83, (int) w, m.placed == null ? Theme.textFaded : Theme.accentLight);
		RenderUtil.rect(x, this.listTop - 5, x + w, this.listTop - 4, Theme.withAlpha(0xFFFFFFFF, 0.08F));
		if (this.plans.isEmpty()) {
			TextUtil.drawCentered(this.fontRendererObj, "No plans yet. Mark two corners and tap Save Plan.", this.width / 2.0F,
					this.listTop + 8, Theme.textFaded);
		}
		for (int i = 0; i < this.rows && i + this.scroll < this.plans.size(); i++) {
			float ry = this.listTop + i * ROW_H;
			RenderUtil.roundedRect(x, ry, w, ROW_H - 2, 6.0F, 0xFF1B2230);
			TextUtil.drawTrimmed(this.fontRendererObj, this.plans.get(i + this.scroll), x + 6, ry + 6, (int) w - 116, Theme.text);
		}
		super.drawScreen(mouseX, mouseY, partialTicks);
	}

	private static String pos(net.minecraft.util.math.BlockPos p) {
		return p == null ? "not marked" : p.getX() + ", " + p.getY() + ", " + p.getZ();
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = net.lax1dude.eaglercraft.Mouse.getEventDWheel();
		if (wheel != 0 && this.plans.size() > this.rows) {
			this.scroll = Math.max(0, Math.min(this.plans.size() - this.rows, this.scroll + (wheel > 0 ? -1 : 1)));
			initGui();
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 1) {
			this.mc.displayGuiScreen(this.parent);
		}
	}
}
