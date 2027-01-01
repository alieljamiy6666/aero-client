package net.minecraft.block;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

public class BlockWall extends Block {
	/**
	 * Aero Client (Minecraft 1.20): cobblestone and mossy cobblestone walls have
	 * 1.20's shape too, with the same properties and rules as BlockAeroWall
	 * (low and tall sides, a post only where 1.20 puts one). Only the variant is
	 * saved, so worlds and servers see the same block as before.
	 */
	public static final PropertyBool UP = BlockAeroWall.UP;
	public static final PropertyEnum<BlockAeroWall.Side> NORTH = BlockAeroWall.NORTH;
	public static final PropertyEnum<BlockAeroWall.Side> EAST = BlockAeroWall.EAST;
	public static final PropertyEnum<BlockAeroWall.Side> SOUTH = BlockAeroWall.SOUTH;
	public static final PropertyEnum<BlockAeroWall.Side> WEST = BlockAeroWall.WEST;
	public static final PropertyEnum<BlockWall.EnumType> VARIANT = PropertyEnum.<BlockWall.EnumType>create("variant",
			BlockWall.EnumType.class);

	public BlockWall(Block modelBlock) {
		super(modelBlock.blockMaterial);
		this.setDefaultState(this.blockState.getBaseState().withProperty(UP, Boolean.valueOf(true))
				.withProperty(NORTH, BlockAeroWall.Side.NONE).withProperty(EAST, BlockAeroWall.Side.NONE)
				.withProperty(SOUTH, BlockAeroWall.Side.NONE).withProperty(WEST, BlockAeroWall.Side.NONE)
				.withProperty(VARIANT, BlockWall.EnumType.NORMAL));
		this.setHardness(modelBlock.blockHardness);
		this.setResistance(modelBlock.blockResistance / 3.0F);
		this.setSoundType(modelBlock.blockSoundType);
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
		return BlockAeroWall.outline(this.getActualState(state, source, pos), 1.0D);
	}

	public void addCollisionBoxToList(IBlockState state, World worldIn, BlockPos pos, AxisAlignedBB entityBox,
			List<AxisAlignedBB> collidingBoxes, @Nullable Entity entityIn, boolean p_185477_7_) {
		if (!p_185477_7_) {
			state = this.getActualState(state, worldIn, pos);
		}

		addCollisionBoxToList(pos, entityBox, collidingBoxes, this.collision(state));
	}

	@Nullable
	public AxisAlignedBB getCollisionBoundingBox(IBlockState blockState, IBlockAccess worldIn, BlockPos pos) {
		return this.collision(this.getActualState(blockState, worldIn, pos));
	}

	/** 1.5 blocks high, like before (mobs can't jump over it). */
	private AxisAlignedBB collision(IBlockState state) {
		AxisAlignedBB b = BlockAeroWall.outline(state, 1.5D);
		return new AxisAlignedBB(b.minX, 0.0D, b.minZ, b.maxX, 1.5D, b.maxZ);
	}

	/**
	 * Gets the localized name of this block. Used for the statistics page.
	 */
	public String getLocalizedName() {
		return I18n.translateToLocal(
				this.getUnlocalizedName() + "." + BlockWall.EnumType.NORMAL.getUnlocalizedName() + ".name");
	}

	public boolean isFullCube(IBlockState state) {
		return false;
	}

	public boolean isPassable(IBlockAccess worldIn, BlockPos pos) {
		return false;
	}

	/**
	 * Used to determine ambient occlusion and culling when rebuilding chunks for
	 * render
	 */
	public boolean isOpaqueCube(IBlockState state) {
		return false;
	}

	protected static boolean func_194143_e(Block p_194143_0_) {
		return Block.func_193382_c(p_194143_0_) || p_194143_0_ == Blocks.BARRIER || p_194143_0_ == Blocks.MELON_BLOCK
				|| p_194143_0_ == Blocks.PUMPKIN || p_194143_0_ == Blocks.LIT_PUMPKIN || p_194143_0_ == AeroBlocks16.PUMPKIN;
	}

	/**
	 * returns a list of blocks with the same ID, but different meta (eg: wood
	 * returns 4 blocks)
	 */
	public void getSubBlocks(CreativeTabs itemIn, NonNullList<ItemStack> tab) {
		for (BlockWall.EnumType blockwall$enumtype : BlockWall.EnumType.values()) {
			tab.add(new ItemStack(this, 1, blockwall$enumtype.getMetadata()));
		}
	}

	/**
	 * Gets the metadata of the item this Block can drop. This method is called when
	 * the block gets destroyed. It returns the metadata of the dropped item based
	 * on the old metadata of the block.
	 */
	public int damageDropped(IBlockState state) {
		return ((BlockWall.EnumType) state.getValue(VARIANT)).getMetadata();
	}

	public boolean shouldSideBeRendered(IBlockState blockState, IBlockAccess blockAccess, BlockPos pos,
			EnumFacing side) {
		return side == EnumFacing.DOWN ? super.shouldSideBeRendered(blockState, blockAccess, pos, side) : true;
	}

	/**
	 * Convert the given metadata into a BlockState for this Block
	 */
	public IBlockState getStateFromMeta(int meta) {
		return this.getDefaultState().withProperty(VARIANT, BlockWall.EnumType.byMetadata(meta));
	}

	/**
	 * Convert the BlockState into the correct metadata value
	 */
	public int getMetaFromState(IBlockState state) {
		return ((BlockWall.EnumType) state.getValue(VARIANT)).getMetadata();
	}

	/**
	 * Get the actual Block state of this Block at the given position. This applies
	 * properties not visible in the metadata, such as fence connections.
	 */
	public IBlockState getActualState(IBlockState state, IBlockAccess worldIn, BlockPos pos) {
		return BlockAeroWall.shape(state, worldIn, pos);
	}

	protected BlockStateContainer createBlockState() {
		return AeroWaterlogging.container(this, UP, NORTH, EAST, WEST, SOUTH, VARIANT);
	}

	public BlockFaceShape func_193383_a(IBlockAccess p_193383_1_, IBlockState p_193383_2_, BlockPos p_193383_3_,
			EnumFacing p_193383_4_) {
		return p_193383_4_ != EnumFacing.UP && p_193383_4_ != EnumFacing.DOWN ? BlockFaceShape.MIDDLE_POLE_THICK
				: BlockFaceShape.CENTER_BIG;
	}

	public static enum EnumType implements IStringSerializable {
		NORMAL(0, "cobblestone", "normal"), MOSSY(1, "mossy_cobblestone", "mossy");

		private static final BlockWall.EnumType[] META_LOOKUP = new BlockWall.EnumType[values().length];
		private final int meta;
		private final String name;
		private final String unlocalizedName;

		private EnumType(int meta, String name, String unlocalizedName) {
			this.meta = meta;
			this.name = name;
			this.unlocalizedName = unlocalizedName;
		}

		public int getMetadata() {
			return this.meta;
		}

		public String toString() {
			return this.name;
		}

		public static BlockWall.EnumType byMetadata(int meta) {
			if (meta < 0 || meta >= META_LOOKUP.length) {
				meta = 0;
			}

			return META_LOOKUP[meta];
		}

		public String getName() {
			return this.name;
		}

		public String getUnlocalizedName() {
			return this.unlocalizedName;
		}

		static {
			for (BlockWall.EnumType blockwall$enumtype : values()) {
				META_LOOKUP[blockwall$enumtype.getMetadata()] = blockwall$enumtype;
			}
		}
	}
}
