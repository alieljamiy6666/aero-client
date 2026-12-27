package net.minecraft.command;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.entity.Entity;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;

/**
 * Aero Client (Minecraft 1.20 batch 17): 1.17's /item replace (block|entity) ... (with &lt;item&gt; [count] | from
 * (block|entity) ... &lt;slot&gt;). /item modify needs item modifiers from data packs, which this version doesn't have.
 */
public class CommandAeroItem extends CommandAeroBase {
	public String getCommandName() {
		return "item";
	}

	public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
		if (args.length < 1) {
			throw this.usage();
		}

		if (args[0].equals("modify")) {
			throw new CommandException("aero.commands.item.modify.unsupported", new Object[0]);
		}

		if (!args[0].equals("replace") || args.length < 4) {
			throw this.usage();
		}

		// the target
		boolean block = args[1].equals("block");
		int i;
		BlockPos pos = null;
		List<Entity> targets = null;

		if (block) {
			pos = parseBlockPos(sender, args, 2, false);
			i = 5;
		} else if (args[1].equals("entity")) {
			targets = entities(server, sender, args[2]);
			i = 3;
		} else {
			throw this.usage();
		}

		String slotName = arg(args, i++);
		int slot = AeroSlots.slot(slotName);
		String how = arg(args, i++);
		ItemStack stack;

		if (how.equals("with")) {
			Object[] j = AeroCommandSyntax.joinFrom(args, i);
			i = ((Integer) j[1]).intValue();
			stack = AeroCommandSyntax.itemStack((String) j[0], 1);
			int count = i < args.length ? parseInt(args[i], 1, 64) : 1;

			if (count > stack.getMaxStackSize()) {
				throw new CommandException("arguments.item.overstacked", new Object[] { stack.getTextComponent(), Integer.valueOf(stack.getMaxStackSize()) });
			}

			stack.func_190920_e(count);
		} else if (how.equals("from")) {
			String kind = arg(args, i++);

			if (kind.equals("block")) {
				BlockPos from = parseBlockPos(sender, args, i, false);
				i += 3;
				IInventory inv = AeroSlots.container(sender.getEntityWorld(), from, false);
				int s = AeroSlots.slot(arg(args, i++));

				if (s < 0 || s >= inv.getSizeInventory()) {
					throw new CommandException("commands.item.source.no_such_slot", new Object[] { Integer.valueOf(s) });
				}

				stack = inv.getStackInSlot(s).copy();
			} else if (kind.equals("entity")) {
				Entity from = getEntity(server, sender, arg(args, i++));
				int s = AeroSlots.slot(arg(args, i++));
				ItemStack got = AeroSlots.get(from, s);

				if (got == null) {
					throw new CommandException("commands.item.source.no_such_slot", new Object[] { Integer.valueOf(s) });
				}

				stack = got.copy();
			} else {
				throw this.usage();
			}

			if (i < args.length) {
				throw new CommandException("aero.commands.item.modify.unsupported", new Object[0]);
			}
		} else {
			throw this.usage();
		}

		if (block) {
			IInventory inv = AeroSlots.container(sender.getEntityWorld(), pos, true);

			if (slot < 0 || slot >= inv.getSizeInventory()) {
				throw new CommandException("commands.item.target.no_such_slot", new Object[] { Integer.valueOf(slot) });
			}

			inv.setInventorySlotContents(slot, stack);
			sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, 1);
			notifyCommandListener(sender, this, "commands.item.block.set.success",
					new Object[] { pos.getX(), pos.getY(), pos.getZ(), stack.getTextComponent() });
		} else {
			List<Entity> ok = new ArrayList<Entity>();

			for (Entity e : targets) {
				if (AeroSlots.set(e, slot, stack.copy())) {
					ok.add(e);
				}
			}

			if (ok.isEmpty()) {
				throw new CommandException("commands.item.target.no_changed.known_item", new Object[] { stack.getTextComponent(), slotName });
			}

			sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, ok.size());
			notifyCommandListener(sender, this, "commands.item.entity.set.success." + single(ok), new Object[] { target(ok), stack.getTextComponent() });
		}
	}

	public boolean isUsernameIndex(String[] args, int index) {
		return false;
	}

	public List<String> getTabCompletionOptions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
		if (args.length == 1) {
			return getListOfStringsMatchingLastWord(args, new String[] { "replace", "modify" });
		} else if (args.length == 2) {
			return getListOfStringsMatchingLastWord(args, new String[] { "block", "entity" });
		} else if (args.length == 3 && args[1].equals("entity")) {
			return getListOfStringsMatchingLastWord(args, server.getAllUsernames());
		} else if (args.length >= 3 && args.length <= 5 && args[1].equals("block")) {
			return getTabCompletionCoordinate(args, 2, pos);
		} else if (args.length == (args[1].equals("block") ? 6 : 4)) {
			return getListOfStringsMatchingLastWord(args, CommandReplaceItem.aeroSlotNames());
		} else if (args.length == (args[1].equals("block") ? 7 : 5)) {
			return getListOfStringsMatchingLastWord(args, new String[] { "with", "from" });
		}

		return Collections.<String>emptyList();
	}
}
