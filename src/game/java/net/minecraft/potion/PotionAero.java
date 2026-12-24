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

	/** Bad Omen works every tick (a raid starts when its player is in a village). */
	public boolean isReady(int duration, int amplifier) {
		return this == net.minecraft.init.AeroPotions.BAD_OMEN || super.isReady(duration, amplifier);
	}

	public void performEffect(net.minecraft.entity.EntityLivingBase entityLivingBaseIn, int amplifier) {
		if (this == net.minecraft.init.AeroPotions.BAD_OMEN) {
			if (!entityLivingBaseIn.world.isRemote) {
				net.minecraft.world.AeroRaids.badOmenTick(entityLivingBaseIn);
			}
		} else {
			super.performEffect(entityLivingBaseIn, amplifier);
		}
	}
}
