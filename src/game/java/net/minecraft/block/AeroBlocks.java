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
	public static BlockPoplarLog POPLAR_LOG;
	public static BlockPoplarLog STRIPPED_POPLAR_LOG;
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
	public static BlockPoplarSapling POPLAR_SAPLING;
	public static BlockPoplarLeaves RED_POPLAR_LEAVES;
	public static BlockPoplarLeaves ORANGE_POPLAR_LEAVES;
	public static BlockPoplarLeaves YELLOW_POPLAR_LEAVES;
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
		POPLAR_LOG = (BlockPoplarLog) new BlockPoplarLog(false).setUnlocalizedName("poplarLog");
		register(514, "poplar_log", POPLAR_LOG);
		STRIPPED_POPLAR_LOG = (BlockPoplarLog) new BlockPoplarLog(true).setUnlocalizedName("strippedPoplarLog");
		register(515, "stripped_poplar_log", STRIPPED_POPLAR_LOG);

		POPLAR_PLANKS = new Block(Material.WOOD, MapColor.SAND).setHardness(2.0F).setResistance(5.0F)
				.setSoundType(SoundType.WOOD).setUnlocalizedName("poplarPlanks")
				.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
		register(516, "poplar_planks", POPLAR_PLANKS);

		POPLAR_STAIRS = (BlockStairs) new BlockAeroWrappers.Stairs(POPLAR_PLANKS.getDefaultState())
				.setUnlocalizedName("stairsPoplar");
		register(517, "poplar_stairs", POPLAR_STAIRS);

		POPLAR_SLAB = (BlockSlab) new BlockPoplarSlab.Half().setHardness(2.0F).setResistance(5.0F)
				.setSoundType(SoundType.WOOD).setUnlocalizedName("poplarSlab");
		register(518, "poplar_slab", POPLAR_SLAB);
		DOUBLE_POPLAR_SLAB = (BlockSlab) new BlockPoplarSlab.Double().setHardness(2.0F).setResistance(5.0F)
				.setSoundType(SoundType.WOOD).setUnlocalizedName("poplarSlab");
		register(519, "double_poplar_slab", DOUBLE_POPLAR_SLAB);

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

		POPLAR_SAPLING = (BlockPoplarSapling) new BlockPoplarSapling().setHardness(0.0F)
				.setSoundType(SoundType.PLANT).setUnlocalizedName("poplarSapling");
		register(526, "poplar_sapling", POPLAR_SAPLING);

		RED_POPLAR_LEAVES = (BlockPoplarLeaves) new BlockPoplarLeaves(MapColor.RED)
				.setUnlocalizedName("redPoplarLeaves");
		register(527, "red_poplar_leaves", RED_POPLAR_LEAVES);
		ORANGE_POPLAR_LEAVES = (BlockPoplarLeaves) new BlockPoplarLeaves(MapColor.ADOBE)
				.setUnlocalizedName("orangePoplarLeaves");
		register(528, "orange_poplar_leaves", ORANGE_POPLAR_LEAVES);
		YELLOW_POPLAR_LEAVES = (BlockPoplarLeaves) new BlockPoplarLeaves(MapColor.YELLOW)
				.setUnlocalizedName("yellowPoplarLeaves");
		register(529, "yellow_poplar_leaves", YELLOW_POPLAR_LEAVES);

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
	}

	/** Leaves follow the Fancy/Fast graphics setting, like vanilla leaves. */
	public static void setLeavesGraphics(boolean fancy) {
		if (RED_POPLAR_LEAVES != null) {
			RED_POPLAR_LEAVES.setGraphicsLevel(fancy);
			ORANGE_POPLAR_LEAVES.setGraphicsLevel(fancy);
			YELLOW_POPLAR_LEAVES.setGraphicsLevel(fancy);
		}
	}

	/** true for every block added by Aero Client (ID 512 and up). */
	public static boolean isCustom(Block block) {
		return Block.getIdFromBlock(block) >= FIRST_ID;
	}
}
