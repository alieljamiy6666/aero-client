package net.aeroclient.module.hud;

import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.TextHudModule;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.theme.Theme;

/**
 * Shows which day it is in the world: "Day 34". A Minecraft day is 20
 * minutes. Optionally adds whether it's day or night right now.
 */
public class DayCounterModule extends TextHudModule {

	private final BooleanSetting dayNight = add(new BooleanSetting("Day or Night",
			"Add whether it's day or night right now.", true));

	private long shownDay = -1L;
	private int shownPart = -1;
	private String dayText = "", partText = "";

	public DayCounterModule() {
		super("Day Counter", "Shows which day it is in the world.", 0, Anchor.TOP_LEFT, 0.008F, 0.25F);
	}

	@Override
	protected long refreshInterval() {
		return 500L;
	}

	@Override
	protected void refresh() {
		long time = isPreview() || this.mc.world == null ? 24000L * 33 + 6000L
				: Math.abs(net.aeroclient.module.render.TimeChangerModule.realWorldTime(this.mc.world)); // not Time Changer's
		long day = time / 24000L + 1L;
		int part = partOfDay(time % 24000L);
		if (day != this.shownDay || part != this.shownPart) {
			this.shownDay = day;
			this.shownPart = part;
			this.dayText = String.valueOf(day);
			this.partText = part == 0 ? " (Daytime)" : (part == 1 ? " (Sunset)" : (part == 2 ? " (Night)" : " (Sunrise)"));
		}
		if (this.dayNight.isOn()) {
			setLine(0, "Day ", this.dayText + this.partText, Theme.text);
		} else {
			setLine(0, "Day ", this.dayText, Theme.text);
		}
		setLineCount(1);
	}

	/** 0 day, 1 sunset, 2 night, 3 sunrise, from the time of day (0-23999). */
	private static int partOfDay(long t) {
		if (t < 12000L) {
			return 0;
		}
		if (t < 13800L) {
			return 1;
		}
		if (t < 22200L) {
			return 2;
		}
		return 3;
	}
}
