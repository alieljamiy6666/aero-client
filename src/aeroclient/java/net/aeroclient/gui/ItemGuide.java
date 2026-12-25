package net.aeroclient.gui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.util.NonNullList;

/**
 * What the item guide knows, all from the game itself (works offline): the crafting recipes that make an item, what
 * it's smelted from, what it's used to make, and for things that can't be crafted, where to find them.
 */
public final class ItemGuide {

	/** One crafting recipe laid out on a 3x3 grid (null where it's empty). */
	public static final class Recipe {
		public final Ingredient[] grid = new Ingredient[9];
		public final ItemStack output;
		public final boolean shapeless;

		Recipe(IRecipe r) {
			this.output = r.getRecipeOutput();
			NonNullList<Ingredient> in = r.func_192400_c();
			if (r instanceof ShapedRecipes) {
				ShapedRecipes s = (ShapedRecipes) r;
				int w = s.func_192403_f(), h = s.func_192404_g();
				for (int y = 0; y < h; y++) {
					for (int x = 0; x < w; x++) {
						int i = y * w + x;
						this.grid[y * 3 + x] = i < in.size() && in.get(i).func_193365_a().length > 0 ? in.get(i) : null;
					}
				}
				this.shapeless = false;
			} else {
				for (int i = 0; i < Math.min(9, in.size()); i++) {
					this.grid[i] = in.get(i).func_193365_a().length > 0 ? in.get(i) : null;
				}
				this.shapeless = true;
			}
		}
	}

	private static final Map<String, String> WHERE = new HashMap<>();

	static {
		where("Found deep underground (levels 5 to 12 are best). Mine it with an iron pickaxe or better.", "diamond", "diamond_ore");
		where("Found underground in stone. Mine with a stone pickaxe or better, then smelt.", "iron_ore");
		where("Found underground, mostly below level 32. Mine with an iron pickaxe, then smelt.", "gold_ore");
		where("Found in stone almost everywhere. Mine it with any pickaxe.", "coal", "coal_ore");
		where("Found deep underground (below level 16). Mine with an iron pickaxe.", "redstone", "redstone_ore");
		where("Found underground (around level 15). Mine with a stone pickaxe or better.", "lapis_ore");
		where("Found in mountains (Extreme Hills). Mine with an iron pickaxe. Villagers trade it too.", "emerald", "emerald_ore");
		where("Pour water on lava (a lava source turns into it). Mine with a diamond pickaxe.", "obsidian");
		where("Dropped by Endermen.", "ender_pearl");
		where("Dropped by Blazes in Nether fortresses.", "blaze_rod");
		where("Dropped by Slimes (in swamps at night, or slime chunks underground).", "slime_ball");
		where("Dropped by Spiders, or found in cobwebs (break them with a sword).", "string");
		where("Dropped by Creepers, Ghasts and Witches.", "gunpowder");
		where("Dropped by Skeletons.", "bone");
		where("Dropped by Cows, Horses and Llamas.", "leather");
		where("Dropped by Chickens.", "feather");
		where("Dropped by Squids.", "dye");
		where("Grows next to water. Break it to get it.", "reeds");
		where("Break grass to find them, or harvest wheat.", "wheat_seeds");
		where("Grows in deserts. Break it to get it.", "cactus");
		where("Found in dungeon, temple and village chests. Can't be crafted.", "saddle", "name_tag");
		where("The Nether is made of it.", "netherrack");
		where("Hangs from the Nether's ceiling. Break it for glowstone dust.", "glowstone", "glowstone_dust");
		where("Found as ore in the Nether.", "quartz", "quartz_ore");
		where("Grows in Nether fortresses on soul sand.", "nether_wart");
		where("Dropped by Shulkers in End cities.", "shulker_shell");
		where("Dropped by Evokers in woodland mansions.", "totem_of_undying");
		where("Found in End city ships.", "elytra");
		where("Comes from the Ender Dragon's fight, once.", "dragon_egg");
		where("Cut down trees: punch or chop the trunk.", "log", "log2");
		where("Found on beaches and in deserts.", "sand");
		where("Found in rivers and swamps, and under sand.", "clay_ball", "clay");
		where("Found on the ground and underground. Mine it with a shovel.", "dirt", "gravel");
		where("Found everywhere underground. Mine it with a pickaxe for cobblestone.", "stone", "cobblestone");
		where("Grows from seeds on farmland. Harvest it when it's tall and yellow.", "wheat");
		where("Dropped by Zombies, sometimes. Also grows from seeds found in villages.", "carrot", "potato");
		where("Grows in villages; plant the seeds on farmland.", "beetroot", "beetroot_seeds", "pumpkin_seeds", "melon_seeds");
		where("Found in jungles on jungle trees (cocoa pods).", "cocoa_beans");
		where("Shear sheep (or kill them).", "wool");
		where("Fish in water with a fishing rod.", "fish");
		where("Dropped by Ghasts in the Nether.", "ghast_tear");
		where("Dropped by Wither Skeletons in Nether fortresses, sometimes.", "skull");
		where("Dropped by Magma Cubes in the Nether.", "magma_cream");
		where("Dropped by Zombies.", "rotten_flesh");
		where("Dropped by Spiders.", "spider_eye");
		where("Found in the End: a whole island of it.", "end_stone");
		where("Grows on End islands.", "chorus_fruit");
		where("Found in ocean monuments (from Guardians).", "prismarine_shard", "prismarine_crystals");
	}

