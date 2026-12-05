package net.aeroclient.module.hud;

import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.TextHudModule;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.theme.Theme;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumSkyBlock;

/**
 * Shows the light level where you're standing: the brighter of torch light
 * and daylight right now, which is what Minecraft 1.12 checks before a
 * monster spawns. At 7 or less monsters can spawn there, so the number turns
 * red (yellow is close). Handy for lighting up a base or a farm. "Show
 * Details" adds the torch ("block") and sky light separately.
 */
public class LightLevelModule extends TextHudModule {

	private static final int YELLOW = 0xFFFACC15;

	private final BooleanSetting sky = add(new BooleanSetting("Show Details",
			"Also show torch light and sky light on their own.", false));

	public LightLevelModule() {
		super("Light Level", "Shows the light level at your feet. Red where monsters can spawn.", 0, Anchor.TOP_LEFT,
				0.008F, 0.31F);
	}

	@Override
	protected long refreshInterval() {
		return 200L;
	}

	@Override
	protected void refresh() {
		int light, block, skyLight;
		if (isPreview() || this.mc.world == null || this.mc.player == null) {
			light = 5;
			block = 5;
			skyLight = 15;
		} else {
			BlockPos pos = new BlockPos(this.mc.player.posX, this.mc.player.getEntityBoundingBox().minY,
					this.mc.player.posZ);
			if (!this.mc.world.isBlockLoaded(pos)) {
				setLine(0, "Light: ", "-", Theme.text);
				setLineCount(1);
				return;
			}
			block = this.mc.world.getLightFor(EnumSkyBlock.BLOCK, pos);
			skyLight = this.mc.world.getLightFor(EnumSkyBlock.SKY, pos);
			light = this.mc.world.getLightFromNeighbors(pos); // what a monster spawn checks (sky dims at night)
		}
		// in 1.12 monsters can spawn at light 7 or less
		int color = light <= 7 ? Theme.danger : (light <= 9 ? YELLOW : Theme.success);
		setLine(0, "Light: ", String.valueOf(light), color);
		if (this.sky.isOn()) {
			setLine(1, "Block: ", String.valueOf(block), Theme.text);
			setLine(2, "Sky: ", String.valueOf(skyLight), Theme.text);
			setLineCount(3);
		} else {
			setLineCount(1);
		}
	}
}
