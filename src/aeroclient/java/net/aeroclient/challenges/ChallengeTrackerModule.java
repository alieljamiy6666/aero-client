package net.aeroclient.challenges;

import net.aeroclient.AeroClient;
import net.aeroclient.challenges.Challenges.Challenge;
import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.TextHudModule;
import net.aeroclient.theme.Theme;

/** Challenge Tracker: today's challenges you haven't finished yet, with how far along you are. */
public class ChallengeTrackerModule extends TextHudModule {

	private static ChallengeTrackerModule instance;

	public ChallengeTrackerModule() {
		super("Challenge Tracker", "Shows today's unfinished challenges and your progress.", 0, Anchor.TOP_LEFT, 0.008F, 0.42F);
		instance = this;
	}

	static boolean shown() {
		return instance != null && instance.isEnabled();
	}

	static void flip() {
		ChallengeTrackerModule m = instance != null ? instance : AeroClient.MODULES.getModule(ChallengeTrackerModule.class);
		if (m != null) {
			m.setEnabled(!m.isEnabled());
		}
	}

	@Override
	protected long refreshInterval() {
		return 500L;
	}

	@Override
	protected void refresh() {
		Challenge[] today = Challenges.today();
		int n = 0;
		for (int i = 0; i < 3; i++) {
			if (!Challenges.dailyDone(i) || isPreview()) {
				int have = isPreview() ? today[i].target / 3 : Challenges.dailyProgress(i);
				setLine(n++, today[i].title + "  ", have + "/" + today[i].target, Theme.accentLight);
			}
		}
		if (n == 0) {
			setLine(n++, "Challenges  ", "all done today!", Theme.success);
		}
		setLineCount(n);
	}
}
