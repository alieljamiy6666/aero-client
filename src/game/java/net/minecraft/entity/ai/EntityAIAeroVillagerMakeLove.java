package net.minecraft.entity.ai;

import java.util.List;

import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.AeroPoi;

/**
 * Aero Client (Minecraft 1.20): villager breeding (1.20's VillagerMakeLove).
 * Two grown-up villagers with 12 food points each come together; after about
 * 14 seconds they eat it, and the baby is born only if there is a free bed it
 * can claim (it gets that bed). Without one both get angry.
 */
public class EntityAIAeroVillagerMakeLove extends EntityAIBase {
	private final EntityVillager villager;
	private EntityVillager partner;
	private long birthTime;

	public EntityAIAeroVillagerMakeLove(EntityVillager villager) {
		this.villager = villager;
		this.setMutexBits(3);
	}

	public boolean shouldExecute() {
		EntityVillager v = this.villager;

		if (v.isChild() || !v.aeroCanBreed() || v.isTrading() || v.getRNG().nextInt(10) != 0) {
			return false;
		}

		EntityVillager best = null;
		double bestD = 64.0D;
		List<EntityVillager> list = v.world.getEntitiesWithinAABB(EntityVillager.class, v.getEntityBoundingBox().expandXyz(8.0D));

		for (EntityVillager o : list) {
			if (o != v && !o.isChild() && o.aeroCanBreed() && !o.isTrading() && v.canEntityBeSeen(o)) {
				double d = v.getDistanceSqToEntity(o);

				if (d < bestD) {
					bestD = d;
					best = o;
				}
			}
		}

		this.partner = best;
		return best != null;
	}

	public void startExecuting() {
		this.birthTime = this.villager.world.getTotalWorldTime() + 275L + this.villager.getRNG().nextInt(50);
	}

	public boolean continueExecuting() {
		return this.partner != null && this.partner.isEntityAlive() && this.villager.world.getTotalWorldTime() <= this.birthTime
				&& this.villager.aeroCanBreed() && this.partner.aeroCanBreed()
				&& this.villager.getDistanceSqToEntity(this.partner) < 256.0D;
	}

	public void updateTask() {
		EntityVillager v = this.villager;
		EntityVillager p = this.partner;
		v.getLookHelper().setLookPositionWithEntity(p, 10.0F, (float) v.getVerticalFaceSpeed());

		if (v.getDistanceSqToEntity(p) <= 5.0D) {
			v.getNavigator().clearPathEntity();

			if (v.world.getTotalWorldTime() >= this.birthTime) {
				v.aeroEatAndDigestFood();
				p.aeroEatAndDigestFood();
				this.tryToGiveBirth();
			} else if (v.getRNG().nextInt(35) == 0) {
				v.world.setEntityState(p, (byte) 12);
				v.world.setEntityState(v, (byte) 12);
			}
		} else {
			v.getNavigator().tryMoveToEntityLiving(p, 0.5D);
		}
	}

	private void tryToGiveBirth() {
		EntityVillager v = this.villager;
		EntityVillager p = this.partner;
		BlockPos bed = v.aeroTakeVacantBed();

		if (bed == null) {
			v.world.setEntityState(p, (byte) 13);
			v.world.setEntityState(v, (byte) 13);
			return;
		}

		EntityVillager child = v.createChild(p);
		v.setGrowingAge(6000);
		p.setGrowingAge(6000);
		child.setGrowingAge(-24000);
		child.setLocationAndAngles(v.posX, v.posY, v.posZ, 0.0F, 0.0F);
		child.aeroHome = bed;
		v.world.spawnEntityInWorld(child);
		v.world.setEntityState(child, (byte) 12);

		if (!child.isEntityAlive()) {
			AeroPoi.get(v.world).release(bed);
		}
	}

	public void resetTask() {
		this.partner = null;
	}
}
