package net.minecraft.item.crafting;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nullable;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

import net.minecraft.command.AeroCommandSyntax;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraft.world.storage.AeroDataPacks;

/**
 * Aero Client (Minecraft 1.20 batch 18): the recipes of a world's data packs (1.20.1's format, 1.20 names and
 * tags): crafting (shaped and shapeless), smelting, blasting, smoking and campfire cooking. A pack recipe with the
 * name of one of the game's own replaces it. They're worked out on the server and, like 1.20's recipes sent to a
 * player, aren't in the recipe book here (they can always be crafted, also with doLimitedCrafting).
 */
public final class AeroPackRecipes {
	private static final Logger LOGGER = LogManager.getLogger();
	private static int generation = -1;
	private static final List<IRecipe> CRAFTING = new ArrayList<IRecipe>();
	private static final Set<ResourceLocation> REPLACED = new HashSet<ResourceLocation>();
	private static final Map<String, List<Cooking>> COOKING = new HashMap<String, List<Cooking>>();

	private AeroPackRecipes() {
	}

	/** A cooking recipe (smelting, blasting, smoking, campfire_cooking). */
	public static final class Cooking {
		public final ResourceLocation id;
		public final String type;
		final Ingredient in;
		public final ItemStack out;
		public final float experience;
		public final int time;

		Cooking(ResourceLocation id, String type, Ingredient in, ItemStack out, float experience, int time) {
			this.id = id;
			this.type = type;
			this.in = in;
			this.out = out;
			this.experience = experience;
			this.time = time;
		}

		public boolean accepts(ItemStack s) {
			return this.in.apply(s);
		}
	}

	static class Shaped extends ShapedRecipes {
		Shaped(String group, int w, int h, NonNullList<Ingredient> in, ItemStack out) {
			super(group, w, h, in, out);
		}

		public boolean func_192399_d() {
			return true;
		}
	}

	static class Shapeless extends ShapelessRecipes {
		Shapeless(String group, ItemStack out, NonNullList<Ingredient> in) {
			super(group, out, in);
		}

		public boolean func_192399_d() {
			return true;
		}
	}

	private static synchronized void refresh() {
		int g = AeroDataPacks.generation();

		if (g == generation) {
			return;
		}

		generation = g;
		CRAFTING.clear();
		REPLACED.clear();
		COOKING.clear();
		AeroDataPacks packs = AeroDataPacks.current();

		if (packs == null) {
			return;
		}

		Set<String> unsupported = new HashSet<String>();

		for (Map.Entry<ResourceLocation, byte[]> e : packs.all("recipes", ".json").entrySet()) {
			ResourceLocation id = e.getKey();

			if (CraftingManager.field_193380_a.containsKey(id)) {
				REPLACED.add(id);
			}

			try {
				JSONObject j = new JSONObject(new String(e.getValue(), StandardCharsets.UTF_8));
				String type = j.optString("type");
				type = type.startsWith("minecraft:") ? type.substring(10) : type;

				switch (type) {
				case "crafting_shaped":
					CRAFTING.add(shaped(j));
					break;
				case "crafting_shapeless":
					CRAFTING.add(shapeless(j));
					break;
				case "smelting":
				case "blasting":
				case "smoking":
				case "campfire_cooking": {
					int time = j.optInt("cookingtime", type.equals("smelting") ? 200 : type.equals("campfire_cooking") ? 600 : 100);
					Cooking c = new Cooking(id, type, ingredient(j.get("ingredient")), result(j.get("result")),
							(float) j.optDouble("experience", 0.0D), time);
					List<Cooking> l = COOKING.get(type);

					if (l == null) {
						COOKING.put(type, l = new ArrayList<Cooking>());
					}

					l.add(c);
					break;
				}
				default:
					unsupported.add(type);
				}
			} catch (Throwable t) {
				LOGGER.error("Couldn't read recipe {} from a data pack: {}", id, t.toString());
			}
		}

		if (!unsupported.isEmpty()) {
			LOGGER.warn("Data pack recipe types this version can't use: {}", unsupported);
		}
	}

