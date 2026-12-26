package net.minecraft.block;

import net.minecraft.init.AeroSounds;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20 batch 7): glow lichen, big and small dripleaves
 * and the respawn anchor (ids 900-907); batch 8: the waterlogged big
 * dripleaf, infested and reinforced deepslate (908-910). The wood signs are in
 * {@link AeroWoodSigns} (880-899).
 */
public final class AeroBlocks120c {
	public static BlockRespawnAnchor RESPAWN_ANCHOR;
	/** Batch 8 (909, 910). */
	public static BlockInfestedDeepslate INFESTED_DEEPSLATE;
	public static BlockReinforcedDeepslate REINFORCED_DEEPSLATE;

	private AeroBlocks120c() {
	}

	private static void register(int id, String name, Block block) {
		Block.REGISTRY.register(id, new ResourceLocation(name), block);
	}

	static void register() {
		// glow lichen: 4 blocks for the floor/ceiling faces (see BlockGlowLichen)
		String[] lichen = { "glow_lichen", "floor_glow_lichen", "ceiling_glow_lichen", "floor_ceiling_glow_lichen" };

		for (int i = 0; i < 4; ++i) {
			BlockGlowLichen.BLOCKS[i] = (BlockGlowLichen) new BlockGlowLichen(i).setSoundType(AeroSounds.GLOW_LICHEN)
					.setUnlocalizedName("glowLichen");
			register(900 + i, lichen[i], BlockGlowLichen.BLOCKS[i]);
		}

		BlockDripleaf.BIG_DRIPLEAF = (BlockDripleaf.BigLeaf) new BlockDripleaf.BigLeaf(false)
				.setSoundType(AeroSounds.BIG_DRIPLEAF).setUnlocalizedName("bigDripleaf");
		register(904, "big_dripleaf", BlockDripleaf.BIG_DRIPLEAF);
		BlockDripleaf.BIG_DRIPLEAF_WET = (BlockDripleaf.BigLeaf) new BlockDripleaf.BigLeaf(true)
				.setSoundType(AeroSounds.BIG_DRIPLEAF).setUnlocalizedName("bigDripleaf");
		BlockDripleaf.BIG_DRIPLEAF_STEM = (BlockDripleaf.Stem) new BlockDripleaf.Stem()
				.setSoundType(AeroSounds.BIG_DRIPLEAF).setUnlocalizedName("bigDripleaf");
		register(905, "big_dripleaf_stem", BlockDripleaf.BIG_DRIPLEAF_STEM);
		BlockDripleaf.SMALL_DRIPLEAF = (BlockDripleaf.Small) new BlockDripleaf.Small()
				.setSoundType(AeroSounds.SMALL_DRIPLEAF).setUnlocalizedName("smallDripleaf");
		register(906, "small_dripleaf", BlockDripleaf.SMALL_DRIPLEAF);
		RESPAWN_ANCHOR = (BlockRespawnAnchor) new BlockRespawnAnchor().setHardness(50.0F).setResistance(2000.0F)
				.setSoundType(SoundType.STONE).setUnlocalizedName("respawnAnchor");
		register(907, "respawn_anchor", RESPAWN_ANCHOR);
		// (batch 8) the waterlogged big dripleaf, infested and reinforced deepslate
		register(908, "waterlogged_big_dripleaf", BlockDripleaf.BIG_DRIPLEAF_WET);
		// (1.20: half of deepslate's 3 to break, explosion resistance 0.75)
		INFESTED_DEEPSLATE = (BlockInfestedDeepslate) new BlockInfestedDeepslate().setHardness(1.5F).setResistance(1.25F)
				.setSoundType(AeroSounds.DEEPSLATE).setUnlocalizedName("infestedDeepslate");
		register(909, "infested_deepslate", INFESTED_DEEPSLATE);
		REINFORCED_DEEPSLATE = (BlockReinforcedDeepslate) new BlockReinforcedDeepslate().setHardness(55.0F)
				.setResistance(2000.0F).setSoundType(AeroSounds.DEEPSLATE).setUnlocalizedName("reinforcedDeepslate");
		register(910, "reinforced_deepslate", REINFORCED_DEEPSLATE);
	}

	/** What burns (1.20's FireBlock: 15/100 for all of them). */
	static void registerFireInfo(BlockFire fire) {
		for (Block b : BlockGlowLichen.BLOCKS) {
			fire.setFireInfo(b, 15, 100);
		}

		fire.setFireInfo(BlockDripleaf.BIG_DRIPLEAF, 15, 100);
		fire.setFireInfo(BlockDripleaf.BIG_DRIPLEAF_STEM, 15, 100);
		fire.setFireInfo(BlockDripleaf.SMALL_DRIPLEAF, 15, 100);
	}
}
