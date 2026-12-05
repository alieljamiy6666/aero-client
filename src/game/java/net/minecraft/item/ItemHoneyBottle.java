package net.minecraft.item;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): Honey Bottle, filled from a full beehive or bee
 * nest. Drinking it (2 seconds) gives 6 hunger, cures poison and gives the
 * glass bottle back. Stacks to 16.
 */
public class ItemHoneyBottle extends ItemFood {
	public ItemHoneyBottle() {
		super(6, 0.1F, false);
		this.setMaxStackSize(16);
		this.setCreativeTab(CreativeTabs.FOOD);
	}

	public int getMaxItemUseDuration(ItemStack stack) {
		return 40;
	}

	public EnumAction getItemUseAction(ItemStack stack) {
		return EnumAction.DRINK;
	}

	public ActionResult<ItemStack> onItemRightClick(World worldIn, EntityPlayer playerIn, EnumHand handIn) {
		ItemStack stack = playerIn.getHeldItem(handIn);

		if (playerIn.canEat(false)) {
			playerIn.setActiveHand(handIn);
			return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, stack);
		}

		return new ActionResult<ItemStack>(EnumActionResult.FAIL, stack);
	}

	public ItemStack onItemUseFinish(ItemStack stack, World worldIn, EntityLivingBase entityLiving) {
		super.onItemUseFinish(stack, worldIn, entityLiving);

		if (!worldIn.isRemote) {
			entityLiving.removePotionEffect(MobEffects.POISON);
		}

		if (entityLiving instanceof EntityPlayer && ((EntityPlayer) entityLiving).capabilities.isCreativeMode) {
			stack.func_190917_f(1);
			return stack;
		}

		if (stack.func_190926_b()) {
			return new ItemStack(Items.GLASS_BOTTLE);
		}

		if (entityLiving instanceof EntityPlayer
				&& !((EntityPlayer) entityLiving).inventory.addItemStackToInventory(new ItemStack(Items.GLASS_BOTTLE))) {
			((EntityPlayer) entityLiving).dropItem(new ItemStack(Items.GLASS_BOTTLE), false);
		}

		return stack;
	}
}
