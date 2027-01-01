package net.minecraft.entity.monster;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.RandomPositionGenerator;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroPotions;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.AeroRaids;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): what 1.20's Raider and PatrollingMonster add
 * to pillagers, vindicators, evokers, illusioners, witches and ravagers (all
 * {@link EntityMob}s here; the fields live in EntityMob): joining raids, wave
 * captains with the ominous banner (killing one outside a raid gives Bad
 * Omen), walking to and through the village, celebrating a lost raid, and
 * long-distance patrols.
 */
public final class AeroRaider {
	/** How it was spawned (1.20's MobSpawnType, the kinds that matter here). */
	public static final int SPAWN_OTHER = 0, SPAWN_PATROL = 1, SPAWN_EVENT = 2, SPAWN_STRUCTURE = 3;

	private AeroRaider() {
	}

	public static boolean isRaider(Entity e) {
		return e instanceof AbstractIllager || e instanceof EntityWitch || e instanceof EntityRavager;
	}

	/** Witches and ravagers can't be captains (1.20's canBeLeader). */
	public static boolean canBeLeader(EntityMob e) {
		return !(e instanceof EntityWitch) && !(e instanceof EntityRavager);
	}

	public static AeroRaids.Raid raidOf(EntityMob e) {
		return e.aeroRaidId == 0 || e.world.isRemote ? null : AeroRaids.get(e.world).get(e.aeroRaidId);
	}

	public static boolean hasActiveRaid(EntityMob e) {
		AeroRaids.Raid r = raidOf(e);
		return r != null && r.isActive();
	}

	/** The goals every raider gets (added after its own, by EntityLiving's constructor). */
	public static void addGoals(EntityMob e) {
		if (!isRaider(e)) {
			return;
		}

		e.aeroTasks().addTask(1, new ObtainBannerGoal(e));
		e.aeroTasks().addTask(3, new PathfindToRaidGoal(e));
		e.aeroTasks().addTask(4, new MoveThroughVillageGoal(e, 1.05D));
		e.aeroTasks().addTask(5, new CelebrationGoal(e));
		e.aeroTasks().addTask(4, new LongDistancePatrolGoal(e, 0.7D, 0.595D));
	}

	/** 1.20's PatrollingMonster.finalizeSpawn: 6% are captains, and patrol members patrol. */
	public static void onInitialSpawn(EntityMob e) {
		if (!isRaider(e)) {
			return;
		}

		int type = e.aeroSpawnType;
		// (1.20: any raider can join a raid it comes across, but witches that just spawned in the wild)
		e.aeroCanJoinRaid = !(e instanceof EntityWitch) || type != SPAWN_OTHER;

		if (type != SPAWN_PATROL && type != SPAWN_EVENT && type != SPAWN_STRUCTURE && e.getRNG().nextFloat() < 0.06F
				&& canBeLeader(e)) {
			e.aeroPatrolLeader = true;
		}

		if (e.aeroPatrolLeader) {
			e.setItemStackToSlot(EntityEquipmentSlot.HEAD, AeroRaids.ominousBanner());
			e.setDropChance(EntityEquipmentSlot.HEAD, 2.0F);
		}

		if (type == SPAWN_PATROL) {
			e.aeroPatrolling = true;
		}
	}

	public static void findPatrolTarget(EntityMob e) {
		e.aeroPatrolTarget = new BlockPos(e).add(-500 + e.getRNG().nextInt(1000), 0, -500 + e.getRNG().nextInt(1000));
		e.aeroPatrolling = true;
	}

