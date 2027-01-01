package net.minecraft.world.storage;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import javax.annotation.Nullable;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

import net.lax1dude.eaglercraft.EaglerInputStream;
import net.lax1dude.eaglercraft.internal.vfs2.VFile2;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20 batch 18): 1.20's data packs. A world's "datapacks" folder holds packs (folders or
 * .zip files with a pack.mcmeta); each one is on or off, in an order (later ones win), kept in level.dat's
 * "DataPacks" as in 1.20. "vanilla" is the game's own data, always there. The packs' files are read into memory
 * when the world starts and on /reload, and the rest of the game asks here for them: functions, loot tables,
 * recipes, predicates, item modifiers, advancements, structures and tags (merged the 1.20 way: a pack's tag adds to
 * the ones before it unless it says "replace"). 1.21's singular folder names (function, loot_table...) are read
 * too.
 */
public final class AeroDataPacks {
	private static final Logger LOGGER = LogManager.getLogger();
	public static final String VANILLA = "vanilla";
	/** 1.20.1's data pack format. */
	public static final int PACK_FORMAT = 15;
	/** A pack sent from the Data Packs screen can be this big at most. */
	public static final int MAX_SIZE = 8 * 1024 * 1024;

	/** 1.21's folder names and the 1.20 ones they are. */
	private static final String[][] SINGULAR = { { "function", "functions" }, { "loot_table", "loot_tables" }, { "recipe", "recipes" },
			{ "predicate", "predicates" }, { "item_modifier", "item_modifiers" }, { "advancement", "advancements" },
			{ "structure", "structures" } };
	private static final String[][] SINGULAR_TAGS = { { "block", "blocks" }, { "item", "items" }, { "entity_type", "entity_types" },
			{ "function", "functions" }, { "fluid", "fluids" }, { "game_event", "game_events" } };

	private static AeroDataPacks current;
	private static int generation;

	/** One pack: its id ("vanilla" or "file/<name>") and its data files (path under data/ -> bytes). */
	public static final class Pack {
		public final String id;
		public final String description;
		public final int format;
		final Map<String, byte[]> files;

		Pack(String id, String description, int format, Map<String, byte[]> files) {
			this.id = id;
			this.description = description;
			this.format = format;
			this.files = files;
		}
	}

	/** A merged tag: its values (ids, or #tags) and whether a pack replaced the game's own values. */
	public static final class Tag {
		public final List<String> values = new ArrayList<String>();
		public boolean replace;
	}

	private final VFile2 dir;
	private final WorldInfo info;
	private final Map<String, Pack> available = new TreeMap<String, Pack>();
	private final List<String> enabled = new ArrayList<String>();
	/** "type" -> id -> bytes, the enabled packs' files merged (type: "functions", "loot_tables", ... with the extension). */
	private final Map<String, Map<ResourceLocation, byte[]>> merged = new HashMap<String, Map<ResourceLocation, byte[]>>();
	/** "tagtype|ns:path" -> merged tag. */
	private final Map<String, Tag> tags = new HashMap<String, Tag>();

	private AeroDataPacks(VFile2 dir, WorldInfo info) {
		this.dir = dir;
		this.info = info;
	}

	/** The packs of the world being played, or null (no world, or the client). */
	@Nullable
	public static AeroDataPacks current() {
		return current;
	}

	/** Changes every time packs are loaded, reloaded or changed: caches of pack data compare it. */
	public static int generation() {
		return generation;
	}

	/** Reads a world's packs (the world starting). */
	public static void load(VFile2 worldDir, WorldInfo info) {
		AeroDataPacks p = new AeroDataPacks(new VFile2(worldDir, "datapacks"), info);

		try {
			p.scan();
			p.order();
			p.merge();
		} catch (Throwable t) {
			LOGGER.error("Couldn't read the world's data packs", t);
		}

		current = p;
		++generation;
	}

	public static void unload() {
		current = null;
		++generation;
	}

	/** /reload: reads the folder again (new packs turn on, like 1.20) and merges again. */
	public void reload() {
		try {
			this.scan();
			this.order();
			this.merge();
		} catch (Throwable t) {
			LOGGER.error("Couldn't reload the world's data packs", t);
		}

		++generation;
	}

	// ---------------------------------------------------------------- reading packs

