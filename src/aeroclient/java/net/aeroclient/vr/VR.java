package net.aeroclient.vr;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import net.aeroclient.AeroClient;
import net.aeroclient.toast.Toasts;
import net.lax1dude.eaglercraft.Display;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.lax1dude.eaglercraft.internal.PlatformOpenGL;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.RealOpenGLEnums;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MoverType;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;

/**
 * Aero Client VR: play in a VR headset (Meta Quest 2, 3 and 3S, and other WebXR headsets) at real size. Your head
 * moves the camera (look around, lean, crouch and walk around your room), the controllers are your hands, menus
 * float in front of you and you point at them. Our own code (the browser side is aerovr.js).
 * <p>
 * Fair play: you aim with the controller, but what you can reach is measured from your eyes in the game, the same
 * as with a mouse. Walking in your room can't go through walls (and the view goes dark if your head goes into a
 * block, so you can't look through walls). Actions turn you toward what you aim at, like a mouse would.
 * <p>
 * Each frame: wait for the headset, read where your head, eyes and hands are, draw the menus and HUD into a picture,
 * then draw the world once per eye (with that eye's view and lens shape) and give both pictures to the headset.
 */
public final class VR {

	// where things are in the numbers from aerovr.js
	static final int HEAD = 2, EYE0 = 10, EYE_STRIDE = 30, HAND0 = 80, HAND_STRIDE = 40;
	static final int H_PRESENT = 0, H_GRIP = 1, H_AIM = 8, H_TRIGGER = 15, H_SQUEEZE = 16, H_STICK_CLICK = 17, H_A = 18,
			H_B = 19, H_SX = 20, H_SY = 21;

	static final float[] d = new float[256];
	/** The menus' size in VR (pixels): 1280x720 makes the menus big and sharp on the floating screen. */
	public static final int GUI_W = 1280, GUI_H = 720;
	private static final ResourceLocation SCRIPT = new ResourceLocation("aeroclient/aerovr.js");

	private static boolean installTried, on, calibrated, savedAnaglyph;
	/** The eye being drawn now (0 left, 1 right), or -1. */
	static int eye = -1;
	/** Turning (snap or smooth) turns your room in the game: degrees. */
	static float worldYaw;
	/** Where you stand in your room (meters) for where you are in the game. */
	static double anchorX, anchorZ;
	static float scale = 1.0F, heightOffset;
	static float frameSeconds = 0.014F;
	private static long lastFrameMs;
	private static int guiFrames;
	private static final VRBuffer[] eyes = { new VRBuffer(), new VRBuffer() };
	static final VRBuffer gui = new VRBuffer();
	/** The hotbar, hearts, food and XP, for your wrist. */
	static final VRBuffer wrist = new VRBuffer();
	static boolean wristShown;
	/** The HUD mods (FPS, CPS, TPS...) for the watch on your pointing hand's wrist. */
	static final VRBuffer watch = new VRBuffer();
	static boolean watchShown;

	private static final float[] tmp = new float[16];
	private static final float[] q = new float[4];
	private static final double[] v = new double[3];

	private VR() {
	}

	/** True while you're in VR. */
	public static boolean on() {
		return on;
	}

	/** True while one eye's picture is being drawn. */
	public static boolean eyePass() {
		return eye >= 0;
	}

	/** True while the hotbar, hearts, food and XP are on your wrist (not on the floating screen). */
	public static boolean wristHud() {
		return on && VRModule.wristHotbar();
	}

	/** True while the first eye is drawn (things done once per frame happen then). */
	public static boolean firstEye() {
		return eye == 0;
	}

	/** What you hold (or your arms), where your controllers are. */
	public static void hands(Minecraft mc, net.minecraft.client.renderer.ItemRenderer itemRenderer, float pt) {
		VRDraw.hands(mc, itemRenderer, pt);
	}

	/** True in the Quest app: it's VR only (there's no window to leave VR to). */
	public static boolean appMode() {
		return AeroExtras.vrAppMode();
	}

	/** Self-test: the eye being drawn (-1 outside). */
	public static int testEye() {
		return eye;
	}

	/** Self-test: how many eye pictures were made. */
	public static int eyesDrawn;

