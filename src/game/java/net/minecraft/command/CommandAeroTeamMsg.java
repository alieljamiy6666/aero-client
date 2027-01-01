package net.minecraft.command;

import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Team;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.event.ClickEvent;
import net.minecraft.util.text.event.HoverEvent;

/** Aero Client (Minecraft 1.20 batch 17): 1.13's /teammsg (and /tm): a message to everyone on your team. */
public class CommandAeroTeamMsg extends CommandAeroBase {
	public String getCommandName() {
		return "teammsg";
	}

	public int getRequiredPermissionLevel() {
		return 0;
	}

	public boolean checkPermission(MinecraftServer server, ICommandSender sender) {
		return true;
	}

	public List<String> getCommandAliases() {
		return Collections.singletonList("tm");
	}

	public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
		if (args.length < 1) {
			throw this.usage();
		}

		Entity e = sender.getCommandSenderEntity();
		Team t = e == null ? null : e.getTeam();

		if (!(t instanceof ScorePlayerTeam)) {
			throw new CommandException("commands.teammsg.failed.noteam", new Object[0]);
		}

		ScorePlayerTeam team = (ScorePlayerTeam) t;
		ITextComponent name = new TextComponentString("[" + team.getTeamName() + "]");
		name.getStyle().setColor(team.getChatFormat());
		name.getStyle().setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new TextComponentTranslation("chat.type.team.hover")));
		name.getStyle().setClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/teammsg "));
		ITextComponent message = new TextComponentString(buildString(args, 0));

		for (EntityPlayerMP p : server.getPlayerList().getPlayerList()) {
			if (p == e) {
				p.addChatMessage(new TextComponentTranslation("chat.type.team.sent", new Object[] { name, e.getDisplayName(), message }));
			} else if (p.getTeam() == team) {
				p.addChatMessage(new TextComponentTranslation("chat.type.team.text", new Object[] { name, e.getDisplayName(), message }));
			}
		}

		sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, team.getMembershipCollection().size());
	}

	public boolean isUsernameIndex(String[] args, int index) {
		return false;
	}

	public List<String> getTabCompletionOptions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
		return Collections.<String>emptyList();
	}
}