	/** 1.20's Raider.aiStep (the server side). */
	public static void tick(EntityMob e) {
		if (!e.isEntityAlive()) {
			return;
		}

		AeroRaids.Raid raid = raidOf(e);

		if (e.aeroRaidId != 0) {
			if (raid == null) {
				e.aeroRaidId = 0; // (the raid is over)
			} else if (!raid.contains(e)) {
				raid.addWaveMob(e.aeroWave, e, false); // (loaded from a save)

				if (e.aeroPatrolLeader) {
					raid.setLeader(e.aeroWave, e);
				}
			}
		}

		if (e.aeroCanJoinRaid) {
			if (raid == null) {
				if (e.world.getTotalWorldTime() % 20L == 0L) {
					AeroRaids.Raid near = AeroRaids.get(e.world).getRaidAt(new BlockPos(e));

					if (near != null && AeroRaids.canJoinRaid(e, near)) {
						near.joinRaid(near.getGroupsSpawned(), e, null, true);
					}
				}
			} else {
				EntityLivingBase t = e.getAttackTarget();

				if (t instanceof EntityPlayer || t instanceof net.minecraft.entity.monster.EntityIronGolem) {
					e.aeroResetIdle();
				}
			}
		}

		if (e instanceof AbstractIllager) {
			boolean celebrating = raid != null && raid.isLoss() && e.aeroCelebrating;

			if (((AbstractIllager) e).aeroIsCelebrating() != celebrating) {
				((AbstractIllager) e).aeroSetCelebrating(celebrating);
			}
		}
	}

	/**
	 * 1.20's Raider.die: leaving the raid (its killer becomes a hero), and a
	 * captain killed by a player outside a raid gives that player Bad Omen
	 * (one level more, up to V).
	 */
	public static void die(EntityMob e, DamageSource cause) {
		Entity killer = cause.getEntity();
		AeroRaids.Raid raid = raidOf(e);

		if (raid != null) {
			if (e.aeroPatrolLeader) {
				raid.removeLeader(e.aeroWave);
			}

			if (killer instanceof EntityPlayer) {
				raid.addHeroOfTheVillage(killer);
			}

			raid.removeFromRaid(e, false);
		}

		if (e.aeroPatrolLeader && raid == null && AeroRaids.get(e.world).getRaidAt(new BlockPos(e)) == null) {
			ItemStack head = e.getItemStackFromSlot(EntityEquipmentSlot.HEAD);
			EntityPlayer player = null;

			if (killer instanceof EntityPlayer) {
				player = (EntityPlayer) killer;
			} else if (killer instanceof EntityWolf && ((EntityWolf) killer).isTamed()
					&& ((EntityWolf) killer).getOwner() instanceof EntityPlayer) {
				player = (EntityPlayer) ((EntityWolf) killer).getOwner();
			}

			// Aero Client (Minecraft 1.20): Voluntary Exile, a raid captain killed by a player
			if (AeroRaids.isOminousBanner(head) && killer instanceof EntityPlayer) {
				net.minecraft.advancements.critereon.AeroEventTrigger.fire((EntityPlayer) killer, "adventure/voluntary_exile");
			}

			if (AeroRaids.isOminousBanner(head) && player != null) {
				PotionEffect old = player.getActivePotionEffect(AeroPotions.BAD_OMEN);
				int level = 1;

				if (old != null) {
					level += old.getAmplifier();
					player.removeActivePotionEffect(AeroPotions.BAD_OMEN);
				} else {
					--level;
				}

				level = MathHelper.clamp(level, 0, 4);

				if (!AeroRaids.raidsDisabled(e.world)) {
					player.addPotionEffect(new PotionEffect(AeroPotions.BAD_OMEN, 120000, level, false, false));
				}
			}
		}
	}

	/**
	 * Raid members never despawn, patrollers only 128+ blocks from every
	 * player (their idle time still resets near a player). Returns true if
	 * handled.
	 */
	public static boolean despawn(EntityMob e) {
		boolean inRaid = e.aeroRaidId != 0 && raidOf(e) != null;

		if (!inRaid && !e.aeroPatrolling) {
			return false;
		}

		Entity p = e.world.getClosestPlayerToEntity(e, -1.0D);

		if (p != null) {
			double d = p.getDistanceSqToEntity(e);

			if (!inRaid && d > 16384.0D && !e.isNoDespawnRequired()) {
				e.setDead();
			} else if (d < 1024.0D) {
				e.aeroResetIdle();
			}
		}

		return true;
	}

