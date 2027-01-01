package net.minecraft.command;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.annotation.Nullable;

import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20 batch 17): 1.14's /forceload add|remove &lt;from&gt; [&lt;to&gt;], remove all, query [&lt;pos&gt;].
 * Forced chunks stay loaded with nobody near, so their mobs, block entities and redstone keep going.
 */
public class CommandAeroForceload extends CommandAeroBase {
	public String getCommandName() {
		return "forceload";
	}

	private static String dim(World w) {
		switch (w.provider.getDimensionType().getId()) {
		case -1:
			return "minecraft:the_nether";
		case 1:
			return "minecraft:the_end";
		default:
			return "minecraft:overworld";
		}
	}

	private static String chunk(long c) {
		return "[" + (int) c + ", " + (int) (c >> 32) + "]";
	}

	/** A column position (x z): its chunk. */
	private static int[] column(ICommandSender sender, String[] args, int i) throws CommandException {
		BlockPos b = sender.getPosition();
		int x = (int) Math.floor(parseDouble(b.getX(), arg(args, i), false));
		int z = (int) Math.floor(parseDouble(b.getZ(), arg(args, i + 1), false));
		return new int[] { x >> 4, z >> 4 };
	}

	public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
		if (args.length < 1) {
			throw this.usage();
		}

		AeroCommandData data = AeroCommandData.get(server);
		World w = sender.getEntityWorld();
		Integer key = Integer.valueOf(w.provider.getDimensionType().getId());
		Set<Long> forced = data.forced.get(key);

		if (forced == null) {
			forced = new HashSet<Long>();
			data.forced.put(key, forced);
		}

		if (args[0].equals("query")) {
			if (args.length >= 3) {
				int[] c = column(sender, args, 1);
				long k = ChunkPos.asLong(c[0], c[1]);
				boolean on = forced.contains(Long.valueOf(k));

				if (!on) {
					throw new CommandException("commands.forceload.query.failure", new Object[] { chunk(k), dim(w) });
				}

				notifyCommandListener(sender, this, "commands.forceload.query.success", new Object[] { chunk(k), dim(w) });
				sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, 1);
			} else {
				List<String> l = new ArrayList<String>();

				for (Long c : forced) {
					l.add(chunk(c.longValue()));
				}

				sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, l.size());

				if (l.isEmpty()) {
					notifyCommandListener(sender, this, "commands.forceload.added.none", new Object[] { dim(w) });
				} else if (l.size() == 1) {
					notifyCommandListener(sender, this, "commands.forceload.list.single", new Object[] { dim(w), l.get(0) });
				} else {
					notifyCommandListener(sender, this, "commands.forceload.list.multiple", new Object[] { Integer.valueOf(l.size()), dim(w), joinNames(l) });
				}
			}

			return;
		}

		boolean add = args[0].equals("add");

		if (!add && !args[0].equals("remove")) {
			throw this.usage();
		}

		if (!add && args.length > 1 && args[1].equals("all")) {
			forced.clear();
			data.markDirty();
			notifyCommandListener(sender, this, "commands.forceload.removed.all", new Object[] { dim(w) });
			return;
		}

		int[] a = column(sender, args, 1);
		int[] b = args.length >= 5 ? column(sender, args, 3) : a;
		int x0 = Math.min(a[0], b[0]), z0 = Math.min(a[1], b[1]), x1 = Math.max(a[0], b[0]), z1 = Math.max(a[1], b[1]);
		long size = (long) (x1 - x0 + 1) * (z1 - z0 + 1);

		if (size > 256L) {
			throw new CommandException("commands.forceload.toobig", new Object[] { Integer.valueOf(256), Long.valueOf(size) });
		}

		int n = 0;
		long first = 0L;

		for (int x = x0; x <= x1; ++x) {
			for (int z = z0; z <= z1; ++z) {
				Long k = Long.valueOf(ChunkPos.asLong(x, z));

				if (add ? forced.add(k) : forced.remove(k)) {
					if (n++ == 0) {
						first = k.longValue();
					}

					if (add) {
						w.getChunkFromChunkCoords(x, z);
					}
				}
			}
		}

		if (n == 0) {
			throw new CommandException(add ? "commands.forceload.added.failure" : "commands.forceload.removed.failure", new Object[0]);
		}

		data.markDirty();
		sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, n);
		String verb = add ? "added" : "removed";

		if (n == 1) {
			notifyCommandListener(sender, this, "commands.forceload." + verb + ".single", new Object[] { chunk(first), dim(w) });
		} else {
			notifyCommandListener(sender, this, "commands.forceload." + verb + ".multiple",
					new Object[] { Integer.valueOf(n), dim(w), chunk(ChunkPos.asLong(x0, z0)), chunk(ChunkPos.asLong(x1, z1)) });
		}
	}

	public boolean isUsernameIndex(String[] args, int index) {
		return false;
	}

	public List<String> getTabCompletionOptions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
		if (args.length == 1) {
			return getListOfStringsMatchingLastWord(args, new String[] { "add", "remove", "query" });
		} else if (args.length == 2 && args[0].equals("remove")) {
			return getListOfStringsMatchingLastWord(args, new String[] { "all", "~" });
		}

		return Collections.<String>emptyList();
	}
}
