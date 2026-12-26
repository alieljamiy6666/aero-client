package net.minecraft.block;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): standing and wall signs of every 1.20 wood
 * (1.12 only has oak). They are 1.12 signs (same text, editing, dyes and glow
 * ink); the board is a block model (26.3's sign models, which look exactly like
 * 1.20's signs) and only the text is drawn by the sign renderer.
 */
public final class AeroWoodSigns {
	/** The woods, in ID order (standing sign 880+2i, wall sign 881+2i). Oak is vanilla's sign. */
	public static final String[] WOODS = { "spruce", "birch", "jungle", "acacia", "dark_oak", "poplar", "cherry",
			"bamboo", "crimson", "warped", "mangrove" };
	public static final Standing[] STANDING = new Standing[WOODS.length];
	public static final Wall[] WALL = new Wall[WOODS.length];

	private AeroWoodSigns() {
	}

	/** Whether the sign is one of these (drawn as a block model). */
	public static boolean isModelSign(Block block) {
		return block instanceof Standing || block instanceof Wall;
	}

	public static boolean isNether(Block block) {
		return (block instanceof Standing && ((Standing) block).wood.matches("crimson|warped"))
				|| (block instanceof Wall && ((Wall) block).wood.matches("crimson|warped"));
	}

	static void register(int firstId) {
		for (int i = 0; i < WOODS.length; ++i) {
			String w = WOODS[i];
			String unloc = "sign." + w;
			STANDING[i] = (Standing) new Standing(w).setHardness(1.0F).setSoundType(soundOf(w))
					.setUnlocalizedName(unloc);
			WALL[i] = (Wall) new Wall(w).setHardness(1.0F).setSoundType(soundOf(w)).setUnlocalizedName(unloc);
			STANDING[i].disableStats();
			WALL[i].disableStats();
			// (mangrove came in batch 9: 993-994)
			int id = i < 10 ? firstId + 2 * i : 993 + 2 * (i - 10);
			Block.REGISTRY.register(id, new net.minecraft.util.ResourceLocation(w + "_sign"), STANDING[i]);
			Block.REGISTRY.register(id + 1, new net.minecraft.util.ResourceLocation(w + "_wall_sign"), WALL[i]);
		}
	}

	private static SoundType soundOf(String wood) {
		if (wood.equals("crimson") || wood.equals("warped")) {
			return net.minecraft.init.AeroSounds.NETHER_WOOD != null ? net.minecraft.init.AeroSounds.NETHER_WOOD
					: SoundType.WOOD;
		}

		if (wood.equals("bamboo")) {
			return net.minecraft.init.AeroSounds.BAMBOO_WOOD != null ? net.minecraft.init.AeroSounds.BAMBOO_WOOD
					: SoundType.WOOD;
		}

		if (wood.equals("cherry")) {
			return net.minecraft.init.AeroSounds.CHERRY_WOOD != null ? net.minecraft.init.AeroSounds.CHERRY_WOOD
					: SoundType.WOOD;
		}

		return SoundType.WOOD;
	}

	/** The wood of one of these signs ("spruce", ...), or "oak". */
	public static String woodOf(Block sign) {
		return sign instanceof Standing ? ((Standing) sign).wood : sign instanceof Wall ? ((Wall) sign).wood : "oak";
	}

	/** The sign item of a wood. */
	public static Item itemOf(Block sign) {
		for (int i = 0; i < WOODS.length; ++i) {
			if (sign == STANDING[i] || sign == WALL[i]) {
				return Item.getItemFromBlock(STANDING[i]);
			}
		}

		return net.minecraft.init.Items.SIGN;
	}

	public static class Standing extends BlockStandingSign {
		public final String wood;

		public Standing(String wood) {
			this.wood = wood;
		}

		public EnumBlockRenderType getRenderType(IBlockState state) {
			return EnumBlockRenderType.MODEL;
		}

		public BlockRenderLayer getBlockLayer() {
			return BlockRenderLayer.CUTOUT;
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return itemOf(this);
		}

		public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
			return new ItemStack(itemOf(this));
		}
	}

	public static class Wall extends BlockWallSign {
		public final String wood;

		public Wall(String wood) {
			this.wood = wood;
		}

		public EnumBlockRenderType getRenderType(IBlockState state) {
			return EnumBlockRenderType.MODEL;
		}

		public BlockRenderLayer getBlockLayer() {
			return BlockRenderLayer.CUTOUT;
		}

		public Item getItemDropped(IBlockState state, EaglercraftRandom rand, int fortune) {
			return itemOf(this);
		}

		public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
			return new ItemStack(itemOf(this));
		}
	}
}
