package net.minecraft.world.storage.loot.functions;

import java.util.ArrayList;
import java.util.List;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.init.Items;
import net.minecraft.item.ItemMap;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.potion.Potion;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.MapData;
import net.minecraft.world.storage.MapDecoration;
import net.minecraft.world.storage.loot.LootContext;
import net.minecraft.world.storage.loot.RandomValueRange;
import net.minecraft.world.storage.loot.conditions.LootCondition;

import org.json.JSONArray;
import org.json.JSONObject;

import net.lax1dude.eaglercraft.json.JSONTypeProvider;

/**
 * Aero Client (Minecraft 1.20): the loot functions 1.20's ocean loot uses and
 * 1.12 doesn't have.
 * <ul>
 * <li>exploration_map: an empty map becomes a map of the area around the
 * nearest buried treasure, with a red X on it (shipwreck and ruin chests)</li>
 * <li>set_name: names the item ("Buried Treasure Map")</li>
 * <li>set_stew_effect: one of the listed effects for a suspicious stew</li>
 * </ul>
 */
public final class AeroLootFunctions {
	private AeroLootFunctions() {
	}

	/** 1.20's ExplorationMapFunction (destination buried_treasure, 50 chunks). */
	public static class ExplorationMap extends LootFunction {
		final String destination;
		final MapDecoration.Type decoration;
		final byte zoom;
		final boolean skipExisting;

		public ExplorationMap(LootCondition[] conditions, String destination, MapDecoration.Type decoration, byte zoom,
				boolean skipExisting) {
			super(conditions);
			this.destination = destination;
			this.decoration = decoration;
			this.zoom = zoom;
			this.skipExisting = skipExisting;
		}

		public ItemStack apply(ItemStack stack, EaglercraftRandom rand, LootContext context) {
			if (stack.getItem() != Items.MAP || context.aeroOrigin == null) {
				return stack;
			}

			WorldServer world = context.aeroWorld();
			String structure = "buried_treasure".equals(this.destination) ? "Buried_Treasure" : this.destination;
			BlockPos found = world.func_190528_a(structure, context.aeroOrigin, this.skipExisting);

			if (found == null) {
				return stack;
			}

			ItemStack map = ItemMap.func_190906_a(world, (double) found.getX(), (double) found.getZ(), this.zoom, true, true);
			ItemMap.func_190905_a(world, map);
			MapData.func_191094_a(map, found, "+", this.decoration);
			return map;
		}

		public static class Serializer extends LootFunction.Serializer<ExplorationMap> {
			public Serializer() {
				super(new ResourceLocation("exploration_map"), ExplorationMap.class);
			}

			public void serialize(JSONObject object, ExplorationMap f) {
				object.put("destination", f.destination);
				object.put("decoration", f.decoration.name().toLowerCase());
				object.put("zoom", (int) f.zoom);
				object.put("skip_existing_chunks", f.skipExisting);
			}

			public ExplorationMap deserialize(JSONObject object, LootCondition[] conditions) {
				MapDecoration.Type type = MapDecoration.Type.valueOf(object.optString("decoration", "red_x").toUpperCase());
				return new ExplorationMap(conditions, object.optString("destination", "buried_treasure"), type,
						(byte) object.optInt("zoom", 2), object.optBoolean("skip_existing_chunks", true));
			}
		}
	}

	/** 1.20's SetNameFunction (the name is a text component, translated here). */
	public static class SetName extends LootFunction {
		final String json;

		public SetName(LootCondition[] conditions, String json) {
			super(conditions);
			this.json = json;
		}

		public ItemStack apply(ItemStack stack, EaglercraftRandom rand, LootContext context) {
			ITextComponent c = ITextComponent.Serializer.jsonToComponent(this.json);

			if (c != null) {
				stack.setStackDisplayName(c.getUnformattedText());
			}

			return stack;
		}

		public static class Serializer extends LootFunction.Serializer<SetName> {
			public Serializer() {
				super(new ResourceLocation("set_name"), SetName.class);
			}

			public void serialize(JSONObject object, SetName f) {
				object.put("name", new JSONObject(f.json));
			}

			public SetName deserialize(JSONObject object, LootCondition[] conditions) {
				Object n = object.get("name");
				return new SetName(conditions, n instanceof JSONObject ? n.toString() : JSONObject.quote(String.valueOf(n)));
			}
		}
	}

	/** 1.20's SetStewEffectFunction: one random effect of the list (instant effects in ticks, others in seconds). */
	public static class SetStewEffect extends LootFunction {
		final List<Potion> effects;
		final List<RandomValueRange> durations;

		public SetStewEffect(LootCondition[] conditions, List<Potion> effects, List<RandomValueRange> durations) {
			super(conditions);
			this.effects = effects;
			this.durations = durations;
		}

		public ItemStack apply(ItemStack stack, EaglercraftRandom rand, LootContext context) {
			if (this.effects.isEmpty()) {
				return stack;
			}

			int i = rand.nextInt(this.effects.size());
			Potion p = this.effects.get(i);
			int d = this.durations.get(i).generateInt(rand);

			if (!p.isInstant()) {
				d *= 20;
			}

			net.minecraft.item.ItemSuspiciousStew.addEffect(stack, p, d);
			return stack;
		}

		public static class Serializer extends LootFunction.Serializer<SetStewEffect> {
			public Serializer() {
				super(new ResourceLocation("set_stew_effect"), SetStewEffect.class);
			}

			public void serialize(JSONObject object, SetStewEffect f) {
				JSONArray a = new JSONArray();

				for (int i = 0; i < f.effects.size(); ++i) {
					JSONObject e = new JSONObject();
					e.put("type", Potion.REGISTRY.getNameForObject(f.effects.get(i)).getResourcePath());
					e.put("duration", (Object) JSONTypeProvider.serialize(f.durations.get(i)));
					a.put(e);
				}

				object.put("effects", a);
			}

			public SetStewEffect deserialize(JSONObject object, LootCondition[] conditions) {
				List<Potion> effects = new ArrayList<Potion>();
				List<RandomValueRange> durations = new ArrayList<RandomValueRange>();
				JSONArray a = object.getJSONArray("effects");

				for (int i = 0; i < a.length(); ++i) {
					JSONObject e = a.getJSONObject(i);
					Potion p = Potion.getPotionFromResourceLocation(e.getString("type"));

					if (p != null) {
						effects.add(p);
						durations.add((RandomValueRange) JSONTypeProvider.deserialize(e.get("duration"), RandomValueRange.class));
					}
				}

				return new SetStewEffect(conditions, effects, durations);
			}
		}
	}
}
