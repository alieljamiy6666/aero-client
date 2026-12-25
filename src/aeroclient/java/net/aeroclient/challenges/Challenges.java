package net.aeroclient.challenges;

import java.nio.charset.StandardCharsets;
import java.util.Calendar;
import java.util.Random;

import org.json.JSONArray;
import org.json.JSONObject;

import net.aeroclient.AeroClient;
import net.aeroclient.event.TickEvent;
import net.aeroclient.pvp.HitTracker;
import net.aeroclient.toast.Toasts;
import net.lax1dude.eaglercraft.EagRuntime;
import net.minecraft.block.Block;
import net.minecraft.block.BlockOre;
import net.minecraft.block.BlockRedstoneOre;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;

/**
 * Daily Challenges, badges and Seasonal Events. Three new challenges every day (the same for everyone on the same
 * date), counted from what you do anywhere: worlds, friends' worlds and servers. Finishing all three days in a row
 * builds a streak. Badges are for milestones. During a seasonal event there are three event challenges too, and
 * finishing them unlocks that event's free hat for good. Everything is counted and kept on this computer only, and
 * it never changes the game (no items, no advantages).
 */
public final class Challenges {

	/** What a challenge counts. */
	public enum Goal {
		MINE_ANY, MINE_STONE, MINE_WOOD, MINE_ORE, PLACE_ANY, WALK, SWIM, RIDE, KILL_ANY, KILL_ZOMBIE, KILL_SKELETON,
		KILL_SPIDER, KILL_CREEPER, KILL_UNDEAD, PLAY_MINUTES, PLAY_NIGHT_MINUTES, JUMP, EAT, LEVEL, FISH, NETHER,
		PLACE_SNOW, PLACE_PUMPKIN, PLACE_PLANT, PLACE_SAND, HAVE_SNOWBALLS, HAVE_FLOWERS, WALK_SNOW
	}

	public static final class Challenge {
		public final Goal goal;
		public final int target;
		public final String title;

		Challenge(Goal goal, int target, String title) {
			this.goal = goal;
			this.target = target;
			this.title = title;
		}
	}

	/** Easy, medium and hard: one of each every day. */
	private static final Challenge[][] DAILY = { {
			new Challenge(Goal.WALK, 1000, "Walk 1 km"), new Challenge(Goal.PLAY_MINUTES, 20, "Play for 20 minutes"),
			new Challenge(Goal.JUMP, 100, "Jump 100 times"), new Challenge(Goal.PLACE_ANY, 64, "Place 64 blocks"),
			new Challenge(Goal.MINE_ANY, 64, "Mine 64 blocks"), new Challenge(Goal.EAT, 5, "Eat 5 times") }, {
			new Challenge(Goal.MINE_STONE, 32, "Mine 32 stone"), new Challenge(Goal.MINE_WOOD, 16, "Chop 16 logs"),
			new Challenge(Goal.PLACE_ANY, 200, "Place 200 blocks"), new Challenge(Goal.SWIM, 100, "Swim 100 m"),
			new Challenge(Goal.RIDE, 200, "Ride a boat, horse or pig 200 m"), new Challenge(Goal.LEVEL, 3, "Gain 3 levels"),
			new Challenge(Goal.WALK, 3000, "Walk 3 km") }, {
			new Challenge(Goal.KILL_ANY, 10, "Defeat 10 mobs"), new Challenge(Goal.KILL_ZOMBIE, 5, "Defeat 5 zombies"),
			new Challenge(Goal.KILL_SKELETON, 3, "Defeat 3 skeletons"), new Challenge(Goal.KILL_SPIDER, 3, "Defeat 3 spiders"),
			new Challenge(Goal.KILL_CREEPER, 2, "Defeat 2 creepers"), new Challenge(Goal.MINE_ORE, 8, "Mine 8 ores"),
			new Challenge(Goal.FISH, 3, "Catch 3 fish"), new Challenge(Goal.NETHER, 1, "Visit the Nether") } };

	private static final String KEY = "aeroChallenges";
	private static JSONObject data;
	private static boolean dirty;
	private static long lastSave;

