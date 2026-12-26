package net.aeroclient.replay;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleConsumer;

import net.aeroclient.gui.clickgui.PixelIcons;
import net.aeroclient.gui.clickgui.PixelIcons.Icon;
import net.aeroclient.photo.PhotoMode;
import net.aeroclient.replay.editor.EditProject;
import net.aeroclient.replay.editor.EditProject.Key;
import net.aeroclient.replay.editor.ReplayEditor;
import net.aeroclient.screenshot.Screenshots;
import net.aeroclient.theme.Theme;
import net.aeroclient.toast.Toasts;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.Display;
import net.lax1dude.eaglercraft.Keyboard;
import net.lax1dude.eaglercraft.Mouse;
import net.minecraft.client.gui.GuiScreen;

/**
 * The Replay Editor: the game in a box at the top left, a side panel (Players, Visuals, Keyframe), a menu bar, and
 * the timeline at the bottom with play controls, a time ruler, In and Out marks and keyframe tracks (Camera, FOV,
 * Time of Day, Speed, Camera Shake). Press K to add a camera keyframe where the camera is, move the playhead, move
 * the camera, press K again, then play: the camera flies along the path. Export makes a video of it.
 *
 * Fair play: the free camera only flies in your own worlds; on servers the camera stays near you and can't see
 * through walls, keyframes or not.
 */
public class AeroReplayScreen extends GuiScreen implements net.aeroclient.input.TouchDirect, net.aeroclient.input.TouchPinch {

	private static final float[] SPEEDS = { 0.25F, 0.5F, 1.0F, 2.0F, 4.0F };
	private static final Icon START = Icon.of("#.....#", "#....##", "#...###", "#..####", "#...###", "#....##", "#.....#");
	private static final Icon END = Icon.of("#.....#", "##....#", "###...#", "####..#", "###...#", "##....#", "#.....#");
	private static final Icon BACK = Icon.of("...#...#", "..##..##", ".###.###", "########", ".###.###", "..##..##", "...#...#");
	private static final Icon AHEAD = Icon.of("#...#...", "##..##..", "###.###.", "########", "###.###.", "##..##..", "#...#...");
	private static final Icon PAUSE = Icon.of("##..##", "##..##", "##..##", "##..##", "##..##", "##..##", "##..##");
	private static final Icon PLAY = Icon.of("#....", "##...", "###..", "####.", "###..", "##...", "#....");

	private final GuiScreen parent;
	private final boolean instant;
	private boolean saved;

	// layout, in GUI units
	private float menuH, sideW, tlH, tlY, vw, vh, nameW, rulerY, rulerH, tracksY, rowH, laneX, laneW, barY;
	// the part of the replay the timeline shows (ticks)
	private double viewStart, viewLen = -1;

	// what the mouse is doing
	private static final int NONE = 0, LOOK = 1, PLAYHEAD = 2, KEY = 3, SCROLLBAR = 4, SLIDER = 5, HOLD = 6;
	private int drag = NONE;
	private int lastX, lastY;
	private Key dragKey;
	private int dragKind, dragFromTick;
	private boolean dragMoved;
	private Zone dragZone, holdZone;
	private float frameDt;
	private long lastKeyClick;
	private Key lastKeyClicked;

	// menus and windows
	private String menuOpen; // "File", "Edit", "Camera", "Help"
	private float menuX;
	private int popup; // 0 none, 1 export, 2 help
	private Key ctxKey; // right-clicked keyframe (its little menu)
	private float ctxX, ctxY;
	private int sideTab; // 0 Players, 1 Visuals, 2 Camera, 3 Keyframe
	private static final int TAB_CAMERA = 2, TAB_KEY = 3;
	private int exFps = 30, exQuality = 1, exPart; // part: 0 default, 1 whole replay
	private float playersScroll, sideScroll, contentBottom;
	private boolean sideDrag;
	private float flySpeed = 6.0F;
	private long lastFrameTime;
	private String flash;
	private long flashUntil;
	private long hiddenAt;

	/** Something to click, made while drawing (so the click goes to whatever is on top). */
	private static final class Zone {
		final float x0, y0, x1, y1;
		final Runnable click;
		final DoubleConsumer drag; // sliders: gets the mouse x
		final String tip;
		Runnable hold; // touch buttons that act for as long as they're held

		Zone(float x0, float y0, float x1, float y1, Runnable click, DoubleConsumer drag, String tip) {
			this.x0 = x0;
			this.y0 = y0;
			this.x1 = x1;
			this.y1 = y1;
			this.click = click;
			this.drag = drag;
			this.tip = tip;
		}

		boolean in(float x, float y) {
			return x >= this.x0 && x < this.x1 && y >= this.y0 && y < this.y1;
		}
	}

	private final List<Zone> zones = new ArrayList<>();

	public AeroReplayScreen(GuiScreen parent, Replay r, boolean instant) {
		this.parent = parent;
		this.instant = instant;
		this.saved = !instant;
		ReplayViewer.start(r);
	}

	@Override
	public boolean doesGuiPauseGame() {
		// your own singleplayer world waits while you watch (so nothing can happen to you); servers can't wait
		return this.mc.isSingleplayer() && !net.aeroclient.world.HostWorld.isHosting();
	}

	/** True while a video is being made (toasts stay out of it). */
	public static boolean recordingVideo() {
		return ReplayEditor.exporting();
	}

	@Override
	public void initGui() {
		Keyboard.enableRepeatEvents(true);
		this.buttonList.clear();
		layout();
	}

	@Override
	public void onGuiClosed() {
		Keyboard.enableRepeatEvents(false);
		ReplayViewer.stop();
	}

	private EditProject project() {
		return ReplayEditor.project();
	}

	private Replay replay() {
		return ReplayViewer.replay();
	}

	private int length() {
		return Math.max(2, replay().length());
	}

	// ---------------- layout ----------------

	private boolean uiShown() {
		return ReplayEditor.shown && !ReplayEditor.exporting() && ReplayEditor.shotFrames() == 0;
	}

	private void layout() {
		this.menuH = 14;
		this.sideW = clamp(this.width * 0.30F, 124, 190);
		this.tlH = clamp(this.height * 0.37F, 40 + EditProject.KINDS * 9, 156); // room for every track
		this.tlY = this.height - this.tlH;
		this.vw = this.width - this.sideW;
		this.vh = this.height - this.menuH - this.tlH;
		this.nameW = clamp(this.width * 0.17F, 76, 104);
		this.rulerY = this.tlY + 18;
		this.rulerH = 11;
		this.tracksY = this.rulerY + this.rulerH;
		this.barY = this.height - 7;
		this.rowH = clamp((this.barY - 2 - this.tracksY) / EditProject.KINDS, 9, 16);
		this.laneX = this.nameW;
		this.laneW = this.width - this.nameW - 4;
		if (this.viewLen <= 0 && ReplayViewer.active()) {
			this.viewLen = length();
			this.viewStart = 0;
		}
		// where the game is drawn, in screen pixels (from the bottom left)
		if (uiShown()) {
			int sw = this.mc.displayWidth, sh = this.mc.displayHeight;
			float kx = sw / (float) this.width, ky = sh / (float) this.height;
			int pw = Math.max(16, Math.round(this.vw * kx)), ph = Math.max(16, Math.round(this.vh * ky));
			int py = sh - Math.round((this.menuH + this.vh) * ky);
			ReplayEditor.setViewport(new int[] { 0, Math.max(0, py), pw, ph });
		} else {
			ReplayEditor.setViewport(null);
		}
	}

	private static float clamp(float v, float lo, float hi) {
		return Math.max(lo, Math.min(hi, v));
	}

	private float tickToX(double t) {
		return (float) (this.laneX + (t - this.viewStart) / this.viewLen * this.laneW);
	}

	private double xToTick(float x) {
		return this.viewStart + (x - this.laneX) / this.laneW * this.viewLen;
	}

	private void clampView() {
		int len = length();
		this.viewLen = Math.max(Math.min(40, len), Math.min(len, this.viewLen));
		this.viewStart = Math.max(0, Math.min(len - this.viewLen, this.viewStart));
	}

	private void zoom(double factor, double aroundTick) {
		double f = (aroundTick - this.viewStart) / this.viewLen;
		this.viewLen *= factor;
		clampView();
		this.viewStart = aroundTick - f * this.viewLen;
		clampView();
	}

	// ---------------- actions ----------------

	private void say(String s) {
		this.flash = s;
		this.flashUntil = System.currentTimeMillis() + 1800L;
	}

	private int now() {
		return (int) Math.round(ReplayViewer.time());
	}

	private void togglePlay() {
		ReplayEditor.setPlaying(!ReplayViewer.playing());
	}

	private void seek(double t) {
		ReplayEditor.seek(t);
		// keep the playhead in view
		if (t < this.viewStart || t > this.viewStart + this.viewLen) {
			this.viewStart = t - this.viewLen / 2;
			clampView();
		}
	}

	/** The value a new keyframe of this kind starts with: whatever it is right now. */
	private double[] currentValue(int kind) {
		double t = ReplayViewer.time();
		double[] v = project().eval(kind, t);
		switch (kind) {
		case EditProject.CAMERA:
			return ReplayViewer.currentPose();
		case EditProject.FOV:
			return new double[] { v != null ? v[0] : ReplayEditor.fov > 0 ? ReplayEditor.fov : this.mc.gameSettings.fovSetting };
		case EditProject.TIME:
			return new double[] { v != null ? v[0] : ReplayEditor.timeOfDay >= 0 ? ReplayEditor.timeOfDay
					: Math.floorMod(this.mc.world.getWorldTime(), 24000L) };
		case EditProject.SPEED:
			return new double[] { v != null ? v[0] : ReplayViewer.speed() };
		case EditProject.TITLES: // 3 seconds, big, in the middle, white
			return new double[] { 3, 2, 1, 0 };
		case EditProject.CUTS: // the camera you're using now, with its settings
			if (ReplayViewer.camera() == ReplayViewer.CAM_TRACK) {
				return ReplayViewer.lookAtSpot(); // (Look At: where it stands now)
			}
			return new double[] { ReplayViewer.camera(), ReplayViewer.camDistance, ReplayViewer.camHeight, ReplayViewer.camTurn,
					ReplayViewer.orbitSpeed };
		default:
			return new double[] { v != null ? v[0] : 0.5D };
		}
	}

	private void addKey(int kind, int tick) {
		ReplayEditor.remember();
		project().on[kind] = true;
		Key k = project().add(kind, Math.max(0, Math.min(length() - 1, tick)), currentValue(kind));
		if (kind == EditProject.TITLES && k.text.isEmpty()) {
			k.text = "Your Title";
			focusTitle(k);
		}
		ReplayEditor.selected = k;
		this.sideTab = TAB_KEY;
		say(EditProject.NAMES[kind] + " keyframe added");
	}

	/** Adds a camera keyframe where the camera is, at the playhead (K; also used by the self-test). */
	public void addCameraKey() {
		addKey(EditProject.CAMERA, now());
	}

	private void deleteSelected() {
		Key k = ReplayEditor.selected;
		if (k == null) {
			return;
		}
		int kind = project().kindOf(k);
		if (kind >= 0) {
			ReplayEditor.remember();
			project().remove(kind, k);
			say("Keyframe deleted");
		}
		ReplayEditor.selected = null;
	}

	private void setIn() {
		ReplayEditor.remember();
		project().in = project().in == now() ? -1 : now();
		if (project().out >= 0 && project().in > project().out) {
			project().out = -1;
		}
	}

	private void setOut() {
		ReplayEditor.remember();
		project().out = project().out == now() ? -1 : now();
		if (project().in >= 0 && project().out < project().in) {
			project().in = -1;
		}
	}

	private void setCamera(int mode) {
		if (ReplayViewer.needsFree(mode) && !ReplayViewer.freeAllowed()) {
			Toasts.info(ReplayViewer.CAM_NAMES[mode] + ": your worlds only", "On servers the camera stays near you, so it can't look around them.");
			return;
		}
		if (mode == ReplayViewer.CAM_FREE || mode == ReplayViewer.CAM_TRACK) {
			double[] pose = ReplayViewer.currentPose(); // start where the camera is now
			if (ReplayViewer.camera() == ReplayViewer.CAM_YOU && !ReplayViewer.pathDriving()) {
				// (from your own eyes: step back a little, or the camera starts inside your head)
				double yaw = Math.toRadians(pose[3]), pitch = Math.toRadians(pose[4]);
				pose[0] += Math.sin(yaw) * Math.cos(pitch) * 2.5D;
				pose[1] += Math.sin(pitch) * 2.5D + 0.4D;
				pose[2] -= Math.cos(yaw) * Math.cos(pitch) * 2.5D;
			}
			ReplayViewer.setFreePose(pose);
		}
		ReplayEditor.cameraMovedByHand();
		ReplayViewer.drivePath(null);
		ReplayViewer.setCamera(mode);
	}

