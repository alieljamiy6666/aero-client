package net.aeroclient.module.performance;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.minecraft.client.Minecraft;

/**
 * Grass, leaves, vines and water change color from biome to biome. To make the
 * change gradual, Minecraft looks up the biome of the 9 blocks around every
 * grass, leaf and water block and mixes their colors, while building every
 * chunk. Fast Biome Colors uses only the block's own biome: chunks build
 * faster, especially in forests and jungles. The only difference you can see
 * is at the edge between two biomes, where the colors change in a step
 * instead of a fade. (OptiFine calls this "Smooth Biomes: OFF".)
 */
public class FastBiomeColorsModule extends Module {

	private static FastBiomeColorsModule instance;

	public FastBiomeColorsModule() {
		super("Fast Biome Colors", "Faster chunk building; biome colors change in a step, not a fade.",
				Category.PERFORMANCE, 0);
		instance = this;
	}

	public static boolean active() {
		return instance != null && instance.isEnabled();
	}

	@Override
	protected void onEnable() {
		rebuildWorld();
	}

	@Override
	protected void onDisable() {
		rebuildWorld();
	}

	/** The colors are part of the chunk models, so those are rebuilt. */
	private static void rebuildWorld() {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.world != null && mc.renderGlobal != null) {
			mc.renderGlobal.loadRenderers();
		}
	}
}
