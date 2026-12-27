package net.minecraft.command;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import javax.annotation.Nullable;

import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;

/** Aero Client (Minecraft 1.20 batch 17): 1.13's /tag &lt;targets&gt; (add|remove) &lt;name&gt; | list. */
public class CommandAeroTag extends CommandAeroBase {
	public String getCommandName() {
		return "tag";
	}

	public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
		if (args.length < 2) {
			throw this.usage();
		}

		List<Entity> l = entities(server, sender, args[0]);

		if (args[1].equals("list")) {
			Set<String> all = new LinkedHashSet<String>();

			for (Entity e : l) {
				all.addAll(e.getTags());
			}

			String key = "commands.tag.list." + single(l) + (all.isEmpty() ? ".empty" : ".success");
			notifyCommandListener(sender, this, key, all.isEmpty() ? new Object[] { target(l) }
					: new Object[] { target(l), Integer.valueOf(all.size()), joinNames(all) });
			sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, all.size());
			return;
		}

		boolean add = args[1].equals("add");

		if (!add && !args[1].equals("remove") || args.length < 3) {
			throw this.usage();
		}

		String tag = args[2];
		int n = 0;

		for (Entity e : l) {
			if (add ? e.addTag(tag) : e.removeTag(tag)) {
				++n;
			}
		}

		if (n == 0) {
			throw new CommandException(add ? "commands.tag.add.failed" : "commands.tag.remove.failed", new Object[0]);
		}

		sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, n);
		notifyCommandListener(sender, this, "commands.tag." + (add ? "add" : "remove") + ".success." + single(l), new Object[] { tag, target(l) });
	}

	public boolean isUsernameIndex(String[] args, int index) {
		return false;
	}

	public List<String> getTabCompletionOptions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
		if (args.length == 1) {
			return getListOfStringsMatchingLastWord(args, server.getAllUsernames());
		} else if (args.length == 2) {
			return getListOfStringsMatchingLastWord(args, new String[] { "add", "remove", "list" });
		} else if (args.length == 3 && args[1].equals("remove")) {
			List<String> tags = new ArrayList<String>();

			try {
				for (Entity e : getEntityList(server, sender, args[0])) {
					tags.addAll(e.getTags());
				}
			} catch (CommandException e) {
				// (no targets)
			}

			return getListOfStringsMatchingLastWord(args, tags);
		}

		return Collections.<String>emptyList();
	}
}
