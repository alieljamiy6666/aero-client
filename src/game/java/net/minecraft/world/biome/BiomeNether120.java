package net.minecraft.world.biome;

import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityGhast;
import net.minecraft.entity.monster.EntityHoglin;
import net.minecraft.entity.monster.EntityMagmaCube;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.EntityPiglin;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.passive.EntityStrider;
import net.minecraft.util.EnumParticleTypes;

/**
 * Aero Client: the Minecraft 1.20 Nether biomes besides the wastes (1.12's
 * Hell): soul sand valley, crimson forest, warped forest and basalt deltas,
 * with 1.20's mobs, fog colors and drifting particles. Their ground and plants
 * come from ChunkGeneratorHell; where they are, from BiomeProviderNether.
 */
public class BiomeNether120 extends BiomeHell {
	public static enum Kind {
		NETHER_WASTES(0x330808, null, 0.0F), SOUL_SAND_VALLEY(0x1b4745, EnumParticleTypes.ASH, 0.00625F),
		CRIMSON_FOREST(0x330303, EnumParticleTypes.CRIMSON_SPORE, 0.025F),
		WARPED_FOREST(0x1a051a, EnumParticleTypes.WARPED_SPORE, 0.01428F),
		BASALT_DELTAS(0x685f70, EnumParticleTypes.WHITE_ASH, 0.118093334F);

		public final int fog;
		public final EnumParticleTypes particle;
		public final float particleChance;

		private Kind(int fog, EnumParticleTypes particle, float chance) {
			this.fog = fog;
			this.particle = particle;
			this.particleChance = chance;
		}
	}

	public final Kind kind;

	public BiomeNether120(Kind kind, Biome.BiomeProperties properties) {
		super(properties);
		this.kind = kind;
		this.spawnableMonsterList.clear();
		this.spawnableCreatureList.clear();

		switch (kind) {
		case SOUL_SAND_VALLEY:
			this.spawnableMonsterList.add(new Biome.SpawnListEntry(EntitySkeleton.class, 20, 5, 5));
			this.spawnableMonsterList.add(new Biome.SpawnListEntry(EntityGhast.class, 50, 4, 4));
			this.spawnableMonsterList.add(new Biome.SpawnListEntry(EntityEnderman.class, 1, 4, 4));
			break;
		case CRIMSON_FOREST:
			this.spawnableMonsterList.add(new Biome.SpawnListEntry(EntityPigZombie.class, 1, 2, 4));
			this.spawnableMonsterList.add(new Biome.SpawnListEntry(EntityHoglin.class, 9, 3, 4));
			this.spawnableMonsterList.add(new Biome.SpawnListEntry(EntityPiglin.class, 5, 3, 4));
			break;
		case WARPED_FOREST:
			this.spawnableMonsterList.add(new Biome.SpawnListEntry(EntityEnderman.class, 1, 4, 4));
			break;
		default:
			this.spawnableMonsterList.add(new Biome.SpawnListEntry(EntityGhast.class, 40, 1, 1));
			this.spawnableMonsterList.add(new Biome.SpawnListEntry(EntityMagmaCube.class, 100, 2, 5));
			break;
		}

		this.spawnableCreatureList.add(new Biome.SpawnListEntry(EntityStrider.class, 60, 1, 2));
	}

	/** Which 1.20 Nether biome this is (the 1.12 Hell biome is the wastes). */
	public static Kind kindOf(Biome b) {
		return b instanceof BiomeNether120 ? ((BiomeNether120) b).kind : Kind.NETHER_WASTES;
	}
}
