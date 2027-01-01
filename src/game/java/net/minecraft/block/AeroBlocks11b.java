package net.minecraft.block;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.AeroSounds;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20 batch 11, part 2), block ids 1067-1079:
 * dripstone, powder snow, and the lava and powder snow cauldrons.
 */
public final class AeroBlocks11b {
	public static Block DRIPSTONE_BLOCK;
	public static BlockPointedDripstone POINTED_DRIPSTONE;
	public static BlockPowderSnow POWDER_SNOW;
	public static BlockAeroCauldron.Lava LAVA_CAULDRON;
	public static BlockAeroCauldron.PowderSnow POWDER_SNOW_CAULDRON;

	private AeroBlocks11b() {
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
		DRIPSTONE_BLOCK = item(1067, "dripstone_block", new Block(Material.ROCK, MapColor.BROWN).setHardness(1.5F)
				.setResistance(1.0F).setSoundType(AeroSounds.DRIPSTONE_BLOCK).setUnlocalizedName("dripstoneBlock")
				.setCreativeTab(CreativeTabs.BUILDING_BLOCKS));
		POINTED_DRIPSTONE = item(1068, "pointed_dripstone",
				(BlockPointedDripstone) new BlockPointedDripstone().setUnlocalizedName("pointedDripstone"));
		// (no item: the powder snow bucket places it)
		POWDER_SNOW = reg(1069, "powder_snow", (BlockPowderSnow) new BlockPowderSnow().setUnlocalizedName("powderSnow"));
		LAVA_CAULDRON = reg(1070, "lava_cauldron",
				(BlockAeroCauldron.Lava) new BlockAeroCauldron.Lava().setUnlocalizedName("cauldron"));
		POWDER_SNOW_CAULDRON = reg(1071, "powder_snow_cauldron",
				(BlockAeroCauldron.PowderSnow) new BlockAeroCauldron.PowderSnow().setUnlocalizedName("cauldron"));
	}
}