	// what the last tick saw, to notice changes
	private static double lastX, lastY, lastZ;
	private static boolean inWorld, wasOnGround = true, wasEating, wasFishing;
	private static int lastLevel, lastFish, fishGrace, playTicks, nightTicks;
	private static int lastUseCount;

	private Challenges() {
	}

	public static void init() {
		AeroClient.EVENTS.subscribe(TickEvent.class, e -> tick());
		HitTracker.addListener(new HitTracker.Listener() {
			@Override
			public void onKill(EntityLivingBase target) {
				if (target instanceof EntityPlayer) {
					return; // players never count
				}
				add(Goal.KILL_ANY, 1);
				if (target instanceof EntityZombie) {
					add(Goal.KILL_ZOMBIE, 1);
				}
				if (target instanceof EntitySkeleton) {
					add(Goal.KILL_SKELETON, 1);
				}
				if (target instanceof EntitySpider) {
					add(Goal.KILL_SPIDER, 1);
				}
				if (target instanceof EntityCreeper) {
					add(Goal.KILL_CREEPER, 1);
				}
				if (target.getCreatureAttribute() == EnumCreatureAttribute.UNDEAD) {
					add(Goal.KILL_UNDEAD, 1);
				}
				total("kills", 1);
			}
		});
	}

	// ---------------- dates ----------------

	private static long cachedDay = -1, cachedAt;
	private static Challenge[] cachedToday;
	private static long cachedTodayDay = -1;

	/** Today's number, counting days in your own time zone (so challenges change at your midnight). */
	public static long dayNumber() {
		long now = System.currentTimeMillis();
		if (cachedDay >= 0 && now - cachedAt < 1000L && now >= cachedAt) {
			return cachedDay; // (asked many times a tick: working out the date is slow in the browser)
		}
		Calendar c = Calendar.getInstance();
		c.setTimeInMillis(now);
		long offset = c.get(Calendar.ZONE_OFFSET) + c.get(Calendar.DST_OFFSET);
		cachedDay = Math.floorDiv(now + offset, 86400000L);
		cachedAt = now;
		return cachedDay;
	}

	/** Milliseconds until the next challenges. */
	public static long msUntilTomorrow() {
		Calendar c = Calendar.getInstance();
		long now = System.currentTimeMillis();
		c.setTimeInMillis(now);
		long offset = c.get(Calendar.ZONE_OFFSET) + c.get(Calendar.DST_OFFSET);
		return 86400000L - Math.floorMod(now + offset, 86400000L);
	}

	/** Today's three challenges. */
	public static Challenge[] today() {
		long day = dayNumber();
		if (day == cachedTodayDay && cachedToday != null) {
			return cachedToday;
		}
		Random r = new Random(day * 7919L + 17L);
		Challenge[] out = new Challenge[3];
		for (int i = 0; i < 3; i++) {
			out[i] = DAILY[i][r.nextInt(DAILY[i].length)];
		}
		if (out[0].goal == out[1].goal) { // (walk 1 km and walk 3 km on the same day would be the same thing)
			out[1] = DAILY[1][0];
		}
		cachedToday = out;
		cachedTodayDay = day;
		return out;
	}

	// ---------------- saved progress ----------------

	private static JSONObject data() {
		if (data == null) {
			try {
				byte[] b = EagRuntime.getStorage(KEY);
				data = b == null ? new JSONObject() : new JSONObject(new String(b, StandardCharsets.UTF_8));
			} catch (Throwable t) {
				data = new JSONObject();
			}
		}
		long day = dayNumber();
		if (data.optLong("day", -1L) != day) { // a new day: new challenges
			data.put("day", day);
			data.put("daily", zeros());
			data.put("dailyDone", falses());
			dirty = true;
		}
		SeasonalEvent ev = SeasonalEvent.current();
		if (ev != null && !ev.id().equals(data.optJSONObject("event") == null ? "" : data.getJSONObject("event").optString("id"))) {
			JSONObject e = new JSONObject();
			e.put("id", ev.id());
			e.put("p", zeros());
			e.put("done", falses());
			data.put("event", e);
			dirty = true;
		}
		return data;
	}

