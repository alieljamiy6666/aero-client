package net.minecraft.village;

import javax.annotation.Nullable;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.AeroPoi;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldEntitySpawner;
import net.minecraft.world.biome.Biome;

/**
 * Zombie sieges. Aero Client: 1.20's VillageSiege. At midnight there is a 1 in
 * 10 chance that 20 zombies come for a player who is in a village, a village
 * being 1.20's (claimed beds, bells and job blocks), not 1.12's doors.
 */
public class VillageSiege {
	private final World worldObj;
	private boolean hasSetupSiege;
	private boolean siegeTonight;
	private int zombiesToSpawn;
	private int nextSpawnTime;
	private int spawnX;
	private int spawnY;
	private int spawnZ;

	public VillageSiege(World worldIn) {
		this.worldObj = worldIn;
	}

	/**
	 * Runs a single tick for the village siege
	 */
	public void tick() {
		World w = this.worldObj;

		if (w.isDaytime() || w.getDifficulty() == EnumDifficulty.PEACEFUL || !w.getGameRules().getBoolean("doMobSpawning")) {
			this.siegeTonight = false;
			this.hasSetupSiege = false;
			return;
		}

		float f = w.getCelestialAngle(0.0F);

		if ((double) f >= 0.5D && (double) f <= 0.501D && !this.hasSetupSiege) {
			this.siegeTonight = w.rand.nextInt(10) == 0;
		}

		if (!this.siegeTonight) {
			return;
		}

		if (!this.hasSetupSiege) {
			if (!this.tryToSetupSiege()) {
				return;
			}

			this.hasSetupSiege = true;
		}

		if (this.nextSpawnTime > 0) {
			--this.nextSpawnTime;
		} else {
			this.nextSpawnTime = 2;

			if (this.zombiesToSpawn > 0) {
				this.trySpawn();
				--this.zombiesToSpawn;
			} else {
				this.siegeTonight = false;
			}
		}
	}

	/** 1.20: a player in a village (not in a mushroom island); the zombies come from 32 blocks off. */
	private boolean tryToSetupSiege() {
		for (EntityPlayer player : this.worldObj.playerEntities) {
			if (player.isSpectator()) {
				continue;
			}

			BlockPos pos = new BlockPos(player);
			Biome biome = this.worldObj.getBiome(pos);

			if (AeroPoi.isVillage(this.worldObj, pos) && biome.getBiomeClass() != net.minecraft.world.biome.BiomeMushroomIsland.class) {
				for (int i = 0; i < 10; ++i) {
					float f = this.worldObj.rand.nextFloat() * ((float) Math.PI * 2F);
					this.spawnX = pos.getX() + MathHelper.floor(MathHelper.cos(f) * 32.0F);
					this.spawnY = pos.getY();
					this.spawnZ = pos.getZ() + MathHelper.floor(MathHelper.sin(f) * 32.0F);

					if (this.findRandomSpawnPos(new BlockPos(this.spawnX, this.spawnY, this.spawnZ)) != null) {
						this.nextSpawnTime = 0;
						this.zombiesToSpawn = 20;
						break;
					}
				}

				return true;
			}
		}

		return false;
	}

	private void trySpawn() {
		Vec3d v = this.findRandomSpawnPos(new BlockPos(this.spawnX, this.spawnY, this.spawnZ));

		if (v != null) {
			EntityZombie zombie = new EntityZombie(this.worldObj);
			zombie.onInitialSpawn(this.worldObj.getDifficultyForLocation(new BlockPos(zombie)), (IEntityLivingData) null);
			zombie.setLocationAndAngles(v.xCoord, v.yCoord, v.zCoord, this.worldObj.rand.nextFloat() * 360.0F, 0.0F);
			this.worldObj.spawnEntityInWorld(zombie);
		}
	}

	/** 1.20: a spot in the village (on the ground, dark enough for a zombie) near pos. */
	@Nullable
	private Vec3d findRandomSpawnPos(BlockPos pos) {
		for (int i = 0; i < 10; ++i) {
			int x = pos.getX() + this.worldObj.rand.nextInt(16) - 8;
			int z = pos.getZ() + this.worldObj.rand.nextInt(16) - 8;
			BlockPos p = this.worldObj.getHeight(new BlockPos(x, 0, z));

			if (AeroPoi.isVillage(this.worldObj, p)
					&& WorldEntitySpawner.canCreatureTypeSpawnAtLocation(net.minecraft.entity.EntityLiving.SpawnPlacementType.ON_GROUND, this.worldObj, p)) {
				EntityZombie test = new EntityZombie(this.worldObj);
				test.setLocationAndAngles(p.getX() + 0.5D, p.getY(), p.getZ() + 0.5D, 0.0F, 0.0F);

				if (test.getCanSpawnHere()) {
					return new Vec3d(p.getX() + 0.5D, p.getY(), p.getZ() + 0.5D);
				}
			}
		}

		return null;
	}
}
