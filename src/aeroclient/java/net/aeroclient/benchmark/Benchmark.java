package net.aeroclient.benchmark;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

import net.aeroclient.AeroClient;
import net.aeroclient.event.Render2DEvent;
import net.aeroclient.event.Render3DEvent;
import net.aeroclient.gui.AeroBenchmarkScreen;
import net.aeroclient.module.performance.RenderScaleModule;
import net.aeroclient.theme.Theme;
import net.aeroclient.toast.Toasts;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.EagRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;

/**
 * The FPS Benchmark. While it runs (20 seconds), your camera turns slowly once
 * all the way around, so every direction is drawn, and the time of every frame
 * is measured. The first 2 seconds are a warm-up and don't count. The result:
 * <ul>
 * <li><b>Average FPS</b>: frames per second over the whole test.</li>
 * <li><b>1% low</b>: how fast the slowest 1% of frames were. If it's much lower
 * than the average, the game stutters now and then.</li>
 * </ul>
 * The last 8 results are kept in the browser with the settings they were run
 * with, so you can change a setting, run it again and compare.
 */
public final class Benchmark {

	public static final long DURATION_MS = 20000L, WARMUP_MS = 2000L;
	private static final String STORAGE_KEY = "aeroBenchmarks";
	private static final int KEEP = 8;

	/** One finished benchmark. */
	public static final class Result {
		public final long time;
		public final float average, low;
		public final String setup;

		Result(long time, float average, float low, String setup) {
			this.time = time;
			this.average = average;
			this.low = low;
			this.setup = setup;
		}
	}

	private static boolean installed, running;
	private static long startedAt, lastFrame;
	private static float startYaw;
	private static float[] frameMs = new float[4096];
	private static int frames;
	private static List<Result> results;

	private Benchmark() {
	}

	public static boolean isRunning() {
		return running;
	}

	/** True when there's a world to run the benchmark in. */
	public static boolean canStart() {
		Minecraft mc = Minecraft.getMinecraft();
		return mc.world != null && mc.player != null;
	}

	/** Closes any menu and starts the test. */
	public static void start() {
		Minecraft mc = Minecraft.getMinecraft();
		if (running || !canStart()) {
			return;
		}
		install();
		mc.displayGuiScreen(null);
		running = true;
		startedAt = System.currentTimeMillis();
		lastFrame = 0L;
		frames = 0;
		startYaw = mc.player.rotationYaw;
		AeroClient.LOGGER.info("FPS Benchmark started");
	}

	/** Stops without a result (Esc, a menu opened or the world closed). */
	public static void cancel(String why) {
		if (running) {
			running = false;
			Toasts.info("Benchmark stopped", why);
		}
	}

	/** The saved results, newest first. */
	public static List<Result> results() {
		if (results == null) {
			results = load();
		}
		return results;
	}

	private static void install() {
		if (installed) {
			return;
		}
		installed = true;
		AeroClient.EVENTS.subscribe(Render3DEvent.class, e -> onFrame());
		AeroClient.EVENTS.subscribe(Render2DEvent.class, e -> drawOverlay(e.getWidth()));
	}

	/** Every frame: measure it and turn the camera. */
	private static void onFrame() {
		if (!running) {
			return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.world == null || mc.player == null) {
			cancel("The world closed.");
			return;
		}
		if (mc.currentScreen != null) {
			cancel("A menu was opened. Run it again from the Aero menu.");
			return;
		}
		long now = System.currentTimeMillis();
		long elapsed = now - startedAt;
		long nano = System.nanoTime();
		if (elapsed >= WARMUP_MS && lastFrame != 0L) {
			if (frames == frameMs.length) {
				frameMs = Arrays.copyOf(frameMs, frames * 2);
			}
			frameMs[frames++] = (nano - lastFrame) / 1.0E6F;
		}
		lastFrame = nano;

		float yaw = startYaw + 360.0F * Math.min(1.0F, elapsed / (float) DURATION_MS);
		mc.player.rotationYaw = mc.player.prevRotationYaw = yaw;
		mc.player.rotationPitch = mc.player.prevRotationPitch = 5.0F;

		if (elapsed >= DURATION_MS) {
			finish(mc);
		}
	}

