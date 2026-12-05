package net.aeroclient.module.hud;

import net.aeroclient.util.RenderUtil;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.gui.FontRenderer;

/**
 * A small bar graph for HUD elements (FPS Graph, Ping Graph): a ring of
 * numbers, oldest on the left and newest on the right, with faint guide lines
 * at the values that matter. All bars are one batch, so it's cheap to draw.
 */
final class HudGraph {

	/** Picks a bar's color from its value. */
	interface Colors {
		int of(float value);
	}

	private final float[] values;
	private int next = 0, count = 0;

	HudGraph(int size) {
		this.values = new float[size];
	}

	void add(float value) {
		this.values[this.next] = value;
		this.next = (this.next + 1) % this.values.length;
		this.count = Math.min(this.values.length, this.count + 1);
	}

	void clear() {
		this.next = 0;
		this.count = 0;
	}

	int count() {
		return this.count;
	}

	int size() {
		return this.values.length;
	}

	/** The value {@code age} steps back (0 is the newest). */
	float get(int age) {
		int i = this.next - 1 - age;
		while (i < 0) {
			i += this.values.length;
		}
		return this.values[i];
	}

	float max() {
		float m = 0.0F;
		for (int i = 0; i < this.count; i++) {
			m = Math.max(m, get(i));
		}
		return m;
	}

	float average() {
		if (this.count == 0) {
			return 0.0F;
		}
		float sum = 0.0F;
		for (int i = 0; i < this.count; i++) {
			sum += get(i);
		}
		return sum / this.count;
	}

	/**
	 * Draws the bars in a box at (x, y) of size w by h, scaled so {@code top}
	 * is the full height. {@code guides} are values that get a faint line and
	 * a small label at the left.
	 */
	void draw(FontRenderer font, float x, float y, float w, float h, float top, Colors colors, float[] guides,
			String[] guideLabels) {
		int slots = this.values.length;
		float barW = w / slots;
		RenderUtil.beginBatch(false);
		RenderUtil.batchRect(x, y, x + w, y + h, 0x30000000);
		for (int age = 0; age < this.count; age++) {
			float v = get(age);
			float bh = Math.min(h, Math.max(1.0F, v / top * h));
			float bx = x + w - (age + 1) * barW;
			RenderUtil.batchRect(bx, y + h - bh, bx + Math.max(barW, 0.6F), y + h, colors.of(v));
		}
		for (int i = 0; i < guides.length; i++) {
			float gy = y + h - guides[i] / top * h;
			if (gy > y + 1.0F && gy < y + h) {
				RenderUtil.batchRect(x, gy - 0.25F, x + w, gy + 0.25F, 0x55FFFFFF);
			}
		}
		RenderUtil.endBatch();
		if (guideLabels != null) {
			for (int i = 0; i < guides.length && i < guideLabels.length; i++) {
				float gy = y + h - guides[i] / top * h;
				if (gy > y + 4.0F && gy < y + h - 2.0F) {
					GlStateManager.pushMatrix();
					GlStateManager.translate(x + 1.0F, gy - 2.5F, 0.0F);
					GlStateManager.scale(0.5F, 0.5F, 1.0F);
					font.drawString(guideLabels[i], 0.0F, 0.0F, 0xCCFFFFFF, false);
					GlStateManager.popMatrix();
				}
			}
		}
	}
}
