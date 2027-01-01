package net.minecraft.world.storage.loot;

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

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.command.AeroCommandSyntax;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentData;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemEnchantedBook;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.potion.PotionType;
import net.minecraft.potion.PotionUtils;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.AeroDataPacks;

/**
 * Aero Client (Minecraft 1.20 batch 18): 1.20's loot tables, predicates and item modifiers, as data packs write
 * them (1.20.1's format, with 1.20 item, block, entity and biome names). A pack's loot table takes the place of the
 * game's own one of that name (entities, chests, fishing, gameplay, and blocks broken by a player); its predicates
 * are used by /execute if predicate and selectors' predicate=, and its item modifiers by /item modify.
 */
public final class AeroLoot {
	private static final Logger LOGGER = LogManager.getLogger();
	private static final Set<String> WARNED = new HashSet<String>();

	private AeroLoot() {
	}

	/** What a loot table, condition or function is looked at with (1.20's LootContext and its parameters). */
	public static final class Ctx {
		public WorldServer world;
		public EaglercraftRandom rand;
		/** "this": the entity killed, opening the chest, breaking the block, or running the command. */
		public Entity thisEntity;
		public EntityPlayer killerPlayer;
		public Entity killer;
		public Entity directKiller;
		public DamageSource damage;
		public ItemStack tool = ItemStack.field_190927_a;
		public Vec3d origin;
		public IBlockState blockState;
		public TileEntity blockEntity;
		public float luck;
		/** The explosion's radius, or 0 (none). */
		public float explosionRadius;
		public LootContext legacy;
		final Set<String> visiting = new HashSet<String>();

		public Ctx(WorldServer world, EaglercraftRandom rand) {
			this.world = world;
			this.rand = rand;
		}

		public static Ctx fromLegacy(LootContext c, EaglercraftRandom rand) {
			Ctx x = new Ctx(c.aeroWorld(), rand);
			x.legacy = c;
			x.thisEntity = c.getLootedEntity();
			x.killerPlayer = c.getKillerPlayer() instanceof EntityPlayer ? (EntityPlayer) c.getKillerPlayer() : null;
			x.killer = c.getKiller();
			x.damage = c.aeroDamageSource();
			x.directKiller = x.damage == null ? null : x.damage.getSourceOfDamage();
			x.luck = c.getLuck();

			if (c.aeroOrigin != null) {
				x.origin = new Vec3d(c.aeroOrigin.getX() + 0.5D, c.aeroOrigin.getY() + 0.5D, c.aeroOrigin.getZ() + 0.5D);
			} else if (x.thisEntity != null) {
				x.origin = x.thisEntity.getPositionVector();
			}

			if (x.killer instanceof EntityLivingBase) {
				x.tool = ((EntityLivingBase) x.killer).getHeldItemMainhand();
			}

			return x;
		}

		/** An entity by 1.20's name for it in loot ("this", "killer", "direct_killer", "killer_player"). */
		@Nullable
		Entity entity(String which) {
			switch (which == null ? "this" : which) {
			case "killer":
				return this.killer;
			case "direct_killer":
				return this.directKiller;
			case "killer_player":
			case "last_damage_player":
				return this.killerPlayer;
			default:
				return this.thisEntity;
			}
		}
	}

	/** A loot table from a data pack, standing in for the game's own one of that name. */
	public static class PackTable extends LootTable {
		public final ResourceLocation id;
		final JSONObject json;

		public PackTable(ResourceLocation id, JSONObject json) {
			super(new LootPool[0]);
			this.id = id;
			this.json = json;
		}

		public List<ItemStack> generateLootForPools(EaglercraftRandom rand, LootContext context) {
			return generate(this.json, Ctx.fromLegacy(context, rand));
		}

		public void fillInventory(IInventory inventory, EaglercraftRandom rand, LootContext context) {
			fill(inventory, this.generateLootForPools(rand, context), rand);
		}
	}

	// ---------------------------------------------------------------- which table

	/** 1.12's names of loot tables 1.20 calls something else. */
	private static final String[][] RENAMED = { { "entities/zombie_pigman", "entities/zombified_piglin" },
			{ "entities/villager_golem", "entities/iron_golem" }, { "entities/snowman", "entities/snow_golem" },
			{ "entities/evocation_illager", "entities/evoker" }, { "entities/vindication_illager", "entities/vindicator" },
			{ "entities/mushroom_cow", "entities/mooshroom" }, { "entities/illusion_illager", "entities/illusioner" },
			{ "chests/village_blacksmith", "chests/village/village_weaponsmith" } };

	public static ResourceLocation modernId(ResourceLocation id) {
		if (id.getResourceDomain().equals("minecraft")) {
			for (String[] r : RENAMED) {
				if (r[0].equals(id.getResourcePath())) {
					return new ResourceLocation(r[1]);
				}
			}
		}

		return id;
	}

	/** A data pack's loot table for this name (1.12's or 1.20's), or null. */
	@Nullable
	public static JSONObject packTable(ResourceLocation id) {
		AeroDataPacks packs = AeroDataPacks.current();

		if (packs == null) {
			return null;
		}

		JSONObject j = packs.json("loot_tables", id);
		return j != null ? j : packs.json("loot_tables", modernId(id));
	}

	// ---------------------------------------------------------------- tables

	/** 1.20's LootTable.getRandomItems: every pool, then the table's functions, big stacks split. */
	public static List<ItemStack> generate(JSONObject table, Ctx c) {
		List<ItemStack> raw = new ArrayList<ItemStack>();
		JSONArray pools = table.optJSONArray("pools");

		for (int i = 0; pools != null && i < pools.length(); ++i) {
			JSONObject pool = pools.getJSONObject(i);

			if (!conditions(pool.optJSONArray("conditions"), c)) {
				continue;
			}

			int rolls = intValue(pool.opt("rolls"), c, 1) + MathHelper.floor(floatValue(pool.opt("bonus_rolls"), c, 0.0F) * c.luck);

			for (int r = 0; r < rolls; ++r) {
				for (ItemStack s : roll(pool.optJSONArray("entries"), c)) {
					raw.addAll(apply(pool.optJSONArray("functions"), s, c));
				}
			}
		}

		List<ItemStack> out = new ArrayList<ItemStack>();

		for (ItemStack s : raw) {
			for (ItemStack t : apply(table.optJSONArray("functions"), s, c)) {
				// (1.20's stack splitter)
				while (t.func_190916_E() > t.getMaxStackSize()) {
					ItemStack part = t.copy();
					part.func_190920_e(t.getMaxStackSize());
					out.add(part);
					t.func_190918_g(t.getMaxStackSize());
				}

				if (!t.func_190926_b()) {
					out.add(t);
				}
			}
		}

		return out;
	}

	/** A choice in a pool: an entry (or one item of an expanded tag) and its weight. */
	private static final class Choice {
		final JSONObject entry;
		final String item;
		final int weight;

		Choice(JSONObject entry, String item, int weight) {
			this.entry = entry;
			this.item = item;
			this.weight = weight;
		}
	}