	/** Self-test: the pointer on the floating screen in menu units (-1000 when not on it). */
	public static int testPointerX() {
		return VRInput.pointerX(Minecraft.getMinecraft());
	}

	public static int testPointerY() {
		return VRInput.pointerY(Minecraft.getMinecraft());
	}

	/** Self-test: a spot on the floating screen (across and down, 0..1) in the world. */
	public static double[] testScreenSpot(double across, double down, float pt) {
		double[] f = new double[3], r = new double[3], u = new double[3], feet = new double[3];
		VRPanels.basis(f, r, u);
		feet(Minecraft.getMinecraft(), pt, feet);
		double x = (across - 0.5D) * VRPanels.width, y = (0.5D - down) * VRPanels.height;
		return new double[] { feet[0] + VRPanels.cx + r[0] * x + u[0] * y, feet[1] + VRPanels.cy + r[1] * x + u[1] * y,
				feet[2] + VRPanels.cz + r[2] * x + u[2] * y };
	}

	/** Self-test: the middle of a hotbar slot on your wrist, and the front of your pointing hand (offsets from feet). */
	public static double[] testWristSlot(int slot) {
		double across = ((slot + 0.5D) * 20.0D + (VRDraw.WRIST_UNITS_W * 0.5D - 91.0D)) / VRDraw.WRIST_UNITS_W;
		double down = 0.85D;
		double[] c = new double[3], r = new double[3], u = new double[3], n = new double[3], feet = new double[3];
		if (!VRDraw.hotbarFrame(c, r, u, n)) {
			return feet;
		}
		double a = (across - 0.5D) * VRDraw.WRIST_W, b = (0.5D - down) * VRDraw.WRIST_H;
		return new double[] { c[0] + r[0] * a + u[0] * b, c[1] + r[1] * a + u[1] * b, c[2] + r[2] * a + u[2] * b };
	}

	/** The time in milliseconds (a trailer recording's steady clock when there is one). */
	static long now() {
		long c = net.minecraft.util.Timer.aeroTestClock;
		return c >= 0L ? c : System.currentTimeMillis();
	}

	/** Self-test: how much the watch showed last frame (0 hidden, 1 fully). */
	public static float testWatchAlpha() {
		return VRDraw.watchAlpha;
	}

	/** Self-test: where a controller's grip is in the world. */
	public static double[] testGrip(int h) {
		double[] f = new double[3], o = new double[3];
		feet(Minecraft.getMinecraft(), 1.0F, f);
		offsetAt(HAND0 + h * HAND_STRIDE + H_GRIP, o);
		return new double[] { f[0] + o[0], f[1] + o[1], f[2] + o[2] };
	}

	/** Self-test: where the front of the pointing controller is in the world. */
	public static double[] testFrontWorld() {
		double[] f = new double[3], o = testHandFront();
		feet(Minecraft.getMinecraft(), 1.0F, f);
		return new double[] { f[0] + o[0], f[1] + o[1], f[2] + o[2] };
	}

	/** Self-test: where your head is in the world. */
	public static double[] testHead() {
		double[] f = new double[3], o = new double[3];
		feet(Minecraft.getMinecraft(), 1.0F, f);
		offsetAt(HEAD, o);
		return new double[] { f[0] + o[0], f[1] + o[1], f[2] + o[2] };
	}

	public static double[] testHandFront() {
		int c = HAND0 + VRInput.mainHand() * HAND_STRIDE;
		double[] pos = new double[3], fwd = new double[3];
		offsetAt(c + H_GRIP, pos);
		directionAt(c + H_GRIP + 3, 0, 0, -1, fwd);
		return new double[] { pos[0] + fwd[0] * 0.05D, pos[1] + fwd[1] * 0.05D, pos[2] + fwd[2] * 0.05D };
	}

	/** Self-test: true if the first eye is in a block now. */
	public static boolean testEyeInWall() {
		int was = eye;
		eye = 0;
		try {
			return eyeInWall(Minecraft.getMinecraft(), 1.0F);
		} finally {
			eye = was;
		}
	}

	/** Self-test: room turning (degrees). */
	public static float testWorldYaw() {
		return worldYaw;
	}

	// ---------------- starting and ending ----------------

