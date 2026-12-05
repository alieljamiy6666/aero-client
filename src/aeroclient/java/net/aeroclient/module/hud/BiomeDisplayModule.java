package net.aeroclient.module.hud;

import net.aeroclient.event.WorldLoadEvent;
import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.TextHudModule;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.theme.Theme;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.biome.Biome;

/**
 * Shows the biome you're in, written in the color of its grass, and what its
 * weather is like: whether it rains, snows or stays dry, and how warm it is.
 * Handy for finding a biome, or knowing if a farm will get rain.
 */
public class BiomeDisplayModule extends TextHudModule {

	private final BooleanSetting colored = add(new BooleanSetting("Biome Colors",
			"Write the name in the color of the biome's grass.", true));
	private final BooleanSetting climate = add(new BooleanSetting("Show Climate",
			"Also show how warm it is and whether it rains, snows or stays dry.", true));

	private final BlockPos pos = new BlockPos(0, 0, 0); // reused: no garbage
	private int lastX = Integer.MIN_VALUE, lastY, lastZ;
	private String name = "", climateText = "";
	private int color = Theme.text;

	public BiomeDisplayModule() {
		super("Biome Display", "Shows the biome you're in, in its own color, and its weather.", 0, Anchor.TOP_LEFT,
				0.008F, 0.47F);
		listen(WorldLoadEvent.class, e -> this.lastX = Integer.MIN_VALUE);
	}

	@Override
	protected long refreshInterval() {
		return 250L;
	}

	@Override
	protected void refresh() {
		if (isPreview() || this.mc.world == null || this.mc.player == null) {
			this.name = "Roofed Forest";
			this.color = Theme.mix(0xFF507A32, 0xFFFFFFFF, 0.35F);
			this.climateText = "Temperate, rains";
		} else {
			int x = MathHelper.floor(this.mc.player.posX), y = MathHelper.floor(this.mc.player.posY),
					z = MathHelper.floor(this.mc.player.posZ);
			if (x != this.lastX || y != this.lastY || z != this.lastZ) { // look it up only after moving a block
				this.lastX = x;
				this.lastY = y;
				this.lastZ = z;
				this.pos.setPos(x, y, z);
				Biome biome = this.mc.world.getBiome(this.pos);
				if (biome == null) {
					this.name = "-";
					this.color = Theme.text;
					this.climateText = "-";
				} else {
					this.name = biome.getBiomeName();
					this.color = Theme.mix(0xFF000000 | biome.getGrassColorAtPos(this.pos), 0xFFFFFFFF, 0.35F);
					this.climateText = climateOf(biome, this.pos);
				}
			}
		}
		setLine(0, "Biome: ", this.name, this.colored.isOn() ? this.color : Theme.text);
		if (this.climate.isOn()) {
			setLine(1, "Climate: ", this.climateText, Theme.text);
			setLineCount(2);
		} else {
			setLineCount(1);
		}
	}

	/** "Cold, snows" and so on, from the temperature here (it gets colder higher up). */
	private static String climateOf(Biome biome, BlockPos pos) {
		float t = biome.getFloatTemperature(pos);
		String warmth = t < 0.15F ? "Freezing" : (t < 0.5F ? "Cold" : (t < 0.95F ? "Temperate" : (t < 1.5F ? "Warm" : "Hot")));
		String weather = !biome.canRain() && !biome.getEnableSnow() ? "stays dry"
				: (t < 0.15F ? "snows" : "rains");
		return warmth + ", " + weather;
	}
}
