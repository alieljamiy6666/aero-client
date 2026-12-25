package net.minecraft.entity.ai;

import java.util.List;

import net.minecraft.block.AeroBlocks;
import net.minecraft.block.AeroBlocks11;
import net.minecraft.block.Block;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): villager job sites. A villager without a job
 * site claims a free job block nearby; one that has never traded walks over
 * and takes that block's job (a lectern makes a librarian, a composter a
 * farmer...). During the day villagers now and then go to work at their job
 * site (with its work sound). A villager that has traded keeps its job.
 */
public class EntityAIAeroJobSite extends EntityAIBase {
	private static final int RANGE = 12;
	private final EntityVillager villager;
	private BlockPos target;
	private boolean takeJob;
	private int ticks;

	public EntityAIAeroJobSite(EntityVillager villager) {
		this.villager = villager;
		this.setMutexBits(1);
	}

	/** {profession, career} for a job block (1.12's careers), or null. */
	public static int[] jobOf(Block b) {
		if (b == null) {
			return null;
		} else if (b == AeroBlocks11.COMPOSTER) {
			return new int[] { 0, 1 };
		} else if (b == AeroBlocks11.BARREL) {
			return new int[] { 0, 2 };
		} else if (b == AeroBlocks11.LOOM) {
			return new int[] { 0, 3 };
		} else if (b == AeroBlocks11.FLETCHING_TABLE) {
			return new int[] { 0, 4 };
		} else if (b == AeroBlocks11.LECTERN) {
			return new int[] { 1, 1 };
		} else if (b == AeroBlocks11.CARTOGRAPHY_TABLE) {
			return new int[] { 1, 2 };
		} else if (b == Blocks.BREWING_STAND) {
			return new int[] { 2, 1 };
		} else if (b == AeroBlocks11.BLAST_FURNACE) {
			return new int[] { 3, 1 };
		} else if (b == AeroBlocks11.GRINDSTONE) {
			return new int[] { 3, 2 };
		} else if (b == AeroBlocks.SMITHING_TABLE) {
			return new int[] { 3, 3 };
		} else if (b == AeroBlocks11.SMOKER) {
			return new int[] { 4, 1 };
		} else if (b == Blocks.CAULDRON) {
			return new int[] { 4, 2 };
		} else if (b == AeroBlocks11.STONECUTTER) {
			return new int[] { 7, 1 }; // (1.20's mason)
		}

		return null;
	}

	public static SoundEvent workSound(int profession, int career) {
		switch (profession * 10 + career) {
		case 1:
			return AeroSounds.VILLAGER_WORK_FARMER;
		case 2:
			return AeroSounds.VILLAGER_WORK_FISHERMAN;
		case 3:
			return AeroSounds.VILLAGER_WORK_SHEPHERD;
		case 4:
			return AeroSounds.VILLAGER_WORK_FLETCHER;
		case 11:
			return AeroSounds.VILLAGER_WORK_LIBRARIAN;
		case 12:
			return AeroSounds.VILLAGER_WORK_CARTOGRAPHER;
		case 21:
			return AeroSounds.VILLAGER_WORK_CLERIC;
		case 31:
			return AeroSounds.VILLAGER_WORK_ARMORER;
		case 32:
			return AeroSounds.VILLAGER_WORK_WEAPONSMITH;
		case 33:
			return AeroSounds.VILLAGER_WORK_TOOLSMITH;
		case 41:
			return AeroSounds.VILLAGER_WORK_BUTCHER;
		case 42:
			return AeroSounds.VILLAGER_WORK_LEATHERWORKER;
		case 71:
			return AeroSounds.VILLAGER_WORK_MASON;
		default:
			return null;
		}
	}

	private static boolean isJobBlock(World world, BlockPos pos) {
		return jobOf(world.getBlockState(pos).getBlock()) != null;
	}

	/** Is this job block someone else's? */
	private boolean claimedByOther(BlockPos pos) {
		List<EntityVillager> list = this.villager.world.getEntitiesWithinAABB(EntityVillager.class,
				new AxisAlignedBB(pos).expandXyz(48.0D));

		for (EntityVillager v : list) {
			if (v != this.villager && pos.equals(v.aeroJobSite)) {
				return true;
			}
		}

		return false;
	}

	public boolean shouldExecute() {
		EntityVillager v = this.villager;

		if (v.isChild() || v.isTrading() || v.getProfession() == 5 || v.getRNG().nextInt(40) != 0) {
			return false;
		}

		World world = v.world;

		if (v.aeroJobSite != null && !isJobBlock(world, v.aeroJobSite)) {
			v.aeroJobSite = null; // its job block is gone
		}

		if (v.aeroJobSite != null) {
			// now and then, go to work (in the day)
			if (world.isDaytime() && v.getRNG().nextInt(10) == 0
					&& v.getDistanceSqToCenter(v.aeroJobSite) > 4.0D) {
				this.target = v.aeroJobSite;
				this.takeJob = false;
				return true;
			}

			return false;
		}

		BlockPos me = new BlockPos(v);
		BlockPos best = null;
		double bestD = Double.MAX_VALUE;

		for (BlockPos p : BlockPos.getAllInBoxMutable(me.add(-RANGE, -4, -RANGE),
				me.add(RANGE, 4, RANGE))) {
			if (jobOf(world.getBlockState(p).getBlock()) != null) {
				double d = p.distanceSq(me);

				if (d < bestD && !this.claimedByOther(p)) {
					bestD = d;
					best = new BlockPos(p.getX(), p.getY(), p.getZ());
				}
			}
		}

		if (best == null) {
			return false;
		}

		int[] job = jobOf(world.getBlockState(best).getBlock());

		if (job[0] == v.getProfession() && job[1] == v.aeroCareer()) {
			v.aeroJobSite = best; // already does this job: just claim it
			return false;
		}

		if (!v.aeroNeverTraded()) {
			return false;
		}

		this.target = best;
		this.takeJob = true;
		return true;
	}

	public void startExecuting() {
		this.ticks = 0;
		this.move();
	}

	private void move() {
		this.villager.getNavigator().tryMoveToXYZ(this.target.getX() + 0.5D, this.target.getY(),
				this.target.getZ() + 0.5D, 0.5D);
	}

	public boolean continueExecuting() {
		return this.target != null && this.ticks < 300 && !this.villager.isTrading()
				&& isJobBlock(this.villager.world, this.target)
				&& (!this.takeJob || !this.claimedByOther(this.target));
	}

	public void updateTask() {
		++this.ticks;
		EntityVillager v = this.villager;
		v.getLookHelper().setLookPosition(this.target.getX() + 0.5D, this.target.getY() + 0.5D,
				this.target.getZ() + 0.5D, 10.0F, v.getVerticalFaceSpeed());

		if (v.getDistanceSqToCenter(this.target) <= 4.0D) {
			if (this.takeJob) {
				int[] job = jobOf(v.world.getBlockState(this.target).getBlock());
				v.aeroTakeJob(job[0], job[1]);
				v.aeroJobSite = this.target;
				v.world.setEntityState(v, (byte) 14); // happy villager particles
			}

			SoundEvent s = workSound(v.getProfession(), v.aeroCareer());

			if (s != null) {
				v.world.playSound(null, this.target, s, SoundCategory.NEUTRAL, 1.0F, 1.0F);
			}

			this.target = null;
			v.getNavigator().clearPathEntity();
		} else if (this.ticks % 40 == 0 && v.getNavigator().noPath()) {
			this.move();
		}
	}

	public void resetTask() {
		this.target = null;
	}
}
