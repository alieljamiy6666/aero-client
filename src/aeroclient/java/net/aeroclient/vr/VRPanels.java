package net.aeroclient.vr;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;

/**
 * Where the floating screen is in VR. With a menu open, it stays where it appeared (in front of you, at your head's
 * height) so you can point at it; it comes back in front of you if you turn far away. With no menu, the HUD floats
 * in front of you and follows your head slowly. Positions are offsets from your feet, so it moves with you.
 */
final class VRPanels {

	static final float HUD_WIDTH = 1.55F, HUD_DISTANCE = 1.6F;

	// the menu screen, once placed
	private static boolean placed;
	private static double mx, my, mz;
	private static float myaw, placedWidth;
	private static GuiScreen lastScreen;
	// the HUD, following slowly
	private static boolean hudStarted;
	private static float hudYaw, hudPitch;

	// this frame's screen
	static boolean visible, menu;
	static double cx, cy, cz;
	static float yaw, pitch, width, height;

	private VRPanels() {
	}

	static void reset() {
		placed = false;
		hudStarted = false;
		lastScreen = null;
	}

	private static float wrap(float a) {
		a %= 360.0F;
		if (a >= 180.0F) {
			a -= 360.0F;
		}
		if (a < -180.0F) {
			a += 360.0F;
		}
		return a;
	}

	static void frame(Minecraft mc, float pt) {
		double[] head = new double[3], f = new double[3];
		VR.offsetAt(VR.HEAD, head);
		VR.directionAt(VR.HEAD + 3, 0, 0, -1, f);
		float headYaw = VR.yawOf(f), headPitch = VR.pitchOf(f);
		GuiScreen s = mc.currentScreen;
		menu = s != null;
		visible = true;
		if (menu) {
			float[] size = VRModule.screenSize(); // (the Screen Size setting: Big is like a movie screen)
			if (!placed || lastScreen == null || Math.abs(wrap(headYaw - myaw)) > 100.0F || size[0] != placedWidth) {
				myaw = headYaw;
				double r = Math.toRadians(myaw);
				mx = head[0] - Math.sin(r) * size[1];
				my = head[1] - 0.12D;
				mz = head[2] + Math.cos(r) * size[1];
				placed = true;
				placedWidth = size[0];
			}
			lastScreen = s;
			cx = mx;
			cy = my;
			cz = mz;
			yaw = myaw;
			pitch = 0.0F;
			width = placedWidth;
		} else {
			lastScreen = null;
			placed = false;
			float target = Math.max(-45.0F, Math.min(55.0F, headPitch)) + 14.0F; // (a little below where you look)
			if (!hudStarted) {
				hudYaw = headYaw;
				hudPitch = target;
				hudStarted = true;
			}
			float k = Math.min(1.0F, VR.frameSeconds * 3.0F);
			hudYaw += wrap(headYaw - hudYaw) * k;
			hudPitch += (target - hudPitch) * k;
			double ry = Math.toRadians(hudYaw), rp = Math.toRadians(hudPitch);
			cx = head[0] - Math.sin(ry) * Math.cos(rp) * HUD_DISTANCE;
			cy = head[1] - Math.sin(rp) * HUD_DISTANCE;
			cz = head[2] + Math.cos(ry) * Math.cos(rp) * HUD_DISTANCE;
			yaw = hudYaw;
			pitch = hudPitch;
			width = HUD_WIDTH;
			visible = mc.world != null && !mc.gameSettings.hideGUI;
		}
		height = width * VR.GUI_H / VR.GUI_W;
	}

	/** The screen's forward (away from you), right and up directions. */
	static void basis(double[] fwd, double[] right, double[] up) {
		basisOf(yaw, pitch, fwd, right, up);
	}

	/** Forward (away from you), right and up for a flat screen turned by yaw and tipped by pitch (+ looks down). */
	static void basisOf(float yaw, float pitch, double[] fwd, double[] right, double[] up) {
		double sy = Math.sin(Math.toRadians(yaw)), cyw = Math.cos(Math.toRadians(yaw));
		double sp = Math.sin(Math.toRadians(pitch)), cp = Math.cos(Math.toRadians(pitch));
		fwd[0] = -sy * cp;
		fwd[1] = -sp;
		fwd[2] = cyw * cp;
		right[0] = -cyw;
		right[1] = 0;
		right[2] = -sy;
		up[0] = -sy * sp;
		up[1] = cp;
		up[2] = cyw * sp;
	}

	/** Where a ray (offsets from your feet) hits the screen: out = {across 0..1, down 0..1, distance}; false if not. */
	static boolean hit(double[] origin, double[] dir, double[] out) {
		if (!visible) {
			return false;
		}
		return hitOf(cx, cy, cz, yaw, pitch, width, height, origin, dir, out);
	}

	/** Where a ray hits a flat screen (center, turn, tip, size): out = {across 0..1, down 0..1, distance}. */
	static boolean hitOf(double cx, double cy, double cz, float yaw, float pitch, double width, double height,
			double[] origin, double[] dir, double[] out) {
		double[] fw = new double[3], r = new double[3], u = new double[3];
		basisOf(yaw, pitch, fw, r, u);
		double dn = dir[0] * fw[0] + dir[1] * fw[1] + dir[2] * fw[2];
		if (dn < 1e-4D) {
			return false;
		}
		double t = ((cx - origin[0]) * fw[0] + (cy - origin[1]) * fw[1] + (cz - origin[2]) * fw[2]) / dn;
		if (t <= 0.0D || t > 20.0D) {
			return false;
		}
		double px = origin[0] + dir[0] * t - cx, py = origin[1] + dir[1] * t - cy, pz = origin[2] + dir[2] * t - cz;
		double across = (px * r[0] + py * r[1] + pz * r[2]) / width + 0.5D;
		double down = 0.5D - (px * u[0] + py * u[1] + pz * u[2]) / height;
		if (across < 0.0D || across > 1.0D || down < 0.0D || down > 1.0D) {
			return false;
		}
		out[0] = across;
		out[1] = down;
		out[2] = t;
		return true;
	}

	/** Where the menu screen was put: your head then (offsets from your feet) and the way you faced. */
	static double placedHeadX() {
		return mx + Math.sin(Math.toRadians(myaw)) * distanceNow();
	}

	static double placedHeadY() {
		return my + 0.12D;
	}

	static double placedHeadZ() {
		return mz - Math.cos(Math.toRadians(myaw)) * distanceNow();
	}

	static float placedYaw() {
		return myaw;
	}

	private static double distanceNow() {
		return VRModule.screenSize()[1];
	}
}
