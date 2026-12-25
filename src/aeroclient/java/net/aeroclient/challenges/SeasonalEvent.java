package net.aeroclient.challenges;

import java.util.Calendar;

import net.aeroclient.challenges.Challenges.Challenge;
import net.aeroclient.challenges.Challenges.Goal;

/**
 * Seasonal events: a few weeks each year with three event challenges and a free hat for finishing them, plus a
 * seasonal look on the main menu (snow, falling leaves, petals or sunshine). They come back every year on the same
 * dates; the hat stays yours.
 */
public final class SeasonalEvent {

	public static final SeasonalEvent[] ALL = {
			new SeasonalEvent("winter", "Winter Wonderland", 12, 15, 1, 6, "Santa Hat", 0, new Challenge[] {
					new Challenge(Goal.HAVE_SNOWBALLS, 16, "Have 16 snowballs at once"),
					new Challenge(Goal.PLACE_SNOW, 32, "Place 32 snow blocks"),
					new Challenge(Goal.WALK_SNOW, 500, "Walk 500 m somewhere snowy") }),
			new SeasonalEvent("spring", "Spring Bloom", 3, 20, 4, 10, "Flower Crown", 2, new Challenge[] {
					new Challenge(Goal.PLACE_PLANT, 10, "Plant 10 saplings or flowers"),
					new Challenge(Goal.HAVE_FLOWERS, 16, "Have 16 flowers at once"),
					new Challenge(Goal.WALK, 1000, "Walk 1 km") }),
			new SeasonalEvent("summer", "Summer Splash", 6, 21, 7, 15, "Sun Hat", 3, new Challenge[] {
					new Challenge(Goal.SWIM, 300, "Swim 300 m"),
					new Challenge(Goal.FISH, 3, "Catch 3 fish"),
					new Challenge(Goal.PLACE_SAND, 32, "Place 32 sand or sandstone") }),
			new SeasonalEvent("spooky", "Spooky Season", 10, 18, 11, 3, "Pumpkin Head", 1, new Challenge[] {
					new Challenge(Goal.PLACE_PUMPKIN, 5, "Place 5 pumpkins or jack o'lanterns"),
					new Challenge(Goal.KILL_UNDEAD, 10, "Defeat 10 zombies or skeletons"),
					new Challenge(Goal.PLAY_NIGHT_MINUTES, 20, "Play 20 minutes at night") }) };

	/** For the self-test: pretend it's this event (null = the real date). */
	public static SeasonalEvent forced;

	public final String key, name, reward;
	/** The menu look: 0 snow, 1 falling leaves, 2 petals, 3 sunshine. */
	public final int look;
	final Challenge[] challenges;
	private final int startMonth, startDay, endMonth, endDay;

	private SeasonalEvent(String key, String name, int sm, int sd, int em, int ed, String reward, int look, Challenge[] c) {
		this.key = key;
		this.name = name;
		this.startMonth = sm;
		this.startDay = sd;
		this.endMonth = em;
		this.endDay = ed;
		this.reward = reward;
		this.look = look;
		this.challenges = c;
	}

	public Challenge[] challenges() {
		return this.challenges;
	}

	private static int[] cachedToday;
	private static long cachedAt;

	private static int[] today() {
		long now = System.currentTimeMillis();
		if (cachedToday != null && now - cachedAt < 1000L && now >= cachedAt) {
			return cachedToday; // (asked many times a tick: working out the date is slow in the browser)
		}
		Calendar c = Calendar.getInstance();
		c.setTimeInMillis(now);
		cachedToday = new int[] { c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH) };
		cachedAt = now;
		return cachedToday;
	}

	private boolean on(int m, int d) {
		int now = m * 100 + d, start = this.startMonth * 100 + this.startDay, end = this.endMonth * 100 + this.endDay;
		return start <= end ? now >= start && now <= end : now >= start || now <= end; // (winter goes past New Year)
	}

	/** The event going on today, or null. */
	public static SeasonalEvent current() {
		if (forced != null) {
			return forced;
		}
		int[] t = today();
		for (SeasonalEvent e : ALL) {
			if (e.on(t[1], t[2])) {
				return e;
			}
		}
		return null;
	}

	/** The year the event started (winter that runs into January belongs to the year before). */
	public int year() {
		int[] t = today();
		return this.startMonth > this.endMonth && t[1] <= this.endMonth ? t[0] - 1 : t[0];
	}

	/** This year's event, like "winter-2026" (each year's progress starts fresh). */
	public String id() {
		return this.key + "-" + year();
	}

	/** "until Jan 6". */
	public String until() {
		String[] months = { "Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec" };
		return "until " + months[this.endMonth - 1] + " " + this.endDay;
	}

	/** True if a hat is an event reward. */
	public static boolean isReward(String hat) {
		for (SeasonalEvent e : ALL) {
			if (e.reward.equals(hat)) {
				return true;
			}
		}
		return false;
	}

	/** The event a reward hat comes from. */
	public static SeasonalEvent ofReward(String hat) {
		for (SeasonalEvent e : ALL) {
			if (e.reward.equals(hat)) {
				return e;
			}
		}
		return null;
	}
}
