package net.aeroclient.module.render;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.ModeSetting;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;

/**
 * Gives the hotbar the Aero look: a rounded, see-through dark bar with the
 * selected slot outlined in blue, sliding smoothly when you switch. The
 * items themselves are drawn by Minecraft as usual.
 */
public class HotbarStyleModule extends Module {

	private static HotbarStyleModule instance;

	private final ModeSetting style = add(new ModeSetting("Style", "How the bar looks.", "Aero", "Aero", "Minimal"));
	private final BooleanSetting slide = add(new BooleanSetting("Smooth Switching",
			"The highlight slides to the new slot instead of jumping.", true));

	private float selectedX = -1.0F;
	private long lastFrame = 0L;

	public HotbarStyleModule() {
		super("Hotbar Style", "A rounded, modern hotbar with a sliding highlight.", Category.RENDER, 0);
		instance = this;
	}

	/**
	 * Draws the hotbar's background instead of Minecraft's picture. {@code offhand}
	 * is -1 for an off-hand slot on the left, 1 on the right, 0 for none.
	 * Returns false when off (then Minecraft draws its own).
	 */
	public static boolean drawBackground(int centerX, int screenH, int selected, int offhand) {
		HotbarStyleModule m = instance;
		if (m == null || !m.isEnabled()) {
			return false;
		}
		boolean minimal = m.style.is("Minimal");
		float left = centerX - 91.0F, top = screenH - 22.0F;
		int panel = minimal ? 0x50000000 : 0xB00C111A;
		if (!minimal) {
			RenderUtil.shadow(left, top, 182.0F, 22.0F, 5.0F, 4.0F, 0x50000000);
		}
		RenderUtil.roundedRect(left, top, 182.0F, 22.0F, 5.0F, panel);
		if (offhand != 0) {
			float ox = offhand < 0 ? left - 29.0F : centerX + 91.0F + 7.0F;
			RenderUtil.roundedRect(ox, top, 22.0F, 22.0F, 5.0F, panel);
		}
		// the highlight, sliding toward the selected slot
		float target = left + 1.0F + selected * 20.0F;
		long now = Minecraft.getSystemTime();
		float dt = m.lastFrame == 0L ? 1.0F : Math.min(1.0F, (now - m.lastFrame) / 60.0F);
		m.lastFrame = now;
		if (m.selectedX < 0.0F || !m.slide.isOn() || Math.abs(m.selectedX - target) > 200.0F) {
			m.selectedX = target;
		} else {
			m.selectedX += (target - m.selectedX) * dt;
		}
		float sx = m.selectedX;
		RenderUtil.roundedRect(sx, top + 1.0F, 20.0F, 20.0F, 4.0F, Theme.withAlpha(Theme.accent, minimal ? 0.19F : 0.25F));
		RenderUtil.roundedOutline(sx, top + 1.0F, 20.0F, 20.0F, 4.0F, 1.0F, Theme.accent);
		GlStateManager.enableTexture2D();
		GlStateManager.enableBlend();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		return true;
	}
}
