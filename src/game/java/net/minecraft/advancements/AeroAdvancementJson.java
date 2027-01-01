package net.minecraft.advancements;

import java.util.Iterator;

import org.json.JSONArray;
import org.json.JSONObject;

import net.minecraft.command.AeroCommandSyntax;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.Biome;

/**
 * Aero Client (Minecraft 1.20 batch 18): a data pack's advancement (1.20.1's format) made readable by 1.12's
 * advancement reader. Its icon becomes this game's item, 1.20 entity, biome, structure and dimension names in its
 * criteria become this game's, the location trigger's player predicate becomes 1.12's location conditions,
 * 1.20's "items" and "tag" in item predicates are kept (ItemPredicate reads them), and recipe rewards this game
 * doesn't have are left out. Triggers 1.12 doesn't have make the advancement fail to load (it says so in the log).
 */
public final class AeroAdvancementJson {
	private static final String[][] ENTITIES = { { "zombified_piglin", "zombie_pigman" }, { "iron_golem", "villager_golem" },
			{ "snow_golem", "snowman" }, { "evoker", "evocation_illager" }, { "vindicator", "vindication_illager" },
			{ "illusioner", "illusion_illager" }, { "mooshroom", "mooshroom" } };
	private static final String[][] STRUCTURES = { { "fortress", "Fortress" }, { "end_city", "EndCity" }, { "bastion_remnant", "Bastion" },
			{ "stronghold", "Stronghold" }, { "monument", "Monument" }, { "mansion", "Mansion" }, { "village_plains", "Village" },
			{ "village_desert", "Village" }, { "village_savanna", "Village" }, { "village_snowy", "Village" }, { "village_taiga", "Village" },
			{ "mineshaft", "Mineshaft" }, { "desert_pyramid", "Temple" }, { "jungle_pyramid", "Temple" }, { "swamp_hut", "Temple" },
			{ "igloo", "Temple" } };

	private AeroAdvancementJson() {
	}

	private static String strip(String s) {
		return s.startsWith("minecraft:") ? s.substring(10) : s;
	}

	public static JSONObject upgrade(JSONObject j) {
		j.remove("sends_telemetry_event");
		JSONObject display = j.optJSONObject("display");

		if (display != null && display.optJSONObject("icon") != null) {
			JSONObject icon = display.getJSONObject("icon");

			try {
				ItemStack s = AeroCommandSyntax.itemStack(icon.optString("item", "minecraft:stone"), 1);
				JSONObject n = new JSONObject();
				n.put("item", Item.REGISTRY.getNameForObject(s.getItem()).toString());

				if (s.getMetadata() != 0) {
					n.put("data", s.getMetadata());
				}

				display.put("icon", n);
			} catch (Throwable t) {
				display.put("icon", new JSONObject().put("item", "minecraft:barrier"));
			}
		}

		JSONObject criteria = j.optJSONObject("criteria");

		if (criteria != null) {
			for (String k : criteria.keySet()) {
				JSONObject c = criteria.getJSONObject(k);
				String trigger = strip(c.optString("trigger"));
				JSONObject cond = c.optJSONObject("conditions");

				if (cond != null) {
					if ((trigger.equals("location") || trigger.equals("slept_in_bed")) && cond.has("player")) {
						JSONObject loc = playerLocation(cond.get("player"));
						cond.remove("player");

						for (String x : loc.keySet()) {
							cond.put(x, loc.get(x));
						}
					} else {
						cond.remove("player"); // (1.12's triggers don't check the player)
					}

					if (trigger.equals("placed_block") && cond.optJSONArray("location") != null) {
						// 1.20's block_state_property condition -> 1.12's block
						JSONArray loc = cond.getJSONArray("location");
						cond.remove("location");

						for (int i = 0; i < loc.length(); ++i) {
							JSONObject l = loc.getJSONObject(i);

							if (strip(l.optString("condition")).equals("block_state_property")) {
								cond.put("block", l.getString("block"));
							}
						}
					}

					walk(cond, null);
				}
			}
		}

		JSONObject rewards = j.optJSONObject("rewards");
		JSONArray recipes = rewards == null ? null : rewards.optJSONArray("recipes");

		if (recipes != null) {
			JSONArray keep = new JSONArray();

			for (int i = 0; i < recipes.length(); ++i) {
				if (CraftingManager.func_193373_a(new ResourceLocation(recipes.getString(i))) != null) {
					keep.put(recipes.getString(i));
				}
			}

			rewards.put("recipes", keep);
		}

		return j;
	}

	/** 1.20's player predicate (an entity predicate, or loot conditions with one) -> its location predicate. */
	private static JSONObject playerLocation(Object player) {
		JSONObject p = null;

		if (player instanceof JSONObject) {
			p = (JSONObject) player;
		} else if (player instanceof JSONArray) {
			JSONArray a = (JSONArray) player;

			for (int i = 0; i < a.length(); ++i) {
				JSONObject c = a.getJSONObject(i);

				if (strip(c.optString("condition")).equals("entity_properties")) {
					p = c.optJSONObject("predicate");
				}
			}
		}

		JSONObject loc = p == null ? null : p.optJSONObject("location");
		return loc == null ? new JSONObject() : loc;
	}

	/** Changes 1.20 names in a predicate tree to this game's (key: the key holding this object). */
	private static void walk(JSONObject o, String key) {
		if (o.has("type") && o.get("type") instanceof String) {
			String t = o.getString("type");

			if (!t.startsWith("#")) {
				String n = strip(t.startsWith("!") ? t.substring(1) : t);

				for (String[] e : ENTITIES) {
					if (e[0].equals(n)) {
						n = e[1];
					}
				}

				o.put("type", (t.startsWith("!") ? "!" : "") + "minecraft:" + n);
			}
		}

		if (o.has("biome") && o.get("biome") instanceof String) {
			Biome b = AeroCommandSyntax.biome(o.getString("biome"));

			if (b != null) {
				o.put("biome", Biome.REGISTRY.getNameForObject(b).toString());
			}
		}

		if (o.has("structure") && o.get("structure") instanceof String) {
			String s = strip(o.getString("structure"));
			o.remove("structure");

			for (String[] e : STRUCTURES) {
				if (e[0].equals(s)) {
					o.put("feature", e[1]);
				}
			}
		}

		if (o.has("dimension") && o.get("dimension") instanceof String) {
			o.put("dimension", strip(o.getString("dimension")));
		}

		for (String dim : new String[] { "from", "to" }) {
			if ("changed_dimension".equals(key) && o.has(dim)) {
				o.put(dim, strip(o.getString(dim)));
			}
		}

		if (o.has("block") && o.get("block") instanceof String) {
			String b = strip(o.getString("block"));
			Object[] fl = net.minecraft.entity.display.AeroFlattening.lookup(b);

			if (fl != null) {
				o.put("block", "minecraft:" + fl[0]);
			}
		}

		for (Iterator<String> it = o.keys(); it.hasNext();) {
			String k = it.next();
			Object v = o.get(k);

			if (v instanceof JSONObject) {
				walk((JSONObject) v, k);
			} else if (v instanceof JSONArray) {
				JSONArray a = (JSONArray) v;

				for (int i = 0; i < a.length(); ++i) {
					if (a.get(i) instanceof JSONObject) {
						walk(a.getJSONObject(i), k);
					}
				}
			}
		}
	}
}
