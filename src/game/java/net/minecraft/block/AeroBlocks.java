package net.minecraft.block;

import net.minecraft.block.material.MapColor;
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
			"poplar", "cherry", "bamboo" };
	public static final BlockHangingSign[] HANGING_SIGNS = new BlockHangingSign[9];
	public static final BlockWallHangingSign[] WALL_HANGING_SIGNS = new BlockWallHangingSign[9];
	/** The bamboo plant (1.14+, as in 1.20). */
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
			register(624 + 2 * i, wood + "_hanging_sign", HANGING_SIGNS[i]);
			register(625 + 2 * i, wood + "_wall_hanging_sign", WALL_HANGING_SIGNS[i]);
		}

		// ---------------- the bamboo plant ----------------
		BAMBOO_STALK = (BlockBamboo) new BlockBamboo().setHardness(1.0F).setSoundType(SoundType.WOOD)
				.setUnlocalizedName("bamboo");
		register(642, "bamboo", BAMBOO_STALK);
		BAMBOO_SAPLING = (BlockBambooSapling) new BlockBambooSapling().setHardness(1.0F)
				.setSoundType(SoundType.WOOD).setUnlocalizedName("bambooSapling");
		register(643, "bamboo_sapling", BAMBOO_SAPLING);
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
		fire.setFireInfo(POPLAR_PLANKS, 5, 20);
		fire.setFireInfo(POPLAR_SLAB, 5, 20);
		fire.setFireInfo(DOUBLE_POPLAR_SLAB, 5, 20);
		fire.setFireInfo(POPLAR_STAIRS, 5, 20);
		fire.setFireInfo(POPLAR_FENCE, 5, 20);
		fire.setFireInfo(POPLAR_FENCE_GATE, 5, 20);
		fire.setFireInfo(POPLAR_LOG, 5, 5);
		fire.setFireInfo(STRIPPED_POPLAR_LOG, 5, 5);
		fire.setFireInfo(RED_POPLAR_LEAVES, 30, 60);
		fire.setFireInfo(ORANGE_POPLAR_LEAVES, 30, 60);
		fire.setFireInfo(YELLOW_POPLAR_LEAVES, 30, 60);
		fire.setFireInfo(RED_SHRUB, 60, 100);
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

		for (WoodSet set : new WoodSet[] { CHERRY, BAMBOO }) {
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
		}
	}

	/** true for every block added by Aero Client (ID 512 and up). */
	public static boolean isCustom(Block block) {
		return Block.getIdFromBlock(block) >= FIRST_ID;
	}
}
