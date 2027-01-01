package net.minecraft.entity.passive;

import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Items;
import net.minecraft.item.AeroItems;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the tadpole. Hatches from frogspawn, swims
 * about, flops out of water, follows slime balls (feeding it one makes it
 * grow up 10% sooner) and becomes a frog after 20 minutes, whose color comes
 * from where it grows up. A water bucket catches it.
 */
public class EntityTadpole extends EntityAeroFish {
	public static final int TICKS_TO_BE_FROG = 24000;
	private int age;

	public EntityTadpole(World worldIn) {
		super(worldIn);
		this.setSize(0.4F, 0.3F);
	}

	protected void applyEntityAttributes() {
		super.applyEntityAttributes();
		this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(6.0D);
		this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(1.0D);
	}

	protected void initEntityAI() {
		this.tasks.addTask(0, new AIPanic(this));
		this.tasks.addTask(2, new AITempt(this));
		this.tasks.addTask(4, new AISwim(this));
	}

	protected boolean isSchooling() {
		return false;
	}

	protected SoundEvent getFlopSound() {
		return AeroSounds.TADPOLE_FLOP;
	}

	protected ItemStack getFishItem() {
		return ItemStack.field_190927_a;
	}

	protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
	}

	public ItemStack getBucketItemStack() {
		return new ItemStack(AeroItems.TADPOLE_BUCKET);
	}

	public SoundEvent getPickupSound() {
		return AeroSounds.BUCKET_FILL_TADPOLE;
	}

	protected SoundEvent getHurtSound(DamageSource damageSourceIn) {
		return AeroSounds.TADPOLE_HURT;
	}

	protected SoundEvent getDeathSound() {
		return AeroSounds.TADPOLE_DEATH;
	}

	/** (tadpoles hatched from frogspawn don't despawn) */
	protected boolean canDespawn() {
		return false;
	}

	public int getAge() {
		return this.age;
	}

	public void setAge(int age) {
		this.age = age;
	}

	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		compound.setInteger("Age", this.age);
	}

	public void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		this.age = compound.getInteger("Age");
	}

	public void saveToBucketTag(NBTTagCompound tag) {
		super.saveToBucketTag(tag);
		tag.setInteger("Age", this.age);
	}

	public void loadFromBucketTag(NBTTagCompound tag) {
		super.loadFromBucketTag(tag);

		if (tag.hasKey("Age")) {
			this.age = tag.getInteger("Age");
		}
	}

	public void onLivingUpdate() {
		super.onLivingUpdate();

		if (!this.world.isRemote && this.isEntityAlive()) {
			++this.age;

			if (this.age >= TICKS_TO_BE_FROG) {
				this.growUp();
			}
		}
	}

	/** Into a frog, colored by where it is (keeping its name and NoAI). */
	public void growUp() {
		EntityFrog frog = new EntityFrog(this.world);
		frog.setLocationAndAngles(this.posX, this.posY, this.posZ, this.rotationYaw, this.rotationPitch);
		frog.onInitialSpawn(this.world.getDifficultyForLocation(new BlockPos(frog)), null);
		frog.setNoAI(this.isAIDisabled());

		if (this.hasCustomName()) {
			frog.setCustomNameTag(this.getCustomNameTag());
			frog.setAlwaysRenderNameTag(this.getAlwaysRenderNameTag());
		}

		frog.enablePersistence();
		this.playSound(AeroSounds.TADPOLE_GROW_UP, 0.15F, 1.0F);
		this.world.spawnEntityInWorld(frog);
		this.setDead();
	}

	public boolean processInteract(EntityPlayer player, EnumHand hand) {
		ItemStack stack = player.getHeldItem(hand);

		if (stack.getItem() == Items.SLIME_BALL) {
			// (1.20: a slime ball takes a tenth off the time left)
			if (!player.capabilities.isCreativeMode) {
				stack.func_190918_g(1);
			}

			this.age += (TICKS_TO_BE_FROG - this.age) / 10;

			for (int i = 0; i < 7; ++i) {
				this.world.spawnParticle(EnumParticleTypes.VILLAGER_HAPPY, this.posX + (this.rand.nextDouble() - 0.5D) * this.width,
						this.posY + this.rand.nextDouble() * this.height, this.posZ + (this.rand.nextDouble() - 0.5D) * this.width,
						0.0D, 0.0D, 0.0D);
			}

			return true;
		}

		return super.processInteract(player, hand);
	}

	/** 1.20's FollowTemptation (1.25) for slime balls, in water. */
	static class AITempt extends EntityAIBase {
		private final EntityTadpole tadpole;
		private EntityPlayer player;

		AITempt(EntityTadpole tadpole) {
			this.tadpole = tadpole;
			this.setMutexBits(1);
		}

		public boolean shouldExecute() {
			this.player = this.tadpole.world.getClosestPlayerToEntity(this.tadpole, 10.0D);
			return this.player != null && this.tadpole.isInWater()
					&& (this.player.getHeldItemMainhand().getItem() == Items.SLIME_BALL
							|| this.player.getHeldItemOffhand().getItem() == Items.SLIME_BALL);
		}

		public void updateTask() {
			if (this.tadpole.getDistanceSqToEntity(this.player) > 6.25D) {
				this.tadpole.getNavigator().tryMoveToEntityLiving(this.player, 1.25D);
			} else {
				this.tadpole.getNavigator().clearPathEntity();
			}
		}
	}
}
