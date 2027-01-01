package net.minecraft.advancements;

import com.google.common.collect.Maps;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.IOUtils;
import net.lax1dude.eaglercraft.internal.vfs2.VFile2;
import net.minecraft.command.FunctionObject;
import net.minecraft.command.ICommandManager;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ITickable;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class FunctionManager implements ITickable {
	private static final Logger field_193067_a = LogManager.getLogger();
	private final VFile2 field_193068_b;
	private final MinecraftServer field_193069_c;
	private final Map<ResourceLocation, FunctionObject> field_193070_d = Maps
			.<ResourceLocation, FunctionObject>newHashMap();
	private String field_193071_e = "-";
	private FunctionObject field_193072_f;
	private final ArrayDeque<FunctionManager.QueuedCommand> field_194020_g = new ArrayDeque<FunctionManager.QueuedCommand>();
	private boolean field_194021_h = false;
	private final ICommandSender field_193073_g = new ICommandSender() {
		public String getName() {
			return FunctionManager.this.field_193071_e;
		}

		public boolean canCommandSenderUseCommand(int permLevel, String commandName) {
			return permLevel <= 2;
		}

		public World getEntityWorld() {
			return FunctionManager.this.field_193069_c.worldServers[0];
		}

		public MinecraftServer getServer() {
			return FunctionManager.this.field_193069_c;
		}
	};

	public FunctionManager(@Nullable VFile2 p_i47517_1_, MinecraftServer p_i47517_2_) {
		this.field_193068_b = p_i47517_1_;
		this.field_193069_c = p_i47517_2_;
		this.func_193059_f();
	}

	@Nullable
	public FunctionObject func_193058_a(ResourceLocation p_193058_1_) {
		return this.field_193070_d.get(p_193058_1_);
	}

	public ICommandManager func_193062_a() {
		return this.field_193069_c.getCommandManager();
	}

	public int func_193065_c() {
		return this.field_193069_c.worldServers[0].getGameRules().getInt("maxCommandChainLength");
	}

	public Map<ResourceLocation, FunctionObject> func_193066_d() {
		return this.field_193070_d;
	}

	/**
	 * Like the old updateEntity(), except more generic.
	 */
	public void update() {
		// Aero Client (Minecraft 1.20 batch 18): the data packs' #minecraft:load functions once after the functions
		// are (re)loaded, and their #minecraft:tick functions every tick
		if (this.aeroPostReload) {
			this.aeroPostReload = false;

			for (FunctionObject f : this.aeroTag(new ResourceLocation("minecraft", "load"))) {
				this.func_194019_a(f, this.aeroSender);
			}
		}

		List<FunctionObject> tick = this.aeroTag(new ResourceLocation("minecraft", "tick"));

		for (FunctionObject f : tick) {
			this.func_194019_a(f, this.aeroSender);
		}

		String s = this.field_193069_c.worldServers[0].getGameRules().getString("gameLoopFunction");

		if (!s.equals(this.field_193071_e)) {
			this.field_193071_e = s;
			this.field_193072_f = this.func_193058_a(new ResourceLocation(s));
		}

		if (this.field_193072_f != null) {
			this.func_194019_a(this.field_193072_f, this.field_193073_g);
		}
	}

	public int func_194019_a(FunctionObject p_194019_1_, ICommandSender p_194019_2_) {
		int i = this.func_193065_c();

		if (this.field_194021_h) {
			if (this.field_194020_g.size() < i) {
				this.field_194020_g.addFirst(new FunctionManager.QueuedCommand(this, p_194019_2_,
						new FunctionObject.FunctionEntry(p_194019_1_)));
			}

			return 0;
		} else {
			int l;

			try {
				this.field_194021_h = true;
				int j = 0;
				FunctionObject.Entry[] afunctionobject$entry = p_194019_1_.func_193528_a();

				for (int k = afunctionobject$entry.length - 1; k >= 0; --k) {
					this.field_194020_g
							.push(new FunctionManager.QueuedCommand(this, p_194019_2_, afunctionobject$entry[k]));
				}

				while (true) {
					if (this.field_194020_g.isEmpty()) {
						l = j;
						return l;
					}

					(this.field_194020_g.removeFirst()).func_194222_a(this.field_194020_g, i);
					++j;

					if (j >= i) {
						break;
					}
				}

				l = j;
			} finally {
				this.field_194020_g.clear();
				this.field_194021_h = false;
			}

			return l;
		}
	}

	public void func_193059_f() {
		this.field_193070_d.clear();
		this.field_193072_f = null;
		this.field_193071_e = "-";
		this.func_193061_h();
		this.aeroPostReload = true;
	}

	/** Set when the functions are (re)loaded: the load functions run on the next tick. */
	private boolean aeroPostReload;

	/** Who the load and tick functions run as: the server, at the world's spawn (1.20's function source). */
	private final ICommandSender aeroSender = new ICommandSender() {
		public String getName() {
			return "Server";
		}

		public boolean canCommandSenderUseCommand(int permLevel, String commandName) {
			return permLevel <= 2;
		}

		public World getEntityWorld() {
			return FunctionManager.this.field_193069_c.worldServers[0];
		}

		public net.minecraft.util.math.BlockPos getPosition() {
			return FunctionManager.this.field_193069_c.worldServers[0].getSpawnPoint();
		}

		public net.minecraft.util.math.Vec3d getPositionVector() {
			net.minecraft.util.math.BlockPos p = this.getPosition();
			return new net.minecraft.util.math.Vec3d(p.getX() + 0.5D, p.getY(), p.getZ() + 0.5D);
		}

		public MinecraftServer getServer() {
			return FunctionManager.this.field_193069_c;
		}
	};

	/**
	 * Aero Client (batch 18): a function tag's functions (the data packs' tags/functions, nested tags resolved), or
	 * an empty list.
	 */
	public List<FunctionObject> aeroTag(ResourceLocation id) {
		List<FunctionObject> out = new ArrayList<FunctionObject>();
		this.aeroTag(id, out, new java.util.HashSet<String>());
		return out;
	}

	private void aeroTag(ResourceLocation id, List<FunctionObject> out, java.util.Set<String> seen) {
		net.minecraft.world.storage.AeroDataPacks packs = net.minecraft.world.storage.AeroDataPacks.current();
		net.minecraft.world.storage.AeroDataPacks.Tag t = packs == null ? null : packs.tag("functions", id.toString());

		if (t == null || !seen.add(id.toString())) {
			return;
		}

		for (String v : t.values) {
			if (v.startsWith("#")) {
				this.aeroTag(new ResourceLocation(v.substring(1)), out, seen);
			} else {
				FunctionObject f = this.func_193058_a(new ResourceLocation(v));

				if (f != null && !out.contains(f)) {
					out.add(f);
				} else if (f == null) {
					field_193067_a.warn("Function tag #{} names a function that isn't there: {}", id, v);
				}
			}
		}
	}

	/** Whether the data packs have this function tag. */
	public boolean aeroHasTag(ResourceLocation id) {
		net.minecraft.world.storage.AeroDataPacks packs = net.minecraft.world.storage.AeroDataPacks.current();
		return packs != null && packs.tag("functions", id.toString()) != null;
	}

	// TODO: Support for custom functions
	/*
	 * Will have to generate a json file with every file in the directory for the
	 * custom functions when the resource pack is added to the client
	 */
	private void func_193061_h() {
		// Aero Client (Minecraft 1.20 batch 17): the world's own functions (data/functions/<namespace>/<path>.mcfunction),
		// for /function and /schedule
		if (this.field_193068_b != null) {
			try {
				String base = this.field_193068_b.getPath();

				for (VFile2 file1 : this.field_193068_b.listFiles(true)) {
					String path = file1.getPath();

					if (!path.endsWith(".mcfunction") || !path.startsWith(base)) {
						continue;
					}

					String rel = path.substring(base.length());

					while (rel.startsWith("/")) {
						rel = rel.substring(1);
					}

					String[] astring = rel.substring(0, rel.length() - ".mcfunction".length()).split("/", 2);

					if (astring.length == 2) {
						ResourceLocation resourcelocation = new ResourceLocation(astring[0], astring[1]);

						try {
							this.field_193070_d.put(resourcelocation,
									FunctionObject.func_193527_a(this, java.util.Arrays.asList(file1.getAllLines())));
						} catch (Throwable throwable) {
							field_193067_a.error("Couldn't read custom function " + resourcelocation + " from " + file1, throwable);
						}
					}
				}
			} catch (Throwable t) {
				field_193067_a.error("Couldn't list the world's functions", t);
			}

			if (!this.field_193070_d.isEmpty()) {
				field_193067_a.info("Loaded " + this.field_193070_d.size() + " custom command functions");
			}
		}

		// Aero Client (Minecraft 1.20 batch 18): the data packs' functions (data/<namespace>/functions/...)
		net.minecraft.world.storage.AeroDataPacks packs = net.minecraft.world.storage.AeroDataPacks.current();

		if (packs != null) {
			int n = 0;

			for (Map.Entry<ResourceLocation, byte[]> e : packs.all("functions", ".mcfunction").entrySet()) {
				try {
					String text = new String(e.getValue(), java.nio.charset.StandardCharsets.UTF_8);
					this.field_193070_d.put(e.getKey(), FunctionObject.func_193527_a(this, java.util.Arrays.asList(text.split("\\r?\\n"))));
					++n;
				} catch (Throwable throwable) {
					field_193067_a.error("Couldn't read function " + e.getKey() + " from a data pack", throwable);
				}
			}

			if (n > 0) {
				field_193067_a.info("Loaded " + n + " functions from data packs");
			}
		}
//        if (this.field_193068_b != null)
//        {
//            for (VFile2 file1 : field_193068_b.listFilesToArrayEndsWith(true, "mcfunction"))
//            {
//            	String path = this.field_193068_b.getPath();
//            	String s = this.field_193068_b.getPath().substring(0, path.lastIndexOf("."));
//                String[] astring = s.split("/", 2);
//
//                if (astring.length == 2)
//                {
//                    ResourceLocation resourcelocation = new ResourceLocation(astring[0], astring[1]);
//
//                    try
//                    {
//                        this.field_193070_d.put(resourcelocation, FunctionObject.func_193527_a(this, IOUtils.readLines(file1.getInputStream(), StandardCharsets.UTF_8)));
//                    }
//                    catch (Throwable throwable)
//                    {
//                        field_193067_a.error("Couldn't read custom function " + resourcelocation + " from " + file1, throwable);
//                    }
//                }
//            }
//
//            if (!this.field_193070_d.isEmpty())
//            {
//                field_193067_a.info("Loaded " + this.field_193070_d.size() + " custom command functions");
//            }
//        }
	}

	public static class QueuedCommand {
		private final FunctionManager field_194223_a;
		private final ICommandSender field_194224_b;
		private final FunctionObject.Entry field_194225_c;

		public QueuedCommand(FunctionManager p_i47603_1_, ICommandSender p_i47603_2_,
				FunctionObject.Entry p_i47603_3_) {
			this.field_194223_a = p_i47603_1_;
			this.field_194224_b = p_i47603_2_;
			this.field_194225_c = p_i47603_3_;
		}

		public void func_194222_a(ArrayDeque<FunctionManager.QueuedCommand> p_194222_1_, int p_194222_2_) {
			this.field_194225_c.func_194145_a(this.field_194223_a, this.field_194224_b, p_194222_1_, p_194222_2_);
		}

		public String toString() {
			return this.field_194225_c.toString();
		}
	}
}
