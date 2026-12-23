package net.minecraft.potion;

import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20): a status effect 1.12 doesn't have, drawn with
 * its 1.20 icon (textures/mob_effect/NAME.png) instead of 1.12's icon sheet.
 */
public class PotionAero extends Potion {
	public final ResourceLocation aeroIcon;

	public PotionAero(String name, boolean bad, int color) {
		super(bad, color);
		this.aeroIcon = new ResourceLocation("textures/mob_effect/" + name + ".png");
		this.setIconIndex(0, 0); // (so it has an icon: drawn from aeroIcon)
	}
}
