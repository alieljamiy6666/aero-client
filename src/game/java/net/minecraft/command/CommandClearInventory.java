package net.minecraft.command;

import java.util.Collections;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.nbt.NBTException;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;

public class CommandClearInventory extends CommandBase {
	/**
	 * Gets the name of the command
	 */
	public String getCommandName() {
		return "clear";
	}

	/**
	 * Gets the usage string for the command.
	 */
	public String getCommandUsage(ICommandSender sender) {
		return "commands.clear.usage";
	}

	/**
	 * Return the required permission level for this command.
	 */
	public int getRequiredPermissionLevel() {
		return 2;
	}

	/**
	 * Callback for when the command is executed
	 */
	public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
		EntityPlayerMP entityplayermp = args.length == 0 ? getCommandSenderAsPlayer(sender)
				: getPlayer(server, sender, args[0]);

		if (args.length >= 2 && args[1].startsWith("#")) {
			// Aero Client (Minecraft 1.20 batch 18): 1.13's /clear <player> #<item tag> [<maxCount>] (1.20's tags and
			// the data packs')
			this.aeroClearTag(entityplayermp, sender, AeroCommandSyntax.itemPredicate(args[1]), args.length >= 3 ? parseInt(args[2], -1) : -1);
			return;
		}

		Item item = args.length >= 2 ? getItemByText(sender, args[1]) : null;
		int i = args.length >= 3 ? parseInt(args[2], -1) : -1;
		int j = args.length >= 4 ? parseInt(args[3], -1) : -1;
		NBTTagCompound nbttagcompound = null;

		if (args.length >= 5) {
			try {
				nbttagcompound = JsonToNBT.getTagFromJson(buildString(args, 4));
			} catch (NBTException nbtexception) {
				throw new CommandException("commands.clear.tagError", new Object[] { nbtexception.getMessage() });
			}
		}

		if (args.length >= 2 && item == null) {
			throw new CommandException("commands.clear.failure", new Object[] { entityplayermp.getName() });
		} else {
			int k = entityplayermp.inventory.clearMatchingItems(item, i, j, nbttagcompound);
			entityplayermp.inventoryContainer.detectAndSendChanges();

			if (!entityplayermp.capabilities.isCreativeMode) {
				entityplayermp.updateHeldItem();
			}

			sender.setCommandStat(CommandResultStats.Type.AFFECTED_ITEMS, k);

			if (k == 0) {
				throw new CommandException("commands.clear.failure", new Object[] { entityplayermp.getName() });
			} else {
				if (j == 0) {
					sender.addChatMessage(new TextComponentTranslation("commands.clear.testing",
							new Object[] { entityplayermp.getName(), k }));
				} else {
					notifyCommandListener(sender, this, "commands.clear.success",
							new Object[] { entityplayermp.getName(), k });
				}
			}
		}
	}

	private void aeroClearTag(EntityPlayerMP p, ICommandSender sender, AeroCommandSyntax.ItemTest test, int max) throws CommandException {
		int k = 0;
		java.util.List<net.minecraft.util.NonNullList<net.minecraft.item.ItemStack>> lists = java.util.Arrays.asList(p.inventory.mainInventory,
				p.inventory.armorInventory, p.inventory.offHandInventory);

		for (net.minecraft.util.NonNullList<net.minecraft.item.ItemStack> l : lists) {
			for (int i = 0; i < l.size(); ++i) {
				net.minecraft.item.ItemStack st = l.get(i);

				if (st.func_190926_b() || !test.test(st)) {
					continue;
				}

				int take = max < 0 ? st.func_190916_E() : Math.min(st.func_190916_E(), max - k);
				k += max == 0 ? st.func_190916_E() : take;

				if (max != 0) {
					st.func_190918_g(take);
				}

				if (max > 0 && k >= max) {
					break;
				}
			}
		}

		p.inventoryContainer.detectAndSendChanges();

		if (!p.capabilities.isCreativeMode) {
			p.updateHeldItem();
		}

		sender.setCommandStat(CommandResultStats.Type.AFFECTED_ITEMS, k);

		if (k == 0) {
			throw new CommandException("commands.clear.failure", new Object[] { p.getName() });
		} else if (max == 0) {
			sender.addChatMessage(new TextComponentTranslation("commands.clear.testing", new Object[] { p.getName(), k }));
		} else {
			notifyCommandListener(sender, this, "commands.clear.success", new Object[] { p.getName(), k });
		}
	}

	public List<String> getTabCompletionOptions(MinecraftServer server, ICommandSender sender, String[] args,
			@Nullable BlockPos pos) {
		if (args.length == 1) {
			return getListOfStringsMatchingLastWord(args, server.getAllUsernames());
		} else {
			return args.length == 2 ? getListOfStringsMatchingLastWord(args, Item.REGISTRY.getKeys())
					: Collections.emptyList();
		}
	}

	/**
	 * Return whether the specified command parameter index is a username parameter.
	 */
	public boolean isUsernameIndex(String[] args, int index) {
		return index == 0;
	}
}