	/** An ingredient: {item} or {tag}, or a list of them (1.20 names). */
	static Ingredient ingredient(Object o) {
		List<ItemStack> stacks = new ArrayList<ItemStack>();
		JSONArray a = o instanceof JSONArray ? (JSONArray) o : new JSONArray().put(o);

		for (int i = 0; i < a.length(); ++i) {
			JSONObject j = a.getJSONObject(i);
			List<String> names = new ArrayList<String>();

			if (j.has("item")) {
				names.add(j.getString("item"));
			} else if (j.has("tag")) {
				List<String> t = AeroCommandSyntax.itemTag(j.getString("tag"));

				if (t != null) {
					names.addAll(t);
				}
			}

			for (String n : names) {
				try {
					ItemStack s = AeroCommandSyntax.itemStack(n, 1);

					if (s.isItemStackDamageable()) {
						s.setItemDamage(32767); // (any damage)
					}

					stacks.add(s);
				} catch (Throwable t) {
					// (an item this version doesn't have)
				}
			}
		}

		if (stacks.isEmpty()) {
			throw new IllegalArgumentException("no item this version has in " + o);
		}

		return Ingredient.func_193369_a(stacks.toArray(new ItemStack[0]));
	}

	/** A result: "name", {item, count} (1.20.1) or {id, count} (1.20.5+). */
	static ItemStack result(Object o) throws Throwable {
		if (o instanceof JSONObject) {
			JSONObject j = (JSONObject) o;
			String name = j.has("item") ? j.getString("item") : j.getString("id");
			ItemStack s = AeroCommandSyntax.itemStack(name + (j.has("nbt") ? j.get("nbt").toString() : ""), 1);
			s.func_190920_e(j.optInt("count", 1));
			return s;
		}

		return AeroCommandSyntax.itemStack(String.valueOf(o), 1);
	}

	private static IRecipe shaped(JSONObject j) throws Throwable {
		JSONArray pattern = j.getJSONArray("pattern");
		JSONObject key = j.getJSONObject("key");
		Map<Character, Ingredient> keys = new HashMap<Character, Ingredient>();

		for (String k : key.keySet()) {
			keys.put(Character.valueOf(k.charAt(0)), ingredient(key.get(k)));
		}

		int h = pattern.length(), w = 0;

		for (int i = 0; i < h; ++i) {
			w = Math.max(w, pattern.getString(i).length());
		}

		NonNullList<Ingredient> in = NonNullList.func_191197_a(w * h, Ingredient.field_193370_a);

		for (int y = 0; y < h; ++y) {
			String row = pattern.getString(y);

			for (int x = 0; x < row.length(); ++x) {
				char ch = row.charAt(x);

				if (ch != ' ') {
					Ingredient ing = keys.get(Character.valueOf(ch));

					if (ing == null) {
						throw new IllegalArgumentException("pattern uses '" + ch + "' but the key doesn't have it");
					}

					in.set(x + y * w, ing);
				}
			}
		}

		return new Shaped(j.optString("group", ""), w, h, in, result(j.get("result")));
	}

	private static IRecipe shapeless(JSONObject j) throws Throwable {
		JSONArray a = j.getJSONArray("ingredients");
		NonNullList<Ingredient> in = NonNullList.func_191196_a();

		for (int i = 0; i < a.length(); ++i) {
			in.add(ingredient(a.get(i)));
		}

		return new Shapeless(j.optString("group", ""), result(j.get("result")), in);
	}

	// ---------------------------------------------------------------- asked by the game

	/** The packs' crafting recipes (server side). */
	public static List<IRecipe> crafting() {
		refresh();
		return CRAFTING;
	}

	/** Whether a pack replaces the game's own recipe of this name. */
	public static boolean replaced(@Nullable ResourceLocation id) {
		refresh();
		return id != null && REPLACED.contains(id);
	}

	/** The first pack recipe of a cooking type that takes this item, or null. */
	@Nullable
	public static Cooking cooking(String type, ItemStack in) {
		refresh();

		if (in.func_190926_b()) {
			return null;
		}

		List<Cooking> l = COOKING.get(type);

		for (Cooking c : l == null ? Collections.<Cooking>emptyList() : l) {
			if (c.accepts(in)) {
				return c;
			}
		}

		return null;
	}

	/** The experience of a pack cooking recipe making this item, or -1. */
	public static float experience(ItemStack out) {
		refresh();

		for (List<Cooking> l : COOKING.values()) {
			for (Cooking c : l) {
				if (c.out.getItem() == out.getItem() && (!out.getHasSubtypes() || c.out.getMetadata() == out.getMetadata())) {
					return c.experience;
				}
			}
		}

		return -1.0F;
	}

	/** Whether pack recipes apply in this world (the server's, or none given). */
	static boolean applies(@Nullable World world) {
		return world == null || !world.isRemote;
	}

	@Nullable
	static IRecipe match(InventoryCrafting inv, @Nullable World world) {
		if (!applies(world)) {
			return null;
		}

		for (IRecipe r : crafting()) {
			if (r.matches(inv, world)) {
				return r;
			}
		}

		return null;
	}
}
