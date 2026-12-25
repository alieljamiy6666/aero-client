package net.aeroclient.module.render;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.ModeSetting;

/**
 * Hides your hand in first person: either only when you're holding nothing,
 * or always (items too), for clean screenshots and videos.
 */
public class HideHandModule extends Module {

	private static HideHandModule instance;

	private final ModeSetting mode = add(new ModeSetting("Hide", "When your hand is hidden.", "Empty Hand",
			"Empty Hand", "Always"));

	public HideHandModule() {
		super("Hide Hand", "Hides your first-person hand, or your hand and items.", Category.RENDER, 0);
		instance = this;
	}

	/** True if the first-person hand and item shouldn't be drawn this frame. */
	public static boolean hide() {
		if (net.aeroclient.replay.ReplayViewer.active()) {
			return true; // (watching a replay: the camera isn't your hand)
		}
		if (instance == null || !instance.isEnabled() || instance.mc.player == null) {
			return false;
		}
		if ("Always".equals(instance.mode.get())) {
			return true;
		}
		// func_190926_b() is ItemStack.isEmpty() in this mapping
		return instance.mc.player.getHeldItemMainhand().func_190926_b() && instance.mc.player.getHeldItemOffhand().func_190926_b();
	}
}
