package net.aeroclient.challenges;

/**
 * Badges: milestones from challenges and from everything you do. They're only for you to collect (nothing is
 * shared or given).
 */
public final class Badges {

	public static final class Badge {
		public final String id, name, desc;
		final String total;
		final long need;

		Badge(String id, String name, String desc, String total, long need) {
			this.id = id;
			this.name = name;
			this.desc = desc;
			this.total = total;
			this.need = need;
		}

		/** How far along it is, 0 to 1. */
		public float progress() {
			if (Challenges.hasBadge(this.id)) {
				return 1.0F;
			}
			long have = "streak".equals(this.total) ? Challenges.streak() : Challenges.totalOf(this.total);
			return Math.min(1.0F, have / (float) this.need);
		}
	}

	public static final Badge[] ALL = {
			new Badge("first", "First Step", "Finish your first daily challenge.", "done", 1),
			new Badge("perfect", "Hat Trick", "Finish all 3 challenges in one day.", "perfectDays", 1),
			new Badge("streak3", "On a Roll", "Finish all 3 challenges 3 days in a row.", "streak", 3),
			new Badge("streak7", "Week Warrior", "Finish all 3 challenges 7 days in a row.", "streak", 7),
			new Badge("done25", "Challenger", "Finish 25 daily challenges.", "done", 25),
			new Badge("done100", "Champion", "Finish 100 daily challenges.", "done", 100),
			new Badge("miner", "Miner", "Mine 1,000 blocks.", "mined", 1000),
			new Badge("builder", "Builder", "Place 1,000 blocks.", "placed", 1000),
			new Badge("explorer", "Explorer", "Walk 10 km.", "walked", 10000),
			new Badge("hunter", "Monster Hunter", "Defeat 100 mobs.", "kills", 100),
			new Badge("player", "Regular", "Play for 10 hours.", "minutes", 600) };

	private Badges() {
	}

	/** Gives any badge that was just earned. */
	static void check() {
		for (Badge b : ALL) {
			if (!Challenges.hasBadge(b.id) && b.progress() >= 1.0F) {
				Challenges.giveBadge(b.id, b.name, b.desc);
			}
		}
	}
}
