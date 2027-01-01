package net.minecraft.entity.passive;

import javax.annotation.Nullable;
import net.lax1dude.eaglercraft.EaglercraftUUID;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.init.AeroSounds;
import net.minecraft.item.AeroItems;
import net.minecraft.item.ItemSuspiciousStew;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.Potion;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.datafix.DataFixer;
import net.minecraft.world.World;
import net.minecraft.world.storage.loot.LootTableList;

public class EntityMooshroom extends EntityCow {
	/** Aero Client (Minecraft 1.20 batch 18): 1.20's mooshroom type: 0 red, 1 brown. */
	private static final DataParameter<Integer> TYPE = EntityDataManager.<Integer>createKey(13, DataSerializers.VARINT);

	/** The effect a brown mooshroom's next suspicious stew gets, from the flower it ate (null: none). */
	private Potion stewEffect;
	private int stewDuration;
	/** The lightning bolt that last changed its color (each bolt changes it once). */
	private EaglercraftUUID lastLightning;

	public EntityMooshroom(World worldIn) {
		super(worldIn);
		this.setSize(0.9F, 1.4F);
		this.spawnableBlock = Blocks.MYCELIUM;
	}

	public static void registerFixesMooshroom(DataFixer fixer) {
		EntityLiving.registerFixesMob(fixer, EntityMooshroom.class);
	}

	protected void entityInit() {
		super.entityInit();
		this.dataManager.register(TYPE, Integer.valueOf(0));
	}

	public boolean isBrown() {
		return ((Integer) this.dataManager.get(TYPE)).intValue() == 1;
	}

	public void setBrown(boolean brown) {
		this.dataManager.set(TYPE, Integer.valueOf(brown ? 1 : 0));
	}

	/** For the tests: the stew effect a brown mooshroom has stored, as "potion ticks", or null. */
	public String aeroStewEffect() {
		return this.stewEffect == null ? null : Potion.getIdFromPotion(this.stewEffect) + " " + this.stewDuration;
	}

	/**
	 * Aero Client (batch 18): like 1.20, lightning turns a red mooshroom brown and a brown one red (once per bolt),
	 * without hurting it or setting it on fire.
	 */
	public void onStruckByLightning(EntityLightningBolt lightningBolt) {
		EaglercraftUUID id = lightningBolt.getUniqueID();

		if (!id.equals(this.lastLightning)) {
			this.setBrown(!this.isBrown());
			this.lastLightning = id;
			this.playSound(AeroSounds.MOOSHROOM_CONVERT, 2.0F, 1.0F);
		}
	}

	public void writeEntityToNBT(NBTTagCompound compound) {
		super.writeEntityToNBT(compound);
		compound.setString("Type", this.isBrown() ? "brown" : "red");

		if (this.stewEffect != null) {
			compound.setInteger("EffectId", Potion.getIdFromPotion(this.stewEffect));
			compound.setInteger("EffectDuration", this.stewDuration);
		}
	}

	public void readEntityFromNBT(NBTTagCompound compound) {
		super.readEntityFromNBT(compound);
		this.setBrown("brown".equals(compound.getString("Type")));

		if (compound.hasKey("EffectId", 99)) {
			this.stewEffect = Potion.getPotionById(compound.getInteger("EffectId"));
			this.stewDuration = compound.getInteger("EffectDuration");
		} else {
			this.stewEffect = null;
		}
	}

	/** Puts a stew into the player's hand or inventory in place of one bowl (1.20's ItemUtils.createFilledResult). */
	private static void fill(EntityPlayer player, EnumHand hand, ItemStack bowl, ItemStack stew) {
		if (player.capabilities.isCreativeMode) {
			if (!player.inventory.addItemStackToInventory(stew)) {
				player.dropItem(stew, false);
			}

			return;
		}

		bowl.func_190918_g(1);

		if (bowl.func_190926_b()) {
			player.setHeldItem(hand, stew);
		} else if (!player.inventory.addItemStackToInventory(stew)) {
			player.dropItem(stew, false);
		}
	}

