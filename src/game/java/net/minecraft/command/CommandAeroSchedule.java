package net.minecraft.command;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;

/** Aero Client (Minecraft 1.20 batch 17): 1.14's /schedule function &lt;function&gt; &lt;time&gt; [append|replace] | clear &lt;function&gt;. */
public class CommandAeroSchedule extends CommandAeroBase {
	public String getCommandName() {
		return "schedule";
	}

	/** 1.13's time: ticks, or a number with t, s or d. */
	public static int ticks(String s) throws CommandException {
		int scale = 1;
		String n = s;

		if (s.endsWith("d")) {
			scale = 24000;
			n = s.substring(0, s.length() - 1);
		} else if (s.endsWith("s")) {
			scale = 20;
			n = s.substring(0, s.length() - 1);
		} else if (s.endsWith("t")) {
			n = s.substring(0, s.length() - 1);
		}

		double v;

		try {
			v = Double.parseDouble(n);
		} catch (NumberFormatException e) {
			throw new CommandException("argument.time.invalid_unit", new Object[0]);
		}

		if (v < 0.0D) {
			throw new CommandException("argument.time.invalid_tick_count", new Object[0]);
		}

		return (int) Math.round(v * scale);
	}

	public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
		if (args.length < 2) {
			throw this.usage();
		}

		AeroCommandData data = AeroCommandData.get(server);
		String id = args[1].startsWith("#") ? args[1] : new ResourceLocation(args[1]).toString();

		if (args[0].equals("clear")) {
			List<Long> l = data.schedules.remove(id);

			if (l == null || l.isEmpty()) {
				throw new CommandException("commands.schedule.cleared.failure", new Object[] { id });
			}

			data.markDirty();
			sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, l.size());
			notifyCommandListener(sender, this, "commands.schedule.cleared.success", new Object[] { Integer.valueOf(l.size()), id });
			return;
		}

		if (!args[0].equals("function") || args.length < 3) {
			throw this.usage();
		}

		if (id.startsWith("#")) {
			// (batch 18: a data pack's function tag)
			if (!server.func_193030_aL().aeroHasTag(new ResourceLocation(id.substring(1)))) {
				throw new CommandException("arguments.function.tag.unknown", new Object[] { id.substring(1) });
			}
		} else if (server.func_193030_aL().func_193058_a(new ResourceLocation(id)) == null) {
			throw new CommandException("arguments.function.unknown", new Object[] { id });
		}

		int t = ticks(args[2]);

		if (t == 0) {
			throw new CommandException("commands.schedule.same_tick", new Object[0]);
		}

		boolean append = args.length > 3 && args[3].equals("append");
		long when = server.worldServerForDimension(0).getTotalWorldTime() + t;
		List<Long> l = data.schedules.get(id);

		if (l == null || !append) {
			l = new ArrayList<Long>();
			data.schedules.put(id, l);
		}

		l.add(Long.valueOf(when));
		data.markDirty();
		sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, (int) (when % 2147483647L));
		notifyCommandListener(sender, this, "commands.schedule.created.function", new Object[] { id, Integer.valueOf(t), Long.valueOf(when) });
	}

	public boolean isUsernameIndex(String[] args, int index) {
		return false;
	}

	public List<String> getTabCompletionOptions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
		if (args.length == 1) {
			return getListOfStringsMatchingLastWord(args, new String[] { "function", "clear" });
		} else if (args.length == 2) {
			return getListOfStringsMatchingLastWord(args, args[0].equals("clear") ? AeroCommandData.get(server).schedules.keySet()
					: server.func_193030_aL().func_193066_d().keySet());
		} else if (args.length == 4) {
			return getListOfStringsMatchingLastWord(args, new String[] { "append", "replace" });
		}

		return Collections.<String>emptyList();
	}
}