	/** Every frame (from the game loop): puts aerovr.js in the page once, and notices VR starting or ending. */
	public static boolean begin(Minecraft mc) {
		if (!installTried && mc.getResourceManager() != null) {
			installTried = true;
			install(mc);
		}
		boolean active = AeroExtras.vrActive() && VRModule.allowed();
		if (active && !on) {
			start(mc);
		} else if (!active && on) {
			stop(mc);
		}
		return on;
	}

	private static void install(Minecraft mc) {
		try (InputStream in = mc.getResourceManager().getResource(SCRIPT).getInputStream()) {
			java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
			byte[] buf = new byte[8192];
			int r;
			while ((r = in.read(buf)) > 0) {
				out.write(buf, 0, r);
			}
			AeroExtras.vrInstall(new String(out.toByteArray(), StandardCharsets.UTF_8));
			AeroExtras.vrSetScale(VRModule.sharpness());
			AeroExtras.vrShowButton(VRModule.showButton());
			String[] dev = AeroExtras.deviceInfo().split("\\|");
			if (dev.length > 2 && "headset".equals(dev[0]) && !AeroExtras.vrActive()) {
				AeroClient.LOGGER.info("VR headset found: " + dev[2]);
				Toasts.info(dev[2] + " found", "Press Enter VR (bottom right) to play in VR.");
			}
		} catch (Throwable t) {
			AeroClient.LOGGER.warn("Couldn't load VR: " + t);
		}
	}

	/** The "Enter VR" buttons in the game: a box with a real Enter VR button (browsers need a real tap for VR). */
	public static void askToEnter() {
		AeroExtras.vrSetScale(VRModule.sharpness());
		AeroExtras.vrShowPrompt(true);
	}

	public static void exit() {
		AeroExtras.vrExit();
	}

	/** True if this browser can show VR (like the Quest Browser). */
	public static boolean supported() {
		return AeroExtras.vrSupported();
	}

	private static void start(Minecraft mc) {
		on = true;
		calibrated = false;
		lastFrameMs = 0;
		savedAnaglyph = mc.gameSettings.anaglyph;
		mc.gameSettings.anaglyph = false;
		mc.gameSettings.thirdPersonView = 0;
		mc.aeroResize(GUI_W, GUI_H);
		VRInput.reset();
		VRPanels.reset();
		String model = AeroExtras.vrModel();
		AeroClient.LOGGER.info("VR started" + (model.isEmpty() ? "" : " on a " + model));
		Toasts.info(model.isEmpty() ? "VR is on" : "VR is on: " + model, "Left stick walks, right stick turns. Y opens the menu.");
	}

	private static void stop(Minecraft mc) {
		on = false;
		eye = -1;
		PlatformOpenGL._wglSetDefaultFramebuffer(null);
		VRInput.releaseAll(mc);
		mc.gameSettings.anaglyph = savedAnaglyph;
		mc.aeroResize(Display.getWidth(), Display.getHeight());
		eyes[0].destroy();
		eyes[1].destroy();
		gui.destroy();
		wrist.destroy();
		watch.destroy();
		watchShown = false;
		VRContainers.stop(mc);
		VRHands.reset();
		net.aeroclient.hud.HudWatch.on = false;
		VRKeyboard.buffer.destroy();
		VRKeyboard.reset();
		AeroClient.LOGGER.info("VR ended");
		Toasts.info("VR is off", "You're back on the flat screen.");
	}

	/** The HUD mods, in a column from the top left, into the watch's picture. */
	private static void drawWatch(Minecraft mc) {
		GlStateManager.viewport(0, 0, mc.displayWidth, mc.displayHeight);
		GlStateManager.colorMask(true, true, true, true);
		GlStateManager.clearColor(0.0F, 0.0F, 0.0F, 0.0F);
		GlStateManager.clear(RealOpenGLEnums.GL_COLOR_BUFFER_BIT | RealOpenGLEnums.GL_DEPTH_BUFFER_BIT);
		GlStateManager.enableTexture2D();
		mc.entityRenderer.setupOverlayRendering();
		GlStateManager.alphaFunc(RealOpenGLEnums.GL_GREATER, 0.1F);
		GlStateManager.enableOverlayFramebufferBlending();
		try {
			GlStateManager.enableBlend();
			GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
			GlStateManager.disableLighting();
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
			net.aeroclient.hud.HudWatch.draw();
		} finally {
			GlStateManager.disableOverlayFramebufferBlending();
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		}
	}

