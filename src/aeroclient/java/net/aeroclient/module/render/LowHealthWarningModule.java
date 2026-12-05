package net.aeroclient.module.render;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.util.RenderUtil;
import net.minecraft.client.Minecraft;

/**
 * Glows red at the edges of the screen when your health is low, so you notice
 * in the middle of a fight or while mining. It pulses faster the lower you
 * get. Your own health only.
 */
public class LowHealthWarningModule extends Module {

	private final NumberSetting below = add(new NumberSetting("Below Hearts",
			"Show it at this many hearts or fewer.", 4, 1, 9, 0.5));
	private final BooleanSetting pulse = add(new BooleanSetting("Pulse", "Make the glow pulse.", true));

	private static LowHealthWarningModule instance;
	private float shown = 0.0F; // fades in and out

	public LowHealthWarningModule() {
		super("Low Health Warning", "Red glow at the screen's edges when your health is low.", Category.RENDER, 0);
		instance = this;
	}

	/** Called by the HUD before the hotbar and HUD elements, so the glow sits under them. */
	public static void drawOverlay(int width, int height) {
		if (instance != null && instance.isEnabled()) {
			instance.draw(width, height);
		}
	}

	private void draw(float w, float h) {
		if (this.mc.player == null || this.mc.player.isCreative() || this.mc.player.isSpectator()) {
			this.shown = 0.0F;
			return;
		}
		float health = this.mc.player.getHealth() + this.mc.player.getAbsorptionAmount();
		float limit = this.below.get().floatValue() * 2.0F;
		boolean low = health > 0.0F && health <= limit;
		this.shown += ((low ? 1.0F : 0.0F) - this.shown) * 0.08F;
		if (this.shown < 0.01F) {
			return;
		}
		float danger = low ? 1.0F - Math.max(0.0F, health - 1.0F) / Math.max(1.0F, limit) : 0.0F; // 0 at the limit, ~1 near death
		float strength = 0.35F + 0.4F * danger;
		if (this.pulse.isOn()) {
			float speed = 900.0F - 500.0F * danger;
			float wave = (float) Math.sin(Minecraft.getSystemTime() / speed * Math.PI * 2.0D) * 0.5F + 0.5F;
			strength *= 0.65F + 0.35F * wave;
		}
		int a = Math.round(255.0F * Math.min(1.0F, strength * this.shown));
		int edge = (a << 24) | 0xD01010, clear = 0x00D01010;
		float bw = w * 0.16F, bh = h * 0.2F;
		RenderUtil.beginBatch(false);
		RenderUtil.batchQuad(0, 0, bw, h, edge, clear, clear, edge); // left
		RenderUtil.batchQuad(w - bw, 0, w, h, clear, edge, edge, clear); // right
		RenderUtil.batchQuad(0, 0, w, bh, edge, edge, clear, clear); // top
		RenderUtil.batchQuad(0, h - bh, w, h, clear, clear, edge, edge); // bottom
		RenderUtil.endBatch();
		net.lax1dude.eaglercraft.opengl.GlStateManager.enableBlend(); // the HUD expects blending on
		net.lax1dude.eaglercraft.opengl.GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
	}
}
