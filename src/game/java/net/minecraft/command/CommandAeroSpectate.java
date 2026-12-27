package net.minecraft.command;

import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameType;

/** Aero Client (Minecraft 1.20 batch 17): 1.15's /spectate [&lt;target&gt;] [&lt;player&gt;] (spectator mode only). */
public class CommandAeroSpectate extends CommandAeroBase {
	public String getCommandName() {
		return "spectate";
	}

	public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
		EntityPlayerMP p = args.length > 1 ? getPlayer(server, sender, args[1]) : getCommandSenderAsPlayer(sender);

		if (p.interactionManager.getGameType() != GameType.SPECTATOR) {
			throw new CommandException("commands.spectate.not_spectator", new Object[] { p.getDisplayName() });
		}

		if (args.length == 0) {
			p.setSpectatingEntity(p);
			notifyCommandListener(sender, this, "commands.spectate.success.stopped", new Object[0]);
			return;
		}

		Entity t = getEntity(server, sender, args[0]);

		if (t == p) {
			throw new CommandException("commands.spectate.self", new Object[0]);
		}

		if (t.world != p.world) {
			p.changeDimension(t.dimension);
		}

		p.setPositionAndUpdate(t.posX, t.posY, t.posZ);

		p.setSpectatingEntity(t);
		notifyCommandListener(sender, this, "commands.spectate.success.started", new Object[] { t.getDisplayName() });
	}

	public boolean isUsernameIndex(String[] args, int index) {
		return false;
	}

	public List<String> getTabCompletionOptions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
		return args.length <= 2 ? getListOfStringsMatchingLastWord(args, server.getAllUsernames()) : Collections.<String>emptyList();
	}
}
