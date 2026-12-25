package net.aeroclient.replay;

import java.io.IOException;
import java.util.Calendar;

import net.aeroclient.photo.PhotoMode;
import net.aeroclient.theme.Theme;
import net.aeroclient.toast.Toasts;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.Keyboard;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/**
 * Watching a replay: play and pause, jump back or ahead, change the speed, pick the camera, save it (Instant Replay
 * clips), save it as a video (in the browser), or stop watching. Drag to look around; in your own worlds the free
 * camera flies with W A S D, R (up) and F (down). H hides the controls.
 */
public class AeroReplayScreen extends GuiScreen {

	private static final int ID_PLAY = 1, ID_BACK = 2, ID_AHEAD = 3, ID_SPEED = 4, ID_CAMERA = 5, ID_SAVE = 6, ID_VIDEO = 7,
			ID_DONE = 8;
	private static final float[] SPEEDS = { 0.25F, 0.5F, 1.0F, 2.0F, 4.0F };

	private final GuiScreen parent;
	private final boolean instant;
	private boolean hideUi, dragging, scrubbing, saved, video;
	private int lastX, lastY;
	private float barX, barY, barW;

	public AeroReplayScreen(GuiScreen parent, Replay r, boolean instant) {
		this.parent = parent;
		this.instant = instant;
		ReplayViewer.start(r);
	}

	@Override
	public boolean doesGuiPauseGame() {
		// your own singleplayer world waits while you watch (so nothing can happen to you); servers can't wait
		return this.mc.isSingleplayer() && !net.aeroclient.world.HostWorld.isHosting();
	}

	@Override
	public void initGui() {
		Keyboard.enableRepeatEvents(true);
		this.buttonList.clear();
		if (!ReplayViewer.active()) {
			return;
		}
		int bw = Math.min(64, (this.width - 16 - 7 * 3) / 8), by = this.height - 24, x = this.width / 2 - (bw * 8 + 7 * 3) / 2;
		String[] labels = { ReplayViewer.playing() ? "Pause" : "Play", "-5 s", "+5 s", speedLabel(), camLabel(),
				this.instant ? (this.saved ? "Saved" : "Save Clip") : "Saved", "Save Video", "Done" };
		int[] ids = { ID_PLAY, ID_BACK, ID_AHEAD, ID_SPEED, ID_CAMERA, ID_SAVE, ID_VIDEO, ID_DONE };
		for (int i = 0; i < 8; i++) {
			GuiButton b = new GuiButton(ids[i], x + i * (bw + 3), by, bw, 20, labels[i]);
			if (ids[i] == ID_SAVE) {
				b.enabled = this.instant && !this.saved;
			}
			this.buttonList.add(b);
		}
		this.barX = x;
		this.barW = bw * 8 + 7 * 3;
		this.barY = by - 16;
	}

	private static String speedLabel() {
		float s = ReplayViewer.speed();
		return s == 0.25F ? "1/4x" : s == 0.5F ? "1/2x" : (int) s + "x";
	}

	private static String camLabel() {
		return ReplayViewer.CAM_NAMES[ReplayViewer.camera()];
	}

	@Override
	public void onGuiClosed() {
		Keyboard.enableRepeatEvents(false);
		if (this.video) {
			AeroExtras.videoStop(videoName());
		}
		ReplayViewer.stop();
	}

