package net.minecraft.item;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.nbt.NBTTagCompound;

/**
 * Aero Client (Minecraft 1.20): 1.14's leather horse armor. 3 armor points on
 * a horse, dyeable like leather armor (dye in the crafting grid, washed in a
 * water cauldron), its color kept where leather armor keeps it
 * ({@code display.color}). Also the dyeing helpers for every dyeable leather
 * item (leather armor and this).
 */
public class ItemLeatherHorseArmor extends Item {
	/** Leather's own color, when undyed. */
	public static final int DEFAULT_COLOR = 10511680;

	public ItemLeatherHorseArmor() {
		this.setUnlocalizedName("horsearmorleather");
		this.setMaxStackSize(1);
		this.setCreativeTab(CreativeTabs.MISC);
	}

	/** Leather armor or leather horse armor. */
	public static boolean isDyeable(ItemStack stack) {
		Item item = stack.getItem();
		return item instanceof ItemLeatherHorseArmor
				|| item instanceof ItemArmor && ((ItemArmor) item).getArmorMaterial() == ItemArmor.ArmorMaterial.LEATHER;
	}

	public static boolean hasColor(ItemStack stack) {
		NBTTagCompound tag = stack.getTagCompound();
		return tag != null && tag.hasKey("display", 10) && tag.getCompoundTag("display").hasKey("color", 3);
	}

	public static int getColor(ItemStack stack) {
		return hasColor(stack) ? stack.getTagCompound().getCompoundTag("display").getInteger("color") : DEFAULT_COLOR;
	}

	public static void setColor(ItemStack stack, int color) {
		NBTTagCompound tag = stack.getTagCompound();

		if (tag == null) {
			tag = new NBTTagCompound();
			stack.setTagCompound(tag);
		}

		NBTTagCompound display = tag.getCompoundTag("display");

		if (!tag.hasKey("display", 10)) {
			tag.setTag("display", display);
		}

		display.setInteger("color", color);
	}

	public static void removeColor(ItemStack stack) {
		if (hasColor(stack)) {
			stack.getTagCompound().getCompoundTag("display").removeTag("color");
		}
	}
}
