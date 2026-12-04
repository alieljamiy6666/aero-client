package net.aeroclient.module.performance;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/**
 * Water, lava, fire, portals, sea lanterns, magma and a few other blocks are
 * animated: 20 times a second their picture is redrawn into the block texture.
 * Freezing the ones you don't care about saves that work. A frozen block keeps
 * the picture it had, it just stops moving.
 */
public class AnimatedTexturesModule extends Module {

	private static final int WATER = 0, LAVA = 1, FIRE = 2, PORTAL = 3, OTHER = 4, NEVER = 5;

	private static AnimatedTexturesModule instance;

	private final BooleanSetting water = add(new BooleanSetting("Freeze Water", "Water stops moving.", false));
	private final BooleanSetting lava = add(new BooleanSetting("Freeze Lava", "Lava stops moving.", true));
	private final BooleanSetting fire = add(new BooleanSetting("Freeze Fire", "Fire stops flickering.", false));
	private final BooleanSetting portal = add(new BooleanSetting("Freeze Portals", "Nether portals stop swirling.", true));
	private final BooleanSetting other = add(new BooleanSetting("Freeze Others",
			"Sea lanterns, magma, prismarine, command blocks and the rest.", true));

	public AnimatedTexturesModule() {
		super("Animated Textures", "Freeze animated blocks like lava and portals for a bit more speed.",
				Category.PERFORMANCE, 0);
		instance = this;
	}

	/** True if this sprite's animation should be skipped. */
	public static boolean isFrozen(TextureAtlasSprite sprite) {
		if (instance == null || !instance.isEnabled()) {
			return false;
		}
		if (sprite.aeroAnimKind < 0) {
			sprite.aeroAnimKind = kindOf(sprite.getIconName());
		}
		switch (sprite.aeroAnimKind) {
		case NEVER:
			return false;
		case WATER:
			return instance.water.isOn();
		case LAVA:
			return instance.lava.isOn();
		case FIRE:
			return instance.fire.isOn();
		case PORTAL:
			return instance.portal.isOn();
		default:
			return instance.other.isOn();
		}
	}

	private static int kindOf(String name) {
		String n = name == null ? "" : name.toLowerCase();
		if (n.contains("compass") || n.contains("clock")) {
			return NEVER; // they show where you are and the time, so they always keep working
		}
		if (n.contains("water")) {
			return WATER;
		}
		if (n.contains("lava")) {
			return LAVA;
		}
		if (n.contains("fire")) {
			return FIRE;
		}
		if (n.contains("portal")) {
			return PORTAL;
		}
		return OTHER;
	}
}
