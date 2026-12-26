package net.aeroclient.replay.editor;

import java.util.ArrayDeque;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.aeroclient.replay.Replay;
import net.aeroclient.replay.ReplayViewer;
import net.aeroclient.replay.Replays;
import net.aeroclient.toast.Toasts;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.minecraft.client.Minecraft;
import net.lax1dude.eaglercraft.opengl.GlStateManager;

/**
 * The Replay Editor while a replay is open: its keyframes (and undo), the Visuals settings, the box the game is shown
 * in, and exporting videos. Every frame it applies the keyframes: the camera follows its path, and the FOV, time of
 * day, speed and camera shake follow theirs. Changes to the world (time, weather) are put back when the replay closes.
 */
public final class ReplayEditor {

	private static EditProject project;
	private static Replay replay;

	/** False while the editor is hidden (H): the game fills the screen. */
	public static boolean shown = true;
	/** True while the camera follows its keyframes; moving the camera yourself stops it until you play or seek. */
	static boolean followPath = true;

	// Visuals
	public static boolean names = true, showPath = true, night;
	/** The You camera shows the hand, hotbar, hearts and hunger as they were. */
	public static boolean pov = true;
	/** -1 = as it is, otherwise 0 to 24000 (6:00 in the morning is 0, noon is 6000). */
	public static int timeOfDay = -1;
	/** 0 = as it is, 1 clear, 2 rain, 3 thunderstorm. */
	public static int weather;
	/** 0 = your normal FOV. */
	public static int fov;
	static final Set<Integer> hiddenActors = new HashSet<>();
	/** The keyframe picked on the timeline, or null. */
	public static EditProject.Key selected;

	/** The box the game is drawn in, in screen pixels (x, y from the bottom, width, height), or null for the whole screen. */
	static int[] viewport;

	private static long savedTime;
	private static float savedRain, savedThunder;
	private static boolean changedTime, changedWeather;
	private static final ArrayDeque<EditProject> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
	private static final int UNDO_MAX = 60;

	// exporting
	static boolean exporting;
	private static int exportEnd;
	private static String exportName;
	/** Frames left before a screenshot is taken (the editor hides for them, so only the world is in it). */
	static int shotFrames;

	private ReplayEditor() {
	}

	public static void begin(Replay r) {
		replay = r;
		project = EditProject.fromJson(r.edits);
		undo.clear();
		redo.clear();
		hiddenActors.clear();
		selected = null;
		followPath = true;
		shown = true;
		exporting = false;
		shotFrames = 0;
		changedTime = changedWeather = false;
	}

	/** The replay is closing: keep its edits (saved replays save them) and put the world back. */
	public static void end() {
		if (project == null) {
			return;
		}
		if (exporting) {
			finishExport(true);
		}
		replay.edits = project.empty() && project.in < 0 && project.out < 0 ? null : project.toJson();
		Replays.saveEdits(replay);
		restoreWorld();
		project = null;
		replay = null;
		viewport = null;
	}

	/** The world went away while watching (kicked, say): nothing to put back. */
	public static void forget() {
		project = null;
		replay = null;
		viewport = null;
		exporting = false;
		changedTime = changedWeather = false;
	}

	public static boolean active() {
		return project != null && ReplayViewer.active();
	}

	public static EditProject project() {
		return project;
	}

	public static Replay replay() {
		return replay;
	}

	public static boolean exporting() {
		return exporting;
	}

	// ---------------- undo ----------------

	/** Call before changing the keyframes, so the change can be undone. */
	public static void remember() {
		if (project == null) {
			return;
		}
		undo.push(project.copy());
		while (undo.size() > UNDO_MAX) {
			undo.removeLast();
		}
		redo.clear();
	}

	public static boolean undo() {
		if (undo.isEmpty()) {
			return false;
		}
		redo.push(project.copy());
		project = undo.pop();
		selected = null;
		return true;
	}

	public static boolean redo() {
		if (redo.isEmpty()) {
			return false;
		}
		undo.push(project.copy());
		project = redo.pop();
		selected = null;
		return true;
	}

	public static boolean canUndo() {
		return !undo.isEmpty();
	}

	public static boolean canRedo() {
		return !redo.isEmpty();
	}

	// ---------------- playing ----------------

	public static void seek(double tick) {
		ReplayViewer.seek(tick);
		followPath = true;
	}

	public static void setPlaying(boolean p) {
		ReplayViewer.setPlaying(p);
		if (p) {
			followPath = true;
		}
	}

	/** You moved the camera yourself: it stays where you put it until you play or move the playhead. */
	public static void cameraMovedByHand() {
		followPath = false;
		ReplayViewer.forgetCut();
	}

