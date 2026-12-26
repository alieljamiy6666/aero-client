package net.minecraft.item;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.AeroBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockFlower;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): suspicious stew (made of a bowl, both
 * mushrooms and a flower; found in shipwreck chests). Like mushroom stew, plus
 * the effect of the flower it was made with (kept as 1.20 keeps it:
 * {Effects:[{EffectId:..,EffectDuration:..}]}).
 */
public class ItemSuspiciousStew extends ItemSoup {
	public ItemSuspiciousStew() {
		super(6);
		this.setAlwaysEdible();
	}

	/** Adds an effect to a stew (1.20's SuspiciousStewItem.saveMobEffects). */
	public static void addEffect(ItemStack stack, Potion potion, int duration) {
		NBTTagCompound tag = stack.hasTagCompound() ? stack.getTagCompound() : new NBTTagCompound();
		NBTTagList list = tag.getTagList("Effects", 10);
		NBTTagCompound e = new NBTTagCompound();
		e.setByte("EffectId", (byte) Potion.getIdFromPotion(potion));
		e.setInteger("EffectDuration", duration);
		list.appendTag(e);
		tag.setTag("Effects", list);
		stack.setTagCompound(tag);
	}

	public static List<PotionEffect> effects(ItemStack stack) {
		List<PotionEffect> out = new ArrayList<PotionEffect>();

		if (stack.hasTagCompound() && stack.getTagCompound().hasKey("Effects", 9)) {
			NBTTagList list = stack.getTagCompound().getTagList("Effects", 10);

			for (int i = 0; i < list.tagCount(); ++i) {
				NBTTagCompound e = list.getCompoundTagAt(i);
				int duration = e.hasKey("EffectDuration", 99) ? e.getInteger("EffectDuration") : 160;
				Potion p = Potion.getPotionById(e.getByte("EffectId") & 255);

				if (p != null) {
					out.add(new PotionEffect(p, duration));
				}
			}
		}

		return out;
	}

	public ItemStack onItemUseFinish(ItemStack stack, World worldIn, EntityLivingBase entityLiving) {
		List<PotionEffect> effects = effects(stack);
		ItemStack out = super.onItemUseFinish(stack, worldIn, entityLiving);

		if (!worldIn.isRemote) {
			for (PotionEffect e : effects) {
				entityLiving.addPotionEffect(e);
			}
		}

		return out;
	}

	/**
	 * The effect a flower puts in the stew (1.20's FlowerBlock effects), as {potion, ticks}, or null if
	 * it isn't a flower that can.
	 */
	public static Object[] flowerEffect(ItemStack flower) {
		Item item = flower.getItem();
		Block b = Block.getBlockFromItem(item);

		if (b == Blocks.YELLOW_FLOWER) {
			return new Object[] { MobEffects.SATURATION, 7 };
		} else if (b == Blocks.RED_FLOWER) {
			switch (flower.getMetadata()) {
			case 0:
				return new Object[] { MobEffects.NIGHT_VISION, 100 };
			case 1:
				return new Object[] { MobEffects.SATURATION, 7 };
			case 2:
				return new Object[] { MobEffects.FIRE_RESISTANCE, 80 };
			case 3:
				return new Object[] { MobEffects.BLINDNESS, 160 };
			case 4:
			case 5:
			case 6:
			case 7:
				return new Object[] { MobEffects.WEAKNESS, 180 };
			case 8:
				return new Object[] { MobEffects.REGENERATION, 160 };
			default:
				return null;
			}
		} else if (b == AeroBlocks.CORNFLOWER) {
			return new Object[] { MobEffects.JUMP_BOOST, 120 };
		} else if (b == AeroBlocks.LILY_OF_THE_VALLEY) {
			return new Object[] { MobEffects.POISON, 240 };
		} else if (b == AeroBlocks.TORCHFLOWER) {
			return new Object[] { MobEffects.NIGHT_VISION, 100 };
		} else if (b == net.minecraft.block.AeroBlocks11.WITHER_ROSE) {
			return new Object[] { MobEffects.WITHER, 160 };
		}

		return null;
	}
}
