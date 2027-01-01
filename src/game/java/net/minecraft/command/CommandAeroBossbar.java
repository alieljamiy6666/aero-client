package net.minecraft.command;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftUUID;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.BossInfo;

/**
 * Aero Client (Minecraft 1.20 batch 17): 1.13's /bossbar (add, get, list, remove, set color, max, name, players,
 * style, value, visible). The bars are kept with the world.
 */
public class CommandAeroBossbar extends CommandAeroBase {
	public String getCommandName() {
		return "bossbar";
	}

	private static AeroCommandData.Bar bar(MinecraftServer server, String id) throws CommandException {
		String key = new ResourceLocation(id).toString();
		AeroCommandData.Bar b = AeroCommandData.get(server).bars.get(key);

		if (b == null) {
			throw new CommandException("commands.bossbar.unknown", new Object[] { key });
		}

		return b;
	}

	/** 1.20's "[name]". */
	private static ITextComponent shown(AeroCommandData.Bar b) {
		ITextComponent c = new TextComponentString("[");
		c.appendSibling(b.info.getName().createCopy());
		c.appendText("]");
		return c;
	}

	public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
		if (args.length < 1) {
			throw this.usage();
		}

		AeroCommandData data = AeroCommandData.get(server);

		switch (args[0]) {
		case "add": {
			String id = new ResourceLocation(arg(args, 1)).toString();

			if (data.bars.containsKey(id)) {
				throw new CommandException("commands.bossbar.create.failed", new Object[] { id });
			}

			AeroCommandData.Bar b = data.addBar(id, text(buildString(args, 2)));
			sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, data.bars.size());
			notifyCommandListener(sender, this, "commands.bossbar.create.success", new Object[] { shown(b) });
			return;
		}
		case "remove": {
			AeroCommandData.Bar b = bar(server, arg(args, 1));
			b.info.removeAllPlayers();
			data.bars.remove(b.id);
			data.markDirty();
			sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, data.bars.size());
			notifyCommandListener(sender, this, "commands.bossbar.remove.success", new Object[] { shown(b) });
			return;
		}
		case "list": {
			sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, data.bars.size());

			if (data.bars.isEmpty()) {
				notifyCommandListener(sender, this, "commands.bossbar.list.bars.none", new Object[0]);
			} else {
				ITextComponent all = new TextComponentString("");
				boolean first = true;

				for (AeroCommandData.Bar b : data.bars.values()) {
					if (!first) {
						all.appendText(", ");
					}

					all.appendSibling(shown(b));
					first = false;
				}

				notifyCommandListener(sender, this, "commands.bossbar.list.bars.some", new Object[] { Integer.valueOf(data.bars.size()), all });
			}

			return;
		}
		case "get": {
			AeroCommandData.Bar b = bar(server, arg(args, 1));
			String what = arg(args, 2);

			switch (what) {
			case "max":
				sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, b.max);
				notifyCommandListener(sender, this, "commands.bossbar.get.max", new Object[] { shown(b), Integer.valueOf(b.max) });
				return;
			case "value":
				sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, b.value);
				notifyCommandListener(sender, this, "commands.bossbar.get.value", new Object[] { shown(b), Integer.valueOf(b.value) });
				return;
			case "visible":
				sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, b.info.aeroIsVisible() ? 1 : 0);
				notifyCommandListener(sender, this, b.info.aeroIsVisible() ? "commands.bossbar.get.visible.visible" : "commands.bossbar.get.visible.hidden",
						new Object[] { shown(b) });
				return;
			case "players": {
				List<String> names = new ArrayList<String>();

				for (EntityPlayerMP p : b.info.getPlayers()) {
					names.add(p.getName());
				}

				sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, names.size());

				if (names.isEmpty()) {
					notifyCommandListener(sender, this, "commands.bossbar.get.players.none", new Object[] { shown(b) });
				} else {
					notifyCommandListener(sender, this, "commands.bossbar.get.players.some",
							new Object[] { shown(b), Integer.valueOf(names.size()), joinNames(names) });
				}

				return;
			}
			default:
				throw this.usage();
			}
		}
		case "set":
			this.set(server, sender, bar(server, arg(args, 1)), arg(args, 2), args);
			data.markDirty();
			return;
		default:
			throw this.usage();
		}
	}

	private void set(MinecraftServer server, ICommandSender sender, AeroCommandData.Bar b, String what, String[] args) throws CommandException {
		switch (what) {
		case "color": {
			BossInfo.Color c = color(arg(args, 3));

			if (b.info.getColor() == c) {
				throw new CommandException("commands.bossbar.set.color.unchanged", new Object[0]);
			}

			b.info.setColor(c);
			notifyCommandListener(sender, this, "commands.bossbar.set.color.success", new Object[] { shown(b) });
			return;
		}
		case "style": {
			BossInfo.Overlay o = style(arg(args, 3));

			if (b.info.getOverlay() == o) {
				throw new CommandException("commands.bossbar.set.style.unchanged", new Object[0]);
			}

			b.info.setOverlay(o);
			notifyCommandListener(sender, this, "commands.bossbar.set.style.success", new Object[] { shown(b) });
			return;
		}
		case "max": {
			int m = parseInt(arg(args, 3), 1);

			if (m == b.max) {
				throw new CommandException("commands.bossbar.set.max.unchanged", new Object[0]);
			}

			b.max = m;
			b.update();
			sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, m);
			notifyCommandListener(sender, this, "commands.bossbar.set.max.success", new Object[] { shown(b), Integer.valueOf(m) });
			return;
		}
		case "value": {
			int v = parseInt(arg(args, 3), 0);

			if (v == b.value) {
				throw new CommandException("commands.bossbar.set.value.unchanged", new Object[0]);
			}

			b.value = v;
			b.update();
			sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, v);
			notifyCommandListener(sender, this, "commands.bossbar.set.value.success", new Object[] { shown(b), Integer.valueOf(v) });
			return;
		}
		case "name": {
			ITextComponent n = text(buildString(args, 3));

			if (n.equals(b.info.getName())) {
				throw new CommandException("commands.bossbar.set.name.unchanged", new Object[0]);
			}

			b.info.setName(n);
			b.nameJson = ITextComponent.Serializer.componentToJson(n);
			notifyCommandListener(sender, this, "commands.bossbar.set.name.success", new Object[] { shown(b) });
			return;
		}
		case "visible": {
			boolean v = parseBoolean(arg(args, 3));

			if (v == b.info.aeroIsVisible()) {
				throw new CommandException(v ? "commands.bossbar.set.visibility.unchanged.visible" : "commands.bossbar.set.visibility.unchanged.hidden",
						new Object[0]);
			}

			b.info.setVisible(v);
			notifyCommandListener(sender, this, v ? "commands.bossbar.set.visible.success.visible" : "commands.bossbar.set.visible.success.hidden",
					new Object[] { shown(b) });
			return;
		}
		case "players": {
			Set<EaglercraftUUID> want = new HashSet<EaglercraftUUID>();
			List<String> names = new ArrayList<String>();

			if (args.length > 3) {
				for (EntityPlayerMP p : players(server, sender, args[3])) {
					if (want.add(p.getUniqueID())) {
						names.add(p.getName());
					}
				}
			}

			if (want.equals(b.players)) {
				throw new CommandException("commands.bossbar.set.players.unchanged", new Object[0]);
			}

			b.players.clear();
			b.players.addAll(want);
			AeroCommandData.get(server).syncBars(server);
			sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, names.size());

			if (names.isEmpty()) {
				notifyCommandListener(sender, this, "commands.bossbar.set.players.success.none", new Object[] { shown(b) });
			} else {
				notifyCommandListener(sender, this, "commands.bossbar.set.players.success.some",
						new Object[] { shown(b), Integer.valueOf(names.size()), joinNames(names) });
			}

			return;
		}
		default:
			throw this.usage();
		}
	}

	private static BossInfo.Color color(String s) throws CommandException {
		try {
			return BossInfo.Color.valueOf(s.toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			throw new CommandException("argument.enum.invalid", new Object[] { s });
		}
	}

	private static BossInfo.Overlay style(String s) throws CommandException {
		try {
			return BossInfo.Overlay.valueOf(s.toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			throw new CommandException("argument.enum.invalid", new Object[] { s });
		}
	}

	public boolean isUsernameIndex(String[] args, int index) {
		return false;
	}

	public List<String> getTabCompletionOptions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
		if (args.length == 1) {
			return getListOfStringsMatchingLastWord(args, new String[] { "add", "get", "list", "remove", "set" });
		} else if (args.length == 2 && !args[0].equals("add") && !args[0].equals("list")) {
			return getListOfStringsMatchingLastWord(args, AeroCommandData.get(server).bars.keySet());
		} else if (args.length == 3 && args[0].equals("get")) {
			return getListOfStringsMatchingLastWord(args, new String[] { "max", "players", "value", "visible" });
		} else if (args.length == 3 && args[0].equals("set")) {
			return getListOfStringsMatchingLastWord(args, new String[] { "color", "max", "name", "players", "style", "value", "visible" });
		} else if (args.length == 4 && args[0].equals("set")) {
			switch (args[2]) {
			case "color":
				return getListOfStringsMatchingLastWord(args, new String[] { "blue", "green", "pink", "purple", "red", "white", "yellow" });
			case "style":
				return getListOfStringsMatchingLastWord(args, new String[] { "progress", "notched_6", "notched_10", "notched_12", "notched_20" });
			case "visible":
				return getListOfStringsMatchingLastWord(args, new String[] { "true", "false" });
			case "players":
				return getListOfStringsMatchingLastWord(args, server.getAllUsernames());
			default:
				break;
			}
		}

		return Collections.<String>emptyList();
	}
}
