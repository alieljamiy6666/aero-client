package net.aeroclient.module.hud;

import net.aeroclient.event.ServerJoinEvent;
import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.TextHudModule;
import net.aeroclient.module.setting.ModeSetting;
import net.aeroclient.theme.Theme;

/**
 * A stopwatch for how long you've been playing: since you opened the game, or
 * since you joined the world or server you're on now.
 */
public class SessionTimerModule extends TextHudModule {

	private static final long GAME_STARTED = System.currentTimeMillis();

	private final ModeSetting since = add(new ModeSetting("Count From",
			"Start counting when the game opened, or when you joined this world or server.", "This World",
			"This World", "Game Start"));

	private long joinedAt = System.currentTimeMillis();
	private long shownSeconds = -1L;
	private String text = "";

	public SessionTimerModule() {
		super("Session Timer", "Shows how long you've been playing.", 0, Anchor.TOP_LEFT, 0.008F, 0.43F);
		listen(ServerJoinEvent.class, e -> this.joinedAt = System.currentTimeMillis());
	}

	@Override
	protected long refreshInterval() {
		return 250L;
	}

	@Override
	protected void refresh() {
		long start = this.since.is("Game Start") ? GAME_STARTED : this.joinedAt;
		long seconds = isPreview() ? 4965L : Math.max(0L, (System.currentTimeMillis() - start) / 1000L);
		if (seconds != this.shownSeconds) {
			this.shownSeconds = seconds;
			this.text = format(seconds);
		}
		setLine(0, "Session: ", this.text, Theme.text);
		setLineCount(1);
	}

	/** 1:22:45, or 22:45 under an hour. */
	static String format(long seconds) {
		long h = seconds / 3600L, m = seconds / 60L % 60L, s = seconds % 60L;
		StringBuilder sb = new StringBuilder();
		if (h > 0) {
			sb.append(h).append(':');
			if (m < 10) {
				sb.append('0');
			}
		}
		sb.append(m).append(':');
		if (s < 10) {
			sb.append('0');
		}
		return sb.append(s).toString();
	}
}
