package net.minecraft.command;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntityHopper;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.loot.LootContext;
import net.minecraft.world.storage.loot.LootTable;

/**
 * Aero Client (Minecraft 1.20 batch 17): 1.14's /loot (give, insert, spawn, replace) from (loot, fish, kill,
 * mine). Blocks drop what they drop when broken (or a data pack's loot table for them, batch 18).
 */
public class CommandAeroLoot extends CommandAeroBase {
	public String getCommandName() {
		return "loot";
	}

	public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
		if (args.length < 3) {
			throw this.usage();
		}

		World world = sender.getEntityWorld();
		String target = args[0];
		int i;
		List<EntityPlayerMP> players = null;
		BlockPos pos = null;
		Vec3d at = null;
		List<Entity> entities = null;
		int slot = 0, slots = -1;

		switch (target) {
		case "give":
			players = players(server, sender, args[1]);
			i = 2;
			break;
		case "insert":
			pos = parseBlockPos(sender, args, 1, false);
			i = 4;
			break;
		case "spawn": {
			Vec3d p = sender.getPositionVector();
			at = new Vec3d(parseDouble(p.xCoord, args[1], true), parseDouble(p.yCoord, args[2], false), parseDouble(p.zCoord, args[3], true));
			i = 4;
			break;
		}
		case "replace":
			if (args[1].equals("block")) {
				pos = parseBlockPos(sender, args, 2, false);
				slot = AeroSlots.slot(arg(args, 5));
				i = 6;
			} else if (args[1].equals("entity")) {
				entities = entities(server, sender, args[2]);
				slot = AeroSlots.slot(arg(args, 3));
				i = 4;
			} else {
				throw this.usage();
			}

			if (i < args.length && args[i].matches("\\d+")) {
				slots = parseInt(args[i++], 0);
			}

			break;
		default:
			throw this.usage();
		}

		// the source
		String source = arg(args, i++);
		List<ItemStack> items;
		String table = null;

		switch (source) {
		case "loot":
		case "fish": {
			table = new ResourceLocation(arg(args, i++)).toString();
			LootTable t = ((WorldServer) world).getLootTableManager().getLootTableFromLocation(new ResourceLocation(table));

			if (t == null || t == LootTable.EMPTY_LOOT_TABLE) {
				throw new CommandException("aero.commands.loot.unknown", new Object[] { table });
			}

			LootContext.Builder b = new LootContext.Builder((WorldServer) world);
			Entity e = sender.getCommandSenderEntity();

			if (source.equals("fish")) {
				i += 3;
				ItemStack tool = i < args.length ? this.tool(sender, args[i++]) : ItemStack.field_190927_a;
				b.withLuck((float) EnchantmentHelper.getEnchantmentLevel(Enchantments.LUCK_OF_THE_SEA, tool)
						+ (e instanceof EntityPlayer ? ((EntityPlayer) e).getLuck() : 0.0F));
			} else if (e instanceof EntityPlayer) {
				b.withLuck(((EntityPlayer) e).getLuck()).withPlayer((EntityPlayer) e);
			}

			if (e != null) {
				b.withLootedEntity(e);
			}

			items = t.generateLootForPools(world.rand, b.build());
			break;
		}
		case "kill": {
			Entity victim = getEntity(server, sender, arg(args, i++));
			ResourceLocation r = victim instanceof EntityLiving ? ((EntityLiving) victim).aeroLootTable() : null;

			if (r == null) {
				throw new CommandException("commands.drop.no_loot_table", new Object[] { victim.getDisplayName() });
			}

			table = r.toString();
			LootTable t = ((WorldServer) world).getLootTableManager().getLootTableFromLocation(r);
			LootContext.Builder b = new LootContext.Builder((WorldServer) world).withLootedEntity(victim);
			Entity killer = sender.getCommandSenderEntity();

			if (killer instanceof EntityPlayer) {
				b.withPlayer((EntityPlayer) killer).withLuck(((EntityPlayer) killer).getLuck())
						.withDamageSource(DamageSource.causePlayerDamage((EntityPlayer) killer));
			} else if (killer instanceof EntityLivingBase) {
				b.withDamageSource(DamageSource.causeMobDamage((EntityLivingBase) killer));
			} else {
				b.withDamageSource(DamageSource.generic);
			}

			items = t.generateLootForPools(world.rand, b.build());
			break;
		}
		case "mine": {
			BlockPos p = parseBlockPos(sender, args, i, false);
			i += 3;
			ItemStack tool = i < args.length ? this.tool(sender, args[i++]) : ItemStack.field_190927_a;
			// Aero Client (batch 18): a data pack's loot table for the block, if there is one
			List<ItemStack> pack = net.minecraft.world.storage.loot.AeroLoot.blockDrops((WorldServer) world, sender.getCommandSenderEntity(), p,
					world.getBlockState(p), world.getTileEntity(p), tool);
			items = pack != null ? pack : drops(world, p, world.getBlockState(p), tool);
			break;
		}
		default:
			throw this.usage();
		}

		List<ItemStack> out = new ArrayList<ItemStack>();

		for (ItemStack s : items) {
			if (!s.func_190926_b()) {
				out.add(s);
			}
		}

