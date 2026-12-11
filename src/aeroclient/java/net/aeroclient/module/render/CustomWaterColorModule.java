package net.aeroclient.module.render;

import net.aeroclient.event.TickEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.ColorSetting;

/**
 * Tints all water with a color you pick. The tint mixes with the water
 * texture (like a resource pack's color map), so white keeps water normal and
 * darker colors give deeper water.
 */
public class CustomWaterColorModule extends Module {

	private static CustomWaterColorModule instance;

	private final ColorSetting color = add(new ColorSetting("Color", "The water tint. White keeps water normal.",
			0xFF55FFCC, false));

	private int rebuildIn = -1;

	public CustomWaterColorModule() {
		super("Custom Water Color", "Tints water with a color you choose.", Category.RENDER, 0);
		instance = this;
		this.color.onChange(c -> this.rebuildIn = 10); // wait until you stop dragging the color picker
		listen(TickEvent.class, e -> {
			if (this.rebuildIn >= 0 && --this.rebuildIn < 0) {
				rebuildWorld();
			}
		});
	}

	@Override
	protected void onEnable() {
		this.rebuildIn = -1;
		rebuildWorld();
	}

	@Override
	protected void onDisable() {
		rebuildWorld();
	}

	private void rebuildWorld() {
		if (this.mc.world != null && this.mc.renderGlobal != null) {
			this.mc.renderGlobal.loadRenderers();
		}
	}

	/** The water color to use, given the biome's own water color. */
	public static int apply(int biome) {
		if (instance == null || !instance.isEnabled()) {
			return biome;
		}
		int c = instance.color.getColor();
		int r = ((biome >> 16) & 255) * ((c >> 16) & 255) / 255;
		int g = ((biome >> 8) & 255) * ((c >> 8) & 255) / 255;
		int b = (biome & 255) * (c & 255) / 255;
		return r << 16 | g << 8 | b;
	}
}
