package net.minecraft.entity.passive;

import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.item.AeroItems;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the salmon. Swims in schools of up to 5 in
 * rivers and cold and frozen oceans, drops raw salmon.
 */
public class EntitySalmon extends EntityAeroFish {
	public EntitySalmon(World worldIn) {
		super(worldIn);
		this.setSize(0.7F, 0.4F);
	}

	protected boolean isSchooling() {
		return true;
	}

	public int getMaxSchoolSize() {
		return 5;
	}

	protected SoundEvent getFlopSound() {
		return AeroSounds.SALMON_FLOP;
	}

	protected ItemStack getFishItem() {
		return new ItemStack(Items.FISH, 1, 1);
	}

	public ItemStack getBucketItemStack() {
		return new ItemStack(AeroItems.SALMON_BUCKET);
	}

	protected SoundEvent getHurtSound(DamageSource damageSourceIn) {
		return AeroSounds.SALMON_HURT;
	}

	protected SoundEvent getDeathSound() {
		return AeroSounds.SALMON_DEATH;
	}
}
