package net.minecraft.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20 batch 9): the ocean blocks, ids 911-966: coral
 * blocks (911-920), coral (921-930), coral fans (931-940), coral wall fans
 * (941-950), sea pickles, seagrass, tall seagrass, kelp and its plant, the
 * dried kelp block and blue ice (951-957).
 */
public final class AeroOceanBlocks {
	public static final BlockAeroOcean.CoralBlock[] CORAL_BLOCKS = new BlockAeroOcean.CoralBlock[5];
	public static final BlockAeroOcean.CoralBlock[] DEAD_CORAL_BLOCKS = new BlockAeroOcean.CoralBlock[5];
	public static final BlockAeroOcean.CoralPlant[] CORALS = new BlockAeroOcean.CoralPlant[5];
	public static final BlockAeroOcean.CoralPlant[] DEAD_CORALS = new BlockAeroOcean.CoralPlant[5];
	public static final BlockAeroOcean.CoralPlant[] CORAL_FANS = new BlockAeroOcean.CoralPlant[5];
	public static final BlockAeroOcean.CoralPlant[] DEAD_CORAL_FANS = new BlockAeroOcean.CoralPlant[5];
	public static final BlockAeroOcean.CoralWallFan[] CORAL_WALL_FANS = new BlockAeroOcean.CoralWallFan[5];
	public static final BlockAeroOcean.CoralWallFan[] DEAD_CORAL_WALL_FANS = new BlockAeroOcean.CoralWallFan[5];
	public static BlockAeroOcean.SeaPickle SEA_PICKLE;
	public static BlockAeroOcean.Seagrass SEAGRASS;
	public static BlockAeroOcean.TallSeagrass TALL_SEAGRASS;
	public static BlockAeroOcean.Kelp KELP, KELP_PLANT;
	public static Block DRIED_KELP_BLOCK, BLUE_ICE, BUBBLE_COLUMN;
	/** Batch 10 (part 2): turtle eggs (996) and the conduit (997). */
	public static BlockTurtleEgg TURTLE_EGG;
	public static BlockConduit CONDUIT;

	private AeroOceanBlocks() {
	}

	private static void register(int id, String name, Block block) {
		Block.REGISTRY.register(id, new ResourceLocation(name), block);
	}

