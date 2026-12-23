package net.minecraft.pathfinding;

import net.minecraft.entity.EntityLiving;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): 1.20's WaterBoundPathNavigation for dolphins
 * (allowBreaching): paths may end in the air right above the water, and it can
 * plan a path even while the dolphin is out of the water.
 */
public class AeroPathNavigateBreaching extends PathNavigateSwimmer {
	public AeroPathNavigateBreaching(EntityLiving entity, World world) {
		super(entity, world);
	}

	protected PathFinder getPathFinder() {
		PathFinder finder = new PathFinder(new AeroSwimNodeProcessor(true));
		finder.aeroModernSearch = true;
		return finder;
	}

	protected boolean canNavigate() {
		return true;
	}
}
