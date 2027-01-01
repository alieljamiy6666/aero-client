package net.minecraft.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.AeroSounds;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20) batch 9: the mangrove swamp's blocks besides
 * its wood ({@link AeroBlocks#MANGROVE}): the propagule (975), mangrove roots
 * (976), muddy mangrove roots (977), mud (978), packed mud (979), mud bricks
 * (980) and their stairs, slab and wall (981-984), frogspawn (985) and the
 * three froglights (986-988).
 */
public final class AeroMangroveBlocks {
	public static BlockMangrove.Propagule MANGROVE_PROPAGULE;
	public static Block MANGROVE_ROOTS, MUDDY_MANGROVE_ROOTS, MUD, PACKED_MUD, MUD_BRICKS, FROGSPAWN, OCHRE_FROGLIGHT,
			VERDANT_FROGLIGHT, PEARLESCENT_FROGLIGHT;
	public static BlockStairs MUD_BRICK_STAIRS;
	public static BlockAeroSlab MUD_BRICK_SLAB;
	public static BlockAeroWall MUD_BRICK_WALL;

	private AeroMangroveBlocks() {
	}

	private static <T extends Block> T reg(int id, String name, T block) {
		Block.REGISTRY.register(id, new ResourceLocation(name), block);
		return block;
	}

	static void register() {
		MANGROVE_PROPAGULE = reg(975, "mangrove_propagule",
				(BlockMangrove.Propagule) new BlockMangrove.Propagule().setUnlocalizedName("mangrovePropagule"));
		MANGROVE_ROOTS = reg(976, "mangrove_roots", new BlockMangrove.Roots().setUnlocalizedName("mangroveRoots"));
		MUDDY_MANGROVE_ROOTS = reg(977, "muddy_mangrove_roots",
				new BlockMangrove.MuddyRoots().setUnlocalizedName("muddyMangroveRoots"));
		MUD = reg(978, "mud", new BlockMangrove.Mud().setUnlocalizedName("mud"));
		// (1.20: strength 1.0 / 3.0 and 1.5 / 3.0; 1.12's resistance is 5/3 of 1.20's)
		PACKED_MUD = reg(979, "packed_mud", new Block(Material.GROUND, MapColor.DIRT).setHardness(1.0F).setResistance(5.0F)
				.setSoundType(AeroSounds.PACKED_MUD).setUnlocalizedName("packedMud").setCreativeTab(CreativeTabs.BUILDING_BLOCKS));
		MUD_BRICKS = reg(980, "mud_bricks", new Block(Material.ROCK, MapColor.CLAY).setHardness(1.5F).setResistance(5.0F)
				.setSoundType(AeroSounds.MUD_BRICKS).setUnlocalizedName("mudBricks").setCreativeTab(CreativeTabs.BUILDING_BLOCKS));
		AeroBlocks.registerMudBrickShapes(MUD_BRICKS);
		FROGSPAWN = reg(985, "frogspawn", new BlockMangrove.Frogspawn().setUnlocalizedName("frogspawn"));
		OCHRE_FROGLIGHT = reg(986, "ochre_froglight",
				new BlockMangrove.Froglight(MapColor.SAND).setUnlocalizedName("ochreFroglight"));
		VERDANT_FROGLIGHT = reg(987, "verdant_froglight",
				new BlockMangrove.Froglight(MapColor.GREEN).setUnlocalizedName("verdantFroglight"));
		PEARLESCENT_FROGLIGHT = reg(988, "pearlescent_froglight",
				new BlockMangrove.Froglight(MapColor.PINK).setUnlocalizedName("pearlescentFroglight"));
	}

	static void registerFireInfo(BlockFire fire) {
		fire.setFireInfo(MANGROVE_ROOTS, 5, 20);
	}

	/** The blocks here that have a plain item (the propagule, frogspawn and the slab have their own). */
	public static Block[] plainItemBlocks() {
		return new Block[] { MANGROVE_ROOTS, MUDDY_MANGROVE_ROOTS, MUD, PACKED_MUD, MUD_BRICKS, OCHRE_FROGLIGHT,
				VERDANT_FROGLIGHT, PEARLESCENT_FROGLIGHT, MANGROVE_PROPAGULE };
	}

	public static boolean isPickaxeBlock(Block b) {
		return b == MUD_BRICKS || b == MUD_BRICK_STAIRS || b == MUD_BRICK_SLAB || b == MUD_BRICK_WALL || b == PACKED_MUD;
	}

	public static boolean isShovelBlock(Block b) {
		return b == MUD || b == MUDDY_MANGROVE_ROOTS;
	}
}