	/** Sets your height again from where your head is now (Steve's height and seated). */
	public static void resetHeight() {
		if (on && d[0] > 0.5F) {
			calibrateHeight();
		}
	}

	private static void calibrate(Minecraft mc) {
		double[] f = new double[3];
		rotate(d[HEAD + 3], d[HEAD + 4], d[HEAD + 5], d[HEAD + 6], 0, 0, -1, f);
		float roomYaw = (float) Math.toDegrees(Math.atan2(-f[0], f[2]));
		worldYaw = mc.player != null ? roomYaw - mc.player.rotationYaw : 0.0F;
		anchorX = d[HEAD];
		anchorZ = d[HEAD + 2];
		calibrateHeight();
		calibrated = true;
	}

	private static void calibrateHeight() {
		float headY = Math.max(0.5F, d[HEAD + 1]);
		String mode = VRModule.heightMode();
		if ("Steve's Height".equals(mode)) {
			scale = 1.62F / headY;
			heightOffset = 0.0F;
		} else if ("Seated".equals(mode)) {
			scale = 1.0F;
			heightOffset = 1.62F - headY;
		} else {
			scale = 1.0F;
			heightOffset = 0.0F;
		}
	}

	// ---------------- each frame ----------------

	/** Instead of the normal drawing and showing (while in VR). */
	public static void frame(Minecraft mc, float pt, long frameStartNano) {
		AeroExtras.vrWaitFrame();
		if (!AeroExtras.vrActive()) {
			stop(mc);
			return;
		}
		if (!AeroExtras.vrFrame(d) || d[0] < 0.5F) {
			return; // (the headset lost tracking for a moment: nothing to draw)
		}
		long now = now();
		frameSeconds = lastFrameMs == 0 ? 0.014F : Math.max(0.001F, Math.min(0.1F, (now - lastFrameMs) / 1000.0F));
		lastFrameMs = now;
		if (!calibrated) {
			calibrate(mc);
		}
		mc.gameSettings.thirdPersonView = 0;
		net.aeroclient.replay.ReplayViewer.frame();
		VRInput.frame(mc, pt);
		VRPanels.frame(mc, pt);
		VRKeyboard.frame(mc); // (the keyboard under the menu, when there's typing to do)

		// the HUD mods go on the watch on your wrist (not the screen in front of you)
		watchShown = VRModule.hudWatch() && mc.world != null && mc.player != null && !mc.gameSettings.hideGUI
				&& !net.aeroclient.photo.PhotoMode.active() && !net.aeroclient.replay.ReplayViewer.active();
		net.aeroclient.hud.HudWatch.on = watchShown;

		// the menus and HUD (the HUD alone every other frame: it's on a screen in front of you, and that saves time)
		boolean hudFrame = (guiFrames++ & 1) == 0;
		if (mc.currentScreen != null || hudFrame || gui.framebuffer == null) {
			gui.begin(mc.displayWidth, mc.displayHeight);
			PlatformOpenGL._wglSetDefaultFramebuffer(gui.framebuffer);
			try {
				mc.entityRenderer.aeroVrDrawGui(pt, VRInput.pointerX(mc), VRInput.pointerY(mc));
			} finally {
				PlatformOpenGL._wglSetDefaultFramebuffer(null);
			}
		}
		VRKeyboard.draw(mc);
		// the hotbar, hearts, food and XP on your wrist (like a watch)
		wristShown = wristHud() && mc.world != null && mc.player != null && mc.currentScreen == null
				&& !mc.gameSettings.hideGUI && !net.aeroclient.photo.PhotoMode.active() && !net.aeroclient.replay.ReplayViewer.active();
		if (wristShown && (hudFrame || wrist.framebuffer == null)) {
			wrist.begin(mc.displayWidth, mc.displayHeight);
			PlatformOpenGL._wglSetDefaultFramebuffer(wrist.framebuffer);
			try {
				mc.entityRenderer.aeroVrDrawWrist(pt);
			} finally {
				PlatformOpenGL._wglSetDefaultFramebuffer(null);
			}
		}
		if (mc.player != null && mc.world != null && hudFrame && VRContainers.anyShown()) {
			VRContainers.drawBuffers(mc); // (only what's open: a chest or table in the world, the backpack)
		}
		if (watchShown && (!hudFrame || watch.framebuffer == null)) { // (on the other frames: half the work each frame)
			watch.begin(mc.displayWidth, mc.displayHeight);
			PlatformOpenGL._wglSetDefaultFramebuffer(watch.framebuffer);
			try {
				drawWatch(mc);
			} finally {
				PlatformOpenGL._wglSetDefaultFramebuffer(null);
			}
		}

		int views = Math.min(2, (int) d[1]);
		for (int e = 0; e < views; e++) {
			int b = EYE0 + e * EYE_STRIDE;
			int w = Math.max(1, (int) d[b + 2]), h = Math.max(1, (int) d[b + 3]);
			VRBuffer fb = eyes[e];
			fb.begin(w, h);
			PlatformOpenGL._wglSetDefaultFramebuffer(fb.framebuffer);
			int sw = mc.displayWidth, sh = mc.displayHeight;
			mc.displayWidth = w;
			mc.displayHeight = h;
			eye = e;
			try {
				GlStateManager.viewport(0, 0, w, h);
				GlStateManager.colorMask(true, true, true, true);
				GlStateManager.clearColor(0.03F, 0.05F, 0.09F, 1.0F);
				GlStateManager.clear(RealOpenGLEnums.GL_COLOR_BUFFER_BIT | RealOpenGLEnums.GL_DEPTH_BUFFER_BIT);
				GlStateManager.enableTexture2D();
				boolean world = mc.world != null && mc.player != null && !mc.skipRenderWorld;
				if (world) {
					// (chunk uploads get a little time in the first eye only)
					long budget = e == 0 ? Math.max(0L, 1000000000L / 72L / 4L - (EagRuntime.nanoTime() - frameStartNano)) : 0L;
					mc.entityRenderer.renderWorld(pt, EagRuntime.nanoTime() + budget);
				}
				VRDraw.afterWorld(mc, pt, world);
			} finally {
				eye = -1;
				mc.displayWidth = sw;
				mc.displayHeight = sh;
			}
			AeroExtras.vrEyeDone(e, fb.framebuffer, w, h);
			eyesDrawn++;
		}
		PlatformOpenGL._wglSetDefaultFramebuffer(null);
		PlatformOpenGL._wglBindFramebuffer(0x8D40, null);
		GlStateManager.viewport(0, 0, mc.displayWidth, mc.displayHeight);
		AeroExtras.vrPresent();
	}

