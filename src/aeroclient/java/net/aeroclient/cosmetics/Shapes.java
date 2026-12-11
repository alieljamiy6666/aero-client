package net.aeroclient.cosmetics;

import net.lax1dude.eaglercraft.opengl.WorldRenderer;

/**
 * Simple shaded boxes for cosmetics drawn without a texture (hats, wings,
 * the pet). Each face gets a fixed brightness, so they look solid without
 * needing light. Coordinates are in the model's units (y points down).
 */
public final class Shapes {

	private Shapes() {
	}

	/** Adds a box to a POSITION_COLOR quads buffer. */
	public static void box(WorldRenderer w, double x0, double y0, double z0, double x1, double y1, double z1, int color,
			float alpha) {
		float r = ((color >> 16) & 255) / 255.0F, g = ((color >> 8) & 255) / 255.0F, b = (color & 255) / 255.0F;
		// top (smaller y is up in model space)
		face(w, r, g, b, alpha, 1.0F, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
		// bottom
		face(w, r, g, b, alpha, 0.5F, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0);
		// north / south
		face(w, r, g, b, alpha, 0.8F, x0, y1, z0, x1, y1, z0, x1, y0, z0, x0, y0, z0);
		face(w, r, g, b, alpha, 0.8F, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
		// west / east
		face(w, r, g, b, alpha, 0.65F, x0, y1, z1, x0, y1, z0, x0, y0, z0, x0, y0, z1);
		face(w, r, g, b, alpha, 0.65F, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
	}

	private static void face(WorldRenderer w, float r, float g, float b, float a, float shade, double ax, double ay,
			double az, double bx, double by, double bz, double cx, double cy, double cz, double dx, double dy, double dz) {
		float sr = r * shade, sg = g * shade, sb = b * shade;
		w.pos(ax, ay, az).color(sr, sg, sb, a).endVertex();
		w.pos(bx, by, bz).color(sr, sg, sb, a).endVertex();
		w.pos(cx, cy, cz).color(sr, sg, sb, a).endVertex();
		w.pos(dx, dy, dz).color(sr, sg, sb, a).endVertex();
	}
}
