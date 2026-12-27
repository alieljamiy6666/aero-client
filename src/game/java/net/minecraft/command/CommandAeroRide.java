package net.minecraft.command;

import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;

/** Aero Client (Minecraft 1.20 batch 17): 1.19.4's /ride &lt;target&gt; mount &lt;vehicle&gt; | dismount. */
public class CommandAeroRide extends CommandAeroBase {
	public String getCommandName() {
		return "ride";
	}

	public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
		if (args.length < 2) {
			throw this.usage();
		}

		Entity rider = getEntity(server, sender, args[0]);

		if (args[1].equals("dismount")) {
			Entity v = rider.getRidingEntity();

			if (v == null) {
				throw new CommandException("commands.ride.not_riding", new Object[] { rider.getDisplayName() });
			}

			rider.dismountRidingEntity();
			notifyCommandListener(sender, this, "commands.ride.dismount.success", new Object[] { rider.getDisplayName(), v.getDisplayName() });
			return;
		}

		if (!args[1].equals("mount") || args.length < 3) {
			throw this.usage();
		}

		Entity vehicle = getEntity(server, sender, args[2]);
		Entity now = rider.getRidingEntity();

		if (now != null) {
			throw new CommandException("commands.ride.already_riding", new Object[] { rider.getDisplayName(), now.getDisplayName() });
		} else if (vehicle instanceof EntityPlayer) {
			throw new CommandException("commands.ride.mount.failure.cant_ride_players", new Object[0]);
		} else if (vehicle == rider || rider.isRidingOrBeingRiddenBy(vehicle) || vehicle.getLowestRidingEntity() == rider) {
			throw new CommandException("commands.ride.mount.failure.loop", new Object[0]);
		} else if (vehicle.world != rider.world) {
			throw new CommandException("commands.ride.mount.failure.wrong_dimension", new Object[0]);
		} else if (!rider.startRiding(vehicle, true)) {
			throw new CommandException("commands.ride.mount.failure.generic", new Object[] { rider.getDisplayName(), vehicle.getDisplayName() });
		}

		notifyCommandListener(sender, this, "commands.ride.mount.success", new Object[] { rider.getDisplayName(), vehicle.getDisplayName() });
	}

	public boolean isUsernameIndex(String[] args, int index) {
		return false;
	}

	public List<String> getTabCompletionOptions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
		if (args.length == 1 || args.length == 3) {
			return getListOfStringsMatchingLastWord(args, server.getAllUsernames());
		} else if (args.length == 2) {
			return getListOfStringsMatchingLastWord(args, new String[] { "mount", "dismount" });
		}

		return Collections.<String>emptyList();
	}
}