	/** Every frame, before the replay moves on: applies the keyframes and the Visuals. */
	public static void frame() {
		if (!active()) {
			return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		double t = ReplayViewer.time();
		double[] v = project.eval(EditProject.SPEED, t);
		if (v != null) {
			ReplayViewer.setSpeed((float) Math.max(0.05D, Math.min(10.0D, v[0])));
		}
		// time of day
		v = project.eval(EditProject.TIME, t);
		long tod = v != null ? Math.round(v[0]) : timeOfDay;
		if (tod >= 0) {
			if (!changedTime) {
				savedTime = mc.world.getWorldTime();
				changedTime = true;
			}
			mc.world.setWorldTime(savedTime - Math.floorMod(savedTime, 24000L) + Math.floorMod(tod, 24000L));
		} else if (changedTime) {
			mc.world.setWorldTime(savedTime);
			changedTime = false;
		}
		// weather
		if (weather > 0) {
			if (!changedWeather) {
				savedRain = mc.world.getRainStrength(1.0F);
				savedThunder = mc.world.getThunderStrength(1.0F);
				changedWeather = true;
			}
			mc.world.setRainStrength(weather >= 2 ? 1.0F : 0.0F);
			mc.world.setThunderStrength(weather == 3 ? 1.0F : 0.0F);
		} else if (changedWeather) {
			mc.world.setRainStrength(savedRain);
			mc.world.setThunderStrength(savedThunder);
			changedWeather = false;
		}
		// the camera path, or else the camera cuts
		double[] path = followPath ? project.eval(EditProject.CAMERA, t) : null;
		ReplayViewer.drivePath(path);
		if (path == null && followPath) {
			double[] cut = project.eval(EditProject.CUTS, t);
			if (cut != null) {
				ReplayViewer.applyCut((int) Math.round(cut[0]), (float) cut[1], (float) cut[2], (float) cut[3], (float) cut[4],
						cutTickAt(t));
			}
		}
		if (exporting && (ReplayViewer.time() >= exportEnd || !ReplayViewer.playing())) {
			finishExport(false);
		}
	}

	/** The tick of the Camera Cuts keyframe in charge at time t. */
	private static int cutTickAt(double t) {
		List<EditProject.Key> keys = project.keys(EditProject.CUTS);
		int tick = keys.isEmpty() ? 0 : keys.get(0).tick;
		for (EditProject.Key k : keys) {
			if (k.tick <= t) {
				tick = k.tick;
			}
		}
		return tick;
	}

	private static void restoreWorld() {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.world == null) {
			return;
		}
		if (changedTime) {
			mc.world.setWorldTime(savedTime);
		}
		if (changedWeather) {
			mc.world.setRainStrength(savedRain);
			mc.world.setThunderStrength(savedThunder);
		}
		changedTime = changedWeather = false;
	}

	// ---------------- hooks used while drawing ----------------

	/** The FOV to use, or 0 for the normal one. */
	public static float fov() {
		if (!active()) {
			return 0.0F;
		}
		double[] v = project.eval(EditProject.FOV, ReplayViewer.time());
		if (v != null) {
			return (float) Math.max(10.0D, Math.min(150.0D, v[0]));
		}
		return fov;
	}

	public static boolean hideNames() {
		return active() && !names;
	}

	public static boolean nightVision() {
		return active() && night;
	}

	public static boolean actorHidden(int actor) {
		return hiddenActors.contains(actor);
	}

	/** The box to draw the game in (screen pixels, from the bottom left), or null for the whole screen. */
	public static int[] viewport() {
		return active() && shown && !exporting && shotFrames == 0 ? viewport : null;
	}

	/** Camera roll (from camera keyframes) and camera shake, turned in just before the camera is placed. */
	public static void orient(float partialTicks) {
		if (!active()) {
			return;
		}
		double t = ReplayViewer.time();
		if (ReplayViewer.pathDriving()) {
			double[] cam = project.eval(EditProject.CAMERA, t);
			if (cam != null && Math.abs(cam[5]) > 0.01D) {
				GlStateManager.rotate((float) cam[5], 0.0F, 0.0F, 1.0F);
			}
		}
		double[] shake = project.eval(EditProject.SHAKE, t);
		if (shake != null && shake[0] > 0.001D) {
			// a wobble from a few slow waves, on the real clock (so it looks the same at any replay speed)
			double s = System.currentTimeMillis() / 1000.0D, a = Math.min(1.0D, shake[0]) * 2.2D;
			float yaw = (float) (a * (Math.sin(s * 1.9D) * 0.6D + Math.sin(s * 4.3D + 1.3D) * 0.3D + Math.sin(s * 9.1D + 0.4D) * 0.1D));
			float pitch = (float) (a * (Math.sin(s * 2.3D + 2.1D) * 0.6D + Math.sin(s * 5.2D + 0.7D) * 0.3D + Math.sin(s * 8.3D) * 0.1D));
			GlStateManager.rotate(pitch, 1.0F, 0.0F, 0.0F);
			GlStateManager.rotate(yaw, 0.0F, 1.0F, 0.0F);
		}
	}

