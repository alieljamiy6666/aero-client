package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityAeroFurnace;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the smoker and the blast furnace. One block
 * each with a "lit" property (1.12's furnace swaps between two blocks), light
 * 13 while lit, 1.20's smoke and sounds.
 */
public class BlockAeroFurnace extends BlockContainer {
	public static final PropertyDirection FACING = BlockHorizontal.FACING;
	public static final PropertyBool LIT = PropertyBool.create("lit");
	public final boolean blast;

	public BlockAeroFurnace(boolean blast) {
		super(Material.ROCK, MapColor.STONE);
		this.blast = blast;
		this.setDefaultState(this.blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
				.withProperty(LIT, Boolean.valueOf(false)));
		this.setCreativeTab(CreativeTabs.DECORATIONS);
		this.setHardness(3.5F);
		this.setSoundType(SoundType.STONE);
	}

	protected BlockStateContainer createBlockState() {
		return new BlockStateContainer(this, new IProperty[] { FACING, LIT });
	}

	public IBlockState getStateFromMeta(int meta) {
		EnumFacing f = EnumFacing.getFront(meta & 7);

		if (f.getAxis() == EnumFacing.Axis.Y) {
			f = EnumFacing.NORTH;
		}

		return this.getDefaultState().withProperty(FACING, f).withProperty(LIT, Boolean.valueOf((meta & 8) != 0));
	}

	public int getMetaFromState(IBlockState state) {
		return state.getValue(FACING).getIndex() | (state.getValue(LIT).booleanValue() ? 8 : 0);
	}

	public int getLightValue(IBlockState state) {
		return state.getValue(LIT).booleanValue() ? 13 : 0;
	}

	public IBlockState onBlockPlaced(World worldIn, BlockPos pos, EnumFacing facing, float hitX, float hitY,
			float hitZ, int meta, EntityLivingBase placer) {
		return this.getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
	}

	public TileEntity createNewTileEntity(World worldIn, int meta) {
		return new TileEntityAeroFurnace(this.blast);
	}

	public EnumBlockRenderType getRenderType(IBlockState state) {
		return EnumBlockRenderType.MODEL;
	}

	public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
			EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
		if (!worldIn.isRemote) {
			TileEntity te = worldIn.getTileEntity(pos);

			if (te instanceof TileEntityAeroFurnace) {
				playerIn.displayGUIChest((TileEntityAeroFurnace) te);
				playerIn.addStat(StatList.FURNACE_INTERACTION);
			}
		}

		return true;
	}

	public void onBlockPlacedBy(World worldIn, BlockPos pos, IBlockState state, EntityLivingBase placer,
			ItemStack stack) {
		if (stack.hasDisplayName()) {
			TileEntity te = worldIn.getTileEntity(pos);

			if (te instanceof TileEntityAeroFurnace) {
				((TileEntityAeroFurnace) te).setCustomInventoryName(stack.getDisplayName());
			}
		}
	}

	public void breakBlock(World worldIn, BlockPos pos, IBlockState state) {
		TileEntity te = worldIn.getTileEntity(pos);

		if (te instanceof TileEntityAeroFurnace) {
			InventoryHelper.dropInventoryItems(worldIn, pos, (TileEntityAeroFurnace) te);
			worldIn.updateComparatorOutputLevel(pos, this);
		}

		super.breakBlock(worldIn, pos, state);
	}

	public void randomDisplayTick(IBlockState state, World worldIn, BlockPos pos, EaglercraftRandom rand) {
		if (!state.getValue(LIT).booleanValue()) {
			return;
		}

		double x = pos.getX() + 0.5D, y = pos.getY(), z = pos.getZ() + 0.5D;

		if (rand.nextDouble() < 0.1D) {
			worldIn.playSound(x, y, z, this.blast ? AeroSounds.BLASTFURNACE_FIRE_CRACKLE : AeroSounds.SMOKER_SMOKE,
					SoundCategory.BLOCKS, 1.0F, 1.0F, false);
		}

		if (!this.blast) {
			worldIn.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, x, y + 1.1D, z, 0.0D, 0.0D, 0.0D);
			return;
		}

		EnumFacing f = state.getValue(FACING);
		double h = rand.nextDouble() * 0.6D - 0.3D;
		double dx = f.getAxis() == EnumFacing.Axis.X ? f.getFrontOffsetX() * 0.52D : h;
		double dz = f.getAxis() == EnumFacing.Axis.Z ? f.getFrontOffsetZ() * 0.52D : h;
		worldIn.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, x + dx, y + rand.nextDouble() * 9.0D / 16.0D, z + dz,
				0.0D, 0.0D, 0.0D);
	}

	public boolean hasComparatorInputOverride(IBlockState state) {
		return true;
	}

	public int getComparatorInputOverride(IBlockState blockState, World worldIn, BlockPos pos) {
		return Container.calcRedstone(worldIn.getTileEntity(pos));
	}

	public IBlockState withRotation(IBlockState state, Rotation rot) {
		return state.withProperty(FACING, rot.rotate(state.getValue(FACING)));
	}

	public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
		return state.withRotation(mirrorIn.toRotation(state.getValue(FACING)));
	}
}
