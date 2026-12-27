package net.minecraft.command;

import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.play.server.SPacketSetExperience;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;

/** Aero Client (Minecraft 1.20 batch 17): 1.13's /experience (and /xp) add|set &lt;targets&gt; &lt;amount&gt; [points|levels], query &lt;target&gt; points|levels. */
public class CommandAeroExperience extends CommandAeroBase {
	public String getCommandName() {
		return "experience";
	}

	public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
		if (args.length < 3) {
			throw this.usage();
		}

		List<EntityPlayerMP> l = players(server, sender, args[1]);

		if (args[0].equals("query")) {
			EntityPlayerMP p = l.get(0);
			boolean levels = args[2].equals("levels");
			int v = levels ? p.experienceLevel : (int) Math.floor(p.experience * (float) p.xpBarCap());
			sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, v);
			notifyCommandListener(sender, this, levels ? "commands.experience.query.levels" : "commands.experience.query.points",
					new Object[] { p.getDisplayName(), Integer.valueOf(v) });
			return;
		}

		int amount = parseInt(args[2]);
		boolean levels = args.length > 3 && args[3].equals("levels");
		boolean add = args[0].equals("add");

		if (!add && !args[0].equals("set")) {
			throw this.usage();
		}

		for (EntityPlayerMP p : l) {
			if (add) {
				if (levels) {
					p.addExperienceLevel(amount);
				} else {
					p.addExperience(amount);
				}
			} else if (levels) {
				p.addExperienceLevel(amount - p.experienceLevel);
			} else {
				if (amount < 0) {
					throw new NumberInvalidException("commands.generic.num.tooSmall", new Object[] { Integer.valueOf(amount), Integer.valueOf(0) });
				}

				if (amount >= p.xpBarCap()) {
					throw new CommandException("commands.experience.set.points.invalid", new Object[0]);
				}

				p.experience = (float) amount / (float) p.xpBarCap();
				p.connection.sendPacket(new SPacketSetExperience(p.experience, p.experienceTotal, p.experienceLevel));
			}
		}

		sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, l.size());
		notifyCommandListener(sender, this, "commands.experience." + args[0] + "." + (levels ? "levels" : "points") + ".success." + single(l),
				new Object[] { Integer.valueOf(amount), target(l) });
	}

	public boolean isUsernameIndex(String[] args, int index) {
		return false;
	}

	public List<String> getTabCompletionOptions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
		if (args.length == 1) {
			return getListOfStringsMatchingLastWord(args, new String[] { "add", "set", "query" });
		} else if (args.length == 2) {
			return getListOfStringsMatchingLastWord(args, server.getAllUsernames());
		} else if (args.length == 4 || args.length == 3 && args[0].equals("query")) {
			return getListOfStringsMatchingLastWord(args, new String[] { "points", "levels" });
		}

		return Collections.<String>emptyList();
	}
}