	public boolean processInteract(EntityPlayer player, EnumHand hand) {
		ItemStack itemstack = player.getHeldItem(hand);

		if (itemstack.getItem() == Items.BOWL && this.getGrowingAge() >= 0) {
			// Aero Client (batch 18): 1.20 milks a mooshroom in creative too (the bowl stays), and a brown one that
			// ate a flower gives suspicious stew
			if (this.world.isRemote) {
				return true;
			}

			ItemStack stew;

			if (this.stewEffect != null) {
				stew = new ItemStack(AeroItems.SUSPICIOUS_STEW);
				ItemSuspiciousStew.addEffect(stew, this.stewEffect, this.stewDuration);
				this.stewEffect = null;
				this.stewDuration = 0;
				this.playSound(AeroSounds.MOOSHROOM_SUSPICIOUS_MILK, 1.0F, 1.0F);
			} else {
				stew = new ItemStack(Items.MUSHROOM_STEW);
				this.playSound(AeroSounds.MOOSHROOM_MILK, 1.0F, 1.0F);
			}

			fill(player, hand, itemstack, stew);
			return true;
		} else if (this.isBrown() && ItemSuspiciousStew.flowerEffect(itemstack) != null) {
			// Aero Client (batch 18): 1.20 feeds a brown mooshroom a small flower for its next stew's effect
			if (this.stewEffect != null) {
				for (int i = 0; i < 2; ++i) {
					this.world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, this.posX + this.rand.nextDouble() / 2.0D,
							this.posY + (double) (this.height / 2.0F), this.posZ + this.rand.nextDouble() / 2.0D, 0.0D,
							this.rand.nextDouble() / 5.0D, 0.0D);
				}
			} else {
				Object[] effect = ItemSuspiciousStew.flowerEffect(itemstack);

				if (!player.capabilities.isCreativeMode) {
					itemstack.func_190918_g(1);
				}

				for (int i = 0; i < 4; ++i) {
					this.world.spawnParticle(EnumParticleTypes.SPELL, this.posX + this.rand.nextDouble() / 2.0D,
							this.posY + (double) (this.height / 2.0F), this.posZ + this.rand.nextDouble() / 2.0D, 0.0D,
							this.rand.nextDouble() / 5.0D, 0.0D);
				}

				this.stewEffect = (Potion) effect[0];
				this.stewDuration = ((Integer) effect[1]).intValue();

				if (!this.world.isRemote) {
					this.playSound(AeroSounds.MOOSHROOM_EAT, 2.0F, 1.0F);
				}
			}

			return true;
		} else if (itemstack.getItem() == Items.SHEARS && this.getGrowingAge() >= 0) {
			this.setDead();
			this.world.spawnParticle(EnumParticleTypes.EXPLOSION_LARGE, this.posX,
					this.posY + (double) (this.height / 2.0F), this.posZ, 0.0D, 0.0D, 0.0D);

			if (!this.world.isRemote) {
				EntityCow entitycow = new EntityCow(this.world);
				entitycow.setLocationAndAngles(this.posX, this.posY, this.posZ, this.rotationYaw, this.rotationPitch);
				entitycow.setHealth(this.getHealth());
				entitycow.renderYawOffset = this.renderYawOffset;

				if (this.hasCustomName()) {
					entitycow.setCustomNameTag(this.getCustomNameTag());
				}

				this.world.spawnEntityInWorld(entitycow);

				for (int i = 0; i < 5; ++i) {
					this.world.spawnEntityInWorld(new EntityItem(this.world, this.posX,
							this.posY + (double) this.height, this.posZ,
							new ItemStack(this.isBrown() ? Blocks.BROWN_MUSHROOM : Blocks.RED_MUSHROOM)));
				}

				itemstack.damageItem(1, player);
				this.playSound(SoundEvents.ENTITY_MOOSHROOM_SHEAR, 1.0F, 1.0F);
			}

			return true;
		} else {
			return super.processInteract(player, hand);
		}
	}

	public EntityMooshroom createChild(EntityAgeable ageable) {
		// Aero Client (batch 18): a calf takes one parent's color (1.20: two parents of one color have a 1 in 1024
		// chance of a calf of the other color)
		EntityMooshroom child = new EntityMooshroom(this.world);
		boolean a = this.isBrown(), b = ageable instanceof EntityMooshroom ? ((EntityMooshroom) ageable).isBrown() : a;

		if (a == b && this.rand.nextInt(1024) == 0) {
			child.setBrown(!a);
		} else {
			child.setBrown(this.rand.nextBoolean() ? a : b);
		}

		return child;
	}

	@Nullable
	protected ResourceLocation getLootTable() {
		return LootTableList.ENTITIES_MUSHROOM_COW;
	}
}
