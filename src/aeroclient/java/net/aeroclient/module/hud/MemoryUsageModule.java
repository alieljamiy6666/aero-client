package net.aeroclient.module.hud;

import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.TextHudModule;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.theme.Theme;
import net.lax1dude.eaglercraft.EagRuntime;

/**
 * Shows how much memory the game is using. If it keeps climbing toward the
 * limit, the game may start to stutter or the tab may crash, so it's a good
 * hint to lower the render distance. Browsers built on Chrome (Chrome, Edge,
 * Chromebooks) tell the game this number; Firefox and Safari don't, so there
 * it says "not shown in this browser".
 */
public class MemoryUsageModule extends TextHudModule {

	private static final int YELLOW = 0xFFFACC15;

	private final BooleanSetting showLimit = add(new BooleanSetting("Show Limit",
			"Also show the most memory the game may use.", false));

	public MemoryUsageModule() {
		super("Memory Usage", "Shows how much memory the game is using.", 0, Anchor.TOP_LEFT, 0.008F, 0.37F);
	}

	@Override
	protected long refreshInterval() {
		return 1000L;
	}

	@Override
	protected void refresh() {
		long used = isPreview() ? 186L << 20 : EagRuntime.aeroUsedMemory();
		long limit = isPreview() ? 2048L << 20 : EagRuntime.aeroMemoryLimit();
		if (used < 0) {
			setLine(0, "Memory: ", "not shown in this browser", Theme.textFaded);
			setLineCount(1);
			return;
		}
		long usedMb = used >> 20;
		int color = Theme.text;
		if (limit > 0) {
			double share = used / (double) limit;
			color = share > 0.85D ? Theme.danger : (share > 0.65D ? YELLOW : Theme.text);
		}
		String text = usedMb + " MB";
		if (this.showLimit.isOn() && limit > 0) {
			text += " / " + (limit >> 20) + " MB";
		}
		setLine(0, "Memory: ", text, color);
		setLineCount(1);
	}
}
