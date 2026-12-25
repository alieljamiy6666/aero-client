package net.aeroclient.module.performance;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONObject;

import net.aeroclient.AeroClient;
import net.aeroclient.event.TickEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.ButtonSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.toast.Toasts;
import net.lax1dude.eaglercraft.EagRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;

/**
 * Picks settings that fit this computer. The first time you play in a world it watches your FPS for 15 seconds; if the
 * game is slower than "Smooth Enough", it turns down what costs the most (smooth lighting, clouds, render distance,
 * fancy graphics), a little or a lot depending on how slow it was. "Check Now" does it again any time, and can also
 * turn render distance up on a fast computer. Every change can be undone with "Undo".
 */
public class AutoTuneModule extends Module {

	private static final String STORAGE_KEY = "aeroAutoTune";
	private static final int WAIT_TICKS = 200, SAMPLES = 15;

	private final NumberSetting target = add(new NumberSetting("Smooth Enough",
			"The FPS that counts as smooth. Slower than this and Auto-tune turns settings down.", 40, 30, 60, 5));
	private final ButtonSetting checkNow = add(new ButtonSetting("Check Now",
			"Watch your FPS for 15 seconds and fit the settings to this computer (in a world).", this::checkNow));
	private final ButtonSetting undo = add(new ButtonSetting("Undo",
			"Put back the settings from before Auto-tune's last change.", this::undo));

	private enum State { IDLE, WAITING, MEASURING }

	private State state = State.IDLE;
	private boolean manual;
	private int waitTicks, tickInSecond;
	private final List<Integer> samples = new ArrayList<>();
	private JSONObject before;

	public AutoTuneModule() {
		super("Auto-tune", "Fits your settings to this computer by watching your FPS. Can be undone.", Category.PERFORMANCE, 0);
		enabledByDefault();
		listen(TickEvent.class, e -> tick());
	}

	// ---- saved: done once, and the settings to undo to ----

	private static JSONObject stored() {
		try {
			byte[] b = EagRuntime.getStorage(STORAGE_KEY);
			if (b != null) {
				return new JSONObject(new String(b, StandardCharsets.UTF_8));
			}
		} catch (Throwable t) {
		}
		return new JSONObject();
	}

	private static void store(JSONObject o) {
		try {
			EagRuntime.setStorage(STORAGE_KEY, o.toString().getBytes(StandardCharsets.UTF_8));
		} catch (Throwable t) {
		}
	}

	// ---- watching ----

	private void checkNow() {
		if (this.mc.world == null) {
			Toasts.info("Auto-tune", "Join a world first, then press Check Now.");
			return;
		}
		start(true);
	}

	private void start(boolean manual) {
		this.manual = manual;
		this.state = State.WAITING;
		this.waitTicks = manual ? 40 : WAIT_TICKS;
		this.samples.clear();
		this.tickInSecond = 0;
		if (manual) {
			Toasts.info("Auto-tune is checking", "Keep playing for about 15 seconds.");
		}
	}

	private void tick() {
		Minecraft mc = this.mc;
		if (mc.world == null || mc.player == null) {
			if (this.state != State.IDLE && !this.manual) {
				this.state = State.IDLE; // left before it finished: try again next time
			}
			return;
		}
		if (this.state == State.IDLE) {
			if (!this.manual && !stored().optBoolean("done", false)) {
				start(false);
			}
			return;
		}
		if (mc.currentScreen != null || mc.isGamePaused()) {
			return; // only playing counts (menus are slowed down on purpose)
		}
		if (this.state == State.WAITING) {
			if (--this.waitTicks <= 0) {
				this.state = State.MEASURING;
				if (!this.manual) {
					Toasts.info("Auto-tune is checking", "Fitting settings to this computer. Keep playing for 15 seconds.");
				}
			}
			return;
		}
		if (++this.tickInSecond >= 20) {
			this.tickInSecond = 0;
			this.samples.add(Minecraft.getDebugFPS());
			if (this.samples.size() >= SAMPLES) {
				this.state = State.IDLE;
				finish();
			}
		}
	}

	/** The most FPS the game is allowed to draw right now (your Max Framerate, vsync, other limits), or 0 for no cap. */
	private int cap() {
		GameSettings gs = this.mc.gameSettings;
		int cap = gs.limitFramerate < 260 ? gs.limitFramerate : 0;
		if (gs.enableVsync) {
			cap = cap == 0 ? 60 : Math.min(cap, 60);
		}
		int other = DynamicFpsModule.limit();
		if (other > 0) {
			cap = cap == 0 ? other : Math.min(cap, other);
		}
		return cap;
	}

