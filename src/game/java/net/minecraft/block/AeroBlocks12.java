package net.minecraft.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20 batch 12), block ids 1084-1088: smooth sandstone
 * (its own block, smelted from sandstone), its stairs and slab, and the
 * sandstone wall (desert villages are built with them).
 */
public final class AeroBlocks12 {
	public static BlockStairs SMOOTH_SANDSTONE_STAIRS;
	public static BlockAeroSlab SMOOTH_SANDSTONE_SLAB;
	public static BlockAeroWall SANDSTONE_WALL;
	public static Block SMOOTH_SANDSTONE;

	private AeroBlocks12() {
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
		SMOOTH_SANDSTONE_STAIRS = item(1084, "smooth_sandstone_stairs", (BlockStairs) new BlockAeroWrappers.Stairs(
				Blocks.SANDSTONE.getDefaultState()).setHardness(2.0F).setResistance(6.0F)
				.setUnlocalizedName("smoothSandstoneStairs"));
		BlockAeroSlab half = (BlockAeroSlab) new BlockAeroSlab.Half(Material.ROCK, MapColor.SAND).setHardness(2.0F)
				.setResistance(6.0F).setSoundType(SoundType.STONE).setUnlocalizedName("smoothSandstoneSlab");
		BlockAeroSlab dbl = (BlockAeroSlab) new BlockAeroSlab.Double(Material.ROCK, MapColor.SAND).setHardness(2.0F)
				.setResistance(6.0F).setSoundType(SoundType.STONE).setUnlocalizedName("smoothSandstoneSlab");
		dbl.setHalfSlab(half);
		item(1085, "smooth_sandstone_slab", half);
		reg(1086, "double_smooth_sandstone_slab", dbl);
		AeroBlocks.SLAB_DOUBLES.put(half, dbl);
		SMOOTH_SANDSTONE_SLAB = half;
		SANDSTONE_WALL = item(1087, "sandstone_wall", (BlockAeroWall) new BlockAeroWall(Blocks.SANDSTONE)
				.setUnlocalizedName("sandstoneWall"));
		SMOOTH_SANDSTONE = item(1088, "smooth_sandstone", new Block(Material.ROCK, MapColor.SAND).setHardness(2.0F)
				.setResistance(6.0F).setSoundType(SoundType.STONE).setUnlocalizedName("smoothSandstone")
				.setCreativeTab(net.minecraft.creativetab.CreativeTabs.BUILDING_BLOCKS));
	}
}
