package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): 1.17's light block. Invisible, with no
 * collision, giving off light of its level (0-15). Only a player holding a
 * light can see it (marker particles in Creative) and point at it, to break it
 * or, as an operator in Creative, to step its level up by using it; any other
 * block placed there replaces it. It holds water, drops nothing and can't be
 * broken in Survival. Got with commands only ({@code /give @p light}, level 15).
 */
public class BlockLight extends Block {
	public static final PropertyInteger LEVEL = PropertyInteger.create("level", 0, 15);

	/** (client) whether the player holds a light in the main hand: then light blocks can be pointed at */
	public static boolean holdingLight;

	public BlockLight() {
		super(Material.STRUCTURE_VOID);
		this.setDefaultState(this.blockState.getBaseState().withProperty(LEVEL, Integer.valueOf(15))
				.withProperty(AeroWaterlogging.WATERLOGGED, Boolean.FALSE));
		this.setBlockUnbreakable();
		this.setResistance(3600000.8F);
		this.disableStats();
		this.translucent = true;
		this.setLightOpacity(0);
	}

	protected BlockStateContainer createBlockState() {
		return AeroWaterlogging.container(this, LEVEL);
	}

	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(LEVEL, Integer.valueOf(meta & 15));
	}

	public int getMetaFromState(IBlockState state) {
		return ((Integer) state.getValue(LEVEL)).intValue();
	}

	public int getLightValue(IBlockState state) {
		return ((Integer) state.getValue(LEVEL)).intValue();
	}

	public EnumBlockRenderType getRenderType(IBlockState state) {
		return EnumBlockRenderType.INVISIBLE;
	}

	public boolean isOpaqueCube(IBlockState state) {
		return false;
	}

	public boolean isFullCube(IBlockState state) {
		return false;
	}

	public boolean isPassable(IBlockAccess worldIn, BlockPos pos) {
		return true;
	}

	public boolean isReplaceable(IBlockAccess worldIn, BlockPos pos) {
		return true;
	}

	public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess worldIn, BlockPos pos) {
		return NULL_AABB;
	}

	/** 1.20's shape: a full block only for someone holding a light. */
	public boolean canCollideCheck(IBlockState state, boolean hitIfLiquid) {
		return holdingLight;
	}

	public float getAmbientOcclusionLightValue(IBlockState state) {
		return 1.0F;
	}

	public BlockFaceShape func_193383_a(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
		return BlockFaceShape.UNDEFINED;
	}

	/** 1.20's LightBlock.use: an operator in Creative steps its level up. */
	public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
			EnumFacing side, float hitX, float hitY, float hitZ) {
		if (!world.isRemote && player.canUseCommandBlock()) {
			world.setBlockState(pos, state.cycleProperty(LEVEL), 2);
		}

		return true;
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return null;
	}

	public int quantityDropped(EaglercraftRandom random) {
		return 0;
	}

	public void dropBlockAsItemWithChance(World worldIn, BlockPos pos, IBlockState state, float chance, int fortune) {
	}

	/** The light item for its level (item damage 15 - level, so a plain light is level 15). */
	public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
		return new ItemStack(this, 1, 15 - ((Integer) state.getValue(LEVEL)).intValue());
	}
}
