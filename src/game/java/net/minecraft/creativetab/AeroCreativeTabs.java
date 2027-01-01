package net.minecraft.creativetab;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

import net.lax1dude.eaglercraft.EagRuntime;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemMonsterPlacer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20 batch 17): 1.20's creative inventory tabs: Building Blocks, Colored Blocks,
 * Natural Blocks, Functional Blocks, Redstone Blocks, Saved Hotbars and Search on top; Tools &amp; Utilities,
 * Combat, Food &amp; Drinks, Ingredients, Spawn Eggs, Operator Utilities and Survival Inventory below. Each holds
 * 1.20's items in 1.20's order (from assets/minecraft/aero/creative_tabs.json); an item no tab names goes where
 * its 1.12 tab maps to, so nothing goes missing. Items keep their 1.12 tabs for the crafting recipe book.
 */
public class AeroCreativeTabs {
	public static final List<Tab> TABS = new ArrayList<Tab>();
	public static Tab BUILDING_BLOCKS, HOTBAR, SEARCH, INVENTORY, OP_BLOCKS;
	private static boolean built;

	/** One of 1.20's tabs. */
	public static class Tab extends CreativeTabs {
		public final String id;
		final String label;
		final String icon;
		final int row, column;
		final boolean right;
		final List<String> words = new ArrayList<String>();
		final List<ItemStack> contents = new ArrayList<ItemStack>();

		Tab(int index, String id, String label, String icon, int row, int column, boolean right) {
			super(index, id, true);
			this.id = id;
			this.label = label;
			this.icon = icon;
			this.row = row;
			this.column = column;
			this.right = right;
		}

		public ItemStack getTabIconItem() {
			ItemStack s = resolve(this.icon);
			return s == null ? new ItemStack(Blocks.STONE) : s;
		}

		public String getTranslatedTabLabel() {
			return this.label;
		}

		public int getTabColumn() {
			return this.column;
		}

		public boolean isTabInFirstRow() {
			return this.row == 0;
		}

		public boolean func_192394_m() {
			return this.right;
		}

		public void displayAllRelevantItems(NonNullList<ItemStack> list) {
			build();

			for (ItemStack s : this.contents) {
				list.add(s.copy());
			}
		}

		/** This tab's items (for the search tab, every tab's). */
		public List<ItemStack> contents() {
			build();
			return this.contents;
		}
	}

	static {
		JSONArray a;

		try {
			String s = EagRuntime.getResourceString("/assets/minecraft/aero/creative_tabs.json");
			a = s == null ? new JSONArray() : new JSONArray(s);
		} catch (Exception e) {
			a = new JSONArray();
		}

		for (int i = 0; i < a.length(); ++i) {
			JSONObject o = a.getJSONObject(i);
			Tab t = new Tab(TABS.size(), o.getString("id"), o.getString("label"), o.getString("icon"), o.getInt("row"), o.getInt("column"),
					o.getBoolean("right"));
			JSONArray items = o.getJSONArray("items");

			for (int k = 0; k < items.length(); ++k) {
				t.words.add(items.getString(k));
			}

			TABS.add(t);

			switch (t.id) {
			case "building_blocks":
				BUILDING_BLOCKS = t;
				break;
			case "hotbar":
				HOTBAR = t;
				break;
			case "search":
				SEARCH = t;
				t.setBackgroundImageName("item_search.png");
				break;
			case "inventory":
				INVENTORY = t;
				t.setBackgroundImageName("inventory.png").setNoScrollbar().setNoTitle();
				break;
			case "op_blocks":
				OP_BLOCKS = t;
				break;
			default:
				break;
			}
		}
	}

	/** Whether 1.20's tabs loaded (if not, the creative screen keeps 1.12's). */
	public static boolean available() {
		return BUILDING_BLOCKS != null && SEARCH != null && INVENTORY != null && HOTBAR != null;
	}

	/** A 1.20 item name as a stack here (null: this version doesn't have it). */
	static ItemStack resolve(String name) {
		try {
			return net.minecraft.command.AeroCommandSyntax.itemStack(name, 1);
		} catch (Exception e) {
			return null;
		}
	}

	static String key(ItemStack s) {
		return Item.REGISTRY.getNameForObject(s.getItem()) + "/" + s.getMetadata() + (s.hasTagCompound() ? s.getTagCompound().toString() : "");
	}

	private static void add(Tab t, Set<String> seen, ItemStack s) {
		if (s != null && !s.func_190926_b() && seen.add(key(s))) {
			t.contents.add(s);
		}
	}

	private static List<ItemStack> sub(Item item, CreativeTabs tab) {
		NonNullList<ItemStack> l = NonNullList.<ItemStack>func_191196_a();

		if (item != null) {
			item.getSubItems(tab, l);
		}

		return l;
	}

