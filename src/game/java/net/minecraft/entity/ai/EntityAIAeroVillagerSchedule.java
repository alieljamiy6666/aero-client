package net.minecraft.entity.ai;

import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.AeroPoi;

/**
 * Aero Client (Minecraft 1.20): where a villager goes for its activity (1.20's
 * villager schedule and raid activities). At night it walks to its bed and
 * sleeps; in work time to its job block; in the evening to the bell; a jobless
 * villager walks to the job block it picked to take that job. Before a raid's
 * first wave it runs to the bell (and rings it); while the raiders attack it
 * hides at a bed nearby.
 */
public class EntityAIAeroVillagerSchedule extends EntityAIBase {
	private final EntityVillager villager;
	private BlockPos target;
	private String purpose;
	private double speed;
	private double close;
	private int ticks;
	private int timeout;

	public EntityAIAeroVillagerSchedule(EntityVillager villager) {
		this.villager = villager;
		this.setMutexBits(1);
	}

	public boolean shouldExecute() {
		EntityVillager v = this.villager;

		if (v.aeroIsSleeping() || v.isTrading() || v.world.isRemote) {
			return false;
		}

		this.target = null;
		String a = v.aeroActivity;

		if (v.aeroPotentialJob != null && !"hide".equals(a) && !"pre_raid".equals(a)) {
			this.set(v.aeroPotentialJob, "job", 0.5D, 1.5D, 1200);
		} else if ("hide".equals(a)) {
			// 1.20's LocateHidingPlace: a bed within 24 blocks
			BlockPos hide = v.aeroHome != null && v.getDistanceSqToCenter(v.aeroHome) <= 24.0D * 24.0D ? v.aeroHome : null;

			if (hide == null) {
				for (AeroPoi.Record r : AeroPoi.get(v.world).closestFirst(t -> t == AeroPoi.Type.HOME, new BlockPos(v), 25,
						AeroPoi.Occupancy.ANY)) {
					hide = r.pos;
					break;
				}
			}

			this.set(hide, "hide", 0.7D, 1.5D, 600);
		} else if ("pre_raid".equals(a)) {
			this.set(v.aeroMeeting, "bell", 0.75D, 2.0D, 300);
		} else if ("rest".equals(a)) {
			if (v.aeroHome != null && v.getDistanceSqToCenter(v.aeroHome) <= 4.0D) {
				v.aeroTrySleep();
				return false;
			}

			this.set(v.aeroHome, "rest", 0.5D, 1.5D, 1200);
		} else if ("work".equals(a)) {
			this.set(v.aeroJobSite, "work", 0.5D, 1.5D, 1200);
		} else if ("meet".equals(a)) {
			this.set(v.aeroMeeting, "meet", 0.5D, 6.0D, 200);
		}

		if (this.target == null || v.getDistanceSqToCenter(this.target) <= this.close * this.close) {
			return false;
		}

		// (not every check: 1.12 looks at this every 3 ticks)
		return "hide".equals(this.purpose) || "bell".equals(this.purpose) || v.getRNG().nextInt(4) == 0;
	}

	private void set(BlockPos pos, String purpose, double speed, double close, int timeout) {
		this.target = pos;
		this.purpose = purpose;
		this.speed = speed;
		this.close = close;
		this.timeout = timeout;
	}

	public void startExecuting() {
		this.ticks = 0;
		this.move();
	}

	private void move() {
		this.villager.getNavigator().tryMoveToXYZ(this.target.getX() + 0.5D, this.target.getY(), this.target.getZ() + 0.5D,
				this.speed);
	}

	private boolean stillWanted() {
		EntityVillager v = this.villager;
		String a = v.aeroActivity;

		switch (this.purpose) {
		case "job":
			return this.target.equals(v.aeroPotentialJob);
		case "rest":
		case "work":
		case "meet":
			return this.purpose.equals(a);
		case "hide":
			return "hide".equals(a);
		case "bell":
			return "pre_raid".equals(a);
		default:
			return false;
		}
	}

	public boolean continueExecuting() {
		return this.target != null && this.ticks < this.timeout && !this.villager.isTrading() && !this.villager.aeroIsSleeping()
				&& this.stillWanted() && this.villager.getDistanceSqToCenter(this.target) > this.close * this.close;
	}

	public void updateTask() {
		++this.ticks;
		EntityVillager v = this.villager;
		v.getLookHelper().setLookPosition(this.target.getX() + 0.5D, this.target.getY() + 0.5D, this.target.getZ() + 0.5D,
				10.0F, v.getVerticalFaceSpeed());

		if (this.ticks % 40 == 0 && v.getNavigator().noPath()) {
			this.move();
		}
	}

	public void resetTask() {
		EntityVillager v = this.villager;

		if ("rest".equals(this.purpose) && this.target != null && v.getDistanceSqToCenter(this.target) <= 4.0D) {
			v.getNavigator().clearPathEntity();
			v.aeroTrySleep();
		} else if (("hide".equals(this.purpose) || "bell".equals(this.purpose)) && this.target != null
				&& v.getDistanceSqToCenter(this.target) <= this.close * this.close) {
			v.getNavigator().clearPathEntity();
		}

		this.target = null;
	}
}
