package net.minecraft.block;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.AeroItems;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): what cauldrons share. 1.20 has an empty, a
 * water, a lava and a powder snow cauldron; here the empty and water ones are
 * 1.12's cauldron (level 0 and 1-3) and the other two are {@link BlockAeroCauldron}.
 */
public final class AeroCauldrons {
	private AeroCauldrons() {
	}

	/** The used bucket goes back to the player (in Survival). */
	static void giveBucket(EntityPlayer player, EnumHand hand, ItemStack held, ItemStack result) {
		if (player.capabilities.isCreativeMode) {
			return;
		}

		held.func_190918_g(1);

		if (held.func_190926_b()) {
			player.setHeldItem(hand, result);
		} else if (!player.inventory.addItemStackToInventory(result)) {
			player.dropItem(result, false);
		}
	}

	/**
	 * A lava, powder snow or water bucket emptied into any cauldron (1.20: it
	 * replaces what was there). Returns whether the click was used.
	 */
	public static boolean useFilledBucket(World world, BlockPos pos, EntityPlayer player, EnumHand hand, ItemStack held,
			Block current) {
		IBlockState to;
		net.minecraft.util.SoundEvent sound;

		if (held.getItem() == Items.LAVA_BUCKET && current != AeroBlocks11b.LAVA_CAULDRON) {
			to = AeroBlocks11b.LAVA_CAULDRON.getDefaultState();
			sound = SoundEvents.ITEM_BUCKET_EMPTY_LAVA;
		} else if (held.getItem() == AeroItems.POWDER_SNOW_BUCKET
				&& !(current == AeroBlocks11b.POWDER_SNOW_CAULDRON
						&& world.getBlockState(pos).getValue(BlockAeroCauldron.PowderSnow.LEVEL).intValue() == 3)) {
			to = AeroBlocks11b.POWDER_SNOW_CAULDRON.getDefaultState().withProperty(BlockAeroCauldron.PowderSnow.LEVEL, 3);
			sound = AeroSounds.BUCKET_EMPTY_POWDER_SNOW;
		} else if (held.getItem() == Items.WATER_BUCKET && current != Blocks.CAULDRON) {
			to = Blocks.CAULDRON.getDefaultState().withProperty(BlockCauldron.LEVEL, 3);
			sound = SoundEvents.ITEM_BUCKET_EMPTY;
		} else {
			return false;
		}

		if (!world.isRemote) {
			giveBucket(player, hand, held, new ItemStack(Items.BUCKET));
			player.addStat(StatList.CAULDRON_FILLED);
			world.setBlockState(pos, to, 3);
			world.playSound((EntityPlayer) null, pos, sound, SoundCategory.BLOCKS, 1.0F, 1.0F);
		}

		return true;
	}

	/** Whether dripstone dripping this fluid (1 water, 2 lava) can go into this cauldron. */
	public static boolean canReceiveDrip(IBlockState s, int fluid) {
		if (s.getBlock() == Blocks.CAULDRON) {
			int l = s.getValue(BlockCauldron.LEVEL).intValue();
			return fluid == 1 ? l < 3 : l == 0;
		}

		return false;
	}

	/** A cauldron's scheduled tick: a drip from the stalactite above lands in it (1.20's receiveStalactiteDrip). */
	public static void onDripTick(World world, BlockPos pos) {
		IBlockState s = world.getBlockState(pos);
		int fluid = BlockPointedDripstone.dripAboveCauldron(world, pos);

		if (fluid == 0 || !canReceiveDrip(s, fluid)) {
			return;
		}

		if (fluid == 1) {
			world.setBlockState(pos, s.withProperty(BlockCauldron.LEVEL, s.getValue(BlockCauldron.LEVEL).intValue() + 1), 3);
			world.playSound((EntityPlayer) null, pos, AeroSounds.POINTED_DRIPSTONE_DRIP_WATER_INTO_CAULDRON,
					SoundCategory.BLOCKS, 2.0F, world.rand.nextFloat() * 0.1F + 0.9F);
		} else {
			world.setBlockState(pos, AeroBlocks11b.LAVA_CAULDRON.getDefaultState(), 3);
			world.playSound((EntityPlayer) null, pos, AeroSounds.POINTED_DRIPSTONE_DRIP_LAVA_INTO_CAULDRON,
					SoundCategory.BLOCKS, 2.0F, world.rand.nextFloat() * 0.1F + 0.9F);
		}

		world.updateComparatorOutputLevel(pos, world.getBlockState(pos).getBlock());
	}

	/** Whether it's snowing (not raining) on this cauldron. */
	static boolean snowing(World world, BlockPos pos) {
		float t = world.getBiome(pos).getFloatTemperature(pos);
		return world.getBiomeProvider().getTemperatureAtHeight(t, pos.getY()) < 0.15F;
	}
}
