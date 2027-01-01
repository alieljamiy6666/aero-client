package net.minecraft.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.init.AeroSounds;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client: registers Netherite and the Minecraft 26.3 ("Wilderness Bound")
 * blocks into the 1.12.2 block registry.
 *
 * ID rules (please keep them when adding more):
 * - Vanilla 1.12.2 uses block IDs 0-255 and item IDs 256-453 and 2256-2267.
 *   A block's item always gets the same number as the block, so new blocks
 *   must NOT use 256-511 (that would collide with vanilla items).
 * - New blocks use 512+. Vanilla servers never send these IDs, so
 *   multiplayer is unaffected; the blocks are fully usable in singleplayer.
 * - Chunk data for IDs above 511 needs more than vanilla's 13 palette bits,
 *   which {@link net.minecraft.world.chunk.BlockStateContainer} handles.
 *
 * Everything new here is listed in tools/aero_content.json too, which the
 * model/lang generator reads.
 */
public final class AeroBlocks {

	public static final int FIRST_ID = 512;

	public static Block ANCIENT_DEBRIS;
	public static Block NETHERITE_BLOCK;
	public static BlockAeroLog POPLAR_LOG;
	public static BlockAeroLog STRIPPED_POPLAR_LOG;
	public static BlockAeroLog POPLAR_WOOD;
	public static BlockAeroLog STRIPPED_POPLAR_WOOD;
	public static Block POPLAR_PLANKS;
	public static BlockStairs POPLAR_STAIRS;
	public static BlockSlab POPLAR_SLAB;
	public static BlockSlab DOUBLE_POPLAR_SLAB;
	public static BlockFence POPLAR_FENCE;
	public static BlockFenceGate POPLAR_FENCE_GATE;
	public static BlockAeroWrappers.Door POPLAR_DOOR;
	public static BlockTrapDoor POPLAR_TRAPDOOR;
	public static BlockButton POPLAR_BUTTON;
	public static BlockPressurePlate POPLAR_PRESSURE_PLATE;
	public static BlockAeroSapling POPLAR_SAPLING;
	public static BlockAeroLeaves RED_POPLAR_LEAVES;
	public static BlockAeroLeaves ORANGE_POPLAR_LEAVES;
	public static BlockAeroLeaves YELLOW_POPLAR_LEAVES;

	/** Minecraft 1.20 wood sets. */
	public static final WoodSet CHERRY = new WoodSet("cherry");
	public static final WoodSet BAMBOO = new WoodSet("bamboo");
	public static BlockPinkPetals PINK_PETALS;
	/** Minecraft 1.20 archaeology. */
	public static BlockSuspicious SUSPICIOUS_SAND;
	public static BlockSuspicious SUSPICIOUS_GRAVEL;
	public static BlockDecoratedPot DECORATED_POT;
	public static BlockAeroFlower TORCHFLOWER;
	public static BlockTorchflowerCrop TORCHFLOWER_CROP;
	public static BlockPitcherPlant PITCHER_PLANT;
	public static BlockPitcherCrop PITCHER_CROP;
	/** Minecraft 1.20: chiseled bookshelf and hanging signs. */
	public static BlockChiseledBookshelf CHISELED_BOOKSHELF;
	/** Hanging sign woods, in ID order (ceiling sign 624+2i, wall sign 625+2i). */
	public static final String[] HANGING_SIGN_WOODS = { "oak", "spruce", "birch", "jungle", "acacia", "dark_oak",
			"poplar", "cherry", "bamboo", "crimson", "warped", "mangrove" };
	public static final BlockHangingSign[] HANGING_SIGNS = new BlockHangingSign[12];
	public static final BlockWallHangingSign[] WALL_HANGING_SIGNS = new BlockWallHangingSign[12];
	/** The bamboo plant (1.14+, as in 1.20). */
	// ---------------- Minecraft 1.20: smithing, chains, copper, amethyst ----------------
	public static BlockSmithingTable SMITHING_TABLE;
	public static BlockChain CHAIN;
	/** Stripped oak, spruce, birch, jungle, acacia and dark oak logs (by planks metadata). */
	public static final BlockAeroLog[] STRIPPED_LOGS = new BlockAeroLog[6];
	/** Batch 10: the vanilla woods' bark blocks, stripped bark blocks (oak..dark oak, 1000-1011), and the
	 * trapdoors, buttons and pressure plates 1.12 only had in oak (spruce..dark oak, 1012-1026). */
	public static final BlockAeroLog[] WOODS = new BlockAeroLog[6], STRIPPED_WOODS = new BlockAeroLog[6];
	public static final BlockTrapDoor[] WOOD_TRAPDOORS = new BlockTrapDoor[5];
	public static final BlockButton[] WOOD_BUTTONS = new BlockButton[5];
	public static final BlockPressurePlate[] WOOD_PLATES = new BlockPressurePlate[5];
	public static final String[] VANILLA_WOODS = { "oak", "spruce", "birch", "jungle", "acacia", "dark_oak" };
	/** The attached (fence, chain, sneaking) hanging signs, 16 rotations, same order as {@link #HANGING_SIGNS}. */
	public static final BlockHangingSign[] ATTACHED_HANGING_SIGNS = new BlockHangingSign[12];
	public static BlockCopperOre COPPER_ORE;
	public static Block RAW_COPPER_BLOCK;
	/** By weathering stage: unaffected, exposed, weathered, oxidized. */
	public static final AeroCopper.Full[] COPPER_BLOCKS = new AeroCopper.Full[4];
	public static final AeroCopper.Full[] CUT_COPPER = new AeroCopper.Full[4];
	public static final AeroCopper.Stairs[] CUT_COPPER_STAIRS = new AeroCopper.Stairs[4];
	public static final AeroCopper.HalfSlab[] CUT_COPPER_SLABS = new AeroCopper.HalfSlab[4];
	public static final AeroCopper.DoubleSlab[] DOUBLE_CUT_COPPER_SLABS = new AeroCopper.DoubleSlab[4];
	public static BlockAmethyst AMETHYST_BLOCK;
	public static BlockBuddingAmethyst BUDDING_AMETHYST;
	public static BlockAmethystCluster SMALL_AMETHYST_BUD, MEDIUM_AMETHYST_BUD, LARGE_AMETHYST_BUD, AMETHYST_CLUSTER;
	public static Block CALCITE;
	public static Block SMOOTH_BASALT;
	public static BlockTintedGlass TINTED_GLASS;
	/** Every block added in this batch that has an item (for item models, creative tabs, lang). */
	public static final java.util.List<Block> ITEM_BLOCKS_120B = new java.util.ArrayList<Block>();

	// ---------------- Minecraft 1.20 batch 3: deepslate, waxed copper, lightning rod, bees (692-748) ----------------
	public static BlockDeepslate DEEPSLATE;
	public static Block COBBLED_DEEPSLATE, POLISHED_DEEPSLATE, DEEPSLATE_BRICKS, CRACKED_DEEPSLATE_BRICKS,
			DEEPSLATE_TILES, CRACKED_DEEPSLATE_TILES, CHISELED_DEEPSLATE, TUFF;
	public static BlockDeepslateOre DEEPSLATE_COAL_ORE, DEEPSLATE_IRON_ORE, DEEPSLATE_GOLD_ORE, DEEPSLATE_LAPIS_ORE,
			DEEPSLATE_DIAMOND_ORE, DEEPSLATE_EMERALD_ORE, DEEPSLATE_COPPER_ORE;
	public static BlockDeepslateOre.Redstone DEEPSLATE_REDSTONE_ORE, LIT_DEEPSLATE_REDSTONE_ORE;
	public static BlockStairs COBBLED_DEEPSLATE_STAIRS, POLISHED_DEEPSLATE_STAIRS, DEEPSLATE_BRICK_STAIRS,
			DEEPSLATE_TILE_STAIRS;
	public static BlockAeroSlab COBBLED_DEEPSLATE_SLAB, POLISHED_DEEPSLATE_SLAB, DEEPSLATE_BRICK_SLAB,
			DEEPSLATE_TILE_SLAB;
	/** By weathering stage, like {@link #COPPER_BLOCKS}. */
	public static final AeroCopper.WaxedFull[] WAXED_COPPER_BLOCKS = new AeroCopper.WaxedFull[4];
	public static final AeroCopper.WaxedFull[] WAXED_CUT_COPPER = new AeroCopper.WaxedFull[4];
	public static final AeroCopper.WaxedStairs[] WAXED_CUT_COPPER_STAIRS = new AeroCopper.WaxedStairs[4];
	public static final AeroCopper.WaxedHalfSlab[] WAXED_CUT_COPPER_SLABS = new AeroCopper.WaxedHalfSlab[4];
	public static final AeroCopper.WaxedDoubleSlab[] DOUBLE_WAXED_CUT_COPPER_SLABS = new AeroCopper.WaxedDoubleSlab[4];
	public static BlockLightningRod LIGHTNING_ROD;
	public static BlockBeehive BEE_NEST, BEEHIVE;
	public static Block HONEYCOMB_BLOCK;
	public static BlockHoney HONEY_BLOCK;
	public static BlockAeroFlower CORNFLOWER, LILY_OF_THE_VALLEY;
	public static BlockAeroWall COBBLED_DEEPSLATE_WALL, POLISHED_DEEPSLATE_WALL, DEEPSLATE_BRICK_WALL,
			DEEPSLATE_TILE_WALL;
	public static BlockCampfire CAMPFIRE, SOUL_CAMPFIRE;

	// ---- Minecraft 1.20 batch 5 (IDs 755-815) ----
	/** The plain candle first, then the 16 colors in dye order (white ... black). */
	public static final BlockCandle[] CANDLES = new BlockCandle[17];
	public static final BlockCandleCake[] CANDLE_CAKES = new BlockCandleCake[17];
	public static BlockScaffolding SCAFFOLDING;
	public static Block BLACKSTONE, POLISHED_BLACKSTONE, POLISHED_BLACKSTONE_BRICKS, CRACKED_POLISHED_BLACKSTONE_BRICKS,
			CHISELED_POLISHED_BLACKSTONE, GILDED_BLACKSTONE;
	public static BlockStairs BLACKSTONE_STAIRS, POLISHED_BLACKSTONE_STAIRS, POLISHED_BLACKSTONE_BRICK_STAIRS;
	public static BlockAeroSlab BLACKSTONE_SLAB, POLISHED_BLACKSTONE_SLAB, POLISHED_BLACKSTONE_BRICK_SLAB;
	public static BlockAeroWall BLACKSTONE_WALL, POLISHED_BLACKSTONE_WALL, POLISHED_BLACKSTONE_BRICK_WALL;
	public static Block POLISHED_BLACKSTONE_PRESSURE_PLATE, POLISHED_BLACKSTONE_BUTTON;
	public static Block BASALT, POLISHED_BASALT;
	public static BlockLantern LANTERN;
	public static BlockSnifferEgg SNIFFER_EGG;
	// ---- Minecraft 1.20 batch 6 (IDs 815-889) ----
	public static Block SOUL_SOIL, CRYING_OBSIDIAN, LODESTONE, NETHER_GOLD_ORE, SHROOMLIGHT, WARPED_WART_BLOCK;
	public static BlockSoulFire SOUL_FIRE;
	public static BlockSoulTorch SOUL_TORCH;
	public static BlockLantern SOUL_LANTERN;
	/** The Nether woods: stem/hyphae in log/wood, no sapling or leaves. */
	public static final WoodSet CRIMSON = new WoodSet("crimson");
	public static final WoodSet WARPED = new WoodSet("warped");
	/** Minecraft 1.20 batch 9: mangrove wood (960-975; the propagule is in AeroMangroveBlocks). */
	public static final WoodSet MANGROVE = new WoodSet("mangrove");
	public static BlockNylium CRIMSON_NYLIUM, WARPED_NYLIUM;
	public static BlockNetherPlant CRIMSON_FUNGUS, WARPED_FUNGUS, CRIMSON_ROOTS, WARPED_ROOTS, NETHER_SPROUTS;
	public static BlockNetherVines WEEPING_VINES, WEEPING_VINES_PLANT, TWISTING_VINES, TWISTING_VINES_PLANT;
	public static Block MOSS_BLOCK, MOSS_CARPET, SPORE_BLOSSOM, ROOTED_DIRT, HANGING_ROOTS;
	public static BlockLush.Azalea AZALEA, FLOWERING_AZALEA;
	public static BlockAeroLeaves AZALEA_LEAVES, FLOWERING_AZALEA_LEAVES;
	public static BlockCaveVines CAVE_VINES, CAVE_VINES_PLANT;

