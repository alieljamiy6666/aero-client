package net.minecraft.command;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Aero Client (Minecraft 1.20 batch 17): reading and writing a block's or an entity's slots, for /item and /loot. */
public class AeroSlots {
	public static int slot(String name) throws CommandException {
		Integer i = CommandReplaceItem.aeroSlot(name);

		if (i == null) {
			throw new CommandException("slot.unknown", new Object[] { name });
		}

		return i.intValue();
	}

	public static IInventory container(World w, BlockPos p, boolean target) throws CommandException {
		TileEntity te = w.getTileEntity(p);

		if (!(te instanceof IInventory)) {
			throw new CommandException(target ? "commands.item.target.not_a_container" : "commands.item.source.not_a_container",
					new Object[] { p.getX(), p.getY(), p.getZ() });
		}

		return (IInventory) te;
	}

	/** The stack in an entity's slot (null: no such slot). */
	public static ItemStack get(Entity e, int slot) {
		if (e instanceof EntityPlayer) {
			EntityPlayer p = (EntityPlayer) e;

			if (slot >= 0 && slot < p.inventory.mainInventory.size()) {
				return p.inventory.mainInventory.get(slot);
			} else if (slot >= 200 && slot < 200 + p.getInventoryEnderChest().getSizeInventory()) {
				return p.getInventoryEnderChest().getStackInSlot(slot - 200);
			}
		}

		if (e instanceof EntityLivingBase) {
			EntityLivingBase l = (EntityLivingBase) e;

			if (slot == 98) {
				return l.getHeldItem(EnumHand.MAIN_HAND);
			} else if (slot == 99) {
				return l.getHeldItem(EnumHand.OFF_HAND);
			}

			for (EntityEquipmentSlot s : EntityEquipmentSlot.values()) {
				if (s.getSlotType() == EntityEquipmentSlot.Type.ARMOR && slot == 100 + s.getIndex()) {
					return l.getItemStackFromSlot(s);
				}
			}
		}

		if (e instanceof EntityVillager) {
			IInventory inv = ((EntityVillager) e).getVillagerInventory();

			if (slot >= 300 && slot < 300 + inv.getSizeInventory()) {
				return inv.getStackInSlot(slot - 300);
			}
		}

		if (e instanceof AbstractHorse && ((AbstractHorse) e).aeroHorseChest() != null) {
			IInventory inv = ((AbstractHorse) e).aeroHorseChest();
			int i = slot == 400 ? 0 : slot == 401 ? 1 : slot >= 500 ? slot - 500 + 2 : -1;

			if (i >= 0 && i < inv.getSizeInventory()) {
				return inv.getStackInSlot(i);
			}
		}

		if (e instanceof net.minecraft.entity.item.EntityItem && slot == 0) {
			return ((net.minecraft.entity.item.EntityItem) e).getEntityItem();
		}

		return null;
	}

	/** Puts a stack into an entity's slot; whether it took it. */
	public static boolean set(Entity e, int slot, ItemStack stack) {
		boolean ok = e.replaceItemInInventory(slot, stack);

		if (ok && e instanceof EntityPlayer) {
			((EntityPlayer) e).inventoryContainer.detectAndSendChanges();
		}

		return ok;
	}

}
