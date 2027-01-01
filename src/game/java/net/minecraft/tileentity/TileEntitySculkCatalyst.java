package net.minecraft.tileentity;

import net.minecraft.block.AeroSculkSpreader;
import net.minecraft.block.BlockSculk;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.AeroSounds;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;

/**
 * Aero Client (Minecraft 1.20): the sculk catalyst's spreader. When a mob dies
 * within 8 blocks, the closest catalyst takes the experience it would have
 * dropped and blooms; the experience spreads sculk from where the mob died.
 */
public class TileEntitySculkCatalyst extends TileEntity implements ITickable {
	public static final int RANGE = 8;
	public final AeroSculkSpreader spreader = AeroSculkSpreader.level();

	public void update() {
		if (this.world != null && !this.world.isRemote && !this.spreader.isEmpty()) {
			this.spreader.update(this.world, this.pos, this.world.rand, true);
			this.markDirty();
		}
	}

	/**
	 * Called when {@code entity} dies (on the server, before its drops): the
	 * closest catalyst within 8 blocks takes its experience and blooms. Returns
	 * whether one did (then no experience drops).
	 */
	public static boolean onDeath(EntityLivingBase entity, int xp, boolean dropsXp) {
		World world = entity.world;

		if (world == null || world.isRemote) {
			return false;
		}

		TileEntitySculkCatalyst best = null;
		double bestD = RANGE * RANGE;
		int x0 = MathHelper.floor(entity.posX - RANGE) >> 4, x1 = MathHelper.floor(entity.posX + RANGE) >> 4;
		int z0 = MathHelper.floor(entity.posZ - RANGE) >> 4, z1 = MathHelper.floor(entity.posZ + RANGE) >> 4;

		for (int cx = x0; cx <= x1; cx++) {
			for (int cz = z0; cz <= z1; cz++) {
				if (!world.isBlockLoaded(new BlockPos(cx << 4, 0, cz << 4))) {
					continue;
				}

				Chunk c = world.getChunkFromChunkCoords(cx, cz);

				for (TileEntity te : c.getTileEntityMap().values()) {
					if (te instanceof TileEntitySculkCatalyst && !te.isInvalid()) {
						BlockPos p = te.getPos();
						double d = entity.getDistanceSq(p.getX() + 0.5D, p.getY() + 0.5D, p.getZ() + 0.5D);

						if (d <= bestD) {
							bestD = d;
							best = (TileEntitySculkCatalyst) te;
						}
					}
				}
			}
		}

		if (best == null) {
			return false;
		}

		if (dropsXp && xp > 0) {
			best.spreader.addCursors(new BlockPos(entity.posX, entity.posY + 0.5D, entity.posZ), xp);
			best.markDirty();
		}

		best.bloom();
		return true;
	}

	private void bloom() {
		IBlockState s = this.world.getBlockState(this.pos);

		if (s.getBlock() instanceof BlockSculk.Catalyst) {
			this.world.setBlockState(this.pos, s.withProperty(BlockSculk.Catalyst.BLOOM, Boolean.TRUE), 3);
			this.world.scheduleUpdate(this.pos, s.getBlock(), 8);
		}

		if (this.world instanceof WorldServer) {
			((WorldServer) this.world).spawnParticle(EnumParticleTypes.SCULK_SOUL, this.pos.getX() + 0.5D,
					this.pos.getY() + 1.15D, this.pos.getZ() + 0.5D, 2, 0.2D, 0.0D, 0.2D, 0.0D);
		}

		this.world.playSound(null, this.pos, AeroSounds.SCULK_CATALYST_BLOOM, SoundCategory.BLOCKS, 2.0F,
				0.6F + this.world.rand.nextFloat() * 0.4F);
	}

	public void readFromNBT(NBTTagCompound compound) {
		super.readFromNBT(compound);
		this.spreader.load(compound.getTagList("cursors", 10));
	}

	public NBTTagCompound writeToNBT(NBTTagCompound compound) {
		super.writeToNBT(compound);
		compound.setTag("cursors", this.spreader.save());
		return compound;
	}
}