	/** One roll of a pool: the weighted pick among the entries that pass (1.20's LootPool.addRandomItem). */
	private static List<ItemStack> roll(@Nullable JSONArray entries, Ctx c) {
		List<Choice> choices = new ArrayList<Choice>();

		for (int i = 0; entries != null && i < entries.length(); ++i) {
			expand(entries.getJSONObject(i), c, choices);
		}

		if (choices.isEmpty()) {
			return Collections.emptyList();
		}

		Choice pick = choices.get(0);

		if (choices.size() > 1) {
			int total = 0;

			for (Choice ch : choices) {
				total += ch.weight;
			}

			int j = c.rand.nextInt(total);

			for (Choice ch : choices) {
				j -= ch.weight;

				if (j < 0) {
					pick = ch;
					break;
				}
			}
		}

		List<ItemStack> made = create(pick, c);
		List<ItemStack> out = new ArrayList<ItemStack>();

		for (ItemStack s : made) {
			out.addAll(apply(pick.entry.optJSONArray("functions"), s, c));
		}

		return out;
	}

	private static String type(JSONObject j, String key) {
		String t = j.optString(key, "");
		return t.startsWith("minecraft:") ? t.substring(10) : t;
	}

	/** Adds an entry's choices; false if its conditions fail (for alternatives and sequences). */
	private static boolean expand(JSONObject e, Ctx c, List<Choice> out) {
		if (!conditions(e.optJSONArray("conditions"), c)) {
			return false;
		}

		String t = type(e, "type");
		JSONArray children = e.optJSONArray("children");

		switch (t) {
		case "alternatives":
			for (int i = 0; children != null && i < children.length(); ++i) {
				if (expand(children.getJSONObject(i), c, out)) {
					return true;
				}
			}

			return false;
		case "sequence":
			for (int i = 0; children != null && i < children.length(); ++i) {
				if (!expand(children.getJSONObject(i), c, out)) {
					return false;
				}
			}

			return true;
		case "group":
			for (int i = 0; children != null && i < children.length(); ++i) {
				expand(children.getJSONObject(i), c, out);
			}

			return true;
		default:
			int weight = Math.max(MathHelper.floor(e.optInt("weight", 1) + e.optInt("quality", 0) * c.luck), 0);

			if (t.equals("tag") && e.optBoolean("expand", false)) {
				List<String> items = AeroCommandSyntax.itemTag(e.optString("name"));

				for (String it : items == null ? Collections.<String>emptyList() : items) {
					if (weight > 0) {
						out.add(new Choice(e, it, weight));
					}
				}
			} else if (weight > 0) {
				out.add(new Choice(e, null, weight));
			}

			return true;
		}
	}

	/** What a chosen entry makes, before its functions. */
	private static List<ItemStack> create(Choice ch, Ctx c) {
		JSONObject e = ch.entry;
		List<ItemStack> out = new ArrayList<ItemStack>();

		switch (type(e, "type")) {
		case "item": {
			ItemStack s = item(e.optString("name"));

			if (!s.func_190926_b()) {
				out.add(s);
			}

			break;
		}
		case "tag":
			if (ch.item != null) {
				ItemStack s = item(ch.item);

				if (!s.func_190926_b()) {
					out.add(s);
				}
			} else {
				List<String> items = AeroCommandSyntax.itemTag(e.optString("name"));

				for (String it : items == null ? Collections.<String>emptyList() : items) {
					ItemStack s = item(it);

					if (!s.func_190926_b()) {
						out.add(s);
					}
				}
			}

			break;
		case "loot_table": {
			Object v = e.has("value") ? e.get("value") : e.opt("name");

			if (v instanceof JSONObject) {
				out.addAll(generate((JSONObject) v, c));
			} else if (v != null) {
				out.addAll(table(new ResourceLocation(v.toString()), c));
			}

			break;
		}
		default:
			// empty, dynamic (a block entity's contents: they drop by themselves here)
			break;
		}

		return out;
	}

	/** Another table by name (a pack's, or the game's own), for loot_table entries. */
	public static List<ItemStack> table(ResourceLocation id, Ctx c) {
		String key = "table:" + id;

		if (!c.visiting.add(key)) {
			return Collections.emptyList();
		}

		try {
			JSONObject j = packTable(id);

			if (j != null) {
				return generate(j, c);
			}

			LootTable t = c.world.getLootTableManager().getLootTableFromLocation(id);
			return t.generateLootForPools(c.rand, legacy(c));
		} finally {
			c.visiting.remove(key);
		}
	}

	private static LootContext legacy(Ctx c) {
		if (c.legacy != null) {
			return c.legacy;
		}

		LootContext.Builder b = new LootContext.Builder(c.world).withLuck(c.luck);

		if (c.thisEntity != null) {
			b.withLootedEntity(c.thisEntity);
		}

		if (c.killerPlayer != null) {
			b.withPlayer(c.killerPlayer);
		}

		if (c.damage != null) {
			b.withDamageSource(c.damage);
		}

		LootContext l = b.build();

		if (c.origin != null) {
			l.aeroOrigin = new BlockPos(c.origin);
		}

		return c.legacy = l;
	}

	/** A 1.20 item name as an item here (empty if this game has no such item: said once in the log). */
	static ItemStack item(String name) {
		if (name == null || name.isEmpty() || name.equals("minecraft:air") || name.equals("air")) {
			return ItemStack.field_190927_a;
		}

		try {
			return AeroCommandSyntax.itemStack(name, 1);
		} catch (Throwable t) {
			if (WARNED.add(name)) {
				LOGGER.warn("A data pack names an item this version doesn't have: {}", name);
			}

			return ItemStack.field_190927_a;
		}
	}

	/** Puts a table's items into a chest's random free slots, splitting some stacks (1.20's LootTable.fill). */
	public static void fill(IInventory inv, List<ItemStack> items, EaglercraftRandom rand) {
		List<Integer> slots = new ArrayList<Integer>();

		for (int i = 0; i < inv.getSizeInventory(); ++i) {
			if (inv.getStackInSlot(i).func_190926_b()) {
				slots.add(Integer.valueOf(i));
			}
		}

		Collections.shuffle(slots, new java.util.Random(rand.nextLong()));
		List<ItemStack> list = new ArrayList<ItemStack>();
		List<ItemStack> big = new ArrayList<ItemStack>();

		for (ItemStack s : items) {
			if (s.func_190926_b()) {
				continue;
			}

			if (s.func_190916_E() > 1) {
				big.add(s);
			} else {
				list.add(s);
			}
		}

		while (slots.size() - list.size() - big.size() > 0 && !big.isEmpty()) {
			ItemStack s = big.remove(MathHelper.getInt(rand, 0, big.size() - 1));
			int half = MathHelper.getInt(rand, 1, s.func_190916_E() / 2);
			ItemStack part = s.splitStack(half);

			if (s.func_190916_E() > 1 && rand.nextBoolean()) {
				big.add(s);
			} else {
				list.add(s);
			}

			if (part.func_190916_E() > 1 && rand.nextBoolean()) {
				big.add(part);
			} else {
				list.add(part);
			}
		}

		list.addAll(big);
		Collections.shuffle(list, new java.util.Random(rand.nextLong()));

		for (ItemStack s : list) {
			if (slots.isEmpty()) {
				LOGGER.warn("Tried to overfill a container");
				return;
			}

			inv.setInventorySlotContents(slots.remove(slots.size() - 1).intValue(), s);
		}
	}

	// ---------------------------------------------------------------- blocks

	private static Map<Block, List<Object[]>> blockNames;
	private static int blockNamesGeneration = -1;