	/** You're moving the camera yourself: it stops following the keyframes (from where it is now). */
	private void takeCamera() {
		if (ReplayViewer.pathDriving()) {
			double[] pose = ReplayViewer.currentPose();
			ReplayEditor.cameraMovedByHand();
			if (ReplayViewer.freeAllowed()) {
				ReplayViewer.setFreePose(pose);
				ReplayViewer.drivePath(null);
				ReplayViewer.setCamera(ReplayViewer.CAM_FREE);
			} else {
				ReplayViewer.drivePath(null);
				ReplayViewer.setCamera(ReplayViewer.CAM_AROUND);
			}
		} else if (ReplayViewer.camera() == ReplayViewer.CAM_YOU) {
			ReplayEditor.cameraMovedByHand();
			ReplayViewer.setCamera(ReplayViewer.CAM_AROUND);
		} else {
			ReplayEditor.cameraMovedByHand();
		}
	}

	/** Saves an Instant Replay clip with its keyframes (File, Save Clip; also used by the self-test). */
	public void saveClip() {
		Replay r = replay();
		r.edits = project().toJson();
		if (Replays.save(r) != null) {
			this.saved = true;
			Toasts.success("Clip saved", "Watch and edit it again in Replays (pause menu).");
		}
	}

	private void exportVideo() {
		int[] range = this.exPart == 1 ? new int[] { 0, length() - 1 } : ReplayEditor.defaultRange();
		int bits = this.exQuality == 0 ? 2500000 : this.exQuality == 1 ? 6000000 : 12000000;
		this.popup = 0;
		if (!ReplayEditor.startExport(range[0], range[1], this.exFps, bits)) {
			Toasts.info("Can't export a video here", "Videos can be made in the browser version (Chrome, Edge, Firefox or Safari).");
		}
	}

	/** Opens a side panel tab (0 Players, 1 Visuals, 2 Camera, 3 Keyframe) or a window (0 none, 1 Export, 2 Help). */
	public void show(int tab, int window) {
		this.sideTab = tab;
		this.popup = window;
	}

	public void exit() {
		this.mc.displayGuiScreen(this.parent);
	}

	/** Self-test: what a click here would do (its tip), or null. */
	public String testTipAt(float x, float y) {
		Zone z = zoneAt(x, y);
		return z == null ? null : z.tip == null ? "" : z.tip;
	}

	/** Self-test: scroll the side panel. */
	public void testScrollSide(float by) {
		this.sideScroll = by;
	}

