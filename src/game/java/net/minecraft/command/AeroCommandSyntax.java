package net.minecraft.command;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONObject;

import net.lax1dude.eaglercraft.EagRuntime;
import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTException;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;

/**
 * Aero Client (Minecraft 1.20 batch 17): 1.13+ command syntax on 1.12's commands. Before a command runs, its
 * words are prepared here: selectors with spaces are joined, ^ ^ ^ (local coordinates) become positions, and
 * 1.13's forms of setblock, fill, clone, give, clear, summon, effect, tp and xp are turned into 1.12's, with
 * 1.20's block and item names ("oak_log[axis=x]", "white_wool", "bone_meal"...) and 1.13's NBT. Block and item
 * tags (#minecraft:logs) come from 1.20's data (aero/command_names.json).
 */
public final class AeroCommandSyntax {
	/**
	 * Marks a word added for a command that takes more than 1.12's form can say (CommandFill, CommandClone). A private-use
	 * character, not U+0001: TeaVM's string joining can't take that one in a constant.
	 */
	public static final String MARK = "\uE000aero:";

	private static JSONObject names;

	private AeroCommandSyntax() {
	}

	// ---------------------------------------------------------------- data

	private static synchronized JSONObject names() {
		if (names == null) {
			try {
				String s = EagRuntime.getResourceString("/assets/minecraft/aero/command_names.json");
				names = s == null ? new JSONObject() : new JSONObject(s);
			} catch (Exception e) {
				names = new JSONObject();
			}
		}

		return names;
	}

	static String strip(String id) {
		String s = id.startsWith("#") ? id.substring(1) : id;
		return s.startsWith("minecraft:") ? s.substring(10) : s;
	}

	private static List<String> list(String section, String key) {
		List<String> out = new ArrayList<String>();
		JSONObject o = names().optJSONObject(section);
		JSONArray a = o == null ? null : o.optJSONArray(strip(key));

		if (a != null) {
			for (int i = 0; i < a.length(); ++i) {
				out.add(a.getString(i));
			}
		}

		return out;
	}

	/** A 1.20 block tag's blocks (1.20 names), or null if there's no such tag. */
	@Nullable
	public static List<String> blockTag(String tag) {
		return tag("blocks", "block_tags", tag, new HashSet<String>());
	}

	@Nullable
	public static List<String> itemTag(String tag) {
		return tag("items", "item_tags", tag, new HashSet<String>());
	}

	@Nullable
	public static List<String> entityTag(String tag) {
		return tag("entity_types", "entity_tags", tag, new HashSet<String>());
	}

	/** A 1.20 biome tag's biomes (1.20 names), or null if there's no such tag (batch 18). */
	@Nullable
	public static List<String> biomeTag(String tag) {
		return tag("worldgen/biome", "biome_tags", tag, new HashSet<String>());
	}

	/**
	 * A tag's values: 1.20's own (from aero/command_names.json, for minecraft: tags) with what the world's data
	 * packs add (batch 18; a pack's "replace" drops 1.20's own), nested tags resolved. Null if neither has it.
	 */
	@Nullable
	private static List<String> tag(String packType, String section, String tag, Set<String> seen) {
		String bare = tag.startsWith("#") ? tag.substring(1) : tag;
		ResourceLocation id;

		try {
			id = new ResourceLocation(bare);
		} catch (Throwable t) {
			return null;
		}

		net.minecraft.world.storage.AeroDataPacks packs = net.minecraft.world.storage.AeroDataPacks.current();
		net.minecraft.world.storage.AeroDataPacks.Tag pt = packs == null ? null : packs.tag(packType, id.toString());
		JSONObject o = names().optJSONObject(section);
		boolean own = id.getResourceDomain().equals("minecraft") && o != null && o.has(id.getResourcePath());

		if (pt == null && !own) {
			return null;
		}

		List<String> out = new ArrayList<String>();

		if (own && (pt == null || !pt.replace)) {
			out.addAll(list(section, id.getResourcePath()));
		}

		if (pt != null) {
			for (String v : pt.values) {
				if (v.startsWith("#")) {
					if (seen.add(v)) {
						List<String> sub = tag(packType, section, v, seen);

						if (sub != null) {
							for (String x : sub) {
								if (!out.contains(x)) {
									out.add(x);
								}
							}
						}
					}
				} else {
					String x = strip(v);

					if (!out.contains(x)) {
						out.add(x);
					}
				}
			}
		}

		return out;
	}

	/** The tags that can be written (1.20's own and the data packs'), for tab completion. */
	public static List<String> tagNames(String packType, String section) {
		List<String> out = new ArrayList<String>();
		JSONObject o = names().optJSONObject(section);

		if (o != null) {
			for (String k : o.keySet()) {
				out.add("minecraft:" + k);
			}
		}

		net.minecraft.world.storage.AeroDataPacks packs = net.minecraft.world.storage.AeroDataPacks.current();

		if (packs != null) {
			for (String k : packs.tagIds(packType)) {
				if (!out.contains(k)) {
					out.add(k);
				}
			}
		}

		java.util.Collections.sort(out);
		return out;
	}

	/** The properties a 1.20 block has itself (a predicate for it leaves them free). */
	static Set<String> props120(String block) {
		return new HashSet<String>(list("props", block));
	}

