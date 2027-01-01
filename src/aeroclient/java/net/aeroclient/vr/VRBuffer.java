package net.aeroclient.vr;

import static net.lax1dude.eaglercraft.internal.PlatformOpenGL.*;
import static net.lax1dude.eaglercraft.opengl.RealOpenGLEnums.*;

import net.lax1dude.eaglercraft.internal.IFramebufferGL;
import net.lax1dude.eaglercraft.internal.IRenderbufferGL;
import net.lax1dude.eaglercraft.internal.buffer.ByteBuffer;
import net.lax1dude.eaglercraft.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.opengl.GlStateManager;

/** A picture the game draws into in VR: one per eye, and one for the menus and HUD. */
final class VRBuffer {

	private static final int FRAMEBUFFER = 0x8D40, RENDERBUFFER = 0x8D41, COLOR_ATTACHMENT0 = 0x8CE0,
			DEPTH_ATTACHMENT = 0x8D00, DEPTH_COMPONENT16 = 0x81A5, DEPTH_COMPONENT24 = 0x81A6;

	IFramebufferGL framebuffer;
	private IRenderbufferGL depth;
	int color = -1;
	int width = -1, height = -1;

	/** Makes it this size (if it isn't) and binds it. */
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

	void destroy() {
		if (this.framebuffer != null) {
			_wglDeleteFramebuffer(this.framebuffer);
			_wglDeleteRenderbuffer(this.depth);
			GlStateManager.deleteTexture(this.color);
			this.framebuffer = null;
			this.depth = null;
			this.color = -1;
			this.width = this.height = -1;
		}
	}
}