	private static void finish(Minecraft mc) {
		running = false;
		mc.player.rotationYaw = mc.player.prevRotationYaw = startYaw;
		if (frames < 10) {
			Toasts.warning("Benchmark", "Too few frames were drawn to measure. Try again.");
			return;
		}
		float total = 0.0F;
		for (int i = 0; i < frames; i++) {
			total += frameMs[i];
		}
		float average = frames * 1000.0F / total;
		float[] sorted = Arrays.copyOf(frameMs, frames);
		Arrays.sort(sorted);
		// the slowest 1% of frames: the frame time that only 1% of frames were slower than
		float slow = sorted[Math.max(0, Math.min(frames - 1, (int) Math.floor(frames * 0.99F)))];
		float low = slow > 0.0F ? 1000.0F / slow : average;
		Result result = new Result(System.currentTimeMillis(), average, Math.min(low, average), describeSetup(mc));
		results().add(0, result);
		while (results.size() > KEEP) {
			results.remove(results.size() - 1);
		}
		save();
		AeroClient.LOGGER.info("FPS Benchmark: average " + Math.round(average) + " FPS, 1% low " + Math.round(low)
				+ " FPS (" + result.setup + ")");
		mc.displayGuiScreen(new AeroBenchmarkScreen(null, true));
	}

	/** A short line about the settings that change the frame rate the most. */
	public static String describeSetup(Minecraft mc) {
		StringBuilder sb = new StringBuilder();
		sb.append(mc.gameSettings.renderDistanceChunks).append(" chunks, ");
		sb.append(mc.gameSettings.fancyGraphics ? "Fancy" : "Fast");
		int scale = RenderScaleModule.currentPercent();
		if (scale < 100) {
			sb.append(", ").append(scale).append("% scale");
		}
		sb.append(", ").append(mc.displayWidth).append('x').append(mc.displayHeight);
		return sb.toString();
	}

	/** The card at the top of the screen while it runs. */
	private static void drawOverlay(int screenW) {
		if (!running) {
			return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		FontRenderer font = mc.fontRendererObj;
		long elapsed = System.currentTimeMillis() - startedAt;
		float progress = Math.min(1.0F, elapsed / (float) DURATION_MS);
		int left = (int) Math.ceil((DURATION_MS - elapsed) / 1000.0D);
		float w = 170, h = 40, x = screenW / 2.0F - w / 2.0F, y = 6;
		RenderUtil.roundedRect(x, y, w, h, 8.0F, Theme.withAlpha(Theme.panel, 0.9F));
		TextUtil.drawCentered(font, "FPS Benchmark", screenW / 2.0F, y + 6, Theme.accentLight);
		String sub = elapsed < WARMUP_MS ? "Warming up... don't touch anything" : Math.max(0, left) + " s left";
		TextUtil.drawCentered(font, sub, screenW / 2.0F, y + 17, Theme.textFaded);
		RenderUtil.roundedRect(x + 10, y + 30, w - 20, 4, 2.0F, Theme.withAlpha(0xFFFFFFFF, 0.12F));
		RenderUtil.roundedRect(x + 10, y + 30, Math.max(4.0F, (w - 20) * progress), 4, 2.0F, Theme.accent);
	}

	// ---------------- saving ----------------

	private static List<Result> load() {
		List<Result> list = new ArrayList<>();
		try {
			byte[] data = EagRuntime.getStorage(STORAGE_KEY);
			if (data != null) {
				JSONArray array = new JSONArray(new String(data, StandardCharsets.UTF_8));
				for (int i = 0; i < array.length() && list.size() < KEEP; i++) {
					JSONObject o = array.getJSONObject(i);
					list.add(new Result(o.optLong("time"), (float) o.optDouble("average", 0.0D),
							(float) o.optDouble("low", 0.0D), o.optString("setup", "")));
				}
			}
		} catch (Throwable t) {
			AeroClient.LOGGER.warn("Couldn't read the saved benchmark results; starting a new list");
		}
		return list;
	}

	private static void save() {
		try {
			JSONArray array = new JSONArray();
			for (Result r : results) {
				JSONObject o = new JSONObject();
				o.put("time", r.time);
				o.put("average", Math.round(r.average * 100.0F) / 100.0D);
				o.put("low", Math.round(r.low * 100.0F) / 100.0D);
				o.put("setup", r.setup);
				array.put(o);
			}
			EagRuntime.setStorage(STORAGE_KEY, array.toString().getBytes(StandardCharsets.UTF_8));
		} catch (Throwable t) {
			AeroClient.LOGGER.warn("Couldn't save the benchmark results");
		}
	}

	/** Forgets every saved result. */
	public static void clearResults() {
		results().clear();
		save();
	}
}