	/** 1.20's applyRaidBuffs: crossbows (Quick Charge, Multishot) and axes (Sharpness) by wave. */
	public static void applyRaidBuffs(EntityMob e, AeroRaids.Raid raid, int wave) {
		if (e instanceof EntityPillager) {
			if (e.getRNG().nextFloat() <= raid.getEnchantOdds()) {
				ItemStack crossbow = new ItemStack(net.minecraft.item.AeroItems.CROSSBOW);
				Map<Enchantment, Integer> map = new HashMap<Enchantment, Integer>();

				if (wave > AeroRaids.Raid.getNumGroups(net.minecraft.world.EnumDifficulty.NORMAL)) {
					map.put(Enchantment.getEnchantmentByLocation("quick_charge"), Integer.valueOf(2));
				} else if (wave > AeroRaids.Raid.getNumGroups(net.minecraft.world.EnumDifficulty.EASY)) {
					map.put(Enchantment.getEnchantmentByLocation("quick_charge"), Integer.valueOf(1));
				}

				map.put(Enchantment.getEnchantmentByLocation("multishot"), Integer.valueOf(1));
				enchant(crossbow, map);
				e.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, crossbow);
			}
		} else if (e instanceof EntityVindicator) {
			ItemStack axe = new ItemStack(Items.IRON_AXE);
			int level = wave > AeroRaids.Raid.getNumGroups(net.minecraft.world.EnumDifficulty.NORMAL) ? 2 : 1;

			if (e.getRNG().nextFloat() <= raid.getEnchantOdds()) {
				Map<Enchantment, Integer> map = new HashMap<Enchantment, Integer>();
				map.put(Enchantment.getEnchantmentByLocation("sharpness"), Integer.valueOf(level));
				enchant(axe, map);
			}

			e.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, axe);
		}
	}

	private static void enchant(ItemStack stack, Map<Enchantment, Integer> map) {
		Map<Enchantment, Integer> m = new HashMap<Enchantment, Integer>();

		for (Map.Entry<Enchantment, Integer> en : map.entrySet()) {
			if (en.getKey() != null) {
				m.put(en.getKey(), en.getValue());
			}
		}

		net.minecraft.enchantment.EnchantmentHelper.setEnchantments(m, stack);
	}

	public static SoundEvent celebrateSound(EntityMob e) {
		if (e instanceof EntityPillager) {
			return AeroSounds.PILLAGER_CELEBRATE;
		} else if (e instanceof EntityVindicator) {
			return AeroSounds.VINDICATOR_CELEBRATE;
		} else if (e instanceof EntityEvoker) {
			return AeroSounds.EVOKER_CELEBRATE;
		} else if (e instanceof EntityWitch) {
			return AeroSounds.WITCH_CELEBRATE;
		} else if (e instanceof EntityRavager) {
			return AeroSounds.RAVAGER_CELEBRATE;
		}

		return SoundEvents.ENTITY_ILLUSION_ILLAGER_AMBIENT;
	}

	public static void writeNBT(EntityMob e, NBTTagCompound t) {
		if (!isRaider(e)) {
			return;
		}

		t.setInteger("Wave", e.aeroWave);
		t.setBoolean("CanJoinRaid", e.aeroCanJoinRaid);

		if (e.aeroRaidId != 0) {
			t.setInteger("RaidId", e.aeroRaidId);
		}

		if (e.aeroPatrolTarget != null) {
			NBTTagCompound p = new NBTTagCompound();
			p.setInteger("X", e.aeroPatrolTarget.getX());
			p.setInteger("Y", e.aeroPatrolTarget.getY());
			p.setInteger("Z", e.aeroPatrolTarget.getZ());
			t.setTag("PatrolTarget", p);
		}

		t.setBoolean("PatrolLeader", e.aeroPatrolLeader);
		t.setBoolean("Patrolling", e.aeroPatrolling);
	}

	public static void readNBT(EntityMob e, NBTTagCompound t) {
		if (!isRaider(e)) {
			return;
		}

		e.aeroWave = t.getInteger("Wave");
		e.aeroCanJoinRaid = t.getBoolean("CanJoinRaid");
		e.aeroRaidId = t.hasKey("RaidId", 3) ? t.getInteger("RaidId") : 0;

		if (t.hasKey("PatrolTarget", 10)) {
			NBTTagCompound p = t.getCompoundTag("PatrolTarget");
			e.aeroPatrolTarget = new BlockPos(p.getInteger("X"), p.getInteger("Y"), p.getInteger("Z"));
		}

		e.aeroPatrolLeader = t.getBoolean("PatrolLeader");
		e.aeroPatrolling = t.getBoolean("Patrolling");
	}

	// ---------------------------------------------------------------- goals

	/** 1.20's Raider.ObtainRaidLeaderBannerGoal: with no captain in its wave, go and pick up an ominous banner. */
	static class ObtainBannerGoal extends EntityAIBase {
		private final EntityMob mob;

		ObtainBannerGoal(EntityMob mob) {
			this.mob = mob;
			this.setMutexBits(1);
		}

		private List<EntityItem> banners(double r, double up) {
			List<EntityItem> out = new ArrayList<EntityItem>();

			for (EntityItem it : this.mob.world.getEntitiesWithinAABB(EntityItem.class,
					this.mob.getEntityBoundingBox().expand(r, up, r))) {
				if (it.isEntityAlive() && AeroRaids.isOminousBanner(it.getEntityItem())) {
					out.add(it);
				}
			}

			return out;
		}

		public boolean shouldExecute() {
			AeroRaids.Raid raid = raidOf(this.mob);

			if (raid != null && raid.isActive() && !raid.isOver() && canBeLeader(this.mob)
					&& !AeroRaids.isOminousBanner(this.mob.getItemStackFromSlot(EntityEquipmentSlot.HEAD))) {
				EntityMob leader = raid.getLeader(this.mob.aeroWave);

				if (leader == null || !leader.isEntityAlive()) {
					List<EntityItem> l = this.banners(16.0D, 8.0D);

					if (!l.isEmpty()) {
						return this.mob.getNavigator().tryMoveToEntityLiving(l.get(0), 1.15D);
					}
				}
			}

			return false;
		}

		public void updateTask() {
			List<EntityItem> l = this.banners(1.414D, 1.414D);

			if (!l.isEmpty()) {
				AeroRaids.Raid raid = raidOf(this.mob);

				if (raid != null && raid.getLeader(this.mob.aeroWave) == null) {
					EntityItem it = l.get(0);
					ItemStack old = this.mob.getItemStackFromSlot(EntityEquipmentSlot.HEAD);

					if (!old.func_190926_b()) {
						this.mob.entityDropItem(old, 0.0F);
					}

					this.mob.onItemPickup(it, it.getEntityItem().func_190916_E());
					this.mob.setItemStackToSlot(EntityEquipmentSlot.HEAD, it.getEntityItem());
					it.setDead();
					raid.setLeader(this.mob.aeroWave, this.mob);
					this.mob.aeroPatrolLeader = true;
				}
			}
		}
	}

	/** 1.20's PathfindToRaidGoal: walk towards the raid's village, recruiting raiders on the way. */
	static class PathfindToRaidGoal extends EntityAIBase {
		private final EntityMob mob;
		private int recruitmentTick;

		PathfindToRaidGoal(EntityMob mob) {
			this.mob = mob;
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			AeroRaids.Raid raid = raidOf(this.mob);
			return this.mob.getAttackTarget() == null && !this.mob.isBeingRidden() && raid != null && raid.isActive()
					&& !raid.isOver() && !AeroRaids.isVillage(this.mob.world, new BlockPos(this.mob));
		}

		public boolean continueExecuting() {
			AeroRaids.Raid raid = raidOf(this.mob);
			return raid != null && raid.isActive() && !raid.isOver()
					&& !AeroRaids.isVillage(this.mob.world, new BlockPos(this.mob));
		}

		public void updateTask() {
			AeroRaids.Raid raid = raidOf(this.mob);

			if (raid == null) {
				return;
			}

			if (this.mob.ticksExisted > this.recruitmentTick) {
				this.recruitmentTick = this.mob.ticksExisted + 20;

				if (raid.isActive()) {
					for (EntityMob other : this.mob.world.getEntitiesWithinAABB(EntityMob.class,
							this.mob.getEntityBoundingBox().expandXyz(16.0D))) {
						if (isRaider(other) && raidOf(other) == null && AeroRaids.canJoinRaid(other, raid)) {
							raid.joinRaid(raid.getGroupsSpawned(), other, null, true);
						}
					}
				}
			}

			if (this.mob.getNavigator().noPath()) {
				BlockPos c = raid.getCenter();
				Vec3d v = RandomPositionGenerator.findRandomTargetBlockTowards(this.mob, 15, 4,
						new Vec3d(c.getX() + 0.5D, c.getY(), c.getZ() + 0.5D));

				if (v != null) {
					this.mob.getNavigator().tryMoveToXYZ(v.xCoord, v.yCoord, v.zCoord, 1.0D);
				}
			}
		}
	}

	/** 1.20's RaiderMoveThroughVillageGoal: in the village, go from bed to bed (its homes). */
	static class MoveThroughVillageGoal extends EntityAIBase {
		private final EntityMob mob;
		private final double speed;
		private BlockPos poiPos;
		private final List<BlockPos> visited = new ArrayList<BlockPos>();
		private boolean stuck;

		MoveThroughVillageGoal(EntityMob mob, double speed) {
			this.mob = mob;
			this.speed = speed;
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			if (this.visited.size() > 2) {
				this.visited.remove(0);
			}

			AeroRaids.Raid raid = raidOf(this.mob);
			return raid != null && raid.isActive() && !raid.isOver() && this.hasSuitablePoi()
					&& this.mob.getAttackTarget() == null;
		}

		private boolean hasSuitablePoi() {
			// (1.20: a random home (bed) within 48 blocks it hasn't been to)
			List<net.minecraft.world.AeroPoi.Record> homes = new ArrayList<net.minecraft.world.AeroPoi.Record>();

			for (net.minecraft.world.AeroPoi.Record r : net.minecraft.world.AeroPoi.get(this.mob.world).inRange(
					t -> t == net.minecraft.world.AeroPoi.Type.HOME, new BlockPos(this.mob), 48,
					net.minecraft.world.AeroPoi.Occupancy.ANY)) {
				if (!this.visited.contains(r.pos)) {
					homes.add(r);
				}
			}

			this.poiPos = homes.isEmpty() ? null : homes.get(this.mob.getRNG().nextInt(homes.size())).pos;
			return this.poiPos != null;
		}

		public boolean continueExecuting() {
			if (this.mob.getNavigator().noPath()) {
				return false;
			}

			return this.mob.getAttackTarget() == null && this.poiPos != null
					&& this.poiPos.distanceSqToCenter(this.mob.posX, this.mob.posY, this.mob.posZ) > (this.mob.width + 2.0D)
							* (this.mob.width + 2.0D)
					&& !this.stuck;
		}

		public void startExecuting() {
			this.mob.aeroResetIdle();
			this.mob.getNavigator().tryMoveToXYZ(this.poiPos.getX() + 0.5D, this.poiPos.getY(), this.poiPos.getZ() + 0.5D,
					this.speed);
			this.stuck = false;
		}

		public void resetTask() {
			if (this.poiPos != null && this.poiPos.distanceSqToCenter(this.mob.posX, this.mob.posY, this.mob.posZ) < 4.0D) {
				this.visited.add(this.poiPos);
			}
		}

		public void updateTask() {
			if (this.mob.getNavigator().noPath()) {
				Vec3d target = new Vec3d(this.poiPos.getX() + 0.5D, this.poiPos.getY(), this.poiPos.getZ() + 0.5D);
				Vec3d v = RandomPositionGenerator.findRandomTargetBlockTowards(this.mob, 16, 7, target);

				if (v == null) {
					v = RandomPositionGenerator.findRandomTargetBlockTowards(this.mob, 8, 7, target);
				}

				if (v == null) {
					this.stuck = true;
					return;
				}

				this.mob.getNavigator().tryMoveToXYZ(v.xCoord, v.yCoord, v.zCoord, this.speed);
			}
		}
	}

	/** 1.20's RaiderCelebration: when the village lost, stay put, cheer and jump. */
	static class CelebrationGoal extends EntityAIBase {
		private final EntityMob mob;

		CelebrationGoal(EntityMob mob) {
			this.mob = mob;
			this.setMutexBits(3);
		}

		public boolean shouldExecute() {
			AeroRaids.Raid raid = raidOf(this.mob);
			return this.mob.isEntityAlive() && this.mob.getAttackTarget() == null && raid != null && raid.isLoss();
		}

		public void startExecuting() {
			this.mob.aeroCelebrating = true;
			this.mob.getNavigator().clearPathEntity();
		}

		public void resetTask() {
			this.mob.aeroCelebrating = false;
		}

		public void updateTask() {
			if (!this.mob.isSilent() && this.mob.getRNG().nextInt(100) == 0) {
				this.mob.playSound(celebrateSound(this.mob), 1.0F,
						(this.mob.getRNG().nextFloat() - this.mob.getRNG().nextFloat()) * 0.2F + 1.0F);
			}

			if (!this.mob.isRiding() && this.mob.getRNG().nextInt(50) == 0) {
				this.mob.getJumpHelper().setJumping();
			}
		}
	}

	/** 1.20's PatrollingMonster.LongDistancePatrolGoal: the captain leads, the others follow, to a far point. */
	static class LongDistancePatrolGoal extends EntityAIBase {
		private final EntityMob mob;
		private final double speed, leaderSpeed;
		private long cooldownUntil = -1L;

		LongDistancePatrolGoal(EntityMob mob, double speed, double leaderSpeed) {
			this.mob = mob;
			this.speed = speed;
			this.leaderSpeed = leaderSpeed;
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			boolean cooling = this.mob.world.getTotalWorldTime() < this.cooldownUntil;
			return this.mob.aeroPatrolling && this.mob.getAttackTarget() == null && !this.mob.isBeingRidden()
					&& this.mob.aeroPatrolTarget != null && !cooling;
		}

		private List<EntityMob> companions() {
			List<EntityMob> out = new ArrayList<EntityMob>();

			for (EntityMob o : this.mob.world.getEntitiesWithinAABB(EntityMob.class,
					this.mob.getEntityBoundingBox().expandXyz(16.0D))) {
				if (o != this.mob && isRaider(o) && o.aeroRaidId == 0) {
					out.add(o);
				}
			}

			return out;
		}

		public void updateTask() {
			boolean leader = this.mob.aeroPatrolLeader;

			if (!this.mob.getNavigator().noPath()) {
				return;
			}

			List<EntityMob> list = this.companions();

			if (this.mob.aeroPatrolling && list.isEmpty()) {
				this.mob.aeroPatrolling = false;
			} else if (leader && this.mob.aeroPatrolTarget.distanceSqToCenter(this.mob.posX, this.mob.posY,
					this.mob.posZ) < 100.0D) {
				findPatrolTarget(this.mob);
			} else {
				BlockPos t = this.mob.aeroPatrolTarget;
				double tx = t.getX() + 0.5D, tz = t.getZ() + 0.5D;
				double ox = this.mob.posX - tx, oz = this.mob.posZ - tz;
				// (vec.yRot(90): x' = x cos + z sin, z' = z cos - x sin, with 90 degrees)
				double rx = oz * 0.4D + tx, rz = -ox * 0.4D + tz;
				double dx = rx - this.mob.posX, dz = rz - this.mob.posZ;
				double len = Math.sqrt(dx * dx + dz * dz);

				if (len < 1.0E-4D) {
					return;
				}

				BlockPos step = new BlockPos(this.mob.posX + dx / len * 10.0D, this.mob.posY, this.mob.posZ + dz / len * 10.0D);
				step = this.mob.world.getTopSolidOrLiquidBlock(step);

				if (!this.mob.getNavigator().tryMoveToXYZ(step.getX(), step.getY(), step.getZ(),
						leader ? this.leaderSpeed : this.speed)) {
					this.moveRandomly();
					this.cooldownUntil = this.mob.world.getTotalWorldTime() + 200L;
				} else if (leader) {
					for (EntityMob o : list) {
						o.aeroPatrolTarget = step;
						o.aeroPatrolling = true;
					}
				}
			}
		}

		private void moveRandomly() {
			BlockPos p = new BlockPos(this.mob).add(-8 + this.mob.getRNG().nextInt(16), 0, -8 + this.mob.getRNG().nextInt(16));
			p = this.mob.world.getTopSolidOrLiquidBlock(p);
			this.mob.getNavigator().tryMoveToXYZ(p.getX(), p.getY(), p.getZ(), this.speed);
		}
	}
}
