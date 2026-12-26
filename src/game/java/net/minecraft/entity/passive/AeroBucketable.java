package net.minecraft.entity.passive;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;

/**
 * Aero Client (Minecraft 1.20): a mob that can be scooped up in a water
 * bucket (1.20's Bucketable): axolotls and tropical fish. The bucket keeps the
 * mob's health and the rest (its name is the bucket's name), and a mob let out
 * of a bucket never despawns.
 */
public interface AeroBucketable {
	boolean isFromBucket();

	void setFromBucket(boolean fromBucket);

	/** Writes what the bucket remembers about the mob into the bucket's data. */
	void saveToBucketTag(NBTTagCompound tag);

	/** Reads it back when the mob is let out of the bucket. */
	void loadFromBucketTag(NBTTagCompound tag);

	ItemStack getBucketItemStack();

	SoundEvent getPickupSound();

	/** 1.20's Bucketable.saveDefaultDataToBucketTag. */
	static void saveDefaultData(EntityLiving mob, NBTTagCompound tag) {
		if (mob.isAIDisabled()) {
			tag.setBoolean("NoAI", true);
		}

		if (mob.isSilent()) {
			tag.setBoolean("Silent", true);
		}

		if (mob.hasNoGravity()) {
			tag.setBoolean("NoGravity", true);
		}

		if (mob.isGlowing()) {
			tag.setBoolean("Glowing", true);
		}

		tag.setFloat("Health", mob.getHealth());
	}

	/** 1.20's Bucketable.loadDefaultDataFromBucketTag. */
	static void loadDefaultData(EntityLiving mob, NBTTagCompound tag) {
		if (tag.hasKey("NoAI")) {
			mob.setNoAI(tag.getBoolean("NoAI"));
		}

		if (tag.hasKey("Silent")) {
			mob.setSilent(tag.getBoolean("Silent"));
		}

		if (tag.hasKey("NoGravity")) {
			mob.setNoGravity(tag.getBoolean("NoGravity"));
		}

		if (tag.hasKey("Glowing")) {
			mob.setGlowing(tag.getBoolean("Glowing"));
		}

		if (tag.hasKey("Health", 99)) {
			mob.setHealth(tag.getFloat("Health"));
		}
	}

	/**
	 * 1.20's Bucketable.bucketMobPickup: a player with a water bucket scoops up
	 * the mob. Returns whether it did.
	 */
	static boolean pickup(EntityPlayer player, EnumHand hand, EntityLiving mob) {
		ItemStack held = player.getHeldItem(hand);

		if (held.getItem() != Items.WATER_BUCKET || !mob.isEntityAlive()) {
			return false;
		}

		AeroBucketable b = (AeroBucketable) mob;
		mob.playSound(b.getPickupSound(), 1.0F, 1.0F);

		if (!mob.world.isRemote) {
			ItemStack bucket = b.getBucketItemStack();
			// Aero Client (Minecraft 1.20): filled_bucket, for its advancements
			net.minecraft.advancements.critereon.AeroEventTrigger.fire(player, "filled_bucket:" + net.minecraft.item.Item.REGISTRY.getNameForObject(bucket.getItem()).getResourcePath());
			NBTTagCompound tag = new NBTTagCompound();
			b.saveToBucketTag(tag);
			bucket.setTagCompound(tag);

			if (mob.hasCustomName()) {
				bucket.setStackDisplayName(mob.getCustomNameTag());
			}

			// (1.20's ItemUtils.createFilledResult: in Creative the water bucket stays)
			if (!player.capabilities.isCreativeMode) {
				held.func_190918_g(1);
			}

			if (held.func_190926_b()) {
				player.setHeldItem(hand, bucket);
			} else if (!player.inventory.addItemStackToInventory(bucket)) {
				player.dropItem(bucket, false);
			}

			mob.setDead();
		}

		return true;
	}
}
