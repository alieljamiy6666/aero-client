package net.minecraft.entity.monster;

import com.google.common.base.Predicate;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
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
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the zoglin, what a hoglin becomes after 15
 * seconds out of the Nether. An undead hoglin that attacks every creature
 * near it (players and mobs, but not creepers or other zoglins), throws them
 * like a hoglin, and drops rotten flesh. It never spawns on its own.
 */
public class EntityZoglin extends EntityHoglin {
	public EntityZoglin(World worldIn) {
		super(worldIn);
		this.experienceValue = 5;
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new EntityAISwimming(this));
		this.tasks.addTask(2, new EntityAIAttackMelee(this, 1.0D, true));
		this.tasks.addTask(5, new EntityAIWanderAvoidWater(this, 0.4D));
		this.tasks.addTask(6, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
		this.tasks.addTask(7, new EntityAILookIdle(this));
		this.targetTasks.addTask(1, new EntityAIHurtByTarget(this, false, new Class[0]));
		this.targetTasks.addTask(2, new EntityAINearestAttackableTarget<EntityPlayer>(this, EntityPlayer.class, 10, true,
				false, (Predicate<EntityPlayer>) null));
		// 1.20's Zoglin.isTargetable: anything but zoglins and creepers
		this.targetTasks.addTask(3, new EntityAINearestAttackableTarget<EntityLivingBase>(this, EntityLivingBase.class,
				10, true, false, new Predicate<EntityLivingBase>() {
					public boolean apply(EntityLivingBase e) {
						return e != null && !(e instanceof EntityZoglin) && !(e instanceof EntityCreeper)
								&& !(e instanceof EntityPlayer) && !(e instanceof net.minecraft.entity.item.EntityArmorStand);
					}
				}));
	}

	/** Zoglins only come from hoglins. */
	public boolean getCanSpawnHere() {
		return false;
	}

	public boolean isConverting() {
		return false;
	}

	public EnumCreatureAttribute getCreatureAttribute() {
		return EnumCreatureAttribute.UNDEAD;
	}

	/** 1.20's entities/zoglin loot: 1-3 rotten flesh. */
	protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
		int n = 1 + this.rand.nextInt(3) + (lootingModifier > 0 ? this.rand.nextInt(lootingModifier + 1) : 0);
		this.dropItem(Items.ROTTEN_FLESH, n);
	}

	protected SoundEvent attackSound() {
		return AeroSounds.ZOGLIN_ATTACK;
	}

	protected SoundEvent getAmbientSound() {
		return this.getAttackTarget() != null ? AeroSounds.ZOGLIN_ANGRY : AeroSounds.ZOGLIN_AMBIENT;
	}

	protected SoundEvent getHurtSound(DamageSource source) {
		return AeroSounds.ZOGLIN_HURT;
	}

	protected SoundEvent getDeathSound() {
		return AeroSounds.ZOGLIN_DEATH;
	}

	protected void playStepSound(BlockPos pos, net.minecraft.block.Block blockIn) {
		this.playSound(AeroSounds.ZOGLIN_STEP, 0.15F, 1.0F);
	}
}
