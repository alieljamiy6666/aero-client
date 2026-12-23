package net.minecraft.item;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.BlockGlowLichen;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): glow lichen goes on the face you click, or,
 * used on glow lichen (or grass), adds the face you look at most (1.20's
 * MultifaceBlock placement).
 */
public class ItemGlowLichen extends ItemBlock {
	public ItemGlowLichen(Block block) {
		super(block);
	}

	/** 1.20's getNearestLookingDirections: the 6 directions, the one the player looks at most first. */
	public static List<EnumFacing> lookDirections(EntityPlayer player) {
		Vec3d look = player.getLook(1.0F);
		List<EnumFacing> list = new ArrayList<EnumFacing>();

		for (EnumFacing f : EnumFacing.values()) {
			list.add(f);
		}

		list.sort((a, b) -> Double.compare(dot(look, b), dot(look, a)));
		return list;
	}

	private static double dot(Vec3d v, EnumFacing f) {
		return v.xCoord * f.getFrontOffsetX() + v.yCoord * f.getFrontOffsetY() + v.zCoord * f.getFrontOffsetZ();
	}

	public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand,
			EnumFacing facing, float hitX, float hitY, float hitZ) {
		ItemStack stack = player.getHeldItem(hand);

		if (stack.func_190926_b()) {
			return EnumActionResult.FAIL;
		}

		IBlockState clicked = world.getBlockState(pos);
		List<EnumFacing> tries = new ArrayList<EnumFacing>();
		BlockPos target;

		BlockGlowLichen kind = (BlockGlowLichen) this.block;

		if (clicked.getBlock().getClass() == kind.getClass() || clicked.getBlock().isReplaceable(world, pos)) {
			target = pos;
		} else {
			target = pos.offset(facing);
			tries.add(facing.getOpposite());
		}

		tries.addAll(lookDirections(player));
		IBlockState there = world.getBlockState(target);
		boolean lichen = there.getBlock().getClass() == kind.getClass();

		// (water too: 1.20's glow lichen holds it)
		if (!lichen && !there.getBlock().isReplaceable(world, target) && !there.getMaterial().isReplaceable()
				|| !player.canPlayerEdit(target, facing, stack)) {
			return EnumActionResult.FAIL;
		}

		IBlockState base = lichen ? there : Blocks.AIR.getDefaultState();

		for (EnumFacing f : tries) {
			if (kind.canAddFaceTo(world, base, target, f)) {
				IBlockState next = kind.addFaceTo(base, f);

				if (!world.isRemote) {
					world.setBlockState(target, next, 11);
				}

				SoundType sound = next.getBlock().getSoundType();
				world.playSound(player, target, sound.getPlaceSound(), SoundCategory.BLOCKS,
						(sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);

				if (!player.capabilities.isCreativeMode) {
					stack.func_190918_g(1);
				}

				return EnumActionResult.SUCCESS;
			}
		}

		return EnumActionResult.FAIL;
	}

	/** The server decides where it goes (see {@link #onItemUse}). */
	public boolean canPlaceBlockOnSide(World worldIn, BlockPos pos, EnumFacing side, EntityPlayer player,
			ItemStack stack) {
		return true;
	}
}
