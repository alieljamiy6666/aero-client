package net.minecraft.entity.monster;

import javax.annotation.Nullable;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntitySpectralArrow;
import net.minecraft.entity.projectile.EntityTippedArrow;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.datafix.DataFixer;
import net.minecraft.world.World;
import net.minecraft.world.storage.loot.LootTableList;

public class EntitySkeleton extends AbstractSkeleton {
	/** Aero Client (Minecraft 1.20): turning into a stray (it shakes meanwhile). */
	private static final net.minecraft.network.datasync.DataParameter<Boolean> AERO_CONVERTING = net.minecraft.network.datasync.EntityDataManager
			.<Boolean>createKey(13, net.minecraft.network.datasync.DataSerializers.BOOLEAN);
	private int aeroInPowderSnowTime = -1;
	private int aeroConversionTime;

	public EntitySkeleton(World worldIn) {
		super(worldIn);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(AERO_CONVERTING, Boolean.FALSE);
	}

	public boolean aeroIsConverting() {
		return this.dataManager.get(AERO_CONVERTING).booleanValue();
	}

	/**
	 * Aero Client (Minecraft 1.20): 7 seconds in powder snow start a skeleton
	 * turning into a stray, which takes 15 more.
	 */
	public void onUpdate() {
		if (!this.world.isRemote && this.isEntityAlive() && !this.isAIDisabled()) {
			if (this.aeroInPowderSnow || this.aeroWasInPowderSnow) {
				if (this.aeroIsConverting()) {
					if (--this.aeroConversionTime < 0) {
						this.aeroConvertToStray();
						return;
					}
				} else if (++this.aeroInPowderSnowTime >= 140) {
					this.aeroConversionTime = 300;
					this.dataManager.set(AERO_CONVERTING, Boolean.TRUE);
				}
			} else {
				this.aeroInPowderSnowTime = -1;
				this.dataManager.set(AERO_CONVERTING, Boolean.FALSE);
			}
		}

		super.onUpdate();
	}

	private void aeroConvertToStray() {
		EntityStray stray = new EntityStray(this.world);
		stray.copyLocationAndAnglesFrom(this);
		stray.setNoAI(this.isAIDisabled());

		if (this.hasCustomName()) {
			stray.setCustomNameTag(this.getCustomNameTag());
			stray.setAlwaysRenderNameTag(this.getAlwaysRenderNameTag());
		}

		if (this.isNoDespawnRequired()) {
			stray.enablePersistence();
		}

		for (EntityEquipmentSlot slot : EntityEquipmentSlot.values()) {
			ItemStack st = this.getItemStackFromSlot(slot);

			if (!st.func_190926_b()) {
				stray.setItemStackToSlot(slot, st.copy());
			}
		}

		this.world.removeEntity(this);
		this.world.spawnEntityInWorld(stray);

		if (!this.isSilent()) {
			this.world.playSound((net.minecraft.entity.player.EntityPlayer) null, stray.posX, stray.posY, stray.posZ,
					net.minecraft.init.AeroSounds.SKELETON_CONVERTED_TO_STRAY, this.getSoundCategory(), 2.0F,
					(this.rand.nextFloat() - this.rand.nextFloat()) * 0.2F + 1.0F);
		}
	}

	public void writeEntityToNBT(net.minecraft.nbt.NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		compound.setInteger("StrayConversionTime", this.aeroIsConverting() ? this.aeroConversionTime : -1);
	}

	public void readEntityFromNBT(net.minecraft.nbt.NBTTagCompound compound) {
		super.readEntityFromNBT(compound);

		if (compound.hasKey("StrayConversionTime", 99) && compound.getInteger("StrayConversionTime") > -1) {
			this.aeroConversionTime = compound.getInteger("StrayConversionTime");
			this.dataManager.set(AERO_CONVERTING, Boolean.TRUE);
		}
	}

	public static void registerFixesSkeleton(DataFixer fixer) {
		EntityLiving.registerFixesMob(fixer, EntitySkeleton.class);
	}

	@Nullable
	protected ResourceLocation getLootTable() {
		return LootTableList.ENTITIES_SKELETON;
	}

	protected SoundEvent getAmbientSound() {
		return SoundEvents.ENTITY_SKELETON_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource p_184601_1_) {
		return SoundEvents.ENTITY_SKELETON_HURT;
	}

	protected SoundEvent getDeathSound() {
		return SoundEvents.ENTITY_SKELETON_DEATH;
	}

	SoundEvent func_190727_o() {
		return SoundEvents.ENTITY_SKELETON_STEP;
	}

	/**
	 * Called when the mob's health reaches 0.
	 */
	public void onDeath(DamageSource cause) {
		super.onDeath(cause);

		if (cause.getEntity() instanceof EntityCreeper) {
			EntityCreeper entitycreeper = (EntityCreeper) cause.getEntity();

			if (entitycreeper.getPowered() && entitycreeper.isAIEnabled()) {
				entitycreeper.incrementDroppedSkulls();
				this.entityDropItem(new ItemStack(Items.SKULL, 1, 0), 0.0F);
			}
		}
	}

	protected EntityArrow func_190726_a(float p_190726_1_) {
		ItemStack itemstack = this.getItemStackFromSlot(EntityEquipmentSlot.OFFHAND);

		if (itemstack.getItem() == Items.SPECTRAL_ARROW) {
			EntitySpectralArrow entityspectralarrow = new EntitySpectralArrow(this.world, this);
			entityspectralarrow.func_190547_a(this, p_190726_1_);
			return entityspectralarrow;
		} else {
			EntityArrow entityarrow = super.func_190726_a(p_190726_1_);

			if (itemstack.getItem() == Items.TIPPED_ARROW && entityarrow instanceof EntityTippedArrow) {
				((EntityTippedArrow) entityarrow).setPotionEffect(itemstack);
			}

			return entityarrow;
		}
	}
}