	// ---------------------------------------------------------------- blocks

	/** A block as written in 1.13: name[state]{nbt}, or #tag. */
	public static final class BlockArg {
		public String name;
		public final Map<String, String> props = new LinkedHashMap<String, String>();
		public String nbt;
		public boolean tag;
	}

	public static BlockArg parseBlockArg(String s) throws CommandException {
		BlockArg a = new BlockArg();
		int i = 0;

		if (s.startsWith("#")) {
			a.tag = true;
			i = 1;
		}

		int start = i;

		while (i < s.length() && s.charAt(i) != '[' && s.charAt(i) != '{') {
			++i;
		}

		a.name = strip(s.substring(start, i));

		if (i < s.length() && s.charAt(i) == '[') {
			int end = s.indexOf(']', i);

			if (end < 0) {
				throw new CommandException("commands.generic.blockstate.invalid", new Object[] { s, a.name });
			}

			for (String kv : s.substring(i + 1, end).split(",")) {
				int eq = kv.indexOf('=');

				if (eq > 0) {
					a.props.put(kv.substring(0, eq).trim(), kv.substring(eq + 1).trim());
				}
			}

			i = end + 1;
		}

		if (i < s.length() && s.charAt(i) == '{') {
			a.nbt = s.substring(i);
		}

		return a;
	}

	/** Whether a word is a block in 1.13's form (states, NBT, a tag, or a 1.20 name 1.12 doesn't use the same way). */
	public static boolean is113Block(String word) {
		if (word.indexOf('[') >= 0 || word.indexOf('{') >= 0 || word.startsWith("#")) {
			return true;
		}

		String n = strip(word);

		if (Block.REGISTRY.containsKey(new ResourceLocation(n))) {
			// a 1.12 name keeps its 1.12 meaning ("grass" is the grass block, "snow" the snow block), so 1.12's
			// commands and command blocks do what they did
			return false;
		}

		return net.minecraft.entity.display.AeroFlattening.lookup(n) != null;
	}