	/** Half slab -> its double slab, for the slab items. */
	public static final java.util.Map<Block, Block> SLAB_DOUBLES = new java.util.HashMap<Block, Block>();
	/** Stone ore -> its deepslate version (what ores turn into when they generate in deepslate). */
	public static final java.util.Map<Block, Block> DEEPSLATE_ORES = new java.util.HashMap<Block, Block>();

	public static BlockBamboo BAMBOO_STALK;
	public static BlockBambooSapling BAMBOO_SAPLING;
	public static BlockRedShrub RED_SHRUB;
	public static BlockShelfMushroom SHELF_MUSHROOM;
	public static BlockStrawBed STRAW_BED;
	public static BlockCushion CUSHION;

	/** Indexed by EnumDyeColor metadata (0 = white ... 15 = black). */
	public static final BlockStairs[] WOOL_STAIRS = new BlockStairs[16];
	public static final BlockStairs[] CONCRETE_STAIRS = new BlockStairs[16];

	public static BlockColoredSlab WOOL_SLAB;
	public static BlockColoredSlab WOOL_SLAB2;
	public static BlockColoredSlab DOUBLE_WOOL_SLAB;
	public static BlockColoredSlab DOUBLE_WOOL_SLAB2;
	public static BlockColoredSlab CONCRETE_SLAB;
	public static BlockColoredSlab CONCRETE_SLAB2;
	public static BlockColoredSlab DOUBLE_CONCRETE_SLAB;
	public static BlockColoredSlab DOUBLE_CONCRETE_SLAB2;

	private AeroBlocks() {
	}

	private static void register(int id, String name, Block block) {
		Block.REGISTRY.register(id, new ResourceLocation(name), block);
	}

	private static Block vanilla(String name) {
		return Block.REGISTRY.getObject(new ResourceLocation(name));
	}

	/** Called from {@link Block#registerBlocks()} after every vanilla block. */
	static void registerBlocks() {
		// ---------------- Netherite ----------------
		ANCIENT_DEBRIS = new Block(Material.ROCK, MapColor.BLACK).setHardness(30.0F).setResistance(2000.0F)
				.setSoundType(SoundType.STONE).setUnlocalizedName("ancientDebris")
				.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
		register(512, "ancient_debris", ANCIENT_DEBRIS);

		NETHERITE_BLOCK = new Block(Material.IRON, MapColor.BLACK).setHardness(50.0F).setResistance(2000.0F)
				.setSoundType(SoundType.METAL).setUnlocalizedName("netheriteBlock")
				.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
		register(513, "netherite_block", NETHERITE_BLOCK);

		// ---------------- Poplar wood set ----------------
		STRIPPED_POPLAR_LOG = log(515, "stripped_poplar_log", "strippedPoplarLog", MapColor.SAND, MapColor.SAND);
		POPLAR_LOG = log(514, "poplar_log", "poplarLog", MapColor.SAND, MapColor.SILVER)
				.setStrippedVersion(STRIPPED_POPLAR_LOG);

		POPLAR_PLANKS = new Block(Material.WOOD, MapColor.SAND).setHardness(2.0F).setResistance(5.0F)
				.setSoundType(SoundType.WOOD).setUnlocalizedName("poplarPlanks")
				.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
		register(516, "poplar_planks", POPLAR_PLANKS);

		POPLAR_STAIRS = (BlockStairs) new BlockAeroWrappers.Stairs(POPLAR_PLANKS.getDefaultState())
				.setUnlocalizedName("stairsPoplar");
		register(517, "poplar_stairs", POPLAR_STAIRS);

		BlockAeroSlab[] poplarSlabs = slabs(518, "poplar", "poplarSlab", Material.WOOD, MapColor.SAND);
		POPLAR_SLAB = poplarSlabs[0];
		DOUBLE_POPLAR_SLAB = poplarSlabs[1];

		POPLAR_FENCE = (BlockFence) new BlockFence(Material.WOOD, MapColor.SAND).setHardness(2.0F)
				.setResistance(5.0F).setSoundType(SoundType.WOOD).setUnlocalizedName("poplarFence");
		register(520, "poplar_fence", POPLAR_FENCE);

		POPLAR_FENCE_GATE = (BlockFenceGate) new BlockFenceGate(BlockPlanks.EnumType.BIRCH).setHardness(2.0F)
				.setResistance(5.0F).setSoundType(SoundType.WOOD).setUnlocalizedName("poplarFenceGate");
		register(521, "poplar_fence_gate", POPLAR_FENCE_GATE);

		POPLAR_DOOR = (BlockAeroWrappers.Door) new BlockAeroWrappers.Door(Material.WOOD).setHardness(3.0F)
				.setSoundType(SoundType.WOOD).setUnlocalizedName("doorPoplar").disableStats();
		register(522, "poplar_door", POPLAR_DOOR);

		POPLAR_TRAPDOOR = (BlockTrapDoor) new BlockAeroWrappers.TrapDoor(Material.WOOD).setHardness(3.0F)
				.setSoundType(SoundType.WOOD).setUnlocalizedName("poplarTrapdoor").disableStats();
		register(523, "poplar_trapdoor", POPLAR_TRAPDOOR);

		POPLAR_BUTTON = (BlockButton) new BlockAeroWrappers.Button().setHardness(0.5F).setSoundType(SoundType.WOOD)
				.setUnlocalizedName("poplarButton");
		register(524, "poplar_button", POPLAR_BUTTON);

		POPLAR_PRESSURE_PLATE = (BlockPressurePlate) new BlockAeroWrappers.PressurePlate().setHardness(0.5F)
				.setSoundType(SoundType.WOOD).setUnlocalizedName("poplarPressurePlate");
		register(525, "poplar_pressure_plate", POPLAR_PRESSURE_PLATE);

		POPLAR_SAPLING = sapling(526, "poplar_sapling", "poplarSapling", BlockAeroSapling.Tree.POPLAR);
		RED_POPLAR_LEAVES = leaves(527, "red_poplar_leaves", "redPoplarLeaves", MapColor.RED, POPLAR_SAPLING);
		ORANGE_POPLAR_LEAVES = leaves(528, "orange_poplar_leaves", "orangePoplarLeaves", MapColor.ADOBE,
				POPLAR_SAPLING);
		YELLOW_POPLAR_LEAVES = leaves(529, "yellow_poplar_leaves", "yellowPoplarLeaves", MapColor.YELLOW,
				POPLAR_SAPLING);

		// ---------------- 26.3 flora + functional blocks ----------------
		RED_SHRUB = (BlockRedShrub) new BlockRedShrub().setHardness(0.0F).setSoundType(SoundType.PLANT)
				.setUnlocalizedName("redShrub");
		register(530, "red_shrub", RED_SHRUB);

		SHELF_MUSHROOM = (BlockShelfMushroom) new BlockShelfMushroom().setHardness(0.2F)
				.setSoundType(SoundType.WOOD).setUnlocalizedName("shelfMushroom");
		register(531, "shelf_mushroom", SHELF_MUSHROOM);

		STRAW_BED = (BlockStrawBed) new BlockStrawBed().setHardness(0.2F).setSoundType(SoundType.PLANT)
				.setUnlocalizedName("strawBed").disableStats();
		register(532, "straw_bed", STRAW_BED);

		CUSHION = (BlockCushion) new BlockCushion().setHardness(0.8F).setSoundType(SoundType.CLOTH)
				.setUnlocalizedName("cushion");
		register(533, "cushion", CUSHION);

		// ---------------- Wool + Concrete stairs (one block per color) ----------------
		Block wool = vanilla("wool");
		Block concrete = vanilla("concrete");

		for (EnumDyeColor color : EnumDyeColor.values()) {
			int m = color.getMetadata();
			IBlockState woolState = wool.getDefaultState().withProperty(BlockColored.COLOR, color);
			WOOL_STAIRS[m] = (BlockStairs) new BlockAeroWrappers.Stairs(woolState)
					.setUnlocalizedName("woolStairs." + color.getUnlocalizedName());
			register(540 + m, color.getName() + "_wool_stairs", WOOL_STAIRS[m]);
		}

		for (EnumDyeColor color : EnumDyeColor.values()) {
			int m = color.getMetadata();
			IBlockState concreteState = concrete.getDefaultState().withProperty(BlockColored.COLOR, color);
			CONCRETE_STAIRS[m] = (BlockStairs) new BlockAeroWrappers.Stairs(concreteState)
					.setUnlocalizedName("concreteStairs." + color.getUnlocalizedName());
			register(556 + m, color.getName() + "_concrete_stairs", CONCRETE_STAIRS[m]);
		}

		// ---------------- Wool + Concrete slabs (color in metadata) ----------------
		WOOL_SLAB = woolSlab(new BlockColoredSlab.LowHalf(Material.CLOTH));
		WOOL_SLAB2 = woolSlab(new BlockColoredSlab.HighHalf(Material.CLOTH));
		DOUBLE_WOOL_SLAB = woolSlab(new BlockColoredSlab.LowDouble(Material.CLOTH));
		DOUBLE_WOOL_SLAB2 = woolSlab(new BlockColoredSlab.HighDouble(Material.CLOTH));
		DOUBLE_WOOL_SLAB.setHalfSlab(WOOL_SLAB);
		DOUBLE_WOOL_SLAB2.setHalfSlab(WOOL_SLAB2);
		register(572, "wool_slab", WOOL_SLAB);
		register(573, "wool_slab2", WOOL_SLAB2);
		register(574, "double_wool_slab", DOUBLE_WOOL_SLAB);
		register(575, "double_wool_slab2", DOUBLE_WOOL_SLAB2);

		CONCRETE_SLAB = concreteSlab(new BlockColoredSlab.LowHalf(Material.ROCK));
		CONCRETE_SLAB2 = concreteSlab(new BlockColoredSlab.HighHalf(Material.ROCK));
		DOUBLE_CONCRETE_SLAB = concreteSlab(new BlockColoredSlab.LowDouble(Material.ROCK));
		DOUBLE_CONCRETE_SLAB2 = concreteSlab(new BlockColoredSlab.HighDouble(Material.ROCK));
		DOUBLE_CONCRETE_SLAB.setHalfSlab(CONCRETE_SLAB);
		DOUBLE_CONCRETE_SLAB2.setHalfSlab(CONCRETE_SLAB2);
		register(576, "concrete_slab", CONCRETE_SLAB);
		register(577, "concrete_slab2", CONCRETE_SLAB2);
		register(578, "double_concrete_slab", DOUBLE_CONCRETE_SLAB);
		register(579, "double_concrete_slab2", DOUBLE_CONCRETE_SLAB2);

		// ---------------- Poplar wood (bark on all sides) ----------------
		STRIPPED_POPLAR_WOOD = log(581, "stripped_poplar_wood", "strippedPoplarWood", MapColor.SAND, MapColor.SAND);
		POPLAR_WOOD = log(580, "poplar_wood", "poplarWood", MapColor.SILVER, MapColor.SILVER)
				.setStrippedVersion(STRIPPED_POPLAR_WOOD);

		// ---------------- Minecraft 1.20: Cherry ----------------
		WoodSet c = CHERRY;
		c.strippedLog = log(583, "stripped_cherry_log", "strippedCherryLog", MapColor.PINK, MapColor.PINK);
		c.log = log(582, "cherry_log", "cherryLog", MapColor.PINK, MapColor.GRAY).setStrippedVersion(c.strippedLog);
		c.strippedWood = log(585, "stripped_cherry_wood", "strippedCherryWood", MapColor.PINK, MapColor.PINK);
		c.wood = log(584, "cherry_wood", "cherryWood", MapColor.GRAY, MapColor.GRAY)
				.setStrippedVersion(c.strippedWood);
		c.planks = planks(586, "cherry_planks", "cherryPlanks", MapColor.PINK);
		c.stairs = stairs(587, "cherry_stairs", "stairsCherry", c.planks);
		BlockAeroSlab[] cs = slabs(588, "cherry", "cherrySlab", Material.WOOD, MapColor.PINK);
		c.slab = cs[0];
		c.doubleSlab = cs[1];
		c.fence = fence(590, "cherry_fence", "cherryFence", MapColor.PINK);
		c.fenceGate = gate(591, "cherry_fence_gate", "cherryFenceGate", BlockPlanks.EnumType.BIRCH);
		c.door = door(592, "cherry_door", "doorCherry");
		c.trapdoor = trapdoor(593, "cherry_trapdoor", "cherryTrapdoor");
		c.button = button(594, "cherry_button", "cherryButton");
		c.pressurePlate = plate(595, "cherry_pressure_plate", "cherryPressurePlate");
		c.sapling = sapling(596, "cherry_sapling", "cherrySapling", BlockAeroSapling.Tree.CHERRY);
		c.leaves = leaves(597, "cherry_leaves", "cherryLeaves", MapColor.PINK, c.sapling);
		PINK_PETALS = (BlockPinkPetals) new BlockPinkPetals().setHardness(0.0F).setSoundType(SoundType.PLANT)
				.setUnlocalizedName("pinkPetals");
		register(598, "pink_petals", PINK_PETALS);

		// ---------------- Minecraft 1.20: Bamboo ----------------
		WoodSet b = BAMBOO;
		b.strippedLog = log(601, "stripped_bamboo_block", "strippedBambooBlock", MapColor.YELLOW, MapColor.YELLOW);
		b.log = log(600, "bamboo_block", "bambooBlock", MapColor.YELLOW, MapColor.GREEN)
				.setStrippedVersion(b.strippedLog);
		b.planks = planks(602, "bamboo_planks", "bambooPlanks", MapColor.YELLOW);
		b.mosaic = planks(603, "bamboo_mosaic", "bambooMosaic", MapColor.YELLOW);
		b.stairs = stairs(604, "bamboo_stairs", "stairsBamboo", b.planks);
		b.mosaicStairs = stairs(605, "bamboo_mosaic_stairs", "stairsBambooMosaic", b.mosaic);
		BlockAeroSlab[] bs = slabs(606, "bamboo", "bambooSlab", Material.WOOD, MapColor.YELLOW);
		b.slab = bs[0];
		b.doubleSlab = bs[1];
		BlockAeroSlab[] ms = slabs(608, "bamboo_mosaic", "bambooMosaicSlab", Material.WOOD, MapColor.YELLOW);
		b.mosaicSlab = ms[0];
		b.doubleMosaicSlab = ms[1];
		b.fence = fence(610, "bamboo_fence", "bambooFence", MapColor.YELLOW);
		b.fenceGate = gate(611, "bamboo_fence_gate", "bambooFenceGate", BlockPlanks.EnumType.JUNGLE);
		b.door = door(612, "bamboo_door", "doorBamboo");
		b.trapdoor = trapdoor(613, "bamboo_trapdoor", "bambooTrapdoor");
		b.button = button(614, "bamboo_button", "bambooButton");
		b.pressurePlate = plate(615, "bamboo_pressure_plate", "bambooPressurePlate");

		// ---------------- Minecraft 1.20: archaeology ----------------
		SUSPICIOUS_SAND = (BlockSuspicious) new BlockSuspicious(false).setHardness(0.25F)
				.setSoundType(SoundType.SAND).setUnlocalizedName("suspiciousSand");
		register(616, "suspicious_sand", SUSPICIOUS_SAND);
		SUSPICIOUS_GRAVEL = (BlockSuspicious) new BlockSuspicious(true).setHardness(0.25F)
				.setSoundType(SoundType.GROUND).setUnlocalizedName("suspiciousGravel");
		register(617, "suspicious_gravel", SUSPICIOUS_GRAVEL);
		DECORATED_POT = (BlockDecoratedPot) new BlockDecoratedPot().setHardness(0.0F).setSoundType(SoundType.STONE)
				.setUnlocalizedName("decoratedPot");
		register(618, "decorated_pot", DECORATED_POT);
		TORCHFLOWER = (BlockAeroFlower) new BlockAeroFlower().setHardness(0.0F).setSoundType(SoundType.PLANT)
				.setUnlocalizedName("torchflower");
		register(619, "torchflower", TORCHFLOWER);
		TORCHFLOWER_CROP = (BlockTorchflowerCrop) new BlockTorchflowerCrop().setUnlocalizedName("torchflowerCrop");
		register(620, "torchflower_crop", TORCHFLOWER_CROP);
		PITCHER_PLANT = (BlockPitcherPlant) new BlockPitcherPlant().setHardness(0.0F).setSoundType(SoundType.PLANT)
				.setUnlocalizedName("pitcherPlant");
		register(621, "pitcher_plant", PITCHER_PLANT);
		PITCHER_CROP = (BlockPitcherCrop) new BlockPitcherCrop().setUnlocalizedName("pitcherCrop");
		register(622, "pitcher_crop", PITCHER_CROP);

		// ---------------- Minecraft 1.20: chiseled bookshelf, hanging signs ----------------
		CHISELED_BOOKSHELF = (BlockChiseledBookshelf) new BlockChiseledBookshelf().setHardness(1.5F)
				.setSoundType(SoundType.WOOD).setUnlocalizedName("chiseledBookshelf");
		register(623, "chiseled_bookshelf", CHISELED_BOOKSHELF);
		for (int i = 0; i < HANGING_SIGN_WOODS.length; ++i) {
			String wood = HANGING_SIGN_WOODS[i];
			HANGING_SIGNS[i] = (BlockHangingSign) new BlockHangingSign(wood).setHardness(1.0F)
					.setSoundType(SoundType.WOOD).setUnlocalizedName("hangingSign." + wood);
			WALL_HANGING_SIGNS[i] = (BlockWallHangingSign) new BlockWallHangingSign(wood).setHardness(1.0F)
					.setSoundType(SoundType.WOOD).setUnlocalizedName("hangingSign." + wood);
			HANGING_SIGNS[i].setCeiling(HANGING_SIGNS[i]);
			WALL_HANGING_SIGNS[i].setCeiling(HANGING_SIGNS[i]);
			// (crimson and warped came in batch 6: ids 863-866; mangrove in batch 9: 990-991)
			register(i < 9 ? 624 + 2 * i : i < 11 ? 863 + 2 * (i - 9) : 990, wood + "_hanging_sign", HANGING_SIGNS[i]);
			register(i < 9 ? 625 + 2 * i : i < 11 ? 864 + 2 * (i - 9) : 991, wood + "_wall_hanging_sign",
					WALL_HANGING_SIGNS[i]);
		}

		// ---------------- the bamboo plant ----------------
		BAMBOO_STALK = (BlockBamboo) new BlockBamboo().setHardness(1.0F).setSoundType(SoundType.WOOD)
				.setUnlocalizedName("bamboo");
		register(642, "bamboo", BAMBOO_STALK);
		BAMBOO_SAPLING = (BlockBambooSapling) new BlockBambooSapling().setHardness(1.0F)
				.setSoundType(SoundType.WOOD).setUnlocalizedName("bambooSapling");
		register(643, "bamboo_sapling", BAMBOO_SAPLING);

		registerSmithingCopperAmethyst();
		registerDeepslateBees();
		registerBatch5();
		registerBatch6();
		applySounds();
	}

