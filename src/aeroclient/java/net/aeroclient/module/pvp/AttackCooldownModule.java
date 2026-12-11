package net.aeroclient.module.pvp;

import net.aeroclient.event.Render2DEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.ModeSetting;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.gui.Gui;

/**
 * A cleaner look for the 1.9+ attack cooldown: a thin bar or a ring under
 * the crosshair, a percentage, or nothing at all. The cooldown itself is the
 * same; this only changes how it's drawn.
 */
public class AttackCooldownModule extends Module {

	private static AttackCooldownModule instance;

	private final ModeSetting style = add(new ModeSetting("Style", "How the cooldown is shown.", "Bar", "Bar", "Ring",
			"Percent", "Hidden"));
	private final BooleanSetting fullFlash = add(new BooleanSetting("Ready Flash", "A short flash when you're fully charged.", true));

	private float last = 1.0F;
	private long readyAt;

	public AttackCooldownModule() {
		super("Attack Cooldown Style", "A bar, ring or percent for the attack cooldown. Looks only.", Category.PVP, 0);
		instance = this;
		listen(Render2DEvent.class, e -> draw(e.getWidth(), e.getHeight()));
	}

	/** True if the vanilla cooldown picture should be left out. */
	public static boolean replacesVanilla() {
		return instance != null && instance.isEnabled();
	}

	private void draw(int w, int h) {
		if (this.mc.player == null || this.mc.gameSettings.thirdPersonView != 0 || this.mc.currentScreen != null) {
			return;
		}
		float f = this.mc.player.getCooledAttackStrength(0.0F);
		long now = System.currentTimeMillis();
		if (f >= 1.0F && this.last < 1.0F) {
			this.readyAt = now;
		}
		this.last = f;
		float cx = w / 2.0F, cy = h / 2.0F;
		boolean flashing = this.fullFlash.isOn() && now - this.readyAt < 180L;
		if (f >= 1.0F && !flashing) {
			return;
		}
		int color = flashing ? 0xFFFFFFFF : Theme.accent;
		switch (this.style.get()) {
		case "Bar":
			RenderUtil.roundedRect(cx - 9, cy + 8, 18, 3, 1.5F, 0x90000000);
			RenderUtil.roundedRect(cx - 9, cy + 8, 18 * Math.min(1.0F, f), 3, 1.5F, color);
			break;
		case "Ring": {
			int segments = 24, filled = Math.round(segments * f);
			for (int i = 0; i < segments; i++) {
				double a = Math.PI * 2.0D * i / segments - Math.PI / 2.0D;
				float x = cx + (float) Math.cos(a) * 8.0F, y = cy + (float) Math.sin(a) * 8.0F;
				Gui.drawRect((int) x, (int) y, (int) x + 1, (int) y + 1, i < filled ? color : 0x60000000);
			}
			break;
		}
		case "Percent": {
			String s = Math.round(Math.min(1.0F, f) * 100.0F) + "%";
			GlStateManager.enableBlend();
			this.mc.fontRendererObj.drawStringWithShadow(s, cx - this.mc.fontRendererObj.getStringWidth(s) / 2.0F, cy + 8, color);
			break;
		}
		default:
			break; // Hidden
		}
	}
}
