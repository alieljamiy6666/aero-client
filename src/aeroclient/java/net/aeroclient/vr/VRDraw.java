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
			int bowHand = VRBody.bowHand();
			boolean stringHand = bowHand >= 0 && h == 1 - bowHand;
			if (h == bowHand || stringHand) {
				facing(VRBody.bowDirection(), q); // (drawing the bow: the bow and the arrow point where it'll fly)
			}
			VR.quatMatrix(q[0], q[1], q[2], q[3], m);
			GlStateManager.multMatrix(m);
			boolean isMain = h == main;
			EnumHand hand = isMain ? EnumHand.MAIN_HAND : EnumHand.OFF_HAND;
			// a little swing when you attack or mine
			if (p.isSwingInProgress && p.swingingHand == hand) {
				float swing = MathHelper.sin(MathHelper.sqrt(p.getSwingProgress(pt)) * (float) Math.PI);
				GlStateManager.rotate(-swing * 35.0F, 1.0F, 0.0F, 0.0F);
			}
			ItemStack stack = stringHand ? ARROW : p.getHeldItem(hand);
			boolean right = h == 1;
			if (!p.isInvisible()) { // your arm (skin and sleeve) is always there, holding things or not
				GlStateManager.pushMatrix();
				arm(mc, p, right);
				GlStateManager.popMatrix();
				mc.getTextureManager().bindTexture(net.minecraft.client.renderer.texture.TextureMap.LOCATION_BLOCKS_TEXTURE);
			}
			if (!stack.func_190926_b()) {
				GlStateManager.translate(0.0F, -0.07F, 0.04F); // (the handle in your fist)
				GlStateManager.scale(0.75F, 0.75F, 0.75F);
				itemRenderer.renderItemSide(p, stack, right ? ItemCameraTransforms.TransformType.FIRST_PERSON_RIGHT_HAND
						: ItemCameraTransforms.TransformType.FIRST_PERSON_LEFT_HAND, !right);
			}
			GlStateManager.popMatrix();
		}
		GlStateManager.disableRescaleNormal();
		RenderHelper.disableStandardItemLighting();
	}

	private static final ItemStack ARROW = new ItemStack(net.minecraft.init.Items.ARROW);

	/** A rotation (world quaternion) that points forward (-Z) along this direction, level (no roll). */
	static void facing(double[] dir, float[] out) {
		double yaw = Math.atan2(-dir[0], -dir[2]), pitch = Math.atan2(dir[1], Math.sqrt(dir[0] * dir[0] + dir[2] * dir[2]));
		double cy = Math.cos(yaw * 0.5D), sy = Math.sin(yaw * 0.5D), cp = Math.cos(pitch * 0.5D), sp = Math.sin(pitch * 0.5D);
		out[0] = (float) (cy * sp);
		out[1] = (float) (sy * cp);
		out[2] = (float) (-sy * sp);
		out[3] = (float) (cy * cp);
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
			VR.loadCamera(300.0F);
			GlStateManager.pushMatrix();
			GlStateManager.rotate(VR.worldYaw, 0.0F, 1.0F, 0.0F); // (lined up with your room: the aurora is in front of you)
			VRBackground.draw(VR.heightOffset); // (Aero Client's own place around you in the menus)
			GlStateManager.popMatrix();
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
		if (VRPanels.menu) {
			VRKeyboard.place(mc);
		}
		if (world && VR.wristShown && VR.wrist.framebuffer != null) {
			wrist(mc);
		}
		if (world && VR.watchShown && VR.watch.framebuffer != null && net.aeroclient.hud.HudWatch.count > 0) {
			watch(mc);
		}
		if (world) {
			VRContainers.draw(mc); // (a chest or table open in the world, the backpack)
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

	// your forearm, in a controller's space: the arm model runs from the controller back to the elbow (+Z), tilted down
	static final float ARM_TILT = 25.0F, ARM_TOP = 0.05F, ARM_LEN = 0.30F;
	private static final double TILT_C = Math.cos(Math.toRadians(ARM_TILT)), TILT_S = Math.sin(Math.toRadians(ARM_TILT));

	// the hotbar lies along your other forearm (see hotbarFrame); the backpack's place above that hand: a flat panel over
	// the controller, tilted up to face you. Panel space: across (meters, right is +), up (toward the far edge)
	static final float WRIST_W = 0.30F, WRIST_UNITS_W = 244.0F, WRIST_UNITS_H = 72.0F;
	static final float WRIST_H = WRIST_W * WRIST_UNITS_H / WRIST_UNITS_W;
	static final float WRIST_Z = ARM_LEN * 0.5F;
	// the backpack floats above that hand, tilted to face you
	static final float HOTBAR_TILT = 50.0F;
	private static final double HB_Y = 0.075D, HB_Z = 0.01D;
	private static final double HB_S = Math.sin(Math.toRadians(HOTBAR_TILT)), HB_C = Math.cos(Math.toRadians(HOTBAR_TILT));

	/** A point on the hotbar panel (across, up; meters from its middle) in the controller's space. */
	static void hotbarToGrip(double across, double up, double out[]) {
		out[0] = across;
		out[1] = HB_Y + up * HB_S;
		out[2] = HB_Z - up * HB_C;
	}

	/** A point in the controller's space on the hotbar panel: {across, up, distance in front of it}. */
	static void gripToHotbar(double x, double y, double z, double[] out) {
		double dy = y - HB_Y, dz = z - HB_Z;
		out[0] = x;
		out[1] = dy * HB_S - dz * HB_C;
		out[2] = dy * HB_C + dz * HB_S;
	}

	/** Across the arm: the middle of the arm model (a little off the controller's middle; thinner for slim skins). */
	static double armMiddle(int h) {
		Minecraft mc = Minecraft.getMinecraft();
		boolean slim = mc.player != null && "slim".equals(mc.player.getSkinType());
		double off = slim ? 0.0125D : 0.025D;
		return h == 1 ? -off : off;
	}

	/** A point in arm space (across, up, along toward the elbow), in the controller's space. */
	static void armToGrip(double x, double y, double z, double[] out) {
		out[0] = x;
		out[1] = y * TILT_C - z * TILT_S;
		out[2] = y * TILT_S + z * TILT_C;
	}

	/** A point in the controller's space, in arm space. */
	static void gripToArm(double x, double y, double z, double[] out) {
		out[0] = x;
		out[1] = y * TILT_C + z * TILT_S;
		out[2] = -y * TILT_S + z * TILT_C;
	}

	/**
	 * Where the hotbar is on your other forearm (offsets from your feet): its middle, and its right, up and toward-you
	 * directions. It lies along the arm (the same angle as the arm you see), turned around the arm to face your eyes.
	 * False if that controller isn't tracked.
	 */
	static boolean hotbarFrame(double[] c, double[] r, double[] u, double[] n) {
		int h = 1 - VRInput.mainHand();
		int ci = VR.HAND0 + h * VR.HAND_STRIDE;
		if (VR.d[ci] < 0.5F) {
			return false;
		}
		float[] qq = new float[4];
		double[] pos = new double[3], g = new double[3], axis = new double[3], mid = new double[3], head = new double[3];
		VR.offsetAt(ci + VR.H_GRIP, pos);
		VR.worldQuat(ci + VR.H_GRIP + 3, qq);
		armToGrip(0, 0, 1, g); // (along the arm, toward the elbow)
		VR.rotate(qq[0], qq[1], qq[2], qq[3], g[0], g[1], g[2], axis);
		armToGrip(armMiddle(h), 0, WRIST_Z, g); // (the middle of the arm, halfway along it)
		VR.rotate(qq[0], qq[1], qq[2], qq[3], g[0], g[1], g[2], mid);
		for (int i = 0; i < 3; i++) {
			mid[i] += pos[i];
		}
		VR.offsetAt(VR.HEAD, head);
		double vx = head[0] - mid[0], vy = head[1] - mid[1], vz = head[2] - mid[2];
		// lying flat on the side of the arm that faces your eyes most (usually its top), like a sticker on the arm
		double best = -2.0D, half = ARM_TOP;
		Minecraft mc = Minecraft.getMinecraft();
		boolean slim = mc.player != null && "slim".equals(mc.player.getSkinType());
		double[] face = new double[3];
		for (int f = 0; f < 4; f++) {
			double fx = f == 2 ? 1 : f == 3 ? -1 : 0, fy = f == 0 ? 1 : f == 1 ? -1 : 0;
			armToGrip(fx, fy, 0, g);
			VR.rotate(qq[0], qq[1], qq[2], qq[3], g[0], g[1], g[2], face);
			double dot = face[0] * vx + face[1] * vy + face[2] * vz;
			if (dot > best) {
				best = dot;
				n[0] = face[0];
				n[1] = face[1];
				n[2] = face[2];
				half = f < 2 ? ARM_TOP : slim ? 0.0375D : 0.05D;
			}
		}
		double side = h == 0 ? -1.0D : 1.0D; // (the left arm reads from elbow to hand; the right arm the other way)
		r[0] = axis[0] * side;
		r[1] = axis[1] * side;
		r[2] = axis[2] * side;
		u[0] = n[1] * r[2] - n[2] * r[1]; // (toward you x right)
		u[1] = n[2] * r[0] - n[0] * r[2];
		u[2] = n[0] * r[1] - n[1] * r[0];
		double lift = half + 0.004D; // (on the arm's skin, on the side facing you)
		c[0] = mid[0] + n[0] * lift;
		c[1] = mid[1] + n[1] * lift;
		c[2] = mid[2] + n[2] * lift;
		return true;
	}

	/** The hotbar, hearts, food and XP on your other forearm, facing you. No box behind them. */
	private static void wrist(Minecraft mc) {
		double[] c = new double[3], r = new double[3], u = new double[3], n = new double[3];
		if (VR.wrist.color < 0 || VRContainers.backpackOpen() || !hotbarFrame(c, r, u, n)) {
			return; // (or the backpack is open there)
		}
		int sw = mc.scaledResolution.getScaledWidth(), sh = mc.scaledResolution.getScaledHeight();
		double u0 = (sw * 0.5D - WRIST_UNITS_W * 0.5D) / sw, u1 = (sw * 0.5D + WRIST_UNITS_W * 0.5D) / sw;
		double v0 = 0.0D, v1 = WRIST_UNITS_H / sh, hw = WRIST_W * 0.5D, hh = WRIST_H * 0.5D;
		Tessellator t = Tessellator.getInstance();
		WorldRenderer w = t.getWorldRenderer();
		GlStateManager.disableCull();
		GlStateManager.enableTexture2D();
		GlStateManager.bindTexture(VR.wrist.color);
		GlStateManager.blendFunc(RealOpenGLEnums.GL_ONE, RealOpenGLEnums.GL_ONE_MINUS_SRC_ALPHA);
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		w.begin(7, DefaultVertexFormats.POSITION_TEX);
		w.pos(c[0] - r[0] * hw + u[0] * hh, c[1] - r[1] * hw + u[1] * hh, c[2] - r[2] * hw + u[2] * hh).tex(u0, v1).endVertex();
		w.pos(c[0] - r[0] * hw - u[0] * hh, c[1] - r[1] * hw - u[1] * hh, c[2] - r[2] * hw - u[2] * hh).tex(u0, v0).endVertex();
		w.pos(c[0] + r[0] * hw - u[0] * hh, c[1] + r[1] * hw - u[1] * hh, c[2] + r[2] * hw - u[2] * hh).tex(u1, v0).endVertex();
		w.pos(c[0] + r[0] * hw + u[0] * hh, c[1] + r[1] * hw + u[1] * hh, c[2] + r[2] * hw + u[2] * hh).tex(u1, v1).endVertex();
		t.draw();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
	}

	// the watch on your pointing hand's wrist: meters per GUI unit, and the most it may take up
	private static final double WATCH_UNIT = 0.0011D, WATCH_MAX_ALONG = 0.20D, WATCH_MAX_ACROSS = 0.11D;

	/**
	 * The HUD mods (FPS, CPS, TPS...) on a watch on your pointing hand's wrist. It turns to face you and shows when you
	 * look at it (like checking a watch), so it's always easy to read and never in the way.
	 */
	private static void watch(Minecraft mc) {
		float w = net.aeroclient.hud.HudWatch.width, hgt = net.aeroclient.hud.HudWatch.height;
		int h = VRInput.mainHand();
		int c = VR.HAND0 + h * VR.HAND_STRIDE;
		if (w < 1.0F || hgt < 1.0F || VR.d[c] < 0.5F || VR.watch.color < 0) {
			return;
		}
		double k = Math.min(WATCH_UNIT, Math.min(WATCH_MAX_ALONG / w, WATCH_MAX_ACROSS / hgt));
		double hw = w * k * 0.5D, hh = hgt * k * 0.5D;
		// where: just above the back of your wrist
		double[] g = new double[3], pos = new double[3], at = new double[3], head = new double[3], look = new double[3];
		armToGrip(armMiddle(h), ARM_TOP + 0.02D + hh, 0.07D, g);
		VR.worldQuat(c + VR.H_GRIP + 3, q);
		VR.rotate(q[0], q[1], q[2], q[3], g[0], g[1], g[2], at);
		VR.offsetAt(c + VR.H_GRIP, pos);
		at[0] += pos[0];
		at[1] += pos[1];
		at[2] += pos[2];
		VR.offsetAt(VR.HEAD, head);
		VR.directionAt(VR.HEAD + 3, 0, 0, -1, look);
		double nx = head[0] - at[0], ny = head[1] - at[1], nz = head[2] - at[2];
		double dist = Math.sqrt(nx * nx + ny * ny + nz * nz);
		if (dist < 0.05D) {
			return;
		}
		nx /= dist;
		ny /= dist;
		nz /= dist;
		// shows when you look at it (within about 30 degrees), fading out by 45
		double cos = -(nx * look[0] + ny * look[1] + nz * look[2]);
		float alpha = (float) Math.max(0.0D, Math.min(1.0D, (cos - Math.cos(Math.toRadians(45.0D)))
				/ (Math.cos(Math.toRadians(30.0D)) - Math.cos(Math.toRadians(45.0D)))));
		watchAlpha = alpha;
		if (alpha <= 0.01F) {
			return;
		}
		// facing you, level with the world (right = up x toward you, up = toward you x right)
		double rx = nz, rz = -nx, rl = Math.sqrt(rx * rx + rz * rz);
		if (rl < 1e-4D) {
			rx = 1;
			rz = 0;
			rl = 1;
		}
		rx /= rl;
		rz /= rl;
		double ux = ny * rz, uy = nz * rx - nx * rz, uz = -ny * rx; // (toward you x right)
		double ul = Math.sqrt(ux * ux + uy * uy + uz * uz);
		ux /= ul;
		uy /= ul;
		uz /= ul;
		int sw = mc.scaledResolution.getScaledWidth(), sh = mc.scaledResolution.getScaledHeight();
		double u0 = 0.0D, u1 = w / (double) sw, v0 = 1.0D - hgt / (double) sh, v1 = 1.0D;
		Tessellator t = Tessellator.getInstance();
		WorldRenderer wr = t.getWorldRenderer();
		GlStateManager.disableCull();
		GlStateManager.enableTexture2D();
		GlStateManager.bindTexture(VR.watch.color);
		GlStateManager.blendFunc(RealOpenGLEnums.GL_ONE, RealOpenGLEnums.GL_ONE_MINUS_SRC_ALPHA);
		GlStateManager.color(alpha, alpha, alpha, alpha);
		wr.begin(7, DefaultVertexFormats.POSITION_TEX);
		wr.pos(at[0] - rx * hw + ux * hh, at[1] + uy * hh, at[2] - rz * hw + uz * hh).tex(u0, v1).endVertex(); // (top left)
		wr.pos(at[0] - rx * hw - ux * hh, at[1] - uy * hh, at[2] - rz * hw - uz * hh).tex(u0, v0).endVertex();
		wr.pos(at[0] + rx * hw - ux * hh, at[1] - uy * hh, at[2] + rz * hw - uz * hh).tex(u1, v0).endVertex();
		wr.pos(at[0] + rx * hw + ux * hh, at[1] + uy * hh, at[2] + rz * hw + uz * hh).tex(u1, v1).endVertex();
		t.draw();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
	}

	/** Self-test: how much the watch showed last frame (0 hidden, 1 fully). */
	static float watchAlpha;

	/**
	 * A picture lying flat on top of a forearm: centered on the arm, "along" meters from the controller toward the
	 * elbow. It reads left to right when you hold that arm across you (the left arm's elbow is on the left).
	 */
	private static void armPanel(int h, int texture, double along, double hw, double hh, double u0, double u1, double v0,
			double v1) {
		int c = VR.HAND0 + h * VR.HAND_STRIDE;
		if (VR.d[c] < 0.5F || texture < 0) {
			return;
		}
		double[] pos = new double[3];
		VR.offsetAt(c + VR.H_GRIP, pos);
		GlStateManager.pushMatrix();
		GlStateManager.translate((float) pos[0], (float) pos[1], (float) pos[2]);
		VR.worldQuat(c + VR.H_GRIP + 3, q);
		VR.quatMatrix(q[0], q[1], q[2], q[3], m);
		GlStateManager.multMatrix(m);
		GlStateManager.rotate(ARM_TILT, 1.0F, 0.0F, 0.0F); // (along the arm, like the arm is drawn)
		float side = h == 0 ? -1.0F : 1.0F;
		double[] r = { 0, 0, side }, u = { side, 0, 0 };
		double cx = armMiddle(h), cy = ARM_TOP + 0.003D, cz = along;
		Tessellator t = Tessellator.getInstance();
		WorldRenderer w = t.getWorldRenderer();
		GlStateManager.disableCull();
		GlStateManager.enableTexture2D();
		GlStateManager.bindTexture(texture);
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
