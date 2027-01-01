package net.minecraft.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20 batch 14), block ids 1089-1129: the building
 * blocks 1.14 and 1.16 added to the old stones: walls of bricks, stone bricks,
 * mossy stone bricks, nether bricks, red nether bricks, end stone bricks,
 * prismarine and red sandstone; stairs and slabs of mossy stone bricks, end
 * stone bricks, red nether bricks, the three prismarines, smooth quartz and
 * smooth red sandstone; cut sandstone and cut red sandstone slabs; smooth
 * quartz, smooth red sandstone, quartz bricks, cracked and chiseled nether
 * bricks; the calibrated sculk sensor (1130); 1.14's plain stone stairs and
 * slab (1131-1133).
 */
public final class AeroBlocks14 {
	public static final String[] WALLS = { "brick", "stone_brick", "mossy_stone_brick", "nether_brick",
			"red_nether_brick", "end_stone_brick", "prismarine", "red_sandstone" };
	public static final String[] STAIRS = { "mossy_stone_brick", "end_stone_brick", "red_nether_brick", "prismarine",
			"prismarine_brick", "dark_prismarine", "smooth_quartz", "smooth_red_sandstone" };
	public static final String[] SLABS = { "mossy_stone_brick", "end_stone_brick", "red_nether_brick", "prismarine",
			"prismarine_brick", "dark_prismarine", "smooth_quartz", "smooth_red_sandstone", "cut_sandstone",
			"cut_red_sandstone" };

	public static final BlockAeroWall[] WALL_BLOCKS = new BlockAeroWall[WALLS.length];
	public static final BlockStairs[] STAIR_BLOCKS = new BlockStairs[STAIRS.length];
	public static final BlockAeroSlab[] SLAB_BLOCKS = new BlockAeroSlab[SLABS.length];
	public static final BlockAeroSlab[] DOUBLE_SLAB_BLOCKS = new BlockAeroSlab[SLABS.length];

	public static Block SMOOTH_QUARTZ;
	public static Block SMOOTH_RED_SANDSTONE;
	public static Block QUARTZ_BRICKS;
	public static Block CRACKED_NETHER_BRICKS;
	public static Block CHISELED_NETHER_BRICKS;
	public static BlockCalibratedSculkSensor CALIBRATED_SCULK_SENSOR;
	/** 1.14's plain stone stairs and slab (1.12's "stone_stairs" are cobblestone, its "stone_slab" smooth stone) */
	public static BlockStairs STONE_STAIRS;
	public static BlockAeroSlab STONE_SLAB;

	private AeroBlocks14() {
	}

	private static <T extends Block> T reg(int id, String name, T block) {
		Block.REGISTRY.register(id, new ResourceLocation(name), block);
		return block;
	}

	private static <T extends Block> T item(int id, String name, T block) {
		reg(id, name, block);
		AeroBlocks.ITEM_BLOCKS_120B.add(block);
		return block;
	}

	static String camel(String s) {
		StringBuilder b = new StringBuilder();
		boolean up = false;

		for (char c : s.toCharArray()) {
			if (c == '_') {
				up = true;
			} else {
				b.append(up ? Character.toUpperCase(c) : c);
				up = false;
			}
		}

		return b.toString();
	}

	private static Block full(int id, String name, float hardness, float resistance, MapColor color) {
		return item(id, name, new Block(Material.ROCK, color).setHardness(hardness).setResistance(resistance)
				.setSoundType(SoundType.STONE).setUnlocalizedName(camel(name)).setCreativeTab(CreativeTabs.BUILDING_BLOCKS));
	}

	/** 1.20's hardness, resistance and map color of each shape's material. */
	private static float hardness(String s) {
		return s.startsWith("end_stone") ? 3.0F : s.contains("stone_brick") || s.contains("prismarine") ? 1.5F : 2.0F;
	}

	private static float resistance(String s) {
		return s.startsWith("end_stone") ? 9.0F : 6.0F;
	}

	private static MapColor color(String s) {
		return s.startsWith("end_stone") ? MapColor.SAND
				: s.contains("nether") ? MapColor.NETHERRACK
						: s.equals("prismarine") ? MapColor.CYAN
								: s.contains("prismarine") ? MapColor.DIAMOND
										: s.contains("quartz") ? MapColor.QUARTZ
												: s.contains("red_sandstone") ? MapColor.ADOBE
														: s.contains("sandstone") ? MapColor.SAND : MapColor.STONE;
	}