	/** A group the game fills in itself. */
	private static List<ItemStack> group(String g) {
		List<ItemStack> l = new ArrayList<ItemStack>();

		switch (g) {
		case "#fireworks":
			for (int f = 1; f <= 3; ++f) {
				ItemStack s = new ItemStack(Items.FIREWORKS);
				NBTTagCompound fw = new NBTTagCompound();
				fw.setByte("Flight", (byte) f);
				NBTTagCompound tag = new NBTTagCompound();
				tag.setTag("Fireworks", fw);
				s.setTagCompound(tag);
				l.add(s);
			}

			break;
		case "#music_discs":
			for (String d : new String[] { "13", "cat", "blocks", "chirp", "far", "mall", "mellohi", "stal", "strad", "ward", "11", "wait", "otherside",
					"5", "pigstep", "relic" }) {
				ItemStack s = resolve("music_disc_" + d);

				if (s != null) {
					l.add(s);
				}
			}

			break;
		case "#goat_horns":
			l.addAll(sub(Item.getByNameOrId("minecraft:goat_horn"), CreativeTabs.SEARCH));
			break;
		case "#suspicious_stews":
			l.addAll(sub(Item.getByNameOrId("minecraft:suspicious_stew"), CreativeTabs.SEARCH));
			break;
		case "#lights": {
			Item light = Item.getByNameOrId("minecraft:light");

			for (int d = 0; light != null && d < 16; ++d) {
				l.add(new ItemStack(light, 1, d));
			}

			break;
		}
		case "#potions":
			l.addAll(sub(Items.POTIONITEM, CreativeTabs.SEARCH));
			break;
		case "#splash_potions":
			l.addAll(sub(Items.SPLASH_POTION, CreativeTabs.SEARCH));
			break;
		case "#lingering_potions":
			l.addAll(sub(Items.LINGERING_POTION, CreativeTabs.SEARCH));
			break;
		case "#tipped_arrows":
			l.addAll(sub(Items.TIPPED_ARROW, CreativeTabs.SEARCH));
			break;
		case "#enchanted_books_tools":
			l.addAll(sub(Items.ENCHANTED_BOOK, CreativeTabs.TOOLS));
			break;
		case "#enchanted_books_combat":
			l.addAll(sub(Items.ENCHANTED_BOOK, CreativeTabs.COMBAT));
			break;
		case "#enchanted_books_all":
			l.addAll(sub(Items.ENCHANTED_BOOK, CreativeTabs.SEARCH));
			break;
		case "#ominous_banner":
			l.add(net.minecraft.world.AeroRaids.ominousBanner());
			break;
		case "#spawn_eggs": {
			List<ItemStack> eggs = new ArrayList<ItemStack>(sub(Items.SPAWN_EGG, CreativeTabs.SEARCH));
			Collections.sort(eggs, new Comparator<ItemStack>() {
				public int compare(ItemStack a, ItemStack b) {
					return eggName(a).compareTo(eggName(b));
				}
			});
			l.addAll(eggs);
			break;
		}
		default:
			break;
		}

		return l;
	}

	/** A spawn egg's mob, by its 1.20 name (for 1.20's alphabetical order). */
	static String eggName(ItemStack s) {
		ResourceLocation r = ItemMonsterPlacer.func_190908_h(s);
		String n = r == null ? "" : r.getResourcePath();

		switch (n) {
		case "zombie_pigman":
			return "zombified_piglin";
		case "villager_golem":
			return "iron_golem";
		case "snowman":
			return "snow_golem";
		case "evocation_illager":
			return "evoker";
		case "vindication_illager":
			return "vindicator";
		case "illusion_illager":
			return "illusioner";
		default:
			return n;
		}
	}

	/** Where an item 1.20's lists leave out goes, by its 1.12 tab. */
	private static Tab home(CreativeTabs old) {
		String id;

		if (old == CreativeTabs.BUILDING_BLOCKS) {
			id = "building_blocks";
		} else if (old == CreativeTabs.DECORATIONS) {
			id = "functional_blocks";
		} else if (old == CreativeTabs.REDSTONE) {
			id = "redstone_blocks";
		} else if (old == CreativeTabs.TRANSPORTATION || old == CreativeTabs.TOOLS) {
			id = "tools_and_utilities";
		} else if (old == CreativeTabs.FOOD || old == CreativeTabs.BREWING) {
			id = "food_and_drinks";
		} else if (old == CreativeTabs.COMBAT) {
			id = "combat";
		} else if (old == CreativeTabs.MISC) {
			id = "ingredients";
		} else {
			return null;
		}

		for (Tab t : TABS) {
			if (t.id.equals(id)) {
				return t;
			}
		}

		return null;
	}

	/** Fills every tab (once). */
	static synchronized void build() {
		if (built) {
			return;
		}

		built = true;
		Set<String> everywhere = new HashSet<String>();
		Map<Tab, Set<String>> seen = new LinkedHashMap<Tab, Set<String>>();

		for (Tab t : TABS) {
			Set<String> s = new HashSet<String>();
			seen.put(t, s);

			for (String w : t.words) {
				if (w.startsWith("#")) {
					for (ItemStack g : group(w)) {
						add(t, s, g);
					}
				} else {
					add(t, s, resolve(w));
				}
			}

			everywhere.addAll(s);
		}

		// what no list names: where its 1.12 tab maps to
		for (Item item : Item.REGISTRY) {
			CreativeTabs old = item.getCreativeTab();
			Tab t = old == null ? null : home(old);

			if (t == null) {
				continue;
			}

			for (ItemStack s : sub(item, old)) {
				if (!everywhere.contains(key(s))) {
					add(t, seen.get(t), s);
					everywhere.add(key(s));
				}
			}
		}
	}

	/** Every tab's items in order, each once: the search tab with nothing typed (as in 1.20). */
	public static List<ItemStack> all() {
		build();
		List<ItemStack> l = new ArrayList<ItemStack>();
		Set<String> s = new HashSet<String>();

		for (Tab t : TABS) {
			if (t == OP_BLOCKS) {
				continue;
			}

			for (ItemStack i : t.contents) {
				if (s.add(key(i))) {
					l.add(i.copy());
				}
			}
		}

		return l;
	}

	/** The words of a tab that this version can't show (for the tests). */
	public static List<String> unresolved() {
		List<String> l = new ArrayList<String>();

		for (Tab t : TABS) {
			for (String w : t.words) {
				if (w.startsWith("#") ? group(w).isEmpty() : resolve(w) == null) {
					l.add(t.id + ":" + w);
				}
			}
		}

		return l;
	}
}
