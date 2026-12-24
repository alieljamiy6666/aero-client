package net.minecraft.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20 batch 11, part 4), block ids 1081-1083: mossy
 * cobblestone stairs and slab (pillager outposts are built with them).
 */
public final class AeroBlocks11d {
	public static BlockStairs MOSSY_COBBLESTONE_STAIRS;
	public static BlockAeroSlab MOSSY_COBBLESTONE_SLAB;

	private AeroBlocks11d() {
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
		MOSSY_COBBLESTONE_STAIRS = item(1081, "mossy_cobblestone_stairs", (BlockStairs) new BlockAeroWrappers.Stairs(
				Blocks.MOSSY_COBBLESTONE.getDefaultState()).setUnlocalizedName("mossyCobblestoneStairs"));
		BlockAeroSlab half = (BlockAeroSlab) new BlockAeroSlab.Half(Material.ROCK, MapColor.STONE).setHardness(2.0F)
				.setResistance(6.0F).setSoundType(SoundType.STONE).setUnlocalizedName("mossyCobblestoneSlab");
		BlockAeroSlab dbl = (BlockAeroSlab) new BlockAeroSlab.Double(Material.ROCK, MapColor.STONE).setHardness(2.0F)
				.setResistance(6.0F).setSoundType(SoundType.STONE).setUnlocalizedName("mossyCobblestoneSlab");
		dbl.setHalfSlab(half);
		item(1082, "mossy_cobblestone_slab", half);
		reg(1083, "double_mossy_cobblestone_slab", dbl);
		AeroBlocks.SLAB_DOUBLES.put(half, dbl);
		MOSSY_COBBLESTONE_SLAB = half;
	}
}
