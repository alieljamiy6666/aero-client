package net.minecraft.command;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTPrimitive;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20 batch 17): 1.13's /data. get, merge, modify (set, merge, append, prepend,
 * insert; from another target or a value) and remove, for a block entity, an entity (not a player's data) or
 * command storage, with NBT paths.
 */
public class CommandAeroData extends CommandBase {
	public String getCommandName() {
		return "data";
	}

	public int getRequiredPermissionLevel() {
		return 2;
	}

	public String getCommandUsage(ICommandSender sender) {
		return "/data (get|merge|modify|remove) (block|entity|storage) ...";
	}

	/** A block entity, an entity or a command storage: its NBT. */
	public static class Target {
		public final String kind;
		public TileEntity te;
		public Entity entity;
		public String storage;
		public BlockPos pos;
		public int next;

		Target(String kind) {
			this.kind = kind;
		}

		public NBTTagCompound read(MinecraftServer server) {
			if (this.te != null) {
				return this.te.writeToNBT(new NBTTagCompound());
			} else if (this.entity != null) {
				return entityToNBT(this.entity);
			} else {
				NBTTagCompound s = AeroCommandData.get(server).storage.get(this.storage);
				return s == null ? new NBTTagCompound() : s.copy();
			}
		}

		public void write(MinecraftServer server, NBTTagCompound tag) throws CommandException {
			if (this.te != null) {
				tag.setInteger("x", this.pos.getX());
				tag.setInteger("y", this.pos.getY());
				tag.setInteger("z", this.pos.getZ());
				this.te.readFromNBT(tag);
				this.te.markDirty();
				World w = this.te.getWorld();
				IBlockState s = w.getBlockState(this.pos);
				w.notifyBlockUpdate(this.pos, s, s, 3);
			} else if (this.entity != null) {
				if (this.entity instanceof EntityPlayer) {
					throw new CommandException("commands.data.entity.invalid", new Object[0]);
				}

				net.lax1dude.eaglercraft.EaglercraftUUID uuid = this.entity.getUniqueID();
				this.entity.readFromNBT(tag);
				this.entity.setUniqueId(uuid);
			} else {
				AeroCommandData d = AeroCommandData.get(server);
				d.storage.put(this.storage, tag);
				d.markDirty();
			}
		}

		public Object[] args(MinecraftServer server) {
			if (this.te != null) {
				return new Object[] { this.pos.getX(), this.pos.getY(), this.pos.getZ() };
			} else if (this.entity != null) {
				return new Object[] { this.entity.getDisplayName() };
			}

			return new Object[] { this.storage };
		}

		/** "block", "entity" or "storage" for 1.20's message keys. */
		public String key() {
			return this.kind;
		}
	}

	/** block <pos> | entity <target> | storage <id>, from args[i]. */
	public static Target target(MinecraftServer server, ICommandSender sender, String[] args, int i) throws CommandException {
		if (i >= args.length) {
			throw new WrongUsageException("commands.data.usage", new Object[0]);
		}

		Target t = new Target(args[i]);

		if (args[i].equals("block")) {
			t.pos = parseBlockPos(sender, args, i + 1, false);
			t.te = sender.getEntityWorld().getTileEntity(t.pos);

			if (t.te == null) {
				throw new CommandException("commands.data.block.invalid", new Object[0]);
			}

			t.next = i + 4;
		} else if (args[i].equals("entity")) {
			t.entity = getEntity(server, sender, args[i + 1]);
			t.next = i + 2;
		} else if (args[i].equals("storage")) {
			t.storage = new net.minecraft.util.ResourceLocation(args[i + 1]).toString();
			t.next = i + 2;
		} else {
			throw new WrongUsageException("commands.data.usage", new Object[0]);
		}

		return t;
	}

	/** A number tag's value (or a string's length, a list's or compound's size). */
	public static double numeric(NBTBase b) {
		if (b instanceof NBTTagString) {
			return ((NBTTagString) b).getString().length();
		} else if (b instanceof NBTTagList) {
			return ((NBTTagList) b).tagCount();
		} else if (b instanceof NBTTagCompound) {
			return ((NBTTagCompound) b).getSize();
		}

		return b instanceof NBTPrimitive ? ((NBTPrimitive) b).getDouble() : 0.0D;
	}

	public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
		if (args.length < 3) {
			throw new WrongUsageException("commands.data.usage", new Object[0]);
		}

		String op = args[0];
		Target t = target(server, sender, args, 1);
		int i = t.next;
		NBTTagCompound root = t.read(server);

		if (op.equals("get")) {
			if (i >= args.length) {
				sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, root.getSize());
				notifyCommandListener(sender, this, "commands.data." + t.key() + ".query", append(t.args(server), root.toString()));
				return;
			}

			AeroNbtPath path = AeroNbtPath.parse(args[i]);
			List<NBTBase> found = path.get(root);

			if (found.isEmpty()) {
				throw new CommandException("arguments.nbtpath.nothing_found", new Object[] { args[i] });
			} else if (found.size() > 1) {
				throw new CommandException("commands.data.get.multiple", new Object[0]);
			}

			NBTBase v = found.get(0);

			if (i + 1 < args.length) {
				double scale = parseDouble(args[i + 1]);
				int r = (int) Math.floor(numeric(v) * scale);
				sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, r);
				Object[] ta = t.args(server);
				Object[] msg = new Object[ta.length + 3];
				msg[0] = args[i];
				System.arraycopy(ta, 0, msg, 1, ta.length);
				msg[ta.length + 1] = Double.toString(scale);
				msg[ta.length + 2] = Integer.valueOf(r);
				notifyCommandListener(sender, this, "commands.data." + t.key() + ".get", msg);
			} else {
				sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, (int) Math.floor(numeric(v)));
				notifyCommandListener(sender, this, "commands.data." + t.key() + ".query", append(t.args(server), v.toString()));
			}
		} else if (op.equals("merge")) {
			NBTTagCompound add = AeroCommandSyntax.upgradeNbt(AeroCommandSyntax.parseNbt(buildString(args, i)));
			NBTTagCompound before = root.copy();
			root.merge(add);

			if (root.equals(before)) {
				throw new CommandException("commands.data.merge.failed", new Object[0]);
			}

			t.write(server, root);
			sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, 1);
			notifyCommandListener(sender, this, "commands.data." + t.key() + ".modified", t.args(server));
		} else if (op.equals("remove")) {
			AeroNbtPath path = AeroNbtPath.parse(args[i]);
			int n = path.remove(root);

			if (n == 0) {
				throw new CommandException("arguments.nbtpath.nothing_found", new Object[] { args[i] });
			}

			t.write(server, root);
			sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, n);
			notifyCommandListener(sender, this, "commands.data." + t.key() + ".modified", t.args(server));
		} else if (op.equals("modify")) {
			AeroNbtPath path = AeroNbtPath.parse(args[i]);
			String how = args[i + 1];
			int j = i + 2;
			int index = 0;

			if (how.equals("insert")) {
				index = parseInt(args[j++]);
			}

			List<NBTBase> values = source(server, sender, args, j);
			int n = modify(root, path, how, index, values);

			if (n == 0) {
				throw new CommandException("commands.data.merge.failed", new Object[0]);
			}

			t.write(server, root);
			sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, n);
			notifyCommandListener(sender, this, "commands.data." + t.key() + ".modified", t.args(server));
		} else {
			throw new WrongUsageException("commands.data.usage", new Object[0]);
		}
	}

	private static Object[] append(Object[] a, Object b) {
		Object[] o = new Object[a.length + 1];
		System.arraycopy(a, 0, o, 0, a.length);
		o[a.length] = b;
		return o;
	}

	/** value <snbt> | from <target> [path] | string <target> [path] [start] [end]. */
	private static List<NBTBase> source(MinecraftServer server, ICommandSender sender, String[] args, int j) throws CommandException {
		List<NBTBase> out = new ArrayList<NBTBase>();

		if (args[j].equals("value")) {
			NBTBase v = AeroCommandSyntax.parseNbtValue(buildString(args, j + 1));

			if (v instanceof NBTTagCompound) {
				AeroCommandSyntax.upgradeNbt((NBTTagCompound) v);
			}

			out.add(v);
		} else if (args[j].equals("from") || args[j].equals("string")) {
			Target s = target(server, sender, args, j + 1);
			NBTTagCompound r = s.read(server);
			List<NBTBase> found = new ArrayList<NBTBase>();

			if (s.next < args.length) {
				found.addAll(AeroNbtPath.parse(args[s.next]).get(r));
			} else {
				found.add(r);
			}

			if (args[j].equals("string")) {
				for (NBTBase b : found) {
					String str = b instanceof NBTTagString ? ((NBTTagString) b).getString() : b.toString();
					int start = s.next + 1 < args.length ? parseInt(args[s.next + 1]) : 0;
					int end = s.next + 2 < args.length ? parseInt(args[s.next + 2]) : str.length();
					start = start < 0 ? str.length() + start : start;
					end = end < 0 ? str.length() + end : end;
					out.add(new NBTTagString(str.substring(Math.max(0, start), Math.min(str.length(), Math.max(start, end)))));
				}
			} else {
				out.addAll(found);
			}
		} else {
			throw new WrongUsageException("commands.data.usage", new Object[0]);
		}

		return out;
	}

	private static int modify(NBTTagCompound root, AeroNbtPath path, String how, int index, List<NBTBase> values) throws CommandException {
		if (values.isEmpty()) {
			throw new CommandException("arguments.nbtpath.nothing_found", new Object[] { path.text });
		}

		int n = 0;

		if (how.equals("set")) {
			return path.set(root, values.get(values.size() - 1));
		} else if (how.equals("merge")) {
			for (NBTBase target : path.getOrCreate(root, false)) {
				if (target instanceof NBTTagCompound) {
					for (NBTBase v : values) {
						if (v instanceof NBTTagCompound) {
							NBTTagCompound before = ((NBTTagCompound) target).copy();
							((NBTTagCompound) target).merge((NBTTagCompound) v);
							n += before.equals(target) ? 0 : 1;
						}
					}
				}
			}
		} else if (how.equals("append") || how.equals("prepend") || how.equals("insert")) {
			for (NBTBase target : path.getOrCreate(root, true)) {
				if (target instanceof NBTTagList) {
					NBTTagList l = (NBTTagList) target;
					int at = how.equals("append") ? l.tagCount() : how.equals("prepend") ? 0 : index < 0 ? l.tagCount() + index + 1 : index;

					if (at < 0 || at > l.tagCount()) {
						throw new CommandException("commands.data.modify.invalid_index", new Object[] { Integer.valueOf(index) });
					}

					List<NBTBase> all = new ArrayList<NBTBase>();

					for (int k = 0; k < l.tagCount(); ++k) {
						all.add(l.get(k));
					}

					for (NBTBase v : values) {
						if (l.tagCount() > 0 && l.getTagType() != v.getId()) {
							throw new CommandException("commands.data.modify.invalid_index", new Object[] { Integer.valueOf(index) });
						}
					}

					all.addAll(at, copies(values));

					while (l.tagCount() > 0) {
						l.removeTag(0);
					}

					for (NBTBase v : all) {
						l.appendTag(v);
					}

					n += values.size();
				}
			}
		} else {
			throw new WrongUsageException("commands.data.usage", new Object[0]);
		}

		return n;
	}

	private static List<NBTBase> copies(List<NBTBase> values) {
		List<NBTBase> o = new ArrayList<NBTBase>();

		for (NBTBase v : values) {
			o.add(v.copy());
		}

		return o;
	}

	static TextComponentString text(String s) {
		return new TextComponentString(s);
	}
}
