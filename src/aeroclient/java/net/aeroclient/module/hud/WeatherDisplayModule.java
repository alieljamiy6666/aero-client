package net.aeroclient.module.hud;

import net.aeroclient.gui.clickgui.PixelIcons;
import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.HudModule;
import net.aeroclient.module.render.TimeChangerModule;
import net.aeroclient.theme.Theme;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.biome.Biome;

/**
 * Shows the weather with a small picture: clear (a sun, or a moon at night),
 * rain, snow or a thunderstorm. Where you are matters: in a desert the rain
 * doesn't reach you, and up a cold mountain it snows instead. It shows the
 * real weather even when AeroWeather shows something else.
 */
public class WeatherDisplayModule extends HudModule {

	private static final PixelIcons.Icon SUN = PixelIcons.Icon.of(
			"....#....",
			".#.....#.",
			"...###...",
			"..#####..",
			"#.#####.#",
			"..#####..",
			"...###...",
			".#.....#.",
			"....#....");
	private static final PixelIcons.Icon MOON = PixelIcons.Icon.of(
			"...###...",
			"..##.....",
			".##......",
			".##......",
			".##......",
			".##......",
			".##......",
			"..##.....",
			"...###...");
	private static final PixelIcons.Icon CLOUD = PixelIcons.Icon.of(
			".........",
			"...###...",
			"..#####..",
			".#######.",
			"#########",
			"#########",
			".........",
			".........",
			".........");
	private static final PixelIcons.Icon DROPS = PixelIcons.Icon.of(
			".........",
			".........",
			".........",
			".........",
			".........",
			".........",
			".#..#..#.",
			".........",
			"#..#..#..");
	private static final PixelIcons.Icon FLAKES = PixelIcons.Icon.of(
			".........",
			".........",
			".........",
			".........",
			".........",
			".........",
			"#...#...#",
			".........",
			"..#...#..");
	private static final PixelIcons.Icon BOLT = PixelIcons.Icon.of(
			".........",
			".........",
			".........",
			".........",
			"....##...",
			"...##....",
			"..####...",
			"...##....",
			"..#......");

	private static final int CLEAR = 0, RAIN = 1, SNOW = 2, THUNDER = 3, DRY_RAIN = 4;
	private static final String[] NAMES = { "Clear", "Rain", "Snow", "Thunderstorm", "Rain (dry here)" };
	private static final int YELLOW = 0xFFFACC15, BLUE = 0xFF60A5FA, CLOUD_GREY = 0xFFCBD5E1;

	private final BlockPos pos = new BlockPos(0, 0, 0);
	private int state = CLEAR;
	private boolean night = false;
	private long lastCheck = 0L;

	public WeatherDisplayModule() {
		super("Weather Display", "Shows the weather where you are: clear, rain, snow or a thunderstorm.", 0,
				Anchor.TOP_LEFT, 0.008F, 0.57F);
	}

	private void update() {
		long now = net.minecraft.client.Minecraft.getSystemTime();
		if (now - this.lastCheck < 250L) {
			return;
		}
		this.lastCheck = now;
		if (isPreview() || this.mc.world == null || this.mc.player == null) {
			this.state = RAIN;
			this.night = false;
			return;
		}
		long dayTime = Math.abs(TimeChangerModule.realWorldTime(this.mc.world)) % 24000L;
		this.night = dayTime >= 13000L && dayTime < 23000L;
		float rain = net.aeroclient.module.render.WeatherToggleModule.realRain(this.mc.world);
		if (rain < 0.2F) {
			this.state = CLEAR;
			return;
		}
		boolean thunder = net.aeroclient.module.render.WeatherToggleModule.realThunder(this.mc.world) > 0.9F;
		this.pos.setPos(MathHelper.floor(this.mc.player.posX), MathHelper.floor(this.mc.player.posY),
				MathHelper.floor(this.mc.player.posZ));
		Biome biome = this.mc.world.getBiome(this.pos);
		if (biome != null && !biome.canRain() && !biome.getEnableSnow()) {
			this.state = DRY_RAIN; // a desert or savanna: no rain falls here
		} else if (biome != null && biome.getFloatTemperature(this.pos) < 0.15F) {
			this.state = SNOW;
		} else {
			this.state = thunder ? THUNDER : RAIN;
		}
	}

	@Override
	protected float getContentWidth() {
		update();
		return 12.0F + this.mc.fontRendererObj.getStringWidth(NAMES[this.state]);
	}

	@Override
	protected float getContentHeight() {
		return 9.0F;
	}

	@Override
	protected void renderContent(boolean editing) {
		update();
		switch (this.state) {
		case CLEAR:
			if (this.night) {
				MOON.draw(1.0F, 0.0F, 1.0F, 0xFFE2E8F0);
			} else {
				SUN.draw(0.0F, 0.0F, 1.0F, YELLOW);
			}
			break;
		case SNOW:
			CLOUD.draw(0.0F, 0.0F, 1.0F, CLOUD_GREY);
			FLAKES.draw(0.0F, 0.0F, 1.0F, 0xFFFFFFFF);
			break;
		case THUNDER:
			CLOUD.draw(0.0F, 0.0F, 1.0F, 0xFF94A3B8);
			BOLT.draw(0.0F, 0.0F, 1.0F, YELLOW);
			break;
		default: // rain, or rain that doesn't reach you
			CLOUD.draw(0.0F, 0.0F, 1.0F, CLOUD_GREY);
			DROPS.draw(0.0F, 0.0F, 1.0F, this.state == DRY_RAIN ? Theme.textFaded : BLUE);
			break;
		}
		FontRenderer font = this.mc.fontRendererObj;
		font.drawString(NAMES[this.state], 12.0F, 1.0F, Theme.text, true);
	}
}