	private void scan() {
		this.available.clear();
		this.available.put(VANILLA, new Pack(VANILLA, "The default data for Minecraft", PACK_FORMAT, new HashMap<String, byte[]>()));
		String base = this.dir.getPath();
		Map<String, Map<String, byte[]>> folders = new TreeMap<String, Map<String, byte[]>>();

		for (VFile2 f : this.dir.listFiles(true)) {
			String path = f.getPath();

			if (!path.startsWith(base + "/")) {
				continue;
			}

			String rel = path.substring(base.length() + 1);
			int slash = rel.indexOf('/');

			if (slash < 0) {
				if (rel.toLowerCase().endsWith(".zip")) {
					try {
						Map<String, byte[]> files = unzip(f.getAllBytes());

						if (files != null) {
							this.addPack("file/" + rel, files);
						}
					} catch (Throwable t) {
						LOGGER.warn("Couldn't read data pack {}: {}", rel, t.toString());
					}
				}

				continue;
			}

			Map<String, byte[]> m = folders.get(rel.substring(0, slash));

			if (m == null) {
				folders.put(rel.substring(0, slash), m = new HashMap<String, byte[]>());
			}

			m.put(rel.substring(slash + 1), f.getAllBytes());
		}

		for (Map.Entry<String, Map<String, byte[]>> e : folders.entrySet()) {
			if (e.getValue().containsKey("pack.mcmeta")) {
				this.addPack("file/" + e.getKey(), e.getValue());
			}
		}
	}

	/** A .zip's files (path -> bytes), its top folder taken off if the pack is inside one; null if it's no pack. */
	@Nullable
	static Map<String, byte[]> unzip(byte[] zip) throws java.io.IOException {
		Map<String, byte[]> files = new HashMap<String, byte[]>();

		try (ZipInputStream in = new ZipInputStream(new EaglerInputStream(zip))) {
			ZipEntry e;
			byte[] buf = new byte[8192];

			while ((e = in.getNextEntry()) != null) {
				if (e.isDirectory()) {
					continue;
				}

				ByteArrayOutputStream out = new ByteArrayOutputStream();
				int n;

				while ((n = in.read(buf)) > 0) {
					out.write(buf, 0, n);
				}

				files.put(e.getName().replace('\\', '/'), out.toByteArray());
			}
		}

		if (files.containsKey("pack.mcmeta")) {
			return files;
		}

		// (zipped with its folder)
		for (String k : files.keySet()) {
			if (k.endsWith("/pack.mcmeta") && k.indexOf('/') == k.length() - "/pack.mcmeta".length()) {
				String top = k.substring(0, k.indexOf('/') + 1);
				Map<String, byte[]> out = new HashMap<String, byte[]>();

				for (Map.Entry<String, byte[]> f : files.entrySet()) {
					if (f.getKey().startsWith(top)) {
						out.put(f.getKey().substring(top.length()), f.getValue());
					}
				}

				return out;
			}
		}

		return null;
	}

	private void addPack(String id, Map<String, byte[]> files) {
		String desc = "";
		int format = 0;

		try {
			JSONObject meta = new JSONObject(new String(files.get("pack.mcmeta"), StandardCharsets.UTF_8)).getJSONObject("pack");
			format = meta.optInt("pack_format", 0);
			Object d = meta.opt("description");

			if (d instanceof String) {
				desc = (String) d;
			} else if (d != null) {
				try {
					desc = net.minecraft.util.text.ITextComponent.Serializer.jsonToComponent(d.toString()).getUnformattedText();
				} catch (Throwable t) {
					desc = d.toString();
				}
			}
		} catch (Throwable t) {
			LOGGER.warn("Data pack {} has a broken pack.mcmeta: {}", id, t.toString());
		}

		Map<String, byte[]> data = new HashMap<String, byte[]>();

		for (Map.Entry<String, byte[]> e : files.entrySet()) {
			if (e.getKey().startsWith("data/")) {
				data.put(e.getKey().substring(5), e.getValue());
			}
		}

		this.available.put(id, new Pack(id, desc.replace('\n', ' '), format, data));
	}

	/** Puts the packs in level.dat's order; packs new to the world turn on (at the end), as in 1.20. */
	private void order() {
		List<String> on = new ArrayList<String>();
		Set<String> off = new LinkedHashSet<String>();
		NBTTagCompound t = this.info.aeroDataPacks;

		if (t != null) {
			NBTTagList a = t.getTagList("Enabled", 8);

			for (int i = 0; i < a.tagCount(); ++i) {
				String id = a.getStringTagAt(i);

				if (this.available.containsKey(id) && !on.contains(id)) {
					on.add(id);
				}
			}

			NBTTagList b = t.getTagList("Disabled", 8);

			for (int i = 0; i < b.tagCount(); ++i) {
				off.add(b.getStringTagAt(i));
			}
		}

		if (!on.contains(VANILLA) && !off.contains(VANILLA)) {
			on.add(0, VANILLA);
		}

		for (String id : this.available.keySet()) {
			if (!on.contains(id) && !off.contains(id)) {
				on.add(id);
			}
		}

		this.enabled.clear();
		this.enabled.addAll(on);
		this.save();
	}