	private static JSONArray zeros() {
		JSONArray a = new JSONArray();
		a.put(0).put(0).put(0);
		return a;
	}

	private static JSONArray falses() {
		JSONArray a = new JSONArray();
		a.put(false).put(false).put(false);
		return a;
	}

	private static void save(boolean now) {
		if (!dirty || (!now && System.currentTimeMillis() - lastSave < 5000L)) {
			return;
		}
		try {
			EagRuntime.setStorage(KEY, data().toString().getBytes(StandardCharsets.UTF_8));
		} catch (Throwable t) {
			AeroClient.LOGGER.warn("Couldn't save challenge progress: " + t);
		}
		dirty = false;
		lastSave = System.currentTimeMillis();
	}

	public static int dailyProgress(int i) {
		return data().getJSONArray("daily").optInt(i, 0);
	}

	public static boolean dailyDone(int i) {
		return data().getJSONArray("dailyDone").optBoolean(i, false);
	}

	public static int eventProgress(int i) {
		JSONObject e = data().optJSONObject("event");
		return e == null ? 0 : e.getJSONArray("p").optInt(i, 0);
	}

	public static boolean eventDone(int i) {
		JSONObject e = data().optJSONObject("event");
		return e != null && e.getJSONArray("done").optBoolean(i, false);
	}

	/** Days in a row with all three done (0 if yesterday was missed). */
	public static int streak() {
		long last = data().optLong("lastAllDay", -10L), day = dayNumber();
		return last >= day - 1 ? data().optInt("streak", 0) : 0;
	}

	public static long totalOf(String what) {
		JSONObject t = data().optJSONObject("totals");
		return t == null ? 0L : t.optLong(what, 0L);
	}

	private static void total(String what, long n) {
		JSONObject t = data().optJSONObject("totals");
		if (t == null) {
			t = new JSONObject();
			data().put("totals", t);
		}
		t.put(what, t.optLong(what, 0L) + n);
		dirty = true;
		Badges.check();
	}

	/** True once a badge was earned. */
	public static boolean hasBadge(String id) {
		JSONObject b = data().optJSONObject("badges");
		return b != null && b.has(id);
	}

	static void giveBadge(String id, String name, String desc) {
		JSONObject b = data().optJSONObject("badges");
		if (b == null) {
			b = new JSONObject();
			data().put("badges", b);
		}
		if (!b.has(id)) {
			b.put(id, dayNumber());
			dirty = true;
			Toasts.success("New badge: " + name, desc);
			AeroClient.LOGGER.info("Badge earned: " + name);
		}
	}

	/** True if an event reward (like the Santa Hat) is yours. */
	public static boolean unlocked(String reward) {
		JSONArray u = data().optJSONArray("unlocked");
		if (u != null) {
			for (int i = 0; i < u.length(); i++) {
				if (reward.equals(u.optString(i))) {
					return true;
				}
			}
		}
		return false;
	}

	private static void unlock(String reward) {
		if (unlocked(reward)) {
			return;
		}
		JSONArray u = data().optJSONArray("unlocked");
		if (u == null) {
			u = new JSONArray();
			data().put("unlocked", u);
		}
		u.put(reward);
		dirty = true;
	}

	// ---------------- counting ----------------

	/** Adds to every challenge (today's and the event's) that counts this. */
	private static void add(Goal goal, int n) {
		set(goal, n, false);
	}

	/** For "have N at once" goals: progress is the most seen. */
	private static void atLeast(Goal goal, int n) {
		set(goal, n, true);
	}

