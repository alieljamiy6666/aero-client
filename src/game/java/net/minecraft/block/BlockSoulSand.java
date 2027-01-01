package net.minecraft.block;

import javax.annotation.Nullable;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

public class BlockSoulSand extends Block {
	protected static final AxisAlignedBB SOUL_SAND_AABB = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.875D, 1.0D);

	public BlockSoulSand() {
		super(Material.SAND, MapColor.BROWN);
		this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
	}

	@Nullable
	public AxisAlignedBB getCollisionBoundingBox(IBlockState blockState, IBlockAccess worldIn, BlockPos pos) {
		return SOUL_SAND_AABB;
	}

	/**
	 * Called When an Entity Collided with the Block
	 */
	public void onEntityCollidedWithBlock(World worldIn, BlockPos pos, IBlockState state, Entity entityIn) {
		// Aero Client (Minecraft 1.20): Soul Speed boots don't sink in
		if (entityIn instanceof net.minecraft.entity.EntityLivingBase
				&& ((net.minecraft.entity.EntityLivingBase) entityIn).soulSpeedLevel() > 0) {
			return;
		}

		entityIn.motionX *= 0.4D;
		entityIn.motionZ *= 0.4D;
	}

	// Aero Client (Minecraft 1.20): water above soul sand fills with a rising bubble column

	public void onBlockAdded(World worldIn, BlockPos pos, IBlockState state) {
		if (!worldIn.isRemote && BlockBubbleColumn.canExistIn(worldIn.getBlockState(pos.up()))) {
			worldIn.scheduleUpdate(pos, this, 20);
		}
	}

	public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn, BlockPos fromPos) {
		if (!worldIn.isRemote && fromPos.equals(pos.up()) && BlockBubbleColumn.canExistIn(worldIn.getBlockState(fromPos))) {
			worldIn.scheduleUpdate(pos, this, 20);
		}
	}

	public void updateTick(World worldIn, BlockPos pos, IBlockState state, net.lax1dude.eaglercraft.EaglercraftRandom rand) {
		BlockBubbleColumn.updateColumn(worldIn, pos.up(), state);
	}
}