	private static String videoName() {
		Calendar c = Calendar.getInstance();
		c.setTimeInMillis(System.currentTimeMillis());
		return "aero-replay-" + c.get(Calendar.YEAR) + "-" + (c.get(Calendar.MONTH) + 1) + "-" + c.get(Calendar.DAY_OF_MONTH) + "_"
				+ c.get(Calendar.HOUR_OF_DAY) + "-" + c.get(Calendar.MINUTE) + ".webm";
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		switch (button.id) {
		case ID_PLAY:
			ReplayViewer.setPlaying(!ReplayViewer.playing());
			break;
		case ID_BACK:
			ReplayViewer.seek(ReplayViewer.time() - 100);
			break;
		case ID_AHEAD:
			ReplayViewer.seek(ReplayViewer.time() + 100);
			break;
		case ID_SPEED: {
			int i = 0;
			while (i < SPEEDS.length && SPEEDS[i] != ReplayViewer.speed()) {
				i++;
			}
			ReplayViewer.setSpeed(SPEEDS[(i + 1) % SPEEDS.length]);
			break;
		}
		case ID_CAMERA: {
			int next = (ReplayViewer.camera() + 1) % 3;
			if (next == ReplayViewer.CAM_FREE && !ReplayViewer.freeAllowed()) {
				next = ReplayViewer.CAM_YOU;
				Toasts.info("Free camera: your worlds only", "On servers the camera stays with you, so it can't look around them.");
			}
			ReplayViewer.setCamera(next);
			break;
		}
		case ID_SAVE:
			if (Replays.save(ReplayViewer.replay()) != null) {
				this.saved = true;
				Toasts.success("Clip saved", "Watch it again in Replays (pause menu).");
			}
			break;
		case ID_VIDEO:
			startVideo();
			return;
		case ID_DONE:
			this.mc.displayGuiScreen(this.parent);
			return;
		default:
			break;
		}
		initGui();
	}

	/** Plays it from the start at normal speed while the browser records the picture, then downloads the video. */
	private void startVideo() {
		if (!AeroExtras.videoStart(30)) {
			Toasts.info("Can't save a video here", "Videos can be saved in the browser version (Chrome, Edge or Firefox).");
			return;
		}
		this.video = true;
		this.hideUi = true;
		ReplayViewer.setSpeed(1.0F);
		ReplayViewer.seek(0);
		ReplayViewer.setPlaying(true);
	}

	public static boolean recordingVideo() {
		GuiScreen s = net.minecraft.client.Minecraft.getMinecraft().currentScreen;
		return s instanceof AeroReplayScreen && ((AeroReplayScreen) s).video;
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		switch (keyCode) {
		case 1: // Esc
			if (this.video) { // stops the video early (it still downloads)
				this.video = false;
				this.hideUi = false;
				AeroExtras.videoStop(videoName());
				Toasts.success("Video saved", "It's in your downloads.");
				return;
			}
			this.mc.displayGuiScreen(this.parent);
			return;
		case 57: // Space
			ReplayViewer.setPlaying(!ReplayViewer.playing());
			break;
		case 203: // left / right: 5 seconds
			ReplayViewer.seek(ReplayViewer.time() - 100);
			break;
		case 205:
			ReplayViewer.seek(ReplayViewer.time() + 100);
			break;
		case 35: // H
			this.hideUi = !this.hideUi;
			break;
		default:
			return;
		}
		initGui();
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		if (!this.hideUi) {
			super.mouseClicked(mouseX, mouseY, mouseButton);
			if (mouseY >= this.barY - 3 && mouseY <= this.barY + 9 && mouseX >= this.barX && mouseX <= this.barX + this.barW) {
				this.scrubbing = true;
				scrubTo(mouseX);
				return;
			}
			if (mouseY >= this.barY - 4) {
				return;
			}
		}
		this.dragging = true;
		this.lastX = mouseX;
		this.lastY = mouseY;
	}

	private void scrubTo(int mouseX) {
		Replay r = ReplayViewer.replay();
		float f = Math.max(0, Math.min(1, (mouseX - this.barX) / this.barW));
		ReplayViewer.seek(f * (r.length() - 1));
	}

