package net.aeroclient.module.performance;

import net.aeroclient.event.TickEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.NumberSetting;
import net.minecraft.client.Minecraft;

/**
 * Lowers your render distance when the frame rate stays below your target,
 * and raises it again (up to your maximum) when there's room. Changing the
 * render distance makes the world reload, so it only changes after the frame
 * rate has been too low (or high enough) for a while, and at most every 20
 * seconds. When you turn it off, your maximum distance comes back.
 */
public class AutoRenderDistanceModule extends Module {

	private static final long MIN_GAP_MS = 20000L;

	private final NumberSetting target = add(new NumberSetting("Target FPS",
			"Keep the frame rate around this.", 30, 20, 60, 5));
	private final NumberSetting min = add(new NumberSetting("Min Distance",
			"Never go below this many chunks.", 3, 2, 8, 1));
	private final NumberSetting max = add(new NumberSetting("Max Distance",
			"Never go above this many chunks (also what you get back when it's turned off).", 8, 2, 16, 1));

	private static AutoRenderDistanceModule instance;
	private long lastChange, lowSince, highSince;

	public AutoRenderDistanceModule() {
		super("Auto Render Distance", "Changes render distance by itself to keep your FPS steady.",
				Category.PERFORMANCE, 0);
		instance = this;
		listen(TickEvent.class, e -> tick());
	}

	@Override
	protected void onEnable() {
		this.lastChange = System.currentTimeMillis();
		this.lowSince = this.highSince = 0L;
	}

	@Override
	protected void onDisable() {
		setDistance(this.max.getInt());
	}

	private void tick() {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.world == null || mc.currentScreen != null || DynamicFpsModule.isAfkNow()
				|| BackgroundFpsModule.limit() > 0) {
			this.lowSince = this.highSince = 0L; // menus, AFK and the background have their own frame limits
			return;
		}
		long now = System.currentTimeMillis();
		int fps = Minecraft.getDebugFPS();
		int distance = mc.gameSettings.renderDistanceChunks;
		int lo = Math.min(this.min.getInt(), this.max.getInt()), hi = this.max.getInt();
		if (distance > hi) {
			setDistance(hi);
			return;
		}
		double goal = this.target.get();
		this.lowSince = fps < goal * 0.85D ? (this.lowSince == 0L ? now : this.lowSince) : 0L;
		this.highSince = fps > goal * 1.4D ? (this.highSince == 0L ? now : this.highSince) : 0L;
		if (now - this.lastChange < MIN_GAP_MS) {
			return;
		}
		if (this.lowSince != 0L && now - this.lowSince > 5000L && distance > lo) {
			setDistance(distance - 1);
		} else if (this.highSince != 0L && now - this.highSince > 15000L && distance < hi) {
			setDistance(distance + 1);
		}
	}

	/** True when this is on (Auto Smooth then leaves render distance to it). */
	public static boolean isOn() {
		return instance != null && instance.isEnabled();
	}

	private void setDistance(int chunks) {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.gameSettings.renderDistanceChunks != chunks) {
			// the world notices the new distance on the next frame and reloads by itself
			mc.gameSettings.renderDistanceChunks = chunks;
		}
		this.lastChange = System.currentTimeMillis();
		this.lowSince = this.highSince = 0L;
	}
}
