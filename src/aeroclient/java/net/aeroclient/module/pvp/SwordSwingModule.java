package net.aeroclient.module.pvp;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.EntityLivingBase;

/**
 * Your swing animation like 1.8: a steady swing speed that Haste and Mining
 * Fatigue don't change, and an optional faster or slower swing. Only how it
 * looks on your screen changes; attacks, the cooldown and damage are the same.
 */
public class SwordSwingModule extends Module {

	private static SwordSwingModule instance;

	private final NumberSetting speed = add(new NumberSetting("Swing Speed", "How quick the swing looks (%).", 100, 50, 200, 10));
	private final BooleanSetting ignoreEffects = add(new BooleanSetting("Ignore Haste & Fatigue",
			"Haste and Mining Fatigue don't change how your swing looks.", true));

	public SwordSwingModule() {
		super("1.8 Sword Swing", "A steady 1.8-style swing animation. Looks only.", Category.PVP, 0);
		instance = this;
	}

	/** How many ticks your own swing takes on screen (vanilla is 6). */
	public static int swingLength(EntityLivingBase entity, int vanilla) {
		if (instance == null || !instance.isEnabled() || entity != Minecraft.getMinecraft().player) {
			return vanilla;
		}
		int base = instance.ignoreEffects.isOn() ? 6 : vanilla;
		return Math.max(2, Math.round(base * 100.0F / instance.speed.getFloat()));
	}
}