	/** Every game tick (before the player moves): walking in your room walks you in the game, but not through walls. */
	public static void tick(Minecraft mc) {
		if (!on || !calibrated || mc.player == null || mc.world == null || mc.isGamePaused()) {
			return;
		}
		EntityPlayerSP p = mc.player;
		double hx = d[HEAD], hz = d[HEAD + 2];
		if (p.isRiding() || p.isPlayerSleeping() || p.isSpectator()) {
			anchorX = hx;
			anchorZ = hz;
			return;
		}
		double rx = (hx - anchorX) * scale, rz = (hz - anchorZ) * scale;
		double a = Math.toRadians(worldYaw);
		double wx = rx * Math.cos(a) + rz * Math.sin(a), wz = -rx * Math.sin(a) + rz * Math.cos(a);
		double len = Math.sqrt(wx * wx + wz * wz);
		if (len < 0.002D) {
			return;
		}
		double k = len > 0.3D ? 0.3D / len : 1.0D; // (no faster than running)
		double bx = p.posX, bz = p.posZ;
		boolean ground = p.onGround;
		p.moveEntity(MoverType.SELF, wx * k, 0.0D, wz * k);
		p.onGround = ground; // (the player's own movement this tick decides that, so jumping still works)
		double moved = Math.sqrt((p.posX - bx) * (p.posX - bx) + (p.posZ - bz) * (p.posZ - bz));
		if (moved < len * k * 0.8D) {
			anchorX = hx; // a wall: your view stays where you are in the game
			anchorZ = hz;
		} else {
			anchorX += (hx - anchorX) * k;
			anchorZ += (hz - anchorZ) * k;
		}
	}

