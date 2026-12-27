package net.minecraft.block;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20 batch 16), block ids 1134-1136: 1.13's plain
 * pumpkin (1.12's pumpkin, with its face, is 1.20's carved pumpkin), 1.13's
 * plain (undyed) shulker box and 1.17's light block.
 */
public final class AeroBlocks16 {
	public static BlockAeroPumpkin PUMPKIN;
	public static BlockShulkerBox SHULKER_BOX;
	public static BlockLight LIGHT;
	public static BlockJigsaw JIGSAW;

	private AeroBlocks16() {
	}

	private static <T extends Block> T reg(int id, String name, T block) {
		Block.REGISTRY.register(id, new ResourceLocation(name), block);
		return block;
	}

	static void register() {
		PUMPKIN = reg(1134, "aero_pumpkin", (BlockAeroPumpkin) new BlockAeroPumpkin().setHardness(1.0F)
				.setSoundType(SoundType.WOOD).setUnlocalizedName("aeroPumpkin"));
		AeroBlocks.ITEM_BLOCKS_120B.add(PUMPKIN);
		SHULKER_BOX = reg(1135, "shulker_box", (BlockShulkerBox) new BlockShulkerBox(null).setHardness(2.0F)
				.setSoundType(SoundType.STONE).setUnlocalizedName("shulkerBox"));
		LIGHT = reg(1136, "light", (BlockLight) new BlockLight().setUnlocalizedName("light"));
		// batch 17 (part 4): 1.14's jigsaw block (Operator Utilities)
		JIGSAW = reg(1137, "jigsaw", (BlockJigsaw) new BlockJigsaw().setUnlocalizedName("jigsaw"));
		AeroBlocks.ITEM_BLOCKS_120B.add(JIGSAW);
		// pumpkin stems grow plain pumpkins
		((BlockStem) Block.REGISTRY.getObject(new ResourceLocation("pumpkin_stem"))).aeroSetCrop(PUMPKIN);
	}

	/** The light's item: damage 15 - level (a plain light, damage 0, is level 15); in no creative tab. */
	public static class ItemLight extends ItemBlock {
		public ItemLight(Block block) {
			super(block);
			this.setHasSubtypes(true);
			this.setMaxDamage(0);
		}

		public int getMetadata(int damage) {
			return 15 - (damage & 15);
		}

		public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> items) {
		}
	}
}
