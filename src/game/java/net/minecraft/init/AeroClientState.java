package net.minecraft.init;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.AeroItems;
import net.minecraft.item.Item;

/**
 * Aero Client: two flags the client sets every tick, readable from shared
 * game code without touching client-only classes (the singleplayer server
 * never sets them, so they stay false there).
 *
 * - {@link #multiplayer}: the player is on a server (not their own world).
 *   Singleplayer-only items (Netherite, 26.3 blocks) are hidden from the
 *   creative menu then, so vanilla servers never see unknown item IDs.
 * - {@link #netheriteSkin}: the "Netherite Skin" module is on while in
 *   multiplayer. Diamond tools, armor, diamonds and diamond blocks are then
 *   DRAWN as Netherite (models, armor layers, names). Purely visual: no packet
 *   and no item ever changes.
 */
public final class AeroClientState {

	public static volatile boolean multiplayer = false;
	public static volatile boolean netheriteSkin = false;

	private AeroClientState() {
	}

	/** The item to draw for {@code item} (Netherite look-alike when the skin is on). */
	public static Item drawnItem(Item item) {
		return netheriteSkin ? AeroItems.netheriteSkinOf(item) : item;
	}

	/** The block state to draw (diamond block -> netherite block when the skin is on). */
	public static IBlockState drawnState(IBlockState state) {
		if (netheriteSkin && state.getBlock() == Blocks.DIAMOND_BLOCK) {
			return Blocks.NETHERITE_BLOCK.getDefaultState();
		}
		return state;
	}

	/** Armor texture material name to draw ("diamond" -> "netherite" when the skin is on). */
	public static String drawnArmorMaterial(String material) {
		return netheriteSkin && "diamond".equals(material) ? "netherite" : material;
	}

	/** true when singleplayer-only content should be hidden (on a server). */
	public static boolean hideCustom(Item item) {
		return multiplayer && AeroItems.isCustom(item);
	}

	public static boolean hideCustom(Block block) {
		return multiplayer && AeroItems.isCustom(block);
	}
}
