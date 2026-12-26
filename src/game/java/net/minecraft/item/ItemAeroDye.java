package net.minecraft.item;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumHand;

/**
 * Aero Client (Minecraft 1.20): the Blue, White, Black and Brown Dye items.
 * In 1.12 those colors are lapis lazuli, bone meal, the ink sac and cocoa
 * beans; 1.20 has separate dyes (made from those, or from cornflowers and
 * lilies of the valley). These work wherever a dye works: crafting, sheep,
 * wolf collars, leather armor, banners, fireworks and shulker boxes (see
 * {@link AeroDyes}).
 */
public class ItemAeroDye extends Item {
	public final EnumDyeColor color;

	public ItemAeroDye(EnumDyeColor color) {
		this.color = color;
		this.setCreativeTab(CreativeTabs.MATERIALS);
	}

	/** Dyes a sheep, like vanilla's dye (1.12's ItemDye). */
	public boolean itemInteractionForEntity(ItemStack stack, EntityPlayer playerIn, EntityLivingBase target,
			EnumHand hand) {
		if (target instanceof EntitySheep) {
			EntitySheep sheep = (EntitySheep) target;

			if (!sheep.getSheared() && sheep.getFleeceColor() != this.color) {
				sheep.setFleeceColor(this.color);
				stack.func_190918_g(1);
			}

			return true;
		}

		return false;
	}
}
