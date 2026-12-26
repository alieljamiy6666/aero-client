package net.aeroclient.replay;

import java.io.IOException;
import java.util.Calendar;
import java.util.List;

import net.aeroclient.gui.AeroPanel;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.toast.Toasts;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/**
 * Replays: watch the last 30 seconds, start or stop a longer recording, and your saved replays (they play in the
 * world they were recorded in).
 */
public class AeroReplaysScreen extends GuiScreen {

	private static final int ID_DONE = 1, ID_INSTANT = 2, ID_RECORD = 3, ROW_H = 26, ID_WATCH = 100, ID_DELETE = 200, ID_SEND = 300;

	private final GuiScreen parent;
	private final Animation.Fader appear = new Animation.Fader(250.0F);
	private List<Replays.Info> list;
	private float panelX, panelY, panelW, panelH;
	private int scroll, rows;
	private String confirmDelete;

	public AeroReplaysScreen(GuiScreen parent) {
		this.parent = parent;
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		this.list = Replays.list();
		this.panelW = Math.min(360, this.width - 12);
		this.panelH = Math.min(this.height - 34, 240);
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH - 26) / 2.0F);
		int x = (int) this.panelX + 10, y = (int) this.panelY, w = (int) this.panelW - 20, half = (w - 4) / 2;
		GuiButton instant = new GuiButton(ID_INSTANT, x, y + 24, half, 20, "Edit the Last 30 s");
		instant.enabled = this.mc.player != null && ReplayRecorder.instantSeconds() >= 2;
		this.buttonList.add(instant);
		GuiButton rec = new GuiButton(ID_RECORD, x + half + 4, y + 24, half, 20,
				ReplayRecorder.recording() ? "Stop Recording" : "Start Recording");
		rec.enabled = this.mc.player != null;
		this.buttonList.add(rec);
		this.rows = Math.max(1, (int) ((this.panelH - 72) / ROW_H));
		this.scroll = Math.max(0, Math.min(this.scroll, this.list.size() - this.rows));
		for (int i = 0; i < this.rows && i + this.scroll < this.list.size(); i++) {
			Replays.Info info = this.list.get(i + this.scroll);
			int ry = y + 66 + i * ROW_H;
			this.buttonList.add(new GuiButton(ID_SEND + i, x + w - 146, ry + 3, 42, 18, "Send"));
			GuiButton watch = new GuiButton(ID_WATCH + i, x + w - 100, ry + 3, 48, 18, "Open");
			watch.enabled = info.here();
			this.buttonList.add(watch);
			this.buttonList.add(new GuiButton(ID_DELETE + i, x + w - 48, ry + 3, 48, 18,
					info.name.equals(this.confirmDelete) ? "Sure?" : "Delete"));
		}
		this.buttonList.add(new GuiButton(ID_DONE, this.width / 2 - 60, (int) (this.panelY + this.panelH) + 4, 120, 20, "Done"));
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		if (button.id == ID_DONE) {
			this.mc.displayGuiScreen(this.parent);
		} else if (button.id == ID_INSTANT) {
			watch(ReplayRecorder.instantReplay(), true);
		} else if (button.id == ID_RECORD) {
			if (ReplayRecorder.recording()) {
				Replays.saveRecording(ReplayRecorder.stop());
			} else {
				ReplayRecorder.start();
				Toasts.info("Recording", "Up to 5 minutes. Stop it here or with F8.");
			}
			initGui();
		} else if (button.id >= ID_SEND && button.id < ID_SEND + 50) {
			this.mc.displayGuiScreen(new AeroReplaySendScreen(this, this.list.get(button.id - ID_SEND + this.scroll)));
		} else if (button.id >= ID_WATCH && button.id < ID_WATCH + 50) {
			Replays.Info info = this.list.get(button.id - ID_WATCH + this.scroll);
			watch(Replays.load(info.name), false);
		} else if (button.id >= ID_DELETE && button.id < ID_DELETE + 50) {
			Replays.Info info = this.list.get(button.id - ID_DELETE + this.scroll);
			if (info.name.equals(this.confirmDelete)) {
				Replays.delete(info.name);
				this.confirmDelete = null;
			} else {
				this.confirmDelete = info.name;
			}
			initGui();
		}
	}

	private void watch(Replay r, boolean instant) {
		if (r == null && !instant) {
			Toasts.info("This replay won't open", "The file may be damaged, or made by a newer Aero Client.");
			return;
		}
		String no = ReplayViewer.whyNot(r);
		if (no != null) {
			Toasts.info("Can't watch it here", no);
			return;
		}
		this.mc.displayGuiScreen(new AeroReplayScreen(this, r, instant));
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 1) {
			this.mc.displayGuiScreen(this.parent);
		}
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = net.lax1dude.eaglercraft.Mouse.getEventDWheel();
		if (wheel != 0 && this.list.size() > this.rows) {
			this.scroll = Math.max(0, Math.min(this.list.size() - this.rows, this.scroll + (wheel > 0 ? -1 : 1)));
			initGui();
		}
	}

	private static String when(long at) {
		Calendar c = Calendar.getInstance();
		c.setTimeInMillis(at);
		String[] months = { "Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec" };
		int m = c.get(Calendar.MINUTE);
		return months[c.get(Calendar.MONTH)] + " " + c.get(Calendar.DAY_OF_MONTH) + ", " + c.get(Calendar.HOUR_OF_DAY) + ":"
				+ (m < 10 ? "0" : "") + m;
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		float x = this.panelX, y = this.panelY, w = this.panelW;
		AeroPanel.draw(x, y, w, this.panelH, a);
		this.fontRendererObj.drawStringWithShadow("Replays", x + 10, y + 8, Theme.accentLight);
		String status = ReplayRecorder.recording() ? "Recording: " + ReplayRecorder.recordingSeconds() + " s (up to 5 min)"
				: "F7 opens the last 30 s in the editor, F8 records";
		TextUtil.drawTrimmed(this.fontRendererObj, status, x + 70, y + 8, (int) w - 80,
				ReplayRecorder.recording() ? 0xFFFF6B6B : Theme.textFaded);
		this.fontRendererObj.drawString("Saved replays", (int) x + 10, (int) y + 52, Theme.textFaded);
		if (this.list.isEmpty()) {
			TextUtil.drawCentered(this.fontRendererObj, "None yet. Save a clip while watching the last 30 seconds,", this.width / 2.0F,
					y + 80, Theme.textFaded);
			TextUtil.drawCentered(this.fontRendererObj, "or start a recording.", this.width / 2.0F, y + 91, Theme.textFaded);
		}
		for (int i = 0; i < this.rows && i + this.scroll < this.list.size(); i++) {
			Replays.Info info = this.list.get(i + this.scroll);
			float ry = y + 66 + i * ROW_H;
			RenderUtil.roundedRect(x + 8, ry, w - 16, ROW_H - 2, 6.0F, 0xFF1B2230);
			String title = info.place + "  -  " + info.seconds / 60 + ":" + (info.seconds % 60 < 10 ? "0" : "") + info.seconds % 60;
			TextUtil.drawTrimmed(this.fontRendererObj, title, x + 14, ry + 3, (int) w - 172, info.here() ? Theme.text : Theme.textFaded);
			TextUtil.drawTrimmed(this.fontRendererObj, (info.from.isEmpty() ? "" : "From " + info.from + ", ") + when(info.recordedAt)
					+ (info.here() ? "" : "  (watch it there)"), x + 14, ry + 13, (int) w - 172, info.from.isEmpty() ? Theme.textFaded
							: Theme.accentLight);
		}
		super.drawScreen(mouseX, mouseY, partialTicks);
	}
}
