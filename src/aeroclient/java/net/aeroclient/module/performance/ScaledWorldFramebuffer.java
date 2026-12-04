package net.aeroclient.module.performance;

import static net.lax1dude.eaglercraft.internal.PlatformOpenGL.*;
import static net.lax1dude.eaglercraft.opengl.RealOpenGLEnums.*;

import net.lax1dude.eaglercraft.internal.IFramebufferGL;
import net.lax1dude.eaglercraft.internal.IRenderbufferGL;
import net.lax1dude.eaglercraft.internal.buffer.ByteBuffer;
import net.lax1dude.eaglercraft.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.opengl.GlStateManager;

/**
 * An off-screen picture with a depth buffer, the size Render Scale draws the
 * world at. Built the same way as Eaglercraft's GameOverlayFramebuffer, with a
 * 24-bit depth buffer where the browser has one (so far-away blocks don't
 * flicker) and a choice of sharp or smooth stretching.
 */
final class ScaledWorldFramebuffer {

	private static final int FRAMEBUFFER = 0x8D40, RENDERBUFFER = 0x8D41, COLOR_ATTACHMENT0 = 0x8CE0,
			DEPTH_ATTACHMENT = 0x8D00, DEPTH_COMPONENT16 = 0x81A5, DEPTH_COMPONENT24 = 0x81A6;

	private IFramebufferGL framebuffer;
	private IRenderbufferGL depth;
	private int color = -1;
	private int width = -1, height = -1;

	int getTexture() {
		return this.color;
	}

	/** Makes sure it exists at this size and draws into it from now on. */
	void begin(int w, int h) {
		if (this.framebuffer == null) {
			this.framebuffer = _wglCreateFramebuffer();
			this.depth = _wglCreateRenderbuffer();
			this.color = GlStateManager.generateTexture();
			_wglBindFramebuffer(FRAMEBUFFER, this.framebuffer);
			GlStateManager.bindTexture(this.color);
			_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
			_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
			_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
			_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
			_wglFramebufferTexture2D(FRAMEBUFFER, COLOR_ATTACHMENT0, GL_TEXTURE_2D,
					EaglercraftGPU.getNativeTexture(this.color), 0);
			_wglBindRenderbuffer(RENDERBUFFER, this.depth);
			_wglFramebufferRenderbuffer(FRAMEBUFFER, DEPTH_ATTACHMENT, RENDERBUFFER, this.depth);
		}
		if (w != this.width || h != this.height) {
			this.width = w;
			this.height = h;
			GlStateManager.bindTexture(this.color);
			EaglercraftGPU.glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE,
					(ByteBuffer) null);
			_wglBindRenderbuffer(RENDERBUFFER, this.depth);
			_wglRenderbufferStorage(RENDERBUFFER,
					EaglercraftGPU.checkOpenGLESVersion() >= 300 ? DEPTH_COMPONENT24 : DEPTH_COMPONENT16, w, h);
		}
		_wglBindFramebuffer(FRAMEBUFFER, this.framebuffer);
	}

	/** Goes back to drawing on the screen. */
	void end() {
		_wglBindFramebuffer(FRAMEBUFFER, null);
	}

	/** Sharp (each pixel a block) or smooth (blended) stretching. */
	void setSmooth(boolean smooth) {
		GlStateManager.bindTexture(this.color);
		int filter = smooth ? GL_LINEAR : GL_NEAREST;
		_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, filter);
		_wglTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, filter);
	}

	void destroy() {
		if (this.framebuffer != null) {
			_wglDeleteFramebuffer(this.framebuffer);
			_wglDeleteRenderbuffer(this.depth);
			GlStateManager.deleteTexture(this.color);
			this.framebuffer = null;
			this.depth = null;
			this.color = -1;
			this.width = this.height = -1;
			_wglBindFramebuffer(FRAMEBUFFER, null);
		}
	}
}