	private static <T extends Block> T item120(int id, String name, T block) {
		register(id, name, block);
		ITEM_BLOCKS_120B.add(block);
		return block;
	}

	/**
	 * Minecraft 1.20 batch 2: Smithing Table, Chain, stripped vanilla logs,
	 * attached hanging signs (22.5 degree steps), copper and amethyst. IDs 644-691.
	 */
	private static void registerSmithingCopperAmethyst() {
		SMITHING_TABLE = item120(644, "smithing_table", (BlockSmithingTable) new BlockSmithingTable()
				.setHardness(2.5F).setSoundType(SoundType.WOOD).setUnlocalizedName("smithingTable"));
		CHAIN = item120(645, "chain", (BlockChain) new BlockChain().setHardness(5.0F).setResistance(6.0F)
				.setSoundType(AeroSounds.CHAIN).setUnlocalizedName("chain"));

		MapColor[] woodColors = { MapColor.WOOD, MapColor.OBSIDIAN, MapColor.SAND, MapColor.DIRT, MapColor.ADOBE,
				MapColor.BROWN };

		for (int i = 0; i < 6; ++i) {
			STRIPPED_LOGS[i] = item120(646 + i, "stripped_" + VANILLA_WOODS[i] + "_log",
					(BlockAeroLog) new BlockAeroLog(woodColors[i], woodColors[i])
							.setUnlocalizedName("strippedLog." + VANILLA_WOODS[i]));
		}

		for (int i = 0; i < HANGING_SIGN_WOODS.length; ++i) {
			String wood = HANGING_SIGN_WOODS[i];
			ATTACHED_HANGING_SIGNS[i] = (BlockHangingSign) new BlockHangingSign(wood, true).setHardness(1.0F)
					.setUnlocalizedName("hangingSign." + wood);
			ATTACHED_HANGING_SIGNS[i].setCeiling(HANGING_SIGNS[i]);
			HANGING_SIGNS[i].setAttachedVariant(ATTACHED_HANGING_SIGNS[i]);
			register(i < 9 ? 652 + i : i < 11 ? 867 + (i - 9) : 992, wood + "_attached_hanging_sign",
					ATTACHED_HANGING_SIGNS[i]);
		}

		COPPER_ORE = item120(661, "copper_ore", (BlockCopperOre) new BlockCopperOre().setHardness(3.0F)
				.setResistance(5.0F).setSoundType(SoundType.STONE).setUnlocalizedName("copperOre"));
		RAW_COPPER_BLOCK = item120(662, "raw_copper_block",
				new Block(Material.ROCK, MapColor.ADOBE).setHardness(5.0F).setResistance(10.0F)
						.setSoundType(SoundType.STONE).setUnlocalizedName("rawCopperBlock")
						.setCreativeTab(CreativeTabs.BUILDING_BLOCKS));

		String[] stageNames = { "", "exposed", "weathered", "oxidized" };

		for (int i = 0; i < 4; ++i) {
			String p = AeroCopper.STAGES[i];
			String u = stageNames[i];
			COPPER_BLOCKS[i] = item120(663 + i, i == 0 ? "copper_block" : p + "copper",
					(AeroCopper.Full) new AeroCopper.Full(i).setHardness(3.0F).setResistance(6.0F)
							.setSoundType(AeroSounds.COPPER).setUnlocalizedName("copper." + (i == 0 ? "block" : u)));
		}

		for (int i = 0; i < 4; ++i) {
			String p = AeroCopper.STAGES[i];
			CUT_COPPER[i] = item120(667 + i, p + "cut_copper",
					(AeroCopper.Full) new AeroCopper.Full(i).setHardness(3.0F).setResistance(6.0F)
							.setSoundType(AeroSounds.COPPER).setUnlocalizedName("cutCopper." + stage(i)));
		}

		for (int i = 0; i < 4; ++i) {
			String p = AeroCopper.STAGES[i];
			CUT_COPPER_STAIRS[i] = item120(671 + i, p + "cut_copper_stairs",
					(AeroCopper.Stairs) new AeroCopper.Stairs(CUT_COPPER[i].getDefaultState(), i)
							.setUnlocalizedName("cutCopperStairs." + stage(i)));
		}

		for (int i = 0; i < 4; ++i) {
			String p = AeroCopper.STAGES[i];
			CUT_COPPER_SLABS[i] = (AeroCopper.HalfSlab) new AeroCopper.HalfSlab(i).setHardness(3.0F)
					.setResistance(6.0F).setSoundType(AeroSounds.COPPER)
					.setUnlocalizedName("cutCopperSlab." + stage(i));
			DOUBLE_CUT_COPPER_SLABS[i] = (AeroCopper.DoubleSlab) new AeroCopper.DoubleSlab(i).setHardness(3.0F)
					.setResistance(6.0F).setSoundType(AeroSounds.COPPER)
					.setUnlocalizedName("cutCopperSlab." + stage(i));
			DOUBLE_CUT_COPPER_SLABS[i].setHalfSlab(CUT_COPPER_SLABS[i]);
			item120(675 + 2 * i, p + "cut_copper_slab", CUT_COPPER_SLABS[i]);
			register(676 + 2 * i, "double_" + p + "cut_copper_slab", DOUBLE_CUT_COPPER_SLABS[i]);
		}

		for (int i = 0; i < 4; ++i) {
			COPPER_BLOCKS[i].next = i < 3 ? COPPER_BLOCKS[i + 1] : null;
			COPPER_BLOCKS[i].previous = i > 0 ? COPPER_BLOCKS[i - 1] : null;
			CUT_COPPER[i].next = i < 3 ? CUT_COPPER[i + 1] : null;
			CUT_COPPER[i].previous = i > 0 ? CUT_COPPER[i - 1] : null;
			CUT_COPPER_STAIRS[i].next = i < 3 ? CUT_COPPER_STAIRS[i + 1] : null;
			CUT_COPPER_STAIRS[i].previous = i > 0 ? CUT_COPPER_STAIRS[i - 1] : null;
			CUT_COPPER_SLABS[i].next = i < 3 ? CUT_COPPER_SLABS[i + 1] : null;
			CUT_COPPER_SLABS[i].previous = i > 0 ? CUT_COPPER_SLABS[i - 1] : null;
			DOUBLE_CUT_COPPER_SLABS[i].next = i < 3 ? DOUBLE_CUT_COPPER_SLABS[i + 1] : null;
			DOUBLE_CUT_COPPER_SLABS[i].previous = i > 0 ? DOUBLE_CUT_COPPER_SLABS[i - 1] : null;
		}

		AMETHYST_BLOCK = item120(683, "amethyst_block", (BlockAmethyst) new BlockAmethyst().setHardness(1.5F)
				.setSoundType(AeroSounds.AMETHYST).setUnlocalizedName("amethystBlock"));
		BUDDING_AMETHYST = item120(684, "budding_amethyst", (BlockBuddingAmethyst) new BlockBuddingAmethyst()
				.setHardness(1.5F).setSoundType(AeroSounds.AMETHYST).setUnlocalizedName("buddingAmethyst"));
		AMETHYST_CLUSTER = (BlockAmethystCluster) new BlockAmethystCluster(7, 3, true).setHardness(1.5F)
				.setLightLevel(5.0F / 15.0F).setSoundType(AeroSounds.AMETHYST_CLUSTER)
				.setUnlocalizedName("amethystCluster");
		LARGE_AMETHYST_BUD = ((BlockAmethystCluster) new BlockAmethystCluster(5, 3, false).setHardness(1.5F)
				.setLightLevel(4.0F / 15.0F).setSoundType(AeroSounds.LARGE_AMETHYST_BUD)
				.setUnlocalizedName("largeAmethystBud")).setNext(AMETHYST_CLUSTER);
		MEDIUM_AMETHYST_BUD = ((BlockAmethystCluster) new BlockAmethystCluster(4, 3, false).setHardness(1.5F)
				.setLightLevel(2.0F / 15.0F).setSoundType(AeroSounds.MEDIUM_AMETHYST_BUD)
				.setUnlocalizedName("mediumAmethystBud")).setNext(LARGE_AMETHYST_BUD);
		SMALL_AMETHYST_BUD = ((BlockAmethystCluster) new BlockAmethystCluster(3, 4, false).setHardness(1.5F)
				.setLightLevel(1.0F / 15.0F).setSoundType(AeroSounds.SMALL_AMETHYST_BUD)
				.setUnlocalizedName("smallAmethystBud")).setNext(MEDIUM_AMETHYST_BUD);
		item120(685, "small_amethyst_bud", SMALL_AMETHYST_BUD);
		item120(686, "medium_amethyst_bud", MEDIUM_AMETHYST_BUD);
		item120(687, "large_amethyst_bud", LARGE_AMETHYST_BUD);
		item120(688, "amethyst_cluster", AMETHYST_CLUSTER);
		CALCITE = item120(689, "calcite", new Block(Material.ROCK, MapColor.field_193561_M)
				.setHardness(0.75F).setSoundType(AeroSounds.CALCITE).setUnlocalizedName("calcite")
				.setCreativeTab(CreativeTabs.BUILDING_BLOCKS));
		SMOOTH_BASALT = item120(690, "smooth_basalt", new Block(Material.ROCK, MapColor.BLACK).setHardness(1.25F)
				.setResistance(4.2F).setSoundType(AeroSounds.BASALT).setUnlocalizedName("smoothBasalt")
				.setCreativeTab(CreativeTabs.BUILDING_BLOCKS));
		TINTED_GLASS = item120(691, "tinted_glass", (BlockTintedGlass) new BlockTintedGlass().setHardness(0.3F)
				.setSoundType(SoundType.GLASS).setUnlocalizedName("tintedGlass"));
	}

