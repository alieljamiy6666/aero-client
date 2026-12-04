package net.peyton.eagler.resources;

import java.util.List;

import org.json.JSONObject;

import com.google.common.collect.Lists;

import net.lax1dude.eaglercraft.EagRuntime;
import net.minecraft.util.ResourceLocation;

public class RecipeLoader {

	/*
	 * Loads only the base recipes included in the games assets
	 */
	public static List<String> loadRecipes() {
		return loadIndex("/assets/minecraft/recipes/eagler_recipe_loader/recipes.json");
	}

	/**
	 * Aero Client: Netherite + Minecraft 26.3 recipes. Kept in their own index
	 * (and sorted) so the vanilla recipe list and its order never change.
	 */
	public static List<String> loadAeroRecipes() {
		List<String> list = loadIndex("/assets/minecraft/recipes/eagler_recipe_loader/aero_recipes.json");
		java.util.Collections.sort(list);
		return list;
	}

	private static List<String> loadIndex(String path) {
		List<String> list = Lists.newArrayList();

		if (EagRuntime.getResourceExists(path)) {
			String json = EagRuntime.getResourceString(path);
			JSONObject jsonObj = new JSONObject(json);

			for (String s : JSONObject.getNames(jsonObj)) {
				list.add(s);
			}
		}
		return list;
	}

}
