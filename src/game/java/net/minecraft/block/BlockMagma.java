package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

public class BlockMagma extends Block {
	public BlockMagma() {
		super(Material.ROCK);
		this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
		this.setLightLevel(0.2F);
		this.setTickRandomly(true);
	}

	/**
	 * Get the MapColor for this Block and the given BlockState
	 */
	public MapColor getMapColor(IBlockState state, IBlockAccess p_180659_2_, BlockPos p_180659_3_) {
		return MapColor.NETHERRACK;
	}

	/**
	 * Triggered whenever an entity collides with this block (enters into the block)
	 */
	public void onEntityWalk(World worldIn, BlockPos pos, Entity entityIn) {
		if (!entityIn.isImmuneToFire() && entityIn instanceof EntityLivingBase
				&& !EnchantmentHelper.hasFrostWalkerEnchantment((EntityLivingBase) entityIn)) {
			entityIn.attackEntityFrom(DamageSource.hotFloor, 1.0F);
		}

		super.onEntityWalk(worldIn, pos, entityIn);
	}

	public int getPackedLightmapCoords(IBlockState state, IBlockAccess source, BlockPos pos) {
		return 15728880;
	}

	/**
	 * Aero Client (Minecraft 1.20): water above a magma block no longer boils
	 * away; it fills with a bubble column that drags things down.
	 */
	public void updateTick(World worldIn, BlockPos pos, IBlockState state, EaglercraftRandom rand) {
		BlockBubbleColumn.updateColumn(worldIn, pos.up(), state);
	}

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

	public boolean canEntitySpawn(IBlockState state, Entity entityIn) {
		return entityIn.isImmuneToFire();
	}
}
