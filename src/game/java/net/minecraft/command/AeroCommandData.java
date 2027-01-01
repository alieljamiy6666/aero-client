package net.minecraft.command;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftUUID;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagLong;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.BossInfo;
import net.minecraft.world.BossInfoServer;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.storage.WorldSavedData;

/**
 * Aero Client (Minecraft 1.20 batch 17): what 1.13+'s commands keep with the world: /data storage, /bossbar's
 * bars, /schedule's functions and /forceload's chunks. Saved in the overworld's data folder.
 */
public class AeroCommandData extends WorldSavedData {
	public static final String NAME = "aero_commands";

	public final Map<String, NBTTagCompound> storage = new LinkedHashMap<String, NBTTagCompound>();
	public final Map<String, Bar> bars = new LinkedHashMap<String, Bar>();
	/** Scheduled functions: id -> game times (a function can be scheduled for several times with append). */
	public final Map<String, List<Long>> schedules = new LinkedHashMap<String, List<Long>>();
	/** Forced chunks of each dimension. */
	public final Map<Integer, Set<Long>> forced = new HashMap<Integer, Set<Long>>();

	private static AeroCommandData instance;
	private static MinecraftServer instanceServer;

	public AeroCommandData(String name) {
		super(name);
	}

	/** A 1.13 boss bar: its BossInfoServer and the players it shows to. */
	public static class Bar {
		public final String id;
		public final BossInfoServer info;
		public int value, max = 100;
		public final Set<EaglercraftUUID> players = new HashSet<EaglercraftUUID>();
		public String nameJson;

		Bar(String id, ITextComponent name) {
			this.id = id;
			this.info = new BossInfoServer(name, BossInfo.Color.WHITE, BossInfo.Overlay.PROGRESS);
			this.nameJson = ITextComponent.Serializer.componentToJson(name);
		}

		public void update() {
			this.info.setPercent(this.max <= 0 ? 0.0F : Math.min(1.0F, (float) this.value / (float) this.max));
		}
	}

	public static AeroCommandData get(MinecraftServer server) {
		if (instance != null && instanceServer == server) {
			return instance;
		}

		WorldServer w = server.worldServerForDimension(0);
		AeroCommandData d = (AeroCommandData) w.getMapStorage().getOrLoadData(AeroCommandData.class, NAME);

		if (d == null) {
			d = new AeroCommandData(NAME);
			w.getMapStorage().setData(NAME, d);
		}

		instance = d;
		instanceServer = server;
		return d;
	}

	@Nullable
	public static AeroCommandData getIfLoaded(World world) {
		return instance != null && world.getMinecraftServer() == instanceServer ? instance : null;
	}

	public Bar addBar(String id, ITextComponent name) {
		Bar b = new Bar(id, name);
		b.update();
		this.bars.put(id, b);
		this.markDirty();
		return b;
	}

	// ---------------------------------------------------------------- each server tick

	/** Runs due scheduled functions, keeps boss bars shown to their players and forced chunks loaded. */
	public void tick(MinecraftServer server) {
		long now = server.worldServerForDimension(0).getTotalWorldTime();

		if (!this.schedules.isEmpty()) {
			List<String> due = new ArrayList<String>();

			for (Map.Entry<String, List<Long>> e : this.schedules.entrySet()) {
				for (Long t : new ArrayList<Long>(e.getValue())) {
					if (t.longValue() <= now) {
						e.getValue().remove(t);
						due.add(e.getKey());
					}
				}
			}

			this.schedules.values().removeIf(l -> l.isEmpty());

			for (String id : due) {
				List<net.minecraft.command.FunctionObject> fs = new ArrayList<net.minecraft.command.FunctionObject>();

				if (id.startsWith("#")) {
					fs.addAll(server.func_193030_aL().aeroTag(new ResourceLocation(id.substring(1)))); // (batch 18)
				} else if (server.func_193030_aL().func_193058_a(new ResourceLocation(id)) != null) {
					fs.add(server.func_193030_aL().func_193058_a(new ResourceLocation(id)));
				}

				for (net.minecraft.command.FunctionObject f : fs) {
					server.func_193030_aL().func_194019_a(f, CommandSenderWrapper.func_193998_a(server).func_193999_a(2).func_194001_a(false));
				}

				this.markDirty();
			}
		}

		this.syncBars(server);

		if (now % 20L == 0L) {
			for (Map.Entry<Integer, Set<Long>> e : this.forced.entrySet()) {
				WorldServer w = server.worldServerForDimension(e.getKey().intValue());

				for (Long c : e.getValue()) {
					int x = (int) (long) c.longValue(), z = (int) (c.longValue() >> 32);

					for (int dx = -2; dx <= 2; ++dx) {
						for (int dz = -2; dz <= 2; ++dz) {
							w.getChunkProvider().provideChunk(x + dx, z + dz);
						}
					}
				}
			}
		}
	}

	/** Shows each boss bar to its players who are online (and to no one else). */
	public void syncBars(MinecraftServer server) {
		List<EntityPlayerMP> online = server.getPlayerList().getPlayerList();

		for (Bar b : this.bars.values()) {
			for (EntityPlayerMP p : new ArrayList<EntityPlayerMP>(b.info.getPlayers())) {
				if (!online.contains(p) || !b.players.contains(p.getUniqueID())) {
					b.info.removePlayer(p);
				}
			}

			for (EntityPlayerMP p : online) {
				if (b.players.contains(p.getUniqueID()) && !b.info.getPlayers().contains(p)) {
					b.info.addPlayer(p);
				}
			}
		}
	}

