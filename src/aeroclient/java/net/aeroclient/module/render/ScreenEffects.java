package net.aeroclient.module.render;

import static net.lax1dude.eaglercraft.internal.PlatformOpenGL.*;
import static net.lax1dude.eaglercraft.opengl.RealOpenGLEnums.*;

import net.lax1dude.eaglercraft.internal.IFramebufferGL;
import net.lax1dude.eaglercraft.internal.buffer.ByteBuffer;
import net.lax1dude.eaglercraft.opengl.AeroPostEffects;
import net.lax1dude.eaglercraft.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.opengl.GlStateManager;

/**
 * Puts the finished picture of the world on the screen through Color Filter,
 * Motion Blur and AeroBlur (the blur behind menus). Render Scale draws the world into an off-screen picture
 * whenever one of these is on, then hands it here instead of copying it
 * straight to the screen.
 */
public final class ScreenEffects {

	private static final int FRAMEBUFFER = 0x8D40, COLOR_ATTACHMENT0 = 0x8CE0;
	private static final float[] IDENTITY = { 1, 0, 0, 0, 1, 0, 0, 0, 1 };

	// the blurred picture so far (Motion Blur)
	private static IFramebufferGL blurFramebuffer = null;
	private static int blurTexture = -1, blurW = -1, blurH = -1;
	private static boolean blurFresh = true;

	// AeroBlur: half-size and two quarter-size pictures
	private static final IFramebufferGL[] menuFb = new IFramebufferGL[3];
	private static final int[] menuTex = { -1, -1, -1 };
	private static int menuW = -1, menuH = -1;

	private ScreenEffects() {
	}

	/** True when the world should be drawn off-screen so effects can be added. */
	public static boolean wanted() {
		return (MotionBlurModule.isActive() || ColorFilterModule.isActive() || MenuBlurModule.wanted())
				&& AeroPostEffects.available();
	}

	/**
	 * Draws the world picture (w by h) over the whole screen with the effects
	 * that are on. The screen's framebuffer and viewport must be bound already.
	 */
	public static void present(int worldTexture, int w, int h, int screenW, int screenH) {
		GlStateManager.disableDepth();
		GlStateManager.depthMask(false);
		GlStateManager.disableCull();
		int source = worldTexture;
		if (MotionBlurModule.isActive()) {
			ensureBlur(w, h);
			_wglBindFramebuffer(FRAMEBUFFER, blurFramebuffer);
			GlStateManager.viewport(0, 0, w, h);
			if (blurFresh) {
				GlStateManager.disableBlend();
				AeroPostEffects.draw(worldTexture, IDENTITY, 0.0F, 0.0F, 0.0F, 1.0F);
				blurFresh = false;
			} else {
				GlStateManager.enableBlend();
				GlStateManager.blendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
				AeroPostEffects.draw(worldTexture, IDENTITY, 0.0F, 0.0F, 0.0F, 1.0F - MotionBlurModule.keep());
			}
			_wglBindFramebuffer(FRAMEBUFFER, null);
			GlStateManager.viewport(0, 0, screenW, screenH);
			source = blurTexture;
		} else if (blurFramebuffer != null) {
			destroyBlur(); // give the memory back when Motion Blur is turned off
		}
		GlStateManager.disableBlend();
		int blurred = -1;
		float blurAmount = 0.0F;
		if (MenuBlurModule.wanted()) {
			blurAmount = MenuBlurModule.amount();
			blurred = menuBlur(source, w, h);
			_wglBindFramebuffer(FRAMEBUFFER, null);
			GlStateManager.viewport(0, 0, screenW, screenH);
		} else if (menuFb[0] != null) {
			destroyMenuBlur(); // the menu closed: give the memory back
		}
		GlStateManager.disableBlend();
		boolean filter = ColorFilterModule.isActive();
		if (filter) {
			ColorFilterModule.update();
		}
		float[] matrix = filter ? ColorFilterModule.matrix() : IDENTITY;
		float offR = filter ? ColorFilterModule.offR() : 0.0F;
		float offG = filter ? ColorFilterModule.offG() : 0.0F;
		float offB = filter ? ColorFilterModule.offB() : 0.0F;
		if (blurred == -1 || blurAmount < 0.999F) {
			AeroPostEffects.draw(source, matrix, offR, offG, offB, 1.0F);
		}
		if (blurred != -1) {
			if (blurAmount < 0.999F) {
				GlStateManager.enableBlend();
				GlStateManager.blendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
			}
			AeroPostEffects.draw(blurred, matrix, offR, offG, offB, blurAmount);
			GlStateManager.disableBlend();
		}
		GlStateManager.enableCull();
		GlStateManager.depthMask(true);
		GlStateManager.enableDepth();
	}

