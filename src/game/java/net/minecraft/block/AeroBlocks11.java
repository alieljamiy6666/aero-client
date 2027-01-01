package net.minecraft.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.AeroSounds;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20 batch 11, part 1), block ids 1030-1069: raw iron
 * and gold blocks, andesite/diorite/granite stairs, slabs and walls, the
 * wither rose, the sweet berry bush, the villager job blocks and the bell.
 */
public final class AeroBlocks11 {
	public static Block RAW_IRON_BLOCK, RAW_GOLD_BLOCK;
	/** andesite, polished andesite, diorite, polished diorite, granite, polished granite */
	public static final String[] STONES = { "andesite", "polished_andesite", "diorite", "polished_diorite", "granite",
			"polished_granite" };
	public static final BlockStairs[] STONE_STAIRS = new BlockStairs[6];
	public static final BlockAeroSlab[] STONE_SLABS = new BlockAeroSlab[6];
	public static final BlockAeroWall[] STONE_WALLS = new BlockAeroWall[3];
	public static BlockWitherRose WITHER_ROSE;
	public static BlockSweetBerryBush SWEET_BERRY_BUSH;
	public static BlockBarrel BARREL;
	public static BlockAeroFurnace SMOKER, BLAST_FURNACE;
	public static BlockComposter COMPOSTER;
	public static Block FLETCHING_TABLE, SMOOTH_STONE;
	public static BlockStonecutter STONECUTTER;
	public static BlockGrindstone GRINDSTONE;
	public static BlockAeroWorkstation.Loom LOOM;
	public static BlockAeroWorkstation.CartographyTable CARTOGRAPHY_TABLE;
	public static BlockLectern LECTERN;
	public static BlockBell BELL;

	private AeroBlocks11() {
	}

	private static void register(int id, String name, Block block) {
		Block.REGISTRY.register(id, new ResourceLocation(name), block);
	}

	private static <T extends Block> T item(int id, String name, T block) {
		register(id, name, block);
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

	static void register() {
		RAW_IRON_BLOCK = item(1030, "raw_iron_block", new Block(Material.ROCK, MapColor.ADOBE).setHardness(5.0F)
				.setResistance(6.0F).setSoundType(SoundType.STONE).setUnlocalizedName("rawIronBlock")
				.setCreativeTab(CreativeTabs.BUILDING_BLOCKS));
		RAW_GOLD_BLOCK = item(1031, "raw_gold_block", new Block(Material.ROCK, MapColor.GOLD).setHardness(5.0F)
				.setResistance(6.0F).setSoundType(SoundType.STONE).setUnlocalizedName("rawGoldBlock")
				.setCreativeTab(CreativeTabs.BUILDING_BLOCKS));

		BlockStone.EnumType[] types = { BlockStone.EnumType.ANDESITE, BlockStone.EnumType.ANDESITE_SMOOTH,
				BlockStone.EnumType.DIORITE, BlockStone.EnumType.DIORITE_SMOOTH, BlockStone.EnumType.GRANITE,
				BlockStone.EnumType.GRANITE_SMOOTH };

		for (int i = 0; i < 6; ++i) {
			String s = STONES[i];
			MapColor color = types[i].getMapColor();
			STONE_STAIRS[i] = item(1032 + i, s + "_stairs", (BlockStairs) new BlockAeroWrappers.Stairs(
					Blocks.STONE.getDefaultState().withProperty(BlockStone.VARIANT, types[i]))
					.setUnlocalizedName(camel(s) + "Stairs"));
			BlockAeroSlab half = (BlockAeroSlab) new BlockAeroSlab.Half(Material.ROCK, color).setHardness(1.5F)
					.setResistance(6.0F).setSoundType(SoundType.STONE).setUnlocalizedName(camel(s) + "Slab");
			BlockAeroSlab dbl = (BlockAeroSlab) new BlockAeroSlab.Double(Material.ROCK, color).setHardness(1.5F)
					.setResistance(6.0F).setSoundType(SoundType.STONE).setUnlocalizedName(camel(s) + "Slab");
			dbl.setHalfSlab(half);
			item(1038 + i * 2, s + "_slab", half);
			register(1039 + i * 2, "double_" + s + "_slab", dbl);
			AeroBlocks.SLAB_DOUBLES.put(half, dbl);
			STONE_SLABS[i] = half;
		}

		for (int i = 0; i < 3; ++i) {
			String s = STONES[i * 2];
			STONE_WALLS[i] = item(1050 + i, s + "_wall", (BlockAeroWall) new BlockAeroWall(Blocks.STONE)
					.setUnlocalizedName(camel(s) + "Wall"));
		}

		WITHER_ROSE = item(1053, "wither_rose", (BlockWitherRose) new BlockWitherRose().setHardness(0.0F)
				.setSoundType(SoundType.PLANT).setUnlocalizedName("witherRose"));
		SWEET_BERRY_BUSH = (BlockSweetBerryBush) new BlockSweetBerryBush().setHardness(0.0F)
				.setSoundType(AeroSounds.SWEET_BERRY_BUSH).setUnlocalizedName("sweetBerryBush");
		register(1054, "sweet_berry_bush", SWEET_BERRY_BUSH);
		BARREL = item(1055, "barrel", (BlockBarrel) new BlockBarrel().setHardness(2.5F).setSoundType(SoundType.WOOD)
				.setUnlocalizedName("barrel"));
		SMOKER = item(1056, "smoker", (BlockAeroFurnace) new BlockAeroFurnace(false).setUnlocalizedName("smoker"));
		BLAST_FURNACE = item(1057, "blast_furnace",
				(BlockAeroFurnace) new BlockAeroFurnace(true).setUnlocalizedName("blastFurnace"));
		COMPOSTER = item(1058, "composter", (BlockComposter) new BlockComposter().setUnlocalizedName("composter"));
		FLETCHING_TABLE = item(1059, "fletching_table", new Block(Material.WOOD, MapColor.SAND).setHardness(2.5F)
				.setSoundType(SoundType.WOOD).setUnlocalizedName("fletchingTable")
				.setCreativeTab(CreativeTabs.DECORATIONS));
		SMOOTH_STONE = item(1060, "smooth_stone", new Block(Material.ROCK, MapColor.STONE).setHardness(2.0F)
				.setResistance(6.0F).setSoundType(SoundType.STONE).setUnlocalizedName("smoothStone")
				.setCreativeTab(CreativeTabs.BUILDING_BLOCKS));
		STONECUTTER = item(1061, "stonecutter", (BlockStonecutter) new BlockStonecutter().setUnlocalizedName("stonecutter"));
		GRINDSTONE = item(1062, "grindstone", (BlockGrindstone) new BlockGrindstone().setUnlocalizedName("grindstone"));
		LOOM = item(1063, "loom", (BlockAeroWorkstation.Loom) new BlockAeroWorkstation.Loom().setUnlocalizedName("loom"));
		CARTOGRAPHY_TABLE = item(1064, "cartography_table", (BlockAeroWorkstation.CartographyTable) new BlockAeroWorkstation.CartographyTable()
				.setUnlocalizedName("cartographyTable"));
		LECTERN = item(1065, "lectern", (BlockLectern) new BlockLectern().setUnlocalizedName("lectern"));
		BELL = item(1066, "bell", (BlockBell) new BlockBell().setUnlocalizedName("bell"));
	}
}
