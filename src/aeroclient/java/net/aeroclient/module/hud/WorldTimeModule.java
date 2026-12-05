package net.aeroclient.module.hud;

import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.TextHudModule;
import net.aeroclient.module.render.TimeChangerModule;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.theme.Theme;

/**
 * Shows the time of day in the Minecraft world as a clock (a Minecraft day is
 * 20 minutes), and how long until night or morning in real minutes, so you
 * know when to head home. It shows the world's real time even while Time
 * Changer makes the sky look different.
 */
public class WorldTimeModule extends TextHudModule {

	private final BooleanSetting hours24 = add(new BooleanSetting("24-Hour Clock",
			"Show 18:30 instead of 6:30 PM.", false));
	private final BooleanSetting countdown = add(new BooleanSetting("Show Countdown",
			"Also show how long until night (or until morning), in real time.", true));

	private long shownMinute = -1L;
	private int shownCountdown = -1;
	private boolean shownStopped;
	private String clockText = "", countdownLabel = "", countdownText = "";

	public WorldTimeModule() {
		super("World Time", "Shows the time of day in the world, and how long until night.", 0, Anchor.TOP_LEFT,
				0.008F, 0.52F);
	}

	@Override
	protected long refreshInterval() {
		return 250L;
	}

	@Override
	protected void refresh() {
		long time;
		boolean stopped = false;
		if (isPreview() || this.mc.world == null) {
			time = 11200L; // 5:12 PM
		} else {
			time = TimeChangerModule.realWorldTime(this.mc.world);
			stopped = time < 0L || !this.mc.world.getGameRules().getBoolean("doDaylightCycle");
			time = Math.abs(time);
		}
		long dayTime = time % 24000L;
		// tick 0 is 6:00 in the morning; 1000 ticks are one hour
		long minuteOfDay = ((dayTime + 6000L) % 24000L) * 60L / 1000L;
		boolean h24 = this.hours24.isOn();
		if (minuteOfDay != this.shownMinute || h24 != (this.clockText.indexOf('M') < 0)) {
			this.shownMinute = minuteOfDay;
			int hour = (int) (minuteOfDay / 60L), minute = (int) (minuteOfDay % 60L);
			String mm = (minute < 10 ? "0" : "") + minute;
			if (h24) {
				this.clockText = (hour < 10 ? "0" : "") + hour + ":" + mm;
			} else {
				int h12 = hour % 12 == 0 ? 12 : hour % 12;
				this.clockText = h12 + ":" + mm + (hour < 12 ? " AM" : " PM");
			}
		}
		setLine(0, "Time: ", this.clockText, Theme.text);
		if (!this.countdown.isOn()) {
			setLineCount(1);
			return;
		}
		if (stopped) {
			this.shownCountdown = -1; // so the countdown is written again when time starts
			if (!this.shownStopped) {
				this.shownStopped = true;
				this.countdownLabel = "";
				this.countdownText = "time is stopped";
			}
			setLine(1, this.countdownLabel, this.countdownText, Theme.textFaded);
			setLineCount(2);
			return;
		}
		this.shownStopped = false;
		// monsters come out around tick 13000 and the sun is up again at 23000 (in real seconds: ticks / 20)
		boolean night = dayTime >= 13000L && dayTime < 23000L;
		long ticksLeft = night ? 23000L - dayTime : (dayTime < 13000L ? 13000L - dayTime : 24000L - dayTime + 13000L);
		int seconds = (int) (ticksLeft / 20L);
		if (seconds != this.shownCountdown || night != this.countdownLabel.startsWith("Morning")) {
			this.shownCountdown = seconds;
			this.countdownLabel = night ? "Morning in: " : "Night in: ";
			this.countdownText = seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
		}
		setLine(1, this.countdownLabel, this.countdownText, night ? Theme.accentLight : Theme.text);
		setLineCount(2);
	}
}