	/**
	 * Minecraft 1.20 batch 3: the deepslate layer, waxed copper, the lightning
	 * rod, bee nests and beehives, honey and two flowers bees like. IDs 692-748.
	 */
	private static void registerDeepslateBees() {
		DEEPSLATE = item120(692, "deepslate", (BlockDeepslate) new BlockDeepslate().setHardness(3.0F)
				.setResistance(6.0F).setSoundType(AeroSounds.DEEPSLATE).setUnlocalizedName("deepslate"));
		COBBLED_DEEPSLATE = item120(693, "cobbled_deepslate", stone(3.5F, AeroSounds.DEEPSLATE, "cobbledDeepslate"));
		POLISHED_DEEPSLATE = item120(694, "polished_deepslate",
				stone(3.5F, AeroSounds.POLISHED_DEEPSLATE, "polishedDeepslate"));
		DEEPSLATE_BRICKS = item120(695, "deepslate_bricks", stone(3.5F, AeroSounds.DEEPSLATE_BRICKS, "deepslateBricks"));
		CRACKED_DEEPSLATE_BRICKS = item120(696, "cracked_deepslate_bricks",
				stone(3.5F, AeroSounds.DEEPSLATE_BRICKS, "crackedDeepslateBricks"));
		DEEPSLATE_TILES = item120(697, "deepslate_tiles", stone(3.5F, AeroSounds.DEEPSLATE_TILES, "deepslateTiles"));
		CRACKED_DEEPSLATE_TILES = item120(698, "cracked_deepslate_tiles",
				stone(3.5F, AeroSounds.DEEPSLATE_TILES, "crackedDeepslateTiles"));
		CHISELED_DEEPSLATE = item120(699, "chiseled_deepslate",
				stone(3.5F, AeroSounds.DEEPSLATE_BRICKS, "chiseledDeepslate"));
		TUFF = item120(700, "tuff", new Block(Material.ROCK, MapColor.field_193568_T).setHardness(1.5F)
				.setResistance(6.0F).setSoundType(AeroSounds.TUFF).setUnlocalizedName("tuff")
				.setCreativeTab(CreativeTabs.BUILDING_BLOCKS));

		DEEPSLATE_COAL_ORE = item120(701, "deepslate_coal_ore", deepslateOre(Blocks.COAL_ORE, "deepslateCoalOre"));
		DEEPSLATE_IRON_ORE = item120(702, "deepslate_iron_ore", deepslateOre(Blocks.IRON_ORE, "deepslateIronOre"));
		DEEPSLATE_GOLD_ORE = item120(703, "deepslate_gold_ore", deepslateOre(Blocks.GOLD_ORE, "deepslateGoldOre"));
		DEEPSLATE_REDSTONE_ORE = item120(704, "deepslate_redstone_ore", (BlockDeepslateOre.Redstone) new BlockDeepslateOre.Redstone(false)
				.setHardness(4.5F).setResistance(3.0F).setSoundType(AeroSounds.DEEPSLATE)
				.setUnlocalizedName("deepslateRedstoneOre"));
		LIT_DEEPSLATE_REDSTONE_ORE = (BlockDeepslateOre.Redstone) new BlockDeepslateOre.Redstone(true)
				.setLightLevel(0.625F).setHardness(4.5F).setResistance(3.0F).setSoundType(AeroSounds.DEEPSLATE)
				.setUnlocalizedName("deepslateRedstoneOre");
		register(705, "lit_deepslate_redstone_ore", LIT_DEEPSLATE_REDSTONE_ORE);
		DEEPSLATE_LAPIS_ORE = item120(706, "deepslate_lapis_ore", deepslateOre(Blocks.LAPIS_ORE, "deepslateLapisOre"));
		DEEPSLATE_DIAMOND_ORE = item120(707, "deepslate_diamond_ore",
				deepslateOre(Blocks.DIAMOND_ORE, "deepslateDiamondOre"));
		DEEPSLATE_EMERALD_ORE = item120(708, "deepslate_emerald_ore",
				deepslateOre(Blocks.EMERALD_ORE, "deepslateEmeraldOre"));
		DEEPSLATE_COPPER_ORE = item120(709, "deepslate_copper_ore", deepslateOre(COPPER_ORE, "deepslateCopperOre"));
		DEEPSLATE_ORES.put(Blocks.COAL_ORE, DEEPSLATE_COAL_ORE);
		DEEPSLATE_ORES.put(Blocks.IRON_ORE, DEEPSLATE_IRON_ORE);
		DEEPSLATE_ORES.put(Blocks.GOLD_ORE, DEEPSLATE_GOLD_ORE);
		DEEPSLATE_ORES.put(Blocks.REDSTONE_ORE, DEEPSLATE_REDSTONE_ORE);
		DEEPSLATE_ORES.put(Blocks.LAPIS_ORE, DEEPSLATE_LAPIS_ORE);
		DEEPSLATE_ORES.put(Blocks.DIAMOND_ORE, DEEPSLATE_DIAMOND_ORE);
		DEEPSLATE_ORES.put(Blocks.EMERALD_ORE, DEEPSLATE_EMERALD_ORE);
		DEEPSLATE_ORES.put(COPPER_ORE, DEEPSLATE_COPPER_ORE);

		COBBLED_DEEPSLATE_STAIRS = item120(710, "cobbled_deepslate_stairs",
				(BlockStairs) new BlockAeroWrappers.Stairs(COBBLED_DEEPSLATE.getDefaultState())
						.setUnlocalizedName("cobbledDeepslateStairs"));
		POLISHED_DEEPSLATE_STAIRS = item120(711, "polished_deepslate_stairs",
				(BlockStairs) new BlockAeroWrappers.Stairs(POLISHED_DEEPSLATE.getDefaultState())
						.setUnlocalizedName("polishedDeepslateStairs"));
		DEEPSLATE_BRICK_STAIRS = item120(712, "deepslate_brick_stairs",
				(BlockStairs) new BlockAeroWrappers.Stairs(DEEPSLATE_BRICKS.getDefaultState())
						.setUnlocalizedName("deepslateBrickStairs"));
		DEEPSLATE_TILE_STAIRS = item120(713, "deepslate_tile_stairs",
				(BlockStairs) new BlockAeroWrappers.Stairs(DEEPSLATE_TILES.getDefaultState())
						.setUnlocalizedName("deepslateTileStairs"));
		COBBLED_DEEPSLATE_SLAB = stoneSlab(714, "cobbled_deepslate", AeroSounds.DEEPSLATE, "cobbledDeepslateSlab");
		POLISHED_DEEPSLATE_SLAB = stoneSlab(716, "polished_deepslate", AeroSounds.POLISHED_DEEPSLATE,
				"polishedDeepslateSlab");
		DEEPSLATE_BRICK_SLAB = stoneSlab(718, "deepslate_brick", AeroSounds.DEEPSLATE_BRICKS, "deepslateBrickSlab");
		DEEPSLATE_TILE_SLAB = stoneSlab(720, "deepslate_tile", AeroSounds.DEEPSLATE_TILES, "deepslateTileSlab");

		// ---- waxed copper: never weathers ----
		for (int i = 0; i < 4; ++i) {
			String p = AeroCopper.STAGES[i];
			WAXED_COPPER_BLOCKS[i] = item120(722 + i, i == 0 ? "waxed_copper_block" : "waxed_" + p + "copper",
					(AeroCopper.WaxedFull) new AeroCopper.WaxedFull(COPPER_BLOCKS[i]).setHardness(3.0F)
							.setResistance(6.0F).setSoundType(AeroSounds.COPPER)
							.setUnlocalizedName("waxedCopper." + stage(i)));
			WAXED_CUT_COPPER[i] = item120(726 + i, "waxed_" + p + "cut_copper",
					(AeroCopper.WaxedFull) new AeroCopper.WaxedFull(CUT_COPPER[i]).setHardness(3.0F)
							.setResistance(6.0F).setSoundType(AeroSounds.COPPER)
							.setUnlocalizedName("waxedCutCopper." + stage(i)));
		}

		for (int i = 0; i < 4; ++i) {
			String p = AeroCopper.STAGES[i];
			WAXED_CUT_COPPER_STAIRS[i] = item120(730 + i, "waxed_" + p + "cut_copper_stairs",
					(AeroCopper.WaxedStairs) new AeroCopper.WaxedStairs(WAXED_CUT_COPPER[i].getDefaultState(),
							CUT_COPPER_STAIRS[i]).setUnlocalizedName("waxedCutCopperStairs." + stage(i)));
		}

		for (int i = 0; i < 4; ++i) {
			String p = AeroCopper.STAGES[i];
			WAXED_CUT_COPPER_SLABS[i] = (AeroCopper.WaxedHalfSlab) new AeroCopper.WaxedHalfSlab(i).setHardness(3.0F)
					.setResistance(6.0F).setSoundType(AeroSounds.COPPER)
					.setUnlocalizedName("waxedCutCopperSlab." + stage(i));
			DOUBLE_WAXED_CUT_COPPER_SLABS[i] = (AeroCopper.WaxedDoubleSlab) new AeroCopper.WaxedDoubleSlab(i)
					.setHardness(3.0F).setResistance(6.0F).setSoundType(AeroSounds.COPPER)
					.setUnlocalizedName("waxedCutCopperSlab." + stage(i));
			DOUBLE_WAXED_CUT_COPPER_SLABS[i].setHalfSlab(WAXED_CUT_COPPER_SLABS[i]);
			WAXED_CUT_COPPER_SLABS[i].unwaxed = CUT_COPPER_SLABS[i];
			DOUBLE_WAXED_CUT_COPPER_SLABS[i].unwaxed = DOUBLE_CUT_COPPER_SLABS[i];
			item120(734 + 2 * i, "waxed_" + p + "cut_copper_slab", WAXED_CUT_COPPER_SLABS[i]);
			register(735 + 2 * i, "double_waxed_" + p + "cut_copper_slab", DOUBLE_WAXED_CUT_COPPER_SLABS[i]);
			SLAB_DOUBLES.put(WAXED_CUT_COPPER_SLABS[i], DOUBLE_WAXED_CUT_COPPER_SLABS[i]);
			SLAB_DOUBLES.put(CUT_COPPER_SLABS[i], DOUBLE_CUT_COPPER_SLABS[i]);
		}

		for (int i = 0; i < 4; ++i) {
			AeroCopper.WAXED.put(COPPER_BLOCKS[i], WAXED_COPPER_BLOCKS[i]);
			AeroCopper.WAXED.put(CUT_COPPER[i], WAXED_CUT_COPPER[i]);
			AeroCopper.WAXED.put(CUT_COPPER_STAIRS[i], WAXED_CUT_COPPER_STAIRS[i]);
			AeroCopper.WAXED.put(CUT_COPPER_SLABS[i], WAXED_CUT_COPPER_SLABS[i]);
			AeroCopper.WAXED.put(DOUBLE_CUT_COPPER_SLABS[i], DOUBLE_WAXED_CUT_COPPER_SLABS[i]);
		}

		// ---- lightning rod, bees, honey ----
		LIGHTNING_ROD = item120(742, "lightning_rod", (BlockLightningRod) new BlockLightningRod().setHardness(3.0F)
				.setResistance(6.0F).setSoundType(AeroSounds.COPPER).setUnlocalizedName("lightningRod"));
		BEE_NEST = item120(743, "bee_nest", (BlockBeehive) new BlockBeehive(true).setHardness(0.3F)
				.setSoundType(SoundType.WOOD).setUnlocalizedName("beeNest"));
		BEEHIVE = item120(744, "beehive", (BlockBeehive) new BlockBeehive(false).setHardness(0.6F)
				.setSoundType(SoundType.WOOD).setUnlocalizedName("beehive"));
		HONEYCOMB_BLOCK = item120(745, "honeycomb_block", new Block(Material.CLAY, MapColor.ADOBE).setHardness(0.6F)
				.setSoundType(AeroSounds.CORAL_BLOCK).setUnlocalizedName("honeycombBlock")
				.setCreativeTab(CreativeTabs.DECORATIONS));
		HONEY_BLOCK = item120(746, "honey_block", (BlockHoney) new BlockHoney().setHardness(0.0F)
				.setSoundType(AeroSounds.HONEY_BLOCK).setUnlocalizedName("honeyBlock"));
		CORNFLOWER = item120(747, "cornflower", (BlockAeroFlower) new BlockAeroFlower().setHardness(0.0F)
				.setSoundType(SoundType.PLANT).setUnlocalizedName("cornflower"));
		LILY_OF_THE_VALLEY = item120(748, "lily_of_the_valley", (BlockAeroFlower) new BlockAeroFlower()
				.setHardness(0.0F).setSoundType(SoundType.PLANT).setUnlocalizedName("lilyOfTheValley"));

		// ---- deepslate walls, campfires (749-754) ----
		COBBLED_DEEPSLATE_WALL = item120(749, "cobbled_deepslate_wall",
				(BlockAeroWall) new BlockAeroWall(COBBLED_DEEPSLATE).setUnlocalizedName("cobbledDeepslateWall"));
		POLISHED_DEEPSLATE_WALL = item120(750, "polished_deepslate_wall",
				(BlockAeroWall) new BlockAeroWall(POLISHED_DEEPSLATE).setUnlocalizedName("polishedDeepslateWall"));
		DEEPSLATE_BRICK_WALL = item120(751, "deepslate_brick_wall",
				(BlockAeroWall) new BlockAeroWall(DEEPSLATE_BRICKS).setUnlocalizedName("deepslateBrickWall"));
		DEEPSLATE_TILE_WALL = item120(752, "deepslate_tile_wall",
				(BlockAeroWall) new BlockAeroWall(DEEPSLATE_TILES).setUnlocalizedName("deepslateTileWall"));
		CAMPFIRE = item120(753, "campfire", (BlockCampfire) new BlockCampfire(false).setHardness(2.0F)
				.setSoundType(SoundType.WOOD).setUnlocalizedName("campfire"));
		SOUL_CAMPFIRE = item120(754, "soul_campfire", (BlockCampfire) new BlockCampfire(true).setHardness(2.0F)
				.setSoundType(SoundType.WOOD).setUnlocalizedName("soulCampfire"));
	}