	private void save() {
		NBTTagCompound t = new NBTTagCompound();
		NBTTagList on = new NBTTagList(), off = new NBTTagList();

		for (String id : this.enabled) {
			on.appendTag(new NBTTagString(id));
		}

		for (String id : this.available.keySet()) {
			if (!this.enabled.contains(id)) {
				off.appendTag(new NBTTagString(id));
			}
		}

		t.setTag("Enabled", on);
		t.setTag("Disabled", off);
		this.info.aeroDataPacks = t;
	}

	static String folder(String f) {
		for (String[] s : SINGULAR) {
			if (s[0].equals(f)) {
				return s[1];
			}
		}

		return f;
	}

	static String tagFolder(String f) {
		for (String[] s : SINGULAR_TAGS) {
			if (s[0].equals(f)) {
				return s[1];
			}
		}

		return f;
	}

	private void merge() {
		this.merged.clear();
		this.tags.clear();

		for (String id : this.enabled) {
			Pack p = this.available.get(id);

			if (p == null) {
				continue;
			}

			for (Map.Entry<String, byte[]> e : new TreeMap<String, byte[]>(p.files).entrySet()) {
				String[] parts = e.getKey().split("/", 3); // ns, folder, rest

				if (parts.length < 3 || parts[0].isEmpty()) {
					continue;
				}

				String ns = parts[0], folder = folder(parts[1]), rest = parts[2];

				if (folder.equals("tags")) {
					this.mergeTag(id, ns, rest, e.getValue());
					continue;
				}

				if (folder.equals("worldgen")) {
					// (worldgen/biome... : kept by path, e.g. for biome tags; not generated from)
					int s = rest.indexOf('/');

					if (s < 0) {
						continue;
					}

					folder = "worldgen/" + rest.substring(0, s);
					rest = rest.substring(s + 1);
				}

				int dot = rest.lastIndexOf('.');

				if (dot < 0) {
					continue;
				}

				String type = folder + rest.substring(dot);

				try {
					ResourceLocation rl = new ResourceLocation(ns, rest.substring(0, dot));
					Map<ResourceLocation, byte[]> m = this.merged.get(type);

					if (m == null) {
						this.merged.put(type, m = new LinkedHashMap<ResourceLocation, byte[]>());
					}

					m.put(rl, e.getValue());
				} catch (Throwable t) {
					LOGGER.warn("Bad file name in data pack {}: {}", id, e.getKey());
				}
			}
		}

		int files = 0;

		for (Map<ResourceLocation, byte[]> m : this.merged.values()) {
			files += m.size();
		}

		LOGGER.info("Data packs: {} on ({} files, {} tags)", this.enabled, files, this.tags.size());
	}

	private void mergeTag(String pack, String ns, String rest, byte[] bytes) {
		if (!rest.endsWith(".json")) {
			return;
		}

		String path = rest.substring(0, rest.length() - 5);
		String type;
		int s = path.indexOf('/');

		if (s < 0) {
			return;
		}

		if (path.startsWith("worldgen/")) {
			int s2 = path.indexOf('/', 9);

			if (s2 < 0) {
				return;
			}

			type = path.substring(0, s2);
			path = path.substring(s2 + 1);
		} else {
			type = tagFolder(path.substring(0, s));
			path = path.substring(s + 1);
		}

		try {
			JSONObject j = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
			String key = type + "|" + ns + ":" + path;
			Tag t = this.tags.get(key);

			if (t == null || j.optBoolean("replace", false)) {
				if (t == null) {
					this.tags.put(key, t = new Tag());
				}

				t.values.clear();
				t.replace |= j.optBoolean("replace", false);
			}

			JSONArray values = j.optJSONArray("values");

			for (int i = 0; values != null && i < values.length(); ++i) {
				Object v = values.get(i);
				String id = v instanceof JSONObject ? ((JSONObject) v).getString("id") : v.toString();

				if (!t.values.contains(id)) {
					t.values.add(id);
				}
			}
		} catch (Throwable t) {
			LOGGER.warn("Couldn't read tag {}:{} in data pack {}: {}", ns, rest, pack, t.toString());
		}
	}

