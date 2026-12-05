package net.aeroclient.module.render;

import static net.lax1dude.eaglercraft.internal.PlatformOpenGL.*;
import static net.lax1dude.eaglercraft.opengl.RealOpenGLEnums.*;

import net.lax1dude.eaglercraft.internal.IFramebufferGL;
import net.lax1dude.eaglercraft.internal.buffer.ByteBuffer;
import net.lax1dude.eaglercraft.opengl.AeroPostEffects;
import net.lax1dude.eaglercraft.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.opengl.GlStateManager;

/**
 * Puts the finished picture of the world on the screen through Color Filter
 * and Motion Blur. Render Scale draws the world into an off-screen picture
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

	private ScreenEffects() {
	}

	/** True when the world should be drawn off-screen so effects can be added. */
	public static boolean wanted() {
		return (MotionBlurModule.isActive() || ColorFilterModule.isActive()) && AeroPostEffects.available();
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
		if (ColorFilterModule.isActive()) {
			ColorFilterModule.update();
			AeroPostEffects.draw(source, ColorFilterModule.matrix(), ColorFilterModule.offR(), ColorFilterModule.offG(),
					ColorFilterModule.offB(), 1.0F);
		} else {
			AeroPostEffects.draw(source, IDENTITY, 0.0F, 0.0F, 0.0F, 1.0F);
		}
		GlStateManager.enableCull();
		GlStateManager.depthMask(true);
		GlStateManager.enableDepth();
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
