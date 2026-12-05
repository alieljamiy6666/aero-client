package net.aeroclient.module.hud;

import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.HudModule;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.gui.FontRenderer;

/**
 * A compass strip at the top of the screen, like in many newer games: the
 * direction you're facing is in the middle, with N, E, S and W (and the
 * in-between directions) sliding past as you turn. The same direction the F3
 * screen shows, just easier to read.
 */
public class CompassBarModule extends HudModule {

	private static final String[] NAMES = { "N", "NE", "E", "SE", "S", "SW", "W", "NW" };
	private static final float HEIGHT = 18.0F;

	private final NumberSetting width = add(new NumberSetting("Width", "How wide the strip is.", 180, 100, 300, 10));
	private final NumberSetting field = add(new NumberSetting("Field of View",
			"How many degrees of the compass fit in the strip.", 180, 90, 270, 15));
	private final BooleanSetting degrees = add(new BooleanSetting("Show Degrees",
			"Show the exact direction in degrees under the marker.", true));

	public CompassBarModule() {
		super("Compass Bar", "A compass strip showing which way you're facing.", 0, Anchor.TOP_CENTER, 0.0F, 0.012F);
	}

	@Override
	protected float getContentWidth() {
		return this.width.get().floatValue();
	}

	@Override
	protected float getContentHeight() {
		return this.degrees.isOn() ? HEIGHT + 9.0F : HEIGHT;
	}

	/** Which way you're facing: 0 is north, 90 east, 180 south, 270 west. */
	private float heading() {
		if (isPreview() || this.mc.player == null) {
			return 205.0F;
		}
		float partial = this.mc.getRenderPartialTicks();
		float yaw = this.mc.player.prevRotationYaw + (this.mc.player.rotationYaw - this.mc.player.prevRotationYaw) * partial;
		float h = (yaw + 180.0F) % 360.0F;
		return h < 0.0F ? h + 360.0F : h;
	}

	@Override
	protected void renderContent(boolean editing) {
		FontRenderer font = this.mc.fontRendererObj;
		float w = this.width.get().floatValue();
		float center = w / 2.0F;
		float heading = heading();
		float perDegree = w / this.field.get().floatValue();
		float half = this.field.get().floatValue() / 2.0F;

		RenderUtil.beginBatch(false);
		// small ticks every 15 degrees, bigger ones on the 8 directions
		for (int d = 0; d < 360; d += 15) {
			float diff = wrap(d - heading);
			if (Math.abs(diff) > half) {
				continue;
			}
			float x = center + diff * perDegree;
			boolean major = d % 45 == 0;
			int alpha = fade(diff, half);
			int color = (alpha << 24) | 0xFFFFFF;
			if (!major) {
				RenderUtil.batchRect(x - 0.5F, HEIGHT - 5.0F, x + 0.5F, HEIGHT - 2.0F, (alpha / 2 << 24) | 0xFFFFFF);
			} else if (d % 90 != 0) {
				RenderUtil.batchRect(x - 0.5F, HEIGHT - 4.0F, x + 0.5F, HEIGHT - 1.0F, color);
			}
		}
		// the marker in the middle
		RenderUtil.batchRect(center - 0.5F, 0.0F, center + 0.5F, HEIGHT, Theme.accent);
		RenderUtil.endBatch();

		for (int i = 0; i < 8; i++) {
			float diff = wrap(i * 45.0F - heading);
			if (Math.abs(diff) > half) {
				continue;
			}
			float x = center + diff * perDegree;
			int alpha = fade(diff, half);
			boolean cardinal = i % 2 == 0;
			int base = i == 0 ? Theme.danger : (cardinal ? 0xFFFFFF : 0xB8C2D0);
			int color = (alpha << 24) | (base & 0xFFFFFF);
			String name = NAMES[i];
			float textW = font.getStringWidth(name);
			if (cardinal) {
				font.drawStringWithShadow(name, x - textW / 2.0F, 3.0F, color);
			} else {
				GlStateManager.pushMatrix();
				GlStateManager.translate(x, 5.0F, 0.0F);
				GlStateManager.scale(0.75F, 0.75F, 1.0F);
				font.drawStringWithShadow(name, -textW / 2.0F, 0.0F, color);
				GlStateManager.popMatrix();
			}
		}

		if (this.degrees.isOn()) {
			String text = Math.round(heading) % 360 + "°";
			float textW = font.getStringWidth(text);
			font.drawStringWithShadow(text, center - textW / 2.0F, HEIGHT + 1.0F, Theme.accentLight);
		}
	}

	/** -180 to 180. */
	private static float wrap(float degrees) {
		float d = degrees % 360.0F;
		if (d > 180.0F) {
			d -= 360.0F;
		} else if (d < -180.0F) {
			d += 360.0F;
		}
		return d;
	}

	/** Fully visible in the middle, fading out toward the ends of the strip. */
	private static int fade(float diff, float half) {
		float t = Math.abs(diff) / half;
		return Math.max(24, Math.min(255, (int) ((1.0F - t * t) * 255.0F)));
	}
}