	/** Whether a chunk must stay loaded: forced, or within 2 chunks of a forced one (so its mobs tick, as in 1.20). */
	public static boolean keepsLoaded(World world, int x, int z) {
		AeroCommandData d = getIfLoaded(world);

		if (d == null) {
			return false;
		}

		Set<Long> s = d.forced.get(Integer.valueOf(world.provider.getDimensionType().getId()));

		if (s == null || s.isEmpty()) {
			return false;
		}

		for (int dx = -2; dx <= 2; ++dx) {
			for (int dz = -2; dz <= 2; ++dz) {
				if (s.contains(Long.valueOf(ChunkPos.asLong(x + dx, z + dz)))) {
					return true;
				}
			}
		}

		return false;
	}

	// ---------------------------------------------------------------- saving

	public void readFromNBT(NBTTagCompound tag) {
		this.storage.clear();
		NBTTagCompound st = tag.getCompoundTag("storage");

		for (String k : st.getKeySet()) {
			this.storage.put(k, st.getCompoundTag(k));
		}

		this.bars.clear();
		NBTTagCompound bs = tag.getCompoundTag("bossbars");

		for (String k : bs.getKeySet()) {
			NBTTagCompound b = bs.getCompoundTag(k);
			ITextComponent name;

			try {
				name = ITextComponent.Serializer.jsonToComponent(b.getString("Name"));
			} catch (Exception e) {
				name = new TextComponentString(k);
			}

			Bar bar = new Bar(k, name == null ? new TextComponentString(k) : name);
			bar.value = b.getInteger("Value");
			bar.max = b.getInteger("Max");
			bar.info.setVisible(b.getBoolean("Visible"));
			bar.info.setColor(BossInfo.Color.values()[Math.max(0, Math.min(BossInfo.Color.values().length - 1, b.getInteger("Color")))]);
			bar.info.setOverlay(BossInfo.Overlay.values()[Math.max(0, Math.min(BossInfo.Overlay.values().length - 1, b.getInteger("Overlay")))]);
			NBTTagList ps = b.getTagList("Players", 10);

			for (int i = 0; i < ps.tagCount(); ++i) {
				NBTTagCompound p = ps.getCompoundTagAt(i);
				bar.players.add(new EaglercraftUUID(p.getLong("M"), p.getLong("L")));
			}

			bar.update();
			this.bars.put(k, bar);
		}

		this.schedules.clear();
		NBTTagCompound sc = tag.getCompoundTag("schedules");

		for (String k : sc.getKeySet()) {
			NBTTagList l = sc.getTagList(k, 4);
			List<Long> times = new ArrayList<Long>();

			for (int i = 0; i < l.tagCount(); ++i) {
				times.add(Long.valueOf(((NBTTagLong) l.get(i)).getLong()));
			}

			this.schedules.put(k, times);
		}

		this.forced.clear();
		NBTTagCompound fo = tag.getCompoundTag("forced");

		for (String k : fo.getKeySet()) {
			Set<Long> set = new HashSet<Long>();
			NBTTagList l = fo.getTagList(k, 4);

			for (int i = 0; i < l.tagCount(); ++i) {
				set.add(Long.valueOf(((NBTTagLong) l.get(i)).getLong()));
			}

			this.forced.put(Integer.valueOf(Integer.parseInt(k)), set);
		}
	}

	public NBTTagCompound writeToNBT(NBTTagCompound tag) {
		NBTTagCompound st = new NBTTagCompound();

		for (Map.Entry<String, NBTTagCompound> e : this.storage.entrySet()) {
			st.setTag(e.getKey(), e.getValue());
		}

		tag.setTag("storage", st);
		NBTTagCompound bs = new NBTTagCompound();

		for (Bar b : this.bars.values()) {
			NBTTagCompound t = new NBTTagCompound();
			t.setString("Name", b.nameJson);
			t.setInteger("Value", b.value);
			t.setInteger("Max", b.max);
			t.setBoolean("Visible", b.info.aeroIsVisible());
			t.setInteger("Color", b.info.getColor().ordinal());
			t.setInteger("Overlay", b.info.getOverlay().ordinal());
			NBTTagList ps = new NBTTagList();

			for (EaglercraftUUID u : b.players) {
				NBTTagCompound p = new NBTTagCompound();
				p.setLong("M", u.getMostSignificantBits());
				p.setLong("L", u.getLeastSignificantBits());
				ps.appendTag(p);
			}

			t.setTag("Players", ps);
			bs.setTag(b.id, t);
		}

		tag.setTag("bossbars", bs);
		NBTTagCompound sc = new NBTTagCompound();

		for (Map.Entry<String, List<Long>> e : this.schedules.entrySet()) {
			NBTTagList l = new NBTTagList();

			for (Long t : e.getValue()) {
				l.appendTag(new NBTTagLong(t.longValue()));
			}

			sc.setTag(e.getKey(), l);
		}

		tag.setTag("schedules", sc);
		NBTTagCompound fo = new NBTTagCompound();

		for (Map.Entry<Integer, Set<Long>> e : this.forced.entrySet()) {
			NBTTagList l = new NBTTagList();

			for (Long c : e.getValue()) {
				l.appendTag(new NBTTagLong(c.longValue()));
			}

			fo.setTag(Integer.toString(e.getKey().intValue()), l);
		}

		tag.setTag("forced", fo);
		return tag;
	}
}
