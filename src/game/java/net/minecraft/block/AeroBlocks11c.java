package net.minecraft.block;

import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20 batch 11, part 3), block ids 1072-1080: the Deep
 * Dark's sculk, sculk veins (4 blocks for the floor/ceiling faces, like glow
 * lichen), the sculk sensor, shrieker and catalyst, and the target block
 * (ancient cities have them).
 */
public final class AeroBlocks11c {
	public static BlockSculk SCULK;
	public static BlockSculkSensor SCULK_SENSOR;
	public static BlockSculkShrieker SCULK_SHRIEKER;
	public static BlockSculk.Catalyst SCULK_CATALYST;
	public static BlockSculk.Target TARGET;

	private AeroBlocks11c() {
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

	static void register() {
		SCULK = item(1072, "sculk", (BlockSculk) new BlockSculk().setUnlocalizedName("sculk"));
		String[] veins = { "sculk_vein", "floor_sculk_vein", "ceiling_sculk_vein", "floor_ceiling_sculk_vein" };

		for (int i = 0; i < 4; ++i) {
			BlockSculk.Vein.VEINS[i] = (BlockSculk.Vein) new BlockSculk.Vein(i).setUnlocalizedName("sculkVein");
			reg(1073 + i, veins[i], BlockSculk.Vein.VEINS[i]);
		}

		SCULK_SENSOR = item(1077, "sculk_sensor", (BlockSculkSensor) new BlockSculkSensor().setUnlocalizedName("sculkSensor"));
		SCULK_SHRIEKER = item(1078, "sculk_shrieker",
				(BlockSculkShrieker) new BlockSculkShrieker().setUnlocalizedName("sculkShrieker"));
		SCULK_CATALYST = item(1079, "sculk_catalyst",
				(BlockSculk.Catalyst) new BlockSculk.Catalyst().setUnlocalizedName("sculkCatalyst"));
		TARGET = item(1080, "target", (BlockSculk.Target) new BlockSculk.Target().setUnlocalizedName("target"));
	}
}
