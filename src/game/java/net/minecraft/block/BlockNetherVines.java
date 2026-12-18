package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;

/**
 * Aero Client (Minecraft 1.20): weeping vines (crimson, hang down from the
 * ceiling) and twisting vines (warped, grow up from the floor). Both can be
 * climbed. See {@link BlockGrowingPlant}.
 */
public class BlockNetherVines extends BlockGrowingPlant {
	private static final AxisAlignedBB WEEPING_HEAD = new AxisAlignedBB(0.25D, 0.5625D, 0.25D, 0.75D, 1.0D, 0.75D);
	private static final AxisAlignedBB TWISTING_HEAD = new AxisAlignedBB(0.25D, 0.0D, 0.25D, 0.75D, 0.9375D, 0.75D);
	private static final AxisAlignedBB WEEPING_BODY = new AxisAlignedBB(0.0625D, 0.0D, 0.0625D, 0.9375D, 1.0D, 0.9375D);
	private static final AxisAlignedBB TWISTING_BODY = new AxisAlignedBB(0.25D, 0.0D, 0.25D, 0.75D, 1.0D, 0.75D);

	public final boolean twisting;

	public BlockNetherVines(boolean twisting, boolean head) {
		super(head, twisting ? EnumFacing.UP : EnumFacing.DOWN, twisting ? MapColor.CYAN : MapColor.NETHERRACK);
		this.twisting = twisting;
		this.setHardness(0.0F);

		if (head) {
			this.setCreativeTab(CreativeTabs.DECORATIONS);
		}
	}

	protected double growChance() {
		return 0.1D;
	}

	protected double ageChance() {
		return 0.6D;
	}

	protected AxisAlignedBB shape(boolean head) {
		if (this.twisting) {
			return head ? TWISTING_HEAD : TWISTING_BODY;
		}

		return head ? WEEPING_HEAD : WEEPING_BODY;
	}

}
