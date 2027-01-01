package net.minecraft.item;

import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.item.EntityChestBoat;
import net.minecraft.world.World;

/** Aero Client (Minecraft 1.20): the chest boat items, one for each wood. */
public class ItemChestBoat extends ItemBoat {
	private final EntityBoat.Type wood;

	public ItemChestBoat(EntityBoat.Type wood) {
		super(wood);
		this.wood = wood;
		this.setUnlocalizedName("chestBoat." + wood.getName());
	}

	public EntityBoat createBoat(World world, double x, double y, double z) {
		EntityChestBoat boat = new EntityChestBoat(world, x, y, z);
		boat.setBoatType(this.wood);
		return boat;
	}
}
