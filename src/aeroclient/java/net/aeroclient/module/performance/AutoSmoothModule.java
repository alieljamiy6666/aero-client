package net.aeroclient.module.performance;

import net.aeroclient.event.TickEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.toast.Toasts;
import net.minecraft.client.Minecraft;

/**
 * Keeps the game smooth by itself. When the frame rate stays under the target
 * it turns things down one small step at a time, cheapest first:
 * <ol>
 * <li>sharpness: the world is drawn with fewer pixels (instant, menus and HUD
 * stay sharp),</li>
 * <li>fewer particles,</li>
 * <li>render distance, one chunk at a time and at most every 20 seconds
 * (changing it reloads the world).</li>
 * </ol>
 * When there's room again it puts them back in the opposite order, up to your
 * own settings. Your own render distance is remembered and comes back when
 * Auto Smooth is turned off. Replays, the Replay Editor, video export and the
 * benchmark always get full sharpness. On by default on phones, tablets and
 * Chromebooks.
 */
public class AutoSmoothModule extends Module {

	private static AutoSmoothModule instance;

	private static final float STEP = 0.1F;
	private static final long DISTANCE_GAP_MS = 20000L;

	private final NumberSetting target = add(new NumberSetting("Target FPS",
			"Keep the frame rate around this. Under it, quality goes down a step; well over it, back up.",
			defaultTarget(), 20, 60, 5));
	private final NumberSetting lowestSharpness = add(new NumberSetting("Lowest Sharpness (%)",
			"Never draw the world with fewer pixels than this.", 50, 25, 100, 5));
	private final NumberSetting lowestDistance = add(new NumberSetting("Lowest Render Distance",
			"Never go below this many chunks.", 3, 2, 8, 1));
	private final BooleanSetting useParticles = add(new BooleanSetting("Fewer Particles",
			"Also allow fewer particles when it's slow.", true));
	private final BooleanSetting useDistance = add(new BooleanSetting("Change Render Distance",
			"Also lower the render distance when it's very slow (the world reloads a little when it changes).", true));
	private final BooleanSetting tell = add(new BooleanSetting("Tell Me",
			"Show a small note when render distance changes.", true));
	/** Your own render distance (0: not known yet): what comes back when it's smooth, or when this is turned off. */
	private final NumberSetting mine = add(new NumberSetting("Your Render Distance", "", 0, 0, 32, 1));
	{
		this.mine.visibleWhen(() -> false);
	}

	// where it is now
	private float scale = 1.0F;
	private boolean fewerParticles;
	private int distanceDrop;
	// watching
	private int ticks, slowSeconds, fastSeconds;
	private int setByUs = -1; // the render distance as last seen or set here (anything else: you changed it)
	private long lastDistanceChange;
	private int lastFps;

	public AutoSmoothModule() {
		super("Auto Smooth", "Turns quality down a little when the game gets laggy, and back up when it's smooth.",
				Category.PERFORMANCE, 0);
		instance = this;
		if (handheldOrChromebook()) {
			enabledByDefault();
		}
		listen(TickEvent.class, e -> tick());
	}

	private static String[] device() {
		try {
			return net.lax1dude.eaglercraft.internal.AeroExtras.deviceInfo().split("\\|");
		} catch (Throwable t) {
			return new String[] { "computer", "", "computer", "0" };
		}
	}

	private static boolean handheldOrChromebook() {
		String[] d = device();
		return !"computer".equals(d[0]) || (d.length > 1 && "Chromebook".equals(d[1]));
	}

	private static double defaultTarget() {
		return "computer".equals(device()[0]) ? 40 : 30;
	}

	@Override
	protected void onEnable() {
		Minecraft mc = Minecraft.getMinecraft();
		int now = mc.gameSettings.renderDistanceChunks;
		int own = this.mine.getInt();
		if (own <= 0) {
			this.mine.set((double) now);
		} else if (now < own) {
			mc.gameSettings.renderDistanceChunks = own; // (left lowered last time the game closed)
		}
		reset();
		this.setByUs = -1;
	}

	@Override
	protected void onDisable() {
		Minecraft mc = Minecraft.getMinecraft();
		if (this.distanceDrop > 0 && this.mine.getInt() > 0) {
			mc.gameSettings.renderDistanceChunks = this.mine.getInt();
		}
		this.mine.set(0.0D);
		reset();
	}

	private void reset() {
		this.scale = 1.0F;
		this.fewerParticles = false;
		this.distanceDrop = 0;
		this.slowSeconds = this.fastSeconds = this.ticks = 0;
		this.lastDistanceChange = System.currentTimeMillis();
	}

	// ---- what the rest of the game asks ----

	/** The sharpness the world should be drawn at (1 = full). */
	public static float scale() {
		AutoSmoothModule m = instance;
		if (m == null || !m.isEnabled() || fullQualityNow()) {
			return 1.0F;
		}
		return m.scale;
	}

	/** A particle limit while it's slow (no limit otherwise). */
	public static int particleLimit() {
		AutoSmoothModule m = instance;
		return m != null && m.isEnabled() && m.fewerParticles ? 400 : Integer.MAX_VALUE;
	}

