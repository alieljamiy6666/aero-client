package net.minecraft.block;

import net.minecraft.init.AeroSounds;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20 batch 7): glow lichen, big and small dripleaves
 * and the respawn anchor (ids 900-907). The wood signs are in
 * {@link AeroWoodSigns} (880-899).
 */
public final class AeroBlocks120c {
	public static BlockRespawnAnchor RESPAWN_ANCHOR;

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

		BlockDripleaf.BIG_DRIPLEAF = (BlockDripleaf.BigLeaf) new BlockDripleaf.BigLeaf()
				.setSoundType(AeroSounds.BIG_DRIPLEAF).setUnlocalizedName("bigDripleaf");
		register(904, "big_dripleaf", BlockDripleaf.BIG_DRIPLEAF);
		BlockDripleaf.BIG_DRIPLEAF_STEM = (BlockDripleaf.Stem) new BlockDripleaf.Stem()
				.setSoundType(AeroSounds.BIG_DRIPLEAF).setUnlocalizedName("bigDripleaf");
		register(905, "big_dripleaf_stem", BlockDripleaf.BIG_DRIPLEAF_STEM);
		BlockDripleaf.SMALL_DRIPLEAF = (BlockDripleaf.Small) new BlockDripleaf.Small()
				.setSoundType(AeroSounds.SMALL_DRIPLEAF).setUnlocalizedName("smallDripleaf");
		register(906, "small_dripleaf", BlockDripleaf.SMALL_DRIPLEAF);
		RESPAWN_ANCHOR = (BlockRespawnAnchor) new BlockRespawnAnchor().setHardness(50.0F).setResistance(2000.0F)
				.setSoundType(SoundType.STONE).setUnlocalizedName("respawnAnchor");
		register(907, "respawn_anchor", RESPAWN_ANCHOR);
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
