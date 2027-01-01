package net.minecraft.entity.effect;

import java.util.List;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;

public class EntityLightningBolt extends EntityWeatherEffect {
	/**
	 * Declares which state the lightning bolt is in. Whether it's in the air, hit
	 * the ground, etc.
	 */
	private int lightningState;

	/**
	 * A random long that is used to change the vertex of the lightning rendered in
	 * RenderLightningBolt
	 */
	public long boltVertex;

	/**
	 * Determines the time before the EntityLightningBolt is destroyed. It is a
	 * random integer decremented over time.
	 */
	private int boltLivingTime;
	/** Aero Client (Minecraft 1.20): fires it started, what it hit, the player whose trident called it. */
	private int aeroFires;
	private final java.util.Set<Entity> aeroHit = new java.util.HashSet<Entity>();
	public net.minecraft.entity.player.EntityPlayerMP aeroCause;
	private final boolean effectOnly;

	public EntityLightningBolt(World worldIn, double x, double y, double z, boolean effectOnlyIn) {
		super(worldIn);
		this.setLocationAndAngles(x, y, z, 0.0F, 0.0F);
		this.lightningState = 2;
		this.boltVertex = this.rand.nextLong();
		this.boltLivingTime = this.rand.nextInt(3) + 1;
		this.effectOnly = effectOnlyIn;
		BlockPos blockpos = new BlockPos(this);
		net.minecraft.world.AeroVibrations.emit(worldIn, x, y, z, net.minecraft.world.AeroVibrations.LIGHTNING_STRIKE, this, null);

		if (!effectOnlyIn && !worldIn.isRemote && worldIn.getGameRules().getBoolean("doFireTick")
				&& (worldIn.getDifficulty() == EnumDifficulty.NORMAL || worldIn.getDifficulty() == EnumDifficulty.HARD)
				&& worldIn.isAreaLoaded(blockpos, 10)) {
			if (worldIn.getBlockState(blockpos).getMaterial() == Material.AIR
					&& Blocks.FIRE.canPlaceBlockAt(worldIn, blockpos)) {
				worldIn.setBlockState(blockpos, Blocks.FIRE.getDefaultState());
				++this.aeroFires;
			}

			for (int i = 0; i < 4; ++i) {
				BlockPos blockpos1 = blockpos.add(this.rand.nextInt(3) - 1, this.rand.nextInt(3) - 1,
						this.rand.nextInt(3) - 1);

				if (worldIn.getBlockState(blockpos1).getMaterial() == Material.AIR
						&& Blocks.FIRE.canPlaceBlockAt(worldIn, blockpos1)) {
					worldIn.setBlockState(blockpos1, Blocks.FIRE.getDefaultState());
				++this.aeroFires;
				}
			}
		}
	}

	public SoundCategory getSoundCategory() {
		return SoundCategory.WEATHER;
	}

