package net.aeroclient.gui;

import net.aeroclient.AeroClient;
import net.aeroclient.config.ConfigManager;
import net.aeroclient.theme.Animation;
import net.aeroclient.toast.Toasts;
import net.aeroclient.util.PngEncoder;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.internal.PlatformOpenGL;
import net.lax1dude.eaglercraft.internal.buffer.ByteBuffer;
import net.lax1dude.eaglercraft.internal.vfs2.VFile2;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.ImageData;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.lax1dude.eaglercraft.opengl.RealOpenGLEnums;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

/**
 * Your world as the menu background: a 360° picture of where you stand (six pictures, one for each side of a cube,
 * like Minecraft's own title screen), slowly turning behind the menus. Take it with "Take Menu Background" (the Menu
 * Background module); Aero Settings, Menu Background picks it.
 */
public final class MenuPanorama {

	private static final String FOLDER = "aeroclient/panorama";
	/** Each side as it's stored (smaller pictures if the window is small). */
	private static final int MAX_SIDE = 512;
	private static final float[] YAW = { 0.0F, 90.0F, 180.0F, -90.0F, 0.0F, 0.0F };
	private static final float[] PITCH = { 0.0F, 0.0F, 0.0F, 0.0F, -90.0F, 90.0F };
	/**
	 * Where each picture goes on a cube around the camera (GL: forward -Z, right +X, up +Y): top-left, top-right,
	 * bottom-right, bottom-left. 0 ahead, 1 turned right (yaw +90), 2 behind, 3 left, 4 up, 5 down.
	 */
	private static final double[][] CORNERS = {
			{ -1, 1, -1, 1, 1, -1, 1, -1, -1, -1, -1, -1 },
			{ 1, 1, -1, 1, 1, 1, 1, -1, 1, 1, -1, -1 },
			{ 1, 1, 1, -1, 1, 1, -1, -1, 1, 1, -1, 1 },
			{ -1, 1, 1, -1, 1, -1, -1, -1, -1, -1, -1, 1 },
			{ -1, 1, 1, 1, 1, 1, 1, 1, -1, -1, 1, -1 },
			{ -1, -1, -1, 1, -1, -1, 1, -1, 1, -1, -1, 1 } };

	private static boolean capturing;
	private static int face, wait;
	private static float yaw0, pitch0;
	private static boolean hideGui0, bobbing0;
	private static int view0;

	private static DynamicTexture[] textures;
	private static ResourceLocation[] locations;
	private static boolean loadTried;

	private MenuPanorama() {
	}

	// ---------------- taking it ----------------

	/** True while the six pictures are being taken (the camera is turned for each, and your mouse can't turn it). */
	public static boolean capturing() {
		return capturing;
	}

	/** For the FOV: exactly 90° while taking the pictures, so the six sides fit together. */
	public static boolean fixedFov() {
		return capturing;
	}

