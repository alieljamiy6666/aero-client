package net.aeroclient.module.performance;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Stops drawing mobs, animals, items and other entities that are far away.
 * Every entity drawn costs time, so a farm or a busy server spawn with lots of
 * mobs gets faster. Other players are always drawn unless you choose to hide
 * far ones too (that only makes things harder for you, so it's fair).
 */
public class EntityDistanceModule extends Module {

	private static EntityDistanceModule instance;

	private final NumberSetting distance = add(new NumberSetting("Distance",
			"Entities farther than this many blocks aren't drawn.", 48, 16, 128, 4));
	private final BooleanSetting players = add(new BooleanSetting("Far Players Too",
			"Also hide players past the distance. Off: players are always drawn.", false));

	public EntityDistanceModule() {
		super("Entity Distance", "Doesn't draw mobs and items that are far away.", Category.PERFORMANCE, 0);
		instance = this;
	}

	/**
	 * True if this entity is too far from the camera (camX, camY, camZ) to be
	 * drawn. Always false while the module is off.
	 */
	public static boolean isTooFar(Entity entity, double camX, double camY, double camZ) {
		if (instance == null || !instance.isEnabled()) {
			return false;
		}
		if (entity instanceof EntityPlayer && !instance.players.isOn()) {
			return false;
		}
		double dx = entity.posX - camX, dy = entity.posY - camY, dz = entity.posZ - camZ;
		double max = instance.distance.get();
		return dx * dx + dy * dy + dz * dz > max * max;
	}

	/** Used by the Low-end preset. */
	void applyLowEnd() {
		this.distance.set(40.0D);
	}
}