	// ---------------- for the editor screen ----------------

	public static void setViewport(int[] box) {
		viewport = box;
	}

	/** 1 while a screenshot is waiting for a frame with only the world on screen. */
	public static int shotFrames() {
		return shotFrames;
	}

	public static void setShotFrames(int n) {
		shotFrames = n;
	}

	/** Player List: hide or show an actor's ghost. */
	public static void hide(int actor, boolean hidden) {
		if (hidden) {
			hiddenActors.add(actor);
		} else {
			hiddenActors.remove(actor);
		}
	}

	public static void showAll() {
		hiddenActors.clear();
	}

	// ---------------- export ----------------

	/** Starts exporting a video of ticks from..to. False if this browser can't record video. */
	public static boolean startExport(int from, int to, int fps, int bitsPerSecond) {
		if (!active() || exporting) {
			return false;
		}
		exportName = videoName();
		// music under the video: a song from the Music Player
		byte[] song = null;
		if (!project.musicId.isEmpty()) {
			song = net.aeroclient.module.utility.MusicPlayerModule.songBytes(project.musicId);
			if (song == null) {
				Toasts.info("Song not found", "\"" + project.musicName + "\" isn't in your Music Player anymore, so the video has no music.");
			}
		}
		boolean started = song != null
				? AeroExtras.videoStartWithMusic(fps, bitsPerSecond, song, net.aeroclient.module.utility.MusicPlayerModule.mime(project.musicId) != null
						? net.aeroclient.module.utility.MusicPlayerModule.mime(project.musicId) : "audio/mpeg", (float) project.musicVolume,
						(float) project.musicStart)
				: AeroExtras.videoStartWith(fps, bitsPerSecond);
		if (!started) {
			return false;
		}
		if (song != null) {
			net.lax1dude.eaglercraft.internal.AeroExtras.musicPause(); // (the Music Player waits, so only the video's song plays)
		}
		exporting = true;
		exportEnd = Math.max(from + 1, to);
		ReplayViewer.seek(from);
		followPath = true;
		ReplayViewer.setPlaying(true);
		return true;
	}

	/** Stops exporting; the video downloads either way (cut short when cancelled). */
	public static void finishExport(boolean cancelled) {
		if (!exporting) {
			return;
		}
		exporting = false;
		ReplayViewer.setPlaying(false);
		AeroExtras.videoStop(exportName);
		Toasts.success(cancelled ? "Export stopped" : "Video exported", cancelled ? "What was recorded so far is in your downloads."
				: "It's in your downloads.");
	}

	private static String videoName() {
		Calendar c = Calendar.getInstance();
		c.setTimeInMillis(System.currentTimeMillis());
		return "aero-replay-" + c.get(Calendar.YEAR) + "-" + (c.get(Calendar.MONTH) + 1) + "-" + c.get(Calendar.DAY_OF_MONTH) + "_"
				+ c.get(Calendar.HOUR_OF_DAY) + "-" + c.get(Calendar.MINUTE) + "-" + c.get(Calendar.SECOND) + ".webm";
	}

	/** The part an export covers by default: In to Out, else the keyframes, else the whole replay. */
	public static int[] defaultRange() {
		int len = replay.length() - 1;
		int from = project.in >= 0 ? project.in : -1, to = project.out >= 0 ? project.out : -1;
		if (from < 0 && to < 0) {
			int[] k = project.keyRange();
			if (k != null && k[1] > k[0]) {
				return k;
			}
		}
		return new int[] { Math.max(0, from), to < 0 ? len : Math.min(len, to) };
	}

	/** For the camera path drawn in the world: points along it, every couple of ticks (x, y, z each). */
	static double[] pathPoints() {
		List<EditProject.Key> keys = project.keys(EditProject.CAMERA);
		if (keys.size() < 2 || !project.has(EditProject.CAMERA)) {
			return null;
		}
		int a = keys.get(0).tick, b = keys.get(keys.size() - 1).tick;
		int step = Math.max(1, (b - a) / 600);
		int n = (b - a) / step + 2;
		double[] out = new double[n * 3];
		int i = 0;
		for (int t = a; t <= b && i < n - 1; t += step) {
			double[] v = project.eval(EditProject.CAMERA, t);
			out[i * 3] = v[0];
			out[i * 3 + 1] = v[1];
			out[i * 3 + 2] = v[2];
			i++;
		}
		double[] last = keys.get(keys.size() - 1).v;
		out[i * 3] = last[0];
		out[i * 3 + 1] = last[1];
		out[i * 3 + 2] = last[2];
		i++;
		return i * 3 == out.length ? out : java.util.Arrays.copyOf(out, i * 3);
	}
}