	public static void start() {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.world == null || mc.player == null) {
			Toasts.info("Menu Background", "Join a world first, then stand somewhere nice.");
			return;
		}
		if (capturing) {
			return;
		}
		EntityPlayer p = mc.player;
		yaw0 = p.rotationYaw;
		pitch0 = p.rotationPitch;
		hideGui0 = mc.gameSettings.hideGUI;
		bobbing0 = mc.gameSettings.viewBobbing;
		view0 = mc.gameSettings.thirdPersonView;
		mc.gameSettings.hideGUI = true;
		mc.gameSettings.viewBobbing = false;
		mc.gameSettings.thirdPersonView = 0;
		capturing = true;
		face = 0;
		wait = 24; // let the world settle first
		turn(mc);
		AeroClient.LOGGER.info("Menu background: taking a 360 picture");
	}

	private static void turn(Minecraft mc) {
		EntityPlayer p = mc.player;
		p.rotationYaw = p.prevRotationYaw = yaw0 + YAW[face];
		p.rotationPitch = p.prevRotationPitch = PITCH[face];
	}

	private static void stop(Minecraft mc, boolean ok) {
		capturing = false;
		if (mc.player != null) {
			mc.player.rotationYaw = mc.player.prevRotationYaw = yaw0;
			mc.player.rotationPitch = mc.player.prevRotationPitch = pitch0;
		}
		mc.gameSettings.hideGUI = hideGui0;
		mc.gameSettings.viewBobbing = bobbing0;
		mc.gameSettings.thirdPersonView = view0;
		if (ok) {
			loadTried = false;
			free();
			AeroMenuBackground.yourWorld = true;
			ConfigManager.markDirty();
			Toasts.success("Menu background saved", "Your world is now behind the menus (Aero Settings, Menu Background).");
		} else {
			Toasts.warning("Menu background not saved", "Something went wrong. Try again.");
		}
	}

	/** Called every frame right after the world is drawn (before the HUD and menus). */
	public static void afterWorldDrawn(Minecraft mc) {
		if (!capturing) {
			return;
		}
		if (mc.world == null || mc.player == null) {
			stop(mc, false);
			return;
		}
		turn(mc); // keep the camera exactly where it should be
		if (--wait > 0) {
			return;
		}
		try {
			byte[] png = readSquare(mc.displayWidth, mc.displayHeight);
			new VFile2(FOLDER, "face_" + face + ".png").setAllBytes(png);
		} catch (Throwable t) {
			AeroClient.LOGGER.warn("Menu background: couldn't save side " + face + ": " + t);
			stop(mc, false);
			return;
		}
		if (++face >= 6) {
			stop(mc, true);
			return;
		}
		turn(mc);
		wait = 10; // a few frames for the world on that side to be drawn
	}

	/** The middle square of what's drawn right now (90° across, at a 90° FOV), at most 512x512, as a PNG. */
	private static byte[] readSquare(int w, int h) {
		int side = Math.min(w, h);
		int out = Math.min(MAX_SIDE, side);
		int x0 = (w - side) / 2, y0 = (h - side) / 2;
		ByteBuffer buf = EagRuntime.allocateByteBuffer(side * side * 4);
		byte[] rgb = new byte[out * out * 3];
		try {
			PlatformOpenGL._wglReadPixels(x0, y0, side, side, 0x1908, 0x1401, buf);
			for (int ty = 0; ty < out; ty++) {
				int sy = side - 1 - (ty * side / out); // bottom row first on screen: flip
				for (int tx = 0; tx < out; tx++) {
					int i = (sy * side + tx * side / out) * 4, o = (ty * out + tx) * 3;
					rgb[o] = buf.get(i);
					rgb[o + 1] = buf.get(i + 1);
					rgb[o + 2] = buf.get(i + 2);
				}
			}
		} finally {
			EagRuntime.freeByteBuffer(buf);
		}
		return new PngEncoder(out, out, rgb).encodeNow();
	}

	// ---------------- showing it ----------------

	/** True if a 360° picture was taken. */
	public static boolean exists() {
		try {
			return new VFile2(FOLDER, "face_5.png").exists();
		} catch (Throwable t) {
			return false;
		}
	}

	private static boolean load() {
		if (textures != null) {
			return true;
		}
		if (loadTried) {
			return false;
		}
		loadTried = true;
		try {
			DynamicTexture[] tex = new DynamicTexture[6];
			ResourceLocation[] loc = new ResourceLocation[6];
			Minecraft mc = Minecraft.getMinecraft();
			for (int i = 0; i < 6; i++) {
				byte[] b = new VFile2(FOLDER, "face_" + i + ".png").getAllBytes();
				if (b == null) {
					return false;
				}
				ImageData img = ImageData.loadImageFile(b);
				if (img == null) {
					return false;
				}
				tex[i] = new DynamicTexture(img);
				loc[i] = mc.getTextureManager().getDynamicTextureLocation("aero_panorama_" + i, tex[i]);
			}
			textures = tex;
			locations = loc;
			return true;
		} catch (Throwable t) {
			AeroClient.LOGGER.warn("Menu background: couldn't load the 360 picture: " + t);
			return false;
		}
	}

	private static void free() {
		if (locations != null) {
			for (ResourceLocation l : locations) {
				Minecraft.getMinecraft().getTextureManager().deleteTexture(l);
			}
		}
		textures = null;
		locations = null;
	}

	/** Draws the picture, slowly turning, over the whole screen. False if there's none (then draw something else). */
	public static boolean draw(int width, int height) {
		if (!load()) {
			return false;
		}
		Minecraft mc = Minecraft.getMinecraft();
		float t = Animation.seconds() * 20.0F; // like Minecraft's title screen timer
		Tessellator tessellator = Tessellator.getInstance();
		WorldRenderer buffer = tessellator.getBuffer();
		GlStateManager.matrixMode(5889);
		GlStateManager.pushMatrix();
		GlStateManager.loadIdentity();
		GlStateManager.gluPerspective(85.0F, (float) mc.displayWidth / Math.max(1, mc.displayHeight), 0.05F, 10.0F);
		GlStateManager.matrixMode(5888);
		GlStateManager.pushMatrix();
		GlStateManager.loadIdentity();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.disableBlend();
		GlStateManager.disableAlpha();
		GlStateManager.disableCull();
		GlStateManager.disableDepth();
		GlStateManager.depthMask(false);
		// the camera: looking a little down, slowly turning (GL: forward is -Z, up is +Y, right is +X)
		GlStateManager.rotate(MathHelper.sin(t / 400.0F) * 4.0F + 8.0F, 1.0F, 0.0F, 0.0F);
		GlStateManager.rotate(t * 0.05F, 0.0F, 1.0F, 0.0F);
		for (int j = 0; j < 6; ++j) {
			mc.getTextureManager().bindTexture(locations[j]);
			buffer.begin(7, DefaultVertexFormats.POSITION_TEX_COLOR);
			// each side's corners: top-left, top-right, bottom-right, bottom-left, as the picture was taken
			double[] c = CORNERS[j];
			buffer.pos(c[0], c[1], c[2]).tex(0.0D, 0.0D).color(255, 255, 255, 255).endVertex();
			buffer.pos(c[3], c[4], c[5]).tex(1.0D, 0.0D).color(255, 255, 255, 255).endVertex();
			buffer.pos(c[6], c[7], c[8]).tex(1.0D, 1.0D).color(255, 255, 255, 255).endVertex();
			buffer.pos(c[9], c[10], c[11]).tex(0.0D, 1.0D).color(255, 255, 255, 255).endVertex();
			tessellator.draw();
		}
		GlStateManager.matrixMode(5889);
		GlStateManager.popMatrix();
		GlStateManager.matrixMode(5888);
		GlStateManager.popMatrix();
		GlStateManager.depthMask(true);
		GlStateManager.enableDepth();
		GlStateManager.enableCull();
		GlStateManager.enableAlpha();
		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(RealOpenGLEnums.GL_SRC_ALPHA, RealOpenGLEnums.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
		return true;
	}
}
