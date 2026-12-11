package net.aeroclient.module.render;

import net.aeroclient.event.Render3DEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.ColorSetting;
import net.aeroclient.theme.Theme;
import net.lax1dude.eaglercraft.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.math.MathHelper;

/**
 * Shows the edges of the chunk you're standing in (16x16 blocks), like F3+G
 * but cleaner: posts at the corners, a grid on the walls near your height,
 * and the neighbouring chunks' corners in a softer color. Handy for farms,
 * slime chunks and keeping builds inside a chunk.
 */
public class ChunkBordersModule extends Module {

	private final ColorSetting color = add(new ColorSetting("Color", "The color of your chunk's edges.", 0xFF38BDF8, false));
	private final BooleanSetting grid = add(new BooleanSetting("Wall Grid", "Lines across the chunk walls near your height.", true));
	private final BooleanSetting neighbours = add(new BooleanSetting("Nearby Chunks", "Show the corners of the chunks around yours too.", true));

	public ChunkBordersModule() {
		super("Chunk Borders", "Shows the edges of the chunk you're in.", Category.RENDER, 0);
		listen(Render3DEvent.class, e -> draw());
	}

	private void draw() {
		if (this.mc.player == null) {
			return;
		}
		RenderManager rm = this.mc.getRenderManager();
		double vx = rm.viewerPosX, vy = rm.viewerPosY, vz = rm.viewerPosZ;
		int cx = MathHelper.floor(this.mc.player.posX) >> 4 << 4, cz = MathHelper.floor(this.mc.player.posZ) >> 4 << 4;
		int py = MathHelper.floor(this.mc.player.posY);
		int c = this.color.getColor();
		float r = ((c >> 16) & 255) / 255.0F, g = ((c >> 8) & 255) / 255.0F, b = (c & 255) / 255.0F;
		GlStateManager.disableTexture2D();
		GlStateManager.disableLighting();
		GlStateManager.disableFog();
		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		GlStateManager.depthMask(false);
		EaglercraftGPU.glLineWidth(2.0F);
		Tessellator t = Tessellator.getInstance();
		WorldRenderer w = t.getBuffer();
		w.begin(1, DefaultVertexFormats.POSITION_COLOR); // lines
		// your chunk's four corner posts, from bedrock to the build limit
		for (int i = 0; i < 4; i++) {
			double x = cx + ((i & 1) == 0 ? 0 : 16) - vx, z = cz + ((i & 2) == 0 ? 0 : 16) - vz;
			w.pos(x, -vy, z).color(r, g, b, 0.9F).endVertex();
			w.pos(x, 256.0D - vy, z).color(r, g, b, 0.9F).endVertex();
		}
		if (this.grid.isOn()) {
			// rings around the chunk every 2 blocks, fading out 16 blocks above and below you
			for (int y = (py & ~1) - 16; y <= py + 16; y += 2) {
				if (y < 0 || y > 256) {
					continue;
				}
				float a = 0.55F * (1.0F - Math.abs(y - py) / 17.0F);
				double yy = y - vy;
				double x0 = cx - vx, x1 = cx + 16 - vx, z0 = cz - vz, z1 = cz + 16 - vz;
				line(w, x0, yy, z0, x1, yy, z0, r, g, b, a);
				line(w, x1, yy, z0, x1, yy, z1, r, g, b, a);
				line(w, x1, yy, z1, x0, yy, z1, r, g, b, a);
				line(w, x0, yy, z1, x0, yy, z0, r, g, b, a);
			}
			// and posts every 2 blocks along the walls, near your height
			for (int k = 2; k < 16; k += 2) {
				double y0 = py - 16 - vy, y1 = py + 16 - vy;
				line(w, cx + k - vx, y0, cz - vz, cx + k - vx, y1, cz - vz, r, g, b, 0.25F);
				line(w, cx + k - vx, y0, cz + 16 - vz, cx + k - vx, y1, cz + 16 - vz, r, g, b, 0.25F);
				line(w, cx - vx, y0, cz + k - vz, cx - vx, y1, cz + k - vz, r, g, b, 0.25F);
				line(w, cx + 16 - vx, y0, cz + k - vz, cx + 16 - vx, y1, cz + k - vz, r, g, b, 0.25F);
			}
		}
		if (this.neighbours.isOn()) {
			int soft = Theme.mix(0xFFFFFFFF, c, 0.4F);
			float sr = ((soft >> 16) & 255) / 255.0F, sg = ((soft >> 8) & 255) / 255.0F, sb = (soft & 255) / 255.0F;
			for (int dx = -16; dx <= 32; dx += 16) {
				for (int dz = -16; dz <= 32; dz += 16) {
					if ((dx == 0 || dx == 16) && (dz == 0 || dz == 16)) {
						continue; // your own chunk's corners are drawn above
					}
					double x = cx + dx - vx, z = cz + dz - vz;
					line(w, x, py - 32 - vy, z, x, py + 32 - vy, z, sr, sg, sb, 0.35F);
				}
			}
		}
		t.draw();
		EaglercraftGPU.glLineWidth(1.0F);
		GlStateManager.depthMask(true);
		GlStateManager.disableBlend();
		GlStateManager.enableTexture2D();
	}

	private static void line(WorldRenderer w, double x0, double y0, double z0, double x1, double y1, double z1, float r,
			float g, float b, float a) {
		w.pos(x0, y0, z0).color(r, g, b, a).endVertex();
		w.pos(x1, y1, z1).color(r, g, b, a).endVertex();
	}
}
