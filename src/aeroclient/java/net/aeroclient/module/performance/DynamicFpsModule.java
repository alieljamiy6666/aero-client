package net.aeroclient.module.performance;

import net.aeroclient.event.KeyEvent;
import net.aeroclient.event.MouseEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.lax1dude.eaglercraft.Mouse;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;

/**
 * Draws fewer frames when nobody needs them, so the computer runs cooler, the
 * fan is quieter and the battery lasts longer:
 * <ul>
 * <li>with a menu open in a world (inventory, chests, settings), at most
 * "Menu FPS";</li>
 * <li>when you haven't touched the mouse or keyboard for a few minutes, "AFK
 * FPS".</li>
 * </ul>
 * Chat is never slowed down, and the game itself (ticks, the server, your
 * character) keeps running at full speed; only the drawing slows down. While
 * the window is in the background, Background FPS Limit decides instead.
 */
public class DynamicFpsModule extends Module {

	private static DynamicFpsModule instance;

	private final NumberSetting menuFps = add(new NumberSetting("Menu FPS",
			"Most frames per second while a menu is open in a world.", 60, 15, 120, 5));
	private final BooleanSetting afk = add(new BooleanSetting("Slow Down When AFK",
			"Draw fewer frames when you haven't touched anything for a while.", true));
	private final NumberSetting afkMinutes = add(new NumberSetting("AFK After (minutes)",
			"How long without touching the mouse or keyboard counts as AFK.", 3, 1, 15, 1));
	private final NumberSetting afkFps = add(new NumberSetting("AFK FPS",
			"Frames per second while you're AFK.", 10, 5, 30, 1));

	{
		this.afkMinutes.visibleWhen(() -> this.afk.isOn());
		this.afkFps.visibleWhen(() -> this.afk.isOn());
	}

	private long lastInput = System.currentTimeMillis();
	private float lastYaw, lastPitch;
	private int lastMouseX, lastMouseY;
	private GuiScreen lastScreen;

	public DynamicFpsModule() {
		super("Dynamic FPS", "Fewer frames in menus and while you're AFK. Saves battery.", Category.PERFORMANCE, 0);
		instance = this;
		enabledByDefault();
		listen(KeyEvent.class, e -> this.lastInput = System.currentTimeMillis());
		listen(MouseEvent.class, e -> this.lastInput = System.currentTimeMillis());
	}

	/**
	 * The frame limit for this frame, or 0 for no extra limit. Called once per
	 * frame by the game loop; it also notices mouse and keyboard use.
	 */
	public static int frameLimit() {
		if (instance != null && instance.isEnabled()) {
			instance.watchInput();
		}
		return limit();
	}

	/** The current frame limit, or 0 for none. Background FPS Limit comes first, then the lowest of the others. */
	public static int limit() {
		int background = BackgroundFpsModule.limit();
		if (background > 0) {
			return background;
		}
		int battery = BatterySaverModule.limit();
		int dynamic = dynamicLimit();
		if (battery > 0 && dynamic > 0) {
			return Math.min(battery, dynamic);
		}
		return battery > 0 ? battery : dynamic;
	}

	/** Dynamic FPS's own limit (menus, AFK), or 0 for none. */
	private static int dynamicLimit() {
		if (instance == null || !instance.isEnabled()) {
			return 0;
		}
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.world == null) {
			return 0; // menus without a world are already limited by Minecraft
		}
		if (instance.isAfk()) {
			return instance.afkFps.getInt();
		}
		if (mc.currentScreen != null && !(mc.currentScreen instanceof GuiChat)) {
			return instance.menuFps.getInt();
		}
		return 0;
	}

	/** True when "Slow Down When AFK" is on and nothing was touched for the chosen time. */
	public static boolean isAfkNow() {
		return instance != null && instance.isEnabled() && instance.isAfk();
	}

	private boolean isAfk() {
		return this.afk.isOn() && System.currentTimeMillis() - this.lastInput > this.afkMinutes.get() * 60000.0D;
	}

	/** Mouse movement, turning the camera or opening/closing a menu all count as being there. */
	private void watchInput() {
		Minecraft mc = Minecraft.getMinecraft();
		int mx = Mouse.getX(), my = Mouse.getY();
		boolean active = mx != this.lastMouseX || my != this.lastMouseY || mc.currentScreen != this.lastScreen;
		if (mc.player != null) {
			active |= mc.player.rotationYaw != this.lastYaw || mc.player.rotationPitch != this.lastPitch;
			this.lastYaw = mc.player.rotationYaw;
			this.lastPitch = mc.player.rotationPitch;
		}
		this.lastMouseX = mx;
		this.lastMouseY = my;
		this.lastScreen = mc.currentScreen;
		if (active) {
			this.lastInput = System.currentTimeMillis();
		}
	}
}
