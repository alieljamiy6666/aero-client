package net.minecraft.entity.monster;

import javax.annotation.Nullable;

import com.google.common.base.Predicate;

import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the piglin brute. Only found in bastions, it
 * guards them with a golden axe, attacks every player (gold armor doesn't
 * help) and never barters. Outside the Nether it becomes a zombie pigman.
 */
public class EntityPiglinBrute extends EntityMob {
	private int timeOutsideNether;

	public EntityPiglinBrute(World worldIn) {
		super(worldIn);
		this.setSize(0.6F, 1.95F);
		this.experienceValue = 20;
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new EntityAISwimming(this));
		this.tasks.addTask(2, new EntityAIAttackMelee(this, 1.0D, false));
		this.tasks.addTask(5, new EntityAIWanderAvoidWater(this, 0.6D));
		this.tasks.addTask(6, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
		this.tasks.addTask(7, new EntityAILookIdle(this));
		this.targetTasks.addTask(1, new EntityAIHurtByTarget(this, true, new Class[0]));
		this.targetTasks.addTask(2, new EntityAINearestAttackableTarget<EntityPlayer>(this, EntityPlayer.class, 10, true,
				false, (Predicate<EntityPlayer>) null));
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(50.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.35D);
		this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(7.0D);
	}

	public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, @Nullable IEntityLivingData livingdata) {
		livingdata = super.onInitialSpawn(difficulty, livingdata);
		this.equip();
		return livingdata;
	}

	/** The brute's golden axe. */
	public void equip() {
		this.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_AXE));
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();

		if (!this.world.isRemote && !this.isAIDisabled()
				&& this.world.provider.getDimensionType() != net.minecraft.world.DimensionType.NETHER) {
			if (++this.timeOutsideNether > EntityPiglin.CONVERSION_TICKS) {
				EntityPiglin.zombify(this, AeroSounds.PIGLIN_BRUTE_CONVERTED_TO_ZOMBIFIED);
			}
		} else {
			this.timeOutsideNether = 0;
		}
	}

	protected SoundEvent getAmbientSound() {
		return this.getAttackTarget() != null ? AeroSounds.PIGLIN_BRUTE_ANGRY : AeroSounds.PIGLIN_BRUTE_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return AeroSounds.PIGLIN_BRUTE_HURT;
	}

	protected SoundEvent getDeathSound() {
		return AeroSounds.PIGLIN_BRUTE_DEATH;
	}

	protected void playStepSound(BlockPos pos, net.minecraft.block.Block blockIn) {
		this.playSound(AeroSounds.PIGLIN_BRUTE_STEP, 0.15F, 1.0F);
	}

	public float getEyeHeight() {
		return 1.79F;
	}

	public double getYOffset() {
		return -0.45D;
	}

	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		compound.setInteger("TimeInOverworld", this.timeOutsideNether);
	}

	public void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		this.timeOutsideNether = compound.getInteger("TimeInOverworld");
	}
}
