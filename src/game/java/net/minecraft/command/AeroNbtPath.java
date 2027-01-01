package net.minecraft.command;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTUtil;

/**
 * Aero Client (Minecraft 1.20 batch 17): 1.13's NBT paths, for /data and /execute: keys ("Inventory",
 * "\"a key\"", "a.b"), compound filters ("Items{id:\"x\"}" or "{...}" at the start), list indexes ("[0]", "[-1]"),
 * every element ("[]") and element filters ("[{Slot:0b}]").
 */
public class AeroNbtPath {
	private static final int KEY = 0, KEY_FILTER = 1, ROOT_FILTER = 2, INDEX = 3, ALL = 4, LIST_FILTER = 5;

	private static final class Node {
		final int kind;
		final String key;
		final int index;
		final NBTTagCompound filter;

		Node(int kind, String key, int index, NBTTagCompound filter) {
			this.kind = kind;
			this.key = key;
			this.index = index;
			this.filter = filter;
		}
	}

	private final List<Node> nodes = new ArrayList<Node>();
	public final String text;

	private AeroNbtPath(String text) {
		this.text = text;
	}

	public static AeroNbtPath parse(String s) throws CommandException {
		AeroNbtPath p = new AeroNbtPath(s);
		int i = 0;
		boolean first = true;

		while (i < s.length()) {
			char c = s.charAt(i);

			if (c == '{' && first) {
				int end = close(s, i, '{', '}');
				p.nodes.add(new Node(ROOT_FILTER, null, 0, AeroCommandSyntax.parseNbt(s.substring(i, end + 1))));
				i = end + 1;
			} else if (c == '[') {
				int end = close(s, i, '[', ']');
				String in = s.substring(i + 1, end).trim();

				if (in.isEmpty()) {
					p.nodes.add(new Node(ALL, null, 0, null));
				} else if (in.startsWith("{")) {
					p.nodes.add(new Node(LIST_FILTER, null, 0, AeroCommandSyntax.parseNbt(in)));
				} else {
					try {
						p.nodes.add(new Node(INDEX, null, Integer.parseInt(in), null));
					} catch (NumberFormatException e) {
						throw new CommandException("arguments.nbtpath.node.invalid", new Object[] { s });
					}
				}

				i = end + 1;
			} else if (c == '.') {
				++i;
			} else {
				String key;

				if (c == '"' || c == '\'') {
					int end = i + 1;
					StringBuilder b = new StringBuilder();

					while (end < s.length() && s.charAt(end) != c) {
						if (s.charAt(end) == '\\' && end + 1 < s.length()) {
							++end;
						}

						b.append(s.charAt(end++));
					}

					key = b.toString();
					i = end + 1;
				} else {
					int end = i;

					while (end < s.length() && ".[{".indexOf(s.charAt(end)) < 0) {
						++end;
					}

					key = s.substring(i, end);
					i = end;
				}

				if (i < s.length() && s.charAt(i) == '{') {
					int end = close(s, i, '{', '}');
					p.nodes.add(new Node(KEY_FILTER, key, 0, AeroCommandSyntax.parseNbt(s.substring(i, end + 1))));
					i = end + 1;
				} else {
					p.nodes.add(new Node(KEY, key, 0, null));
				}
			}

			first = false;
		}

		if (p.nodes.isEmpty()) {
			throw new CommandException("arguments.nbtpath.node.invalid", new Object[] { s });
		}

		return p;
	}

	private static int close(String s, int open, char a, char b) throws CommandException {
		int d = 0;
		char quote = 0;

		for (int i = open; i < s.length(); ++i) {
			char c = s.charAt(i);

			if (quote != 0) {
				if (c == '\\') {
					++i;
				} else if (c == quote) {
					quote = 0;
				}
			} else if (c == '"' || c == '\'') {
				quote = c;
			} else if (c == a) {
				++d;
			} else if (c == b && --d == 0) {
				return i;
			}
		}

		throw new CommandException("arguments.nbtpath.node.invalid", new Object[] { s });
	}

	private static List<NBTBase> step(Node n, List<NBTBase> in, boolean create, Node next) {
		List<NBTBase> out = new ArrayList<NBTBase>();

		for (NBTBase b : in) {
			switch (n.kind) {
			case KEY:
			case KEY_FILTER:
				if (b instanceof NBTTagCompound) {
					NBTTagCompound c = (NBTTagCompound) b;

					if (!c.hasKey(n.key) && create) {
						c.setTag(n.key, n.kind == KEY_FILTER ? n.filter.copy() : empty(next));
					}

					NBTBase v = c.getTag(n.key);

					if (v != null && (n.kind == KEY || NBTUtil.areNBTEquals(n.filter, v, true))) {
						out.add(v);
					}
				}

				break;
			case ROOT_FILTER:
				if (NBTUtil.areNBTEquals(n.filter, b, true)) {
					out.add(b);
				}

				break;
			case INDEX:
				if (b instanceof NBTTagList) {
					NBTTagList l = (NBTTagList) b;
					int i = n.index < 0 ? l.tagCount() + n.index : n.index;

					if (i >= 0 && i < l.tagCount()) {
						out.add(l.get(i));
					}
				}

				break;
			case ALL:
			case LIST_FILTER:
				if (b instanceof NBTTagList) {
					NBTTagList l = (NBTTagList) b;

					for (int i = 0; i < l.tagCount(); ++i) {
						if (n.kind == ALL || NBTUtil.areNBTEquals(n.filter, l.get(i), true)) {
							out.add(l.get(i));
						}
					}

					if (create && n.kind == LIST_FILTER && out.isEmpty()) {
						l.appendTag(n.filter.copy());
						out.add(l.get(l.tagCount() - 1));
					}
				}

				break;
			}
		}

		return out;
	}

