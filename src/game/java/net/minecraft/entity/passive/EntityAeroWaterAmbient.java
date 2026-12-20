package net.minecraft.entity.passive;

import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the fish (1.20's water ambient mobs: cod,
 * salmon, pufferfish, tropical fish). They have a spawn cap of their own (20),
 * apart from squid and other water creatures.
 */
public abstract class EntityAeroWaterAmbient extends EntityWaterMob {
	public EntityAeroWaterAmbient(World worldIn) {
		super(worldIn);
	}
}