	private static String camel(String s) {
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
		for (int i = 0; i < 5; ++i) {
			String c = BlockAeroOcean.CORALS[i];
			MapColor color = BlockAeroOcean.COLORS[i];
			DEAD_CORAL_BLOCKS[i] = new BlockAeroOcean.CoralBlock(color, true);
			DEAD_CORAL_BLOCKS[i].setUnlocalizedName(camel("dead_" + c + "_coral_block"));
			CORAL_BLOCKS[i] = new BlockAeroOcean.CoralBlock(color, false);
			CORAL_BLOCKS[i].setUnlocalizedName(camel(c + "_coral_block"));
			CORAL_BLOCKS[i].deadBlock = DEAD_CORAL_BLOCKS[i];
			register(911 + i, c + "_coral_block", CORAL_BLOCKS[i]);
			register(916 + i, "dead_" + c + "_coral_block", DEAD_CORAL_BLOCKS[i]);

			DEAD_CORALS[i] = new BlockAeroOcean.CoralPlant(color, true, false);
			DEAD_CORALS[i].setUnlocalizedName(camel("dead_" + c + "_coral"));
			CORALS[i] = new BlockAeroOcean.CoralPlant(color, false, false);
			CORALS[i].setUnlocalizedName(camel(c + "_coral"));
			CORALS[i].deadBlock = DEAD_CORALS[i];
			register(921 + i, c + "_coral", CORALS[i]);
			register(926 + i, "dead_" + c + "_coral", DEAD_CORALS[i]);

			DEAD_CORAL_FANS[i] = new BlockAeroOcean.CoralPlant(color, true, true);
			DEAD_CORAL_FANS[i].setUnlocalizedName(camel("dead_" + c + "_coral_fan"));
			CORAL_FANS[i] = new BlockAeroOcean.CoralPlant(color, false, true);
			CORAL_FANS[i].setUnlocalizedName(camel(c + "_coral_fan"));
			CORAL_FANS[i].deadBlock = DEAD_CORAL_FANS[i];
			register(931 + i, c + "_coral_fan", CORAL_FANS[i]);
			register(936 + i, "dead_" + c + "_coral_fan", DEAD_CORAL_FANS[i]);

			DEAD_CORAL_WALL_FANS[i] = new BlockAeroOcean.CoralWallFan(color, true);
			DEAD_CORAL_WALL_FANS[i].setUnlocalizedName(camel("dead_" + c + "_coral_fan"));
			DEAD_CORAL_WALL_FANS[i].itemBlock = DEAD_CORAL_FANS[i];
			CORAL_WALL_FANS[i] = new BlockAeroOcean.CoralWallFan(color, false);
			CORAL_WALL_FANS[i].setUnlocalizedName(camel(c + "_coral_fan"));
			CORAL_WALL_FANS[i].deadBlock = DEAD_CORAL_WALL_FANS[i];
			CORAL_WALL_FANS[i].itemBlock = CORAL_FANS[i];
			register(941 + i, c + "_coral_wall_fan", CORAL_WALL_FANS[i]);
			register(946 + i, "dead_" + c + "_coral_wall_fan", DEAD_CORAL_WALL_FANS[i]);
		}

		SEA_PICKLE = (BlockAeroOcean.SeaPickle) new BlockAeroOcean.SeaPickle().setUnlocalizedName("seaPickle");
		register(951, "sea_pickle", SEA_PICKLE);
		SEAGRASS = (BlockAeroOcean.Seagrass) new BlockAeroOcean.Seagrass().setUnlocalizedName("seagrass");
		register(952, "seagrass", SEAGRASS);
		TALL_SEAGRASS = (BlockAeroOcean.TallSeagrass) new BlockAeroOcean.TallSeagrass().setUnlocalizedName("tallSeagrass");
		register(953, "tall_seagrass", TALL_SEAGRASS);
		KELP = (BlockAeroOcean.Kelp) new BlockAeroOcean.Kelp(true).setUnlocalizedName("kelp");
		KELP_PLANT = (BlockAeroOcean.Kelp) new BlockAeroOcean.Kelp(false).setUnlocalizedName("kelp");
		KELP.setPair(KELP, KELP_PLANT);
		KELP_PLANT.setPair(KELP, KELP_PLANT);
		register(954, "kelp", KELP);
		register(955, "kelp_plant", KELP_PLANT);
		// (1.20: hardness 0.5, blast resistance 2.5)
		DRIED_KELP_BLOCK = new Block(Material.GRASS, MapColor.GREEN).setHardness(0.5F).setResistance(4.1666665F)
				.setSoundType(SoundType.PLANT).setCreativeTab(CreativeTabs.BUILDING_BLOCKS)
				.setUnlocalizedName("driedKelpBlock");
		register(956, "dried_kelp_block", DRIED_KELP_BLOCK);
		BUBBLE_COLUMN = new BlockBubbleColumn().setUnlocalizedName("bubbleColumn");
		register(995, "bubble_column", BUBBLE_COLUMN);
		BLUE_ICE = new BlockAeroBlueIce().setHardness(2.8F).setResistance(4.6666665F).setUnlocalizedName("blueIce");
		register(957, "blue_ice", BLUE_ICE);
		TURTLE_EGG = (BlockTurtleEgg) new BlockTurtleEgg().setUnlocalizedName("turtleEgg");
		register(996, "turtle_egg", TURTLE_EGG);
		CONDUIT = (BlockConduit) new BlockConduit().setUnlocalizedName("conduit");
		register(997, "conduit", CONDUIT);
	}

	/** What burns: the dried kelp block (1.20: 30/60). */
	static void registerFireInfo(BlockFire fire) {
		fire.setFireInfo(DRIED_KELP_BLOCK, 30, 60);
	}
}