	/** Self-test and the Benchmark: where it is now, in words. */
	public static String status() {
		AutoSmoothModule m = instance;
		if (m == null || !m.isEnabled()) {
			return "off";
		}
		return Math.round(m.scale * 100.0F) + "% sharp" + (m.fewerParticles ? ", fewer particles" : "")
				+ (m.distanceDrop > 0 ? ", render distance -" + m.distanceDrop : "");
	}

	/** Replays, the Replay Editor (and its video export), Photo Mode and the benchmark get full sharpness. */
	private static boolean fullQualityNow() {
		return net.aeroclient.replay.ReplayViewer.active() || net.aeroclient.replay.editor.ReplayEditor.viewport() != null
				|| net.aeroclient.benchmark.Benchmark.isRunning();
	}

	// ---- watching the frame rate ----

	private void tick() {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.world == null || mc.player == null) {
			return;
		}
		// you changed the render distance yourself (in Options): that's the new "yours"
		int now = mc.gameSettings.renderDistanceChunks;
		if (this.mine.getInt() <= 0 || (this.setByUs >= 0 && now != this.setByUs)) {
			this.mine.set((double) now);
			this.distanceDrop = 0;
		}
		this.setByUs = now;
		if (++this.ticks < 20) {
			return; // (once a second)
		}
		this.ticks = 0;
		if (mc.currentScreen != null || fullQualityNow() || DynamicFpsModule.isAfkNow() || BackgroundFpsModule.limit() > 0) {
			this.slowSeconds = this.fastSeconds = 0; // menus, AFK and the background have their own frame limits
			return;
		}
		int fps = Minecraft.getDebugFPS();
		this.lastFps = fps;
		double goal = this.target.get();
		int cap = mc.gameSettings.limitFramerate;
		if (cap > 0 && cap < 260) {
			goal = Math.min(goal, cap * 0.9D); // (can't go faster than your own frame limit)
		}
		if (mc.gameSettings.enableVsync) {
			goal = Math.min(goal, 54.0D);
		}
		int battery = BatterySaverModule.limit();
		if (battery > 0) {
			goal = Math.min(goal, battery * 0.9D);
		}
		if (fps < goal * 0.85D) {
			this.slowSeconds++;
			this.fastSeconds = 0;
		} else if (fps > goal * 1.3D + 3.0D) {
			this.fastSeconds++;
			this.slowSeconds = 0;
		} else {
			this.slowSeconds = Math.max(0, this.slowSeconds - 1);
			this.fastSeconds = Math.max(0, this.fastSeconds - 1);
		}
		if (this.slowSeconds >= 2) {
			stepDown(mc);
			this.slowSeconds = 0;
		} else if (this.fastSeconds >= 6) {
			stepUp(mc);
			this.fastSeconds = 0;
		}
	}

	private boolean distanceAllowed() {
		return this.useDistance.isOn() && !AutoRenderDistanceModule.isOn() // (that one is in charge of it)
				&& System.currentTimeMillis() - this.lastDistanceChange >= DISTANCE_GAP_MS;
	}

	private void stepDown(Minecraft mc) {
		float lowest = (float) (this.lowestSharpness.get() / 100.0D);
		if (this.scale > lowest + 0.001F && !RenderScaleModule.autoOn()) {
			this.scale = Math.max(lowest, this.scale - STEP);
			return;
		}
		if (this.useParticles.isOn() && !this.fewerParticles) {
			this.fewerParticles = true;
			return;
		}
		if (distanceAllowed()) {
			int now = mc.gameSettings.renderDistanceChunks;
			if (now > this.lowestDistance.getInt()) {
				this.distanceDrop++;
				setDistance(mc, now - 1);
			}
		}
	}

	private void stepUp(Minecraft mc) {
		if (this.distanceDrop > 0) { // the last thing taken is the first given back
			if (distanceAllowed()) {
				this.distanceDrop--;
				setDistance(mc, Math.min(this.mine.getInt(), mc.gameSettings.renderDistanceChunks + 1));
			}
			return;
		}
		if (this.fewerParticles) {
			this.fewerParticles = false;
			return;
		}
		if (this.scale < 1.0F) {
			this.scale = Math.min(1.0F, this.scale + STEP);
		}
	}

	private void setDistance(Minecraft mc, int chunks) {
		mc.gameSettings.renderDistanceChunks = chunks; // (the world notices on the next frame and reloads by itself)
		this.setByUs = chunks;
		this.lastDistanceChange = System.currentTimeMillis();
		if (this.tell.isOn()) {
			Toasts.info("Auto Smooth", (this.distanceDrop > 0 ? "Render distance " + chunks + " for now, to keep it smooth"
					: "Render distance back to " + chunks));
		}
	}

	// ---- self-test ----

	/** Self-test: one step down (as if it were slow) or up (as if it were smooth), without waiting. */
	public static void testStep(boolean slow) {
		AutoSmoothModule m = instance;
		if (m == null) {
			return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		if (slow) {
			m.lastDistanceChange = 0L;
			m.stepDown(mc);
		} else {
			m.lastDistanceChange = 0L;
			m.stepUp(mc);
		}
	}

	public static int lastFps() {
		return instance == null ? 0 : instance.lastFps;
	}
}