	// ---------------- keys ----------------

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		boolean ctrl = isCtrlKeyDown(), shift = isShiftKeyDown();
		if (ReplayEditor.exporting()) {
			if (keyCode == 1) {
				ReplayEditor.finishExport(true);
			}
			return;
		}
		if (typingTitle()) { // the words of a title
			if (keyCode == 1 || keyCode == 28 || keyCode == 156) {
				this.titleField.setFocused(false); // (Esc or Enter: done typing)
				return;
			}
			String before = this.titleField.getText();
			this.titleField.textboxKeyTyped(typedChar, keyCode);
			if (!before.equals(this.titleField.getText())) {
				if (!this.titleTyping) {
					ReplayEditor.remember(); // (one undo step for the whole word)
					this.titleTyping = true;
				}
				this.titleFieldKey.text = this.titleField.getText();
			}
			return;
		}
		this.titleTyping = false;
		switch (keyCode) {
		case 1: // Esc
			if (this.menuOpen != null || this.popup != 0 || this.ctxKey != null) {
				this.menuOpen = null;
				this.popup = 0;
				this.ctxKey = null;
			} else if (!ReplayEditor.shown) {
				ReplayEditor.shown = true;
			} else {
				exit();
			}
			return;
		case 28: // Enter starts the export from its window
			if (this.popup == 1) {
				exportVideo();
			}
			return;
		case 57: // Space
			togglePlay();
			return;
		case 37: // K
			addCameraKey();
			return;
		case 23: // I
			if (ctrl) {
				ReplayEditor.remember();
				project().in = -1;
			} else {
				setIn();
			}
			return;
		case 24: // O
			if (ctrl) {
				ReplayEditor.remember();
				project().out = -1;
			} else {
				setOut();
			}
			return;
		case 13: // = zooms in
		case 78:
			zoom(0.7D, ReplayViewer.time());
			return;
		case 12: // - zooms out
		case 74:
			zoom(1.0D / 0.7D, ReplayViewer.time());
			return;
		case 203: // left: a tick back (Ctrl 5 ticks, Shift a second)
			seek(ReplayViewer.time() - (shift ? 20 : ctrl ? 5 : 1));
			return;
		case 205:
			seek(ReplayViewer.time() + (shift ? 20 : ctrl ? 5 : 1));
			return;
		case 199: // Home
			seek(0);
			return;
		case 207: // End
			seek(length() - 1);
			return;
		case 211: // Delete
		case 14: // Backspace
			deleteSelected();
			return;
		case 44: // Z
			if (ctrl) {
				if (shift ? ReplayEditor.redo() : ReplayEditor.undo()) {
					say(shift ? "Redone" : "Undone");
				}
			}
			return;
		case 21: // Y
			if (ctrl && ReplayEditor.redo()) {
				say("Redone");
			}
			return;
		case 35: // H
		case 59: // F1
			ReplayEditor.shown = !ReplayEditor.shown;
			this.hiddenAt = System.currentTimeMillis();
			layout();
			return;
		case 46: // C: the next camera
			int next = (ReplayViewer.camera() + 1) % ReplayViewer.CAM_COUNT;
			while (ReplayViewer.needsFree(next) && !ReplayViewer.freeAllowed()) {
				next = (next + 1) % ReplayViewer.CAM_COUNT;
			}
			setCamera(next);
			say("Camera: " + ReplayViewer.CAM_NAMES[ReplayViewer.camera()]);
			return;
		default:
			break;
		}
	}

	/** The free camera flies with W A S D, E or R up, Q or F down (Ctrl: faster), smoothly every frame. */
	private void flyFree(float dt) {
		if (!flies() || this.popup != 0 || ReplayEditor.exporting()) {
			return;
		}
		float fw = (Keyboard.isKeyDown(17) ? 1 : 0) - (Keyboard.isKeyDown(31) ? 1 : 0);
		float st = (Keyboard.isKeyDown(32) ? 1 : 0) - (Keyboard.isKeyDown(30) ? 1 : 0);
		float up = (Keyboard.isKeyDown(18) || Keyboard.isKeyDown(19) ? 1 : 0) - (Keyboard.isKeyDown(16) || Keyboard.isKeyDown(33) ? 1 : 0);
		if (fw == 0 && st == 0 && up == 0) {
			return;
		}
		if (ReplayViewer.pathDriving()) {
			takeCamera();
		}
		ReplayEditor.cameraMovedByHand();
		float s = this.flySpeed * dt * (Keyboard.isKeyDown(29) ? 3.0F : 1.0F);
		ReplayViewer.moveCamera(fw * s, -st * s, up * s);
	}

	/** The cameras you can fly: Free, and Look At (it keeps looking at them while it moves). */
	private static boolean flies() {
		return ReplayViewer.camera() == ReplayViewer.CAM_FREE || ReplayViewer.camera() == ReplayViewer.CAM_TRACK;
	}

	// ---------------- mouse ----------------

	private Zone zoneAt(float x, float y) {
		for (int i = this.zones.size() - 1; i >= 0; i--) {
			Zone z = this.zones.get(i);
			if (z.in(x, y)) {
				return z;
			}
		}
		return null;
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
		if (ReplayEditor.exporting()) {
			return;
		}
		this.lastX = mouseX;
		this.lastY = mouseY;
		if (this.titleField != null) {
			this.titleField.setFocused(false); // (clicking the words box focuses it again)
			this.titleTyping = false;
		}
		if (!ReplayEditor.shown) {
			Zone z = zoneAt(mouseX, mouseY); // (the "show the editor" button)
			if (z != null && z.click != null) {
				z.click.run();
				return;
			}
			this.drag = LOOK;
			takeCamera();
			return;
		}
		Zone z = zoneAt(mouseX, mouseY);
		if (this.menuOpen != null || this.ctxKey != null) {
			// with a menu open, only the menus take clicks; anywhere else just closes it
			if (z != null && z.click != null && z.tip != null && (z.tip.startsWith("menu") || z.tip.equals("ctx"))) {
				z.click.run();
			} else {
				this.menuOpen = null;
				this.ctxKey = null;
			}
			return;
		}
		if (z != null) {
			if (z.hold != null) {
				this.drag = HOLD;
				this.holdZone = z;
				return;
			}
			if (z.drag != null) {
				this.drag = SLIDER;
				this.dragZone = z;
				if (z.click != null) {
					z.click.run();
				}
				z.drag.accept(mouseX);
			} else if (z.click != null) {
				z.click.run();
			}
			return;
		}
		// an empty spot in the side panel: drag to scroll it
		if (mouseX >= this.vw && mouseY >= this.menuH + 18 && mouseY < this.tlY) {
			this.sideDrag = true;
			return;
		}
		// the game box: drag to look
		if (mouseX < this.vw && mouseY >= this.menuH && mouseY < this.tlY) {
			this.drag = LOOK;
			takeCamera();
			return;
		}
		// the timeline
		if (mouseY >= this.rulerY && mouseY < this.barY - 1 && mouseX >= this.laneX - 4) {
			int kind = mouseY >= this.tracksY ? (int) ((mouseY - this.tracksY) / this.rowH) : -1;
			if (kind >= EditProject.KINDS) {
				kind = -1;
			}
			Key k = kind >= 0 ? keyAt(kind, mouseX) : null;
			if (button == 1) { // right-click: a keyframe's menu, or a new keyframe here
				if (k != null) {
					ReplayEditor.selected = k;
					this.ctxKey = k;
					this.ctxX = mouseX;
					this.ctxY = mouseY;
				} else if (kind >= 0) {
					addKey(kind, (int) Math.round(xToTick(mouseX)));
				}
				return;
			}
			if (k != null) {
				long t = System.currentTimeMillis();
				if (k == this.lastKeyClicked && t - this.lastKeyClick < 350L) { // double-click: go there
					seek(k.tick);
					this.lastKeyClicked = null;
					return;
				}
				this.lastKeyClicked = k;
				this.lastKeyClick = t;
				ReplayEditor.selected = k;
				this.sideTab = TAB_KEY;
				this.drag = KEY;
				this.dragKey = k;
				this.dragKind = kind;
				this.dragFromTick = k.tick;
				this.dragMoved = false;
				return;
			}
			if (kind >= 0) {
				ReplayEditor.selected = null;
			}
			this.drag = PLAYHEAD;
			seek(Math.max(0, Math.min(length() - 1, xToTick(mouseX))));
			return;
		}
		// the scrollbar
		if (mouseY >= this.barY - 1 && mouseX >= this.laneX) {
			this.drag = SCROLLBAR;
			scrollTo(mouseX);
		}
	}

	private Key keyAt(int kind, float mouseX) {
		Key best = null;
		float bestD = 5.0F;
		for (Key k : project().keys(kind)) {
			float d = Math.abs(tickToX(k.tick) - mouseX);
			if (d <= bestD) {
				bestD = d;
				best = k;
			}
		}
		return best;
	}

	private void scrollTo(float mouseX) {
		double thumb = this.viewLen / length() * this.laneW;
		double f = (mouseX - this.laneX - thumb / 2) / Math.max(1, this.laneW - thumb);
		this.viewStart = f * (length() - this.viewLen);
		clampView();
	}

	@Override
	protected void mouseClickMove(int mouseX, int mouseY, int button, long timeSinceLastClick) {
		float dx = mouseX - this.lastX, dy = mouseY - this.lastY;
		this.lastX = mouseX;
		this.lastY = mouseY;
		if (this.sideDrag) {
			if (this.sideTab == 0) {
				this.playersScroll = Math.max(0, this.playersScroll - dy);
			} else {
				this.sideScroll = Math.max(0, this.sideScroll - dy);
			}
			return;
		}
		switch (this.drag) {
		case LOOK:
			look(dx, dy);
			break;
		case PLAYHEAD:
			seek(Math.max(0, Math.min(length() - 1, xToTick(mouseX))));
			break;
		case KEY: {
			int t = (int) Math.round(Math.max(0, Math.min(length() - 1, xToTick(mouseX))));
			if (t != this.dragKey.tick) {
				if (!this.dragMoved) {
					// remember the keyframes as they were before this drag started
					int now = this.dragKey.tick;
					this.dragKey.tick = this.dragFromTick;
					ReplayEditor.remember();
					this.dragKey.tick = now;
					this.dragMoved = true;
				}
				project().move(this.dragKind, this.dragKey, t);
			}
			break;
		}
		case SCROLLBAR:
			scrollTo(mouseX);
			break;
		case SLIDER:
			if (this.dragZone != null && this.dragZone.drag != null) {
				this.dragZone.drag.accept(mouseX);
			}
			break;
		default:
			break;
		}
	}

	private void look(float dx, float dy) {
		float sx = dx * 0.8F, sy = dy * 0.8F;
		if (ReplayViewer.camera() == ReplayViewer.CAM_AROUND) {
			PhotoMode.turn(sx, sy);
		} else if (ReplayViewer.camera() == ReplayViewer.CAM_FREE) {
			ReplayViewer.turnCamera(sx, sy);
		} else if (ReplayViewer.camera() >= ReplayViewer.CAM_ORBIT && ReplayViewer.camera() != ReplayViewer.CAM_TRACK) {
			// the moving cameras: sideways turns them round, up and down raises them
			ReplayViewer.camTurn = net.minecraft.util.math.MathHelper.wrapDegrees(ReplayViewer.camTurn + sx);
			ReplayViewer.camHeight = clamp(ReplayViewer.camHeight - dy * 0.05F, -3.0F, 10.0F);
		}
	}

	private float maxDistance() {
		return ReplayViewer.freeAllowed() ? 24.0F : PhotoMode.MAX_DISTANCE;
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int state) {
		if (this.drag == KEY && this.dragMoved && this.dragKey != null && project() != null) {
			project().dropped(this.dragKind, this.dragKey); // (only where it's let go does it replace another)
		}
		this.drag = NONE;
		this.dragKey = null;
		this.dragZone = null;
		this.holdZone = null;
		this.sideDrag = false;
	}

	/** Two fingers: zoom the timeline (over it), or the camera (over the game). */
	@Override
	public void pinch(float factor, float x, float y) {
		if (!ReplayEditor.shown || ReplayEditor.exporting()) {
			return;
		}
		if (y >= this.tlY) {
			zoom(1.0D / Math.max(0.5F, Math.min(2.0F, factor)), x >= this.laneX ? xToTick(x) : ReplayViewer.time());
		} else if (ReplayViewer.camera() == ReplayViewer.CAM_AROUND) {
			PhotoMode.zoom((1.0F - factor) * 6.0F);
		} else if (flies()) {
			this.flySpeed = clamp(this.flySpeed * factor, 1.0F, 40.0F);
		} else if (ReplayViewer.camera() >= ReplayViewer.CAM_ORBIT) {
			// 5. (like the mouse wheel: you're steering it now, so Camera Cuts let go until you play or seek)
			ReplayEditor.cameraMovedByHand();
			ReplayViewer.camDistance = clamp(ReplayViewer.camDistance / factor, 1.5F, maxDistance());
		}
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		if (wheel == 0 || ReplayEditor.exporting()) {
			return;
		}
		float mx = Mouse.getEventX() * this.width / (float) this.mc.displayWidth;
		float my = this.height - Mouse.getEventY() * this.height / (float) this.mc.displayHeight - 1;
		if (ReplayEditor.shown && my >= this.tlY) { // the timeline: zoom (Shift: move along)
			if (isShiftKeyDown()) {
				this.viewStart += (wheel > 0 ? -0.15D : 0.15D) * this.viewLen;
				clampView();
			} else {
				zoom(wheel > 0 ? 0.8D : 1.25D, mx >= this.laneX ? xToTick(mx) : ReplayViewer.time());
			}
			return;
		}
		if (ReplayEditor.shown && mx >= this.vw) { // the side panel: scroll the player list
			if (this.sideTab == 0) {
				this.playersScroll = Math.max(0, this.playersScroll + (wheel > 0 ? -12 : 12));
			} else {
				this.sideScroll = Math.max(0, this.sideScroll + (wheel > 0 ? -14 : 14));
			}
			return;
		}
		if (ReplayViewer.camera() == ReplayViewer.CAM_AROUND) {
			PhotoMode.zoom(wheel > 0 ? -0.4F : 0.4F);
		} else if (flies()) {
			this.flySpeed = clamp(this.flySpeed * (wheel > 0 ? 1.25F : 0.8F), 1.0F, 40.0F);
			say("Fly speed: " + Math.round(this.flySpeed) + " blocks a second");
		} else if (ReplayViewer.camera() >= ReplayViewer.CAM_ORBIT && ReplayViewer.camera() != ReplayViewer.CAM_TRACK) {
			ReplayEditor.cameraMovedByHand();
			ReplayViewer.camDistance = clamp(ReplayViewer.camDistance * (wheel > 0 ? 0.87F : 1.15F), 1.5F, maxDistance());
		}
	}

	@Override
	public void updateScreen() {
		if (!ReplayViewer.active() || project() == null) {
			this.mc.displayGuiScreen(this.parent);
		}
	}

	// ---------------- drawing ----------------

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		if (!ReplayViewer.active() || project() == null) {
			return;
		}
		long nowMs = System.currentTimeMillis();
		float dt = this.lastFrameTime == 0 ? 0 : Math.min(0.1F, (nowMs - this.lastFrameTime) / 1000.0F);
		this.lastFrameTime = nowMs;
		this.frameDt = dt;
		flyFree(dt);
		if (this.drag == HOLD && this.holdZone != null && this.holdZone.hold != null) {
			this.holdZone.hold.run();
		}
		if (ReplayEditor.shotFrames() > 0) { // only the world is on screen right now: take the picture
			int w = Display.getWidth(), h = Display.getHeight();
			byte[] rgb = Screenshots.grab(w, h);
			ReplayEditor.setShotFrames(0);
			if (rgb != null) {
				Screenshots.save(rgb, w, h);
				Toasts.success("Screenshot saved", "It's in Screenshots (Aero Settings).");
			}
		}
		layout();
		this.zones.clear();
		// the You camera: your hotbar, hearts and hunger as they were (in videos too)
		if (uiShown()) {
			ReplayPov.drawHud(0, this.menuH, this.vw, this.vh, this.width);
			net.aeroclient.replay.editor.TitleCards.draw(0, this.menuH, this.vw, this.vh, ReplayViewer.time());
		} else {
			ReplayPov.drawHud(0, 0, this.width, this.height, this.width);
			net.aeroclient.replay.editor.TitleCards.draw(0, 0, this.width, this.height, ReplayViewer.time());
		}
		if (ReplayEditor.exporting()) {
			return; // nothing else on top of the video
		}
		if (!ReplayEditor.shown) {
			drawHidden(mouseX, mouseY);
			return;
		}
		drawMenuBar(mouseX, mouseY);
		drawSide(mouseX, mouseY);
		drawTimeline(mouseX, mouseY);
		drawViewportOverlay();
		if (this.menuOpen != null) {
			drawMenu(mouseX, mouseY);
		}
		if (this.ctxKey != null) {
			drawKeyMenu(mouseX, mouseY);
		}
		if (this.popup == 1) {
			drawExport(mouseX, mouseY);
		} else if (this.popup == 2) {
			drawHelp(mouseX, mouseY);
		}
		Zone hover = zoneAt(mouseX, mouseY);
		if (hover != null && hover.tip != null && !hover.tip.startsWith("ctx") && !hover.tip.startsWith("menu:") && this.drag == NONE) {
			drawTip(hover.tip, mouseX, mouseY);
		}
	}

	private void drawHidden(int mouseX, int mouseY) {
		if (System.currentTimeMillis() - this.hiddenAt < 2500L) {
			String s = "Editor hidden  -  press H to show it";
			int tw = this.fontRendererObj.getStringWidth(s);
			RenderUtil.roundedRect(this.width / 2.0F - tw / 2.0F - 8, 6, tw + 16, 14, 7, 0xAA101318);
			TextUtil.drawCentered(this.fontRendererObj, s, this.width / 2.0F, 9, Theme.text);
		}
		// a small button to bring it back (for touch screens too)
		float x = this.width - 22, y = 4;
		boolean hov = mouseX >= x && mouseX < x + 18 && mouseY >= y && mouseY < y + 14;
		RenderUtil.roundedRect(x, y, 18, 14, 5, hov ? 0xCC2B3646 : 0x88101318);
		PixelIcons.EYE.drawCentered(x + 9, y + 7, 1.0F, Theme.text);
		this.zones.add(new Zone(x, y, x + 18, y + 14, () -> {
			ReplayEditor.shown = true;
			layout();
		}, null, "Show the editor (H)"));
	}

	private void drawMenuBar(int mouseX, int mouseY) {
		RenderUtil.rect(0, 0, this.width, this.menuH, 0xFF0E1218);
		RenderUtil.rect(0, this.menuH - 1, this.width, this.menuH, Theme.border);
		float x = 4;
		for (String m : new String[] { "File", "Edit", "Camera", "Help" }) {
			int tw = this.fontRendererObj.getStringWidth(m);
			float w = tw + 10;
			boolean open = m.equals(this.menuOpen), hov = mouseX >= x && mouseX < x + w && mouseY < this.menuH;
			if (open || hov) {
				RenderUtil.roundedRect(x, 1, w, this.menuH - 3, 4, open ? Theme.accent : Theme.panelHover);
			}
			this.fontRendererObj.drawString(m, (int) (x + 5), 3, open ? 0xFF0B1220 : Theme.text);
			final float mx = x;
			this.zones.add(new Zone(x, 0, x + w, this.menuH, () -> {
				this.menuOpen = m.equals(this.menuOpen) ? null : m;
				this.menuX = mx;
				this.ctxKey = null;
			}, null, "menu:" + m));
			x += w + 2;
		}
		// the replay's name and the exit button
		float bx = this.width - 18;
		boolean hov = mouseX >= bx && mouseY < this.menuH;
		RenderUtil.roundedRect(bx, 1, 16, this.menuH - 3, 4, hov ? 0xFFB91C1C : Theme.panelHover);
		PixelIcons.CLOSE.drawCentered(bx + 8, this.menuH / 2.0F - 0.5F, 1.0F, Theme.text);
		this.zones.add(new Zone(bx, 0, bx + 16, this.menuH, this::exit, null, "Exit the replay (Esc)"));
		float hx = bx - 18;
		boolean hh = mouseX >= hx && mouseX < hx + 16 && mouseY < this.menuH;
		RenderUtil.roundedRect(hx, 1, 16, this.menuH - 3, 4, hh ? Theme.border : Theme.panelHover);
		PixelIcons.EYE_OFF.drawCentered(hx + 8, this.menuH / 2.0F - 0.5F, 1.0F, Theme.text);
		this.zones.add(new Zone(hx, 0, hx + 16, this.menuH, () -> {
			ReplayEditor.shown = false;
			this.hiddenAt = System.currentTimeMillis();
			layout();
		}, null, "Hide the editor (H)"));
		Replay r = replay();
		String title = r.place + (this.instant ? "  (last " + r.length() / 20 + " seconds)" : "");
		float tx = x + 10, tw = hx - 8 - tx;
		RenderUtil.roundedRect(tx, 2, 34, this.menuH - 5, 4, 0x55EF4444);
		TextUtil.drawCentered(this.fontRendererObj, "REPLAY", tx + 17, 3, 0xFFFF8A8A);
		TextUtil.drawTrimmed(this.fontRendererObj, title, tx + 40, 3, (int) (tw - 44), Theme.textFaded);
	}

	private void drawMenu(int mouseX, int mouseY) {
		List<String> items = new ArrayList<>();
		List<Runnable> acts = new ArrayList<>();
		List<Boolean> enabled = new ArrayList<>();
		List<String> keys = new ArrayList<>();
		switch (this.menuOpen) {
		case "File":
			item(items, acts, enabled, keys, this.instant ? (this.saved ? "Clip Saved" : "Save Clip") : "Saved in Replays", "",
					this.instant && !this.saved, this::saveClip);
			item(items, acts, enabled, keys, "Save Screenshot", "", true, () -> ReplayEditor.setShotFrames(1));
			item(items, acts, enabled, keys, "Export Video...", "", true, () -> this.popup = 1);
			item(items, acts, enabled, keys, "Exit Replay", "Esc", true, this::exit);
			break;
		case "Edit":
			item(items, acts, enabled, keys, "Undo", "Ctrl+Z", ReplayEditor.canUndo(), () -> ReplayEditor.undo());
			item(items, acts, enabled, keys, "Redo", "Ctrl+Y", ReplayEditor.canRedo(), () -> ReplayEditor.redo());
			item(items, acts, enabled, keys, "Delete Keyframe", "Del", ReplayEditor.selected != null, this::deleteSelected);
			item(items, acts, enabled, keys, "Set In Here", "I", true, this::setIn);
			item(items, acts, enabled, keys, "Set Out Here", "O", true, this::setOut);
			item(items, acts, enabled, keys, "Clear In and Out", "", project().in >= 0 || project().out >= 0, () -> {
				ReplayEditor.remember();
				project().in = project().out = -1;
			});
			break;
		case "Camera":
			for (int i = 0; i < ReplayViewer.CAM_COUNT; i++) {
				final int mode = i;
				boolean on = ReplayViewer.camera() == i && !ReplayViewer.pathDriving();
				boolean allowed = !ReplayViewer.needsFree(i) || ReplayViewer.freeAllowed();
				item(items, acts, enabled, keys, (on ? "> " : "   ") + ReplayViewer.CAM_NAMES[i] + (allowed ? "" : " (your worlds)"),
						i == 0 ? "C" : "", allowed, () -> setCamera(mode));
			}
			item(items, acts, enabled, keys, "Add Camera Keyframe", "K", true, this::addCameraKey);
			item(items, acts, enabled, keys, "Add a Title Here", "", true, () -> addKey(EditProject.TITLES, now()));
			item(items, acts, enabled, keys, "Add Slow Motion Here", "", true, this::addSlowMo);
			item(items, acts, enabled, keys, (ReplayViewer.pathDriving() ? "> " : "   ") + "Follow the Keyframes", "",
					project().has(EditProject.CAMERA), () -> ReplayEditor.seek(ReplayViewer.time()));
			item(items, acts, enabled, keys, (ReplayEditor.showPath ? "Hide" : "Show") + " Camera Path", "", true,
					() -> ReplayEditor.showPath = !ReplayEditor.showPath);
			break;
		default:
			item(items, acts, enabled, keys, "Keys and Tips", "", true, () -> this.popup = 2);
			item(items, acts, enabled, keys, (ReplayEditor.shown ? "Hide" : "Show") + " Editor", "H", true, () -> {
				ReplayEditor.shown = false;
				this.hiddenAt = System.currentTimeMillis();
			});
			break;
		}
		float w = 0;
		for (int i = 0; i < items.size(); i++) {
			w = Math.max(w, this.fontRendererObj.getStringWidth(items.get(i)) + this.fontRendererObj.getStringWidth(keys.get(i)) + 28);
		}
		float x = Math.min(this.menuX, this.width - w - 2), y = this.menuH, rh = 13;
		float h = items.size() * rh + 4;
		RenderUtil.shadow(x, y, w, h, 4, 6, 0x66000000);
		RenderUtil.roundedRect(x, y, w, h, 4, 0xFF161B22);
		RenderUtil.roundedOutline(x, y, w, h, 4, 1, Theme.border);
		for (int i = 0; i < items.size(); i++) {
			float iy = y + 2 + i * rh;
			boolean en = enabled.get(i), hov = en && mouseX >= x && mouseX < x + w && mouseY >= iy && mouseY < iy + rh;
			if (hov) {
				RenderUtil.roundedRect(x + 2, iy, w - 4, rh, 3, Theme.accent);
			}
			int col = !en ? 0xFF5B6472 : hov ? 0xFF0B1220 : Theme.text;
			this.fontRendererObj.drawString(items.get(i), (int) (x + 7), (int) (iy + 3), col);
			String k = keys.get(i);
			if (!k.isEmpty()) {
				this.fontRendererObj.drawString(k, (int) (x + w - 6 - this.fontRendererObj.getStringWidth(k)), (int) (iy + 3),
						hov ? 0xFF0B1220 : Theme.textFaded);
			}
			final Runnable a = acts.get(i);
			this.zones.add(new Zone(x, iy, x + w, iy + rh, en ? () -> {
				a.run();
				this.menuOpen = null;
			} : () -> {
			}, null, "menuitem"));
		}
	}

	private static void item(List<String> items, List<Runnable> acts, List<Boolean> enabled, List<String> keys, String label, String key,
			boolean en, Runnable act) {
		items.add(label);
		acts.add(act);
		enabled.add(en);
		keys.add(key);
	}

	private void drawViewportOverlay() {
		// a thin frame round the game, and what the camera is doing
		RenderUtil.rect(this.vw - 1, this.menuH, this.vw, this.tlY, Theme.border);
		String cam = ReplayViewer.pathDriving() ? "Camera: following keyframes" : "Camera: " + ReplayViewer.CAM_NAMES[ReplayViewer.camera()];
		int tw = this.fontRendererObj.getStringWidth(cam);
		RenderUtil.roundedRect(4, this.menuH + 4, tw + 10, 13, 5, 0x99101318);
		this.zones.add(new Zone(4, this.menuH + 4, 14 + tw, this.menuH + 17, () -> this.sideTab = TAB_CAMERA, null,
				"Pick a camera (C)"));
		this.fontRendererObj.drawString(cam, 9, (int) this.menuH + 7, ReplayViewer.pathDriving() ? Theme.accentLight : Theme.text);
		boolean touch = net.aeroclient.input.TouchInput.touchMode();
		String hint = ReplayViewer.camera() == ReplayViewer.CAM_TRACK
				? (touch ? "Hold the buttons to move it  -  it keeps looking at them" : "W A S D, E, Q: move it  -  it keeps looking at them")
				: ReplayViewer.camera() == ReplayViewer.CAM_FREE
				? (touch ? "Drag to look  -  hold the buttons to fly  -  pinch: speed" : "Drag to look  -  W A S D, E up, Q down  -  scroll: speed")
				: touch ? "Drag to look  -  + Camera Keyframe adds one" : "Drag to look  -  K: add camera keyframe";
		if (this.vw > this.fontRendererObj.getStringWidth(hint) + 24 && !ReplayViewer.pathDriving() && !ReplayPov.hudShown()) {
			RenderUtil.roundedRect(4, this.tlY - 17, this.fontRendererObj.getStringWidth(hint) + 10, 13, 5, 0x77101318);
			this.fontRendererObj.drawString(hint, 9, (int) this.tlY - 14, Theme.textFaded);
		}
		if (net.aeroclient.input.TouchInput.touchMode() && flies()) {
			drawFlyPad();
		}
		if (this.flash != null && System.currentTimeMillis() < this.flashUntil) {
			int fw = this.fontRendererObj.getStringWidth(this.flash);
			float fx = this.vw / 2.0F - fw / 2.0F - 7;
			RenderUtil.roundedRect(fx, this.menuH + 22, fw + 14, 14, 7, 0xCC101318);
			TextUtil.drawCentered(this.fontRendererObj, this.flash, this.vw / 2.0F, this.menuH + 25, Theme.accentLight);
		}
	}

	/** Touch screens: buttons to fly the free camera (hold them). */
	private void drawFlyPad() {
		float b = 16, g = 2, right = this.vw - 6, bottom = this.tlY - 6;
		float cx = right - b * 1.5F - g, cy = bottom - b * 1.5F - g;
		holdButton(cx - b / 2, cy - b * 1.5F - g, b, "W", 1, 0, 0);
		holdButton(cx - b / 2, cy + b / 2 + g, b, "S", -1, 0, 0);
		holdButton(cx - b * 1.5F - g, cy - b / 2, b, "A", 0, 1, 0);
		holdButton(cx + b / 2 + g, cy - b / 2, b, "D", 0, -1, 0);
		holdButton(cx - b * 3.2F, cy - b * 1.5F - g, b, "Up", 0, 0, 1);
		holdButton(cx - b * 3.2F, cy + b / 2 + g, b, "Dn", 0, 0, -1);
	}

	private void holdButton(float x, float y, float b, String label, float fw, float st, float up) {
		boolean on = this.drag == HOLD && this.holdZone != null && this.holdZone.x0 == x && this.holdZone.y0 == y;
		RenderUtil.roundedRect(x, y, b, b, 4, on ? Theme.accent : 0xAA101318);
		TextUtil.drawCentered(this.fontRendererObj, label, x + b / 2, y + b / 2 - 4, on ? 0xFF0B1220 : Theme.text);
		Zone z = new Zone(x, y, x + b, y + b, null, null, null);
		z.hold = () -> {
			if (ReplayViewer.pathDriving()) {
				takeCamera();
			}
			ReplayEditor.cameraMovedByHand();
			float s = this.flySpeed * this.frameDt;
			ReplayViewer.moveCamera(fw * s, st * s, up * s);
		};
		this.zones.add(z);
	}

	// ---------------- the side panel ----------------

	private void drawSide(int mouseX, int mouseY) {
		float x = this.vw, y = this.menuH, w = this.sideW, h = this.tlY - this.menuH;
		RenderUtil.rect(x, y, x + w, y + h, 0xFF11161D);
		// tabs
		String[][] names = { { "Players", "Visuals", "Camera", "Keyframe" }, { "Players", "Visuals", "Camera", "Key" },
				{ "Who", "Look", "Cam", "Key" } };
		String[] tabs = names[2];
		float textW = 0;
		for (String[] option : names) { // the longest names that fit
			float tw0 = 0;
			for (String t : option) {
				tw0 += this.fontRendererObj.getStringWidth(t);
			}
			if (tw0 + 20 <= w - 8) {
				tabs = option;
				textW = tw0;
				break;
			}
			textW = tw0;
		}
		float extra = Math.max(0, (w - 8 - textW) / tabs.length);
		float tx = x + 4;
		for (int i = 0; i < tabs.length; i++) {
			float tw = this.fontRendererObj.getStringWidth(tabs[i]) + extra;
			boolean on = this.sideTab == i, hov = mouseX >= tx && mouseX < tx + tw && mouseY >= y + 3 && mouseY < y + 16;
			RenderUtil.roundedRect(tx + 1, y + 3, tw - 2, 13, 4, on ? Theme.accent : hov ? Theme.panelHover : 0xFF1A212B);
			TextUtil.drawCenteredTrimmed(this.fontRendererObj, tabs[i], tx + tw / 2, y + 6, (int) tw - 4, on ? 0xFF0B1220 : Theme.text);
			final int tab = i;
			this.zones.add(new Zone(tx, y + 3, tx + tw, y + 16, () -> {
				this.sideTab = tab;
				this.sideScroll = 0;
			}, null, null));
			tx += tw;
		}
		float cy = y + 21;
		int firstZone = this.zones.size();
		RenderUtil.pushClip(x, cy - 1, x + w, y + h);
		// tabs taller than the panel scroll (mouse wheel, or drag an empty spot)
		this.contentBottom = cy;
		if (this.sideTab != 0) {
			cy -= this.sideScroll;
		}
		switch (this.sideTab) {
		case 0:
			drawPlayers(x, cy, w, y + h, mouseX, mouseY);
			break;
		case 1:
			drawVisuals(x, cy, w, mouseX, mouseY);
			break;
		case TAB_CAMERA:
			drawCameraTab(x, cy, w, y + h, mouseX, mouseY);
			break;
		default:
			drawKeyframe(x, cy, w, mouseX, mouseY);
			break;
		}
		RenderUtil.popClip();
		clipZones(firstZone, y + 20, y + h);
		float overflow = this.sideTab == 0 ? 0 : this.contentBottom + this.sideScroll - (y + h) + 4;
		this.sideScroll = Math.max(0, Math.min(this.sideScroll, Math.max(0, overflow)));
		if (overflow > 0 && this.sideTab != 0) { // a little bar shows there's more
			float barH = Math.max(10, (h - 21) * (h - 21) / (h - 21 + overflow));
			float barY = y + 21 + (h - 21 - barH) * (this.sideScroll / overflow);
			RenderUtil.roundedRect(x + w - 3, barY, 2, barH, 1, 0x88FFFFFF);
		}
	}

	/** Click areas made since {@code from} only count where they can be seen (between top and bottom). */
	private void clipZones(int from, float top, float bottom) {
		for (int i = this.zones.size() - 1; i >= from; i--) {
			Zone z = this.zones.get(i);
			if (z.y1 <= top || z.y0 >= bottom) {
				this.zones.remove(i);
			} else if (z.y0 < top || z.y1 > bottom) {
				Zone c = new Zone(z.x0, Math.max(top, z.y0), z.x1, Math.min(bottom, z.y1), z.click, z.drag, z.tip);
				c.hold = z.hold;
				this.zones.set(i, c);
			}
		}
	}

	private void drawPlayers(float x, float y, float w, float bottom, int mouseX, int mouseY) {
		List<Replay.Actor> actors = ReplayViewer.actors();
		// "You" first, then players, then mobs
		actors.sort((a, b) -> a.self != b.self ? (a.self ? -1 : 1) : a.kind != b.kind ? Integer.compare(a.kind, b.kind) : a.name.compareTo(b.name));
		float bw = (w - 12) / 2.0F;
		smallButton(x + 4, y, bw, 12, "Show All", mouseX, mouseY, true, () -> ReplayEditor.showAll(), null);
		smallButton(x + 8 + bw, y, bw, 12, "Hide All", mouseX, mouseY, true, () -> {
			for (Replay.Actor a : actors) {
				if (!a.self) {
					ReplayEditor.hide(a.id, true);
				}
			}
		}, null);
		float rowsTop = y + 16, rh = 13;
		float maxScroll = Math.max(0, actors.size() * rh - (bottom - rowsTop - 14));
		this.playersScroll = Math.min(this.playersScroll, maxScroll);
		float ry = rowsTop - this.playersScroll;
		RenderUtil.pushClip(x, rowsTop - 1, x + w, bottom - 14);
		for (Replay.Actor a : actors) {
			if (ry + rh > rowsTop - 1 && ry < bottom - 14) {
				boolean hidden = ReplayEditor.actorHidden(a.id), followed = ReplayViewer.follow() == a.id || (a.self && ReplayViewer.follow() < 0);
				boolean hov = mouseX >= x + 2 && mouseX < x + w - 2 && mouseY >= ry && mouseY < ry + rh;
				if (hov || followed) {
					RenderUtil.roundedRect(x + 2, ry, w - 4, rh - 1, 3, followed ? 0x3338BDF8 : Theme.panelHover);
				}
				// the eye: show or hide
				float ex = x + 4;
				(hidden ? PixelIcons.EYE_OFF : PixelIcons.EYE).drawCentered(ex + 5, ry + 6, 1.0F, hidden ? 0xFF5B6472 : Theme.text);
				float zy0 = Math.max(ry, rowsTop), zy1 = Math.min(ry + rh, bottom - 14);
				this.zones.add(new Zone(ex, zy0, ex + 11, zy1, () -> ReplayEditor.hide(a.id, !hidden), null,
						hidden ? "Show " + a.name : "Hide " + a.name));
				int dot = a.self ? Theme.accent : a.kind == 0 ? 0xFFA78BFA : 0xFF4ADE80;
				RenderUtil.circle(x + 20, ry + 6, 2.5F, dot);
				String label = a.self ? a.name + " (you)" : a.kind == 0 ? a.name : prettyMob(a.name);
				TextUtil.drawTrimmed(this.fontRendererObj, label, x + 26, ry + 3, (int) w - 32, hidden ? 0xFF5B6472 : Theme.text);
				this.zones.add(new Zone(x + 16, zy0, x + w - 2, zy1, () -> follow(a), null,
						a.self || ReplayViewer.freeAllowed() ? "Follow " + label + " with the camera" : "Following others: your worlds only"));
			}
			ry += rh;
		}
		RenderUtil.popClip();
		if (actors.isEmpty()) {
			TextUtil.drawCentered(this.fontRendererObj, "Nobody was recorded.", x + w / 2, rowsTop + 4, Theme.textFaded);
		}
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, actors.size() + " in this replay", x + w / 2, bottom - 11, (int) w - 8,
				Theme.textFaded);
	}

	private void follow(Replay.Actor a) {
		if (!a.self && !ReplayViewer.freeAllowed()) {
			Toasts.info("Your worlds only", "On servers the camera stays with you.");
			return;
		}
		ReplayEditor.cameraMovedByHand();
		ReplayViewer.drivePath(null);
		ReplayViewer.setFollow(a.self ? -1 : a.id);
		if (ReplayViewer.camera() == ReplayViewer.CAM_FREE) {
			ReplayViewer.setCamera(ReplayViewer.CAM_YOU);
		}
		say("Following " + (a.self ? "you" : a.kind == 0 ? a.name : prettyMob(a.name)));
	}

	private static String prettyMob(String id) {
		String s = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
		s = s.replace('_', ' ');
		return s.isEmpty() ? id : Character.toUpperCase(s.charAt(0)) + s.substring(1);
	}

	/** The Camera tab: every camera, and the settings of the one you're using. */
	private void drawCameraTab(float x, float y, float w, float bottom, int mouseX, int mouseY) {
		int cam = ReplayViewer.camera();
		float ry = y, rh = 12;
		for (int i = 0; i < ReplayViewer.CAM_COUNT; i++) {
			final int mode = i;
			boolean allowed = !ReplayViewer.needsFree(i) || ReplayViewer.freeAllowed();
			boolean on = cam == i && !ReplayViewer.pathDriving();
			boolean hov = allowed && mouseX >= x + 2 && mouseX < x + w - 2 && mouseY >= ry && mouseY < ry + rh;
			if (on || hov) {
				RenderUtil.roundedRect(x + 2, ry, w - 4, rh - 1, 3, on ? Theme.accent : Theme.panelHover);
			}
			RenderUtil.circle(x + 8, ry + 5.5F, 2.5F, on ? 0xFF0B1220 : allowed ? Theme.accentLight : 0xFF5B6472);
			TextUtil.drawTrimmed(this.fontRendererObj, ReplayViewer.CAM_NAMES[i] + (allowed ? "" : " (your worlds)"), x + 14, ry + 2,
					(int) w - 18, on ? 0xFF0B1220 : allowed ? Theme.text : 0xFF5B6472);
			this.zones.add(new Zone(x + 2, ry, x + w - 2, ry + rh, allowed ? () -> {
				setCamera(mode);
				say("Camera: " + ReplayViewer.CAM_NAMES[mode]);
			} : () -> setCamera(mode), null, ReplayViewer.CAM_HELP[i]));
			ry += rh;
		}
		ry += 4;
		if (ReplayViewer.pathDriving()) {
			wrapped("The camera is following its keyframes. Move it to take it back.", x + w / 2, ry, w - 10, Theme.textFaded);
			return;
		}
		ry = wrapped(ReplayViewer.CAM_HELP[cam] + ".", x + w / 2, ry, w - 10, Theme.accentLight) + 2;
		if (cam >= ReplayViewer.CAM_ORBIT && cam != ReplayViewer.CAM_TRACK) {
			Runnable byHand = ReplayEditor::cameraMovedByHand;
			if (cam != ReplayViewer.CAM_TOP) {
				ry = slider(x + 6, ry, w - 12, "Distance " + Math.round(ReplayViewer.camDistance * 10) / 10.0F, ReplayViewer.camDistance, 1.5,
						maxDistance(), byHand, v -> ReplayViewer.camDistance = (float) v, mouseX, mouseY);
				ry = slider(x + 6, ry, w - 12, "Height " + Math.round(ReplayViewer.camHeight * 10) / 10.0F, ReplayViewer.camHeight, -3, 10,
						byHand, v -> ReplayViewer.camHeight = (float) v, mouseX, mouseY);
			} else {
				ry = slider(x + 6, ry, w - 12, "Height " + Math.round(ReplayViewer.camDistance * 10) / 10.0F, ReplayViewer.camDistance, 1.5,
						maxDistance(), byHand, v -> ReplayViewer.camDistance = (float) v, mouseX, mouseY);
			}
			ry = slider(x + 6, ry, w - 12, (cam == ReplayViewer.CAM_ORBIT ? "Start Angle " : "Angle ") + Math.round(ReplayViewer.camTurn),
					ReplayViewer.camTurn, -180, 180, byHand, v -> ReplayViewer.camTurn = Math.round(v), mouseX, mouseY);
			if (cam == ReplayViewer.CAM_ORBIT) {
				ry = slider(x + 6, ry, w - 12, "Speed " + Math.round(ReplayViewer.orbitSpeed) + " degrees a second", ReplayViewer.orbitSpeed,
						-90, 90, byHand, v -> ReplayViewer.orbitSpeed = Math.round(v), mouseX, mouseY);
			}
		} else if (cam == ReplayViewer.CAM_FREE || cam == ReplayViewer.CAM_TRACK) {
			ry = slider(x + 6, ry, w - 12, "Fly Speed " + Math.round(this.flySpeed), this.flySpeed, 1, 40, null,
					v -> this.flySpeed = (float) v, mouseX, mouseY);
		}
		smallButton(x + 4, ry, w - 8, 12, "+ Cut to This Camera Here", mouseX, mouseY, true, () -> addKey(EditProject.CUTS, now()),
				"Add a Camera Cuts keyframe: the video switches to this camera at the playhead");
	}

	private void drawVisuals(float x, float y, float w, int mouseX, int mouseY) {
		float ry = y;
		ry = toggleRow(x, ry, w, "Name Tags", ReplayEditor.names, () -> ReplayEditor.names = !ReplayEditor.names, mouseX, mouseY,
				"Names above players' heads");
		ry = toggleRow(x, ry, w, "Camera Path", ReplayEditor.showPath, () -> ReplayEditor.showPath = !ReplayEditor.showPath, mouseX,
				mouseY, "The camera's path, drawn in the world (never in videos)");
		ry = toggleRow(x, ry, w, "Night Vision", ReplayEditor.night, () -> ReplayEditor.night = !ReplayEditor.night, mouseX, mouseY,
				"See in the dark");
		ry = toggleRow(x, ry, w, "Hand and Hotbar", ReplayEditor.pov, () -> ReplayEditor.pov = !ReplayEditor.pov, mouseX, mouseY,
				"The You camera: the hand, items, hotbar, hearts and hunger as they were");
		// time of day
		boolean timeKeys = project().has(EditProject.TIME);
		ry = toggleRow(x, ry, w, "Set Time of Day", ReplayEditor.timeOfDay >= 0 || timeKeys, () -> {
			ReplayEditor.timeOfDay = ReplayEditor.timeOfDay >= 0 ? -1 : (int) Math.floorMod(this.mc.world.getWorldTime(), 24000L);
		}, mouseX, mouseY, timeKeys ? "Time of Day keyframes are in charge" : "Change the time of day in the replay");
		if (ReplayEditor.timeOfDay >= 0 && !timeKeys) {
			ry = slider(x + 6, ry, w - 12, clock24(ReplayEditor.timeOfDay), ReplayEditor.timeOfDay, 0, 23999, null,
					v -> ReplayEditor.timeOfDay = (int) v, mouseX, mouseY);
		}
		// weather
		String[] weathers = { "As It Was", "Clear", "Rain", "Thunderstorm" };
		this.fontRendererObj.drawString("Weather", (int) x + 6, (int) ry + 3, Theme.text);
		float bw = w * 0.5F;
		smallButton(x + w - bw - 5, ry, bw, 12, weathers[ReplayEditor.weather], mouseX, mouseY, true,
				() -> ReplayEditor.weather = (ReplayEditor.weather + 1) % 4, "Click to change");
		ry += 15;
		// FOV
		boolean fovKeys = project().has(EditProject.FOV);
		ry = toggleRow(x, ry, w, "Set FOV", ReplayEditor.fov > 0 || fovKeys, () -> {
			ReplayEditor.fov = ReplayEditor.fov > 0 ? 0 : Math.round(this.mc.gameSettings.fovSetting);
		}, mouseX, mouseY, fovKeys ? "FOV keyframes are in charge" : "Zoom the camera in or out");
		if (ReplayEditor.fov > 0 && !fovKeys) {
			ry = slider(x + 6, ry, w - 12, "FOV " + ReplayEditor.fov, ReplayEditor.fov, 10, 150, null, v -> ReplayEditor.fov = (int) v,
					mouseX, mouseY);
		}
		ry += 4;
		String foot = "Visuals only change this replay, never your game.";
		if (ry + this.fontRendererObj.listFormattedStringToWidth(foot, (int) w - 10).size() * 10 < this.tlY - 2) {
			wrapped(foot, x + w / 2, ry, w - 10, Theme.textFaded);
		}
	}

	private void drawKeyframe(float x, float y, float w, int mouseX, int mouseY) {
		Key k = ReplayEditor.selected;
		int kind = k == null ? -1 : project().kindOf(k);
		if (kind < 0) {
			ReplayEditor.selected = null;
			String[] lines = { "Pick a keyframe on the", "timeline to change it.", "", "K adds a camera keyframe.", "Right-click a track to",
					"add one there." };
			for (int i = 0; i < lines.length; i++) {
				TextUtil.drawCenteredTrimmed(this.fontRendererObj, lines[i], x + w / 2, y + 4 + i * 11, (int) w - 8,
						i < 2 ? Theme.text : Theme.textFaded);
			}
			return;
		}
		RenderUtil.circle(x + 9, y + 4, 3, EditProject.COLORS[kind]);
		TextUtil.drawTrimmed(this.fontRendererObj, EditProject.NAMES[kind] + " keyframe", x + 16, y, (int) w - 20, Theme.text);
		this.fontRendererObj.drawString("at " + clockFine(k.tick), (int) x + 16, (int) y + 10, Theme.textFaded);
		float ry = y + 22, bw = (w - 12) / 2.0F;
		smallButton(x + 4, ry, bw, 12, "Go There", mouseX, mouseY, true, () -> seek(k.tick), "Move the playhead to it");
		smallButton(x + 8 + bw, ry, bw, 12, "Delete", mouseX, mouseY, true, this::deleteSelected, "Delete it (Del)");
		ry += 16;
		if (kind == EditProject.CUTS) {
			drawCutKey(k, x, ry, w, mouseX, mouseY);
			return;
		}
		if (kind == EditProject.TITLES) {
			drawTitleKey(k, x, ry, w, mouseX, mouseY);
			return;
		}
		this.fontRendererObj.drawString("Moving to the next:", (int) x + 6, (int) ry, Theme.textFaded);
		ry += 10;
		float ew = (w - 12) / 3.0F;
		for (int i = 0; i < 3; i++) {
			final int ease = i;
			boolean on = k.ease == i;
			float ex = x + 4 + i * (ew + 2);
			boolean hov = mouseX >= ex && mouseX < ex + ew && mouseY >= ry && mouseY < ry + 12;
			RenderUtil.roundedRect(ex, ry, ew, 12, 4, on ? Theme.accent : hov ? Theme.border : Theme.panelHover);
			TextUtil.drawCenteredTrimmed(this.fontRendererObj, EditProject.EASE_NAMES[i], ex + ew / 2, ry + 2, (int) ew - 2,
					on ? 0xFF0B1220 : Theme.text);
			this.zones.add(new Zone(ex, ry, ex + ew, ry + 12, () -> {
				ReplayEditor.remember();
				k.ease = ease;
			}, null, i == 0 ? "A smooth curve through the keyframes" : i == 1 ? "A straight line at an even speed" : "Stay put, then jump"));
		}
		ry += 17;
		switch (kind) {
		case EditProject.CAMERA:
			smallButton(x + 4, ry, w - 8, 12, "Use the Camera Now", mouseX, mouseY, true, () -> {
				ReplayEditor.remember();
				double roll = k.v[5];
				double[] p = ReplayViewer.currentPose();
				System.arraycopy(p, 0, k.v, 0, 5);
				k.v[5] = roll;
				say("Keyframe moved to the camera");
			}, "Put this keyframe where the camera is");
			ry += 16;
			ry = slider(x + 6, ry, w - 12, "Roll " + Math.round(k.v[5]) + " degrees", k.v[5], -90, 90, ReplayEditor::remember,
					v -> k.v[5] = Math.round(v), mouseX, mouseY);
			TextUtil.drawTrimmed(this.fontRendererObj, (int) k.v[0] + ", " + (int) k.v[1] + ", " + (int) k.v[2], x + 6, ry, (int) w - 12,
					Theme.textFaded);
			break;
		case EditProject.FOV:
			slider(x + 6, ry, w - 12, "FOV " + Math.round(k.v[0]), k.v[0], 10, 150, ReplayEditor::remember, v -> k.v[0] = Math.round(v),
					mouseX, mouseY);
			break;
		case EditProject.TIME:
			slider(x + 6, ry, w - 12, clock24((int) k.v[0]), k.v[0], 0, 23999, ReplayEditor::remember, v -> k.v[0] = Math.round(v),
					mouseX, mouseY);
			break;
		case EditProject.SPEED:
			slider(x + 6, ry, w - 12, "Speed " + Math.round(k.v[0] * 100) / 100.0 + "x", k.v[0], 0.1, 5, ReplayEditor::remember,
					v -> k.v[0] = Math.round(v * 20) / 20.0, mouseX, mouseY);
			break;
		default:
			slider(x + 6, ry, w - 12, "Shake " + Math.round(k.v[0] * 100) + "%", k.v[0], 0, 1, ReplayEditor::remember,
					v -> k.v[0] = Math.round(v * 100) / 100.0, mouseX, mouseY);
			break;
		}
	}

	// ---------------- titles ----------------

	private net.minecraft.client.gui.GuiTextField titleField;
	private Key titleFieldKey;
	private boolean titleTyping;

	private void focusTitle(Key k) {
		titleFieldSized(this.titleField == null ? 100 : this.titleField.getWidth());
		this.titleFieldKey = k;
		this.titleField.setText(k.text);
		this.titleField.setFocused(true);
		this.titleField.setCursorPositionEnd();
		this.titleField.setSelectionPos(0); // (all picked: typing replaces it)
	}

	/** The words box, made again when the panel's width changes (its width can't change). */
	private void titleFieldSized(int w) {
		if (this.titleField != null && this.titleField.getWidth() == w) {
			return;
		}
		net.minecraft.client.gui.GuiTextField old = this.titleField;
		this.titleField = new net.minecraft.client.gui.GuiTextField(0, this.fontRendererObj, 0, 0, w, 14);
		this.titleField.setMaxStringLength(120);
		if (old != null) {
			this.titleField.setText(old.getText());
			this.titleField.setFocused(old.isFocused());
			this.titleField.setCursorPositionEnd();
		}
	}

	/** True while you're typing a title (keys go to the words, not the editor's shortcuts). */
	private boolean typingTitle() {
		return this.titleField != null && this.titleField.isFocused() && this.titleFieldKey == ReplayEditor.selected
				&& this.titleFieldKey != null;
	}

	/** A title: its words, how long it shows, size, place and color. */
	private void drawTitleKey(Key k, float x, float y, float w, int mouseX, int mouseY) {
		if (this.titleField == null || this.titleFieldKey != k) {
			focusTitle(k); // (another title picked: its words, not typing yet)
			this.titleField.setFocused(false);
		}
		this.fontRendererObj.drawString("Words:", (int) x + 6, (int) y, Theme.textFaded);
		y += 10;
		titleFieldSized((int) w - 12);
		this.titleField.xPosition = (int) x + 6;
		this.titleField.yPosition = (int) y;
		this.titleField.drawTextBox();
		this.zones.add(new Zone(x + 6, y, x + w - 6, y + 14, () -> this.titleField.setFocused(true), null, "Type the title"));
		y += 18;
		y = slider(x + 6, y, w - 12, "Shows for " + Math.round(k.v[0] * 10) / 10.0 + " s", k.v[0], 0.5, 15, ReplayEditor::remember,
				v -> k.v[0] = Math.round(v * 2) / 2.0, mouseX, mouseY);
		y = row3(x, y, w, "Size", EditProject.TITLE_SIZES, k, 1, mouseX, mouseY);
		y = row3(x, y, w, "Place", EditProject.TITLE_PLACES, k, 2, mouseX, mouseY);
		// colors: little swatches
		this.fontRendererObj.drawString("Color", (int) x + 6, (int) y + 2, Theme.textFaded);
		float sx = x + 36, sw = Math.min(16, (w - 42) / EditProject.TITLE_COLORS.length - 2);
		for (int i = 0; i < EditProject.TITLE_COLORS.length; i++) {
			final int ci = i;
			float cx = sx + i * (sw + 2);
			boolean on = Math.round(k.v[3]) == i;
			RenderUtil.roundedRect(cx - (on ? 1 : 0), y - (on ? 1 : 0), sw + (on ? 2 : 0), 12 + (on ? 2 : 0), 4, on ? 0xFFFFFFFF : Theme.border);
			RenderUtil.roundedRect(cx + 1, y + 1, sw - 2, 10, 3, EditProject.TITLE_COLORS[i]);
			this.zones.add(new Zone(cx, y, cx + sw, y + 12, () -> {
				ReplayEditor.remember();
				k.v[3] = ci;
			}, null, EditProject.TITLE_COLOR_NAMES[i]));
		}
	}

	/** A row of three choices for value c of a keyframe. */
	private float row3(float x, float y, float w, String label, String[] names, Key k, int c, int mouseX, int mouseY) {
		this.fontRendererObj.drawString(label, (int) x + 6, (int) y + 2, Theme.textFaded);
		float bx = x + 36, bw = (w - 42 - 4) / 3.0F;
		for (int i = 0; i < 3; i++) {
			final int ci = i;
			choice(bx + i * (bw + 2), y, bw, names[i], Math.round(k.v[c]) == i, () -> {
				ReplayEditor.remember();
				k.v[c] = ci;
			}, mouseX, mouseY);
		}
		return y + 15;
	}

	/** Self-test: the editor's Add Slow Motion Here, Add a Title Here and Export Video (window) actions. */
	public void testSlowMo() {
		addSlowMo();
	}

	public Key testAddTitle(String words) {
		addKey(EditProject.TITLES, now());
		Key k = ReplayEditor.selected;
		k.text = words;
		this.titleField = null; // (the words box shows the new words)
		return k;
	}

	public void testExportWindow() {
		this.popup = 1;
	}

	/** Slow motion around the playhead: speeds down to 25%, stays there for 2 seconds, then back up (four Speed keyframes). */
	private void addSlowMo() {
		int t = now(), len = length();
		double normal = project().eval(EditProject.SPEED, t) != null ? 1.0D : ReplayViewer.speed();
		ReplayEditor.remember();
		project().on[EditProject.SPEED] = true;
		int[] at = { t - 20, t - 4, t + 40, t + 56 };
		double[] v = { normal, 0.25D, 0.25D, normal };
		for (int i = 0; i < 4; i++) {
			Key k = project().add(EditProject.SPEED, Math.max(0, Math.min(len - 1, at[i])), new double[] { v[i] });
			k.ease = i == 1 ? EditProject.LINEAR : EditProject.SMOOTH; // (ease in, hold steady, ease out)
		}
		say("Slow motion added: it slows down here and speeds up again");
	}

	/** A Camera Cuts keyframe: which camera the video switches to here, and its settings. */
	private void drawCutKey(Key k, float x, float y, float w, int mouseX, int mouseY) {
		if (project().has(EditProject.CAMERA)) { // the camera path wins over cuts
			y = wrapped("Camera keyframes are in charge: turn them off (the eye on the Camera track) to use cuts.", x + w / 2, y, w - 10,
					0xFFFBBF24) + 3;
		}
		this.fontRendererObj.drawString("Switch to:", (int) x + 6, (int) y, Theme.textFaded);
		float ry = y + 10, cw = (w - 10) / 2.0F;
		int mode = (int) Math.round(k.v[0]);
		for (int i = 0; i < ReplayViewer.CAM_COUNT; i++) {
			final int m = i;
			float cx = x + 4 + (i % 2) * (cw + 2), cy = ry + (i / 2) * 13;
			boolean on = mode == i, hov = mouseX >= cx && mouseX < cx + cw && mouseY >= cy && mouseY < cy + 12;
			RenderUtil.roundedRect(cx, cy, cw, 12, 4, on ? Theme.accent : hov ? Theme.border : Theme.panelHover);
			TextUtil.drawCenteredTrimmed(this.fontRendererObj, ReplayViewer.CAM_NAMES[i], cx + cw / 2, cy + 2, (int) cw - 2,
					on ? 0xFF0B1220 : Theme.text);
			this.zones.add(new Zone(cx, cy, cx + cw, cy + 12, () -> {
				ReplayEditor.remember();
				k.v[0] = m;
			}, null, ReplayViewer.CAM_HELP[i]));
		}
		ry += ((ReplayViewer.CAM_COUNT + 1) / 2) * 13 + 3;
		if (mode >= ReplayViewer.CAM_ORBIT) { // (Look At: where it stands, from who it looks at)
			ry = slider(x + 6, ry, w - 12, "Distance " + Math.round(k.v[1] * 10) / 10.0, k.v[1], 1.5, maxDistance(), ReplayEditor::remember,
					v -> k.v[1] = Math.round(v * 10) / 10.0, mouseX, mouseY);
			ry = slider(x + 6, ry, w - 12, "Height " + Math.round(k.v[2] * 10) / 10.0, k.v[2], -3, 10, ReplayEditor::remember,
					v -> k.v[2] = Math.round(v * 10) / 10.0, mouseX, mouseY);
			ry = slider(x + 6, ry, w - 12, "Angle " + Math.round(k.v[3]), k.v[3], -180, 180, ReplayEditor::remember,
					v -> k.v[3] = Math.round(v), mouseX, mouseY);
			if (mode == ReplayViewer.CAM_ORBIT) {
				slider(x + 6, ry, w - 12, "Speed " + Math.round(k.v[4]), k.v[4], -90, 90, ReplayEditor::remember, v -> k.v[4] = Math.round(v),
						mouseX, mouseY);
			}
		}
	}

	private float toggleRow(float x, float y, float w, String label, boolean on, Runnable act, int mouseX, int mouseY, String tip) {
		this.contentBottom = Math.max(this.contentBottom, y + 13);
		boolean hov = mouseX >= x + 2 && mouseX < x + w - 2 && mouseY >= y && mouseY < y + 13;
		if (hov) {
			RenderUtil.roundedRect(x + 2, y, w - 4, 13, 3, Theme.panelHover);
		}
		TextUtil.drawTrimmed(this.fontRendererObj, label, x + 6, y + 3, (int) w - 32, Theme.text);
		float sx = x + w - 24;
		RenderUtil.roundedRect(sx, y + 3, 18, 8, 4, on ? Theme.accent : 0xFF2B3646);
		RenderUtil.circle(on ? sx + 14 : sx + 4, y + 7, 3, 0xFFFFFFFF);
		this.zones.add(new Zone(x + 2, y, x + w - 2, y + 13, act, null, tip));
		return y + 15;
	}

	private float slider(float x, float y, float w, String label, double value, double min, double max, Runnable onStart,
			DoubleConsumer onChange, int mouseX, int mouseY) {
		this.contentBottom = Math.max(this.contentBottom, y + 21);
		TextUtil.drawTrimmed(this.fontRendererObj, label, x, y, (int) w, Theme.text);
		float by = y + 11;
		float f = (float) Math.max(0, Math.min(1, (value - min) / (max - min)));
		RenderUtil.roundedRect(x, by, w, 4, 2, 0xFF2B3646);
		RenderUtil.roundedRect(x, by, Math.max(4, w * f), 4, 2, Theme.accent);
		RenderUtil.circle(x + w * f, by + 2, 4, 0xFFFFFFFF);
		this.zones.add(new Zone(x - 3, by - 4, x + w + 3, by + 8, onStart, mx -> {
			double ff = Math.max(0, Math.min(1, (mx - x) / w));
			onChange.accept(min + ff * (max - min));
		}, null));
		return y + 21;
	}

	private void smallButton(float x, float y, float w, float h, String label, int mouseX, int mouseY, boolean en, Runnable act, String tip) {
		this.contentBottom = Math.max(this.contentBottom, y + h);
		boolean hov = en && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
		RenderUtil.roundedRect(x, y, w, h, 4, hov ? Theme.border : Theme.panelHover);
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, label, x + w / 2, y + (h - 8) / 2, (int) w - 4, en ? Theme.text : 0xFF5B6472);
		this.zones.add(new Zone(x, y, x + w, y + h, en ? act : () -> {
		}, null, tip));
	}

	// ---------------- the timeline ----------------

	private void drawTimeline(int mouseX, int mouseY) {
		EditProject p = project();
		int len = length();
		clampView();
		RenderUtil.rect(0, this.tlY, this.width, this.height, 0xFF0E1218);
		RenderUtil.rect(0, this.tlY, this.width, this.tlY + 1, Theme.border);
		drawControls(mouseX, mouseY);
		// track names
		for (int i = 0; i < EditProject.KINDS; i++) {
			float ry = this.tracksY + i * this.rowH;
			RenderUtil.rect(0, ry, this.width, ry + this.rowH, i % 2 == 0 ? 0xFF121821 : 0xFF0F141B);
			final int kind = i;
			boolean on = p.on[i];
			(on ? PixelIcons.EYE : PixelIcons.EYE_OFF).drawCentered(8, ry + this.rowH / 2, 1.0F, on ? Theme.text : 0xFF5B6472);
			this.zones.add(new Zone(1, ry, 15, ry + this.rowH, () -> {
				ReplayEditor.remember();
				p.on[kind] = !p.on[kind];
			}, null, (on ? "Turn off " : "Turn on ") + EditProject.NAMES[i] + " keyframes"));
			RenderUtil.rect(16, ry + 2, 18, ry + this.rowH - 2, EditProject.COLORS[i]);
			TextUtil.drawTrimmed(this.fontRendererObj, EditProject.SHORT_NAMES[i], 21, ry + (this.rowH - 8) / 2, (int) (this.nameW - 36),
					on ? Theme.text : 0xFF5B6472);
			// "+": add a keyframe here, at the playhead
			float px = this.nameW - 13;
			boolean hov = mouseX >= px && mouseX < px + 11 && mouseY >= ry && mouseY < ry + this.rowH;
			RenderUtil.roundedRect(px, ry + this.rowH / 2 - 5, 10, 10, 3, hov ? Theme.accent : Theme.panelHover);
			PixelIcons.PLUS.drawCentered(px + 5, ry + this.rowH / 2, 1.0F, hov ? 0xFF0B1220 : Theme.text);
			this.zones.add(new Zone(px, ry, px + 11, ry + this.rowH, () -> addKey(kind, now()), null,
					"Add a " + EditProject.NAMES[i] + " keyframe at the playhead"));
		}
		RenderUtil.rect(this.nameW - 1, this.rulerY, this.nameW, this.barY - 1, Theme.border);
		// the ruler
		RenderUtil.rect(this.laneX, this.rulerY, this.laneX + this.laneW, this.rulerY + this.rulerH, 0xFF161D27);
		RenderUtil.pushClip(this.laneX, this.rulerY, this.laneX + this.laneW, this.barY - 1);
		double ticksPerPx = this.viewLen / this.laneW;
		double[] steps = { 1, 2, 5, 10, 20, 40, 100, 200, 400, 600, 1200, 2400, 6000 };
		double step = steps[steps.length - 1];
		for (double s : steps) {
			if (s / ticksPerPx >= 34) {
				step = s;
				break;
			}
		}
		double first = Math.floor(this.viewStart / step) * step;
		RenderUtil.beginBatch(false);
		for (double t = first; t <= this.viewStart + this.viewLen + step; t += step) {
			float tx = tickToX(t);
			RenderUtil.batchRect(tx, this.rulerY + 5, tx + 1, this.rulerY + this.rulerH, 0xFF5B6472);
			for (int m = 1; m < 4; m++) {
				float mx = tickToX(t + step * m / 4.0D);
				RenderUtil.batchRect(mx, this.rulerY + 8, mx + 1, this.rulerY + this.rulerH, 0xFF3A4452);
			}
			RenderUtil.batchRect(tx, this.tracksY, tx + 1, this.barY - 1, 0x22FFFFFF);
		}
		RenderUtil.endBatch();
		for (double t = first; t <= this.viewStart + this.viewLen + step; t += step) {
			String label = step < 20 ? clockFine(t) : clock(t);
			if (t >= 0 && t <= len && tickToX(t) + 2 + this.fontRendererObj.getStringWidth(label) < this.laneX + this.laneW) {
				this.fontRendererObj.drawString(label, (int) tickToX(t) + 2, (int) this.rulerY + 1, Theme.textFaded);
			}
		}
		// outside In..Out is darker
		if (p.in >= 0) {
			RenderUtil.rect(this.laneX, this.rulerY, tickToX(p.in), this.barY - 1, 0x66000000);
			float ix = tickToX(p.in);
			RenderUtil.rect(ix - 1, this.rulerY, ix + 1, this.barY - 1, 0xFF4ADE80);
		}
		if (p.out >= 0) {
			float ox = tickToX(p.out);
			RenderUtil.rect(ox, this.rulerY, this.laneX + this.laneW, this.barY - 1, 0x66000000);
			RenderUtil.rect(ox - 1, this.rulerY, ox + 1, this.barY - 1, 0xFFF87171);
		}
		// past the end of the replay
		float endX = tickToX(len - 1);
		if (endX < this.laneX + this.laneW) {
			RenderUtil.rect(endX, this.tracksY, this.laneX + this.laneW, this.barY - 1, 0x88000000);
		}
		// keyframes
		for (int i = 0; i < EditProject.KINDS; i++) {
			float cy = this.tracksY + i * this.rowH + this.rowH / 2;
			List<Key> keys = p.keys(i);
			int col = p.on[i] ? EditProject.COLORS[i] : 0xFF4B5563;
			for (int n = 0; n + 1 < keys.size(); n++) { // the span between keyframes
				float a = tickToX(keys.get(n).tick), b = tickToX(keys.get(n + 1).tick);
				RenderUtil.rect(a, cy - 1, b, cy + 1, Theme.withAlpha(col, 0.45F));
			}
			for (Key k : keys) {
				float kx = tickToX(k.tick);
				if (kx < this.laneX - 6 || kx > this.laneX + this.laneW + 6) {
					continue;
				}
				boolean sel = k == ReplayEditor.selected;
				float r = Math.min(this.rowH / 2 - 1, 4.5F) + (sel ? 1 : 0);
				diamond(kx, cy, r + 1, sel ? 0xFFFFFFFF : 0xFF0B1220);
				diamond(kx, cy, r, sel ? col : col);
				if (i == EditProject.CUTS) { // which camera it cuts to
					String nm = ReplayViewer.CAM_NAMES[Math.max(0, Math.min(ReplayViewer.CAM_COUNT - 1, (int) Math.round(k.v[0])))];
					this.fontRendererObj.drawString(nm, (int) kx + 6, (int) cy - 4, col);
				} else if (k.ease == EditProject.HOLD) {
					RenderUtil.rect(kx - 1, cy - 1, kx + 1, cy + 1, 0xFF0B1220);
				}
			}
		}
		// the playhead
		float px = tickToX(ReplayViewer.time());
		RenderUtil.rect(px - 0.5F, this.rulerY, px + 1, this.barY - 1, 0xFFFFFFFF);
		RenderUtil.popClip();
		if (px >= this.laneX - 1 && px <= this.laneX + this.laneW + 1) {
			RenderUtil.roundedRect(px - 4, this.rulerY - 1, 9, 5, 2, 0xFFFFFFFF);
		}
		// the scrollbar
		RenderUtil.roundedRect(this.laneX, this.barY, this.laneW, 5, 2.5F, 0xFF1A212B);
		float thumbW = (float) Math.max(12, this.viewLen / len * this.laneW);
		float thumbX = (float) (this.laneX + (this.laneW - thumbW) * (this.viewStart / Math.max(1, len - this.viewLen)));
		if (this.viewLen >= len - 0.5) {
			thumbX = this.laneX;
		}
		RenderUtil.roundedRect(thumbX, this.barY, thumbW, 5, 2.5F, this.drag == SCROLLBAR ? Theme.accentLight : 0xFF3A4452);
		String zoomText = this.viewLen >= len - 0.5 ? "All" : Math.round(len / this.viewLen * 10) / 10.0 + "x";
		this.fontRendererObj.drawString("Zoom " + zoomText, 4, (int) this.barY - 2, Theme.textFaded);
	}

	private static void diamond(float cx, float cy, float r, int color) {
		RenderUtil.beginBatch(false);
		// (corners in the same turning order as the game's own quads, or the shape isn't drawn)
		RenderUtil.batchPoly(cx, cy - r, color, cx - r, cy, color, cx, cy + r, color, cx + r, cy, color);
		RenderUtil.endBatch();
	}

	private void drawControls(int mouseX, int mouseY) {
		float y = this.tlY + 3, h = 13, x = 4;
		x = iconButton(x, y, h, START, mouseX, mouseY, () -> seek(0), "Go to the start (Home)");
		x = iconButton(x, y, h, BACK, mouseX, mouseY, () -> seek(ReplayViewer.time() - 100), "Back 5 seconds");
		x = iconButton(x, y, h + 6, ReplayViewer.playing() ? PAUSE : PLAY, mouseX, mouseY, this::togglePlay,
				ReplayViewer.playing() ? "Pause (Space)" : "Play (Space)");
		x = iconButton(x, y, h, AHEAD, mouseX, mouseY, () -> seek(ReplayViewer.time() + 100), "Ahead 5 seconds");
		x = iconButton(x, y, h, END, mouseX, mouseY, () -> seek(length() - 1), "Go to the end (End)");
		String t = clockFine(ReplayViewer.time()) + " / " + clockFine(length() - 1);
		this.fontRendererObj.drawString(t, (int) x + 4, (int) y + 3, Theme.text);
		x += this.fontRendererObj.getStringWidth(t) + 10;
		float s = ReplayViewer.speed();
		boolean speedKeys = project().has(EditProject.SPEED);
		String sl = (s == 0.25F ? "1/4" : s == 0.5F ? "1/2" : Math.round(s * 100) / 100.0F + "") + "x";
		float sw = this.fontRendererObj.getStringWidth(sl) + 10;
		smallButton(x, y, sw, h, sl, mouseX, mouseY, !speedKeys, () -> {
			int i = 0;
			while (i < SPEEDS.length && SPEEDS[i] != ReplayViewer.speed()) {
				i++;
			}
			ReplayViewer.setSpeed(SPEEDS[(i + 1) % SPEEDS.length]);
		}, speedKeys ? "Speed keyframes are in charge" : "Playback speed");
		// on the right: add keyframe, In, Out, Export, zoom
		float rx = this.width - 4;
		rx = rightButton(rx, y, h, "Export", mouseX, mouseY, () -> this.popup = 1, "Make a video");
		rx = rightButton(rx, y, h, "-", mouseX, mouseY, () -> zoom(1.0D / 0.7D, ReplayViewer.time()), "Zoom out (-)");
		rx = rightButton(rx, y, h, "+", mouseX, mouseY, () -> zoom(0.7D, ReplayViewer.time()), "Zoom in (=)");
		rx = rightButton(rx, y, h, "Out", mouseX, mouseY, this::setOut, "Set the end of the export here (O)");
		rx = rightButton(rx, y, h, "In", mouseX, mouseY, this::setIn, "Set the start of the export here (I)");
		if (rx - x > 110) {
			rightButton(rx, y, h, "+ Camera Keyframe", mouseX, mouseY, this::addCameraKey, "Add a camera keyframe where the camera is (K)");
		} else if (rx - x > 30) {
			rightButton(rx, y, h, "+ K", mouseX, mouseY, this::addCameraKey, "Add a camera keyframe (K)");
		}
	}

	private float iconButton(float x, float y, float w, Icon icon, int mouseX, int mouseY, Runnable act, String tip) {
		boolean hov = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 13;
		RenderUtil.roundedRect(x, y, w, 13, 4, hov ? Theme.accent : Theme.panelHover);
		icon.drawCentered(x + w / 2, y + 6.5F, 1.0F, hov ? 0xFF0B1220 : Theme.text);
		this.zones.add(new Zone(x, y, x + w, y + 13, act, null, tip));
		return x + w + 2;
	}

	private float rightButton(float right, float y, float h, String label, int mouseX, int mouseY, Runnable act, String tip) {
		float w = this.fontRendererObj.getStringWidth(label) + 10;
		float x = right - w;
		boolean accent = "Export".equals(label) || label.startsWith("+ ");
		boolean hov = mouseX >= x && mouseX < right && mouseY >= y && mouseY < y + h;
		RenderUtil.roundedRect(x, y, w, h, 4, accent ? (hov ? Theme.accentLight : Theme.accent) : hov ? Theme.border : Theme.panelHover);
		TextUtil.drawCentered(this.fontRendererObj, label, x + w / 2, y + 3, accent ? 0xFF0B1220 : Theme.text);
		this.zones.add(new Zone(x, y, right, y + h, act, null, tip));
		return x - 3;
	}

	// ---------------- small menus and windows ----------------

	private void drawKeyMenu(int mouseX, int mouseY) {
		Key k = this.ctxKey;
		int kind = project().kindOf(k);
		if (kind < 0) {
			this.ctxKey = null;
			return;
		}
		String[] labels = { "Smooth", "Linear", "Hold", "Go There", "Delete" };
		float w = 70, rh = 12, h = labels.length * rh + 4;
		float x = Math.min(this.ctxX, this.width - w - 2), y = Math.max(this.menuH, Math.min(this.ctxY - h, this.height - h - 2));
		RenderUtil.shadow(x, y, w, h, 4, 6, 0x66000000);
		RenderUtil.roundedRect(x, y, w, h, 4, 0xFF161B22);
		RenderUtil.roundedOutline(x, y, w, h, 4, 1, Theme.border);
		for (int i = 0; i < labels.length; i++) {
			float iy = y + 2 + i * rh;
			boolean hov = mouseX >= x && mouseX < x + w && mouseY >= iy && mouseY < iy + rh;
			boolean on = i < 3 && k.ease == i;
			if (hov) {
				RenderUtil.roundedRect(x + 2, iy, w - 4, rh, 3, Theme.accent);
			}
			this.fontRendererObj.drawString((on ? "> " : "") + labels[i], (int) x + 7, (int) iy + 2,
					hov ? 0xFF0B1220 : i == 4 ? Theme.danger : Theme.text);
			final int item = i;
			this.zones.add(new Zone(x, iy, x + w, iy + rh, () -> {
				if (item < 3) {
					ReplayEditor.remember();
					k.ease = item;
				} else if (item == 3) {
					seek(k.tick);
				} else {
					ReplayEditor.selected = k;
					deleteSelected();
				}
				this.ctxKey = null;
			}, null, "ctx"));
		}
	}

	private float windowBox(float w, float h, String title) {
		RenderUtil.rect(0, 0, this.width, this.height, 0x88000000);
		float x = this.width / 2.0F - w / 2, y = this.height / 2.0F - h / 2;
		RenderUtil.shadow(x, y, w, h, 8, 10, 0x88000000);
		RenderUtil.roundedRect(x, y, w, h, 8, 0xFF161B22);
		RenderUtil.roundedOutline(x, y, w, h, 8, 1, Theme.border);
		TextUtil.drawCentered(this.fontRendererObj, title, this.width / 2.0F, y + 7, Theme.accentLight);
		// the window catches clicks so they don't reach what's behind it
		this.zones.add(new Zone(0, 0, this.width, this.height, null, null, null));
		return y;
	}

	private void drawExport(int mouseX, int mouseY) {
		float w = Math.min(270, this.width - 16);
		String note = "Size: " + this.mc.displayWidth + " x " + this.mc.displayHeight + " (your game window; fullscreen makes it bigger)."
				+ " The editor hides while it records and the camera follows your keyframes. Esc stops it early.";
		int noteLines = this.fontRendererObj.listFormattedStringToWidth(note, (int) w - 16).size();
		boolean song = !project().musicId.isEmpty();
		float h = 22 + 17 * 3 + 17 + (song ? 42 : 0) + 4 + noteLines * 10 + 28;
		float y = windowBox(w, h, "Export Video"), x = this.width / 2.0F - w / 2;
		int[] range = this.exPart == 1 ? new int[] { 0, length() - 1 } : ReplayEditor.defaultRange();
		float lw = 16 + Math.max(this.fontRendererObj.getStringWidth("Frame rate"),
				Math.max(this.fontRendererObj.getStringWidth("Quality"), this.fontRendererObj.getStringWidth("Music")));
		float ry = y + 22;
		this.fontRendererObj.drawString("Part", (int) (x + 10), (int) ry + 3, Theme.textFaded);
		String part = this.exPart == 1 ? "Whole Replay" : project().in >= 0 || project().out >= 0 ? "In to Out"
				: project().keyRange() != null && project().keyRange()[1] > project().keyRange()[0] ? "Keyframes" : "Whole Replay";
		smallButton(x + lw, ry, w - lw - 10, 12, part + "  (" + clock(range[0]) + " to " + clock(range[1]) + ")", mouseX, mouseY, true,
				() -> this.exPart = 1 - this.exPart, "Click to change");
		ry += 17;
		this.fontRendererObj.drawString("Frame rate", (int) (x + 10), (int) ry + 3, Theme.textFaded);
		float bw = (w - lw - 14) / 2;
		choice(x + lw, ry, bw, "30 FPS", this.exFps == 30, () -> this.exFps = 30, mouseX, mouseY);
		choice(x + lw + bw + 4, ry, bw, "60 FPS", this.exFps == 60, () -> this.exFps = 60, mouseX, mouseY);
		ry += 17;
		this.fontRendererObj.drawString("Quality", (int) (x + 10), (int) ry + 3, Theme.textFaded);
		float qw = (w - lw - 18) / 3;
		String[] q = { "Low", "Medium", "High" };
		for (int i = 0; i < 3; i++) {
			final int qi = i;
			choice(x + lw + i * (qw + 4), ry, qw, q[i], this.exQuality == i, () -> this.exQuality = qi, mouseX, mouseY);
		}
		ry += 17;
		// music under the video: tap to go through your Music Player's songs
		this.fontRendererObj.drawString("Music", (int) (x + 10), (int) ry + 3, Theme.textFaded);
		smallButton(x + lw, ry, w - lw - 10, 12, song ? "Song: " + net.aeroclient.module.utility.MusicPlayerModule.title(project().musicName)
				: "None (tap to pick a song)", mouseX, mouseY, true, this::nextVideoSong, "Songs come from the Music Player (add them there)");
		ry += 17;
		if (song) {
			ry = slider(x + 10, ry, w - 20, "Music volume " + Math.round(project().musicVolume * 100) + "%", project().musicVolume, 0, 1,
					ReplayEditor::remember, v -> project().musicVolume = Math.round(v * 20) / 20.0, mouseX, mouseY);
			ry = slider(x + 10, ry, w - 20, "Start the song at " + (int) project().musicStart / 60 + ":" + ((int) project().musicStart % 60 < 10 ? "0" : "")
					+ (int) project().musicStart % 60, project().musicStart, 0, 300, ReplayEditor::remember,
					v -> project().musicStart = Math.round(v), mouseX, mouseY);
		}
		ry += 2;
		wrapped(note, this.width / 2.0F, ry, w - 16, Theme.textFaded);
		float by = y + h - 22, bw2 = (w - 26) / 2;
		smallButton(x + 10, by, bw2, 15, "Cancel", mouseX, mouseY, true, () -> this.popup = 0, null);
		boolean hov = mouseX >= x + 16 + bw2 && mouseX < x + 16 + bw2 * 2 && mouseY >= by && mouseY < by + 15;
		RenderUtil.roundedRect(x + 16 + bw2, by, bw2, 15, 5, hov ? Theme.accentLight : Theme.accent);
		TextUtil.drawCentered(this.fontRendererObj, "Start Export", x + 16 + bw2 * 1.5F, by + 4, 0xFF0B1220);
		this.zones.add(new Zone(x + 16 + bw2, by, x + 16 + bw2 * 2, by + 15, this::exportVideo, null, "Enter"));
	}

	/** Export window: the next song from the Music Player under the video (after the last one: none). */
	private void nextVideoSong() {
		java.util.List<String> songs = net.aeroclient.module.utility.MusicPlayerModule.get().songs();
		if (songs.isEmpty()) {
			say("No songs yet: add some in the Music Player (Mods, Music Player)");
			return;
		}
		ReplayEditor.remember();
		int i = songs.indexOf(project().musicId);
		if (i + 1 >= songs.size()) {
			project().musicId = "";
			project().musicName = "";
		} else {
			project().musicId = songs.get(i + 1);
			project().musicName = songs.get(i + 1);
		}
	}

	private void choice(float x, float y, float w, String label, boolean on, Runnable act, int mouseX, int mouseY) {
		boolean hov = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 12;
		RenderUtil.roundedRect(x, y, w, 12, 4, on ? Theme.accent : hov ? Theme.border : Theme.panelHover);
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, label, x + w / 2, y + 2, (int) w - 2, on ? 0xFF0B1220 : Theme.text);
		this.zones.add(new Zone(x, y, x + w, y + 12, act, null, null));
	}

	private void drawHelp(int mouseX, int mouseY) {
		String[][] rows = { { "Space", "Play or pause" }, { "K", "Add a camera keyframe" }, { "Right-click a track", "Add a keyframe there" },
				{ "Double-click a keyframe", "Go to it" }, { "Drag a keyframe", "Move it" }, { "Del", "Delete the picked keyframe" },
				{ "I / O", "Set In / Out (Ctrl: clear)" }, { "= / -, scroll", "Zoom the timeline" }, { "Left / Right", "A tick (Shift: a second)" },
				{ "C", "Next camera (all 9: Camera tab)" }, { "W A S D, E, Q", "Fly (free camera)" }, { "Ctrl+Z / Ctrl+Y", "Undo / redo" }, { "H", "Hide the editor" } };
		float w = Math.min(280, this.width - 16), h = 26 + rows.length * 10 + 26;
		float y = windowBox(w, h, "Keys and Tips"), x = this.width / 2.0F - w / 2;
		for (int i = 0; i < rows.length; i++) {
			float ry = y + 22 + i * 10;
			this.fontRendererObj.drawString(rows[i][0], (int) x + 10, (int) ry, Theme.accentLight);
			TextUtil.drawTrimmed(this.fontRendererObj, rows[i][1], x + w * 0.48F, ry, (int) (w * 0.5F) - 6, Theme.text);
		}
		smallButton(this.width / 2.0F - 30, y + h - 20, 60, 14, "Got It", mouseX, mouseY, true, () -> this.popup = 0, null);
	}

	private void drawTip(String tip, int mouseX, int mouseY) {
		int tw = this.fontRendererObj.getStringWidth(tip);
		float x = Math.min(mouseX + 8, this.width - tw - 10), y = mouseY + 12;
		if (y + 14 > this.height) {
			y = mouseY - 16;
		}
		RenderUtil.roundedRect(x, y, tw + 8, 13, 4, 0xEE0B1220);
		RenderUtil.roundedOutline(x, y, tw + 8, 13, 4, 1, Theme.border);
		this.fontRendererObj.drawString(tip, (int) x + 4, (int) y + 3, Theme.text);
	}

	/** Draws text wrapped to a width (centered), and returns the y below it. */
	private float wrapped(String text, float centerX, float y, float w, int color) {
		for (String line : this.fontRendererObj.listFormattedStringToWidth(text, (int) w)) {
			TextUtil.drawCentered(this.fontRendererObj, line, centerX, y, color);
			y += 10;
		}
		this.contentBottom = Math.max(this.contentBottom, y);
		return y;
	}

	private static String clock(double ticks) {
		int s = (int) Math.max(0, ticks / 20);
		return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
	}

	private static String clockFine(double ticks) {
		int cs = (int) Math.round(Math.max(0, ticks) * 5); // hundredths of a second
		int s = cs / 100;
		int frac = cs % 100;
		return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60 + "." + (frac < 10 ? "0" : "") + frac;
	}

	/** Minecraft time (0 = 6:00 in the morning) as a clock. */
	private static String clock24(int mcTime) {
		int mins = (int) ((mcTime / 1000.0D + 6) * 60) % (24 * 60);
		return "Time " + mins / 60 + ":" + (mins % 60 < 10 ? "0" : "") + mins % 60;
	}
}
