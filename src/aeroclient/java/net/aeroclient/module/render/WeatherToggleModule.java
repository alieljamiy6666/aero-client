package net.aeroclient.module.render;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.ModeSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.minecraft.world.biome.Biome;

/**
 * AeroWeather (was "Weather Toggle"): pick the weather just for your screen.
 * Clear hides rain and snow (no falling rain, no gray sky, no rain sounds);
 * Rain, Snow and Thunder show that weather everywhere, even in deserts, with
 * your own strength. The real weather doesn't change (crops, mobs and everyone
 * else still get the server's weather), and turning it off brings it right back.
 *
 * The game asks {@link #rain} and {@link #thunder} for your world's weather,
 * and {@link #canRain} and {@link #temperature} where rain or snow falls.
 */
public class WeatherToggleModule extends Module {

	private static WeatherToggleModule instance;

	private final ModeSetting weather = add(new ModeSetting("Weather", "The weather you see.", "Clear", "Clear", "Rain",
			"Snow", "Thunder"));
	private final NumberSetting strength = add(new NumberSetting("Strength", "How heavy the rain or snow is.", 1.0, 0.1,
			1.0, 0.05));

	public WeatherToggleModule() {
		super("AeroWeather", "Clear skies, rain, snow or a storm, just for you.", Category.RENDER, 0);
		renamedFrom("Weather Toggle");
		instance = this;
		this.strength.visibleWhen(() -> !this.weather.is("Clear"));
	}

	private static boolean readingReal = false;

	public static boolean isActive() {
		return instance != null && instance.isEnabled() && !readingReal;
	}

	/** The real rain strength (0 to 1), not the weather you picked. For the Weather Display. */
	public static float realRain(net.minecraft.world.World world) {
		readingReal = true;
		try {
			return world.getRainStrength(1.0F);
		} finally {
			readingReal = false;
		}
	}

	/** The real thunder strength (0 to 1), not the weather you picked. For the Weather Display. */
	public static float realThunder(net.minecraft.world.World world) {
		readingReal = true;
		try {
			return world.getThunderStrength(1.0F);
		} finally {
			readingReal = false;
		}
	}

	/** True while rain and snow are hidden on your screen. */
	public static boolean hidesWeather() {
		return isActive() && instance.weather.is("Clear");
	}

	/** How hard it's raining on your screen (0 to 1). */
	public static float rain() {
		return instance.weather.is("Clear") ? 0.0F : instance.strength.getFloat();
	}

	/** How stormy it is on your screen (0 to 1). */
	public static float thunder() {
		return instance.weather.is("Thunder") ? instance.strength.getFloat() : 0.0F;
	}

	/** True if rain or snow should fall in this biome (any biome, while you picked rain, snow or thunder). */
	public static boolean canRain(Biome biome) {
		return biome.canRain() || (isActive() && !instance.weather.is("Clear"));
	}

	/** The temperature that decides rain or snow: cold while you picked Snow, warm for Rain and Thunder. */
	public static float temperature(float vanilla) {
		if (!isActive()) {
			return vanilla;
		}
		if (instance.weather.is("Snow")) {
			return 0.0F;
		}
		return instance.weather.is("Clear") ? vanilla : Math.max(vanilla, 0.5F);
	}
}