	/**
	 * Called to update the entity's position/logic.
	 */
	public void onUpdate() {
		super.onUpdate();

		if (this.lightningState == 2) {
			if (!this.world.isRemote && !this.effectOnly) {
				// Aero Client (1.20): power the lightning rod it hit, clean the copper it hit
				BlockPos struck = new BlockPos(this.posX, this.posY - 1.0E-6D, this.posZ);
				net.minecraft.block.state.IBlockState s = this.world.getBlockState(struck);

				if (s.getBlock() instanceof net.minecraft.block.BlockLightningRod) {
					((net.minecraft.block.BlockLightningRod) s.getBlock()).onLightningStrike(this.world, struck, s);
				} else if (s.getBlock() instanceof net.minecraft.block.AeroCopper.Weathering) {
					net.minecraft.block.AeroCopper.clearOnLightning(this.world, struck);
				}
			}

			this.world.playSound((EntityPlayer) null, this.posX, this.posY, this.posZ,
					SoundEvents.ENTITY_LIGHTNING_THUNDER, SoundCategory.WEATHER, 10000.0F,
					0.8F + this.rand.nextFloat() * 0.2F);
			this.world.playSound((EntityPlayer) null, this.posX, this.posY, this.posZ,
					SoundEvents.ENTITY_LIGHTNING_IMPACT, SoundCategory.WEATHER, 2.0F,
					0.5F + this.rand.nextFloat() * 0.2F);
		}

		--this.lightningState;

		if (this.lightningState < 0) {
			if (this.boltLivingTime == 0) {
				this.aeroLightningStrike();
				this.setDead();
			} else if (this.lightningState < -this.rand.nextInt(10)) {
				--this.boltLivingTime;
				this.lightningState = 1;

				if (!this.effectOnly && !this.world.isRemote) {
					this.boltVertex = this.rand.nextLong();
					BlockPos blockpos = new BlockPos(this);

					if (this.world.getGameRules().getBoolean("doFireTick") && this.world.isAreaLoaded(blockpos, 10)
							&& this.world.getBlockState(blockpos).getMaterial() == Material.AIR
							&& Blocks.FIRE.canPlaceBlockAt(this.world, blockpos)) {
						this.world.setBlockState(blockpos, Blocks.FIRE.getDefaultState());
				++this.aeroFires;
					}
				}
			}
		}

		if (this.lightningState >= 0) {
			if (this.world.isRemote) {
				this.world.setLastLightningBolt(2);
			} else if (!this.effectOnly) {
				double d0 = 3.0D;
				List<Entity> list = this.world.getEntitiesWithinAABBExcludingEntity(this,
						new AxisAlignedBB(this.posX - 3.0D, this.posY - 3.0D, this.posZ - 3.0D, this.posX + 3.0D,
								this.posY + 6.0D + 3.0D, this.posZ + 3.0D));

				boolean villager = false;

				for (int i = 0; i < list.size(); ++i) {
					Entity entity = list.get(i);
					villager |= entity instanceof net.minecraft.entity.passive.EntityVillager;
					entity.onStruckByLightning(this);
				}

				this.aeroHit.addAll(list);

				// Aero Client (Minecraft 1.20): Very Very Frightening (channeled_lightning on a villager)
				if (villager && this.aeroCause != null) {
					net.minecraft.advancements.critereon.AeroEventTrigger.fire(this.aeroCause, "adventure/very_very_frightening");
				}
			}
		}
	}

	/**
	 * Aero Client (Minecraft 1.20): the lightning_strike trigger, as the bolt
	 * ends: Surge Protector for the players within 30 blocks when it started no
	 * fire and a villager near it wasn't hit.
	 */
	private void aeroLightningStrike() {
		if (this.world.isRemote || this.aeroFires > 0) {
			return;
		}

		boolean villager = false;

		for (Entity e : this.world.getEntitiesWithinAABBExcludingEntity(this, new AxisAlignedBB(this.posX - 15.0D, this.posY - 15.0D,
				this.posZ - 15.0D, this.posX + 15.0D, this.posY + 21.0D, this.posZ + 15.0D))) {
			villager |= e.isEntityAlive() && !this.aeroHit.contains(e) && e instanceof net.minecraft.entity.passive.EntityVillager;
		}

		if (!villager) {
			return;
		}

		for (EntityPlayer p : this.world.playerEntities) {
			if (p.getDistanceToEntity(this) <= 30.0F) {
				net.minecraft.advancements.critereon.AeroEventTrigger.fire(p, "adventure/lightning_rod_with_villager_no_fire");
			}
		}
	}

	protected void entityInit() {
	}

	/**
	 * (abstract) Protected helper method to read subclass entity data from NBT.
	 */
	protected void readEntityFromNBT(NBTTagCompound compound) {
	}

	/**
	 * (abstract) Protected helper method to write subclass entity data to NBT.
	 */
	protected void writeEntityToNBT(NBTTagCompound compound) {
	}
}