	/**
	 * Minecraft 1.20 batch 5: candles and candle cakes, scaffolding, the
	 * blackstone family, basalt, lanterns, the sniffer egg. IDs 755-815.
	 */
	private static void registerBatch5() {
		for (int i = 0; i < 17; ++i) {
			net.minecraft.item.EnumDyeColor color = i == 0 ? null : net.minecraft.item.EnumDyeColor.byMetadata(i - 1);
			// 1.12 calls light gray "silver"; 1.20's name is light_gray_candle
			String name = color == null ? "candle"
					: (color == net.minecraft.item.EnumDyeColor.SILVER ? "light_gray" : color.getName()) + "_candle";
			String unloc = color == null ? "candle" : "candle." + color.getUnlocalizedName();
			CANDLES[i] = (BlockCandle) new BlockCandle(color).setSoundType(AeroSounds.CANDLE).setUnlocalizedName(unloc);
			register(755 + i, name, CANDLES[i]);
			CANDLE_CAKES[i] = (BlockCandleCake) new BlockCandleCake(CANDLES[i]).setUnlocalizedName("candleCake");
			register(772 + i, name + "_cake", CANDLE_CAKES[i]);
		}

		SCAFFOLDING = (BlockScaffolding) new BlockScaffolding().setSoundType(AeroSounds.SCAFFOLDING)
				.setUnlocalizedName("scaffolding");
		register(789, "scaffolding", SCAFFOLDING);

		// ---- blackstone (1.20 sounds: plain stone, gilded has its own) ----
		BLACKSTONE = item120(790, "blackstone", blackstone(1.5F, "blackstone"));
		POLISHED_BLACKSTONE = item120(791, "polished_blackstone", blackstone(2.0F, "polishedBlackstone"));
		POLISHED_BLACKSTONE_BRICKS = item120(792, "polished_blackstone_bricks",
				blackstone(1.5F, "polishedBlackstoneBricks"));
		CRACKED_POLISHED_BLACKSTONE_BRICKS = item120(793, "cracked_polished_blackstone_bricks",
				blackstone(1.5F, "crackedPolishedBlackstoneBricks"));
		CHISELED_POLISHED_BLACKSTONE = item120(794, "chiseled_polished_blackstone",
				blackstone(1.5F, "chiseledPolishedBlackstone"));
		GILDED_BLACKSTONE = item120(795, "gilded_blackstone", new BlockGildedBlackstone().setHardness(1.5F)
				.setResistance(6.0F).setSoundType(AeroSounds.GILDED_BLACKSTONE).setUnlocalizedName("gildedBlackstone"));
		BLACKSTONE_STAIRS = item120(796, "blackstone_stairs",
				(BlockStairs) new BlockAeroWrappers.Stairs(BLACKSTONE.getDefaultState())
						.setUnlocalizedName("blackstoneStairs"));
		POLISHED_BLACKSTONE_STAIRS = item120(797, "polished_blackstone_stairs",
				(BlockStairs) new BlockAeroWrappers.Stairs(POLISHED_BLACKSTONE.getDefaultState())
						.setUnlocalizedName("polishedBlackstoneStairs"));
		POLISHED_BLACKSTONE_BRICK_STAIRS = item120(798, "polished_blackstone_brick_stairs",
				(BlockStairs) new BlockAeroWrappers.Stairs(POLISHED_BLACKSTONE_BRICKS.getDefaultState())
						.setUnlocalizedName("polishedBlackstoneBrickStairs"));
		BLACKSTONE_SLAB = stoneSlab(799, "blackstone", SoundType.STONE, "blackstoneSlab");
		POLISHED_BLACKSTONE_SLAB = stoneSlab(801, "polished_blackstone", SoundType.STONE, "polishedBlackstoneSlab");
		POLISHED_BLACKSTONE_BRICK_SLAB = stoneSlab(803, "polished_blackstone_brick", SoundType.STONE,
				"polishedBlackstoneBrickSlab");

		for (BlockAeroSlab slab : new BlockAeroSlab[] { BLACKSTONE_SLAB, POLISHED_BLACKSTONE_SLAB,
				POLISHED_BLACKSTONE_BRICK_SLAB }) {
			slab.setHardness(2.0F);
			SLAB_DOUBLES.get(slab).setHardness(2.0F);
		}

		BLACKSTONE_WALL = item120(805, "blackstone_wall",
				(BlockAeroWall) new BlockAeroWall(BLACKSTONE).setUnlocalizedName("blackstoneWall"));
		POLISHED_BLACKSTONE_WALL = item120(806, "polished_blackstone_wall",
				(BlockAeroWall) new BlockAeroWall(POLISHED_BLACKSTONE).setUnlocalizedName("polishedBlackstoneWall"));
		POLISHED_BLACKSTONE_BRICK_WALL = item120(807, "polished_blackstone_brick_wall",
				(BlockAeroWall) new BlockAeroWall(POLISHED_BLACKSTONE_BRICKS)
						.setUnlocalizedName("polishedBlackstoneBrickWall"));
		POLISHED_BLACKSTONE_PRESSURE_PLATE = item120(808, "polished_blackstone_pressure_plate",
				new BlockAeroWrappers.StonePressurePlate().setHardness(0.5F).setSoundType(SoundType.STONE)
						.setUnlocalizedName("polishedBlackstonePressurePlate"));
		POLISHED_BLACKSTONE_BUTTON = item120(809, "polished_blackstone_button",
				new BlockAeroWrappers.StoneButton().setHardness(0.5F).setSoundType(SoundType.STONE)
						.setUnlocalizedName("polishedBlackstoneButton"));

		// ---- what bastions are built from (813 is left free) ----
		BASALT = item120(810, "basalt", new BlockAeroWrappers.Pillar(Material.ROCK, MapColor.BLACK).setHardness(1.25F)
				.setResistance(4.2F).setSoundType(AeroSounds.BASALT).setUnlocalizedName("basalt"));
		POLISHED_BASALT = item120(811, "polished_basalt", new BlockAeroWrappers.Pillar(Material.ROCK, MapColor.BLACK)
				.setHardness(1.25F).setResistance(4.2F).setSoundType(AeroSounds.BASALT)
				.setUnlocalizedName("polishedBasalt"));
		LANTERN = item120(812, "lantern", (BlockLantern) new BlockLantern(false).setSoundType(AeroSounds.LANTERN)
				.setUnlocalizedName("lantern"));

		// ---- the sniffer's egg ----
		SNIFFER_EGG = item120(814, "sniffer_egg", (BlockSnifferEgg) new BlockSnifferEgg().setHardness(0.5F)
				.setSoundType(SoundType.METAL).setUnlocalizedName("snifferEgg"));
	}

