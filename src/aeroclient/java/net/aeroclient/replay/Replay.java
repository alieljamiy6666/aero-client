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
	public static final int VERSION = 1;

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
		if (d.readInt() > VERSION) {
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
