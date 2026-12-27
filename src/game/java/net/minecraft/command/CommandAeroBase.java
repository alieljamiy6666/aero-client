package net.minecraft.command;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;

/**
 * Aero Client (Minecraft 1.20 batch 17): what 1.13+'s new commands share: targets that may be several entities,
 * score holder names, JSON text and joined lists.
 */
public abstract class CommandAeroBase extends CommandBase {
	public int getRequiredPermissionLevel() {
		return 2;
	}

	public String getCommandUsage(ICommandSender sender) {
		return "commands." + this.getCommandName() + ".usage";
	}

	protected WrongUsageException usage() {
		return new WrongUsageException("commands." + this.getCommandName() + ".usage", new Object[0]);
	}

	protected static String arg(String[] args, int i) throws CommandException {
		if (i >= args.length) {
			throw new WrongUsageException("commands.generic.syntax", new Object[0]);
		}

		return args[i];
	}

	/** Entities (a selector, a player's name or a UUID); fails if none. */
	protected static List<Entity> entities(MinecraftServer server, ICommandSender sender, String word) throws CommandException {
		List<Entity> l = getEntityList(server, sender, word);

		if (l.isEmpty()) {
			throw new EntityNotFoundException("argument.entity.notfound.entity", new Object[0]);
		}

		return l;
	}

	protected static List<EntityPlayerMP> players(MinecraftServer server, ICommandSender sender, String word) throws CommandException {
		List<EntityPlayerMP> l = new ArrayList<EntityPlayerMP>();

		for (Entity e : getEntityList(server, sender, word)) {
			if (e instanceof EntityPlayerMP) {
				l.add((EntityPlayerMP) e);
			}
		}

		if (l.isEmpty()) {
			throw new PlayerNotFoundException("argument.entity.notfound.player", new Object[0]);
		}

		return l;
	}

	/** Score holders: entities' scoreboard names, or the word itself (a name that need not be online). */
	protected static List<String> holders(MinecraftServer server, ICommandSender sender, String word) throws CommandException {
		List<String> l = new ArrayList<String>();

		if (word.startsWith("@")) {
			for (Entity e : getEntityList(server, sender, word)) {
				l.add(holderName(e));
			}
		} else {
			l.add(word);
		}

		return l;
	}

	public static String holderName(Entity e) {
		return e instanceof EntityPlayer ? e.getName() : e.getCachedUniqueIdString();
	}

	/** JSON text (or plain words) as a component. */
	protected static ITextComponent text(String s) {
		String t = s.trim();

		if (t.startsWith("{") || t.startsWith("[") || t.startsWith("\"")) {
			try {
				ITextComponent c = ITextComponent.Serializer.jsonToComponent(t);

				if (c != null) {
					return c;
				}
			} catch (Exception e) {
				// (not JSON: plain words)
			}
		}

		return new TextComponentString(s);
	}

	protected static String joinNames(Collection<String> names) {
		StringBuilder b = new StringBuilder();

		for (String n : names) {
			if (b.length() > 0) {
				b.append(", ");
			}

			b.append(n);
		}

		return b.toString();
	}

	protected static Object target(List<? extends Entity> l) {
		return l.size() == 1 ? l.get(0).getDisplayName() : Integer.valueOf(l.size());
	}

	protected static String single(List<?> l) {
		return l.size() == 1 ? "single" : "multiple";
	}
}
