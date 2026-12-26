package net.aeroclient.replay;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

import net.lax1dude.eaglercraft.EaglerZLIB;

/**
 * A recording: who was there (players and mobs near you), where each one was every tick, and the blocks that
 * changed. It plays back in the world it was recorded in (the world itself isn't copied, so files stay small).
 */
public final class Replay {

	public static final int MAGIC = 0x41524550; // "AREP"
	/** 2: off-hand items, armor, emotes, and your hotbar, hearts, hunger and XP (for the You camera). */
	public static final int VERSION = 2;

	/** Someone in the recording. */
	public static final class Actor {
		public final int id;
		/** 0 a player, 1 a mob. */
		public final byte kind;
		/** A player's name, or a mob's type (like "minecraft:zombie"). */
		public final String name;
		public final boolean self;

		public Actor(int id, byte kind, String name, boolean self) {
			this.id = id;
			this.kind = kind;
			this.name = name;
			this.self = self;
		}
	}

	/** Where one actor was in one tick. */
	public static final class State {
		public int actor;
		public double x, y, z;
		public float yaw, pitch, headYaw;
		/** 1 sneaking, 2 started swinging an arm, 4 hurt, 8 on the ground, 16 sprinting, 32 on fire. */
		public int flags;
		public short item, itemMeta;
		/** The item in the other hand, and the armor worn (head, chest, legs, feet: item ids, 0 for none). */
		public short offItem, offMeta;
		public short[] armor;
		/** An emote being played (1 to 8, 0 for none) and how long it's been playing, in ticks. */
		public byte emote;
		public short emoteAge;
		/** Only for you: what your screen showed (hotbar, hearts, hunger, armor, XP). */
		public Hud hud;
	}

	/** What your screen showed in a tick: the hotbar and the bars above it. */
	public static final class Hud {
		public final short[] items = new short[9], metas = new short[9];
		public final byte[] counts = new byte[9];
		/** One bit per hotbar slot: the item is enchanted (it shimmers). */
		public int glint;
		public byte slot;
		public float health, maxHealth, absorption, xp;
		public byte food, armor;
		public short level;
		/** True in Creative or Spectator (no hearts or hunger). */
		public boolean creative;

		public boolean same(Hud o) {
			return o != null && java.util.Arrays.equals(this.items, o.items) && java.util.Arrays.equals(this.metas, o.metas)
					&& java.util.Arrays.equals(this.counts, o.counts) && this.glint == o.glint && this.slot == o.slot
					&& this.health == o.health && this.maxHealth == o.maxHealth && this.absorption == o.absorption && this.xp == o.xp
					&& this.food == o.food && this.armor == o.armor && this.level == o.level && this.creative == o.creative;
		}

		void write(DataOutputStream o) throws IOException {
			for (int i = 0; i < 9; i++) {
				o.writeShort(this.items[i]);
				if (this.items[i] != 0) {
					o.writeShort(this.metas[i]);
					o.writeByte(this.counts[i]);
				}
			}
			o.writeShort(this.glint);
			o.writeByte(this.slot);
			o.writeFloat(this.health);
			o.writeFloat(this.maxHealth);
			o.writeFloat(this.absorption);
			o.writeFloat(this.xp);
			o.writeByte(this.food);
			o.writeByte(this.armor);
			o.writeShort(this.level);
			o.writeBoolean(this.creative);
		}

		static Hud read(DataInputStream i) throws IOException {
			Hud h = new Hud();
			for (int k = 0; k < 9; k++) {
				h.items[k] = i.readShort();
				if (h.items[k] != 0) {
					h.metas[k] = i.readShort();
					h.counts[k] = i.readByte();
				}
			}
			h.glint = i.readShort() & 0x1FF;
			h.slot = (byte) Math.max(0, Math.min(8, i.readByte()));
			h.health = i.readFloat();
			h.maxHealth = i.readFloat();
			h.absorption = i.readFloat();
			h.xp = i.readFloat();
			h.food = i.readByte();
			h.armor = i.readByte();
			h.level = i.readShort();
			h.creative = i.readBoolean();
			return h;
		}
	}

	/** A block that changed in a tick. */
	public static final class BlockChange {
		public final int tick, x, y, z, before, after;

		public BlockChange(int tick, int x, int y, int z, int before, int after) {
			this.tick = tick;
			this.x = x;
			this.y = y;
			this.z = z;
			this.before = before;
			this.after = after;
		}
	}

	/** Where it was recorded: a world's name or "server", and the dimension. */
	public String place = "", placeKey = "";
	public int dimension;
	public long recordedAt;
	/** Replay Editor: the keyframes and marks (JSON), or null; and the saved replay's name, or null if not saved. */
	public String edits, savedName;
	public final List<Actor> actors = new ArrayList<>();
	/** One list of states per tick. */
	public final List<State[]> ticks = new ArrayList<>();
	public final List<BlockChange> blocks = new ArrayList<>();

	public int length() {
		return this.ticks.size();
	}

	public Actor actor(int id) {
		for (Actor a : this.actors) {
			if (a.id == id) {
				return a;
			}
		}
		return null;
	}