	private static void set(Goal goal, int n, boolean max) {
		if (n <= 0) {
			return;
		}
		Challenge[] today = today();
		JSONArray p = data().getJSONArray("daily"), d = data().getJSONArray("dailyDone");
		for (int i = 0; i < 3; i++) {
			if (today[i].goal == goal && !d.optBoolean(i, false)) {
				int v = max ? Math.max(p.optInt(i, 0), n) : p.optInt(i, 0) + n;
				p.put(i, Math.min(v, today[i].target));
				dirty = true;
				if (v >= today[i].target) {
					d.put(i, true);
					finishedDaily(today[i]);
				}
			}
		}
		SeasonalEvent ev = SeasonalEvent.current();
		JSONObject e = data().optJSONObject("event");
		if (ev != null && e != null) {
			JSONArray ep = e.getJSONArray("p"), ed = e.getJSONArray("done");
			for (int i = 0; i < 3; i++) {
				Challenge c = ev.challenges[i];
				if (c.goal == goal && !ed.optBoolean(i, false)) {
					int v = max ? Math.max(ep.optInt(i, 0), n) : ep.optInt(i, 0) + n;
					ep.put(i, Math.min(v, c.target));
					dirty = true;
					if (v >= c.target) {
						ed.put(i, true);
						finishedEvent(ev, c);
					}
				}
			}
		}
	}

	private static void finishedDaily(Challenge c) {
		Toasts.success("Challenge done!", c.title);
		AeroClient.LOGGER.info("Daily challenge done: " + c.title);
		total("done", 1);
		boolean all = dailyDone(0) && dailyDone(1) && dailyDone(2);
		if (all) {
			long day = dayNumber(), last = data().optLong("lastAllDay", -10L);
			int s = last == day - 1 ? data().optInt("streak", 0) + 1 : last == day ? data().optInt("streak", 1) : 1;
			data().put("streak", s);
			data().put("lastAllDay", day);
			total("perfectDays", 1);
			Toasts.success("All 3 done for today!", "Streak: " + s + (s == 1 ? " day" : " days") + ". New challenges tomorrow.");
		}
		Badges.check();
		save(true);
	}

	private static void finishedEvent(SeasonalEvent ev, Challenge c) {
		Toasts.success(ev.name + ": challenge done!", c.title);
		boolean all = eventDone(0) && eventDone(1) && eventDone(2);
		if (all) {
			unlock(ev.reward);
			giveBadge(ev.id(), ev.name + " " + ev.year(), "You finished every " + ev.name + " challenge.");
			Toasts.success("You unlocked the " + ev.reward + "!", "Wear it in the Wardrobe (Cosmetics, Hats).");
			AeroClient.LOGGER.info("Event finished: " + ev.name + ", unlocked " + ev.reward);
		}
		save(true);
	}

	/** Called by the game when you break a block. */
	public static void mined(IBlockState state) {
		Block b = state.getBlock();
		add(Goal.MINE_ANY, 1);
		if (b == Blocks.STONE) {
			add(Goal.MINE_STONE, 1);
		}
		if (b == Blocks.LOG || b == Blocks.LOG2) {
			add(Goal.MINE_WOOD, 1);
		}
		if (b instanceof BlockOre || b instanceof BlockRedstoneOre) {
			add(Goal.MINE_ORE, 1);
		}
		total("mined", 1);
	}

	/** Called by the game when you place a block. */
	public static void placed(Item item) {
		if (!(item instanceof ItemBlock)) {
			return;
		}
		Block b = ((ItemBlock) item).getBlock();
		add(Goal.PLACE_ANY, 1);
		if (b == Blocks.SNOW || b == Blocks.SNOW_LAYER) {
			add(Goal.PLACE_SNOW, 1);
		}
		if (b == Blocks.PUMPKIN || b == Blocks.LIT_PUMPKIN) {
			add(Goal.PLACE_PUMPKIN, 1);
		}
		if (b == Blocks.SAPLING || b == Blocks.YELLOW_FLOWER || b == Blocks.RED_FLOWER || b == Blocks.DOUBLE_PLANT) {
			add(Goal.PLACE_PLANT, 1);
		}
		if (b == Blocks.SAND || b == Blocks.SANDSTONE || b == Blocks.RED_SANDSTONE) {
			add(Goal.PLACE_SAND, 1);
		}
		total("placed", 1);
	}

	private static double walkedPart, swamPart, rodePart, snowPart;

