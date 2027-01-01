package net.minecraft.command;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.event.HoverEvent;
import net.minecraft.world.storage.AeroDataPacks;

/**
 * Aero Client (Minecraft 1.20 batch 18): 1.13's /datapack: list [available|enabled], enable &lt;pack&gt;
 * [first|last|before &lt;pack&gt;|after &lt;pack&gt;], disable &lt;pack&gt;. Packs are "vanilla" and "file/&lt;name&gt;" (in quotes,
 * as in 1.20: "file/My Pack.zip"); a change reloads the world's data.
 */
public class CommandAeroDatapack extends CommandAeroBase {
	public String getCommandName() {
		return "datapack";
	}

	/** The words with quoted ones ("file/My Pack.zip") joined and unquoted. */
	static List<String> words(String[] args) {
		List<String> out = new ArrayList<String>();
		StringBuilder cur = null;

		for (String a : args) {
			if (cur != null) {
				cur.append(' ').append(a);

				if (a.endsWith("\"")) {
					out.add(unquote(cur.toString()));
					cur = null;
				}
			} else if (a.startsWith("\"") && !(a.length() > 1 && a.endsWith("\""))) {
				cur = new StringBuilder(a);
			} else {
				out.add(unquote(a));
			}
		}

		if (cur != null) {
			out.add(unquote(cur.toString()));
		}

		return out;
	}

	static String unquote(String s) {
		if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
			return s.substring(1, s.length() - 1).replace("\\\"", "\"").replace("\\\\", "\\");
		}

		return s;
	}

	/** A pack as 1.20 shows it in chat: [id], its description on hover. */
	static ITextComponent link(AeroDataPacks packs, String id) {
		ITextComponent c = new TextComponentString("[" + id + "]");
		AeroDataPacks.Pack p = packs.pack(id);
		c.getStyle().setColor(packs.isEnabled(id) ? TextFormatting.GREEN : TextFormatting.RED);

		if (p != null) {
			c.getStyle().setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new TextComponentString(id + "\n" + p.description)));
		}

		return c;
	}

	static ITextComponent list(AeroDataPacks packs, List<String> ids) {
		ITextComponent c = new TextComponentString("");

		for (int i = 0; i < ids.size(); ++i) {
			if (i > 0) {
				c.appendText(", ");
			}

			c.appendSibling(link(packs, ids.get(i)));
		}

		return c;
	}

	public void execute(MinecraftServer server, ICommandSender sender, String[] rawArgs) throws CommandException {
		List<String> args = words(rawArgs);
		AeroDataPacks packs = AeroDataPacks.current();

		if (args.isEmpty() || packs == null) {
			throw this.usage();
		}

		switch (args.get(0)) {
		case "list": {
			String which = args.size() > 1 ? args.get(1) : "both";

			if (which.equals("enabled") || which.equals("both")) {
				List<String> on = packs.enabled();

				if (on.isEmpty()) {
					sender.addChatMessage(new net.minecraft.util.text.TextComponentTranslation("commands.datapack.list.enabled.none"));
				} else {
					sender.addChatMessage(new net.minecraft.util.text.TextComponentTranslation("commands.datapack.list.enabled.success", on.size(), list(packs, on)));
				}

				sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, on.size());
			}

			if (which.equals("available") || which.equals("both")) {
				List<String> off = packs.availableIds();

				if (off.isEmpty()) {
					sender.addChatMessage(new net.minecraft.util.text.TextComponentTranslation("commands.datapack.list.available.none"));
				} else {
					sender.addChatMessage(new net.minecraft.util.text.TextComponentTranslation("commands.datapack.list.available.success", off.size(), list(packs, off)));
				}

				if (which.equals("available")) {
					sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, off.size());
				}
			}

			if (!which.equals("enabled") && !which.equals("available") && !which.equals("both")) {
				throw this.usage();
			}

			return;
		}
		case "enable": {
			String id = arg(args, 1);

			if (packs.pack(id) == null) {
				throw new CommandException("commands.datapack.unknown", new Object[] { id });
			}

			if (packs.isEnabled(id)) {
				throw new CommandException("commands.datapack.enable.failed", new Object[] { link(packs, id) });
			}

			String where = args.size() > 2 ? args.get(2) : "last";
			String other = null;

			if (where.equals("before") || where.equals("after")) {
				other = arg(args, 3);

				if (!packs.isEnabled(other)) {
					throw new CommandException("commands.datapack.disable.failed", new Object[] { other });
				}
			} else if (!where.equals("first") && !where.equals("last")) {
				throw this.usage();
			}

			packs.enable(id, where, other);
			notifyCommandListener(sender, this, "commands.datapack.modify.enable", new Object[] { link(packs, id) });
			server.func_193031_aM();
			sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, packs.enabled().size());
			return;
		}
		case "disable": {
			String id = arg(args, 1);

			if (packs.pack(id) == null) {
				throw new CommandException("commands.datapack.unknown", new Object[] { id });
			}

			if (AeroDataPacks.VANILLA.equals(id)) {
				throw new CommandException("aero.commands.datapack.vanilla", new Object[0]);
			}

			if (!packs.isEnabled(id)) {
				throw new CommandException("commands.datapack.disable.failed", new Object[] { link(packs, id) });
			}

			packs.disable(id);
			notifyCommandListener(sender, this, "commands.datapack.modify.disable", new Object[] { link(packs, id) });
			server.func_193031_aM();
			sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, packs.enabled().size());
			return;
		}
		default:
			throw this.usage();
		}
	}

	protected static String arg(List<String> args, int i) throws CommandException {
		if (i >= args.size()) {
			throw new WrongUsageException("commands.generic.syntax", new Object[0]);
		}

		return args.get(i);
	}

	private static List<String> quoted(List<String> ids) {
		List<String> out = new ArrayList<String>();

		for (String id : ids) {
			out.add(id.indexOf('/') >= 0 || id.indexOf(' ') >= 0 ? "\"" + id.replace("\"", "\\\"") + "\"" : id);
		}

		return out;
	}

	public List<String> getTabCompletionOptions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
		AeroDataPacks packs = AeroDataPacks.current();

		if (args.length == 1) {
			return getListOfStringsMatchingLastWord(args, new String[] { "list", "enable", "disable" });
		} else if (packs == null) {
			return Collections.<String>emptyList();
		} else if (args.length == 2 && args[0].equals("list")) {
			return getListOfStringsMatchingLastWord(args, new String[] { "available", "enabled" });
		} else if (args.length == 2 && args[0].equals("enable")) {
			return getListOfStringsMatchingLastWord(args, quoted(packs.availableIds()));
		} else if (args.length == 2 && args[0].equals("disable")) {
			List<String> on = new ArrayList<String>(packs.enabled());
			on.remove(AeroDataPacks.VANILLA);
			return getListOfStringsMatchingLastWord(args, quoted(on));
		} else if (args.length == 3 && args[0].equals("enable")) {
			return getListOfStringsMatchingLastWord(args, new String[] { "first", "last", "before", "after" });
		} else if (args.length == 4 && args[0].equals("enable") && (args[2].equals("before") || args[2].equals("after"))) {
			return getListOfStringsMatchingLastWord(args, quoted(packs.enabled()));
		}

		return Collections.<String>emptyList();
	}

}