	private static NBTBase empty(Node next) {
		return next != null && (next.kind == INDEX || next.kind == ALL || next.kind == LIST_FILTER) ? new NBTTagList() : new NBTTagCompound();
	}

	/** Every tag the path points to. */
	public List<NBTBase> get(NBTBase root) {
		List<NBTBase> cur = new ArrayList<NBTBase>();
		cur.add(root);

		for (Node n : this.nodes) {
			cur = step(n, cur, false, null);
		}

		return cur;
	}

	/** The parents of the last node (created if missing). */
	private List<NBTBase> parents(NBTBase root, boolean create) {
		List<NBTBase> cur = new ArrayList<NBTBase>();
		cur.add(root);

		for (int i = 0; i < this.nodes.size() - 1; ++i) {
			cur = step(this.nodes.get(i), cur, create, this.nodes.get(i + 1));
		}

		return cur;
	}

	/** Sets every tag the path points to (creating compound keys on the way); how many changed. */
	public int set(NBTBase root, NBTBase value) throws CommandException {
		Node last = this.nodes.get(this.nodes.size() - 1);
		int n = 0;

		for (NBTBase p : this.parents(root, true)) {
			switch (last.kind) {
			case KEY:
			case KEY_FILTER:
				if (p instanceof NBTTagCompound) {
					NBTTagCompound c = (NBTTagCompound) p;
					NBTBase old = c.getTag(last.key);

					if (old == null || !old.equals(value)) {
						c.setTag(last.key, value.copy());
						++n;
					}
				}

				break;
			case ROOT_FILTER:
				throw new CommandException("arguments.nbtpath.node.invalid", new Object[] { this.text });
			case INDEX:
			case ALL:
			case LIST_FILTER:
				if (p instanceof NBTTagList) {
					NBTTagList l = (NBTTagList) p;

					if (l.tagCount() > 0 && l.getTagType() != value.getId()) {
						throw new CommandException("commands.data.modify.invalid_index", new Object[] { this.text });
					}

					for (int i = 0; i < l.tagCount(); ++i) {
						boolean hit = last.kind == ALL || last.kind == LIST_FILTER && NBTUtil.areNBTEquals(last.filter, l.get(i), true)
								|| last.kind == INDEX && i == (last.index < 0 ? l.tagCount() + last.index : last.index);

						if (hit && !l.get(i).equals(value)) {
							l.set(i, value.copy());
							++n;
						}
					}
				}

				break;
			}
		}

		return n;
	}

	/** Removes every tag the path points to; how many. */
	public int remove(NBTBase root) {
		Node last = this.nodes.get(this.nodes.size() - 1);
		int n = 0;

		for (NBTBase p : this.parents(root, false)) {
			if ((last.kind == KEY || last.kind == KEY_FILTER) && p instanceof NBTTagCompound) {
				NBTTagCompound c = (NBTTagCompound) p;

				if (c.hasKey(last.key) && (last.kind == KEY || NBTUtil.areNBTEquals(last.filter, c.getTag(last.key), true))) {
					c.removeTag(last.key);
					++n;
				}
			} else if (p instanceof NBTTagList) {
				NBTTagList l = (NBTTagList) p;

				for (int i = l.tagCount() - 1; i >= 0; --i) {
					boolean hit = last.kind == ALL || last.kind == LIST_FILTER && NBTUtil.areNBTEquals(last.filter, l.get(i), true)
							|| last.kind == INDEX && i == (last.index < 0 ? l.tagCount() + last.index : last.index);

					if (hit) {
						l.removeTag(i);
						++n;
					}
				}
			}
		}

		return n;
	}

	/** The lists (or the compound, for merge) the path points to, created if missing (for modify). */
	public List<NBTBase> getOrCreate(NBTBase root, boolean list) {
		Node last = this.nodes.get(this.nodes.size() - 1);
		List<NBTBase> ps = this.parents(root, true);
		List<NBTBase> out = new ArrayList<NBTBase>();

		for (NBTBase p : ps) {
			if ((last.kind == KEY || last.kind == KEY_FILTER) && p instanceof NBTTagCompound && !((NBTTagCompound) p).hasKey(last.key)) {
				((NBTTagCompound) p).setTag(last.key, list ? new NBTTagList() : new NBTTagCompound());
			}
		}

		List<NBTBase> one = new ArrayList<NBTBase>();

		for (NBTBase p : ps) {
			one.clear();
			one.add(p);
			out.addAll(step(last, one, false, null));
		}

		return out;
	}
}