	private static void registerBatch6() {
		// ---- soul fire, soul soil, soul torch and lantern, crying obsidian, lodestone, nether gold ore ----
		SOUL_SOIL = item120(815, "soul_soil", new Block(Material.SAND, MapColor.BROWN).setHardness(0.5F)
				.setSoundType(AeroSounds.SOUL_SOIL).setUnlocalizedName("soulSoil")
				.setCreativeTab(CreativeTabs.BUILDING_BLOCKS));
		SOUL_FIRE = (BlockSoulFire) new BlockSoulFire().setHardness(0.0F).setSoundType(SoundType.CLOTH)
				.setUnlocalizedName("soulFire");
		register(816, "soul_fire", SOUL_FIRE);
		SOUL_TORCH = item120(817, "soul_torch", (BlockSoulTorch) new BlockSoulTorch().setHardness(0.0F)
				.setSoundType(SoundType.WOOD).setUnlocalizedName("soulTorch"));
		SOUL_LANTERN = item120(818, "soul_lantern", (BlockLantern) new BlockLantern(true)
				.setSoundType(AeroSounds.LANTERN).setUnlocalizedName("soulLantern"));
		CRYING_OBSIDIAN = item120(819, "crying_obsidian", new BlockCryingObsidian().setSoundType(SoundType.STONE)
				.setUnlocalizedName("cryingObsidian"));
		LODESTONE = item120(820, "lodestone", new Block(Material.ANVIL, MapColor.IRON).setHardness(3.5F)
				.setResistance(3.5F).setSoundType(AeroSounds.LODESTONE).setUnlocalizedName("lodestone")
				.setCreativeTab(CreativeTabs.DECORATIONS));
		NETHER_GOLD_ORE = item120(821, "nether_gold_ore", new BlockNetherGoldOre()
				.setSoundType(AeroSounds.NETHER_GOLD_ORE).setUnlocalizedName("netherGoldOre"));
		SHROOMLIGHT = item120(822, "shroomlight", new Block(Material.GOURD, MapColor.RED).setHardness(1.0F)
				.setLightLevel(1.0F).setSoundType(AeroSounds.SHROOMLIGHT).setUnlocalizedName("shroomlight")
				.setCreativeTab(CreativeTabs.BUILDING_BLOCKS));
		WARPED_WART_BLOCK = item120(823, "warped_wart_block", new Block(Material.GRASS, MapColor.CYAN)
				.setHardness(1.0F).setSoundType(AeroSounds.WART_BLOCK).setUnlocalizedName("warpedWartBlock")
				.setCreativeTab(CreativeTabs.BUILDING_BLOCKS));

		// ---- crimson (824-842) and warped (843-862) ----
		netherWood(CRIMSON, 824, "Crimson", MapColor.RED, MapColor.PURPLE);
		CRIMSON_NYLIUM = item120(838, "crimson_nylium", (BlockNylium) new BlockNylium(false)
				.setSoundType(AeroSounds.NYLIUM).setUnlocalizedName("crimsonNylium"));
		CRIMSON_FUNGUS = item120(839, "crimson_fungus", (BlockNetherPlant) new BlockNetherPlant(
				BlockNetherPlant.Kind.CRIMSON_FUNGUS).setSoundType(AeroSounds.FUNGUS).setUnlocalizedName("crimsonFungus"));
		CRIMSON_ROOTS = item120(840, "crimson_roots", (BlockNetherPlant) new BlockNetherPlant(
				BlockNetherPlant.Kind.CRIMSON_ROOTS).setSoundType(AeroSounds.ROOTS).setUnlocalizedName("crimsonRoots"));
		WEEPING_VINES = item120(841, "weeping_vines", (BlockNetherVines) new BlockNetherVines(false, true)
				.setSoundType(AeroSounds.WEEPING_VINES).setUnlocalizedName("weepingVines"));
		WEEPING_VINES_PLANT = (BlockNetherVines) new BlockNetherVines(false, false)
				.setSoundType(AeroSounds.WEEPING_VINES).setUnlocalizedName("weepingVines");
		register(842, "weeping_vines_plant", WEEPING_VINES_PLANT);
		netherWood(WARPED, 843, "Warped", MapColor.CYAN, MapColor.PURPLE);
		WARPED_NYLIUM = item120(857, "warped_nylium", (BlockNylium) new BlockNylium(true)
				.setSoundType(AeroSounds.NYLIUM).setUnlocalizedName("warpedNylium"));
		WARPED_FUNGUS = item120(858, "warped_fungus", (BlockNetherPlant) new BlockNetherPlant(
				BlockNetherPlant.Kind.WARPED_FUNGUS).setSoundType(AeroSounds.FUNGUS).setUnlocalizedName("warpedFungus"));
		WARPED_ROOTS = item120(859, "warped_roots", (BlockNetherPlant) new BlockNetherPlant(
				BlockNetherPlant.Kind.WARPED_ROOTS).setSoundType(AeroSounds.ROOTS).setUnlocalizedName("warpedRoots"));
		NETHER_SPROUTS = item120(860, "nether_sprouts", (BlockNetherPlant) new BlockNetherPlant(
				BlockNetherPlant.Kind.NETHER_SPROUTS).setSoundType(AeroSounds.NETHER_SPROUTS)
				.setUnlocalizedName("netherSprouts"));
		TWISTING_VINES = item120(861, "twisting_vines", (BlockNetherVines) new BlockNetherVines(true, true)
				.setSoundType(AeroSounds.WEEPING_VINES).setUnlocalizedName("twistingVines"));
		TWISTING_VINES_PLANT = (BlockNetherVines) new BlockNetherVines(true, false)
				.setSoundType(AeroSounds.WEEPING_VINES).setUnlocalizedName("twistingVines");
		register(862, "twisting_vines_plant", TWISTING_VINES_PLANT);
		WEEPING_VINES.setPair(WEEPING_VINES, WEEPING_VINES_PLANT);
		WEEPING_VINES_PLANT.setPair(WEEPING_VINES, WEEPING_VINES_PLANT);
		TWISTING_VINES.setPair(TWISTING_VINES, TWISTING_VINES_PLANT);
		TWISTING_VINES_PLANT.setPair(TWISTING_VINES, TWISTING_VINES_PLANT);

		// ---- lush caves (869-879) ----
		MOSS_BLOCK = item120(869, "moss_block", new BlockLush.Moss().setSoundType(AeroSounds.MOSS)
				.setUnlocalizedName("mossBlock"));
		MOSS_CARPET = item120(870, "moss_carpet", new BlockLush.MossCarpet().setSoundType(AeroSounds.MOSS_CARPET)
				.setUnlocalizedName("mossCarpet"));
		AZALEA = item120(871, "azalea", (BlockLush.Azalea) new BlockLush.Azalea(false)
				.setSoundType(AeroSounds.AZALEA).setUnlocalizedName("azalea"));
		FLOWERING_AZALEA = item120(872, "flowering_azalea", (BlockLush.Azalea) new BlockLush.Azalea(true)
				.setSoundType(AeroSounds.FLOWERING_AZALEA).setUnlocalizedName("floweringAzalea"));
		AZALEA_LEAVES = item120(873, "azalea_leaves", ((BlockAeroLeaves) new BlockAeroLeaves(MapColor.GREEN)
				.setUnlocalizedName("azaleaLeaves")).setSapling(AZALEA));
		FLOWERING_AZALEA_LEAVES = item120(874, "flowering_azalea_leaves", ((BlockAeroLeaves) new BlockAeroLeaves(
				MapColor.GREEN).setUnlocalizedName("floweringAzaleaLeaves")).setSapling(FLOWERING_AZALEA));
		CAVE_VINES = (BlockCaveVines) new BlockCaveVines(true).setSoundType(AeroSounds.CAVE_VINES)
				.setUnlocalizedName("caveVines");
		register(875, "cave_vines", CAVE_VINES);
		CAVE_VINES_PLANT = (BlockCaveVines) new BlockCaveVines(false).setSoundType(AeroSounds.CAVE_VINES)
				.setUnlocalizedName("caveVines");
		register(876, "cave_vines_plant", CAVE_VINES_PLANT);
		CAVE_VINES.setPair(CAVE_VINES, CAVE_VINES_PLANT);
		CAVE_VINES_PLANT.setPair(CAVE_VINES, CAVE_VINES_PLANT);
		SPORE_BLOSSOM = item120(877, "spore_blossom", new BlockLush.SporeBlossom()
				.setSoundType(AeroSounds.SPORE_BLOSSOM).setUnlocalizedName("sporeBlossom"));
		ROOTED_DIRT = item120(878, "rooted_dirt", new BlockLush.RootedDirt().setSoundType(AeroSounds.ROOTED_DIRT)
				.setUnlocalizedName("rootedDirt"));
		HANGING_ROOTS = item120(879, "hanging_roots", new BlockLush.HangingRoots()
				.setSoundType(AeroSounds.HANGING_ROOTS).setUnlocalizedName("hangingRoots"));

		// ---------------- Minecraft 1.20 batch 7 ----------------
		// standing and wall signs of the other woods (880-899)
		AeroWoodSigns.register(880);
		AeroBlocks120c.register();
		// ---------------- Minecraft 1.20 batch 9: the ocean blocks (911-957) ----------------
		AeroOceanBlocks.register();
		// ---------------- Minecraft 1.20 batch 9: mangroves, mud, frogspawn, froglights (960-994) ----------------
		registerMangrove();
		registerVanillaWoodBlocks();
		AeroMangroveBlocks.register();
		// ---------------- Minecraft 1.20 batch 11 (part 1): job blocks and more (1030-1069) ----------------
		AeroBlocks11.register();
		AeroBlocks11b.register();
		AeroBlocks11c.register();
		AeroBlocks11d.register();
		// ---------------- Minecraft 1.20 batch 12: desert village blocks (1084-1087) ----------------
		AeroBlocks12.register();
		// ---------------- Minecraft 1.20 batch 14: 1.14/1.16 walls, stairs, slabs and blocks (1089-1129) ----------------
		AeroBlocks14.register();
		// ---------------- Minecraft 1.20 batch 16: plain pumpkin, plain shulker box, light (1134-1136) ----------------
		AeroBlocks16.register();
	}

	/**
	 * Batch 10 (Minecraft 1.13+): oak to dark oak wood and stripped wood (bark
	 * on all sides, axe-strippable), and spruce to dark oak trapdoors, buttons and
	 * pressure plates. IDs 1000-1026.
	 */
	private static void registerVanillaWoodBlocks() {
		MapColor[] plankColors = { MapColor.WOOD, MapColor.OBSIDIAN, MapColor.SAND, MapColor.DIRT, MapColor.ADOBE,
				MapColor.BROWN };
		MapColor[] barkColors = { MapColor.WOOD, MapColor.BROWN, MapColor.QUARTZ, MapColor.DIRT, MapColor.STONE,
				MapColor.BROWN };
		String[] camel = { "Oak", "Spruce", "Birch", "Jungle", "Acacia", "DarkOak" };

		for (int i = 0; i < 6; ++i) {
			String w = VANILLA_WOODS[i];
			STRIPPED_WOODS[i] = log(1000 + i, "stripped_" + w + "_wood", "stripped" + camel[i] + "Wood", plankColors[i],
					plankColors[i]);
			WOODS[i] = log(1006 + i, w + "_wood", camel[i].substring(0, 1).toLowerCase() + camel[i].substring(1) + "Wood",
					barkColors[i], barkColors[i]).setStrippedVersion(STRIPPED_WOODS[i]);
			ITEM_BLOCKS_120B.add(STRIPPED_WOODS[i]);
			ITEM_BLOCKS_120B.add(WOODS[i]);
		}

		for (int i = 1; i < 6; ++i) {
			String w = VANILLA_WOODS[i];
			String u = camel[i].substring(0, 1).toLowerCase() + camel[i].substring(1);
			WOOD_TRAPDOORS[i - 1] = trapdoor(1011 + i, w + "_trapdoor", u + "Trapdoor");
			WOOD_BUTTONS[i - 1] = button(1016 + i, w + "_button", u + "Button");
			WOOD_PLATES[i - 1] = plate(1021 + i, w + "_pressure_plate", u + "PressurePlate");
			ITEM_BLOCKS_120B.add(WOOD_TRAPDOORS[i - 1]);
			ITEM_BLOCKS_120B.add(WOOD_BUTTONS[i - 1]);
			ITEM_BLOCKS_120B.add(WOOD_PLATES[i - 1]);
		}
	}

