package net.minecraft.world.gen.structure;

import javax.annotation.Nullable;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityHoglin;
import net.minecraft.entity.monster.EntityPiglin;
import net.minecraft.entity.monster.EntityPiglinBrute;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the mobs a bastion's mob pieces put in it
 * (1.20's bastion/mobs templates): piglins with a golden sword or a crossbow,
 * piglin brutes with golden axes, and hoglins.
 */
public final class BastionMobs {
	private BastionMobs() {
	}

	@Nullable
	public static EntityLiving create(World world, String id, String hand) {
		if ("minecraft:piglin".equals(id)) {
			EntityPiglin p = new EntityPiglin(world);
			p.onInitialSpawn(world.getDifficultyForLocation(new net.minecraft.util.math.BlockPos(p)), null);

			if (hand.contains("crossbow")) {
				p.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(net.minecraft.item.AeroItems.CROSSBOW));
			} else if (hand.contains("golden_sword")) {
				p.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));
			}

			return p;
		}

		if ("minecraft:piglin_brute".equals(id)) {
			EntityPiglinBrute b = new EntityPiglinBrute(world);
			b.equip();
			return b;
		}

		if ("minecraft:hoglin".equals(id)) {
			return new EntityHoglin(world);
		}

		return null;
	}
}