	/** Turns you (snap or smooth turning), around your head. */
	static void turn(float degreesRight) {
		double[] before = new double[3];
		roomOffset(d[HEAD], 0, d[HEAD + 2], before);
		worldYaw -= degreesRight;
		// (where your head is in the game stays put)
		double a = -Math.toRadians(worldYaw);
		double rx = before[0] * Math.cos(a) + before[2] * Math.sin(a), rz = -before[0] * Math.sin(a) + before[2] * Math.cos(a);
		anchorX = d[HEAD] - rx / scale;
		anchorZ = d[HEAD + 2] - rz / scale;
	}

	// ---------------- where things are ----------------

	/** Rotates (x,y,z) by the quaternion. */
	static void rotate(float qx, float qy, float qz, float qw, double x, double y, double z, double[] out) {
		double tx = 2.0D * (qy * z - qz * y), ty = 2.0D * (qz * x - qx * z), tz = 2.0D * (qx * y - qy * x);
		out[0] = x + qw * tx + (qy * tz - qz * ty);
		out[1] = y + qw * ty + (qz * tx - qx * tz);
		out[2] = z + qw * tz + (qx * ty - qy * tx);
	}

	/** A room position (meters) as an offset from your feet in the game. */
	static void roomOffset(double x, double y, double z, double[] out) {
		double rx = (x - anchorX) * scale, rz = (z - anchorZ) * scale;
		double a = Math.toRadians(worldYaw);
		out[0] = rx * Math.cos(a) + rz * Math.sin(a);
		out[1] = y * scale + heightOffset;
		out[2] = -rx * Math.sin(a) + rz * Math.cos(a);
	}

	/** The room position stored at d[at] as an offset from your feet. */
	static void offsetAt(int at, double[] out) {
		roomOffset(d[at], d[at + 1], d[at + 2], out);
	}

	/** A direction (in the space of the pose whose rotation is at d[qAt]) in the game world. */
	static void directionAt(int qAt, double x, double y, double z, double[] out) {
		rotate(d[qAt], d[qAt + 1], d[qAt + 2], d[qAt + 3], x, y, z, out);
		double a = Math.toRadians(worldYaw);
		double ox = out[0], oz = out[2];
		out[0] = ox * Math.cos(a) + oz * Math.sin(a);
		out[2] = -ox * Math.sin(a) + oz * Math.cos(a);
	}

	/** The rotation at d[qAt], turned into the game world. */
	static void worldQuat(int qAt, float[] out) {
		float h = (float) Math.toRadians(worldYaw) * 0.5F;
		float ay = (float) Math.sin(h), aw = (float) Math.cos(h);
		float bx = d[qAt], by = d[qAt + 1], bz = d[qAt + 2], bw = d[qAt + 3];
		out[0] = aw * bx + ay * bz;
		out[1] = aw * by + ay * bw;
		out[2] = aw * bz - ay * bx;
		out[3] = aw * bw - ay * by;
	}

	/** A rotation matrix (the way GL reads it) for a quaternion. */
	static void quatMatrix(float x, float y, float z, float w, float[] m) {
		m[0] = 1 - 2 * (y * y + z * z);
		m[1] = 2 * (x * y + z * w);
		m[2] = 2 * (x * z - y * w);
		m[3] = 0;
		m[4] = 2 * (x * y - z * w);
		m[5] = 1 - 2 * (x * x + z * z);
		m[6] = 2 * (y * z + x * w);
		m[7] = 0;
		m[8] = 2 * (x * z + y * w);
		m[9] = 2 * (y * z - x * w);
		m[10] = 1 - 2 * (x * x + y * y);
		m[11] = 0;
		m[12] = 0;
		m[13] = 0;
		m[14] = 0;
		m[15] = 1;
	}

	/** Game yaw (degrees) of a world direction. */
	static float yawOf(double[] f) {
		return (float) Math.toDegrees(Math.atan2(-f[0], f[2]));
	}