	/** The 1.20 name of a block state here ("granite" for stone variant=granite). */
	public static String blockName(IBlockState state) {
		synchronized (AeroLoot.class) {
			if (blockNames == null) {
				blockNames = new HashMap<Block, List<Object[]>>();

				try {
					String text = net.lax1dude.eaglercraft.EagRuntime.getResourceString("/assets/minecraft/aero/flattening.json");
					JSONObject j = text == null ? new JSONObject() : new JSONObject(text);

					for (String k : j.keySet()) {
						JSONArray a = j.getJSONArray(k);
						Block b = Block.REGISTRY.getObject(new ResourceLocation(a.getString(0)));
						List<Object[]> l = blockNames.get(b);

						if (l == null) {
							blockNames.put(b, l = new ArrayList<Object[]>());
						}

						l.add(new Object[] { k, a.getJSONObject(1) });
					}
				} catch (Throwable t) {
					LOGGER.warn("Couldn't read the block names table: {}", t.toString());
				}
			}
		}

		List<Object[]> l = blockNames.get(state.getBlock());

		if (l != null) {
			Object[] best = null;
			int bestCount = -1;

			for (Object[] e : l) {
				JSONObject p = (JSONObject) e[1];

				if (matches(state, p) && p.length() > bestCount) {
					best = e;
					bestCount = p.length();
				}
			}

			if (best != null) {
				return "minecraft:" + best[0];
			}
		}

		return String.valueOf(Block.REGISTRY.getNameForObject(state.getBlock()));
	}

	@SuppressWarnings({ "rawtypes", "unchecked" })
	private static boolean matches(IBlockState state, JSONObject props) {
		for (String k : props.keySet()) {
			boolean found = false;

			for (IProperty p : state.getPropertyNames()) {
				if (p.getName().equals(k)) {
					found = true;

					if (!p.getName(state.getValue(p)).equals(props.getString(k))) {
						return false;
					}
				}
			}

			if (!found) {
				return false;
			}
		}

		return true;
	}

	/**
	 * What a block broken by a player drops by a data pack's loot table (blocks/<1.20 name>), or null if no pack has
	 * one for it (then it drops as usual).
	 */
	@Nullable
	public static List<ItemStack> blockDrops(WorldServer world, @Nullable Entity breaker, BlockPos pos, IBlockState state,
			@Nullable TileEntity te, ItemStack tool) {
		return blockDrops(world, breaker, pos, state, te, tool, 0.0F);
	}

	/** While set, blocks drop nothing by themselves (a data pack's table is dropping for them). */
	public static boolean suppressDrops;

