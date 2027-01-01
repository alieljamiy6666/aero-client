package net.aeroclient.vr;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.RealOpenGLEnums;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;

/**
 * Drawing in VR: what you hold (or your arm) where your controllers are, the floating screen, the pointer, the dark
 * view inside walls, the comfort vignette and a floor grid in the menus.
 */
final class VRDraw {

	private static final float[] m = new float[16], q = new float[4];
	private static float vignette;

	private VRDraw() {
	}

	// ---------------- hands ----------------

	/** Instead of the flat-screen hand: items (or arms) at the controllers. */
	static void hands(Minecraft mc, ItemRenderer itemRenderer, float pt) {
		EntityPlayerSP p = mc.player;
		if (p == null || mc.gameSettings.hideGUI || p.isSpectator() || p.isPlayerSleeping()) {
			return;
		}
		double[] feet = new double[3], pos = new double[3];
		VR.feet(mc, pt, feet);
		int main = VRInput.mainHand();
		RenderHelper.enableStandardItemLighting();
		GlStateManager.enableRescaleNormal();
		for (int h = 0; h < 2; h++) {
			int c = VR.HAND0 + h * VR.HAND_STRIDE;
			if (VR.d[c] < 0.5F) {
				continue;
			}
			VR.offsetAt(c + VR.H_GRIP, pos);
			int light = mc.world.getCombinedLight(new BlockPos(feet[0] + pos[0], feet[1] + pos[1], feet[2] + pos[2]), 0);
			OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, (float) (light & 65535), (float) (light >> 16));
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
			GlStateManager.pushMatrix();
			GlStateManager.translate((float) pos[0], (float) pos[1], (float) pos[2]);
			VR.worldQuat(c + VR.H_GRIP + 3, q);
			VR.quatMatrix(q[0], q[1], q[2], q[3], m);
			GlStateManager.multMatrix(m);
			boolean isMain = h == main;
			EnumHand hand = isMain ? EnumHand.MAIN_HAND : EnumHand.OFF_HAND;
			// a little swing when you attack or mine
			if (p.isSwingInProgress && p.swingingHand == hand) {
				float swing = MathHelper.sin(MathHelper.sqrt(p.getSwingProgress(pt)) * (float) Math.PI);
				GlStateManager.rotate(-swing * 35.0F, 1.0F, 0.0F, 0.0F);
			}
			ItemStack stack = p.getHeldItem(hand);
			boolean right = h == 1;
			if (!stack.func_190926_b()) {
				GlStateManager.translate(0.0F, -0.07F, 0.04F); // (the handle in your fist)
				GlStateManager.scale(0.75F, 0.75F, 0.75F);
				itemRenderer.renderItemSide(p, stack, right ? ItemCameraTransforms.TransformType.FIRST_PERSON_RIGHT_HAND
						: ItemCameraTransforms.TransformType.FIRST_PERSON_LEFT_HAND, !right);
			} else if (!p.isInvisible()) {
				arm(mc, p, right);
			}
			GlStateManager.popMatrix();
		}
		GlStateManager.disableRescaleNormal();
		RenderHelper.disableStandardItemLighting();
	}

	/** Your forearm (skin and sleeve), reaching back and down from your hand toward your elbow. */
	private static void arm(Minecraft mc, AbstractClientPlayer p, boolean right) {
		RenderPlayer render = (RenderPlayer) mc.getRenderManager().<AbstractClientPlayer>getEntityRenderObject(p);
		mc.getTextureManager().bindTexture(p.getLocationSkin());
		float s = 0.4F;
		GlStateManager.rotate(25.0F, 1.0F, 0.0F, 0.0F); // (the elbow is lower than the hand)
		GlStateManager.translate(0.0F, 0.0F, 0.625F * s); // the hand end of the arm at the controller
		GlStateManager.rotate(-90.0F, 1.0F, 0.0F, 0.0F); // the arm reaches forward
		GlStateManager.scale(s, s, s);
		GlStateManager.translate((right ? 5.0F : -5.0F) * 0.0625F, -2.0F * 0.0625F, 0.0F); // (undo the shoulder offset)
		GlStateManager.disableCull();
		if (right) {
			render.renderRightArm(p);
		} else {
			render.renderLeftArm(p);
		}
		GlStateManager.enableCull();
	}

	// ---------------- after the world ----------------

	static void afterWorld(Minecraft mc, float pt, boolean world) {
		float far = Math.max(64.0F, mc.gameSettings.renderDistanceChunks * 32.0F);
		GlStateManager.disableFog();
		GlStateManager.disableLighting();
		GlStateManager.disableAlpha();
		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		if (!world) {
			VR.loadCamera(far);
			floorGrid();
		} else {
			if (VR.eyeInWall(mc, pt)) {
				fullView(0.0F, 0.0F, 0.0F, 1.0F); // (inside a block: you can't look through it)
			}
			float want = VRModule.vignette() && VRInput.stickMoving() ? 1.0F : 0.0F;
			vignette += (want - vignette) * Math.min(1.0F, VR.frameSeconds * 8.0F);
			if (vignette > 0.02F) {
				vignetteRing(vignette);
			}
		}
		VR.loadCamera(far);
		GlStateManager.disableDepth();
		GlStateManager.depthMask(false);
		if (VRPanels.visible && VR.gui.framebuffer != null) {
			panel();
		}
		if (world && VR.wristShown && VR.wrist.framebuffer != null) {
			wrist(mc);
		}
		pointer(mc, pt, world);
		GlStateManager.depthMask(true);
		GlStateManager.enableDepth();
		GlStateManager.enableTexture2D();
		GlStateManager.enableAlpha();
		GlStateManager.disableBlend();
		GlStateManager.enableCull();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
	}

	/** Covers this whole eye's view (for the dark view in walls). */
	private static void fullView(float r, float g, float b, float a) {
		GlStateManager.matrixMode(5889);
		GlStateManager.loadIdentity();
		GlStateManager.matrixMode(5888);
		GlStateManager.loadIdentity();
		GlStateManager.disableDepth();
		GlStateManager.disableTexture2D();
		Tessellator t = Tessellator.getInstance();
		WorldRenderer w = t.getWorldRenderer();
		w.begin(7, DefaultVertexFormats.POSITION_COLOR);
		w.pos(-1, -1, 0).color(r, g, b, a).endVertex();
		w.pos(1, -1, 0).color(r, g, b, a).endVertex();
		w.pos(1, 1, 0).color(r, g, b, a).endVertex();
		w.pos(-1, 1, 0).color(r, g, b, a).endVertex();
		t.draw();
		GlStateManager.enableTexture2D();
		GlStateManager.enableDepth();
	}

	/** Dark edges around your view while the stick moves you (less motion sickness). */
	private static void vignetteRing(float amount) {
		int b = VR.EYE0 + Math.max(0, VR.eye) * VR.EYE_STRIDE + 4;
		float cx = -VR.d[b + 8], cy = -VR.d[b + 9];
		GlStateManager.matrixMode(5889);
		GlStateManager.loadIdentity();
		GlStateManager.matrixMode(5888);
		GlStateManager.loadIdentity();
		GlStateManager.disableDepth();
		GlStateManager.disableTexture2D();
		Tessellator t = Tessellator.getInstance();
		WorldRenderer w = t.getWorldRenderer();
		w.begin(7, DefaultVertexFormats.POSITION_COLOR);
		float inner = 0.95F - amount * 0.35F, outer = 1.9F, a = 0.92F * amount;
		for (int i = 0; i < 40; i++) {
			double a0 = Math.PI * 2.0D * i / 40.0D, a1 = Math.PI * 2.0D * (i + 1) / 40.0D;
			float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
			w.pos(cx + c0 * inner, cy + s0 * inner, 0).color(0.0F, 0.0F, 0.0F, 0.0F).endVertex();
			w.pos(cx + c0 * outer, cy + s0 * outer, 0).color(0.0F, 0.0F, 0.0F, a).endVertex();
			w.pos(cx + c1 * outer, cy + s1 * outer, 0).color(0.0F, 0.0F, 0.0F, a).endVertex();
			w.pos(cx + c1 * inner, cy + s1 * inner, 0).color(0.0F, 0.0F, 0.0F, 0.0F).endVertex();
		}
		t.draw();
		GlStateManager.enableTexture2D();
		GlStateManager.enableDepth();
	}

	/** A faint grid on your room's floor (so the menus don't float in nothing). */
	private static void floorGrid() {
		double[] head = new double[3];
		VR.offsetAt(VR.HEAD, head);
		float y = VR.heightOffset;
		GlStateManager.disableTexture2D();
		Tessellator t = Tessellator.getInstance();
		WorldRenderer w = t.getWorldRenderer();
		w.begin(7, DefaultVertexFormats.POSITION_COLOR);
		int n = 8;
		float cx = (float) Math.floor(head[0]), cz = (float) Math.floor(head[2]), th = 0.005F;
		for (int i = -n; i <= n; i++) {
			float fade = 1.0F - Math.abs(i) / (float) (n + 1);
			float a = 0.22F * fade;
			w.pos(cx + i - th, y, cz - n).color(0.22F, 0.74F, 0.97F, 0.0F).endVertex();
			w.pos(cx + i + th, y, cz - n).color(0.22F, 0.74F, 0.97F, 0.0F).endVertex();
			w.pos(cx + i + th, y, cz).color(0.22F, 0.74F, 0.97F, a).endVertex();
			w.pos(cx + i - th, y, cz).color(0.22F, 0.74F, 0.97F, a).endVertex();
			w.pos(cx + i - th, y, cz).color(0.22F, 0.74F, 0.97F, a).endVertex();
			w.pos(cx + i + th, y, cz).color(0.22F, 0.74F, 0.97F, a).endVertex();
			w.pos(cx + i + th, y, cz + n).color(0.22F, 0.74F, 0.97F, 0.0F).endVertex();
			w.pos(cx + i - th, y, cz + n).color(0.22F, 0.74F, 0.97F, 0.0F).endVertex();
			w.pos(cx - n, y, cz + i - th).color(0.22F, 0.74F, 0.97F, 0.0F).endVertex();
			w.pos(cx - n, y, cz + i + th).color(0.22F, 0.74F, 0.97F, 0.0F).endVertex();
			w.pos(cx, y, cz + i + th).color(0.22F, 0.74F, 0.97F, a).endVertex();
			w.pos(cx, y, cz + i - th).color(0.22F, 0.74F, 0.97F, a).endVertex();
			w.pos(cx, y, cz + i - th).color(0.22F, 0.74F, 0.97F, a).endVertex();
			w.pos(cx, y, cz + i + th).color(0.22F, 0.74F, 0.97F, a).endVertex();
			w.pos(cx + n, y, cz + i + th).color(0.22F, 0.74F, 0.97F, 0.0F).endVertex();
			w.pos(cx + n, y, cz + i - th).color(0.22F, 0.74F, 0.97F, 0.0F).endVertex();
		}
		GlStateManager.disableCull();
		t.draw();
		GlStateManager.enableTexture2D();
	}

	/** The floating screen (menus or HUD), with a thin blue edge around menus. */
	private static void panel() {
		double[] f = new double[3], r = new double[3], u = new double[3];
		VRPanels.basis(f, r, u);
		double hw = VRPanels.width * 0.5D, hh = VRPanels.height * 0.5D;
		double cx = VRPanels.cx, cy = VRPanels.cy, cz = VRPanels.cz;
		Tessellator t = Tessellator.getInstance();
		WorldRenderer w = t.getWorldRenderer();
		GlStateManager.disableCull();
		if (VRPanels.menu) {
			GlStateManager.disableTexture2D();
			GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
			double e = 0.008D;
			w.begin(7, DefaultVertexFormats.POSITION_COLOR);
			quadColor(w, cx, cy, cz, r, u, hw + e, hh + e, f, 0.0015D, 0.22F, 0.74F, 0.97F, 0.55F);
			t.draw();
			GlStateManager.enableTexture2D();
		}
		GlStateManager.bindTexture(VR.gui.color);
		GlStateManager.blendFunc(RealOpenGLEnums.GL_ONE, RealOpenGLEnums.GL_ONE_MINUS_SRC_ALPHA);
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		w.begin(7, DefaultVertexFormats.POSITION_TEX);
		w.pos(cx - r[0] * hw + u[0] * hh, cy - r[1] * hw + u[1] * hh, cz - r[2] * hw + u[2] * hh).tex(0, 1).endVertex();
		w.pos(cx - r[0] * hw - u[0] * hh, cy - r[1] * hw - u[1] * hh, cz - r[2] * hw - u[2] * hh).tex(0, 0).endVertex();
		w.pos(cx + r[0] * hw - u[0] * hh, cy + r[1] * hw - u[1] * hh, cz + r[2] * hw - u[2] * hh).tex(1, 0).endVertex();
		w.pos(cx + r[0] * hw + u[0] * hh, cy + r[1] * hw + u[1] * hh, cz + r[2] * hw + u[2] * hh).tex(1, 1).endVertex();
		t.draw();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
	}

	// the hotbar on your wrist: where it sits on the other hand's forearm (controller space), and how big it is
	static final float WRIST_W = 0.30F, WRIST_UNITS_W = 244.0F, WRIST_UNITS_H = 72.0F;
	static final float WRIST_H = WRIST_W * WRIST_UNITS_H / WRIST_UNITS_W;
	static final float WRIST_Y = 0.045F, WRIST_Z = 0.10F;

	/** The hotbar, hearts, food and XP lying along your other forearm, like a watch (look at your wrist). */
	private static void wrist(Minecraft mc) {
		int h = 1 - VRInput.mainHand();
		int c = VR.HAND0 + h * VR.HAND_STRIDE;
		if (VR.d[c] < 0.5F) {
			return;
		}
		double[] pos = new double[3];
		VR.offsetAt(c + VR.H_GRIP, pos);
		GlStateManager.pushMatrix();
		GlStateManager.translate((float) pos[0], (float) pos[1], (float) pos[2]);
		VR.worldQuat(c + VR.H_GRIP + 3, q);
		VR.quatMatrix(q[0], q[1], q[2], q[3], m);
		GlStateManager.multMatrix(m);
		float side = h == 0 ? -1.0F : 1.0F; // (left arm: reads from elbow to hand; right arm: the mirror)
		double[] r = { 0, 0, side }, u = { side, 0, 0 }, f = { 0, -1, 0 };
		double cx = 0, cy = WRIST_Y, cz = WRIST_Z, hw = WRIST_W * 0.5D, hh = WRIST_H * 0.5D;
		Tessellator t = Tessellator.getInstance();
		WorldRenderer w = t.getWorldRenderer();
		GlStateManager.disableCull();
		GlStateManager.disableTexture2D();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		w.begin(7, DefaultVertexFormats.POSITION_COLOR);
		quadColor(w, cx, cy, cz, r, u, hw + 0.006D, hh + 0.006D, f, 0.002D, 0.04F, 0.06F, 0.10F, 0.35F);
		t.draw();
		GlStateManager.enableTexture2D();
		int sw = mc.scaledResolution.getScaledWidth(), sh = mc.scaledResolution.getScaledHeight();
		double u0 = (sw * 0.5D - WRIST_UNITS_W * 0.5D) / sw, u1 = (sw * 0.5D + WRIST_UNITS_W * 0.5D) / sw;
		double v0 = 0.0D, v1 = WRIST_UNITS_H / sh;
		GlStateManager.bindTexture(VR.wrist.color);
		GlStateManager.blendFunc(RealOpenGLEnums.GL_ONE, RealOpenGLEnums.GL_ONE_MINUS_SRC_ALPHA);
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		w.begin(7, DefaultVertexFormats.POSITION_TEX);
		w.pos(cx - r[0] * hw + u[0] * hh, cy - r[1] * hw + u[1] * hh, cz - r[2] * hw + u[2] * hh).tex(u0, v1).endVertex();
		w.pos(cx - r[0] * hw - u[0] * hh, cy - r[1] * hw - u[1] * hh, cz - r[2] * hw - u[2] * hh).tex(u0, v0).endVertex();
		w.pos(cx + r[0] * hw - u[0] * hh, cy + r[1] * hw - u[1] * hh, cz + r[2] * hw - u[2] * hh).tex(u1, v0).endVertex();
		w.pos(cx + r[0] * hw + u[0] * hh, cy + r[1] * hw + u[1] * hh, cz + r[2] * hw + u[2] * hh).tex(u1, v1).endVertex();
		t.draw();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		GlStateManager.popMatrix();
	}

	/** A flat rectangle (center, half sizes), pushed a little behind along f. */
	private static void quadColor(WorldRenderer w, double cx, double cy, double cz, double[] r, double[] u, double hw,
			double hh, double[] f, double back, float cr, float cg, float cb, float ca) {
		double bx = cx + f[0] * back, by = cy + f[1] * back, bz = cz + f[2] * back;
		w.pos(bx - r[0] * hw + u[0] * hh, by - r[1] * hw + u[1] * hh, bz - r[2] * hw + u[2] * hh).color(cr, cg, cb, ca).endVertex();
		w.pos(bx - r[0] * hw - u[0] * hh, by - r[1] * hw - u[1] * hh, bz - r[2] * hw - u[2] * hh).color(cr, cg, cb, ca).endVertex();
		w.pos(bx + r[0] * hw - u[0] * hh, by + r[1] * hw - u[1] * hh, bz + r[2] * hw - u[2] * hh).color(cr, cg, cb, ca).endVertex();
		w.pos(bx + r[0] * hw + u[0] * hh, by + r[1] * hw + u[1] * hh, bz + r[2] * hw + u[2] * hh).color(cr, cg, cb, ca).endVertex();
	}

	/** The laser in menus, and the aim dot in the game. */
	private static void pointer(Minecraft mc, float pt, boolean world) {
		int c = VR.HAND0 + VRInput.mainHand() * VR.HAND_STRIDE;
		if (VR.d[c] < 0.5F) {
			return;
		}
		double[] o = new double[3], dir = new double[3], eyeR = new double[3], eyeU = new double[3];
		VR.offsetAt(c + VR.H_AIM, o);
		VR.directionAt(c + VR.H_AIM + 3, 0, 0, -1, dir);
		int eb = VR.EYE0 + Math.max(0, VR.eye) * VR.EYE_STRIDE + 23;
		VR.directionAt(eb, 1, 0, 0, eyeR);
		VR.directionAt(eb, 0, 1, 0, eyeU);
		GlStateManager.disableTexture2D();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		Tessellator t = Tessellator.getInstance();
		WorldRenderer w = t.getWorldRenderer();
		if (VRPanels.menu) {
			double len = VRInput.pointing() ? VRInput.pointDistance() : 2.5D;
			w.begin(7, DefaultVertexFormats.POSITION_COLOR);
			beam(w, o, dir, len, eyeR, eyeU, VRInput.pointing() ? 0.6F : 0.25F);
			if (VRInput.pointing()) {
				dot(w, o[0] + dir[0] * len, o[1] + dir[1] * len, o[2] + dir[2] * len, eyeR, eyeU, 0.009D * Math.max(0.6D, len), 1.0F);
			}
			t.draw();
		} else if (world && mc.player != null) {
			double[] feet = new double[3];
			VR.feet(mc, pt, feet);
			RayTraceResult hit = mc.objectMouseOver;
			w.begin(7, DefaultVertexFormats.POSITION_COLOR);
			beam(w, o, dir, 0.6D, eyeR, eyeU, 0.18F);
			if (hit != null && hit.typeOfHit != RayTraceResult.Type.MISS && hit.hitVec != null) {
				double hx = hit.hitVec.xCoord - feet[0], hy = hit.hitVec.yCoord - feet[1], hz = hit.hitVec.zCoord - feet[2];
				double dist = Math.sqrt((hx - o[0]) * (hx - o[0]) + (hy - o[1]) * (hy - o[1]) + (hz - o[2]) * (hz - o[2]));
				dot(w, hx, hy, hz, eyeR, eyeU, 0.007D * Math.max(0.6D, dist), 0.95F);
			}
			t.draw();
		}
		GlStateManager.enableTexture2D();
	}

	private static void beam(WorldRenderer w, double[] o, double[] dir, double len, double[] r, double[] u, float alpha) {
		double th = 0.0025D;
		double ex = o[0] + dir[0] * len, ey = o[1] + dir[1] * len, ez = o[2] + dir[2] * len;
		for (int k = 0; k < 2; k++) {
			double[] s = k == 0 ? r : u;
			w.pos(o[0] - s[0] * th, o[1] - s[1] * th, o[2] - s[2] * th).color(0.22F, 0.74F, 0.97F, alpha).endVertex();
			w.pos(o[0] + s[0] * th, o[1] + s[1] * th, o[2] + s[2] * th).color(0.22F, 0.74F, 0.97F, alpha).endVertex();
			w.pos(ex + s[0] * th, ey + s[1] * th, ez + s[2] * th).color(0.22F, 0.74F, 0.97F, alpha * 0.35F).endVertex();
			w.pos(ex - s[0] * th, ey - s[1] * th, ez - s[2] * th).color(0.22F, 0.74F, 0.97F, alpha * 0.35F).endVertex();
		}
	}

	private static void dot(WorldRenderer w, double x, double y, double z, double[] r, double[] u, double size, float alpha) {
		double s2 = size * 1.5D;
		square(w, x, y, z, r, u, s2, 0.06F, 0.08F, 0.12F, alpha * 0.8F);
		square(w, x, y, z, r, u, size, 1.0F, 1.0F, 1.0F, alpha);
	}

	private static void square(WorldRenderer w, double x, double y, double z, double[] r, double[] u, double s, float cr,
			float cg, float cb, float ca) {
		w.pos(x - r[0] * s + u[0] * s, y - r[1] * s + u[1] * s, z - r[2] * s + u[2] * s).color(cr, cg, cb, ca).endVertex();
		w.pos(x - r[0] * s - u[0] * s, y - r[1] * s - u[1] * s, z - r[2] * s - u[2] * s).color(cr, cg, cb, ca).endVertex();
		w.pos(x + r[0] * s - u[0] * s, y + r[1] * s - u[1] * s, z + r[2] * s - u[2] * s).color(cr, cg, cb, ca).endVertex();
		w.pos(x + r[0] * s + u[0] * s, y + r[1] * s + u[1] * s, z + r[2] * s + u[2] * s).color(cr, cg, cb, ca).endVertex();
	}

	/** (Left-handed players hold their main item in the left controller.) */
	static EnumHandSide sideOf(int hand) {
		return hand == 1 ? EnumHandSide.RIGHT : EnumHandSide.LEFT;
	}
}
