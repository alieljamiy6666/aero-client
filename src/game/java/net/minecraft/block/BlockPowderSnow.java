package net.minecraft.block;

import java.util.List;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): powder snow. You sink into it (slowly, and it
 * breaks a fall), and freeze while in it (see {@code Entity.aeroTicksFrozen}).
 * Leather boots let you walk on top and climb out; rabbits, foxes,
 * silverfish and endermites walk on it too. Burning things put out the fire
 * and melt it. It drops nothing: a bucket takes it.
 */
public class BlockPowderSnow extends Block {
	/** Like snow, but things go into it. */
	public static final Material POWDER_SNOW = new Material(MapColor.SNOW) {
		public boolean blocksMovement() {
			return false;
		}

		public boolean isSolid() {
			return false;
		}
	};
	private static final AxisAlignedBB FALLING = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.9D, 1.0D);

	public BlockPowderSnow() {
		super(POWDER_SNOW);
		this.setHardness(0.25F);
		this.setSoundType(AeroSounds.POWDER_SNOW);
		this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
		this.setLightOpacity(255);
	}

	public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
		return net.minecraft.init.Items.AIR;
	}

	public int quantityDropped(EaglercraftRandom random) {
		return 0;
	}

	/** 1.20's canEntityWalkOnPowderSnow. */
	public static boolean canWalkOn(Entity e) {
		if (e == null) {
			return false;
		}

		net.minecraft.util.ResourceLocation id = net.minecraft.entity.EntityList.func_191301_a(e);
		String n = id == null ? "" : id.getResourcePath();

		if ("rabbit".equals(n) || "endermite".equals(n) || "silverfish".equals(n) || "fox".equals(n)) {
			return true;
		}

		return e instanceof EntityLivingBase
				&& ((EntityLivingBase) e).getItemStackFromSlot(EntityEquipmentSlot.FEET).getItem() == Items.LEATHER_BOOTS;
	}

	public void addCollisionBoxToList(IBlockState state, World worldIn, BlockPos pos, AxisAlignedBB entityBox,
			List<AxisAlignedBB> collidingBoxes, @Nullable Entity entityIn, boolean p_185477_7_) {
		if (entityIn == null) {
			return;
		}

		if (entityIn.fallDistance > 2.5F) {
			addCollisionBoxToList(pos, entityBox, collidingBoxes, FALLING);
			return;
		}

		boolean above = entityIn.getEntityBoundingBox().minY > pos.getY() + 1.0D - 1.0E-5D;

		if (entityIn instanceof EntityFallingBlock || canWalkOn(entityIn) && above && !entityIn.isSneaking()) {
			addCollisionBoxToList(pos, entityBox, collidingBoxes, FULL_BLOCK_AABB);
		}
	}

	@Nullable
	public AxisAlignedBB getCollisionBoundingBox(IBlockState blockState, IBlockAccess worldIn, BlockPos pos) {
		return NULL_AABB;
	}

	/** (So snow layers don't settle on it, and nothing hangs from it.) */
	public net.minecraft.block.state.BlockFaceShape func_193383_a(IBlockAccess worldIn, IBlockState state, BlockPos pos,
			net.minecraft.util.EnumFacing face) {
		return net.minecraft.block.state.BlockFaceShape.UNDEFINED;
	}

	public boolean isPassable(IBlockAccess worldIn, BlockPos pos) {
		return true;
	}

	public void onEntityCollidedWithBlock(World worldIn, BlockPos pos, IBlockState state, Entity entityIn) {
		// (only what has its feet in it: 1.20 checks the block at the entity's feet)
		if (!(entityIn instanceof EntityLivingBase) || new BlockPos(entityIn).equals(pos)) {
			entityIn.aeroMakeStuck(0.9D, 1.5D);

			if (worldIn.isRemote) {
				boolean moved = entityIn.lastTickPosX != entityIn.posX || entityIn.lastTickPosZ != entityIn.posZ;

				if (moved && worldIn.rand.nextBoolean()) {
					worldIn.spawnParticle(EnumParticleTypes.SNOWFLAKE, entityIn.posX, pos.getY() + 1, entityIn.posZ,
							(worldIn.rand.nextFloat() * 2.0F - 1.0F) * 0.083333336F, 0.05D,
							(worldIn.rand.nextFloat() * 2.0F - 1.0F) * 0.083333336F);
				}
			}
		}

		entityIn.aeroInPowderSnow = true;

		if (!worldIn.isRemote) {
			if (entityIn.isBurning() && (entityIn instanceof EntityPlayer || worldIn.getGameRules().getBoolean("mobGriefing"))) {
				worldIn.destroyBlock(pos, false);
			}

			entityIn.extinguish();
		}
	}

	/** No fall damage into powder snow (only the sound of a fall). */
	public void onFallenUpon(World worldIn, BlockPos pos, Entity entityIn, float fallDistance) {
		if (fallDistance >= 4.0F && entityIn instanceof EntityLivingBase) {
			entityIn.playSound(fallDistance < 7.0F ? net.minecraft.init.SoundEvents.ENTITY_GENERIC_SMALL_FALL
					: net.minecraft.init.SoundEvents.ENTITY_GENERIC_BIG_FALL, 1.0F, 1.0F);
		}

		entityIn.fallDistance = 0.0F;
	}
}
