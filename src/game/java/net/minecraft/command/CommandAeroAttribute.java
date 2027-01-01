package net.minecraft.command;

import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.EaglercraftUUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;

/**
 * Aero Client (Minecraft 1.20 batch 17): 1.16's /attribute &lt;target&gt; &lt;attribute&gt; get [scale] | base (get [scale] |
 * set &lt;value&gt;) | modifier (add &lt;uuid&gt; &lt;name&gt; &lt;value&gt; add|multiply|multiply_base | remove &lt;uuid&gt; | value get
 * &lt;uuid&gt; [scale]), with 1.20's attribute names.
 */
public class CommandAeroAttribute extends CommandAeroBase {
	private static final String[] NAMES = { "generic.max_health", "generic.follow_range", "generic.knockback_resistance", "generic.movement_speed",
			"generic.flying_speed", "generic.attack_damage", "generic.attack_speed", "generic.armor", "generic.armor_toughness", "generic.luck",
			"zombie.spawn_reinforcements", "horse.jump_strength" };

	public String getCommandName() {
		return "attribute";
	}

	/** generic.max_health -> generic.maxHealth. */
	static String name112(String name) {
		String n = name.startsWith("minecraft:") ? name.substring(10) : name;
		StringBuilder b = new StringBuilder();
		boolean up = false;

		for (char c : n.toCharArray()) {
			if (c == '_') {
				up = true;
			} else {
				b.append(up ? Character.toUpperCase(c) : c);
				up = false;
			}
		}

		return b.toString();
	}

	public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
		if (args.length < 3) {
			throw this.usage();
		}

		Entity e = getEntity(server, sender, args[0]);
		String attr = args[1].contains(":") ? args[1] : "minecraft:" + args[1];

		if (!(e instanceof EntityLivingBase)) {
			throw new CommandException("commands.attribute.failed.entity", new Object[] { e.getDisplayName() });
		}

		IAttributeInstance a = ((EntityLivingBase) e).getAttributeMap().getAttributeInstanceByName(name112(args[1]));

		if (a == null) {
			throw new CommandException("commands.attribute.failed.no_attribute", new Object[] { e.getDisplayName(), attr });
		}

		switch (args[2]) {
		case "get": {
			double scale = args.length > 3 ? parseDouble(args[3]) : 1.0D;
			double v = a.getAttributeValue();
			sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, (int) (v * scale));
			notifyCommandListener(sender, this, "commands.attribute.value.get.success", new Object[] { attr, e.getDisplayName(), Double.valueOf(v) });
			return;
		}
		case "base": {
			String op = arg(args, 3);

			if (op.equals("get")) {
				double scale = args.length > 4 ? parseDouble(args[4]) : 1.0D;
				double v = a.getBaseValue();
				sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, (int) (v * scale));
				notifyCommandListener(sender, this, "commands.attribute.base_value.get.success", new Object[] { attr, e.getDisplayName(), Double.valueOf(v) });
			} else if (op.equals("set")) {
				double v = parseDouble(arg(args, 4));
				a.setBaseValue(v);
				notifyCommandListener(sender, this, "commands.attribute.base_value.set.success", new Object[] { attr, e.getDisplayName(), Double.valueOf(v) });
			} else {
				throw this.usage();
			}

			return;
		}
		case "modifier": {
			String op = arg(args, 3);

			if (op.equals("add")) {
				EaglercraftUUID id = uuid(arg(args, 4));
				String name = arg(args, 5);
				double v = parseDouble(arg(args, 6));
				String how = arg(args, 7);
				int operation = how.equals("add") ? 0 : how.equals("multiply_base") ? 1 : how.equals("multiply") ? 2 : -1;

				if (operation < 0) {
					throw new CommandException("argument.enum.invalid", new Object[] { how });
				}

				if (a.getModifier(id) != null) {
					throw new CommandException("commands.attribute.failed.modifier_already_present", new Object[] { id.toString(), attr, e.getDisplayName() });
				}

				a.applyModifier(new AttributeModifier(id, name, v, operation));
				notifyCommandListener(sender, this, "commands.attribute.modifier.add.success", new Object[] { id.toString(), attr, e.getDisplayName() });
			} else if (op.equals("remove")) {
				EaglercraftUUID id = uuid(arg(args, 4));

				if (a.getModifier(id) == null) {
					throw new CommandException("commands.attribute.failed.no_modifier", new Object[] { attr, e.getDisplayName(), id.toString() });
				}

				a.removeModifier(id);
				notifyCommandListener(sender, this, "commands.attribute.modifier.remove.success", new Object[] { id.toString(), attr, e.getDisplayName() });
			} else if (op.equals("value") && args.length > 5 && args[4].equals("get")) {
				EaglercraftUUID id = uuid(args[5]);
				AttributeModifier m = a.getModifier(id);

				if (m == null) {
					throw new CommandException("commands.attribute.failed.no_modifier", new Object[] { attr, e.getDisplayName(), id.toString() });
				}

				double scale = args.length > 6 ? parseDouble(args[6]) : 1.0D;
				sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, (int) (m.getAmount() * scale));
				notifyCommandListener(sender, this, "commands.attribute.modifier.value.get.success",
						new Object[] { id.toString(), attr, e.getDisplayName(), Double.valueOf(m.getAmount()) });
			} else {
				throw this.usage();
			}

			return;
		}
		default:
			throw this.usage();
		}
	}

	private static EaglercraftUUID uuid(String s) throws CommandException {
		try {
			return EaglercraftUUID.fromString(s);
		} catch (RuntimeException e) {
			throw new CommandException("argument.uuid.invalid", new Object[0]);
		}
	}

	public boolean isUsernameIndex(String[] args, int index) {
		return false;
	}

	public List<String> getTabCompletionOptions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
		if (args.length == 1) {
			return getListOfStringsMatchingLastWord(args, server.getAllUsernames());
		} else if (args.length == 2) {
			return getListOfStringsMatchingLastWord(args, NAMES);
		} else if (args.length == 3) {
			return getListOfStringsMatchingLastWord(args, new String[] { "get", "base", "modifier" });
		} else if (args.length == 4 && args[2].equals("base")) {
			return getListOfStringsMatchingLastWord(args, new String[] { "get", "set" });
		} else if (args.length == 4 && args[2].equals("modifier")) {
			return getListOfStringsMatchingLastWord(args, new String[] { "add", "remove", "value" });
		} else if (args.length == 8 && args[3].equals("add")) {
			return getListOfStringsMatchingLastWord(args, new String[] { "add", "multiply", "multiply_base" });
		}

		return Collections.<String>emptyList();
	}
}
