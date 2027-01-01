package net.minecraft.command;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.entity.Entity;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.Team;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextFormatting;

/**
 * Aero Client (Minecraft 1.20 batch 17): 1.13's /team (add, remove, empty, join, leave, list, modify), on the
 * same teams as /scoreboard teams. Names, prefixes and suffixes take JSON text.
 */
public class CommandAeroTeam extends CommandAeroBase {
	private static final String[] OPTIONS = { "displayName", "color", "friendlyFire", "seeFriendlyInvisibles", "nametagVisibility",
			"deathMessageVisibility", "collisionRule", "prefix", "suffix" };

	public String getCommandName() {
		return "team";
	}

	private static Scoreboard board(MinecraftServer server) {
		return server.worldServerForDimension(0).getScoreboard();
	}

	private static ScorePlayerTeam team(Scoreboard sb, String name) throws CommandException {
		ScorePlayerTeam t = sb.getTeam(name);

		if (t == null) {
			throw new CommandException("team.notFound", new Object[] { name });
		}

		return t;
	}

	public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
		if (args.length < 1) {
			throw this.usage();
		}

		Scoreboard sb = board(server);

		switch (args[0]) {
		case "add": {
			String name = arg(args, 1);

			if (sb.getTeam(name) != null) {
				throw new CommandException("commands.team.add.duplicate", new Object[0]);
			}

			if (name.length() > 16) {
				throw new CommandException("commands.scoreboard.teams.add.tooLong", new Object[] { name, Integer.valueOf(16) });
			}

			ScorePlayerTeam t = sb.createTeam(name);

			if (args.length > 2) {
				t.setTeamName(clip(text(buildString(args, 2)).getFormattedText(), 32));
			}

			sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, sb.getTeams().size());
			notifyCommandListener(sender, this, "commands.team.add.success", new Object[] { name });
			return;
		}
		case "remove": {
			ScorePlayerTeam t = team(sb, arg(args, 1));
			sb.removeTeam(t);
			sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, sb.getTeams().size());
			notifyCommandListener(sender, this, "commands.team.remove.success", new Object[] { t.getRegisteredName() });
			return;
		}
		case "empty": {
			ScorePlayerTeam t = team(sb, arg(args, 1));
			List<String> members = new ArrayList<String>(t.getMembershipCollection());

			if (members.isEmpty()) {
				throw new CommandException("commands.team.empty.unchanged", new Object[0]);
			}

			for (String m : members) {
				sb.removePlayerFromTeam(m, t);
			}

			sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, members.size());
			notifyCommandListener(sender, this, "commands.team.empty.success", new Object[] { Integer.valueOf(members.size()), t.getRegisteredName() });
			return;
		}
		case "join": {
			ScorePlayerTeam t = team(sb, arg(args, 1));
			List<String> who = args.length > 2 ? holders(server, sender, args[2]) : holders(server, sender, "@s");

			if (who.isEmpty()) {
				throw new EntityNotFoundException("argument.entity.notfound.entity", new Object[0]);
			}

			for (String m : who) {
				sb.addPlayerToTeam(m, t.getRegisteredName());
			}

			sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, who.size());
			notifyCommandListener(sender, this, "commands.team.join.success." + single(who),
					new Object[] { who.size() == 1 ? displayName(server, sender, args.length > 2 ? args[2] : "@s", who.get(0)) : Integer.valueOf(who.size()),
							t.getRegisteredName() });
			return;
		}
		case "leave": {
			List<String> who = holders(server, sender, arg(args, 1));
			int n = 0;

			for (String m : who) {
				if (sb.removePlayerFromTeams(m)) {
					++n;
				}
			}

			if (n == 0) {
				throw new CommandException("commands.scoreboard.teams.leave.failure", new Object[] { Integer.valueOf(who.size()), joinNames(who) });
			}

			sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, n);
			notifyCommandListener(sender, this, "commands.team.leave.success." + single(who),
					new Object[] { who.size() == 1 ? displayName(server, sender, args[1], who.get(0)) : Integer.valueOf(who.size()) });
			return;
		}
		case "list": {
			if (args.length > 1) {
				ScorePlayerTeam t = team(sb, args[1]);
				List<String> members = new ArrayList<String>(t.getMembershipCollection());
				sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, members.size());

				if (members.isEmpty()) {
					notifyCommandListener(sender, this, "commands.team.list.members.empty", new Object[] { t.getRegisteredName() });
				} else {
					notifyCommandListener(sender, this, "commands.team.list.members.success",
							new Object[] { t.getRegisteredName(), Integer.valueOf(members.size()), joinNames(members) });
				}
			} else {
				List<String> names = new ArrayList<String>(sb.getTeamNames());
				sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, names.size());

				if (names.isEmpty()) {
					notifyCommandListener(sender, this, "commands.team.list.teams.empty", new Object[0]);
				} else {
					notifyCommandListener(sender, this, "commands.team.list.teams.success", new Object[] { Integer.valueOf(names.size()), joinNames(names) });
				}
			}

			return;
		}
		case "modify":
			this.modify(sender, team(sb, arg(args, 1)), arg(args, 2), args);
			return;
		default:
			throw this.usage();
		}
	}

	private static Object displayName(MinecraftServer server, ICommandSender sender, String word, String holder) {
		try {
			List<Entity> l = getEntityList(server, sender, word);

			if (l.size() == 1) {
				return l.get(0).getDisplayName();
			}
		} catch (CommandException e) {
			// (a name that isn't online)
		}

		return holder;
	}

	private static String clip(String s, int max) {
		return s.length() > max ? s.substring(0, max) : s;
	}

	/** The prefix without the team's colour code at its end (the colour colours the name, as in 1.20). */
	private static String userPrefix(ScorePlayerTeam t) {
		String p = t.getColorPrefix();
		TextFormatting c = t.getChatFormat();

		if (c != null && c != TextFormatting.RESET && p.endsWith(c.toString())) {
			return p.substring(0, p.length() - c.toString().length());
		}

		return p;
	}

	private static String userSuffix(ScorePlayerTeam t) {
		String s = t.getColorSuffix();
		return s.startsWith(TextFormatting.RESET.toString()) ? s.substring(2) : s;
	}

	private static void apply(ScorePlayerTeam t, String prefix, String suffix) {
		TextFormatting c = t.getChatFormat();
		boolean colored = c != null && c != TextFormatting.RESET;
		t.setNamePrefix(clip(prefix, colored ? 14 : 16) + (colored ? c.toString() : ""));
		t.setNameSuffix(colored || !suffix.isEmpty() ? clip(TextFormatting.RESET.toString() + suffix, 16) : "");
	}

	private void modify(ICommandSender sender, ScorePlayerTeam t, String option, String[] args) throws CommandException {
		String value = arg(args, 3);
		String name = t.getRegisteredName();

		switch (option) {
		case "displayName": {
			String n = clip(text(buildString(args, 3)).getFormattedText(), 32);

			if (n.equals(t.getTeamName())) {
				throw new CommandException("commands.team.option.name.unchanged", new Object[0]);
			}

			t.setTeamName(n);
			notifyCommandListener(sender, this, "commands.team.option.name.success", new Object[] { name });
			break;
		}
		case "color": {
			TextFormatting c = TextFormatting.getValueByName(value);

			if (c == null || !c.isColor() && c != TextFormatting.RESET) {
				throw new CommandException("argument.color.invalid", new Object[] { value });
			}

			if (c == t.getChatFormat()) {
				throw new CommandException("commands.team.option.color.unchanged", new Object[0]);
			}

			String p = userPrefix(t), s = userSuffix(t);
			t.setChatFormat(c);
			apply(t, p, s);
			notifyCommandListener(sender, this, "commands.team.option.color.success", new Object[] { name, c.getFriendlyName() });
			break;
		}
		case "friendlyFire":
		case "seeFriendlyInvisibles": {
			boolean on = parseBoolean(value);
			boolean ff = option.equals("friendlyFire");
			boolean was = ff ? t.getAllowFriendlyFire() : t.getSeeFriendlyInvisiblesEnabled();
			String k = ff ? "friendlyfire" : "seeFriendlyInvisibles";

			if (was == on) {
				throw new CommandException("commands.team.option." + k + (on ? ".alreadyEnabled" : ".alreadyDisabled"), new Object[0]);
			}

			if (ff) {
				t.setAllowFriendlyFire(on);
			} else {
				t.setSeeFriendlyInvisiblesEnabled(on);
			}

			notifyCommandListener(sender, this, "commands.team.option." + k + (on ? ".enabled" : ".disabled"), new Object[] { name });
			break;
		}
		case "nametagVisibility":
		case "deathMessageVisibility": {
			Team.EnumVisible v = Team.EnumVisible.getByName(value);

			if (v == null) {
				throw new CommandException("argument.enum.invalid", new Object[] { value });
			}

			boolean tag = option.equals("nametagVisibility");

			if ((tag ? t.getNameTagVisibility() : t.getDeathMessageVisibility()) == v) {
				throw new CommandException("commands.team.option." + option + ".unchanged", new Object[0]);
			}

			if (tag) {
				t.setNameTagVisibility(v);
			} else {
				t.setDeathMessageVisibility(v);
			}

			notifyCommandListener(sender, this, "commands.team.option." + option + ".success", new Object[] { name, value });
			break;
		}
		case "collisionRule": {
			Team.CollisionRule r = Team.CollisionRule.getByName(value);

			if (r == null) {
				throw new CommandException("argument.enum.invalid", new Object[] { value });
			}

			if (t.getCollisionRule() == r) {
				throw new CommandException("commands.team.option.collisionRule.unchanged", new Object[0]);
			}

			t.setCollisionRule(r);
			notifyCommandListener(sender, this, "commands.team.option.collisionRule.success", new Object[] { name, value });
			break;
		}
		case "prefix":
		case "suffix": {
			String v = text(buildString(args, 3)).getFormattedText();

			if (option.equals("prefix")) {
				apply(t, v, userSuffix(t));
			} else {
				apply(t, userPrefix(t), v);
			}

			notifyCommandListener(sender, this, "commands.team.option." + option + ".success", new Object[] { v });
			break;
		}
		default:
			throw this.usage();
		}
	}

	public boolean isUsernameIndex(String[] args, int index) {
		return false;
	}

	public List<String> getTabCompletionOptions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
		Scoreboard sb = board(server);

		if (args.length == 1) {
			return getListOfStringsMatchingLastWord(args, new String[] { "add", "remove", "empty", "join", "leave", "list", "modify" });
		} else if (args.length == 2 && !args[0].equals("add") && !args[0].equals("leave")) {
			return getListOfStringsMatchingLastWord(args, sb.getTeamNames());
		} else if (args.length == 2 && args[0].equals("leave") || args.length == 3 && args[0].equals("join")) {
			return getListOfStringsMatchingLastWord(args, server.getAllUsernames());
		} else if (args.length == 3 && args[0].equals("modify")) {
			return getListOfStringsMatchingLastWord(args, OPTIONS);
		} else if (args.length == 4 && args[0].equals("modify")) {
			switch (args[2]) {
			case "color":
				return getListOfStringsMatchingLastWord(args, TextFormatting.getValidValues(true, false));
			case "friendlyFire":
			case "seeFriendlyInvisibles":
				return getListOfStringsMatchingLastWord(args, new String[] { "true", "false" });
			case "nametagVisibility":
			case "deathMessageVisibility":
				return getListOfStringsMatchingLastWord(args, Team.EnumVisible.getNames());
			case "collisionRule":
				return getListOfStringsMatchingLastWord(args, Team.CollisionRule.getNames());
			default:
				break;
			}
		}

		return Collections.<String>emptyList();
	}
}
