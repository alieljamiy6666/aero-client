package net.minecraft.entity.ai;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroPotions;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.loot.LootContext;
import net.minecraft.world.storage.loot.LootTable;

/**
 * Aero Client (Minecraft 1.20): GiveGiftToHero. Every 30 seconds to 5.5
 * minutes a villager walks up to a player with Hero of the Village it can see
 * and throws them a gift from its job's loot table
 * (gameplay/hero_of_the_village/JOB_gift); babies give a poppy, villagers
 * without a job wheat seeds.
 */
public class EntityAIAeroHeroGift extends EntityAIBase {
	private final EntityVillager villager;
	private int timeUntilNextGift = 600;
	private EntityPlayer hero;
	private boolean done;
	private int ticks;

	public EntityAIAeroHeroGift(EntityVillager villager) {
		this.villager = villager;
		this.setMutexBits(3);
	}

	private EntityPlayer visibleHero() {
		EntityPlayer best = null;
		double bestD = 64.0D * 64.0D;

		for (EntityPlayer p : this.villager.world.playerEntities) {
			if (AeroPotions.HERO_OF_THE_VILLAGE != null && p.isPotionActive(AeroPotions.HERO_OF_THE_VILLAGE)
					&& !p.isSpectator() && this.villager.canEntityBeSeen(p)) {
				double d = this.villager.getDistanceSqToEntity(p);

				if (d < bestD) {
					best = p;
					bestD = d;
				}
			}
		}

		return best;
	}

	public boolean shouldExecute() {
		if (this.villager.isTrading()) {
			return false;
		}

		EntityPlayer h = this.visibleHero();

		if (h == null) {
			return false;
		}

		if (this.timeUntilNextGift > 0) {
			--this.timeUntilNextGift;
			return false;
		}

		this.hero = h;
		return true;
	}

	public boolean continueExecuting() {
		return this.hero != null && this.hero.isEntityAlive() && !this.done
				&& this.hero.isPotionActive(AeroPotions.HERO_OF_THE_VILLAGE) && this.ticks < 600;
	}

	public void startExecuting() {
		this.done = false;
		this.ticks = 0;
	}

	public void resetTask() {
		this.timeUntilNextGift = 600 + this.villager.getRNG().nextInt(6001);
		this.hero = null;
		this.villager.getNavigator().clearPathEntity();
	}

	public void updateTask() {
		++this.ticks;
		this.villager.getLookHelper().setLookPositionWithEntity(this.hero, 30.0F, 30.0F);

		if (this.villager.getDistanceSqToEntity(this.hero) <= 25.0D) {
			this.villager.getNavigator().clearPathEntity();

			if (++this.ticks > 20 && !this.done) {
				this.throwGift();
				this.done = true;
			}
		} else if (this.villager.getNavigator().noPath() || this.ticks % 20 == 0) {
			this.villager.getNavigator().tryMoveToEntityLiving(this.hero, 0.5D);
		}
	}

	private List<ItemStack> gifts() {
		List<ItemStack> out = new ArrayList<ItemStack>();

		if (this.villager.isChild()) {
			out.add(new ItemStack(Blocks.RED_FLOWER));
			return out;
		}

		String job = this.villager.aeroCareerName();

		if (job == null || "nitwit".equals(job) || !(this.villager.world instanceof WorldServer)) {
			out.add(new ItemStack(Items.WHEAT_SEEDS));
			return out;
		}

		WorldServer w = (WorldServer) this.villager.world;
		LootTable t = w.getLootTableManager()
				.getLootTableFromLocation(new ResourceLocation("gameplay/hero_of_the_village/" + job + "_gift"));
		LootContext ctx = new LootContext.Builder(w).withLootedEntity(this.villager).build();
		out.addAll(t.generateLootForPools(this.villager.getRNG(), ctx));

		if (out.isEmpty()) {
			out.add(new ItemStack(Items.WHEAT_SEEDS));
		}

		return out;
	}

	private void throwGift() {
		for (ItemStack s : this.gifts()) {
			// 1.20's BehaviorUtils.throwItem: from just below its eyes, towards the hero
			double y = this.villager.posY + this.villager.getEyeHeight() - 0.3D;
			EntityItem it = new EntityItem(this.villager.world, this.villager.posX, y, this.villager.posZ, s);
			Vec3d v = new Vec3d(this.hero.posX - this.villager.posX, this.hero.posY - this.villager.posY,
					this.hero.posZ - this.villager.posZ).normalize();
			it.motionX = v.xCoord * 0.3D;
			it.motionY = v.yCoord * 0.3D;
			it.motionZ = v.zCoord * 0.3D;
			it.setDefaultPickupDelay();
			this.villager.world.spawnEntityInWorld(it);
		}
	}
}
