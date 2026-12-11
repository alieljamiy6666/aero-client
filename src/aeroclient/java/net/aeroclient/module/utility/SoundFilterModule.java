package net.aeroclient.module.utility;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.NumberSetting;
import net.minecraft.client.audio.ISound;
import net.minecraft.util.ResourceLocation;

/**
 * Make loud or annoying sounds quieter (or silent) without touching the rest:
 * explosions, thunder, rain, cave noises, portals, villagers, endermen,
 * ghasts, minecarts, pistons, fireworks, and boss sounds.
 */
public class SoundFilterModule extends Module {

	private static SoundFilterModule instance;

	private final NumberSetting explosions = add(new NumberSetting("Explosions", "TNT and creeper explosions (%).", 60, 0, 100, 5));
	private final NumberSetting thunder = add(new NumberSetting("Thunder", "Lightning and thunder (%).", 40, 0, 100, 5));
	private final NumberSetting rain = add(new NumberSetting("Rain", "Rain on the ground and roofs (%).", 100, 0, 100, 5));
	private final NumberSetting cave = add(new NumberSetting("Cave Sounds", "The spooky cave noises (%).", 100, 0, 100, 5));
	private final NumberSetting portals = add(new NumberSetting("Portals", "The Nether portal hum (%).", 30, 0, 100, 5));
	private final NumberSetting villagers = add(new NumberSetting("Villagers", "Villager \"hmm\"s (%).", 100, 0, 100, 5));
	private final NumberSetting endermen = add(new NumberSetting("Endermen", "Endermen noises (%).", 100, 0, 100, 5));
	private final NumberSetting ghasts = add(new NumberSetting("Ghasts", "Ghast cries (%).", 100, 0, 100, 5));
	private final NumberSetting minecarts = add(new NumberSetting("Minecarts", "Minecarts rolling (%).", 100, 0, 100, 5));
	private final NumberSetting pistons = add(new NumberSetting("Pistons", "Pistons pushing (%).", 100, 0, 100, 5));
	private final NumberSetting fireworks = add(new NumberSetting("Fireworks", "Fireworks bangs (%).", 100, 0, 100, 5));
	private final NumberSetting bosses = add(new NumberSetting("Bosses", "The Wither and the Ender Dragon (%).", 100, 0, 100, 5));

	public SoundFilterModule() {
		super("Sound Filter", "Turn down loud sounds like explosions and thunder.", Category.UTILITY, 0);
		instance = this;
	}

	/** How loud this sound should be, from 0 (silent) to 1 (normal). */
	public static float volume(ISound sound) {
		if (instance == null || !instance.isEnabled() || sound == null) {
			return 1.0F;
		}
		ResourceLocation loc = sound.getSoundLocation();
		if (loc == null) {
			return 1.0F;
		}
		NumberSetting s = instance.group(loc.getResourcePath());
		return s == null ? 1.0F : s.getFloat() / 100.0F;
	}

	private NumberSetting group(String p) {
		if (p.equals("entity.generic.explode")) {
			return this.explosions;
		} else if (p.startsWith("entity.lightning")) {
			return this.thunder;
		} else if (p.startsWith("weather.rain")) {
			return this.rain;
		} else if (p.equals("ambient.cave")) {
			return this.cave;
		} else if (p.startsWith("block.portal")) {
			return this.portals;
		} else if (p.startsWith("entity.villager")) {
			return this.villagers;
		} else if (p.startsWith("entity.endermen")) {
			return this.endermen;
		} else if (p.startsWith("entity.ghast")) {
			return this.ghasts;
		} else if (p.startsWith("entity.minecart")) {
			return this.minecarts;
		} else if (p.startsWith("block.piston")) {
			return this.pistons;
		} else if (p.startsWith("entity.firework")) {
			return this.fireworks;
		} else if (p.startsWith("entity.wither") || p.startsWith("entity.enderdragon")) {
			return this.bosses;
		}
		return null;
	}
}