	/** The same for a block an explosion destroys (radius: the explosion's size if drops decay, otherwise 0). */
	@Nullable
	public static List<ItemStack> blockDrops(WorldServer world, @Nullable Entity breaker, BlockPos pos, IBlockState state,
			@Nullable TileEntity te, ItemStack tool, float explosionRadius) {
		AeroDataPacks packs = AeroDataPacks.current();

		if (packs == null || packs.all("loot_tables", ".json").isEmpty()) {
			return null;
		}

		ResourceLocation name = new ResourceLocation(blockName(state));
		JSONObject j = packs.json("loot_tables", new ResourceLocation(name.getResourceDomain(), "blocks/" + name.getResourcePath()));

		if (j == null) {
			return null;
		}

		Ctx c = new Ctx(world, world.rand);
		c.thisEntity = breaker;
		c.tool = tool == null ? ItemStack.field_190927_a : tool;
		c.origin = new Vec3d(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
		c.blockState = state;
		c.blockEntity = te;
		c.luck = breaker instanceof EntityPlayer ? ((EntityPlayer) breaker).getLuck() : 0.0F;
		c.explosionRadius = explosionRadius;
		return generate(j, c);
	}

	// ---------------------------------------------------------------- numbers

	static float floatValue(@Nullable Object v, Ctx c, float def) {
		if (v == null) {
			return def;
		}

		if (v instanceof Number) {
			return ((Number) v).floatValue();
		}

		if (!(v instanceof JSONObject)) {
			return def;
		}

		JSONObject j = (JSONObject) v;
		String t = type(j, "type");

		if (t.isEmpty()) {
			t = j.has("n") ? "binomial" : j.has("min") || j.has("max") ? "uniform" : "constant";
		}

		switch (t) {
		case "constant":
			return (float) j.optDouble("value", def);
		case "uniform": {
			float min = floatValue(j.opt("min"), c, 0.0F), max = floatValue(j.opt("max"), c, 1.0F);
			return min >= max ? min : c.rand.nextFloat() * (max - min) + min;
		}
		case "binomial":
			return intValue(v, c, 0);
		case "score":
			return score(j, c) * (float) j.optDouble("scale", 1.0D);
		default:
			return def;
		}
	}

	static int intValue(@Nullable Object v, Ctx c, int def) {
		if (v == null) {
			return def;
		}

		if (v instanceof Number) {
			return Math.round(((Number) v).floatValue());
		}

		if (!(v instanceof JSONObject)) {
			return def;
		}

		JSONObject j = (JSONObject) v;
		String t = type(j, "type");

		if (t.isEmpty()) {
			t = j.has("n") ? "binomial" : j.has("min") || j.has("max") ? "uniform" : "constant";
		}

		switch (t) {
		case "uniform": {
			int min = intValue(j.opt("min"), c, 0), max = intValue(j.opt("max"), c, 1);
			return min >= max ? min : c.rand.nextInt(max - min + 1) + min;
		}
		case "binomial": {
			int n = intValue(j.opt("n"), c, 0), k = 0;
			float p = floatValue(j.opt("p"), c, 0.5F);

			for (int i = 0; i < n; ++i) {
				if (c.rand.nextFloat() < p) {
					++k;
				}
			}

			return k;
		}
		default:
			return Math.round(floatValue(v, c, def));
		}
	}

	private static int score(JSONObject j, Ctx c) {
		Object target = j.opt("target");
		String name = null;

		if (target instanceof JSONObject) {
			JSONObject t = (JSONObject) target;

			if (type(t, "type").equals("fixed")) {
				name = t.optString("name");
			} else {
				Entity e = c.entity(t.optString("target", "this"));
				name = e == null ? null : e instanceof EntityPlayer ? e.getName() : e.getCachedUniqueIdString();
			}
		} else if (target != null) {
			Entity e = c.entity(target.toString());
			name = e == null ? null : e instanceof EntityPlayer ? e.getName() : e.getCachedUniqueIdString();
		}

		Scoreboard sb = c.world.getScoreboard();
		ScoreObjective o = sb.getObjective(j.optString("score"));

		if (name == null || o == null || !sb.entityHasObjective(name, o)) {
			return 0;
		}

		return sb.getOrCreateScore(name, o).getScorePoints();
	}

	/** 1.20's ranges: a number (exactly), or {min, max} (either can be left out, and be number providers). */
	static boolean inRange(@Nullable Object r, double v, Ctx c) {
		if (r == null) {
			return true;
		}

		if (r instanceof Number) {
			return v == ((Number) r).doubleValue();
		}

		if (r instanceof JSONObject) {
			JSONObject j = (JSONObject) r;

			if (j.has("min") && v < floatValue(j.get("min"), c, Float.NEGATIVE_INFINITY)) {
				return false;
			}

			if (j.has("max") && v > floatValue(j.get("max"), c, Float.POSITIVE_INFINITY)) {
				return false;
			}
		}

		return true;
	}

	// ---------------------------------------------------------------- conditions

	static boolean conditions(@Nullable JSONArray a, Ctx c) {
		for (int i = 0; a != null && i < a.length(); ++i) {
			if (!condition(a.getJSONObject(i), c)) {
				return false;
			}
		}

		return true;
	}

	static int enchantmentLevel(String id, ItemStack stack) {
		Enchantment e = Enchantment.getEnchantmentByLocation(id);
		return e == null || stack.func_190926_b() ? 0 : EnchantmentHelper.getEnchantmentLevel(e, stack);
	}

	private static int looting(Ctx c) {
		return c.killer instanceof EntityLivingBase ? EnchantmentHelper.getLootingModifier((EntityLivingBase) c.killer) : 0;
	}

	/** One 1.20 loot condition (also a predicate file's contents). */
	public static boolean condition(JSONObject j, Ctx c) {
		String t = type(j, "condition");

		switch (t) {
		case "random_chance":
			return c.rand.nextFloat() < floatValue(j.opt("chance"), c, 0.0F);
		case "random_chance_with_looting":
			return c.rand.nextFloat() < (float) j.optDouble("chance", 0.0D) + looting(c) * (float) j.optDouble("looting_multiplier", 0.0D);
		case "killed_by_player":
			return c.killerPlayer != null;
		case "inverted":
			return !condition(j.getJSONObject("term"), c);
		case "alternative":
		case "any_of": {
			JSONArray a = j.optJSONArray("terms");

			for (int i = 0; a != null && i < a.length(); ++i) {
				if (condition(a.getJSONObject(i), c)) {
					return true;
				}
			}

			return false;
		}
		case "all_of":
			return conditions(j.optJSONArray("terms"), c);
		case "survives_explosion":
			return c.explosionRadius <= 0.0F || c.rand.nextFloat() <= 1.0F / c.explosionRadius;
		case "table_bonus": {
			JSONArray chances = j.optJSONArray("chances");

			if (chances == null || chances.length() == 0) {
				return false;
			}

			int level = enchantmentLevel(j.optString("enchantment"), c.tool);
			return c.rand.nextFloat() < (float) chances.getDouble(Math.min(level, chances.length() - 1));
		}
		case "match_tool":
			return !c.tool.func_190926_b() && itemMatches(j.optJSONObject("predicate"), c.tool, c);
		case "entity_properties": {
			Entity e = c.entity(j.optString("entity", "this"));
			return entityMatches(j.optJSONObject("predicate"), e, c);
		}
		case "entity_scores": {
			Entity e = c.entity(j.optString("entity", "this"));

			if (e == null) {
				return false;
			}

			JSONObject scores = j.optJSONObject("scores");
			Scoreboard sb = c.world.getScoreboard();
			String name = e instanceof EntityPlayer ? e.getName() : e.getCachedUniqueIdString();

			for (String k : scores == null ? Collections.<String>emptySet() : scores.keySet()) {
				ScoreObjective o = sb.getObjective(k);

				if (o == null || !sb.entityHasObjective(name, o) || !inRange(scores.get(k), sb.getOrCreateScore(name, o).getScorePoints(), c)) {
					return false;
				}
			}

			return true;
		}
		case "block_state_property":
			return c.blockState != null && blockMatches(j.optString("block"), j.optJSONObject("properties"), c.blockState);
		case "location_check": {
			if (c.origin == null) {
				return false;
			}

			Vec3d p = c.origin.addVector(j.optInt("offsetX", 0), j.optInt("offsetY", 0), j.optInt("offsetZ", 0));
			return locationMatches(j.optJSONObject("predicate"), p, c);
		}
		case "weather_check":
			return (!j.has("raining") || c.world.isRaining() == j.getBoolean("raining"))
					&& (!j.has("thundering") || c.world.isThundering() == j.getBoolean("thundering"));
		case "time_check": {
			long time = c.world.getWorldTime();

			if (j.has("period")) {
				time %= j.getLong("period");
			}

			return inRange(j.opt("value"), time, c);
		}
		case "value_check":
			return inRange(j.opt("range"), intValue(j.opt("value"), c, 0), c);
		case "damage_source_properties":
			return c.damage != null && damageMatches(j.optJSONObject("predicate"), c.damage, c);
		case "reference":
			return predicate(new ResourceLocation(j.optString("name")), c);
		default:
			if (WARNED.add("condition " + t)) {
				LOGGER.warn("Unknown loot condition {} (it fails)", t);
			}

			return false;
		}
	}

	/** A data pack's predicate (an object, or an array: all of them), by name; false if there's none. */
	public static boolean predicate(ResourceLocation id, Ctx c) {
		AeroDataPacks packs = AeroDataPacks.current();
		byte[] b = packs == null ? null : packs.get("predicates", id, ".json");

		if (b == null) {
			return false;
		}

		String key = "predicate:" + id;

		if (!c.visiting.add(key)) {
			return false;
		}

		try {
			Object j = new org.json.JSONTokener(new String(b, java.nio.charset.StandardCharsets.UTF_8)).nextValue();

			if (j instanceof JSONArray) {
				return conditions((JSONArray) j, c);
			}

			return j instanceof JSONObject && condition((JSONObject) j, c);
		} catch (Throwable t) {
			LOGGER.error("Couldn't read predicate {}: {}", id, t.toString());
			return false;
		} finally {
			c.visiting.remove(key);
		}
	}

	public static boolean hasPredicate(ResourceLocation id) {
		AeroDataPacks packs = AeroDataPacks.current();
		return packs != null && packs.get("predicates", id, ".json") != null;
	}

	// ---------------------------------------------------------------- predicates of things

	/** 1.20's ItemPredicate. */
	public static boolean itemMatches(@Nullable JSONObject p, ItemStack s, Ctx c) {
		if (p == null) {
			return true;
		}

		if (s.func_190926_b()) {
			return false;
		}

		try {
			if (p.has("items")) {
				boolean any = false;
				JSONArray a = p.optJSONArray("items");

				if (a == null) {
					a = new JSONArray().put(p.getString("items"));
				}

				for (int i = 0; i < a.length() && !any; ++i) {
					String n = a.getString(i);
					any = n.startsWith("#") ? tagHas(n, s) : AeroCommandSyntax.itemPredicate(n).test(s);
				}

				if (!any) {
					return false;
				}
			}

			if (p.has("tag") && !tagHas("#" + p.getString("tag"), s)) {
				return false;
			}

			if (p.has("item") && !AeroCommandSyntax.itemPredicate(p.getString("item")).test(s)) {
				return false;
			}
		} catch (Throwable t) {
			return false;
		}

		if (!inRange(p.opt("count"), s.func_190916_E(), c)) {
			return false;
		}

		if (p.has("durability") && (!s.isItemStackDamageable() || !inRange(p.get("durability"), s.getMaxDamage() - s.getItemDamage(), c))) {
			return false;
		}

		for (String key : new String[] { "enchantments", "stored_enchantments" }) {
			JSONArray a = p.optJSONArray(key);

			for (int i = 0; a != null && i < a.length(); ++i) {
				JSONObject e = a.getJSONObject(i);
				Map<Enchantment, Integer> has = key.equals("enchantments") ? EnchantmentHelper.getEnchantments(s) : stored(s);

				if (e.has("enchantment")) {
					Enchantment en = Enchantment.getEnchantmentByLocation(e.getString("enchantment"));
					Integer lv = en == null ? null : has.get(en);

					if (lv == null || !inRange(e.opt("levels"), lv.intValue(), c)) {
						return false;
					}
				} else {
					boolean any = false;

					for (Integer lv : has.values()) {
						any |= inRange(e.opt("levels"), lv.intValue(), c);
					}

					if (!any) {
						return false;
					}
				}
			}
		}

		if (p.has("potion")) {
			String want = p.getString("potion");
			ResourceLocation have = PotionType.REGISTRY.getNameForObject(PotionUtils.getPotionFromItem(s));

			if (have == null || !have.equals(new ResourceLocation(want))) {
				return false;
			}
		}

		if (p.has("nbt")) {
			try {
				NBTTagCompound want = AeroCommandSyntax.upgradeItemTag(s, AeroCommandSyntax.parseNbt(p.getString("nbt")));

				if (!s.hasTagCompound() || !NBTUtil.areNBTEquals(want, s.getTagCompound(), true)) {
					return false;
				}
			} catch (Throwable t) {
				return false;
			}
		}

		return true;
	}

	private static Map<Enchantment, Integer> stored(ItemStack s) {
		Map<Enchantment, Integer> m = new HashMap<Enchantment, Integer>();
		NBTTagList l = ItemEnchantedBook.getEnchantments(s);

		for (int i = 0; i < l.tagCount(); ++i) {
			Enchantment e = Enchantment.getEnchantmentByID(l.getCompoundTagAt(i).getShort("id"));

			if (e != null) {
				m.put(e, Integer.valueOf(l.getCompoundTagAt(i).getShort("lvl")));
			}
		}

		return m;
	}

	private static boolean tagHas(String tag, ItemStack s) {
		try {
			return AeroCommandSyntax.itemPredicate(tag).test(s);
		} catch (Throwable t) {
			return false;
		}
	}

	/** A 1.20 block name (or #tag) with 1.20 properties (exact values or {min, max}) against a block state here. */
	@SuppressWarnings({ "rawtypes", "unchecked" })
	static boolean blockMatches(String block, @Nullable JSONObject props, IBlockState state) {
		StringBuilder exact = new StringBuilder();
		Map<String, JSONObject> ranges = new HashMap<String, JSONObject>();

		for (String k : props == null ? Collections.<String>emptySet() : props.keySet()) {
			Object v = props.get(k);

			if (v instanceof JSONObject) {
				ranges.put(k, (JSONObject) v);
			} else {
				exact.append(exact.length() == 0 ? "" : ",").append(k).append('=').append(v);
			}
		}

		try {
			String word = block + (exact.length() > 0 ? "[" + exact + "]" : "");

			if (!AeroCommandSyntax.blockPredicate(word).test(state, null)) {
				return false;
			}
		} catch (Throwable t) {
			return false;
		}

		for (Map.Entry<String, JSONObject> r : ranges.entrySet()) {
			for (IProperty p : state.getPropertyNames()) {
				if (p.getName().equals(r.getKey())) {
					try {
						int v = Integer.parseInt(p.getName(state.getValue(p)));
						JSONObject j = r.getValue();

						if (j.has("min") && v < j.getInt("min") || j.has("max") && v > j.getInt("max")) {
							return false;
						}
					} catch (NumberFormatException e) {
						return false;
					}
				}
			}
		}

		return true;
	}

	/** 1.20's LocationPredicate. */
	public static boolean locationMatches(@Nullable JSONObject p, Vec3d pos, Ctx c) {
		if (p == null) {
			return true;
		}

		WorldServer w = c.world;
		BlockPos bp = new BlockPos(pos);
		JSONObject position = p.optJSONObject("position");

		if (position != null && !(inRange(position.opt("x"), pos.xCoord, c) && inRange(position.opt("y"), pos.yCoord, c)
				&& inRange(position.opt("z"), pos.zCoord, c))) {
			return false;
		}

		if (p.has("dimension")) {
			String d = p.getString("dimension");
			d = d.startsWith("minecraft:") ? d.substring(10) : d;
			int dim = d.equals("the_nether") ? -1 : d.equals("the_end") ? 1 : d.equals("overworld") ? 0 : 99;

			if (w.provider.getDimensionType().getId() != dim) {
				return false;
			}
		}

		if (p.has("biome")) {
			String b = p.getString("biome");
			boolean ok;

			if (b.startsWith("#")) {
				List<String> l = AeroCommandSyntax.biomeTag(b);
				ok = false;

				for (String n : l == null ? Collections.<String>emptyList() : l) {
					ok |= AeroCommandSyntax.biome(n) == w.getBiome(bp);
				}
			} else {
				ok = AeroCommandSyntax.biome(b) == w.getBiome(bp);
			}

			if (!ok) {
				return false;
			}
		}

		if (p.has("light")) {
			JSONObject l = p.optJSONObject("light");

			if (l != null && !inRange(l.opt("light"), w.getLightFromNeighbors(bp), c)) {
				return false;
			}
		}

		if (p.has("block")) {
			JSONObject b = p.getJSONObject("block");
			IBlockState st = w.getBlockState(bp);
			boolean ok = true;

			if (b.has("blocks")) {
				ok = false;
				JSONArray a = b.getJSONArray("blocks");

				for (int i = 0; i < a.length() && !ok; ++i) {
					ok = blockMatches(a.getString(i), b.optJSONObject("state"), st);
				}
			} else if (b.has("tag")) {
				ok = blockMatches("#" + b.getString("tag"), b.optJSONObject("state"), st);
			} else if (b.has("block")) {
				ok = blockMatches(b.getString("block"), b.optJSONObject("state"), st);
			}

			if (ok && b.has("nbt")) {
				TileEntity te = w.getTileEntity(bp);

				try {
					ok = te != null && NBTUtil.areNBTEquals(AeroCommandSyntax.parseNbt(b.getString("nbt")), te.writeToNBT(new NBTTagCompound()), true);
				} catch (Throwable t) {
					ok = false;
				}
			}

			if (!ok) {
				return false;
			}
		}

		if (p.has("fluid")) {
			JSONObject f = p.getJSONObject("fluid");
			net.minecraft.block.material.Material m = w.getBlockState(bp).getMaterial();
			String want = f.optString("fluid", "");

			if (f.has("fluids") && f.getJSONArray("fluids").length() > 0) {
				want = f.getJSONArray("fluids").getString(0);
			} else if (f.has("tag")) {
				want = f.getString("tag");
			}

			want = want.startsWith("minecraft:") ? want.substring(10) : want;

			if (want.contains("water") && m != net.minecraft.block.material.Material.WATER
					|| want.contains("lava") && m != net.minecraft.block.material.Material.LAVA) {
				return false;
			}
		}

		if (p.has("smokey")) {
			boolean smoke = false;

			for (int i = 1; i <= 5 && !smoke; ++i) {
				smoke = w.getBlockState(bp.down(i)).getBlock() instanceof net.minecraft.block.BlockCampfire;
			}

			if (smoke != p.getBoolean("smokey")) {
				return false;
			}
		}

		if (p.has("structure") && WARNED.add("structure predicate")) {
			LOGGER.warn("Location predicates with a structure aren't checked in this version");
		}

		return true;
	}

	/** 1.20's EntityPredicate. */
	public static boolean entityMatches(@Nullable JSONObject p, @Nullable Entity e, Ctx c) {
		if (p == null) {
			return true;
		}

		if (e == null) {
			return false;
		}

		if (p.has("type")) {
			String t = p.getString("type");
			String have = modernEntity(EntityList.func_191301_a(e));

			if (e instanceof EntityPlayer) {
				have = "minecraft:player";
			}

			if (t.startsWith("#")) {
				List<String> l = AeroCommandSyntax.entityTag(t);
				boolean ok = false;

				for (String n : l == null ? Collections.<String>emptyList() : l) {
					ok |= new ResourceLocation(n).toString().equals(have);
				}

				if (!ok) {
					return false;
				}
			} else if (!new ResourceLocation(t).toString().equals(have)) {
				return false;
			}
		}

		if (p.has("distance") && c.origin != null) {
			JSONObject d = p.getJSONObject("distance");
			Vec3d q = e.getPositionVector();
			double dx = q.xCoord - c.origin.xCoord, dy = q.yCoord - c.origin.yCoord, dz = q.zCoord - c.origin.zCoord;

			if (!inRange(d.opt("x"), Math.abs(dx), c) || !inRange(d.opt("y"), Math.abs(dy), c) || !inRange(d.opt("z"), Math.abs(dz), c)
					|| !inRange(d.opt("horizontal"), Math.sqrt(dx * dx + dz * dz), c)
					|| !inRange(d.opt("absolute"), Math.sqrt(dx * dx + dy * dy + dz * dz), c)) {
				return false;
			}
		}

		if (p.has("location") && !locationMatches(p.getJSONObject("location"), e.getPositionVector(), c)) {
			return false;
		}

		if (p.has("stepping_on") && !locationMatches(p.getJSONObject("stepping_on"), e.getPositionVector().addVector(0.0D, -0.5D, 0.0D), c)) {
			return false;
		}

		if (p.has("flags")) {
			JSONObject f = p.getJSONObject("flags");

			if (f.has("is_on_fire") && e.isBurning() != f.getBoolean("is_on_fire")
					|| f.has("is_sneaking") && e.isSneaking() != f.getBoolean("is_sneaking")
					|| f.has("is_sprinting") && e.isSprinting() != f.getBoolean("is_sprinting")
					|| f.has("is_swimming") && e.isInWater() != f.getBoolean("is_swimming")
					|| f.has("is_baby") && (e instanceof EntityAgeable ? ((EntityAgeable) e).isChild()
							: e instanceof EntityLivingBase && ((EntityLivingBase) e).isChild()) != f.getBoolean("is_baby")) {
				return false;
			}
		}

		if (p.has("equipment")) {
			if (!(e instanceof EntityLivingBase)) {
				return false;
			}

			JSONObject q = p.getJSONObject("equipment");
			String[] keys = { "mainhand", "offhand", "head", "chest", "legs", "feet" };
			EntityEquipmentSlot[] slots = { EntityEquipmentSlot.MAINHAND, EntityEquipmentSlot.OFFHAND, EntityEquipmentSlot.HEAD,
					EntityEquipmentSlot.CHEST, EntityEquipmentSlot.LEGS, EntityEquipmentSlot.FEET };

			for (int i = 0; i < keys.length; ++i) {
				if (q.has(keys[i]) && !itemMatches(q.getJSONObject(keys[i]), ((EntityLivingBase) e).getItemStackFromSlot(slots[i]), c)) {
					return false;
				}
			}
		}

		if (p.has("effects")) {
			if (!(e instanceof EntityLivingBase)) {
				return false;
			}

			JSONObject q = p.getJSONObject("effects");

			for (String k : q.keySet()) {
				Potion pot = Potion.getPotionFromResourceLocation(k);
				PotionEffect pe = pot == null ? null : ((EntityLivingBase) e).getActivePotionEffect(pot);
				JSONObject r = q.optJSONObject(k);

				if (pe == null || r != null && (!inRange(r.opt("amplifier"), pe.getAmplifier(), c) || !inRange(r.opt("duration"), pe.getDuration(), c))) {
					return false;
				}
			}
		}

		if (p.has("nbt")) {
			try {
				NBTTagCompound want = AeroCommandSyntax.parseNbt(p.getString("nbt"));
				NBTTagCompound have = e.writeToNBT(new NBTTagCompound());

				if (e instanceof EntityPlayer) {
					ItemStack held = ((EntityPlayer) e).inventory.getCurrentItem();

					if (!held.func_190926_b()) {
						have.setTag("SelectedItem", held.writeToNBT(new NBTTagCompound()));
					}
				}

				if (!NBTUtil.areNBTEquals(want, have, true)) {
					return false;
				}
			} catch (Throwable t) {
				return false;
			}
		}

		if (p.has("team")) {
			net.minecraft.scoreboard.Team team = e.getTeam();

			if (team == null || !team.getRegisteredName().equals(p.getString("team"))) {
				return false;
			}
		}

		if (p.has("vehicle") && !entityMatches(p.getJSONObject("vehicle"), e.getRidingEntity(), c)) {
			return false;
		}

		if (p.has("passenger")) {
			boolean any = false;

			for (Entity q : e.getPassengers()) {
				any |= entityMatches(p.getJSONObject("passenger"), q, c);
			}

			if (!any) {
				return false;
			}
		}

		JSONObject pl = p.optJSONObject("player");

		if (pl == null && p.optJSONObject("type_specific") != null && type(p.getJSONObject("type_specific"), "type").equals("player")) {
			pl = p.getJSONObject("type_specific");
		}

		if (pl != null) {
			if (!(e instanceof EntityPlayerMP)) {
				return false;
			}

			EntityPlayerMP mp = (EntityPlayerMP) e;

			if (!inRange(pl.opt("level"), mp.experienceLevel, c)) {
				return false;
			}

			if (pl.has("gamemode") && !mp.interactionManager.getGameType().getName().equals(pl.getString("gamemode"))) {
				return false;
			}
		}

		return true;
	}

	/** This game's entity id as 1.20 calls it. */
	static String modernEntity(@Nullable ResourceLocation id) {
		if (id == null) {
			return "";
		}

		String[][] m = { { "zombie_pigman", "zombified_piglin" }, { "villager_golem", "iron_golem" }, { "snowman", "snow_golem" },
				{ "evocation_illager", "evoker" }, { "vindication_illager", "vindicator" }, { "illusion_illager", "illusioner" },
				{ "mushroom_cow", "mooshroom" } };

		for (String[] x : m) {
			if (x[0].equals(id.getResourcePath())) {
				return "minecraft:" + x[1];
			}
		}

		return id.toString();
	}

	/** 1.20's DamageSourcePredicate (with 1.19's booleans too). */
	public static boolean damageMatches(@Nullable JSONObject p, DamageSource d, Ctx c) {
		if (p == null) {
			return true;
		}

		JSONArray tags = p.optJSONArray("tags");

		for (int i = 0; tags != null && i < tags.length(); ++i) {
			JSONObject t = tags.getJSONObject(i);
			Boolean has = damageTag(t.optString("id"), d);

			if (has == null || has.booleanValue() != t.optBoolean("expected", true)) {
				return false;
			}
		}

		String[][] old = { { "is_projectile", "minecraft:is_projectile" }, { "is_explosion", "minecraft:is_explosion" },
				{ "is_fire", "minecraft:is_fire" }, { "bypasses_armor", "minecraft:bypasses_armor" }, { "is_magic", "minecraft:witch_resistant_to" } };

		for (String[] o : old) {
			if (p.has(o[0])) {
				Boolean has = damageTag(o[1], d);

				if (has == null || has.booleanValue() != p.getBoolean(o[0])) {
					return false;
				}
			}
		}

		if (p.has("direct_entity") && !entityMatches(p.getJSONObject("direct_entity"), d.getSourceOfDamage(), c)) {
			return false;
		}

		if (p.has("source_entity") && !entityMatches(p.getJSONObject("source_entity"), d.getEntity(), c)) {
			return false;
		}

		return true;
	}

	@Nullable
	private static Boolean damageTag(String id, DamageSource d) {
		switch (id.startsWith("minecraft:") ? id.substring(10) : id) {
		case "is_projectile":
			return d.isProjectile();
		case "is_explosion":
			return d.isExplosion();
		case "is_fire":
			return d.isFireDamage();
		case "bypasses_armor":
			return d.isUnblockable();
		case "witch_resistant_to":
			return d.isMagicDamage();
		case "is_fall":
			return d == DamageSource.fall;
		case "is_drowning":
			return d == DamageSource.drown;
		case "is_lightning":
			return d == DamageSource.lightningBolt;
		default:
			return null;
		}
	}

	// ---------------------------------------------------------------- functions

	/** Applies functions (with their conditions) to a stack; what comes out (nothing if it's used up). */
	public static List<ItemStack> apply(@Nullable JSONArray functions, ItemStack s, Ctx c) {
		List<ItemStack> cur = new ArrayList<ItemStack>();
		cur.add(s);

		for (int i = 0; functions != null && i < functions.length(); ++i) {
			List<ItemStack> next = new ArrayList<ItemStack>();

			for (ItemStack x : cur) {
				ItemStack y = function(functions.getJSONObject(i), x, c);

				if (!y.func_190926_b()) {
					next.add(y);
				}
			}

			cur = next;
		}

		return cur;
	}

	/** One 1.20 loot function. */
	public static ItemStack function(JSONObject f, ItemStack s, Ctx c) {
		if (!conditions(f.optJSONArray("conditions"), c)) {
			return s;
		}

		String t = type(f, "function");

		switch (t) {
		case "set_count": {
			int n = intValue(f.opt("count"), c, 1) + (f.optBoolean("add", false) ? s.func_190916_E() : 0);
			s.func_190920_e(Math.max(0, Math.min(n, s.getMaxStackSize() * 64)));
			return s;
		}
		case "set_damage": {
			if (!s.isItemStackDamageable()) {
				return s;
			}

			float frac = floatValue(f.opt("damage"), c, 1.0F);

			if (f.optBoolean("add", false)) {
				frac += 1.0F - (float) s.getItemDamage() / (float) s.getMaxDamage();
			}

			s.setItemDamage(MathHelper.floor((1.0F - MathHelper.clamp(frac, 0.0F, 1.0F)) * s.getMaxDamage()));
			return s;
		}
		case "set_nbt": {
			try {
				Object tag = f.get("tag");
				NBTTagCompound n = AeroCommandSyntax.upgradeItemTag(s, AeroCommandSyntax.parseNbt(tag.toString()));

				if (s.hasTagCompound()) {
					s.getTagCompound().merge(n);
				} else {
					s.setTagCompound(n);
				}
			} catch (Throwable e) {
				LOGGER.warn("set_nbt: {}", e.toString());
			}

			return s;
		}
		case "set_name": {
			String name = text(f.opt("name"));

			if (name != null) {
				s.setStackDisplayName(name);
			}

			return s;
		}
		case "set_lore": {
			NBTTagCompound display = s.func_190925_c("display");
			NBTTagList lore = f.optBoolean("replace", false) || !display.hasKey("Lore", 9) ? new NBTTagList() : display.getTagList("Lore", 8);
			JSONArray a = f.optJSONArray("lore");

			for (int i = 0; a != null && i < a.length(); ++i) {
				String line = text(a.get(i));

				if (line != null) {
					lore.appendTag(new NBTTagString(line));
				}
			}

			display.setTag("Lore", lore);
			return s;
		}
		case "enchant_randomly": {
			List<Enchantment> pool = new ArrayList<Enchantment>();
			JSONArray a = f.optJSONArray("enchantments");

			if (a != null) {
				for (int i = 0; i < a.length(); ++i) {
					Enchantment e = Enchantment.getEnchantmentByLocation(a.getString(i));

					if (e != null) {
						pool.add(e);
					}
				}
			} else {
				boolean book = s.getItem() == Items.BOOK;

				for (Enchantment e : Enchantment.REGISTRY) {
					if (book || e.canApply(s)) {
						pool.add(e);
					}
				}
			}

			if (pool.isEmpty()) {
				return s;
			}

			Enchantment e = pool.get(c.rand.nextInt(pool.size()));
			int level = MathHelper.getInt(c.rand, e.getMinLevel(), e.getMaxLevel());
			return enchant(s, e, level);
		}
		case "enchant_with_levels":
			if (s.getItem() == Items.BOOK) {
				s = new ItemStack(Items.ENCHANTED_BOOK, s.func_190916_E());
			}

			return EnchantmentHelper.addRandomEnchantment(c.rand, s, intValue(f.opt("levels"), c, 30), f.optBoolean("treasure", false));
		case "set_enchantments": {
			JSONObject m = f.optJSONObject("enchantments");

			for (String k : m == null ? Collections.<String>emptySet() : m.keySet()) {
				Enchantment e = Enchantment.getEnchantmentByLocation(k);

				if (e != null) {
					int level = intValue(m.get(k), c, 1);

					if (f.optBoolean("add", false)) {
						level += EnchantmentHelper.getEnchantmentLevel(e, s);
					}

					if (level > 0) {
						s = enchant(s, e, level);
					}
				}
			}

			return s;
		}
		case "looting_enchant": {
			int level = looting(c);

			if (level > 0) {
				s.func_190917_f(Math.round(level * floatValue(f.opt("count"), c, 0.0F)));
				int limit = f.optInt("limit", 0);

				if (limit > 0 && s.func_190916_E() > limit) {
					s.func_190920_e(limit);
				}
			}

			return s;
		}
		case "apply_bonus": {
			int level = enchantmentLevel(f.optString("enchantment"), c.tool);
			String formula = type(f, "formula");
			JSONObject par = f.optJSONObject("parameters");
			int n = s.func_190916_E();

			if (formula.equals("ore_drops")) {
				if (level > 0) {
					int i = c.rand.nextInt(level + 2) - 1;
					n *= Math.max(i, 0) + 1;
				}
			} else if (formula.equals("binomial_with_bonus_count")) {
				int tries = level + (par == null ? 0 : par.optInt("extra", 0));
				float p = par == null ? 0.5F : (float) par.optDouble("probability", 0.5D);

				for (int i = 0; i < tries; ++i) {
					if (c.rand.nextFloat() < p) {
						++n;
					}
				}
			} else if (formula.equals("uniform_bonus_count")) {
				int mult = par == null ? 1 : par.optInt("bonusMultiplier", 1);
				n += c.rand.nextInt(mult * level + 1);
			}

			s.func_190920_e(n);
			return s;
		}
		case "explosion_decay": {
			if (c.explosionRadius > 0.0F) {
				int kept = 0;

				for (int i = 0; i < s.func_190916_E(); ++i) {
					if (c.rand.nextFloat() <= 1.0F / c.explosionRadius) {
						++kept;
					}
				}

				s.func_190920_e(kept);
			}

			return s;
		}
		case "limit_count": {
			Object l = f.opt("limit");
			int n = s.func_190916_E();

			if (l instanceof Number) {
				n = Math.min(n, ((Number) l).intValue());
			} else if (l instanceof JSONObject) {
				JSONObject j = (JSONObject) l;

				if (j.has("min")) {
					n = Math.max(n, intValue(j.get("min"), c, n));
				}

				if (j.has("max")) {
					n = Math.min(n, intValue(j.get("max"), c, n));
				}
			}

			s.func_190920_e(n);
			return s;
		}
		case "furnace_smelt": {
			ItemStack r = FurnaceRecipes.instance().getSmeltingResult(s);

			if (r.func_190926_b()) {
				return s;
			}

			ItemStack out = r.copy();
			out.func_190920_e(s.func_190916_E());
			return out;
		}
		case "copy_name": {
			if (c.blockEntity instanceof net.minecraft.world.IWorldNameable && ((net.minecraft.world.IWorldNameable) c.blockEntity).hasCustomName()) {
				s.setStackDisplayName(((net.minecraft.world.IWorldNameable) c.blockEntity).getName());
			} else {
				Entity e = c.entity(f.optString("source", "this"));

				if (e != null && e.hasCustomName()) {
					s.setStackDisplayName(e.getCustomNameTag());
				}
			}

			return s;
		}
		case "set_potion": {
			PotionType p = PotionType.getPotionTypeForName(f.optString("id", "empty"));

			if (p != null) {
				PotionUtils.addPotionToItemStack(s, p);
			}

			return s;
		}
		case "set_stew_effect": {
			JSONArray a = f.optJSONArray("effects");

			if (a != null && a.length() > 0 && s.getItem() == net.minecraft.item.AeroItems.SUSPICIOUS_STEW) {
				JSONObject e = a.getJSONObject(c.rand.nextInt(a.length()));
				Potion p = Potion.getPotionFromResourceLocation(e.optString("type"));

				if (p != null) {
					int d = intValue(e.opt("duration"), c, 8);
					net.minecraft.item.ItemSuspiciousStew.addEffect(s, p, p.isInstant() ? d : d * 20);
				}
			}

			return s;
		}
		case "fill_player_head": {
			Entity e = c.entity(f.optString("entity", "this"));

			if (e instanceof EntityPlayer && s.getItem() == Items.SKULL && s.getMetadata() == 3) {
				s.func_190925_c("SkullOwner").setString("Name", e.getName());
			}

			return s;
		}
		case "copy_nbt": {
			NBTTagCompound src = null;
			Object source = f.opt("source");
			String from = source instanceof JSONObject ? type((JSONObject) source, "type") : String.valueOf(source);

			if ("block_entity".equals(from) && c.blockEntity != null) {
				src = c.blockEntity.writeToNBT(new NBTTagCompound());
			} else {
				Entity e = c.entity(source instanceof JSONObject ? ((JSONObject) source).optString("target", "this") : from);

				if (e != null) {
					src = e.writeToNBT(new NBTTagCompound());
				}
			}

			JSONArray ops = f.optJSONArray("ops");

			for (int i = 0; src != null && ops != null && i < ops.length(); ++i) {
				JSONObject op = ops.getJSONObject(i);
				String sp = op.optString("source"), tp = op.optString("target");

				if (sp.indexOf('.') < 0 && src.hasKey(sp)) {
					NBTTagCompound dst = s.hasTagCompound() ? s.getTagCompound() : new NBTTagCompound();
					String[] path = tp.split("\\.");
					NBTTagCompound at = dst;

					for (int k = 0; k < path.length - 1; ++k) {
						if (!at.hasKey(path[k], 10)) {
							at.setTag(path[k], new NBTTagCompound());
						}

						at = at.getCompoundTag(path[k]);
					}

					at.setTag(path[path.length - 1], src.getTag(sp).copy());
					s.setTagCompound(dst);
				}
			}

			return s;
		}
		case "set_loot_table": {
			NBTTagCompound bet = s.func_190925_c("BlockEntityTag");
			bet.setString("LootTable", f.optString("name"));

			if (f.has("seed")) {
				bet.setLong("LootTableSeed", f.getLong("seed"));
			}

			return s;
		}
		case "sequence": {
			List<ItemStack> out = apply(f.optJSONArray("functions"), s, c);
			return out.isEmpty() ? ItemStack.field_190927_a : out.get(0);
		}
		case "reference":
			return modifier(new ResourceLocation(f.optString("name")), s, c);
		case "exploration_map": {
			net.minecraft.world.storage.MapDecoration.Type type;

			try {
				type = net.minecraft.world.storage.MapDecoration.Type.valueOf(f.optString("decoration", "mansion").toUpperCase());
			} catch (IllegalArgumentException e) {
				type = net.minecraft.world.storage.MapDecoration.Type.RED_X;
			}

			String dest = f.optString("destination", "on_treasure_maps");
			dest = dest.startsWith("#") ? dest.substring(1) : dest;
			dest = dest.startsWith("minecraft:") ? dest.substring(10) : dest;

			if (dest.contains("treasure")) {
				dest = "buried_treasure";
			} else if (dest.contains("ocean") || dest.contains("monument")) {
				dest = "Monument";
			} else if (dest.contains("mansion") || dest.contains("woodland")) {
				dest = "Mansion";
			}

			return new net.minecraft.world.storage.loot.functions.AeroLootFunctions.ExplorationMap(
					new net.minecraft.world.storage.loot.conditions.LootCondition[0], dest, type, (byte) f.optInt("zoom", 2),
					f.optBoolean("skip_existing_chunks", true)).apply(s, c.rand, legacy(c));
		}
		default:
			if (WARNED.add("function " + t)) {
				LOGGER.warn("Loot function {} isn't in this version (skipped)", t);
			}

			return s;
		}
	}

	private static ItemStack enchant(ItemStack s, Enchantment e, int level) {
		if (s.getItem() == Items.BOOK || s.getItem() == Items.ENCHANTED_BOOK) {
			ItemStack book = s.getItem() == Items.ENCHANTED_BOOK ? s : new ItemStack(Items.ENCHANTED_BOOK, s.func_190916_E());

			if (s.getItem() == Items.BOOK && s.hasTagCompound()) {
				book.setTagCompound(s.getTagCompound().copy());
			}

			ItemEnchantedBook.addEnchantment(book, new EnchantmentData(e, level));
			return book;
		}

		s.addEnchantment(e, level);
		return s;
	}

	/** A text component (JSON, or a string of JSON, or plain text) as the legacy text 1.12 keeps in items. */
	@Nullable
	static String text(@Nullable Object v) {
		if (v == null) {
			return null;
		}

		try {
			String json = v instanceof String ? (String) v : v.toString();

			if (!(v instanceof String) || json.trim().startsWith("{") || json.trim().startsWith("[") || json.trim().startsWith("\"")) {
				ITextComponent c = ITextComponent.Serializer.jsonToComponent(json);
				return c == null ? null : c.getFormattedText().replaceAll("\u00a7r$", "");
			}

			return json;
		} catch (Throwable t) {
			return String.valueOf(v);
		}
	}

	/** A data pack's item modifier (a function, or an array of them), by name, applied to a stack. */
	public static ItemStack modifier(ResourceLocation id, ItemStack s, Ctx c) {
		AeroDataPacks packs = AeroDataPacks.current();
		byte[] b = packs == null ? null : packs.get("item_modifiers", id, ".json");
		String key = "modifier:" + id;

		if (b == null || !c.visiting.add(key)) {
			return s;
		}

		try {
			Object j = new org.json.JSONTokener(new String(b, java.nio.charset.StandardCharsets.UTF_8)).nextValue();

			if (j instanceof JSONArray) {
				List<ItemStack> out = apply((JSONArray) j, s, c);
				return out.isEmpty() ? ItemStack.field_190927_a : out.get(0);
			}

			return j instanceof JSONObject ? function((JSONObject) j, s, c) : s;
		} catch (Throwable t) {
			LOGGER.error("Couldn't use item modifier {}: {}", id, t.toString());
			return s;
		} finally {
			c.visiting.remove(key);
		}
	}

	public static boolean hasModifier(ResourceLocation id) {
		AeroDataPacks packs = AeroDataPacks.current();
		return packs != null && packs.get("item_modifiers", id, ".json") != null;
	}
}
