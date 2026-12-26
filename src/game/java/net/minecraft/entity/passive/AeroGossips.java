package net.minecraft.entity.passive;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.lax1dude.eaglercraft.EaglercraftUUID;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

/**
 * Aero Client (Minecraft 1.20): a villager's GossipContainer, what it thinks of each player and mob. Trades,
 * cures, hits and murders add gossip; it fades each day and spreads when villagers meet; a player's
 * reputation (the sum of value times weight) lowers or raises prices.
 */
public class AeroGossips {
	/** 1.20's GossipType: id, weight, max, decay per day, decay per transfer. */
	public enum Type {
		MAJOR_NEGATIVE("major_negative", -5, 100, 10, 10), MINOR_NEGATIVE("minor_negative", -1, 200, 20, 20),
		MINOR_POSITIVE("minor_positive", 1, 200, 1, 5), MAJOR_POSITIVE("major_positive", 5, 100, 0, 100),
		TRADING("trading", 1, 25, 2, 20);

		public final String id;
		public final int weight, max, decayPerDay, decayPerTransfer;

		Type(String id, int weight, int max, int decayPerDay, int decayPerTransfer) {
			this.id = id;
			this.weight = weight;
			this.max = max;
			this.decayPerDay = decayPerDay;
			this.decayPerTransfer = decayPerTransfer;
		}

		static Type byId(String id) {
			for (Type t : values()) {
				if (t.id.equals(id)) {
					return t;
				}
			}

			return null;
		}
	}

	private final Map<EaglercraftUUID, int[]> gossips = new HashMap<EaglercraftUUID, int[]>();

	public int get(EaglercraftUUID target, Type type) {
		int[] v = this.gossips.get(target);
		return v == null ? 0 : v[type.ordinal()];
	}

	/** 1.20's add: summed, but never past the type's max (a value already above it stays). */
	public void add(EaglercraftUUID target, Type type, int value) {
		int[] v = this.gossips.get(target);

		if (v == null) {
			v = new int[Type.values().length];
			this.gossips.put(target, v);
		}

		int a = v[type.ordinal()];
		int sum = a + value;
		v[type.ordinal()] = sum > type.max ? Math.max(type.max, a) : sum;

		if (v[type.ordinal()] > type.max) {
			v[type.ordinal()] = type.max;
		}

		if (v[type.ordinal()] < 2) {
			v[type.ordinal()] = 0;
		}

		this.removeIfEmpty(target);
	}

	/** Reputation: the sum of value times weight. */
	public int reputation(EaglercraftUUID target) {
		int[] v = this.gossips.get(target);

		if (v == null) {
			return 0;
		}

		int r = 0;

		for (Type t : Type.values()) {
			r += v[t.ordinal()] * t.weight;
		}

		return r;
	}

	/** Once a day each gossip fades by its type's decay (gone below 2). */
	public void decay() {
		for (Iterator<Map.Entry<EaglercraftUUID, int[]>> it = this.gossips.entrySet().iterator(); it.hasNext();) {
			int[] v = it.next().getValue();
			boolean any = false;

			for (Type t : Type.values()) {
				int n = v[t.ordinal()] - t.decayPerDay;
				v[t.ordinal()] = n < 2 ? 0 : n;
				any |= v[t.ordinal()] > 0;
			}

			if (!any) {
				it.remove();
			}
		}
	}

	/** 1.20's transferFrom: up to n gossips of the other, picked by weighted value, each less its type's decay. */
	public void transferFrom(AeroGossips other, EaglercraftRandom rand, int n) {
		List<Object[]> entries = new ArrayList<Object[]>();
		List<Integer> weights = new ArrayList<Integer>();
		int total = 0;

		for (Map.Entry<EaglercraftUUID, int[]> e : other.gossips.entrySet()) {
			for (Type t : Type.values()) {
				int value = e.getValue()[t.ordinal()];

				if (value > 0) {
					entries.add(new Object[] { e.getKey(), t, Integer.valueOf(value) });
					total += Math.abs(value * t.weight);
					weights.add(Integer.valueOf(total));
				}
			}
		}

		if (entries.isEmpty() || total <= 0) {
			return;
		}

		for (int i = 0; i < n; ++i) {
			int pick = rand.nextInt(total);
			int k = 0;

			while (k < weights.size() - 1 && weights.get(k).intValue() <= pick) {
				++k;
			}

			Object[] e = entries.get(k);
			Type t = (Type) e[1];
			int value = ((Integer) e[2]).intValue() - t.decayPerTransfer;

			if (value >= 2) {
				EaglercraftUUID target = (EaglercraftUUID) e[0];
				int[] v = this.gossips.get(target);

				if (v == null) {
					v = new int[Type.values().length];
					this.gossips.put(target, v);
				}

				v[t.ordinal()] = Math.max(v[t.ordinal()], value);
			}
		}
	}

	private void removeIfEmpty(EaglercraftUUID target) {
		int[] v = this.gossips.get(target);

		if (v != null) {
			for (int x : v) {
				if (x > 0) {
					return;
				}
			}

			this.gossips.remove(target);
		}
	}

	public boolean isEmpty() {
		return this.gossips.isEmpty();
	}

	/** 1.20's save format: [{Target: [I; 4 ints], Type: "trading", Value: n}]. */
	public NBTTagList write() {
		NBTTagList list = new NBTTagList();

		for (Map.Entry<EaglercraftUUID, int[]> e : this.gossips.entrySet()) {
			long most = e.getKey().getMostSignificantBits(), least = e.getKey().getLeastSignificantBits();
			int[] uuid = { (int) (most >> 32), (int) most, (int) (least >> 32), (int) least };

			for (Type t : Type.values()) {
				int value = e.getValue()[t.ordinal()];

				if (value > 0) {
					NBTTagCompound c = new NBTTagCompound();
					c.setIntArray("Target", uuid);
					c.setString("Type", t.id);
					c.setInteger("Value", value);
					list.appendTag(c);
				}
			}
		}

		return list;
	}

	public void read(NBTTagList list) {
		this.gossips.clear();

		for (int i = 0; i < list.tagCount(); ++i) {
			NBTTagCompound c = list.getCompoundTagAt(i);
			int[] u = c.getIntArray("Target");
			Type t = Type.byId(c.getString("Type"));

			if (u.length == 4 && t != null) {
				long most = ((long) u[0] << 32) | (u[1] & 0xFFFFFFFFL);
				long least = ((long) u[2] << 32) | (u[3] & 0xFFFFFFFFL);
				this.add(new EaglercraftUUID(most, least), t, c.getInteger("Value"));
			}
		}
	}
}
