package net.minecraft.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.init.AeroSounds;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the Honey Block. You walk slowly on it (0.4x)
 * and only jump half as high; it takes 80% of fall damage away; you slide
 * slowly down its sides instead of falling; and pistons pull blocks along with
 * it like a slime block (but honey and slime don't stick to each other).
 */
public class BlockHoney extends BlockBreakable {
	/** 1.20's collision shape: a pixel smaller on every side but the bottom. */
	private static final AxisAlignedBB COLLISION = new AxisAlignedBB(0.0625D, 0.0D, 0.0625D, 0.9375D, 0.9375D,
			0.9375D);

	public BlockHoney() {
		super(Material.CLAY, false, MapColor.ADOBE);
		this.setCreativeTab(CreativeTabs.DECORATIONS);
	}

	public BlockRenderLayer getBlockLayer() {
		return BlockRenderLayer.TRANSLUCENT;
	}

	public boolean isFullCube(IBlockState state) {
		return false;
	}

	public AxisAlignedBB getCollisionBoundingBox(IBlockState blockState, IBlockAccess worldIn, BlockPos pos) {
		return COLLISION;
	}

	/** 1.20's getBlockJumpFactor: 0.5 when standing in or on a honey block. */
	public static double jumpFactor(Entity entity) {
		if (AeroBlocks.HONEY_BLOCK == null) {
			return 1.0D;
		}

		BlockPos feet = new BlockPos(entity.posX, entity.posY, entity.posZ);

		if (entity.world.getBlockState(feet).getBlock() == AeroBlocks.HONEY_BLOCK) {
			return 0.5D;
		}

		BlockPos below = new BlockPos(entity.posX, entity.getEntityBoundingBox().minY - 0.5000001D, entity.posZ);
		return entity.world.getBlockState(below).getBlock() == AeroBlocks.HONEY_BLOCK ? 0.5D : 1.0D;
	}

	public void onFallenUpon(World worldIn, BlockPos pos, Entity entityIn, float fallDistance) {
		entityIn.playSound(AeroSounds.HONEY_BLOCK_SLIDE, 1.0F, 1.0F);

		if (worldIn.isRemote) {
			showParticles(worldIn, entityIn, 10);
		}

		entityIn.fall(fallDistance, 0.2F);
	}

	public void onEntityCollidedWithBlock(World worldIn, BlockPos pos, IBlockState state, Entity entityIn) {
		if (this.isSlidingDown(pos, entityIn)) {
			// 1.20's doSlideMovement
			if (entityIn.motionY < -0.13D) {
				double d = -0.05D / entityIn.motionY;
				entityIn.motionX *= d;
				entityIn.motionZ *= d;
			}

			entityIn.motionY = -0.05D;
			entityIn.fallDistance = 0.0F;

			// Aero Client (Minecraft 1.20): Sticky Situation (slide_down_block)
			if (entityIn instanceof net.minecraft.entity.player.EntityPlayer && !worldIn.isRemote) {
				net.minecraft.advancements.critereon.AeroEventTrigger.fire((net.minecraft.entity.player.EntityPlayer) entityIn, "adventure/honey_block_slide");
			}

			if (worldIn.rand.nextInt(5) == 0) {
				entityIn.playSound(AeroSounds.HONEY_BLOCK_SLIDE, 1.0F, 1.0F);
			}

			if (worldIn.isRemote && worldIn.rand.nextInt(5) == 0) {
				showParticles(worldIn, entityIn, 5);
			}
		} else if (entityIn.onGround && entityIn.posY >= pos.getY() + 0.9375D - 1.0E-4D) {
			// walking on top: 1.20's speed factor 0.4
			entityIn.motionX *= 0.4D;
			entityIn.motionZ *= 0.4D;
		}
	}

	/** 1.20's isSlidingDown: falling along a side of the block. */
	private boolean isSlidingDown(BlockPos pos, Entity entity) {
		if (entity.onGround) {
			return false;
		} else if (entity.posY > pos.getY() + 0.9375D - 1.0E-7D) {
			return false;
		} else if (entity.motionY >= -0.08D) {
			return false;
		}

		double dx = Math.abs(pos.getX() + 0.5D - entity.posX);
		double dz = Math.abs(pos.getZ() + 0.5D - entity.posZ);
		double edge = 0.4375D + entity.width / 2.0F;
		return dx + 1.0E-7D > edge || dz + 1.0E-7D > edge;
	}

	private static void showParticles(World world, Entity entity, int count) {
		if (AeroBlocks.HONEY_BLOCK == null) {
			return;
		}

		int id = Block.getStateId(AeroBlocks.HONEY_BLOCK.getDefaultState());

		for (int i = 0; i < count; ++i) {
			world.spawnParticle(EnumParticleTypes.BLOCK_DUST, entity.posX + (world.rand.nextDouble() - 0.5D) * entity.width,
					entity.posY + 0.1D, entity.posZ + (world.rand.nextDouble() - 0.5D) * entity.width, 0.0D, 0.0D,
					0.0D, new int[] { id });
		}
	}

	public int getLightOpacity(IBlockState state) {
		return 1;
	}

	public boolean causesSuffocation(IBlockState state) {
		return false;
	}
}
