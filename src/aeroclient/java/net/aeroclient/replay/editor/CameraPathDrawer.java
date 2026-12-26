package net.aeroclient.replay.editor;

import java.util.List;

import net.aeroclient.theme.Theme;
import net.lax1dude.eaglercraft.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.Minecraft;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;

/**
 * Draws the camera's path in the world while the editor is open: a line through every camera keyframe, and at each
 * keyframe a small box with a line showing which way the camera looks there (the picked one is white).
 */
public final class CameraPathDrawer {

	private CameraPathDrawer() {
	}

	public static void draw() {
		if (!ReplayEditor.active() || !ReplayEditor.showPath || !ReplayEditor.shown || ReplayEditor.exporting
				|| ReplayEditor.shotFrames > 0 || net.aeroclient.replay.ReplayViewer.pathDriving()) {
			// (not while the camera rides along the path: you'd only see the line you're on)
			return;
		}
		EditProject p = ReplayEditor.project();
		List<EditProject.Key> keys = p.keys(EditProject.CAMERA);
		if (keys.isEmpty() || !p.on[EditProject.CAMERA]) {
			return;
		}
		RenderManager rm = Minecraft.getMinecraft().getRenderManager();
		double vx = rm.viewerPosX, vy = rm.viewerPosY, vz = rm.viewerPosZ;
		int c = Theme.accent;
		float r = ((c >> 16) & 255) / 255.0F, g = ((c >> 8) & 255) / 255.0F, b = (c & 255) / 255.0F;
		GlStateManager.disableTexture2D();
		GlStateManager.disableLighting();
		GlStateManager.disableFog();
		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		GlStateManager.depthMask(false);
		Tessellator t = Tessellator.getInstance();
		WorldRenderer w = t.getBuffer();
		double[] pts = ReplayEditor.pathPoints();
		if (pts != null) {
			EaglercraftGPU.glLineWidth(3.0F);
			w.begin(3, DefaultVertexFormats.POSITION_COLOR); // one line through every point
			for (int i = 0; i + 2 < pts.length; i += 3) {
				w.pos(pts[i] - vx, pts[i + 1] - vy, pts[i + 2] - vz).color(r, g, b, 0.95F).endVertex();
			}
			t.draw();
		}
		EaglercraftGPU.glLineWidth(2.0F);
		w.begin(1, DefaultVertexFormats.POSITION_COLOR); // lines
		for (EditProject.Key k : keys) {
			boolean picked = k == ReplayEditor.selected;
			float kr = picked ? 1.0F : r, kg = picked ? 1.0F : g, kb = picked ? 1.0F : b;
			double x = k.v[0] - vx, y = k.v[1] - vy, z = k.v[2] - vz, s = 0.18D;
			box(w, x - s, y - s, z - s, x + s, y + s, z + s, kr, kg, kb);
			// which way it looks
			double yaw = Math.toRadians(k.v[3]), pitch = Math.toRadians(k.v[4]);
			double lx = -Math.sin(yaw) * Math.cos(pitch), ly = -Math.sin(pitch), lz = Math.cos(yaw) * Math.cos(pitch);
			w.pos(x, y, z).color(kr, kg, kb, 0.95F).endVertex();
			w.pos(x + lx * 1.2D, y + ly * 1.2D, z + lz * 1.2D).color(kr, kg, kb, 0.95F).endVertex();
		}
		t.draw();
		EaglercraftGPU.glLineWidth(1.0F);
		GlStateManager.depthMask(true);
		GlStateManager.disableBlend();
		GlStateManager.enableTexture2D();
	}

	private static void box(WorldRenderer w, double x0, double y0, double z0, double x1, double y1, double z1, float r, float g,
			float b) {
		double[][] c = { { x0, y0, z0 }, { x1, y0, z0 }, { x1, y0, z1 }, { x0, y0, z1 }, { x0, y1, z0 }, { x1, y1, z0 }, { x1, y1, z1 },
				{ x0, y1, z1 } };
		int[] e = { 0, 1, 1, 2, 2, 3, 3, 0, 4, 5, 5, 6, 6, 7, 7, 4, 0, 4, 1, 5, 2, 6, 3, 7 };
		for (int i : e) {
			w.pos(c[i][0], c[i][1], c[i][2]).color(r, g, b, 0.95F).endVertex();
		}
	}
}