	// ---------------------------------------------------------------- the packs

	public List<String> enabled() {
		return Collections.unmodifiableList(this.enabled);
	}

	/** The packs that are there but off. */
	public List<String> availableIds() {
		List<String> out = new ArrayList<String>();

		for (String id : this.available.keySet()) {
			if (!this.enabled.contains(id)) {
				out.add(id);
			}
		}

		return out;
	}

	public List<String> allIds() {
		return new ArrayList<String>(this.available.keySet());
	}

	@Nullable
	public Pack pack(String id) {
		return this.available.get(id);
	}

	public boolean isEnabled(String id) {
		return this.enabled.contains(id);
	}

	/**
	 * Turns a pack on: where is "first", "last" (the default), "before" or "after" (other: the pack it goes next
	 * to). Reloads the data.
	 */
	public void enable(String id, String where, @Nullable String other) {
		this.enabled.remove(id);

		if ("first".equals(where)) {
			this.enabled.add(0, id);
		} else if (("before".equals(where) || "after".equals(where)) && other != null && this.enabled.contains(other)) {
			this.enabled.add(this.enabled.indexOf(other) + ("after".equals(where) ? 1 : 0), id);
		} else {
			this.enabled.add(id);
		}

		this.save();
		this.merge();
		++generation;
	}

	public void disable(String id) {
		this.enabled.remove(id);
		this.save();
		this.merge();
		++generation;
	}

	/**
	 * Adds a pack (a .zip) to the world's datapacks folder, from the Data Packs screen; it turns on. Returns its id,
	 * or null if it isn't a data pack.
	 */
	@Nullable
	public String add(String fileName, byte[] zip) {
		Map<String, byte[]> files;

		try {
			files = unzip(zip);
		} catch (Throwable t) {
			files = null;
		}

		if (files == null) {
			return null;
		}

		String name = fileName.replaceAll("[^A-Za-z0-9 _.()+-]", "_").trim();

		if (name.isEmpty() || name.startsWith(".")) {
			name = "pack" + name;
		}

		if (!name.toLowerCase().endsWith(".zip")) {
			name += ".zip";
		}

		new VFile2(this.dir, name).setAllBytes(zip);
		String id = "file/" + name;
		NBTTagCompound t = this.info.aeroDataPacks;

		if (t != null) {
			// (added again after being turned off: on again)
			NBTTagList off = t.getTagList("Disabled", 8), keep = new NBTTagList();

			for (int i = 0; i < off.tagCount(); ++i) {
				if (!off.getStringTagAt(i).equals(id)) {
					keep.appendTag(new NBTTagString(off.getStringTagAt(i)));
				}
			}

			t.setTag("Disabled", keep);
		}

		this.reload();
		return id;
	}

	// ---------------------------------------------------------------- their files

	/** Every file of a type with the extension (".json", ".mcfunction", ".nbt"), by id, in pack order. */
	public Map<ResourceLocation, byte[]> all(String type, String ext) {
		Map<ResourceLocation, byte[]> m = this.merged.get(type + ext);
		return m == null ? Collections.<ResourceLocation, byte[]>emptyMap() : m;
	}

	@Nullable
	public byte[] get(String type, ResourceLocation id, String ext) {
		return this.all(type, ext).get(id);
	}

	/** A file as JSON, or null if no pack has it (or it's broken: logged). */
	@Nullable
	public JSONObject json(String type, ResourceLocation id) {
		byte[] b = this.get(type, id, ".json");

		if (b == null) {
			return null;
		}

		try {
			return new JSONObject(new String(b, StandardCharsets.UTF_8));
		} catch (Throwable t) {
			LOGGER.error("Couldn't read {} {} from a data pack: {}", type, id, t.toString());
			return null;
		}
	}

	/** A tag the packs have ("blocks", "items", "entity_types", "functions", "worldgen/biome"), or null. */
	@Nullable
	public Tag tag(String type, String id) {
		String s = id.startsWith("#") ? id.substring(1) : id;
		return this.tags.get(type + "|" + new ResourceLocation(s));
	}

	/** The ids of the packs' tags of a type. */
	public List<String> tagIds(String type) {
		List<String> out = new ArrayList<String>();

		for (String k : this.tags.keySet()) {
			if (k.startsWith(type + "|")) {
				out.add(k.substring(type.length() + 1));
			}
		}

		Collections.sort(out);
		return out;
	}
}