	static void register() {
		// the blocks first (the stairs are made of them)
		SMOOTH_QUARTZ = full(1089, "smooth_quartz", 2.0F, 6.0F, MapColor.QUARTZ);
		SMOOTH_RED_SANDSTONE = full(1090, "smooth_red_sandstone", 2.0F, 6.0F, MapColor.ADOBE);
		QUARTZ_BRICKS = full(1091, "quartz_bricks", 0.8F, 0.8F, MapColor.QUARTZ);
		CRACKED_NETHER_BRICKS = full(1092, "cracked_nether_bricks", 2.0F, 6.0F, MapColor.NETHERRACK);
		CHISELED_NETHER_BRICKS = full(1093, "chiseled_nether_bricks", 2.0F, 6.0F, MapColor.NETHERRACK);

		Block[] wallOf = { Blocks.BRICK_BLOCK, Blocks.STONEBRICK, Blocks.STONEBRICK, Blocks.NETHER_BRICK,
				Blocks.RED_NETHER_BRICK, Blocks.END_BRICKS, Blocks.PRISMARINE, Blocks.RED_SANDSTONE };

		for (int i = 0; i < WALLS.length; ++i) {
			WALL_BLOCKS[i] = item(1094 + i, WALLS[i] + "_wall",
					(BlockAeroWall) new BlockAeroWall(wallOf[i]).setUnlocalizedName(camel(WALLS[i]) + "Wall"));
		}

		IBlockState[] stairOf = {
				Blocks.STONEBRICK.getDefaultState().withProperty(BlockStoneBrick.VARIANT, BlockStoneBrick.EnumType.MOSSY),
				Blocks.END_BRICKS.getDefaultState(), Blocks.RED_NETHER_BRICK.getDefaultState(),
				Blocks.PRISMARINE.getDefaultState().withProperty(BlockPrismarine.VARIANT, BlockPrismarine.EnumType.ROUGH),
				Blocks.PRISMARINE.getDefaultState().withProperty(BlockPrismarine.VARIANT, BlockPrismarine.EnumType.BRICKS),
				Blocks.PRISMARINE.getDefaultState().withProperty(BlockPrismarine.VARIANT, BlockPrismarine.EnumType.DARK),
				SMOOTH_QUARTZ.getDefaultState(), SMOOTH_RED_SANDSTONE.getDefaultState() };

		for (int i = 0; i < STAIRS.length; ++i) {
			String s = STAIRS[i];
			STAIR_BLOCKS[i] = item(1102 + i, s + "_stairs", (BlockStairs) new BlockAeroWrappers.Stairs(stairOf[i])
					.setHardness(hardness(s)).setResistance(resistance(s)).setUnlocalizedName(camel(s) + "Stairs"));
		}

		for (int i = 0; i < SLABS.length; ++i) {
			String s = SLABS[i];
			BlockAeroSlab half = (BlockAeroSlab) new BlockAeroSlab.Half(Material.ROCK, color(s)).setHardness(hardness(s))
					.setResistance(resistance(s)).setSoundType(SoundType.STONE).setUnlocalizedName(camel(s) + "Slab");
			BlockAeroSlab dbl = (BlockAeroSlab) new BlockAeroSlab.Double(Material.ROCK, color(s)).setHardness(hardness(s))
					.setResistance(resistance(s)).setSoundType(SoundType.STONE).setUnlocalizedName(camel(s) + "Slab");
			dbl.setHalfSlab(half);
			item(1110 + i * 2, s + "_slab", half);
			reg(1111 + i * 2, "double_" + s + "_slab", dbl);
			AeroBlocks.SLAB_DOUBLES.put(half, dbl);
			SLAB_BLOCKS[i] = half;
			DOUBLE_SLAB_BLOCKS[i] = dbl;
		}

		CALIBRATED_SCULK_SENSOR = item(1130, "calibrated_sculk_sensor",
				(BlockCalibratedSculkSensor) new BlockCalibratedSculkSensor().setUnlocalizedName("calibratedSculkSensor"));
		STONE_STAIRS = item(1131, "aero_stone_stairs", (BlockStairs) new BlockAeroWrappers.Stairs(Blocks.STONE.getDefaultState())
				.setHardness(1.5F).setResistance(6.0F).setUnlocalizedName("aeroStoneStairs"));
		BlockAeroSlab half = (BlockAeroSlab) new BlockAeroSlab.Half(Material.ROCK, MapColor.STONE).setHardness(2.0F)
				.setResistance(6.0F).setSoundType(SoundType.STONE).setUnlocalizedName("aeroStoneSlab");
		BlockAeroSlab dbl = (BlockAeroSlab) new BlockAeroSlab.Double(Material.ROCK, MapColor.STONE).setHardness(2.0F)
				.setResistance(6.0F).setSoundType(SoundType.STONE).setUnlocalizedName("aeroStoneSlab");
		dbl.setHalfSlab(half);
		item(1132, "aero_stone_slab", half);
		reg(1133, "double_aero_stone_slab", dbl);
		AeroBlocks.SLAB_DOUBLES.put(half, dbl);
		STONE_SLAB = half;
	}

	/** 1.20's nether brick sounds for the nether brick shapes (once the sounds exist). */
	static void setSounds() {
		SoundType nether = net.minecraft.init.AeroSounds.NETHER_BRICKS;

		if (nether == null) {
			return;
		}

		CRACKED_NETHER_BRICKS.setSoundType(nether);
		CHISELED_NETHER_BRICKS.setSoundType(nether);

		for (int i = 0; i < WALLS.length; ++i) {
			if (WALLS[i].contains("nether")) {
				WALL_BLOCKS[i].setSoundType(nether);
			}
		}

		for (int i = 0; i < STAIRS.length; ++i) {
			if (STAIRS[i].contains("nether")) {
				STAIR_BLOCKS[i].setSoundType(nether);
			}
		}

		for (int i = 0; i < SLABS.length; ++i) {
			if (SLABS[i].contains("nether")) {
				SLAB_BLOCKS[i].setSoundType(nether);
				DOUBLE_SLAB_BLOCKS[i].setSoundType(nether);
			}
		}
	}
}
