package net.minecraft.item;

import net.minecraft.entity.item.EntityBambooRaft;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.world.World;

/** Aero Client (Minecraft 1.20): the bamboo raft and bamboo chest raft items. */
public class ItemBambooRaft extends ItemBoat {
	private final boolean chest;

	public ItemBambooRaft(boolean chest) {
		super(EntityBoat.Type.OAK);
		this.chest = chest;
		this.setUnlocalizedName(chest ? "bambooChestRaft" : "bambooRaft");
	}

	protected EntityBoat createBoat(World world, double x, double y, double z) {
		return new EntityBambooRaft(world, x, y, z, this.chest);
	}
}
