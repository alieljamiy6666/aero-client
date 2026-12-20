package net.minecraft.entity.passive;

import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.item.AeroItems;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the cod. Swims in schools of up to 8 in
 * oceans (lukewarm, cold and normal ones), drops raw cod.
 */
public class EntityCod extends EntityAeroFish {
	public EntityCod(World worldIn) {
		super(worldIn);
		this.setSize(0.5F, 0.3F);
	}

	protected boolean isSchooling() {
		return true;
	}

	protected SoundEvent getFlopSound() {
		return AeroSounds.COD_FLOP;
	}

	protected ItemStack getFishItem() {
		return new ItemStack(Items.FISH, 1, 0);
	}

	public ItemStack getBucketItemStack() {
		return new ItemStack(AeroItems.COD_BUCKET);
	}

	protected SoundEvent getHurtSound(DamageSource damageSourceIn) {
		return AeroSounds.COD_HURT;
	}

	protected SoundEvent getDeathSound() {
		return AeroSounds.COD_DEATH;
	}
}