	public State stateOf(int tick, int actor) {
		if (tick < 0 || tick >= this.ticks.size()) {
			return null;
		}
		for (State s : this.ticks.get(tick)) {
			if (s.actor == actor) {
				return s;
			}
		}
		return null;
	}

	/** The recorded player (you), or null. */
	public Actor self() {
		for (Actor a : this.actors) {
			if (a.self) {
				return a;
			}
		}
		return null;
	}

	// ---------------- files ----------------

	public byte[] write() throws IOException {
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		DataOutputStream d = new DataOutputStream(bytes);
		d.writeInt(MAGIC);
		d.writeInt(VERSION);
		OutputStream z = EaglerZLIB.newDeflaterOutputStream(bytes);
		DataOutputStream o = new DataOutputStream(z);
		o.writeUTF(this.place);
		o.writeUTF(this.placeKey);
		o.writeInt(this.dimension);
		o.writeLong(this.recordedAt);
		o.writeInt(this.actors.size());
		for (Actor a : this.actors) {
			o.writeInt(a.id);
			o.writeByte(a.kind);
			o.writeUTF(a.name);
			o.writeBoolean(a.self);
		}
		o.writeInt(this.ticks.size());
		for (State[] t : this.ticks) {
			o.writeShort(t.length);
			for (State s : t) {
				o.writeInt(s.actor);
				o.writeDouble(s.x);
				o.writeDouble(s.y);
				o.writeDouble(s.z);
				o.writeFloat(s.yaw);
				o.writeFloat(s.pitch);
				o.writeFloat(s.headYaw);
				o.writeByte(s.flags);
				o.writeShort(s.item);
				o.writeShort(s.itemMeta);
				// version 2: what's extra, then the extras (most actors have none, so files stay small)
				int extra = (s.offItem != 0 ? 1 : 0) | (s.armor != null ? 2 : 0) | (s.emote != 0 ? 4 : 0) | (s.hud != null ? 8 : 0);
				o.writeByte(extra);
				if (s.offItem != 0) {
					o.writeShort(s.offItem);
					o.writeShort(s.offMeta);
				}
				if (s.armor != null) {
					for (int k = 0; k < 4; k++) {
						o.writeShort(s.armor[k]);
					}
				}
				if (s.emote != 0) {
					o.writeByte(s.emote);
					o.writeShort(s.emoteAge);
				}
				if (s.hud != null) {
					s.hud.write(o);
				}
			}
		}
		o.writeInt(this.blocks.size());
		for (BlockChange b : this.blocks) {
			o.writeInt(b.tick);
			o.writeInt(b.x);
			o.writeShort(b.y);
			o.writeInt(b.z);
			o.writeInt(b.before);
			o.writeInt(b.after);
		}
		o.flush();
		z.close();
		return bytes.toByteArray();
	}

	public static Replay read(byte[] file) throws IOException {
		DataInputStream d = new DataInputStream(new ByteArrayInputStream(file));
		if (d.readInt() != MAGIC) {
			throw new IOException("not a replay");
		}
		int version = d.readInt();
		if (version > VERSION) {
			throw new IOException("made by a newer Aero Client");
		}
		InputStream z = EaglerZLIB.newInflaterInputStream(d);
		DataInputStream i = new DataInputStream(z);
		Replay r = new Replay();
		r.place = i.readUTF();
		r.placeKey = i.readUTF();
		r.dimension = i.readInt();
		r.recordedAt = i.readLong();
		int na = i.readInt();
		for (int k = 0; k < na; k++) {
			r.actors.add(new Actor(i.readInt(), i.readByte(), i.readUTF(), i.readBoolean()));
		}
		int nt = i.readInt();
		for (int k = 0; k < nt; k++) {
			State[] t = new State[i.readShort()];
			for (int j = 0; j < t.length; j++) {
				State s = new State();
				s.actor = i.readInt();
				s.x = i.readDouble();
				s.y = i.readDouble();
				s.z = i.readDouble();
				s.yaw = i.readFloat();
				s.pitch = i.readFloat();
				s.headYaw = i.readFloat();
				s.flags = i.readByte() & 0xFF;
				s.item = i.readShort();
				s.itemMeta = i.readShort();
				if (version >= 2) {
					int extra = i.readByte();
					if ((extra & 1) != 0) {
						s.offItem = i.readShort();
						s.offMeta = i.readShort();
					}
					if ((extra & 2) != 0) {
						s.armor = new short[4];
						for (int slot = 0; slot < 4; slot++) {
							s.armor[slot] = i.readShort();
						}
					}
					if ((extra & 4) != 0) {
						s.emote = i.readByte();
						s.emoteAge = i.readShort();
					}
					if ((extra & 8) != 0) {
						s.hud = Hud.read(i);
					}
				}
				t[j] = s;
			}
			r.ticks.add(t);
		}
		int nb = i.readInt();
		for (int k = 0; k < nb; k++) {
			r.blocks.add(new BlockChange(i.readInt(), i.readInt(), i.readShort(), i.readInt(), i.readInt(), i.readInt()));
		}
		return r;
	}
}
