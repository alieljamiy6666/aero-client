package net.minecraft.item;

import java.util.List;
import java.util.function.Function;

import javax.annotation.Nullable;

import net.minecraft.block.AeroWaterlogging;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.passive.AeroBucketable;
import net.minecraft.entity.passive.EntityAxolotl;
import net.minecraft.entity.passive.EntityTropicalFish;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.stats.StatList;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): a bucket of water with a mob in it (1.20's
 * MobBucketItem): the bucket of axolotl and the bucket of tropical fish. Used
 * like a water bucket, it pours out the water with the mob in it (into a
 * block that holds water too). The tropical fish bucket's tooltip names the
 * fish.
 */
public class ItemMobBucket extends Item {
	private final Function<World, EntityLiving> factory;
	private final SoundEvent emptySound;

	public ItemMobBucket(Function<World, EntityLiving> factory, SoundEvent emptySound) {
		this.factory = factory;
		this.emptySound = emptySound;
		this.maxStackSize = 1;
		this.setCreativeTab(CreativeTabs.MISC);
	}

	public ActionResult<ItemStack> onItemRightClick(World worldIn, EntityPlayer playerIn, EnumHand handIn) {
		ItemStack stack = playerIn.getHeldItem(handIn);
		RayTraceResult hit = this.rayTrace(worldIn, playerIn, false);

		if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK) {
			return new ActionResult<ItemStack>(EnumActionResult.PASS, stack);
		}

		BlockPos pos = hit.getBlockPos();

		if (!worldIn.isBlockModifiable(playerIn, pos)) {
			return new ActionResult<ItemStack>(EnumActionResult.FAIL, stack);
		}

		BlockPos at;
		RayTraceResult outline = this.aeroRayTraceOutline(worldIn, playerIn);
		BlockPos wetPos = outline != null && outline.typeOfHit == RayTraceResult.Type.BLOCK
				&& AeroWaterlogging.canHoldWater(worldIn.getBlockState(outline.getBlockPos())) ? outline.getBlockPos() : pos;

		if (playerIn.canPlayerEdit(wetPos, hit.sideHit, stack) && ItemBucket.tryWaterlogQuietly(worldIn, wetPos)) {
			at = wetPos;
		} else {
			boolean replaceable = worldIn.getBlockState(pos).getBlock().isReplaceable(worldIn, pos);
			at = replaceable && hit.sideHit == net.minecraft.util.EnumFacing.UP ? pos : pos.offset(hit.sideHit);

			if (!playerIn.canPlayerEdit(at, hit.sideHit, stack) || !pourWater(worldIn, at)) {
				return new ActionResult<ItemStack>(EnumActionResult.FAIL, stack);
			}
		}

		worldIn.playSound(playerIn, at, this.emptySound, SoundCategory.NEUTRAL, 1.0F, 1.0F);
		this.spawnMob(worldIn, stack, at);
		playerIn.addStat(StatList.getObjectUseStats(this));
		return new ActionResult<ItemStack>(EnumActionResult.SUCCESS,
				playerIn.capabilities.isCreativeMode ? stack : new ItemStack(Items.BUCKET));
	}

	/** Pours the water out at {@code pos} (it boils away in the Nether), like a water bucket. */
	public static boolean pourWater(World world, BlockPos pos) {
		IBlockState state = world.getBlockState(pos);
		Material material = state.getMaterial();
		boolean notSolid = !material.isSolid();
		boolean replaceable = state.getBlock().isReplaceable(world, pos);

		if (!world.isAirBlock(pos) && !notSolid && !replaceable) {
			return false;
		}

		if (world.provider.doesWaterVaporize()) {
			world.playSound((EntityPlayer) null, pos, SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.BLOCKS, 0.5F,
					2.6F + (world.rand.nextFloat() - world.rand.nextFloat()) * 0.8F);

			for (int k = 0; k < 8; ++k) {
				world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, (double) pos.getX() + Math.random(),
						(double) pos.getY() + Math.random(), (double) pos.getZ() + Math.random(), 0.0D, 0.0D, 0.0D);
			}
		} else {
			if (!world.isRemote && (notSolid || replaceable) && !material.isLiquid()) {
				world.destroyBlock(pos, true);
			}

			world.setBlockState(pos, Blocks.FLOWING_WATER.getDefaultState(), 11);
		}

		return true;
	}

	/** 1.20's MobBucketItem.spawn: the mob, as the bucket remembers it (and named like the bucket). */
	public void spawnMob(World world, ItemStack stack, BlockPos pos) {
		if (world.isRemote) {
			return;
		}

		EntityLiving mob = this.factory.apply(world);
		mob.setLocationAndAngles((double) pos.getX() + 0.5D, (double) pos.getY(), (double) pos.getZ() + 0.5D,
				world.rand.nextFloat() * 360.0F, 0.0F);
		mob.rotationYawHead = mob.rotationYaw;
		mob.renderYawOffset = mob.rotationYaw;
		mob.onInitialSpawn(world.getDifficultyForLocation(pos), new EntityAxolotl.BucketSpawn());

		if (stack.hasDisplayName()) {
			mob.setCustomNameTag(stack.getDisplayName());
		}

		NBTTagCompound tag = stack.getTagCompound();
		((AeroBucketable) mob).loadFromBucketTag(tag != null ? tag : new NBTTagCompound());
		((AeroBucketable) mob).setFromBucket(true);
		world.spawnEntityInWorld(mob);
	}

	public SoundEvent getEmptySound() {
		return this.emptySound;
	}

	/** 1.20's dye color name (1.12 calls light gray "silver"). */
	private static String colorName(EnumDyeColor color) {
		return color == EnumDyeColor.SILVER ? "light_gray" : color.getName();
	}

	/** The tropical fish's kind (one of 1.20's 22 names), or its pattern and colors. */
	public void addInformation(ItemStack stack, @Nullable World playerIn, List<String> tooltip, ITooltipFlag advanced) {
		if (this != AeroItems.TROPICAL_FISH_BUCKET) {
			return;
		}

		NBTTagCompound tag = stack.getTagCompound();

		if (tag == null || !tag.hasKey("BucketVariantTag", 3)) {
			return;
		}

		int variant = tag.getInteger("BucketVariantTag");
		String style = TextFormatting.GRAY.toString() + TextFormatting.ITALIC;
		int common = EntityTropicalFish.commonIndex(variant);

		if (common >= 0) {
			tooltip.add(style + I18n.translateToLocal("entity.minecraft.tropical_fish.predefined." + common));
			return;
		}

		tooltip.add(style + I18n.translateToLocal(
				"entity.minecraft.tropical_fish.type." + EntityTropicalFish.PATTERNS[EntityTropicalFish.patternIndex(variant)]));
		String base = I18n.translateToLocal("color.minecraft." + colorName(EntityTropicalFish.baseColor(variant)));
		String pattern = I18n.translateToLocal("color.minecraft." + colorName(EntityTropicalFish.patternColor(variant)));
		tooltip.add(style + (EntityTropicalFish.baseColor(variant) == EntityTropicalFish.patternColor(variant) ? base
				: base + ", " + pattern));
	}
}
