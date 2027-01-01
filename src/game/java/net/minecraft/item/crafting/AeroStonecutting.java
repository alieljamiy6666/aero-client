package net.minecraft.item.crafting;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.IOUtils;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20): the stonecutter's recipes, converted from
 * 1.20.1's *_stonecutting recipes (assets/minecraft/aero/stonecutting.json;
 * recipes whose items don't exist here are left out).
 */
public final class AeroStonecutting {
	public static final class Recipe {
		public final Item input;
		public final int inputData;
		public final ItemStack result;

		Recipe(Item input, int inputData, ItemStack result) {
			this.input = input;
			this.inputData = inputData;
			this.result = result;
		}

		public boolean matches(ItemStack stack) {
			return stack.getItem() == this.input && (this.inputData == 32767 || stack.getMetadata() == this.inputData);
		}
	}

	private static List<Recipe> recipes;

	private AeroStonecutting() {
	}

	public static synchronized List<Recipe> all() {
		if (recipes == null) {
			recipes = new ArrayList<Recipe>();

			try {
				JSONArray a = new JSONArray(IOUtils.inputStreamToString(
						EagRuntime.getResourceStream("/assets/minecraft/aero/stonecutting.json"), StandardCharsets.UTF_8));

				for (int i = 0; i < a.length(); ++i) {
					JSONObject o = a.getJSONObject(i);
					Item in = Item.REGISTRY.getObject(new ResourceLocation(o.getString("in")));
					Item out = Item.REGISTRY.getObject(new ResourceLocation(o.getString("out")));

					if (in != null && out != null) {
						recipes.add(new Recipe(in, o.optInt("inData", 0),
								new ItemStack(out, o.optInt("count", 1), o.optInt("outData", 0))));
					}
				}
			} catch (Exception e) {
				e.printStackTrace();
			}
		}

		return recipes;
	}

	/** 1.20: the recipes for an item, sorted by the result's name key. */
	public static List<Recipe> recipesFor(ItemStack stack) {
		List<Recipe> list = new ArrayList<Recipe>();

		if (stack.func_190926_b()) {
			return list;
		}

		for (Recipe r : all()) {
			if (r.matches(stack)) {
				list.add(r);
			}
		}

		Collections.sort(list, new Comparator<Recipe>() {
			public int compare(Recipe a, Recipe b) {
				return a.result.getUnlocalizedName().compareTo(b.result.getUnlocalizedName());
			}
		});
		return list;
	}

	public static boolean hasRecipes(ItemStack stack) {
		for (Recipe r : all()) {
			if (r.matches(stack)) {
				return true;
			}
		}

		return false;
	}
}