	/** Mangrove wood (960-975) and the mud bricks' stairs, slab and wall (981-984). */
	private static void registerMangrove() {
		WoodSet m = MANGROVE;
		m.strippedLog = log(961, "stripped_mangrove_log", "strippedMangroveLog", MapColor.RED, MapColor.RED);
		m.log = log(960, "mangrove_log", "mangroveLog", MapColor.RED, MapColor.BROWN).setStrippedVersion(m.strippedLog);
		m.strippedWood = log(963, "stripped_mangrove_wood", "strippedMangroveWood", MapColor.RED, MapColor.RED);
		m.wood = log(962, "mangrove_wood", "mangroveWood", MapColor.BROWN, MapColor.BROWN).setStrippedVersion(m.strippedWood);
		m.planks = planks(964, "mangrove_planks", "mangrovePlanks", MapColor.RED);
		m.stairs = stairs(965, "mangrove_stairs", "stairsMangrove", m.planks);
		BlockAeroSlab[] sl = slabs(966, "mangrove", "mangroveSlab", Material.WOOD, MapColor.RED);
		m.slab = sl[0];
		m.doubleSlab = sl[1];
		m.fence = fence(968, "mangrove_fence", "mangroveFence", MapColor.RED);
		m.fenceGate = gate(969, "mangrove_fence_gate", "mangroveFenceGate", BlockPlanks.EnumType.JUNGLE);
		m.door = door(970, "mangrove_door", "doorMangrove");
		m.trapdoor = trapdoor(971, "mangrove_trapdoor", "mangroveTrapdoor");
		m.button = button(972, "mangrove_button", "mangroveButton");
		m.pressurePlate = plate(973, "mangrove_pressure_plate", "mangrovePressurePlate");
		m.leaves = (BlockAeroLeaves) new BlockMangrove.Leaves().setUnlocalizedName("mangroveLeaves");
		register(974, "mangrove_leaves", m.leaves);
	}

	/** Mud brick stairs, slab and wall (981-984), once mud bricks exist. */
	static void registerMudBrickShapes(Block mudBricks) {
		AeroMangroveBlocks.MUD_BRICK_STAIRS = item120(981, "mud_brick_stairs",
				(BlockStairs) new BlockAeroWrappers.Stairs(mudBricks.getDefaultState()).setUnlocalizedName("mudBrickStairs"));
		BlockAeroSlab half = (BlockAeroSlab) new BlockAeroSlab.Half(Material.ROCK, MapColor.CLAY).setHardness(1.5F)
				.setResistance(5.0F).setSoundType(AeroSounds.MUD_BRICKS).setUnlocalizedName("mudBrickSlab");
		BlockAeroSlab dbl = (BlockAeroSlab) new BlockAeroSlab.Double(Material.ROCK, MapColor.CLAY).setHardness(1.5F)
				.setResistance(5.0F).setSoundType(AeroSounds.MUD_BRICKS).setUnlocalizedName("mudBrickSlab");
		dbl.setHalfSlab(half);
		item120(982, "mud_brick_slab", half);
		register(983, "double_mud_brick_slab", dbl);
		SLAB_DOUBLES.put(half, dbl);
		AeroMangroveBlocks.MUD_BRICK_SLAB = half;
		AeroMangroveBlocks.MUD_BRICK_WALL = item120(984, "mud_brick_wall",
				(BlockAeroWall) new BlockAeroWall(mudBricks).setUnlocalizedName("mudBrickWall"));
	}

	/**
	 * A Nether wood set at ids first .. first+13: stem, stripped stem, hyphae,
	 * stripped hyphae, planks, stairs, slab (+double), fence, fence gate, door,
	 * trapdoor, button, pressure plate. It doesn't burn (no fire info).
	 */
	private static void netherWood(WoodSet set, int first, String unlocName, MapColor color, MapColor stemColor) {
		String n = set.name;
		set.strippedLog = log(first + 1, "stripped_" + n + "_stem", "stripped" + unlocName + "Stem", color, color);
		set.log = log(first, n + "_stem", unlocName.toLowerCase() + "Stem", color, stemColor)
				.setStrippedVersion(set.strippedLog);
		set.strippedWood = log(first + 3, "stripped_" + n + "_hyphae", "stripped" + unlocName + "Hyphae", color,
				color);
		set.wood = log(first + 2, n + "_hyphae", unlocName.toLowerCase() + "Hyphae", stemColor, stemColor)
				.setStrippedVersion(set.strippedWood);
		set.planks = planks(first + 4, n + "_planks", unlocName.toLowerCase() + "Planks", color);
		set.stairs = stairs(first + 5, n + "_stairs", "stairs" + unlocName, set.planks);
		BlockAeroSlab[] sl = slabs(first + 6, n, unlocName.toLowerCase() + "Slab", Material.WOOD, color);
		set.slab = sl[0];
		set.doubleSlab = sl[1];
		set.fence = fence(first + 8, n + "_fence", unlocName.toLowerCase() + "Fence", color);
		set.fenceGate = gate(first + 9, n + "_fence_gate", unlocName.toLowerCase() + "FenceGate",
				BlockPlanks.EnumType.DARK_OAK);
		set.door = door(first + 10, n + "_door", "door" + unlocName);
		set.trapdoor = trapdoor(first + 11, n + "_trapdoor", unlocName.toLowerCase() + "Trapdoor");
		set.button = button(first + 12, n + "_button", unlocName.toLowerCase() + "Button");
		set.pressurePlate = plate(first + 13, n + "_pressure_plate", unlocName.toLowerCase() + "PressurePlate");
	}

	/** Crimson and warped wood blocks (they don't burn: no fuel, no fire spread). */
	public static boolean isNetherWood(Block b) {
		if (b == null || b == Blocks.AIR || CRIMSON == null) {
			return false;
		}

		for (WoodSet set : new WoodSet[] { CRIMSON, WARPED }) {
			for (Block x : new Block[] { set.log, set.strippedLog, set.wood, set.strippedWood, set.planks, set.stairs,
					set.slab, set.doubleSlab, set.fence, set.fenceGate, set.door, set.trapdoor, set.button,
					set.pressurePlate }) {
				if (x == b) {
					return true;
				}
			}
		}

		for (int i = 9; i < 11; ++i) { // (crimson and warped)
			if (b == HANGING_SIGNS[i] || b == WALL_HANGING_SIGNS[i] || b == ATTACHED_HANGING_SIGNS[i]) {
				return true;
			}
		}

		if (AeroWoodSigns.isNether(b)) {
			return true;
		}

		return false;
	}

	private static Block blackstone(float hardness, String unloc) {
		return new Block(Material.ROCK, MapColor.BLACK).setHardness(hardness).setResistance(6.0F)
				.setSoundType(SoundType.STONE).setUnlocalizedName(unloc).setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
	}

	private static Block stone(float hardness, SoundType sound, String unloc) {
		return new Block(Material.ROCK, MapColor.GRAY).setHardness(hardness).setResistance(6.0F).setSoundType(sound)
				.setUnlocalizedName(unloc).setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
	}

	private static BlockDeepslateOre deepslateOre(Block stoneOre, String unloc) {
		return (BlockDeepslateOre) new BlockDeepslateOre(stoneOre).setHardness(4.5F).setResistance(3.0F)
				.setSoundType(AeroSounds.DEEPSLATE).setUnlocalizedName(unloc);
	}

	/** A deepslate slab: "{prefix}_slab" at id (with an item) and "double_{prefix}_slab" at id + 1. */
	private static BlockAeroSlab stoneSlab(int id, String prefix, SoundType sound, String unloc) {
		BlockAeroSlab half = (BlockAeroSlab) new BlockAeroSlab.Half(Material.ROCK, MapColor.GRAY).setHardness(3.5F)
				.setResistance(6.0F).setSoundType(sound).setUnlocalizedName(unloc);
		BlockAeroSlab dbl = (BlockAeroSlab) new BlockAeroSlab.Double(Material.ROCK, MapColor.GRAY).setHardness(3.5F)
				.setResistance(6.0F).setSoundType(sound).setUnlocalizedName(unloc);
		dbl.setHalfSlab(half);
		item120(id, prefix + "_slab", half);
		register(id + 1, "double_" + prefix + "_slab", dbl);
		SLAB_DOUBLES.put(half, dbl);
		return half;
	}

	/** 1.20's #flowers that exist here besides vanilla 1.12's (bees pollinate and breed with these). */
	public static java.util.List<Block> beeFlowers() {
		if (BEE_FLOWERS.isEmpty() && CORNFLOWER != null) {
			BEE_FLOWERS.add(CORNFLOWER);
			BEE_FLOWERS.add(LILY_OF_THE_VALLEY);
			BEE_FLOWERS.add(TORCHFLOWER);
			BEE_FLOWERS.add(PITCHER_PLANT);
			BEE_FLOWERS.add(PINK_PETALS);
			BEE_FLOWERS.add(CHERRY.leaves);
		}

		return BEE_FLOWERS;
	}

	private static final java.util.List<Block> BEE_FLOWERS = new java.util.ArrayList<Block>();

	private static String stage(int i) {
		return i == 0 ? "unaffected" : new String[] { "", "exposed", "weathered", "oxidized" }[i];
	}

	/** 1.20's block sounds for the blocks added before this batch. */
	private static void applySounds() {
		for (WoodSet set : new WoodSet[] { CHERRY, BAMBOO }) {
			SoundType wood = set == CHERRY ? AeroSounds.CHERRY_WOOD : AeroSounds.BAMBOO_WOOD;

			for (Block bl : new Block[] { set.log, set.strippedLog, set.wood, set.strippedWood, set.planks, set.mosaic,
					set.stairs, set.mosaicStairs, set.slab, set.doubleSlab, set.mosaicSlab, set.doubleMosaicSlab,
					set.fence, set.fenceGate, set.door, set.trapdoor, set.button, set.pressurePlate }) {
				if (bl != null) {
					bl.setSoundType(wood);
				}
			}
		}

		CHERRY.leaves.setSoundType(AeroSounds.CHERRY_LEAVES);
		CHERRY.sapling.setSoundType(AeroSounds.CHERRY_SAPLING);
		PINK_PETALS.setSoundType(AeroSounds.PINK_PETALS);
		BAMBOO_STALK.setSoundType(AeroSounds.BAMBOO);
		BAMBOO_SAPLING.setSoundType(AeroSounds.BAMBOO_SAPLING);
		SUSPICIOUS_SAND.setSoundType(AeroSounds.SUSPICIOUS_SAND);
		SUSPICIOUS_GRAVEL.setSoundType(AeroSounds.SUSPICIOUS_GRAVEL);
		DECORATED_POT.setSoundType(AeroSounds.DECORATED_POT);
		CHISELED_BOOKSHELF.setSoundType(AeroSounds.CHISELED_BOOKSHELF);

		// batch 6: the Nether woods, and 1.20's sounds for the 1.12 Nether blocks
		for (WoodSet set : new WoodSet[] { CRIMSON, WARPED }) {
			for (Block b : new Block[] { set.planks, set.stairs, set.slab, set.doubleSlab, set.fence, set.fenceGate,
					set.door, set.trapdoor, set.button, set.pressurePlate }) {
				b.setSoundType(AeroSounds.NETHER_WOOD);
			}

			for (Block b : new Block[] { set.log, set.strippedLog, set.wood, set.strippedWood }) {
				b.setSoundType(AeroSounds.STEM);
			}
		}

		// (by name: the Blocks class can't be loaded while blocks are still being registered)
		String[][] vanillaSounds = { { "netherrack", "netherrack" }, { "nether_brick", "nether_bricks" },
				{ "nether_brick_fence", "nether_bricks" }, { "nether_brick_stairs", "nether_bricks" },
				{ "red_nether_brick", "nether_bricks" }, { "soul_sand", "soul_sand" }, { "bone_block", "bone_block" },
				{ "nether_wart_block", "wart_block" }, { "quartz_ore", "nether_ore" } };
		SoundType[] vanillaTypes = { AeroSounds.NETHERRACK, AeroSounds.NETHER_BRICKS, AeroSounds.NETHER_BRICKS,
				AeroSounds.NETHER_BRICKS, AeroSounds.NETHER_BRICKS, AeroSounds.SOUL_SAND, AeroSounds.BONE_BLOCK,
				AeroSounds.WART_BLOCK, AeroSounds.NETHER_ORE };

		for (int i = 0; i < vanillaSounds.length; ++i) {
			Block.REGISTRY.getObject(new net.minecraft.util.ResourceLocation(vanillaSounds[i][0]))
					.setSoundType(vanillaTypes[i]);
		}

		AZALEA_LEAVES.setSoundType(AeroSounds.AZALEA_LEAVES);
		FLOWERING_AZALEA_LEAVES.setSoundType(AeroSounds.AZALEA_LEAVES);
		AeroBlocks14.setSounds();

		for (int i = 0; i < HANGING_SIGN_WOODS.length; ++i) {
			SoundType sign = AeroSounds.hangingSign(HANGING_SIGN_WOODS[i]);
			HANGING_SIGNS[i].setSoundType(sign);
			WALL_HANGING_SIGNS[i].setSoundType(sign);
			ATTACHED_HANGING_SIGNS[i].setSoundType(sign);
		}
	}