	@Override
	protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
		if (this.scrubbing) {
			scrubTo(mouseX);
			return;
		}
		if (!this.dragging) {
			return;
		}
		float dx = (mouseX - this.lastX) * 0.8F, dy = (mouseY - this.lastY) * 0.8F;
		this.lastX = mouseX;
		this.lastY = mouseY;
		if (ReplayViewer.camera() == ReplayViewer.CAM_AROUND) {
			PhotoMode.turn(dx, dy);
		} else if (ReplayViewer.camera() == ReplayViewer.CAM_FREE) {
			ReplayViewer.turnCamera(dx, dy);
		}
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int state) {
		this.dragging = false;
		this.scrubbing = false;
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = net.lax1dude.eaglercraft.Mouse.getEventDWheel();
		if (wheel != 0 && ReplayViewer.camera() == ReplayViewer.CAM_AROUND) {
			PhotoMode.zoom(wheel > 0 ? -0.4F : 0.4F);
		}
	}

	@Override
	public void updateScreen() {
		if (!ReplayViewer.active()) {
			this.mc.displayGuiScreen(this.parent);
			return;
		}
		if (this.video && !ReplayViewer.playing()) { // the end: the video is done
			this.video = false;
			this.hideUi = false;
			AeroExtras.videoStop(videoName());
			Toasts.success("Video saved", "It's in your downloads.");
			initGui();
		}
		if (ReplayViewer.camera() == ReplayViewer.CAM_FREE) { // W A S D, R up, F down
			float s = Keyboard.isKeyDown(29) ? 1.2F : 0.5F; // Ctrl: faster
			float fw = (Keyboard.isKeyDown(17) ? s : 0) - (Keyboard.isKeyDown(31) ? s : 0);
			float st = (Keyboard.isKeyDown(32) ? s : 0) - (Keyboard.isKeyDown(30) ? s : 0);
			float up = (Keyboard.isKeyDown(19) ? s : 0) - (Keyboard.isKeyDown(33) ? s : 0);
			if (fw != 0 || st != 0 || up != 0) {
				ReplayViewer.moveCamera(fw, -st, up);
			}
		}
		boolean shownPlaying = !this.buttonList.isEmpty() && "Pause".equals(this.buttonList.get(0).displayString);
		if (shownPlaying != ReplayViewer.playing()) {
			initGui();
		}
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		if (this.hideUi || !ReplayViewer.active()) {
			return;
		}
		Replay r = ReplayViewer.replay();
		RenderUtil.gradientV(0, this.height - 46, this.width, this.height, 0x00000000, 0xAA000000);
		// the timeline
		float f = (float) (ReplayViewer.time() / Math.max(1, r.length() - 1));
		RenderUtil.roundedRect(this.barX, this.barY, this.barW, 5, 2.5F, 0xAA1B2230);
		RenderUtil.roundedRect(this.barX, this.barY, Math.max(5, this.barW * f), 5, 2.5F, Theme.accent);
		RenderUtil.circle(this.barX + this.barW * f, this.barY + 2.5F, 4.5F, 0xFFFFFFFF);
		String t = clock(ReplayViewer.time()) + " / " + clock(r.length());
		this.fontRendererObj.drawStringWithShadow(t, this.barX, this.barY - 11, Theme.text);
		String where = "Replay: " + r.place + (this.instant ? " (last " + r.length() / 20 + " seconds)" : "");
		TextUtil.drawTrimmed(this.fontRendererObj, where, this.barX + this.barW - Math.min(this.barW - 80,
				this.fontRendererObj.getStringWidth(where)), this.barY - 11, (int) this.barW - 80, Theme.textFaded);
		RenderUtil.roundedRect(this.width / 2.0F - 34, 6, 68, 13, 6.0F, 0x99101318);
		TextUtil.drawCentered(this.fontRendererObj, "Replay", this.width / 2.0F, 9, 0xFFFF6B6B);
		if (ReplayViewer.camera() == ReplayViewer.CAM_FREE) {
			TextUtil.drawCentered(this.fontRendererObj, "W A S D move, R up, F down, drag to look, H hides this", this.width / 2.0F, 24,
					Theme.textFaded);
		} else {
			TextUtil.drawCentered(this.fontRendererObj, "Space: play or pause  -  drag to look  -  H hides this", this.width / 2.0F, 24,
					Theme.textFaded);
		}
		super.drawScreen(mouseX, mouseY, partialTicks);
	}

	private static String clock(double ticks) {
		int s = (int) (ticks / 20);
		return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
	}
}