	/** A 1.20 block name with its 1.20 properties, as a block state here. */
	public static IBlockState blockState(BlockArg a) throws CommandException {
		if (a.tag) {
			throw new CommandException("commands.generic.blockstate.invalid", new Object[] { "#" + a.name, a.name });
		}

		Object[] fl = net.minecraft.entity.display.AeroFlattening.lookup(a.name);
		Block block;
		IBlockState state;

		if (fl != null) {
			block = Block.REGISTRY.getObject(new ResourceLocation((String) fl[0]));
			state = block.getDefaultState();
			JSONObject p = (JSONObject) fl[1];

			for (String k : p.keySet()) {
				state = with(state, k, p.getString(k), false);
			}
		} else {
			ResourceLocation id = new ResourceLocation(a.name);

			if (!Block.REGISTRY.containsKey(id)) {
				throw new NumberInvalidException("commands.give.block.notFound", new Object[] { id });
			}

			block = Block.REGISTRY.getObject(id);
			state = block.getDefaultState();
		}

		for (Map.Entry<String, String> e : a.props.entrySet()) {
			state = with(state, e.getKey(), e.getValue(), true);
		}

		return state;
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	private static IBlockState with(IBlockState s, String key, String value, boolean strict) throws CommandException {
		for (IProperty p : s.getPropertyNames()) {
			if (p.getName().equals(key)) {
				com.google.common.base.Optional v = p.parseValue(value);

				if (!v.isPresent()) {
					throw new CommandException("commands.generic.blockstate.invalid", new Object[] { key + "=" + value,
							Block.REGISTRY.getNameForObject(s.getBlock()) });
				}

				return s.withProperty(p, (Comparable) v.get());
			}
		}

		return s; // (a 1.20 property this block doesn't have here, like waterlogged on an old block)
	}

	/** 1.12's state word for a block state ("axis=x,variant=oak", or "0"). */
	@SuppressWarnings({ "rawtypes", "unchecked" })
	public static String stateString(IBlockState s) {
		StringBuilder b = new StringBuilder();

		for (IProperty p : s.getPropertyNames()) {
			if (b.length() > 0) {
				b.append(',');
			}

			b.append(p.getName()).append('=').append(p.getName(s.getValue(p)));
		}

		return b.length() == 0 ? "0" : b.toString();
	}

	public interface BlockTest {
		boolean test(IBlockState state, @Nullable TileEntity te);
	}

	/** 1.13's block predicate: name[state]{nbt} or #tag[state]{nbt}, with 1.20 names. */
	public static BlockTest blockPredicate(String word) throws CommandException {
		final BlockArg a = parseBlockArg(word);
		final List<BlockTest> any = new ArrayList<BlockTest>();

		if (a.tag) {
			List<String> blocks = blockTag(a.name);

			if (blocks == null) {
				throw new CommandException("arguments.block.tag.unknown", new Object[] { a.name });
			}

			for (String b : blocks) {
				BlockTest t = nameTest(b, new HashMap<String, String>());

				if (t != null) {
					any.add(t);
				}
			}
		} else {
			BlockTest t = nameTest(a.name, a.props);

			if (t == null) {
				throw new NumberInvalidException("commands.give.block.notFound", new Object[] { a.name });
			}

			any.add(t);
		}

		final NBTTagCompound nbt = a.nbt == null ? null : parseNbt(a.nbt);
		final Map<String, String> extra = a.tag ? a.props : new HashMap<String, String>();
		return new BlockTest() {
			public boolean test(IBlockState state, @Nullable TileEntity te) {
				boolean ok = false;

				for (BlockTest t : any) {
					if (t.test(state, te)) {
						ok = true;
						break;
					}
				}

				if (ok && !extra.isEmpty() && !propsMatch(state, extra)) {
					return false;
				}

				if (ok && nbt != null) {
					if (te == null) {
						return false;
					}

					ok = NBTUtil.areNBTEquals(nbt, te.writeToNBT(new NBTTagCompound()), true);
				}

				return ok;
			}
		};
	}

	@SuppressWarnings("rawtypes")
	private static boolean propsMatch(IBlockState state, Map<String, String> props) {
		for (Map.Entry<String, String> e : props.entrySet()) {
			for (IProperty p : state.getPropertyNames()) {
				if (p.getName().equals(e.getKey())) {
					@SuppressWarnings("unchecked")
					String v = p.getName(state.getValue(p));

					if (!v.equals(e.getValue())) {
						return false;
					}
				}
			}
		}

		return true;
	}

	/** One 1.20 block (its name's fixed properties here, without the ones it has itself in 1.20) plus written ones. */
	@Nullable
	private static BlockTest nameTest(String name120, Map<String, String> written) {
		Object[] fl = net.minecraft.entity.display.AeroFlattening.lookup(name120);
		final Block block;
		final Map<String, String> fixed = new HashMap<String, String>();

		if (fl != null) {
			block = Block.REGISTRY.getObject(new ResourceLocation((String) fl[0]));
			JSONObject p = (JSONObject) fl[1];
			Set<String> own = props120(name120);

			for (String k : p.keySet()) {
				if (!own.contains(k)) {
					fixed.put(k, p.getString(k));
				}
			}
		} else {
			ResourceLocation id = new ResourceLocation(name120);

			if (!Block.REGISTRY.containsKey(id)) {
				return null;
			}

			block = Block.REGISTRY.getObject(id);
		}

		fixed.putAll(written);
		return new BlockTest() {
			public boolean test(IBlockState state, @Nullable TileEntity te) {
				return state.getBlock() == block && propsMatch(state, fixed);
			}
		};
	}

	// ---------------------------------------------------------------- items

	/** Whether a word is an item in 1.13's form (NBT, or a 1.20 name 1.12 doesn't use the same way). */
	public static boolean is113Item(String word) {
		if (word.indexOf('{') >= 0) {
			return true;
		}

		String n = strip(word);

		if (Item.REGISTRY.getObject(new ResourceLocation(n)) != null) {
			return false; // (a 1.12 name keeps its 1.12 meaning: "melon" is the melon slice)
		}

		JSONObject items = names().optJSONObject("items");
		return items != null && items.has(n) || net.minecraft.entity.display.AeroFlattening.lookup(n) != null;
	}

	/** A 1.20 item name (with {nbt} after it if any), as an item stack here. */
	public static ItemStack itemStack(String word, int count) throws CommandException {
		int brace = word.indexOf('{');
		String n = strip(brace >= 0 ? word.substring(0, brace) : word);
		ItemStack stack = null;
		JSONObject items = names().optJSONObject("items");
		JSONArray r = items == null ? null : items.optJSONArray(n);

		if (r != null) {
			Item it = Item.REGISTRY.getObject(new ResourceLocation(r.getString(0)));

			if (it != null) {
				stack = new ItemStack(it, count, r.getInt(1));

				if (!r.getString(2).isEmpty()) {
					stack.setTagCompound(parseNbt(r.getString(2)));
				}
			}
		}

		if (stack == null) {
			Object[] fl = net.minecraft.entity.display.AeroFlattening.lookup(n);

			if (fl != null) {
				BlockArg a = new BlockArg();
				a.name = n;
				IBlockState s = blockState(a);
				Item it = Item.getItemFromBlock(s.getBlock());

				if (it != Items.AIR) {
					stack = new ItemStack(it, count, s.getBlock().damageDropped(s));
				}
			}
		}

		if (stack == null) {
			Item it = Item.REGISTRY.getObject(new ResourceLocation(n));

			if (it == null) {
				throw new NumberInvalidException("commands.give.item.notFound", new Object[] { n });
			}

			stack = new ItemStack(it, count);
		}

		if (brace >= 0) {
			NBTTagCompound tag = upgradeItemTag(stack, parseNbt(word.substring(brace)));

			if (stack.hasTagCompound()) {
				stack.getTagCompound().merge(tag);
			} else {
				stack.setTagCompound(tag);
			}
		}

		return stack;
	}

	public interface ItemTest {
		boolean test(ItemStack stack);
	}

	/** 1.13's item predicate: name{nbt} or #tag{nbt}. */
	public static ItemTest itemPredicate(String word) throws CommandException {
		int brace = word.indexOf('{');
		String n = brace >= 0 ? word.substring(0, brace) : word;
		final NBTTagCompound nbt = brace >= 0 ? parseNbt(word.substring(brace)) : null;
		final List<ItemStack> any = new ArrayList<ItemStack>();

		if (n.startsWith("#")) {
			List<String> tag = itemTag(n);

			if (tag == null) {
				throw new CommandException("arguments.item.tag.unknown", new Object[] { n });
			}

			for (String t : tag) {
				try {
					any.add(itemStack(t, 1));
				} catch (CommandException e) {
					// (an item this client doesn't have)
				}
			}
		} else {
			any.add(itemStack(n, 1));
		}

		return new ItemTest() {
			public boolean test(ItemStack stack) {
				for (ItemStack s : any) {
					if (s.getItem() == stack.getItem() && (!s.getHasSubtypes() || s.getMetadata() == stack.getMetadata())
							&& (!s.hasTagCompound() || stack.hasTagCompound() && NBTUtil.areNBTEquals(s.getTagCompound(), stack.getTagCompound(), true))) {
						return nbt == null || stack.hasTagCompound() && NBTUtil.areNBTEquals(nbt, stack.getTagCompound(), true);
					}
				}

				return false;
			}
		};
	}

	// ---------------------------------------------------------------- NBT

	public static NBTTagCompound parseNbt(String s) throws CommandException {
		try {
			return JsonToNBT.getTagFromJson(s);
		} catch (NBTException e) {
			throw new CommandException("commands.generic.exception", new Object[] { e.getMessage() });
		}
	}

	/** Any SNBT value (a number, a string, a list, a compound). */
	public static NBTBase parseNbtValue(String s) throws CommandException {
		return parseNbt("{v:" + s + "}").getTag("v");
	}

	/** A JSON text (1.13's names and lore) as 1.12's formatted string. */
	public static String legacyText(String json) {
		String t = json.trim();

		if (!t.startsWith("{") && !t.startsWith("[") && !t.startsWith("\"")) {
			return json;
		}

		try {
			ITextComponent c = ITextComponent.Serializer.jsonToComponent(t);
			return c == null ? json : c.getFormattedText().replaceAll("\u00a7r$", "");
		} catch (Exception e) {
			return json;
		}
	}

	/**
	 * 1.13's NBT as 1.12 reads it: item stacks with 1.20 ids (and Damage in their tag, Enchantments by name),
	 * entity ids by 1.20 name, CustomName and display names as JSON text.
	 */
	public static NBTTagCompound upgradeNbt(NBTTagCompound tag) {
		for (String k : new ArrayList<String>(tag.getKeySet())) {
			NBTBase v = tag.getTag(k);

			if (v instanceof NBTTagCompound) {
				upgradeNbt((NBTTagCompound) v);
			} else if (v instanceof NBTTagList) {
				NBTTagList l = (NBTTagList) v;

				for (int i = 0; i < l.tagCount(); ++i) {
					if (l.get(i) instanceof NBTTagCompound) {
						upgradeNbt((NBTTagCompound) l.get(i));
					}
				}
			}
		}

		if (tag.hasKey("CustomName", 8)) {
			tag.setString("CustomName", legacyText(tag.getString("CustomName")));
		}

		if (tag.hasKey("id", 8) && tag.hasKey("Count", 99)) {
			// an item stack
			try {
				ItemStack s = itemStack(tag.getString("id"), 1);
				tag.setString("id", Item.REGISTRY.getNameForObject(s.getItem()).toString());

				if (!tag.hasKey("Damage", 99) || s.getMetadata() != 0) {
					tag.setShort("Damage", (short) s.getMetadata());
				}

				NBTTagCompound t = tag.hasKey("tag", 10) ? tag.getCompoundTag("tag") : null;

				if (s.hasTagCompound()) {
					if (t == null) {
						t = new NBTTagCompound();
						tag.setTag("tag", t);
					}

					t.merge(s.getTagCompound());
				}

				if (t != null) {
					upgradeItemTag(s, t);

					if (t.hasKey("Damage", 99) && s.isItemStackDamageable()) {
						tag.setShort("Damage", (short) t.getInteger("Damage"));
						t.removeTag("Damage");
					}
				}
			} catch (CommandException e) {
				// (left as it is)
			}
		} else if (tag.hasKey("id", 8) && !tag.hasKey("Count")) {
			String id = tag.getString("id");
			String old = EntityList.aeroModernName(id);

			if (!old.equals(id) && EntityList.isStringValidEntityName(new ResourceLocation(old))) {
				tag.setString("id", new ResourceLocation(old).toString());
			}
		}

		return tag;
	}

	/** An item's 1.13 tag as 1.12's: Enchantments by name become ench by id, display text from JSON. */
	public static NBTTagCompound upgradeItemTag(ItemStack stack, NBTTagCompound t) {
		for (String key : new String[] { "Enchantments", "StoredEnchantments" }) {
			if (t.hasKey(key, 9)) {
				NBTTagList in = t.getTagList(key, 10);
				NBTTagList out = new NBTTagList();

				for (int i = 0; i < in.tagCount(); ++i) {
					NBTTagCompound e = in.getCompoundTagAt(i);
					Enchantment ench = e.hasKey("id", 8) ? Enchantment.getEnchantmentByLocation(e.getString("id"))
							: Enchantment.getEnchantmentByID(e.getInteger("id"));

					if (ench != null) {
						NBTTagCompound o = new NBTTagCompound();
						o.setShort("id", (short) Enchantment.getEnchantmentID(ench));
						o.setShort("lvl", (short) e.getInteger("lvl"));
						out.appendTag(o);
					}
				}

				t.removeTag(key);
				t.setTag(key.equals("Enchantments") ? "ench" : "StoredEnchantments", out);
			}
		}

		if (t.hasKey("display", 10)) {
			NBTTagCompound d = t.getCompoundTag("display");

			if (d.hasKey("Name", 8)) {
				d.setString("Name", legacyText(d.getString("Name")));
			}

			if (d.hasKey("Lore", 9)) {
				NBTTagList lore = d.getTagList("Lore", 8);
				NBTTagList out = new NBTTagList();

				for (int i = 0; i < lore.tagCount(); ++i) {
					out.appendTag(new NBTTagString(legacyText(lore.getStringTagAt(i))));
				}

				d.setTag("Lore", out);
			}
		}

		return t;
	}

	// ---------------------------------------------------------------- ranges

	/** 1.13's range: "5", "..5", "5..", "1..5" (min, max; NaN for none). */
	public static double[] range(String s) throws CommandException {
		try {
			int dots = s.indexOf("..");

			if (dots < 0) {
				double v = Double.parseDouble(s);
				return new double[] { v, v };
			}

			String a = s.substring(0, dots), b = s.substring(dots + 2);
			return new double[] { a.isEmpty() ? Double.NaN : Double.parseDouble(a), b.isEmpty() ? Double.NaN : Double.parseDouble(b) };
		} catch (NumberFormatException e) {
			throw new CommandException("commands.generic.num.invalid", new Object[] { s });
		}
	}

	public static boolean inRange(double[] r, double v) {
		return (Double.isNaN(r[0]) || v >= r[0]) && (Double.isNaN(r[1]) || v <= r[1]);
	}

	// ---------------------------------------------------------------- the words of a command

	/** Joins a selector's or an NBT's words that a space split ("@e[type=cow, limit=1]"). */
	public static String[] joinBracketed(String[] args) {
		List<String> out = new ArrayList<String>();

		for (int i = 0; i < args.length; ++i) {
			String w = args[i];

			if (w.startsWith("@") && depth(w) > 0) {
				StringBuilder b = new StringBuilder(w);

				while (depth(b.toString()) > 0 && i + 1 < args.length) {
					b.append(' ').append(args[++i]);
				}

				w = b.toString();
			}

			out.add(w);
		}

		return out.toArray(new String[out.size()]);
	}

	/** How many brackets are open at the end (outside quotes). */
	static int depth(String s) {
		int d = 0;
		char quote = 0;

		for (int i = 0; i < s.length(); ++i) {
			char c = s.charAt(i);

			if (quote != 0) {
				if (c == '\\') {
					++i;
				} else if (c == quote) {
					quote = 0;
				}
			} else if (c == '"' || c == '\'') {
				quote = c;
			} else if (c == '[' || c == '{') {
				++d;
			} else if (c == ']' || c == '}') {
				--d;
			}
		}

		return d;
	}

	/** Joins words from i until brackets balance; returns {joined, index after}. */
	static Object[] joinFrom(String[] args, int i) {
		StringBuilder b = new StringBuilder(args[i]);
		int j = i + 1;

		while (depth(b.toString()) > 0 && j < args.length) {
			b.append(' ').append(args[j++]);
		}

		return new Object[] { b.toString(), Integer.valueOf(j) };
	}

	/** 1.13's local coordinates (^left ^up ^forwards), from the source's position and rotation. */
	public static String[] localCoordinates(ICommandSender sender, String[] args) {
		for (int i = 0; i + 2 < args.length; ++i) {
			if (args[i].startsWith("^") && args[i + 1].startsWith("^") && args[i + 2].startsWith("^")) {
				Vec3d pos = sender.getPositionVector();
				float yaw = 0.0F, pitch = 0.0F;

				if (sender instanceof AeroCommandSource) {
					AeroCommandSource s = (AeroCommandSource) sender;
					pos = s.anchorPos();
					yaw = s.yaw;
					pitch = s.pitch;
				} else if (sender.getCommandSenderEntity() != null) {
					Entity e = sender.getCommandSenderEntity();
					yaw = e.rotationYaw;
					pitch = e.rotationPitch;
				}

				double left = num(args[i].substring(1)), up = num(args[i + 1].substring(1)), fwd = num(args[i + 2].substring(1));
				Vec3d v = local(pos, yaw, pitch, left, up, fwd);
				String[] out = args.clone();
				out[i] = Double.toString(v.xCoord);
				out[i + 1] = Double.toString(v.yCoord);
				out[i + 2] = Double.toString(v.zCoord);
				args = out;
				i += 2;
			}
		}

		return args;
	}

	private static double num(String s) {
		try {
			return s.isEmpty() ? 0.0D : Double.parseDouble(s);
		} catch (NumberFormatException e) {
			return 0.0D;
		}
	}

	/** 1.13's LocalCoordinates.getPosition. */
	public static Vec3d local(Vec3d pos, float yaw, float pitch, double left, double up, double forwards) {
		float f = MathHelper.cos((yaw + 90.0F) * 0.017453292F);
		float f1 = MathHelper.sin((yaw + 90.0F) * 0.017453292F);
		float f2 = MathHelper.cos(-pitch * 0.017453292F);
		float f3 = MathHelper.sin(-pitch * 0.017453292F);
		float f4 = MathHelper.cos((-pitch + 90.0F) * 0.017453292F);
		float f5 = MathHelper.sin((-pitch + 90.0F) * 0.017453292F);
		Vec3d fw = new Vec3d((double) (f * f2), (double) f3, (double) (f1 * f2));
		Vec3d upv = new Vec3d((double) (f * f4), (double) f5, (double) (f1 * f4));
		Vec3d lf = fw.crossProduct(upv).scale(-1.0D);
		double x = fw.xCoord * forwards + upv.xCoord * up + lf.xCoord * left;
		double y = fw.yCoord * forwards + upv.yCoord * up + lf.yCoord * left;
		double z = fw.zCoord * forwards + upv.zCoord * up + lf.zCoord * left;
		return new Vec3d(pos.xCoord + x, pos.yCoord + y, pos.zCoord + z);
	}

	/** 1.13's facing: the yaw and pitch that look from one place at another. */
	public static float[] facing(Vec3d from, Vec3d to) {
		double dx = to.xCoord - from.xCoord, dy = to.yCoord - from.yCoord, dz = to.zCoord - from.zCoord;
		double h = Math.sqrt(dx * dx + dz * dz);
		float pitch = MathHelper.wrapDegrees((float) (-(MathHelper.atan2(dy, h) * 57.2957763671875D)));
		float yaw = MathHelper.wrapDegrees((float) (MathHelper.atan2(dz, dx) * 57.2957763671875D) - 90.0F);
		return new float[] { yaw, pitch };
	}

	/**
	 * Prepares a command's words (the command's name first): joins selectors, works out local coordinates and
	 * turns 1.13's forms of 1.12's commands into theirs.
	 */
	public static String[] preprocess(ICommandSender sender, String[] full) throws CommandException {
		if (full.length == 0) {
			return full;
		}

		String[] a = joinBracketed(full);
		String c = a[0];

		if (c.startsWith("minecraft:")) {
			a[0] = c = c.substring(10);
		}

		if (c.equals("execute") && a.length > 1 && CommandExecuteAt.aeroIs113(a[1])) {
			// (1.13's /execute works out each part's coordinates in its own context)
			return a;
		}

		if (!mode(c, "say", "me", "tell", "msg", "w", "tellraw", "title", "teammsg", "tm", "kick", "ban", "ban-ip", "trigger", "scoreboard", "team",
				"bossbar", "tag", "schedule", "function", "datapack")) {
			a = localCoordinates(sender, a);
		}

		switch (c) {
		case "setblock":
			return setblock(a);
		case "fill":
			return fill(a);
		case "clone":
			return clone(a);
		case "give":
			return give(a);
		case "clear":
			return clear(a);
		case "summon":
			return summon(a);
		case "effect":
			return effect(a);
		case "tp":
		case "teleport":
			return teleport(sender, a);
		case "xp":
			return a.length > 1 && (a[1].equals("add") || a[1].equals("set") || a[1].equals("query")) ? rename(a, "experience") : a;
		case "tm":
			return rename(a, "teammsg");
		default:
			return a;
		}
	}

	/** 1.12's data value or state word after a block ("1", "-1", "*", "default", "variant=granite"). */
	private static boolean legacyData(String w) {
		return w.matches("-?\\d+") || w.equals("*") || w.equals("default") || w.indexOf('=') > 0 && w.indexOf('[') < 0 && w.indexOf('{') < 0;
	}

	private static String[] rename(String[] a, String name) {
		String[] o = a.clone();
		o[0] = name;
		return o;
	}

	private static boolean mode(String w, String... modes) {
		for (String m : modes) {
			if (m.equals(w)) {
				return true;
			}
		}

		return false;
	}

	/** setblock <pos> <block>[state]{nbt} [destroy|keep|replace] -> 1.12's setblock <pos> <block> <state> <mode> {nbt}. */
	private static String[] setblock(String[] a) throws CommandException {
		if (a.length < 5) {
			return a;
		}

		Object[] j = joinFrom(a, 4);
		String block = (String) j[0];
		int next = ((Integer) j[1]).intValue();

		if (!is113Block(block) && !(next == a.length - 1 && mode(a[next], "destroy", "keep", "replace")) || next < a.length && legacyData(a[next])) {
			return a;
		}

		BlockArg b = parseBlockArg(block);
		IBlockState s = blockState(b);
		List<String> o = new ArrayList<String>();

		for (int i = 0; i < 4; ++i) {
			o.add(a[i]);
		}

		o.add(Block.REGISTRY.getNameForObject(s.getBlock()).toString());
		o.add(stateString(s));
		o.add(next < a.length ? a[next] : "replace");

		if (b.nbt != null) {
			o.add(upgradeNbt(parseNbt(b.nbt)).toString());
		}

		return o.toArray(new String[o.size()]);
	}

	/** fill <from> <to> <block> [destroy|hollow|keep|outline|replace [filter]] -> 1.12's, the filter and NBT marked. */
	private static String[] fill(String[] a) throws CommandException {
		if (a.length < 8) {
			return a;
		}

		Object[] j = joinFrom(a, 7);
		String block = (String) j[0];
		int next = ((Integer) j[1]).intValue();

		if (!is113Block(block) && !(next < a.length && mode(a[next], "destroy", "hollow", "keep", "outline", "replace")
				&& (next == a.length - 1 || a[next].equals("replace"))) || next < a.length && legacyData(a[next])) {
			return a;
		}

		BlockArg b = parseBlockArg(block);
		IBlockState s = blockState(b);
		List<String> o = new ArrayList<String>();

		for (int i = 0; i < 7; ++i) {
			o.add(a[i]);
		}

		o.add(Block.REGISTRY.getNameForObject(s.getBlock()).toString());
		o.add(stateString(s));
		o.add(next < a.length ? a[next] : "replace");

		if (next < a.length && a[next].equals("replace") && next + 1 < a.length) {
			Object[] f = joinFrom(a, next + 1);
			blockPredicate((String) f[0]); // (checked now)
			o.add(MARK + "filter:" + f[0]);
		}

		if (b.nbt != null) {
			o.add(MARK + "nbt:" + upgradeNbt(parseNbt(b.nbt)).toString());
		}

		return o.toArray(new String[o.size()]);
	}

	/** clone <begin> <end> <dest> [replace|masked|filtered <filter>] [force|move|normal] -> 1.12's, the filter marked. */
	private static String[] clone(String[] a) throws CommandException {
		if (a.length < 12 || !a[10].equals("filtered") || mode(a[11], "force", "move", "normal")) {
			return a; // (1.12's form: filtered <force|move|normal> <block> [data])
		}

		Object[] f = joinFrom(a, 11);
		int next = ((Integer) f[1]).intValue();
		blockPredicate((String) f[0]);
		List<String> o = new ArrayList<String>();

		for (int i = 0; i < 11; ++i) {
			o.add(a[i]);
		}

		o.add(next < a.length ? a[next] : "normal");
		o.add(MARK + "filter:" + f[0]);
		return o.toArray(new String[o.size()]);
	}

	/** give <targets> <item>{nbt} [count] -> 1.12's give <player> <item> <count> <data> {nbt}. */
	private static String[] give(String[] a) throws CommandException {
		if (a.length < 3) {
			return a;
		}

		Object[] j = joinFrom(a, 2);
		String item = (String) j[0];
		int next = ((Integer) j[1]).intValue();

		if (!is113Item(item)) {
			return a;
		}

		ItemStack s = itemStack(item, 1);
		List<String> o = new ArrayList<String>();
		o.add(a[0]);
		o.add(a[1]);
		o.add(Item.REGISTRY.getNameForObject(s.getItem()).toString());
		o.add(next < a.length ? a[next] : "1");
		o.add(Integer.toString(s.getMetadata()));

		if (s.hasTagCompound()) {
			o.add(s.getTagCompound().toString());
		}

		return o.toArray(new String[o.size()]);
	}

	/** clear [targets] [item{nbt}] [maxCount] -> 1.12's clear <player> <item> <data> <maxCount> {nbt}. */
	private static String[] clear(String[] a) throws CommandException {
		if (a.length < 3) {
			return a;
		}

		Object[] j = joinFrom(a, 2);
		String item = (String) j[0];
		int next = ((Integer) j[1]).intValue();

		if (!is113Item(item) || item.startsWith("#")) {
			return a;
		}

		ItemStack s = itemStack(item, 1);
		List<String> o = new ArrayList<String>();
		o.add(a[0]);
		o.add(a[1]);
		o.add(Item.REGISTRY.getNameForObject(s.getItem()).toString());
		o.add(s.getHasSubtypes() || s.getMetadata() != 0 ? Integer.toString(s.getMetadata()) : "-1");
		o.add(next < a.length ? a[next] : "-1");

		if (s.hasTagCompound()) {
			o.add(s.getTagCompound().toString());
		}

		return o.toArray(new String[o.size()]);
	}

	/** summon <entity> [pos] [nbt]: 1.20 entity names, and the NBT upgraded. */
	private static String[] summon(String[] a) throws CommandException {
		if (a.length < 2) {
			return a;
		}

		String[] o = a.clone();
		String id = EntityList.aeroModernName(a[1]);
		o[1] = id;

		if (a.length > 5) {
			String nbt = CommandBase.buildString(a, 5);
			List<String> l = new ArrayList<String>();

			for (int i = 0; i < 5; ++i) {
				l.add(o[i]);
			}

			l.add(upgradeNbt(parseNbt(nbt)).toString());
			return l.toArray(new String[l.size()]);
		}

		return o;
	}

	/** effect give|clear (1.13) -> 1.12's effect <player> <effect> [seconds] [amplifier] [hide] / clear. */
	private static String[] effect(String[] a) {
		if (a.length >= 2 && a[1].equals("give") && a.length >= 4) {
			List<String> o = new ArrayList<String>();
			o.add("effect");

			for (int i = 2; i < a.length; ++i) {
				o.add(i == 4 && a[i].equals("infinite") ? "1000000" : a[i]);
			}

			return o.toArray(new String[o.size()]);
		} else if (a.length >= 2 && a[1].equals("clear")) {
			String target = a.length > 2 ? a[2] : "@s";
			return a.length > 3 ? new String[] { "effect", target, a[3], "0" } : new String[] { "effect", target, "clear" };
		}

		return a;
	}

	/** tp <targets> <pos> facing <pos> | facing entity <target> [eyes|feet] -> 1.12's tp <target> <pos> <yaw> <pitch>. */
	private static String[] teleport(ICommandSender sender, String[] a) throws CommandException {
		int f = -1;

		for (int i = 1; i < a.length; ++i) {
			if (a[i].equals("facing")) {
				f = i;
			}
		}

		if (f < 0 || f < 4) {
			return a;
		}

		boolean hasTarget = f == 5;
		int c = hasTarget ? 2 : 1;
		Entity mover = hasTarget ? EntitySelector.matchOneEntity(sender, a[1], Entity.class) : sender.getCommandSenderEntity();
		Vec3d base = mover != null ? mover.getPositionVector() : sender.getPositionVector();
		double x = CommandBase.parseDouble(base.xCoord, a[c], true);
		double y = CommandBase.parseDouble(base.yCoord, a[c + 1], false);
		double z = CommandBase.parseDouble(base.zCoord, a[c + 2], true);
		Vec3d look;

		if (f + 1 < a.length && a[f + 1].equals("entity")) {
			Entity t = CommandBase.getEntity(sender.getServer(), sender, a[f + 2]);
			boolean eyes = !(f + 3 < a.length && a[f + 3].equals("feet"));
			look = new Vec3d(t.posX, t.posY + (eyes ? (double) t.getEyeHeight() : 0.0D), t.posZ);
		} else {
			look = new Vec3d(CommandBase.parseDouble(x, a[f + 1], true), CommandBase.parseDouble(y, a[f + 2], false),
					CommandBase.parseDouble(z, a[f + 3], true));
		}

		double eye = mover != null ? (double) mover.getEyeHeight() : 0.0D;
		float[] rot = facing(new Vec3d(x, y + eye, z), look);
		List<String> o = new ArrayList<String>();
		o.add(a[0]);

		if (hasTarget) {
			o.add(a[1]);
		} else {
			o.add("@s");
		}

		o.add(Double.toString(x));
		o.add(Double.toString(y));
		o.add(Double.toString(z));
		o.add(Float.toString(rot[0]));
		o.add(Float.toString(rot[1]));
		return o.toArray(new String[o.size()]);
	}

	/** The words of a command, without a marked word (marks are read with {@link #marked}). */
	public static String[] unmarked(String[] args) {
		List<String> o = new ArrayList<String>();

		for (String a : args) {
			if (!a.startsWith(MARK)) {
				o.add(a);
			}
		}

		return o.toArray(new String[o.size()]);
	}

	@Nullable
	public static String marked(String[] args, String key) {
		for (String a : args) {
			if (a.startsWith(MARK + key + ":")) {
				return a.substring(MARK.length() + key.length() + 1);
			}
		}

		return null;
	}

	// ---------------------------------------------------------------- 1.20 biome names

	private static final String[][] BIOMES = { { "windswept_hills", "extreme_hills" }, { "swamp", "swampland" }, { "nether_wastes", "hell" },
			{ "the_end", "sky" }, { "snowy_plains", "ice_flats" }, { "mushroom_fields", "mushroom_island" }, { "beach", "beaches" },
			{ "sparse_jungle", "jungle_edge" }, { "stony_shore", "stone_beach" }, { "snowy_beach", "cold_beach" }, { "dark_forest", "roofed_forest" },
			{ "snowy_taiga", "taiga_cold" }, { "old_growth_pine_taiga", "redwood_taiga" }, { "windswept_forest", "extreme_hills_with_trees" },
			{ "savanna_plateau", "savanna_rock" }, { "badlands", "mesa" }, { "wooded_badlands", "mesa_rock" }, { "the_void", "void" },
			{ "sunflower_plains", "mutated_plains" }, { "windswept_gravelly_hills", "mutated_extreme_hills" }, { "flower_forest", "mutated_forest" },
			{ "ice_spikes", "mutated_ice_flats" }, { "old_growth_birch_forest", "mutated_birch_forest" },
			{ "old_growth_spruce_taiga", "mutated_redwood_taiga" }, { "windswept_savanna", "mutated_savanna" }, { "eroded_badlands", "mutated_mesa" } };

	/** A 1.20 biome name as this game's biome (null if it has none). */
	@Nullable
	public static net.minecraft.world.biome.Biome biome(String name) {
		String n = strip(name);

		for (String[] b : BIOMES) {
			if (b[0].equals(n)) {
				n = b[1];
				break;
			}
		}

		ResourceLocation r = new ResourceLocation(n);
		return net.minecraft.world.biome.Biome.REGISTRY.containsKey(r) ? net.minecraft.world.biome.Biome.REGISTRY.getObject(r) : null;
	}

	/** This game's biome's 1.20 name. */
	public static String biomeName(net.minecraft.world.biome.Biome b) {
		ResourceLocation r = net.minecraft.world.biome.Biome.REGISTRY.getNameForObject(b);
		String n = r == null ? "plains" : r.getResourcePath();

		for (String[] x : BIOMES) {
			if (x[1].equals(n)) {
				return "minecraft:" + x[0];
			}
		}

		return "minecraft:" + n;
	}

	static boolean isAir(IBlockState s) {
		return s.getBlock() == Blocks.AIR;
	}
}