	/**
	 * Aero Client (1.20): the pickaxe level a block needs (1 = stone, 2 = iron),
	 * or -1 to use vanilla's rules. Copper needs stone; each deepslate ore needs
	 * what its stone ore needs.
	 */
	public static int requiredHarvestLevel(Block block) {
		if (block == COPPER_ORE || block == RAW_COPPER_BLOCK || block instanceof AeroCopper.Weathering
				|| block instanceof AeroCopper.Waxed || block == LIGHTNING_ROD) {
			return 1;
		}

		if (block == AeroBlocks11.RAW_IRON_BLOCK) {
			return 1;
		}

		if (block == AeroBlocks11.RAW_GOLD_BLOCK) {
			return 2;
		}

		if (block == CRYING_OBSIDIAN || block == AeroBlocks120c.RESPAWN_ANCHOR) {
			return 3;
		}

		if (block instanceof BlockDeepslateOre.Redstone) {
			return 2;
		}

		if (block instanceof BlockDeepslateOre) {
			Block ore = ((BlockDeepslateOre) block).stoneOre;

			if (ore == Blocks.COAL_ORE) {
				return 0;
			} else if (ore == Blocks.IRON_ORE || ore == Blocks.LAPIS_ORE || ore == COPPER_ORE) {
				return 1;
			}

			return 2;
		}

		return -1;
	}

	/** Aero Client (1.20): blocks a pickaxe mines fast that aren't rock or metal (amethyst buds). */
	public static boolean isPickaxeBlock(Block block) {
		return block instanceof BlockAmethystCluster || block instanceof BlockInfestedDeepslate
				|| block instanceof BlockAeroOcean.CoralBlock || block instanceof BlockAeroOcean.CoralPlant
						&& ((BlockAeroOcean.CoralPlant) block).dead
				|| block instanceof BlockAeroBlueIce || AeroMangroveBlocks.isPickaxeBlock(block);
	}

	/** One wood type's blocks (Minecraft 1.20 Cherry and Bamboo). */
	public static final class WoodSet {
		public final String name;
		public BlockAeroLog log, strippedLog, wood, strippedWood;
		public Block planks, mosaic;
		public BlockStairs stairs, mosaicStairs;
		public BlockAeroSlab slab, doubleSlab, mosaicSlab, doubleMosaicSlab;
		public BlockFence fence;
		public BlockFenceGate fenceGate;
		public BlockAeroWrappers.Door door;
		public BlockTrapDoor trapdoor;
		public BlockButton button;
		public BlockPressurePlate pressurePlate;
		public BlockAeroSapling sapling;
		public BlockAeroLeaves leaves;

		WoodSet(String name) {
			this.name = name;
		}

		/** Every block of the set that has an item (not doors or double slabs). */
		public java.util.List<Block> itemBlocks() {
			java.util.List<Block> list = new java.util.ArrayList<Block>();
			for (Block bl : new Block[] { log, strippedLog, wood, strippedWood, planks, mosaic, stairs, mosaicStairs,
					fence, fenceGate, trapdoor, button, pressurePlate, sapling, leaves }) {
				if (bl != null) {
					list.add(bl);
				}
			}
			return list;
		}
	}

	// -------- small registration helpers (same settings as vanilla oak) --------

	private static BlockAeroLog log(int id, String name, String unloc, MapColor top, MapColor side) {
		BlockAeroLog l = (BlockAeroLog) new BlockAeroLog(top, side).setUnlocalizedName(unloc);
		register(id, name, l);
		return l;
	}

	private static Block planks(int id, String name, String unloc, MapColor color) {
		Block p = new Block(Material.WOOD, color).setHardness(2.0F).setResistance(5.0F).setSoundType(SoundType.WOOD)
				.setUnlocalizedName(unloc).setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
		register(id, name, p);
		return p;
	}

	private static BlockStairs stairs(int id, String name, String unloc, Block model) {
		BlockStairs st = (BlockStairs) new BlockAeroWrappers.Stairs(model.getDefaultState()).setUnlocalizedName(unloc);
		register(id, name, st);
		return st;
	}

	/** Registers "{prefix}_slab" at id and "double_{prefix}_slab" at id + 1. */
	private static BlockAeroSlab[] slabs(int id, String prefix, String unloc, Material m, MapColor color) {
		BlockAeroSlab half = (BlockAeroSlab) new BlockAeroSlab.Half(m, color).setHardness(2.0F).setResistance(5.0F)
				.setSoundType(SoundType.WOOD).setUnlocalizedName(unloc);
		BlockAeroSlab dbl = (BlockAeroSlab) new BlockAeroSlab.Double(m, color).setHardness(2.0F).setResistance(5.0F)
				.setSoundType(SoundType.WOOD).setUnlocalizedName(unloc);
		dbl.setHalfSlab(half);
		register(id, prefix + "_slab", half);
		register(id + 1, "double_" + prefix + "_slab", dbl);
		return new BlockAeroSlab[] { half, dbl };
	}

	private static BlockFence fence(int id, String name, String unloc, MapColor color) {
		BlockFence f = (BlockFence) new BlockFence(Material.WOOD, color).setHardness(2.0F).setResistance(5.0F)
				.setSoundType(SoundType.WOOD).setUnlocalizedName(unloc);
		register(id, name, f);
		return f;
	}

	private static BlockFenceGate gate(int id, String name, String unloc, BlockPlanks.EnumType type) {
		BlockFenceGate g = (BlockFenceGate) new BlockFenceGate(type).setHardness(2.0F).setResistance(5.0F)
				.setSoundType(SoundType.WOOD).setUnlocalizedName(unloc);
		register(id, name, g);
		return g;
	}

	private static BlockAeroWrappers.Door door(int id, String name, String unloc) {
		BlockAeroWrappers.Door d = (BlockAeroWrappers.Door) new BlockAeroWrappers.Door(Material.WOOD)
				.setHardness(3.0F).setSoundType(SoundType.WOOD).setUnlocalizedName(unloc).disableStats();
		register(id, name, d);
		return d;
	}

	private static BlockTrapDoor trapdoor(int id, String name, String unloc) {
		BlockTrapDoor t = (BlockTrapDoor) new BlockAeroWrappers.TrapDoor(Material.WOOD).setHardness(3.0F)
				.setSoundType(SoundType.WOOD).setUnlocalizedName(unloc).disableStats();
		register(id, name, t);
		return t;
	}

	private static BlockButton button(int id, String name, String unloc) {
		BlockButton bt = (BlockButton) new BlockAeroWrappers.Button().setHardness(0.5F).setSoundType(SoundType.WOOD)
				.setUnlocalizedName(unloc);
		register(id, name, bt);
		return bt;
	}

	private static BlockPressurePlate plate(int id, String name, String unloc) {
		BlockPressurePlate pp = (BlockPressurePlate) new BlockAeroWrappers.PressurePlate().setHardness(0.5F)
				.setSoundType(SoundType.WOOD).setUnlocalizedName(unloc);
		register(id, name, pp);
		return pp;
	}

	private static BlockAeroSapling sapling(int id, String name, String unloc, BlockAeroSapling.Tree tree) {
		BlockAeroSapling sp = (BlockAeroSapling) new BlockAeroSapling(tree).setHardness(0.0F)
				.setSoundType(SoundType.PLANT).setUnlocalizedName(unloc);
		register(id, name, sp);
		return sp;
	}

	private static BlockAeroLeaves leaves(int id, String name, String unloc, MapColor color, Block sapling) {
		BlockAeroLeaves lv = ((BlockAeroLeaves) new BlockAeroLeaves(color).setUnlocalizedName(unloc))
				.setSapling(sapling);
		register(id, name, lv);
		return lv;
	}

	private static BlockColoredSlab woolSlab(BlockColoredSlab slab) {
		slab.setHardness(0.8F).setSoundType(SoundType.CLOTH).setUnlocalizedName("woolSlab");
		return slab;
	}

	private static BlockColoredSlab concreteSlab(BlockColoredSlab slab) {
		slab.setHardness(1.8F).setSoundType(SoundType.STONE).setUnlocalizedName("concreteSlab");
		return slab;
	}

	/** Called from {@link BlockFire#init()}: what burns, and how fast. */
	public static void registerFireInfo() {
		BlockFire fire = Blocks.FIRE;
		AeroBlocks120c.registerFireInfo(fire);
		AeroOceanBlocks.registerFireInfo(fire);
		AeroMangroveBlocks.registerFireInfo(fire);
		fire.setFireInfo(POPLAR_PLANKS, 5, 20);
		fire.setFireInfo(POPLAR_SLAB, 5, 20);
		fire.setFireInfo(DOUBLE_POPLAR_SLAB, 5, 20);
		fire.setFireInfo(POPLAR_STAIRS, 5, 20);
		fire.setFireInfo(POPLAR_FENCE, 5, 20);
		fire.setFireInfo(POPLAR_FENCE_GATE, 5, 20);
		fire.setFireInfo(POPLAR_LOG, 5, 5);
		for (int i = 0; i < 6; ++i) {
			fire.setFireInfo(WOODS[i], 5, 5);
			fire.setFireInfo(STRIPPED_WOODS[i], 5, 5);
		}
		fire.setFireInfo(STRIPPED_POPLAR_LOG, 5, 5);
		fire.setFireInfo(RED_POPLAR_LEAVES, 30, 60);
		fire.setFireInfo(ORANGE_POPLAR_LEAVES, 30, 60);
		fire.setFireInfo(YELLOW_POPLAR_LEAVES, 30, 60);
		fire.setFireInfo(RED_SHRUB, 60, 100);
		fire.setFireInfo(SCAFFOLDING, 60, 60);
		fire.setFireInfo(STRAW_BED, 60, 20);
		fire.setFireInfo(CUSHION, 30, 60);
		fire.setFireInfo(WOOL_SLAB, 30, 60);
		fire.setFireInfo(WOOL_SLAB2, 30, 60);
		fire.setFireInfo(DOUBLE_WOOL_SLAB, 30, 60);
		fire.setFireInfo(DOUBLE_WOOL_SLAB2, 30, 60);

		for (BlockStairs stairs : WOOL_STAIRS) {
			fire.setFireInfo(stairs, 30, 60);
		}

		fire.setFireInfo(POPLAR_WOOD, 5, 5);
		fire.setFireInfo(STRIPPED_POPLAR_WOOD, 5, 5);
		fire.setFireInfo(PINK_PETALS, 60, 100);
		fire.setFireInfo(TORCHFLOWER, 60, 100);
		fire.setFireInfo(PITCHER_PLANT, 60, 100);
		fire.setFireInfo(BAMBOO_STALK, 60, 60);
		fire.setFireInfo(CHISELED_BOOKSHELF, 30, 20);
		fire.setFireInfo(BAMBOO_SAPLING, 60, 60);

		for (WoodSet set : new WoodSet[] { CHERRY, BAMBOO, MANGROVE }) {
			for (Block bl : new Block[] { set.planks, set.mosaic, set.stairs, set.mosaicStairs, set.slab,
					set.doubleSlab, set.mosaicSlab, set.doubleMosaicSlab, set.fence, set.fenceGate }) {
				if (bl != null) {
					fire.setFireInfo(bl, 5, 20);
				}
			}
			for (Block bl : new Block[] { set.log, set.strippedLog, set.wood, set.strippedWood }) {
				if (bl != null) {
					fire.setFireInfo(bl, 5, 5);
				}
			}
			if (set.leaves != null) {
				fire.setFireInfo(set.leaves, 30, 60);
			}
		}
	}

	/** Leaves follow the Fancy/Fast graphics setting, like vanilla leaves. */
	public static void setLeavesGraphics(boolean fancy) {
		if (RED_POPLAR_LEAVES != null) {
			RED_POPLAR_LEAVES.setGraphicsLevel(fancy);
			ORANGE_POPLAR_LEAVES.setGraphicsLevel(fancy);
			YELLOW_POPLAR_LEAVES.setGraphicsLevel(fancy);
			CHERRY.leaves.setGraphicsLevel(fancy);
			if (MANGROVE.leaves != null) {
				MANGROVE.leaves.setGraphicsLevel(fancy);
			}
			if (AZALEA_LEAVES != null) {
				AZALEA_LEAVES.setGraphicsLevel(fancy);
				FLOWERING_AZALEA_LEAVES.setGraphicsLevel(fancy);
			}
		}
	}

	/** true for every block added by Aero Client (ID 512 and up). */
	public static boolean isCustom(Block block) {
		return Block.getIdFromBlock(block) >= FIRST_ID;
	}
}
