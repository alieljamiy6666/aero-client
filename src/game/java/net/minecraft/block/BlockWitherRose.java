package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.EntityWither;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.init.MobEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the wither rose. It grows on soul sand, soul
 * soil and netherrack as well as dirt, smokes, and withers anything that walks
 * into it (but not the Wither). A mob the Wither kills leaves one behind.
 */
public class BlockWitherRose extends BlockAeroFlower {
	protected boolean canSustainBush(IBlockState state) {
		Block b = state.getBlock();
		return super.canSustainBush(state) || b == Blocks.NETHERRACK || b == Blocks.SOUL_SAND
				|| b == AeroBlocks.SOUL_SOIL;
	}

	public void randomDisplayTick(IBlockState stateIn, World worldIn, BlockPos pos, EaglercraftRandom rand) {
		net.minecraft.util.math.Vec3d off = stateIn.func_191059_e(worldIn, pos);
		double x = pos.getX() + 0.5D + off.xCoord;
		double z = pos.getZ() + 0.5D + off.zCoord;

		for (int i = 0; i < 3; ++i) {
			if (rand.nextBoolean()) {
				worldIn.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, x + rand.nextDouble() / 5.0D,
						pos.getY() + (0.5D - rand.nextDouble()), z + rand.nextDouble() / 5.0D, 0.0D, 0.0D, 0.0D);
			}
		}
	}

	public void onEntityCollidedWithBlock(World worldIn, BlockPos pos, IBlockState state, Entity entityIn) {
		if (!worldIn.isRemote && worldIn.getDifficulty() != EnumDifficulty.PEACEFUL
				&& entityIn instanceof EntityLivingBase && !(entityIn instanceof EntityWither)
				&& !entityIn.isEntityInvulnerable(DamageSource.wither)) {
			((EntityLivingBase) entityIn).addPotionEffect(new PotionEffect(MobEffects.WITHER, 40));
		}
	}

	/** 1.20's LivingEntity.createWitherRose: a mob killed by the Wither leaves a wither rose. */
	public static void onKilledBy(EntityLivingBase dead, Entity killer) {
		World world = dead.world;

		if (world.isRemote || !(killer instanceof EntityWither) || AeroBlocks11.WITHER_ROSE == null) {
			return;
		}

		boolean placed = false;

		if (world.getGameRules().getBoolean("mobGriefing")) {
			BlockPos pos = new BlockPos(dead);

			if (world.isAirBlock(pos) && AeroBlocks11.WITHER_ROSE.canBlockStay(world, pos,
					AeroBlocks11.WITHER_ROSE.getDefaultState())) {
				world.setBlockState(pos, AeroBlocks11.WITHER_ROSE.getDefaultState(), 3);
				placed = true;
			}
		}

		if (!placed) {
			world.spawnEntityInWorld(new EntityItem(world, dead.posX, dead.posY, dead.posZ,
					new ItemStack(AeroBlocks11.WITHER_ROSE)));
		}
	}
}
