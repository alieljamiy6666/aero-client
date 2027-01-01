package net.minecraft.entity.ai;

import net.minecraft.entity.EntityCreature;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): 1.20's MoveToBlockGoal. Every 10 to 20
 * seconds it looks for the nearest block it wants (within {@code range}
 * blocks around, and {@code verticalRange} up and down), walks to stand on it
 * (or next to it) and stays a while.
 */
public abstract class AeroAIMoveToBlock extends EntityAIBase {
	protected final EntityCreature mob;
	public final double speed;
	protected int nextStartTick;
	protected int tryTicks;
	private int maxStayTicks;
	protected BlockPos blockPos = BlockPos.ORIGIN;
	private boolean reachedTarget;
	private final int searchRange;
	private final int verticalSearchRange;
	protected int verticalSearchStart;

	public AeroAIMoveToBlock(EntityCreature mob, double speed, int range) {
		this(mob, speed, range, 1);
	}

	public AeroAIMoveToBlock(EntityCreature mob, double speed, int range, int verticalRange) {
		this.mob = mob;
		this.speed = speed;
		this.searchRange = range;
		this.verticalSearchStart = 0;
		this.verticalSearchRange = verticalRange;
		this.setMutexBits(5);
	}

	public boolean shouldExecute() {
		if (this.nextStartTick > 0) {
			--this.nextStartTick;
			return false;
		}

		this.nextStartTick = this.nextStartTick(this.mob);
		return this.findNearestBlock();
	}

	/** 10 to 20 seconds (in checks: 1.12 asks a waiting task every 3 ticks). */
	protected int nextStartTick(EntityCreature mob) {
		return (200 + mob.getRNG().nextInt(200) + 2) / 3;
	}

	public boolean continueExecuting() {
		return this.tryTicks >= -this.maxStayTicks && this.tryTicks <= 1200 && this.isValidTarget(this.mob.world, this.blockPos);
	}

	public void startExecuting() {
		this.moveMobToBlock();
		this.tryTicks = 0;
		this.maxStayTicks = this.mob.getRNG().nextInt(this.mob.getRNG().nextInt(1200) + 1200) + 1200;
	}

	protected void moveMobToBlock() {
		this.mob.getNavigator().tryMoveToXYZ((double) this.blockPos.getX() + 0.5D, (double) (this.blockPos.getY() + 1),
				(double) this.blockPos.getZ() + 0.5D, this.speed);
	}

	public double acceptedDistance() {
		return 1.0D;
	}

	protected BlockPos getMoveToTarget() {
		return this.blockPos.up();
	}

	public void updateTask() {
		BlockPos target = this.getMoveToTarget();
		double dx = (double) target.getX() + 0.5D - this.mob.posX;
		double dy = (double) target.getY() + 0.5D - this.mob.posY;
		double dz = (double) target.getZ() + 0.5D - this.mob.posZ;
		double d = this.acceptedDistance();

		if (dx * dx + dy * dy + dz * dz >= d * d) {
			this.reachedTarget = false;
			++this.tryTicks;

			if (this.shouldRecalculatePath()) {
				this.mob.getNavigator().tryMoveToXYZ((double) target.getX() + 0.5D, (double) target.getY(),
						(double) target.getZ() + 0.5D, this.speed);
			}
		} else {
			this.reachedTarget = true;
			--this.tryTicks;
		}
	}

	public boolean shouldRecalculatePath() {
		return this.tryTicks % 40 == 0;
	}

	protected boolean isReachedTarget() {
		return this.reachedTarget;
	}

	/** The nearest wanted block (rings outward, the mob's own height first, then up and down). */
	protected boolean findNearestBlock() {
		BlockPos me = new BlockPos(this.mob);

		for (int k = this.verticalSearchStart; k <= this.verticalSearchRange; k = k > 0 ? -k : 1 - k) {
			for (int l = 0; l < this.searchRange; ++l) {
				for (int i1 = 0; i1 <= l; i1 = i1 > 0 ? -i1 : 1 - i1) {
					for (int j1 = i1 < l && i1 > -l ? l : 0; j1 <= l; j1 = j1 > 0 ? -j1 : 1 - j1) {
						BlockPos p = me.add(i1, k - 1, j1);

						if (this.mob.isWithinHomeDistanceFromPosition(p) && this.isValidTarget(this.mob.world, p)) {
							this.blockPos = p;
							return true;
						}
					}
				}
			}
		}

		return false;
	}

	protected abstract boolean isValidTarget(World world, BlockPos pos);
}