	/** Game pitch (degrees, down is positive) of a world direction. */
	static float pitchOf(double[] f) {
		double len = Math.sqrt(f[0] * f[0] + f[1] * f[1] + f[2] * f[2]);
		return (float) Math.toDegrees(Math.asin(Math.max(-1.0D, Math.min(1.0D, -f[1] / Math.max(1e-6D, len)))));
	}

	/** Your feet in the game, between ticks. */
	static void feet(Minecraft mc, float pt, double[] out) {
		Entity e = mc.getRenderViewEntity();
		if (e == null) {
			e = mc.player;
		}
		if (e == null) {
			out[0] = out[1] = out[2] = 0;
			return;
		}
		out[0] = e.lastTickPosX + (e.posX - e.lastTickPosX) * pt;
		out[1] = e.lastTickPosY + (e.posY - e.lastTickPosY) * pt;
		out[2] = e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * pt;
	}

	// ---------------- the camera for the eye being drawn ----------------

	/** The headset lens shape for this eye (with the game's near and far). */
	public static void projection(float near, float far) {
		int b = EYE0 + Math.max(0, eye) * EYE_STRIDE + 4;
		for (int i = 0; i < 16; i++) {
			tmp[i] = d[b + i];
		}
		// (this game draws depth the other way round: near is 1, far is 0, and the depth test keeps the bigger one,
		// like GlStateManager.gluPerspective. The headset's lens shape uses the usual way, so its depth part is
		// turned round here; otherwise far things would be drawn over near ones: caves and mobs through the ground)
		tmp[10] = (far + near) / (far - near);
		tmp[14] = 2.0F * far * near / (far - near);
		GlStateManager.multMatrix(tmp);
	}

	/** The view from this eye (the world drawn around your feet). */
	public static void view() {
		int b = EYE0 + Math.max(0, eye) * EYE_STRIDE + 20;
		worldQuat(b + 3, q);
		quatMatrix(-q[0], -q[1], -q[2], q[3], tmp);
		GlStateManager.multMatrix(tmp);
		offsetAt(b, v);
		GlStateManager.translate((float) -v[0], (float) -v[1], (float) -v[2]);
	}

	/** Both: the camera for this eye. */
	public static void loadCamera(float far) {
		GlStateManager.matrixMode(5889);
		GlStateManager.loadIdentity();
		projection(0.05F, far);
		GlStateManager.matrixMode(5888);
		GlStateManager.loadIdentity();
		view();
	}

	/** This eye in the world (for fog in clouds, and the dark view in walls). */
	public static void eyeWorld(Minecraft mc, float pt, double[] out) {
		double[] f = new double[3];
		feet(mc, pt, f);
		offsetAt(EYE0 + Math.max(0, eye) * EYE_STRIDE + 20, out);
		out[0] += f[0];
		out[1] += f[1];
		out[2] += f[2];
	}

	/** True if this eye is in a solid block (or very close inside one): the view goes dark there. */
	static boolean eyeInWall(Minecraft mc, float pt) {
		if (mc.world == null || mc.player == null || mc.player.isSpectator()) {
			return false;
		}
		double[] e = new double[3];
		eyeWorld(mc, pt, e);
		double r = 0.06D;
		for (int i = 0; i < 7; i++) {
			double x = e[0] + (i == 1 ? r : i == 2 ? -r : 0), y = e[1] + (i == 3 ? r : i == 4 ? -r : 0),
					z = e[2] + (i == 5 ? r : i == 6 ? -r : 0);
			IBlockState st = mc.world.getBlockState(new BlockPos(x, y, z));
			if (st.isOpaqueCube()) {
				return true;
			}
		}
		return false;
	}

	/** Where the pointing hand aims from and where to (in the world); false if that controller isn't there. */
	public static boolean aim(Minecraft mc, float pt, double[] origin, double[] dir) {
		int c = HAND0 + VRInput.mainHand() * HAND_STRIDE;
		if (!on || d[c] < 0.5F) {
			return false;
		}
		double[] f = new double[3];
		feet(mc, pt, f);
		offsetAt(c + H_AIM, origin);
		origin[0] += f[0];
		origin[1] += f[1];
		origin[2] += f[2];
		directionAt(c + H_AIM + 3, 0, 0, -1, dir);
		return true;
	}
}
