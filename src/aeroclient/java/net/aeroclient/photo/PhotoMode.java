package net.aeroclient.photo;

import net.minecraft.client.Minecraft;
import net.minecraft.util.math.MathHelper;

/**
 * Photo Mode's camera: it circles around you (1.5 to 8 blocks away) and never flies off on its own, like the normal
 * third-person view with more room to turn. Walls stop it the same way they stop the third-person camera, so it can't
 * see through them. While it's on, the HUD and your hand are hidden.
 */
public final class PhotoMode {

	public static final float MIN_DISTANCE = 1.5F, MAX_DISTANCE = 8.0F;

	private static boolean active;
	private static float yaw, pitch, distance = 4.0F;
	private static int oldView;
	private static boolean oldHideGui;

	private PhotoMode() {
	}

	public static boolean active() {
		return active;
	}

	/** Starts Photo Mode: the camera begins in front of you, looking back at you. */
	public static void start() {
		Minecraft mc = Minecraft.getMinecraft();
		if (active || mc.player == null) {
			return;
		}
		active = true;
		oldView = mc.gameSettings.thirdPersonView;
		oldHideGui = mc.gameSettings.hideGUI;
		mc.gameSettings.thirdPersonView = 1; // (so your player is drawn)
		mc.gameSettings.hideGUI = true;
		yaw = mc.player.rotationYaw + 180.0F;
		pitch = 10.0F;
		distance = 4.0F;
	}

	public static void stop() {
		if (!active) {
			return;
		}
		active = false;
		Minecraft mc = Minecraft.getMinecraft();
		mc.gameSettings.thirdPersonView = oldView;
		mc.gameSettings.hideGUI = oldHideGui;
	}

	/** Turns the camera around you (mouse or controller). */
	public static void turn(float dYaw, float dPitch) {
		yaw = MathHelper.wrapDegrees(yaw + dYaw);
		pitch = MathHelper.clamp(pitch + dPitch, -85.0F, 85.0F);
	}

	public static void zoom(float d) {
		distance = MathHelper.clamp(distance + d, MIN_DISTANCE, MAX_DISTANCE);
	}

	/** The camera's direction: it looks this way, at you. */
	public static float yaw() {
		return yaw;
	}

	public static float pitch() {
		return pitch;
	}

	public static float distance() {
		return distance;
	}
}
