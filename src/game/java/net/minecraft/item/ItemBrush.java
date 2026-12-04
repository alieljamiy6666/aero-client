package net.minecraft.item;

import net.minecraft.block.Block;
import net.minecraft.block.BlockSuspicious;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBrushable;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): Brush. Works like 1.20's BrushItem: hold
 * right-click on a block and the brush sweeps back and forth (the BRUSH use
 * animation, up to 10 seconds per click). Every 10 ticks it brushes the block
 * you're looking at: dust flies and, on Suspicious Sand/Gravel, the buried item
 * is uncovered a bit more (10 strokes in all). Each finished block costs 1
 * durability (64 total).
 */
public class ItemBrush extends Item {
	public static final int USE_DURATION = 200;
	private static final double REACH = 5.0D;

	public ItemBrush() {
		this.setMaxStackSize(1);
		this.setMaxDamage(64);
		this.setCreativeTab(CreativeTabs.TOOLS);
		// 1.20's "brushing" item property: which of 3 poses the brush is in while brushing
		this.addPropertyOverride(new net.minecraft.util.ResourceLocation("brushing"),
				new net.minecraft.item.IItemPropertyGetter() {
					public float apply(ItemStack stack, World worldIn, EntityLivingBase entityIn) {
						return entityIn != null && entityIn.getActiveItemStack() == stack
								? (float) (entityIn.getItemInUseCount() % 10) / 10.0F : 0.0F;
					}
				});
	}

	public EnumAction getItemUseAction(ItemStack stack) {
		return EnumAction.BRUSH;
	}

	public int getMaxItemUseDuration(ItemStack stack) {
		return USE_DURATION;
	}

	public EnumActionResult onItemUse(EntityPlayer player, World worldIn, BlockPos pos, EnumHand hand,
			EnumFacing facing, float hitX, float hitY, float hitZ) {
		if (player != null && lookedAt(player) != null) {
			player.setActiveHand(hand);
		}

		return EnumActionResult.SUCCESS;
	}

	/** The block the player is looking at (within reach), or null. */
	private static RayTraceResult lookedAt(EntityLivingBase entity) {
		Vec3d eyes = new Vec3d(entity.posX, entity.posY + entity.getEyeHeight(), entity.posZ);
		Vec3d look = entity.getLook(1.0F);
		Vec3d end = eyes.addVector(look.xCoord * REACH, look.yCoord * REACH, look.zCoord * REACH);
		RayTraceResult hit = entity.world.rayTraceBlocks(eyes, end, false, true, false);
		return hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK ? hit : null;
	}

	/** Called every tick while the brush is in use (from EntityLivingBase.updateActiveHand). */
	public void onUseTick(World world, EntityLivingBase entity, ItemStack stack, int remaining) {
		if (remaining < 0 || !(entity instanceof EntityPlayer)) {
			entity.stopActiveHand();
			return;
		}

		RayTraceResult hit = lookedAt(entity);

		if (hit == null) {
			entity.stopActiveHand();
			return;
		}

		int used = USE_DURATION - remaining + 1;

		if (used % 10 != 5) {
			return;
		}

		EntityPlayer player = (EntityPlayer) entity;
		BlockPos pos = hit.getBlockPos();
		IBlockState state = world.getBlockState(pos);
		Block block = state.getBlock();

		if (world.isRemote) {
			spawnDust(world, hit, state, entity.getLook(1.0F));
		}

		SoundEvent sound;

		if (block instanceof BlockSuspicious) {
			sound = ((BlockSuspicious) block).isGravel() ? SoundEvents.BLOCK_GRAVEL_HIT : SoundEvents.BLOCK_SAND_HIT;
		} else {
			SoundType type = block.getSoundType();
			sound = type.getHitSound();
		}

		world.playSound(player, pos, sound, SoundCategory.BLOCKS, 1.0F, 1.0F);

		if (!world.isRemote && block instanceof BlockSuspicious) {
			TileEntity te = world.getTileEntity(pos);

			if (te instanceof TileEntityBrushable
					&& ((TileEntityBrushable) te).brush(world.getTotalWorldTime(), player, hit.sideHit)) {
				stack.damageItem(1, player);
			}
		}
	}

	/** Dust kicked off the brushed face (like 1.20's spawnDustParticles). */
	private static void spawnDust(World world, RayTraceResult hit, IBlockState state, Vec3d look) {
		EnumFacing side = hit.sideHit;
		Vec3d at = hit.hitVec;
		int count = world.rand.nextInt(7) + 3;

		for (int i = 0; i < count; ++i) {
			double dx = side.getFrontOffsetX() * 0.1D + (world.rand.nextDouble() - 0.5D) * 0.08D - look.xCoord * 0.02D;
			double dy = side.getFrontOffsetY() * 0.1D + world.rand.nextDouble() * 0.05D;
			double dz = side.getFrontOffsetZ() * 0.1D + (world.rand.nextDouble() - 0.5D) * 0.08D - look.zCoord * 0.02D;
			world.spawnParticle(EnumParticleTypes.BLOCK_DUST, at.xCoord + side.getFrontOffsetX() * 0.02D,
					at.yCoord + side.getFrontOffsetY() * 0.02D, at.zCoord + side.getFrontOffsetZ() * 0.02D, dx, dy, dz,
					Block.getStateId(state));
		}
	}
}
