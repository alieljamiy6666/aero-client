package net.aeroclient.module.render;

import net.aeroclient.event.TickEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.ModeSetting;
import net.aeroclient.module.setting.NumberSetting;

/**
 * AeroTime (was "Time Changer"): pick a time of day just for yourself:
 * always noon, always sunset, always night, the time on your computer's clock,
 * or a fast day that keeps going round. Only your screen changes; the server's
 * time (and everyone else's) stays the same. Turning it off puts the real time
 * straight back.
 *
 * The game tells this module the server's time with {@link #receiveServerTime}
 * instead of applying it while the module is on.
 */
public class TimeChangerModule extends Module {

	private static TimeChangerModule instance;

	private final ModeSetting time = add(new ModeSetting("Time", "Which time of day to show. Real Time follows your "
			+ "computer's clock; Fast Day keeps going round.", "Noon", "Morning", "Noon", "Sunset", "Night", "Midnight",
			"Custom", "Real Time", "Fast Day"));
	private final NumberSetting customHour = add(
			new NumberSetting("Custom Hour", "The hour to show, from 0 to 24 (13.5 = 1:30 PM).", 12, 0, 24, 0.5));
	private final NumberSetting daySpeed = add(new NumberSetting("Day Length", "Minutes for one whole day in Fast Day.",
			2, 0.5, 20, 0.5));

	private long serverTime = -1L; // the real time from the server, kept for when this turns off
	private long serverTimeAt = 0L; // when it came

	public TimeChangerModule() {
		super("AeroTime", "Pick a time of day just for yourself, or follow your clock.", Category.RENDER, 0);
		renamedFrom("Time Changer");
		instance = this;
		this.customHour.visibleWhen(() -> this.time.is("Custom"));
		this.daySpeed.visibleWhen(() -> this.time.is("Fast Day"));
		listen(TickEvent.class, e -> apply());
	}

	/** Minecraft time (0 = 6 AM, 6000 = noon, 18000 = midnight) for the chosen setting. */
	private long chosenTime() {
		switch (this.time.get()) {
		case "Morning":
			return 1000L;
		case "Sunset":
			return 12500L;
		case "Night":
			return 15000L;
		case "Midnight":
			return 18000L;
		case "Custom":
			return (long) ((((this.customHour.get() - 6.0D) % 24.0D) + 24.0D) % 24.0D * 1000.0D);
		case "Real Time": {
			java.util.Calendar now = java.util.Calendar.getInstance();
			double hour = now.get(java.util.Calendar.HOUR_OF_DAY) + now.get(java.util.Calendar.MINUTE) / 60.0D;
			return (long) ((((hour - 6.0D) % 24.0D) + 24.0D) % 24.0D * 1000.0D);
		}
		case "Fast Day": {
			double dayMs = this.daySpeed.get() * 60000.0D;
			return (long) ((System.currentTimeMillis() % (long) dayMs) / dayMs * 24000.0D);
		}
		default:
			return 6000L;
		}
	}

	private void apply() {
		if (this.mc.world != null) {
			if (this.serverTime < 0L) {
				this.serverTime = this.mc.world.getWorldTime();
				this.serverTimeAt = net.minecraft.client.Minecraft.getSystemTime();
			}
			this.mc.world.setWorldTime(chosenTime());
		}
	}

	@Override
	protected void onEnable() {
		this.serverTime = -1L;
		apply();
	}

	@Override
	protected void onDisable() {
		if (this.mc.world != null && this.serverTime >= 0L) {
			this.mc.world.setWorldTime(this.serverTime); // back to the real time right away
		}
		this.serverTime = -1L;
	}

	/**
	 * The server sent its time. Returns true if the game should use it, or
	 * false while this module is choosing the time (it's remembered instead).
	 */
	public static boolean receiveServerTime(long worldTime) {
		if (instance == null || !instance.isEnabled()) {
			return true;
		}
		instance.serverTime = worldTime;
		instance.serverTimeAt = net.minecraft.client.Minecraft.getSystemTime();
		return false;
	}

	/**
	 * The world's real time of day, even while this module shows a different
	 * one (for Day Counter and World Time). Negative while the daylight cycle
	 * is stopped, like the server sends it.
	 */
	public static long realWorldTime(net.minecraft.world.World world) {
		if (instance != null && instance.isEnabled() && instance.serverTime >= 0L) {
			long time = instance.serverTime;
			if (world.getGameRules().getBoolean("doDaylightCycle")) {
				// the server sends its time once a second; add the ticks since then
				time += (net.minecraft.client.Minecraft.getSystemTime() - instance.serverTimeAt) / 50L;
			}
			return time;
		}
		return world.getWorldTime();
	}
}