	private void finish() {
		int sum = 0;
		for (int s : this.samples) {
			sum += s;
		}
		int avg = sum / this.samples.size();
		int goal = this.target.getInt();
		int cap = cap();
		JSONObject saved = stored();
		saved.put("done", true);
		store(saved);
		AeroClient.LOGGER.info("Auto-tune: average " + avg + " FPS (smooth enough: " + goal + ", cap: " + cap + ")");
		if (cap > 0 && cap < goal * 2 && avg >= cap * 0.9F) {
			if (this.manual) {
				Toasts.success("Your settings fit", avg + " FPS, as many as your frame limit allows.");
			}
			return;
		}
		float ratio = avg / (float) goal;
		List<String> changes;
		if (ratio < 0.85F) {
			int steps = ratio >= 0.65F ? 2 : ratio >= 0.45F ? 4 : 5;
			changes = turnDown(steps);
		} else if (this.manual && ratio >= 2.0F && cap == 0) {
			changes = turnUp();
		} else {
			changes = new ArrayList<>();
		}
		if (changes.isEmpty()) {
			if (ratio < 0.85F) {
				Toasts.info("Auto-tune", avg + " FPS. Settings are already low: try Aero Settings, Low-end Preset.");
			} else if (this.manual || ratio >= 0.85F) {
				Toasts.success("Your settings fit", avg + " FPS: smooth on this computer.");
			}
			return;
		}
		Toasts.success(ratio < 0.85F ? "Auto-tune made it smoother" : "Auto-tune: your computer is fast",
				String.join(", ", changes) + ". Undo: Performance, Auto-tune.");
		if (ratio < 0.45F) {
			Toasts.info("Still slow?", "Aero Settings has a Low-end Preset with even more speed-ups.");
		}
	}

	// ---- changing settings ----

	private JSONObject snapshot() {
		GameSettings gs = this.mc.gameSettings;
		JSONObject o = new JSONObject();
		o.put("renderDistance", gs.renderDistanceChunks);
		o.put("fancy", gs.fancyGraphics);
		o.put("ao", gs.ambientOcclusion);
		o.put("clouds", gs.clouds);
		return o;
	}

	private List<String> turnDown(int steps) {
		GameSettings gs = this.mc.gameSettings;
		JSONObject was = snapshot();
		List<String> changes = new ArrayList<>();
		int oldDistance = gs.renderDistanceChunks;
		for (int step = 1; step <= steps; step++) {
			switch (step) {
			case 1:
				if (gs.ambientOcclusion != 0) {
					gs.ambientOcclusion = 0;
					changes.add("Smooth Lighting off");
				}
				break;
			case 2:
				if (gs.clouds != 0) {
					gs.clouds = 0;
					changes.add("Clouds off");
				}
				if (gs.renderDistanceChunks > 8) {
					gs.renderDistanceChunks = 8;
				}
				break;
			case 3:
				if (gs.renderDistanceChunks > 6) {
					gs.renderDistanceChunks = 6;
				}
				break;
			case 4:
				if (gs.fancyGraphics) {
					gs.fancyGraphics = false;
					changes.add("Graphics: Fast");
				}
				break;
			default:
				if (gs.renderDistanceChunks > 4) {
					gs.renderDistanceChunks = 4;
				}
				break;
			}
		}
		if (gs.renderDistanceChunks != oldDistance) {
			changes.add(0, "Render distance " + oldDistance + " to " + gs.renderDistanceChunks);
		}
		if (!changes.isEmpty()) {
			apply(was);
		}
		return changes;
	}

	private List<String> turnUp() {
		GameSettings gs = this.mc.gameSettings;
		List<String> changes = new ArrayList<>();
		if (gs.renderDistanceChunks < 8) {
			JSONObject was = snapshot();
			int old = gs.renderDistanceChunks;
			gs.renderDistanceChunks = Math.min(8, old + 2);
			changes.add("Render distance " + old + " to " + gs.renderDistanceChunks);
			apply(was);
		}
		return changes;
	}

	private void apply(JSONObject was) {
		JSONObject saved = stored();
		saved.put("undo", was);
		store(saved);
		this.mc.gameSettings.saveOptions();
		if (this.mc.renderGlobal != null && this.mc.world != null) {
			this.mc.renderGlobal.loadRenderers();
		}
	}

	private void undo() {
		JSONObject saved = stored();
		JSONObject was = saved.optJSONObject("undo");
		if (was == null) {
			Toasts.info("Nothing to undo", "Auto-tune hasn't changed any settings.");
			return;
		}
		GameSettings gs = this.mc.gameSettings;
		gs.renderDistanceChunks = was.optInt("renderDistance", gs.renderDistanceChunks);
		gs.fancyGraphics = was.optBoolean("fancy", gs.fancyGraphics);
		gs.ambientOcclusion = was.optInt("ao", gs.ambientOcclusion);
		gs.clouds = was.optInt("clouds", gs.clouds);
		saved.remove("undo");
		store(saved);
		gs.saveOptions();
		if (this.mc.renderGlobal != null && this.mc.world != null) {
			this.mc.renderGlobal.loadRenderers();
		}
		Toasts.success("Settings put back", "Auto-tune's last change was undone.");
	}
}