	private static void where(String text, String... ids) {
		for (String id : ids) {
			WHERE.put(id, text);
		}
	}

	private ItemGuide() {
	}

	private static boolean same(ItemStack a, ItemStack b) {
		return a != null && b != null && !a.func_190926_b() && !b.func_190926_b() && a.getItem() == b.getItem()
				&& (!a.getHasSubtypes() || a.getMetadata() == b.getMetadata() || a.getMetadata() == 32767 || b.getMetadata() == 32767);
	}

	/** The crafting recipes that make this item. */
	public static List<Recipe> recipesFor(ItemStack item) {
		List<Recipe> out = new ArrayList<>();
		for (IRecipe r : CraftingManager.field_193380_a) {
			try {
				if (!r.func_192399_d() && same(r.getRecipeOutput(), item) && r.func_192400_c().size() > 0) {
					out.add(new Recipe(r));
				}
			} catch (Throwable t) {
				// a recipe that can't be shown
			}
			if (out.size() >= 12) {
				break;
			}
		}
		return out;
	}

	/** What this item is smelted from, or an empty stack. */
	public static ItemStack smeltedFrom(ItemStack item) {
		for (Map.Entry<ItemStack, ItemStack> e : FurnaceRecipes.instance().getSmeltingList().entrySet()) {
			if (same(e.getValue(), item)) {
				return e.getKey();
			}
		}
		return ItemStack.field_190927_a;
	}

	/** What this item turns into in a furnace, or an empty stack. */
	public static ItemStack smeltsInto(ItemStack item) {
		return FurnaceRecipes.instance().getSmeltingResult(item);
	}

	/** Things this item is used to make (up to {@code max}, different items). */
	public static List<ItemStack> usedFor(ItemStack item, int max) {
		List<ItemStack> out = new ArrayList<>();
		for (IRecipe r : CraftingManager.field_193380_a) {
			if (out.size() >= max) {
				break;
			}
			try {
				if (r.func_192399_d()) {
					continue;
				}
				ItemStack made = r.getRecipeOutput();
				if (made.func_190926_b() || same(made, item)) {
					continue;
				}
				boolean uses = false;
				for (Ingredient in : r.func_192400_c()) {
					if (in.apply(item)) {
						uses = true;
						break;
					}
				}
				boolean have = false;
				for (ItemStack o : out) {
					have |= same(o, made);
				}
				if (uses && !have) {
					out.add(made);
				}
			} catch (Throwable t) {
			}
		}
		return out;
	}

	/** Where to find an item that can't be crafted, or null. */
	public static String whereToFind(ItemStack item) {
		try {
			String id = Item.REGISTRY.getNameForObject(item.getItem()).getResourcePath();
			return WHERE.get(id);
		} catch (Throwable t) {
			return null;
		}
	}

	/** Items whose name contains the text (for the search), up to {@code max}. */
	public static List<ItemStack> search(String text, int max) {
		List<ItemStack> out = new ArrayList<>();
		String q = text.trim().toLowerCase(Locale.ROOT);
		if (q.isEmpty()) {
			return out;
		}
		for (Item it : Item.REGISTRY) {
			if (out.size() >= max) {
				break;
			}
			NonNullList<ItemStack> subs = NonNullList.func_191196_a();
			try {
				it.getSubItems(it.getCreativeTab() == null ? net.minecraft.creativetab.CreativeTabs.SEARCH : it.getCreativeTab(), subs);
			} catch (Throwable t) {
				continue;
			}
			for (ItemStack s : subs) {
				if (out.size() < max && s.getDisplayName().toLowerCase(Locale.ROOT).contains(q)) {
					out.add(s);
				}
			}
		}
		return out;
	}
}