		// where it goes
		switch (target) {
		case "give":
			for (EntityPlayerMP p : players) {
				for (ItemStack s : out) {
					ItemStack c = s.copy();

					if (!p.inventory.addItemStackToInventory(c) || !c.func_190926_b()) {
						EntityItem ei = p.dropItem(c, false);

						if (ei != null) {
							ei.setNoPickupDelay();
							ei.setOwner(p.getName());
						}
					}
				}

				p.inventoryContainer.detectAndSendChanges();
			}

			break;
		case "insert": {
			IInventory inv = AeroSlots.container(world, pos, true);

			for (ItemStack s : out) {
				TileEntityHopper.putStackInInventoryAllSlots(null, inv, s.copy(), null);
			}

			break;
		}
		case "spawn":
			for (ItemStack s : out) {
				EntityItem ei = new EntityItem(world, at.xCoord, at.yCoord, at.zCoord, s.copy());
				ei.setDefaultPickupDelay();
				world.spawnEntityInWorld(ei);
			}

			break;
		case "replace": {
			int n = slots >= 0 ? slots : out.size();

			if (pos != null) {
				IInventory inv = AeroSlots.container(world, pos, true);

				for (int k = 0; k < n; ++k) {
					if (slot + k < inv.getSizeInventory()) {
						inv.setInventorySlotContents(slot + k, k < out.size() ? out.get(k).copy() : ItemStack.field_190927_a);
					}
				}
			} else {
				for (Entity e : entities) {
					for (int k = 0; k < n; ++k) {
						AeroSlots.set(e, slot + k, k < out.size() ? out.get(k).copy() : ItemStack.field_190927_a);
					}
				}
			}

			break;
		}
		default:
			break;
		}

		int total = 0;
		boolean oneKind = !out.isEmpty();

		for (ItemStack s : out) {
			total += s.func_190916_E();

			if (!ItemStack.areItemsEqual(s, out.get(0)) || !ItemStack.areItemStackTagsEqual(s, out.get(0))) {
				oneKind = false;
			}
		}

		sender.setCommandStat(CommandResultStats.Type.QUERY_RESULT, total);

		if (oneKind) {
			notifyCommandListener(sender, this, table != null ? "commands.drop.success.single_with_table" : "commands.drop.success.single",
					table != null ? new Object[] { Integer.valueOf(total), out.get(0).getTextComponent(), table }
							: new Object[] { Integer.valueOf(total), out.get(0).getTextComponent() });
		} else {
			notifyCommandListener(sender, this, table != null ? "commands.drop.success.multiple_with_table" : "commands.drop.success.multiple",
					table != null ? new Object[] { Integer.valueOf(total), table } : new Object[] { Integer.valueOf(total) });
		}
	}

	private ItemStack tool(ICommandSender sender, String word) throws CommandException {
		if (word.equals("mainhand") || word.equals("offhand")) {
			Entity e = sender.getCommandSenderEntity();

			if (!(e instanceof EntityLivingBase)) {
				throw new CommandException("commands.drop.no_held_items", new Object[0]);
			}

			return ((EntityLivingBase) e).getHeldItem(word.equals("mainhand") ? EnumHand.MAIN_HAND : EnumHand.OFF_HAND);
		}

		return AeroCommandSyntax.itemStack(word, 1);
	}

	/** What a block drops when broken with a tool (silk touch and fortune count). */
	static List<ItemStack> drops(World world, BlockPos p, IBlockState state, ItemStack tool) {
		List<ItemStack> out = new ArrayList<ItemStack>();
		Block block = state.getBlock();

		if (state.getMaterial() == net.minecraft.block.material.Material.AIR) {
			return out;
		}

		if (EnchantmentHelper.getEnchantmentLevel(Enchantments.SILK_TOUCH, tool) > 0) {
			ItemStack s = block.getItem(world, p, state);

			if (!s.func_190926_b()) {
				out.add(s);
				return out;
			}
		}

		int fortune = EnchantmentHelper.getEnchantmentLevel(Enchantments.FORTUNE, tool);
		int n = block.quantityDroppedWithBonus(fortune, world.rand);

		for (int k = 0; k < n; ++k) {
			Item item = block.getItemDropped(state, world.rand, fortune);

			if (item != Items.AIR) {
				out.add(new ItemStack(item, 1, block.damageDropped(state)));
			}
		}

		return out;
	}

	public boolean isUsernameIndex(String[] args, int index) {
		return false;
	}

	public List<String> getTabCompletionOptions(MinecraftServer server, ICommandSender sender, String[] args, @Nullable BlockPos pos) {
		if (args.length == 1) {
			return getListOfStringsMatchingLastWord(args, new String[] { "give", "insert", "spawn", "replace" });
		} else if (args.length == 2 && args[0].equals("give")) {
			return getListOfStringsMatchingLastWord(args, server.getAllUsernames());
		} else if (args.length == 2 && args[0].equals("replace")) {
			return getListOfStringsMatchingLastWord(args, new String[] { "block", "entity" });
		}

		String last = args.length > 1 ? args[args.length - 2] : "";

		if (last.equals("loot") || last.equals("fish")) {
			return getListOfStringsMatchingLastWord(args, net.minecraft.world.storage.loot.LootTableList.getAll());
		}

		return args.length >= 3 ? getListOfStringsMatchingLastWord(args, new String[] { "loot", "fish", "kill", "mine" }) : Collections.<String>emptyList();
	}
}