	/** Blurs the picture on small copies and returns the texture of the blurred copy. */
	private static int menuBlur(int source, int w, int h) {
		int hw = Math.max(1, w / 2), hh = Math.max(1, h / 2);
		int qw = Math.max(1, w / 4), qh = Math.max(1, h / 4);
		if (menuFb[0] == null || menuW != w || menuH != h) {
			destroyMenuBlur();
			menuW = w;
			menuH = h;
			int[][] sizes = { { hw, hh }, { qw, qh }, { qw, qh } };
			for (int i = 0; i < 3; i++) {
				menuFb[i] = _wglCreateFramebuffer();
				menuTex[i] = GlStateManager.generateTexture();
				GlStateManager.bindTexture(menuTex[i]);
				_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
				_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
				_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
				_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
				EaglercraftGPU.glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, sizes[i][0], sizes[i][1], 0, GL_RGBA,
						GL_UNSIGNED_BYTE, (ByteBuffer) null);
				_wglBindFramebuffer(FRAMEBUFFER, menuFb[i]);
				_wglFramebufferTexture2D(FRAMEBUFFER, COLOR_ATTACHMENT0, GL_TEXTURE_2D,
						EaglercraftGPU.getNativeTexture(menuTex[i]), 0);
			}
		}
		GlStateManager.disableBlend();
		// shrink to half, then to a quarter (each step averages 2x2 pixels, so nothing flickers)
		_wglBindFramebuffer(FRAMEBUFFER, menuFb[0]);
		GlStateManager.viewport(0, 0, hw, hh);
		AeroPostEffects.draw(source, IDENTITY, 0.0F, 0.0F, 0.0F, 1.0F);
		_wglBindFramebuffer(FRAMEBUFFER, menuFb[1]);
		GlStateManager.viewport(0, 0, qw, qh);
		AeroPostEffects.draw(menuTex[0], IDENTITY, 0.0F, 0.0F, 0.0F, 1.0F);
		// blur across, then down, a few times (wider each time)
		int passes = MenuBlurModule.passes();
		for (int i = 0; i < passes; i++) {
			float spread = 1.0F + i * 0.5F;
			_wglBindFramebuffer(FRAMEBUFFER, menuFb[2]);
			AeroPostEffects.drawBlur(menuTex[1], spread / qw, 0.0F);
			_wglBindFramebuffer(FRAMEBUFFER, menuFb[1]);
			AeroPostEffects.drawBlur(menuTex[2], 0.0F, spread / qh);
		}
		return menuTex[1];
	}

	private static void destroyMenuBlur() {
		for (int i = 0; i < 3; i++) {
			if (menuFb[i] != null) {
				_wglDeleteFramebuffer(menuFb[i]);
				GlStateManager.deleteTexture(menuTex[i]);
				menuFb[i] = null;
				menuTex[i] = -1;
			}
		}
		menuW = menuH = -1;
	}

	private static void ensureBlur(int w, int h) {
		if (blurFramebuffer == null) {
			blurFramebuffer = _wglCreateFramebuffer();
			blurTexture = GlStateManager.generateTexture();
			GlStateManager.bindTexture(blurTexture);
			_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
			_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
			_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
			_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
			blurW = blurH = -1;
		}
		if (w != blurW || h != blurH) {
			blurW = w;
			blurH = h;
			GlStateManager.bindTexture(blurTexture);
			EaglercraftGPU.glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, (ByteBuffer) null);
			_wglBindFramebuffer(FRAMEBUFFER, blurFramebuffer);
			_wglFramebufferTexture2D(FRAMEBUFFER, COLOR_ATTACHMENT0, GL_TEXTURE_2D,
					EaglercraftGPU.getNativeTexture(blurTexture), 0);
			_wglBindFramebuffer(FRAMEBUFFER, null);
			blurFresh = true;
		}
	}

	private static void destroyBlur() {
		_wglDeleteFramebuffer(blurFramebuffer);
		GlStateManager.deleteTexture(blurTexture);
		blurFramebuffer = null;
		blurTexture = -1;
		blurW = blurH = -1;
		blurFresh = true;
	}

	/** Called when the world picture wasn't drawn through here for a frame (so the blur starts fresh next time). */
	public static void skipped() {
		blurFresh = true;
	}
}
