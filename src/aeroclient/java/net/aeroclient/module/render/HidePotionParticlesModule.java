package net.aeroclient.module.render;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.minecraft.entity.EntityLivingBase;

/**
 * Stops the swirls that potion effects make around you, so they don't get in
 * the way of your view. Only you stop seeing them; other players still see
 * yours.
 */
public class HidePotionParticlesModule extends Module {

	private static HidePotionParticlesModule instance;

	private final BooleanSetting others = add(new BooleanSetting("Others Too",
			"Also hide the swirls around other players and mobs.", false));

	public HidePotionParticlesModule() {
		super("Hide My Potion Particles", "No potion swirls around you blocking your view.", Category.RENDER, 0);
		instance = this;
	}

	/** True if this entity's potion swirls shouldn't be spawned. Only called for the client's world. */
	public static boolean hide(EntityLivingBase entity) {
		return instance != null && instance.isEnabled() && (entity == instance.mc.player || instance.others.isOn());
	}
}
