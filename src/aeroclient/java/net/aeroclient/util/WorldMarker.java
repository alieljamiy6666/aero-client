package net.aeroclient.util;

import net.lax1dude.eaglercraft.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;

/**
 * Draws a marker in the world: a beam of light going up from a spot, with a
 * label (its name and how far away it is) that always faces you. Used by
 * Waypoints and Clickable Coordinates. Far-away markers are drawn closer, in
 * the same direction, so they're never past the view distance.
 */
public final class WorldMarker {

	private static final double NEAR = 48.0D;

	private WorldMarker() {
	}

	/** Distance from the player to a block position (centre of the block). */
	public static double distance(Minecraft mc, int x, int y, int z) {
		double dx = x + 0.5D - mc.player.posX, dy = y - mc.player.posY, dz = z + 0.5D - mc.player.posZ;
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	/** Call once before drawing markers this frame. */
	public static void begin() {
		GlStateManager.disableLighting();
		GlStateManager.disableCull();
		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		GlStateManager.depthMask(false);
		GlStateManager.disableDepth();
	}

	/** Call once after drawing markers. */
	public static void end() {
		GlStateManager.enableDepth();
		GlStateManager.depthMask(true);
		GlStateManager.disableBlend();
		GlStateManager.enableCull();
		GlStateManager.enableTexture2D();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
	}

	/**
	 * Draws one marker at a block position. {@code beam} draws the light beam,
	 * {@code label} may be null for no label.
	 */
	public static void draw(Minecraft mc, int x, int y, int z, int color, boolean beam, String label) {
		RenderManager rm = mc.getRenderManager();
		double dx = x + 0.5D - mc.player.posX, dz = z + 0.5D - mc.player.posZ, dy = y - mc.player.posY;
		double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
		double flat = Math.sqrt(dx * dx + dz * dz);
		double k = flat > NEAR ? NEAR / flat : 1.0D;
		double bx = mc.player.posX + dx * k - rm.viewerPosX, bz = mc.player.posZ + dz * k - rm.viewerPosZ;
		float r = ((color >> 16) & 255) / 255.0F, g = ((color >> 8) & 255) / 255.0F, b = (color & 255) / 255.0F;
		Tessellator t = Tessellator.getInstance();
		WorldRenderer wr = t.getBuffer();
		if (beam) {
			float w = 0.15F + 0.012F * (float) Math.min(dist, NEAR); // a little wider far away, so it stays easy to see
			GlStateManager.disableTexture2D();
			wr.begin(7, DefaultVertexFormats.POSITION_COLOR);
			double y0 = -rm.viewerPosY + Math.max(0, y - 40), y1 = -rm.viewerPosY + y + 200;
			// two crossed quads make a beam that looks the same from every side
			wr.pos(bx - w, y0, bz).color(r, g, b, 0.45F).endVertex();
			wr.pos(bx + w, y0, bz).color(r, g, b, 0.45F).endVertex();
			wr.pos(bx + w, y1, bz).color(r, g, b, 0.0F).endVertex();
			wr.pos(bx - w, y1, bz).color(r, g, b, 0.0F).endVertex();
			wr.pos(bx, y0, bz - w).color(r, g, b, 0.45F).endVertex();
			wr.pos(bx, y0, bz + w).color(r, g, b, 0.45F).endVertex();
			wr.pos(bx, y1, bz + w).color(r, g, b, 0.0F).endVertex();
			wr.pos(bx, y1, bz - w).color(r, g, b, 0.0F).endVertex();
			t.draw();
			GlStateManager.enableTexture2D();
		}
		if (label == null) {
			return;
		}
		FontRenderer font = mc.fontRendererObj;
		double ly = (y + 1.5D) - rm.viewerPosY;
		if (k < 1.0D) {
			ly = mc.player.posY + mc.player.getEyeHeight() + dy * k * 0.5D + 1.0D - rm.viewerPosY;
		}
		GlStateManager.pushMatrix();
		GlStateManager.translate((float) bx, (float) ly, (float) bz);
		EaglercraftGPU.glNormal3f(0.0F, 1.0F, 0.0F);
		GlStateManager.rotate(-rm.playerViewY, 0.0F, 1.0F, 0.0F);
		GlStateManager.rotate((mc.gameSettings.thirdPersonView == 2 ? -1 : 1) * rm.playerViewX, 1.0F, 0.0F, 0.0F);
		float s = 0.025F * (float) Math.max(1.0D, Math.min(dist, NEAR) / 5.0D); // about the same size on screen
		GlStateManager.scale(-s, -s, s);
		int tw = font.getStringWidth(label);
		GlStateManager.disableTexture2D();
		wr.begin(7, DefaultVertexFormats.POSITION_COLOR);
		wr.pos(-tw / 2.0D - 3, -2, 0).color(0.04F, 0.06F, 0.09F, 0.7F).endVertex();
		wr.pos(-tw / 2.0D - 3, 9, 0).color(0.04F, 0.06F, 0.09F, 0.7F).endVertex();
		wr.pos(tw / 2.0D + 3, 9, 0).color(0.04F, 0.06F, 0.09F, 0.7F).endVertex();
		wr.pos(tw / 2.0D + 3, -2, 0).color(0.04F, 0.06F, 0.09F, 0.7F).endVertex();
		// a thin bar in the marker's color along the bottom
		wr.pos(-tw / 2.0D - 3, 9, 0).color(r, g, b, 0.9F).endVertex();
		wr.pos(-tw / 2.0D - 3, 10, 0).color(r, g, b, 0.9F).endVertex();
		wr.pos(tw / 2.0D + 3, 10, 0).color(r, g, b, 0.9F).endVertex();
		wr.pos(tw / 2.0D + 3, 9, 0).color(r, g, b, 0.9F).endVertex();
		t.draw();
		GlStateManager.enableTexture2D();
		font.drawString(label, -tw / 2.0F, 0.0F, 0xFFFFFFFF, false);
		GlStateManager.popMatrix();
	}

	/**
	 * Draws just a label that faces you, centered on a spot in the world
	 * (camera-relative: already minus the viewer position). The caller sets up
	 * blending and depth. {@code color} tints the thin bar under the text.
	 */
	public static void label(Minecraft mc, double x, double y, double z, String text, int color, double dist) {
		RenderManager rm = mc.getRenderManager();
		FontRenderer font = mc.fontRendererObj;
		float r = ((color >> 16) & 255) / 255.0F, g = ((color >> 8) & 255) / 255.0F, b = (color & 255) / 255.0F;
		GlStateManager.pushMatrix();
		GlStateManager.translate((float) x, (float) y, (float) z);
		EaglercraftGPU.glNormal3f(0.0F, 1.0F, 0.0F);
		GlStateManager.rotate(-rm.playerViewY, 0.0F, 1.0F, 0.0F);
		GlStateManager.rotate((mc.gameSettings.thirdPersonView == 2 ? -1 : 1) * rm.playerViewX, 1.0F, 0.0F, 0.0F);
		float s = 0.025F * (float) Math.max(1.0D, Math.min(dist, NEAR) / 6.0D);
		GlStateManager.scale(-s, -s, s);
		int tw = font.getStringWidth(text);
		Tessellator t = Tessellator.getInstance();
		WorldRenderer wr = t.getBuffer();
		GlStateManager.disableTexture2D();
		wr.begin(7, DefaultVertexFormats.POSITION_COLOR);
		wr.pos(-tw / 2.0D - 3, -2, 0).color(0.04F, 0.06F, 0.09F, 0.7F).endVertex();
		wr.pos(-tw / 2.0D - 3, 9, 0).color(0.04F, 0.06F, 0.09F, 0.7F).endVertex();
		wr.pos(tw / 2.0D + 3, 9, 0).color(0.04F, 0.06F, 0.09F, 0.7F).endVertex();
		wr.pos(tw / 2.0D + 3, -2, 0).color(0.04F, 0.06F, 0.09F, 0.7F).endVertex();
		wr.pos(-tw / 2.0D - 3, 9, 0).color(r, g, b, 0.9F).endVertex();
		wr.pos(-tw / 2.0D - 3, 10, 0).color(r, g, b, 0.9F).endVertex();
		wr.pos(tw / 2.0D + 3, 10, 0).color(r, g, b, 0.9F).endVertex();
		wr.pos(tw / 2.0D + 3, 9, 0).color(r, g, b, 0.9F).endVertex();
		t.draw();
		GlStateManager.enableTexture2D();
		font.drawString(text, -tw / 2.0F, 0.0F, 0xFFFFFFFF, false);
		GlStateManager.popMatrix();
	}

	/** "123 m", or "1.2 km" when it's far. */
	public static String formatDistance(double d) {
		if (d >= 10000.0D) {
			return Math.round(d / 1000.0D) + " km";
		}
		if (d >= 1000.0D) {
			return (Math.round(d / 100.0D) / 10.0D) + " km";
		}
		return Math.round(d) + " m";
	}
}