	private static void tick() {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.world == null || mc.player == null) {
			if (inWorld) {
				inWorld = false;
				save(true);
			}
			return;
		}
		EntityPlayer p = mc.player;
		if (!inWorld) {
			inWorld = true;
			lastX = p.posX;
			lastY = p.posY;
			lastZ = p.posZ;
			lastLevel = p.experienceLevel;
			lastFish = fishCount(p);
			wasOnGround = p.onGround;
			return;
		}
		double dx = p.posX - lastX, dz = p.posZ - lastZ, step = Math.sqrt(dx * dx + dz * dz);
		lastX = p.posX;
		lastY = p.posY;
		lastZ = p.posZ;
		if (step < 2.0D && step > 0.0D && !p.isDead) { // more in one tick is a teleport
			if (p.isRiding()) {
				rodePart += step;
			} else if (p.isInWater()) {
				swamPart += step;
			} else if (!p.capabilities.isFlying) {
				walkedPart += step;
				Biome biome = mc.world.getBiome(new BlockPos(p));
				if (biome.getEnableSnow() || biome.getTemperature() < 0.15F) {
					snowPart += step;
				}
			}
		}
		if (walkedPart >= 1.0D) { // whole meters
			int m = (int) walkedPart;
			walkedPart -= m;
			add(Goal.WALK, m);
			total("walked", m);
		}
		if (snowPart >= 1.0D) {
			int m = (int) snowPart;
			snowPart -= m;
			add(Goal.WALK_SNOW, m);
		}
		if (swamPart >= 1.0D) {
			int m = (int) swamPart;
			swamPart -= m;
			add(Goal.SWIM, m);
		}
		if (rodePart >= 1.0D) {
			int m = (int) rodePart;
			rodePart -= m;
			add(Goal.RIDE, m);
		}
		if (++playTicks >= 1200) { // a minute
			playTicks = 0;
			add(Goal.PLAY_MINUTES, 1);
			total("minutes", 1);
		}
		long time = mc.world.getWorldTime() % 24000L;
		if (time >= 13000L && time <= 23000L && ++nightTicks >= 1200) {
			nightTicks = 0;
			add(Goal.PLAY_NIGHT_MINUTES, 1);
		}
		// a jump: leaving the ground going up, not in water
		if (wasOnGround && !p.onGround && p.motionY > 0.3D && !p.isInWater() && !p.isRiding()) {
			add(Goal.JUMP, 1);
		}
		wasOnGround = p.onGround;
		// eating: the food was being eaten to the end
		boolean eating = p.isHandActive() && p.getActiveItemStack().getItem() instanceof ItemFood;
		if (wasEating && !p.isHandActive() && lastUseCount <= 2) {
			add(Goal.EAT, 1);
		}
		wasEating = eating;
		lastUseCount = eating ? p.getItemInUseCount() : 99;
		if (p.experienceLevel > lastLevel) {
			add(Goal.LEVEL, p.experienceLevel - lastLevel);
		}
		lastLevel = p.experienceLevel;
		// fishing: fish appear in your inventory right after reeling in
		int fish = fishCount(p);
		boolean fishing = p.fishEntity != null;
		if (wasFishing && !fishing) {
			fishGrace = 40;
		}
		wasFishing = fishing;
		if (fish > lastFish && fishGrace > 0) {
			add(Goal.FISH, fish - lastFish);
		}
		if (fishGrace > 0) {
			fishGrace--;
		}
		lastFish = fish;
		if (p.dimension == -1) {
			add(Goal.NETHER, 1);
		}
		if (p.ticksExisted % 20 == 0) {
			atLeast(Goal.HAVE_SNOWBALLS, count(p, Items.SNOWBALL));
			atLeast(Goal.HAVE_FLOWERS, count(p, Item.getItemFromBlock(Blocks.RED_FLOWER))
					+ count(p, Item.getItemFromBlock(Blocks.YELLOW_FLOWER)));
		}
		save(false);
	}

	private static int fishCount(EntityPlayer p) {
		return count(p, Items.FISH);
	}

	private static int count(EntityPlayer p, Item item) {
		int n = 0;
		for (ItemStack s : p.inventory.mainInventory) {
			if (!s.func_190926_b() && s.getItem() == item) {
				n += s.func_190916_E();
			}
		}
		return n;
	}

	/** For the self-test: count something as if it happened. */
	public static void testAdd(Goal goal, int n) {
		add(goal, n);
	}
}
