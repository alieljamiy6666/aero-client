package net.aeroclient.module.performance;

import net.aeroclient.event.TickEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.toast.Toasts;
import net.lax1dude.eaglercraft.internal.AeroExtras;

/**
 * When the computer isn't plugged in, draws fewer frames (and fewer particles), so the battery lasts longer; back to
 * normal as soon as it's plugged in again. Works in browsers that tell websites about the battery (Chrome and Edge);
 * in others it does nothing.
 */
public class BatterySaverModule extends Module {

	private static BatterySaverModule instance;

	private final NumberSetting fps = add(new NumberSetting("FPS on Battery",
			"Most frames per second while the computer isn't plugged in.", 30, 15, 60, 5));
	private final NumberSetting lowBatteryFps = add(new NumberSetting("FPS Under 20%",
			"Even fewer frames when the battery is almost empty.", 20, 10, 60, 5));
	private final BooleanSetting particles = add(new BooleanSetting("Fewer Particles",
			"At most 300 particles while on battery.", true));
	private final BooleanSetting notify = add(new BooleanSetting("Tell Me",
			"A message when Battery Saver turns on or off.", true));

	/** Last battery reading: -1 unknown, otherwise percent, plus 1000 when plugged in. */
	private int state = -1;
	private int ticks;
	private boolean wasSaving;

	public BatterySaverModule() {
		super("Battery Saver", "Fewer frames when the computer isn't plugged in, so the battery lasts longer.",
				Category.PERFORMANCE, 0);
		instance = this;
		enabledByDefault();
		listen(TickEvent.class, e -> tick());
	}

	@Override
	protected void onEnable() {
		this.ticks = 0;
		read();
	}

	@Override
	protected void onDisable() {
		this.wasSaving = false;
	}

	private void read() {
		try {
			this.state = AeroExtras.batteryState();
		} catch (Throwable t) {
			this.state = -1;
		}
	}

	private void tick() {
		if (++this.ticks % 40 != 1) { // every 2 seconds is plenty
			return;
		}
		read();
		boolean saving = saving();
		if (saving != this.wasSaving) {
			this.wasSaving = saving;
			if (this.notify.isOn()) {
				if (saving) {
					Toasts.info("Battery Saver on", "Not plugged in: at most " + currentFps() + " FPS to save battery.");
				} else {
					Toasts.info("Battery Saver off", "Plugged in: back to your normal FPS.");
				}
			}
		}
	}

	/** True while the computer runs on its battery (and the browser says so). */
	public boolean saving() {
		return isEnabled() && this.state >= 0 && this.state < 1000;
	}

	private int currentFps() {
		int percent = this.state % 1000;
		return percent < 20 ? Math.min(this.fps.getInt(), this.lowBatteryFps.getInt()) : this.fps.getInt();
	}

	/** The frame limit while on battery, or 0 for none. */
	public static int limit() {
		if (instance == null || !instance.saving()) {
			return 0;
		}
		int fps = instance.currentFps();
		int yours = instance.mc.gameSettings.limitFramerate;
		return yours < 260 && yours <= fps ? 0 : fps; // your own Max Framerate is already lower: leave it
	}

	/** The particle limit while on battery, or Integer.MAX_VALUE for none. */
	public static int particleLimit() {
		return instance != null && instance.saving() && instance.particles.isOn() ? 300 : Integer.MAX_VALUE;
	}

	/** The battery as text for menus: "73%, plugged in", or null if the browser doesn't say. */
	public static String describe() {
		if (instance == null || instance.state < 0) {
			return null;
		}
		return (instance.state % 1000) + "%" + (instance.state >= 1000 ? ", plugged in" : ", on battery");
	}
}
