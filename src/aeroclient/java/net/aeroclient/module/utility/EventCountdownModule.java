package net.aeroclient.module.utility;

import java.util.Calendar;

import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.TextHudModule;
import net.aeroclient.module.Category;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.StringSetting;
import net.aeroclient.theme.Theme;

/**
 * Counts down to an event you set, like a server event or a friend's
 * birthday build: "Event in 2d 4h 12m". The date is in your own time zone.
 */
public class EventCountdownModule extends TextHudModule {

	private final StringSetting name = add(new StringSetting("Event", "What you're counting down to.", "Event", 32));
	private final StringSetting date = add(new StringSetting("Date",
			"When it starts: year-month-day hour:minute, like 2026-12-25 18:00.", "2026-12-25 18:00", 16));
	private final BooleanSetting seconds = add(new BooleanSetting("Seconds", "Show the seconds too.", false));

	private final Calendar calendar = Calendar.getInstance();
	private String parsedFrom;
	private long target = -1L;

	public EventCountdownModule() {
		super("Event Countdown", "Counts down to an event you set, like a server event.", Category.UTILITY, 0,
				Anchor.TOP_RIGHT, 0.008F, 0.30F);
	}

	/** Reads "2026-12-25 18:00" (the time is optional). -1 if it can't be read. */
	private long parse(String text) {
		try {
			String[] parts = text.trim().split("[ T]+");
			String[] d = parts[0].split("[-/.]");
			int year = Integer.parseInt(d[0]), month = Integer.parseInt(d[1]), day = Integer.parseInt(d[2]);
			int hour = 0, minute = 0;
			if (parts.length > 1) {
				String[] t = parts[1].split(":");
				hour = Integer.parseInt(t[0]);
				minute = t.length > 1 ? Integer.parseInt(t[1]) : 0;
			}
			if (month < 1 || month > 12 || day < 1 || day > 31 || hour > 23 || minute > 59) {
				return -1L;
			}
			this.calendar.clear();
			this.calendar.set(year, month - 1, day, hour, minute, 0);
			return this.calendar.getTimeInMillis();
		} catch (RuntimeException e) {
			return -1L;
		}
	}

	@Override
	protected long refreshInterval() {
		return 500L;
	}

	@Override
	protected void refresh() {
		String title = this.name.get().trim().isEmpty() ? "Event" : this.name.get().trim();
		if (isPreview()) {
			setLine(0, title + " in ", "2d 4h 12m", Theme.accentLight);
			setLineCount(1);
			return;
		}
		if (!this.date.get().equals(this.parsedFrom)) {
			this.parsedFrom = this.date.get();
			this.target = parse(this.parsedFrom);
		}
		if (this.target < 0L) {
			setLine(0, title + ": ", "set the date (like 2026-12-25 18:00)", Theme.danger);
			setLineCount(1);
			return;
		}
		long left = (this.target - System.currentTimeMillis()) / 1000L;
		if (left <= 0L) {
			if (left > -2L * 3600L) {
				setLine(0, title + ": ", "it's on now!", Theme.success);
				setLineCount(1);
			} else {
				setLineCount(0); // long over
			}
			return;
		}
		long dd = left / 86400L, hh = left / 3600L % 24L, mm = left / 60L % 60L, ss = left % 60L;
		StringBuilder sb = new StringBuilder();
		if (dd > 0) {
			sb.append(dd).append("d ");
		}
		if (dd > 0 || hh > 0) {
			sb.append(hh).append("h ");
		}
		sb.append(mm).append('m');
		if (this.seconds.isOn() || (dd == 0 && hh == 0)) {
			sb.append(' ').append(ss).append('s');
		}
		setLine(0, title + " in ", sb.toString(), Theme.accentLight);
		setLineCount(1);
	}
}
