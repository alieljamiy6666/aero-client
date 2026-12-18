package net.minecraft.item;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.block.AeroBlocks;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.passive.EntityStrider;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.stats.StatList;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;

/** Aero Client: small Minecraft 1.20 items (batch 6). */
public final class ItemAero120b {
	private ItemAero120b() {
	}

	/** Glow berries: food (2 hunger), and they plant cave vines on the underside of a block. */
	public static class GlowBerries extends ItemFood {
		public GlowBerries() {
			super(2, 0.1F, false);
			this.setUnlocalizedName("glowBerries");
		}

		public EnumActionResult onItemUse(EntityPlayer player, World worldIn, BlockPos pos, EnumHand hand,
				EnumFacing facing, float hitX, float hitY, float hitZ) {
			if (facing != EnumFacing.DOWN) {
				return EnumActionResult.PASS;
			}

			ItemStack stack = player.getHeldItem(hand);
			BlockPos at = pos.down();

			if (!player.canPlayerEdit(at, facing, stack) || !worldIn.getBlockState(at).getBlock().isReplaceable(worldIn, at)
					|| !AeroBlocks.CAVE_VINES.canPlaceBlockAt(worldIn, at)) {
				return EnumActionResult.PASS;
			}

			IBlockState vine = AeroBlocks.CAVE_VINES.getStateForPlacement(worldIn, at, facing, hitX, hitY, hitZ, 0,
					player);

			if (!worldIn.isRemote) {
				worldIn.setBlockState(at, vine, 3);
				SoundEvent place = AeroBlocks.CAVE_VINES.getSoundType().getPlaceSound();
				worldIn.playSound((EntityPlayer) null, at, place, SoundCategory.BLOCKS, 1.0F, 0.8F);

				if (!player.capabilities.isCreativeMode) {
					stack.func_190918_g(1);
				}
			}

			return EnumActionResult.SUCCESS;
		}
	}

	/** A banner pattern for the snout (1.12 has no loom: craft it with a banner and a dye, it isn't used up). */
	public static class BannerPattern extends Item {
		public final String pattern;

		public BannerPattern(String pattern) {
			this.pattern = pattern;
			this.setMaxStackSize(1);
			this.setCreativeTab(CreativeTabs.MISC);
		}

		public void addInformation(ItemStack stack, @Nullable World playerIn, List<String> tooltip,
				ITooltipFlag advanced) {
			tooltip.add(TextFormatting.GRAY + I18n.translateToLocal("item.bannerPattern." + this.pattern + ".desc"));
		}

		public EnumRarity getRarity(ItemStack stack) {
			return EnumRarity.UNCOMMON;
		}
	}

	/** The warped fungus on a stick: steers a saddled strider, and boosts it (7 uses of 100). */
	public static class WarpedFungusOnAStick extends Item {
		public WarpedFungusOnAStick() {
			this.setCreativeTab(CreativeTabs.TRANSPORTATION);
			this.setMaxStackSize(1);
			this.setMaxDamage(100);
			this.setUnlocalizedName("warpedFungusOnAStick");
		}

		public boolean isFull3D() {
			return true;
		}

		public boolean shouldRotateAroundWhenRendering() {
			return true;
		}

		public ActionResult<ItemStack> onItemRightClick(World worldIn, EntityPlayer player, EnumHand hand) {
			ItemStack stack = player.getHeldItem(hand);

			if (worldIn.isRemote) {
				return new ActionResult<ItemStack>(EnumActionResult.PASS, stack);
			}

			if (player.isRiding() && player.getRidingEntity() instanceof EntityStrider) {
				EntityStrider strider = (EntityStrider) player.getRidingEntity();

				if (stack.getMaxDamage() - stack.getMetadata() >= 7 && strider.boost()) {
					stack.damageItem(7, player);

					if (stack.func_190926_b()) {
						ItemStack rod = new ItemStack(Items.FISHING_ROD);
						rod.setTagCompound(stack.getTagCompound());
						return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, rod);
					}

					return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, stack);
				}
			}

			player.addStat(StatList.getObjectUseStats(this));
			return new ActionResult<ItemStack>(EnumActionResult.PASS, stack);
		}
	}

	/** A music disc (1.12's ItemRecord constructor is protected). */
	public static class Record extends ItemRecord {
		public Record(String name, SoundEvent sound) {
			super(name, sound);
			this.setUnlocalizedName("record");
		}
	}

}
