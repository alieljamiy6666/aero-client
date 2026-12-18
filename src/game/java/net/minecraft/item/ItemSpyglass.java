package net.minecraft.item;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the Spyglass. Hold right-click to look through
 * it: the view zooms in 10x behind 1.20's round scope, the mouse turns 8 times
 * slower and the player holds it up to their eye. Up to a minute at a time.
 */
public class ItemSpyglass extends Item {
	public static final int USE_DURATION = 1200;

	public ItemSpyglass() {
		this.setMaxStackSize(1);
		this.setCreativeTab(CreativeTabs.TOOLS);
	}

	/** Is this entity looking through a spyglass right now? */
	public static boolean isScoping(EntityLivingBase entity) {
		return entity.isHandActive() && entity.getActiveItemStack().getItem() instanceof ItemSpyglass;
	}

	public int getMaxItemUseDuration(ItemStack stack) {
		return USE_DURATION;
	}

	public EnumAction getItemUseAction(ItemStack stack) {
		return EnumAction.SPYGLASS;
	}

	public ActionResult<ItemStack> onItemRightClick(World worldIn, EntityPlayer playerIn, EnumHand handIn) {
		playerIn.playSound(AeroSounds.SPYGLASS_USE, 1.0F, 1.0F);
		playerIn.setActiveHand(handIn);
		return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, playerIn.getHeldItem(handIn));
	}

	public ItemStack onItemUseFinish(ItemStack stack, World worldIn, EntityLivingBase entityLiving) {
		this.stopUsing(entityLiving);
		return stack;
	}

	public void onPlayerStoppedUsing(ItemStack stack, World worldIn, EntityLivingBase entityLiving, int timeLeft) {
		this.stopUsing(entityLiving);
	}

	private void stopUsing(EntityLivingBase entity) {
		entity.playSound(AeroSounds.SPYGLASS_STOP_USING, 1.0F, 1.0F);
	}
}
