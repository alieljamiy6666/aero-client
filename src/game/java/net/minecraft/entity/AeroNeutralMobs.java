package net.minecraft.entity;

import net.minecraft.entity.ai.EntityAITarget;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.EntityPolarBear;
import net.minecraft.entity.passive.EntityBee;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;

/**
 * Aero Client (Minecraft 1.20 batch 16): 1.20's neutral mobs (wolves,
 * zombified piglins, iron golems, endermen, polar bears and bees) and the
 * forgiveDeadPlayers and universalAnger game rules.
 */
public final class AeroNeutralMobs {
	private AeroNeutralMobs() {
	}

	public static boolean isNeutral(Entity e) {
		return e instanceof EntityWolf && !((EntityWolf) e).isTamed() || e instanceof EntityPigZombie || e instanceof EntityIronGolem
				|| e instanceof EntityEnderman || e instanceof EntityPolarBear || e instanceof EntityBee;
	}

	/** 1.20's isAngry. Golems, endermen and polar bears are angry while after a player who hit them or they chose. */
	public static boolean isAngry(EntityLiving m) {
		if (m instanceof EntityPigZombie) {
			return ((EntityPigZombie) m).aeroIsAngry();
		} else if (m instanceof EntityWolf) {
			return ((EntityWolf) m).isAngry();
		} else if (m instanceof EntityBee) {
			return ((EntityBee) m).isAngry();
		}

		return m.getAttackTarget() instanceof EntityPlayer || m.getAITarget() instanceof EntityPlayer;
	}

	/** Whether {@code m} is angry at {@code player} in particular (1.20's persistent anger target). */
	static boolean isAngryAt(EntityLiving m, EntityPlayer player) {
		if (m instanceof EntityPigZombie) {
			return ((EntityPigZombie) m).aeroIsAngryAt(player);
		} else if (m instanceof EntityBee) {
			return ((EntityBee) m).aeroIsAngryAt(player);
		}

		return m.getAttackTarget() == player || m.getAITarget() == player;
	}

	/** 1.20's stopBeingAngry. */
	public static void stopBeingAngry(EntityLiving m) {
		if (m instanceof EntityPigZombie) {
			((EntityPigZombie) m).aeroForgive();
		} else if (m instanceof EntityWolf) {
			((EntityWolf) m).setAngry(false);
		} else if (m instanceof EntityBee) {
			((EntityBee) m).aeroForgive();
		}

		m.setAttackTarget((EntityLivingBase) null);
		m.setRevengeTarget((EntityLivingBase) null);
	}

	/**
	 * 1.20's ServerPlayer.tellNeutralMobsThatIDied and NeutralMob.playerDied:
	 * with forgiveDeadPlayers on, the neutral mobs within 32 blocks (10 up and
	 * down) that were angry at the player stop being angry.
	 */
	public static void playerDied(EntityPlayer player) {
		if (player.world.isRemote || !player.world.getGameRules().getBoolean("forgiveDeadPlayers")) {
			return;
		}

		AxisAlignedBB box = new AxisAlignedBB(new BlockPos(player)).expand(32.0D, 10.0D, 32.0D);

		for (EntityLiving m : player.world.getEntitiesWithinAABB(EntityLiving.class, box)) {
			if (isNeutral(m) && isAngryAt(m, player)) {
				stopBeingAngry(m);
			}
		}
	}

	/**
	 * 1.20's universalAnger: an angry neutral mob with no target goes after
	 * the nearest player, not only the one that angered it.
	 */
	public static class UniversalAnger extends EntityAITarget {
		public UniversalAnger(EntityCreature mob) {
			super(mob, true);
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			if (!this.taskOwner.world.getGameRules().getBoolean("universalAnger") || !isNeutral(this.taskOwner)
					|| !isAngry(this.taskOwner)) {
				return false;
			}

			EntityLivingBase t = this.taskOwner.getAttackTarget();

			if (t != null && t.isEntityAlive()) {
				return false;
			}

			double range = this.getTargetDistance();
			EntityPlayer p = this.taskOwner.world.getNearestAttackablePlayer(this.taskOwner, range, range);

			if (p == null || !this.isSuitableTarget(p, false)) {
				return false;
			}

			this.target = p;
			return true;
		}

		private EntityLivingBase target;

		public void startExecuting() {
			this.taskOwner.setAttackTarget(this.target);
			super.startExecuting();
		}
	}
}
