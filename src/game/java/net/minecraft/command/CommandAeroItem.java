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
 * (block|entity) ... &lt;slot&gt; [&lt;modifier&gt;]) and, with data packs (batch 18), /item modify (block|entity) ...
 * &lt;slot&gt; &lt;modifier&gt;.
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
			this.modify(server, sender, args);
			return;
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
				stack = modifier(sender, args[i++], stack);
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

	/** A data pack's item modifier applied to a copy of a stack (batch 18). */
	static ItemStack modifier(ICommandSender sender, String name, ItemStack stack) throws CommandException {
		net.minecraft.util.ResourceLocation id = new net.minecraft.util.ResourceLocation(name);

		if (!net.minecraft.world.storage.loot.AeroLoot.hasModifier(id)) {
			throw new CommandException("item_modifier.unknown", new Object[] { id });
		}

		net.minecraft.world.WorldServer w = (net.minecraft.world.WorldServer) sender.getEntityWorld();
		net.minecraft.world.storage.loot.AeroLoot.Ctx c = new net.minecraft.world.storage.loot.AeroLoot.Ctx(w, w.rand);
		c.thisEntity = sender.getCommandSenderEntity();
		c.origin = sender.getPositionVector();

		if (c.thisEntity instanceof net.minecraft.entity.player.EntityPlayer) {
			c.luck = ((net.minecraft.entity.player.EntityPlayer) c.thisEntity).getLuck();
		}

		return net.minecraft.world.storage.loot.AeroLoot.modifier(id, stack.copy(), c);
	}

	/** /item modify (block &lt;pos&gt; | entity &lt;targets&gt;) &lt;slot&gt; &lt;modifier&gt; (batch 18). */
	private void modify(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
		boolean block = args.length > 1 && args[1].equals("block");
		int i;

		if (block) {
			BlockPos pos = parseBlockPos(sender, args, 2, false);
			i = 5;
			String slotName = arg(args, i++);
			int slot = AeroSlots.slot(slotName);
			IInventory inv = AeroSlots.container(sender.getEntityWorld(), pos, true);

			if (slot < 0 || slot >= inv.getSizeInventory()) {
				throw new CommandException("commands.item.target.no_such_slot", new Object[] { Integer.valueOf(slot) });
			}

			ItemStack out = modifier(sender, arg(args, i++), inv.getStackInSlot(slot));
			inv.setInventorySlotContents(slot, out);
			sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, 1);
			notifyCommandListener(sender, this, "commands.item.block.set.success",
					new Object[] { pos.getX(), pos.getY(), pos.getZ(), out.getTextComponent() });
		} else if (args.length > 1 && args[1].equals("entity")) {
			List<Entity> targets = entities(server, sender, arg(args, 2));
			i = 3;
			String slotName = arg(args, i++);
			int slot = AeroSlots.slot(slotName);
			String name = arg(args, i++);
			List<Entity> ok = new ArrayList<Entity>();
			ItemStack last = ItemStack.field_190927_a;

			for (Entity e : targets) {
				ItemStack got = AeroSlots.get(e, slot);

				if (got != null) {
					last = modifier(sender, name, got);

					if (AeroSlots.set(e, slot, last)) {
						ok.add(e);
					}
				}
			}

			if (ok.isEmpty()) {
				throw new CommandException("commands.item.target.no_changes", new Object[] { slotName });
			}

			sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, ok.size());
			notifyCommandListener(sender, this, "commands.item.entity.set.success." + single(ok), new Object[] { target(ok), last.getTextComponent() });
		} else {
			throw this.usage();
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
		} else if (args.length == (args[1].equals("block") ? 7 : 5) && args[0].equals("replace")) {
			return getListOfStringsMatchingLastWord(args, new String[] { "with", "from" });
		} else if (args.length == (args[1].equals("block") ? 7 : 5) && args[0].equals("modify")) {
			net.minecraft.world.storage.AeroDataPacks packs = net.minecraft.world.storage.AeroDataPacks.current();
			return packs == null ? Collections.<String>emptyList()
					: getListOfStringsMatchingLastWord(args, packs.all("item_modifiers", ".json").keySet());
		}

		return Collections.<String>emptyList();
	}
}
