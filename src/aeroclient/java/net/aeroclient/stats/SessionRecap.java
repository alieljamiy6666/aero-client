package net.aeroclient.stats;

import net.aeroclient.AeroClient;
import net.aeroclient.event.TickEvent;
import net.aeroclient.module.utility.SessionRecapModule;
import net.aeroclient.pvp.HitTracker;
import net.aeroclient.world.HostWorld;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Counts what you did since you joined a world or server: time, distance walked, blocks mined and placed, mobs
 * defeated, deaths and levels gained. When you leave, the Session Recap module shows it on a card.
 */
public final class SessionRecap {

	/** One session's numbers. */
	public static final class Stats {
		public String place = "";
		public long startMs, endMs;
		public double distance;
		public int mined, placed, mobs, deaths, levels;

		public long minutes() {
			return Math.max(0L, (this.endMs > 0L ? this.endMs : System.currentTimeMillis()) - this.startMs) / 60000L;
		}
	}

	private static Stats now;
	private static boolean inWorld, wasDead;
	private static double lastX, lastZ;
	private static int startLevel, maxLevel;

	private SessionRecap() {
	}

	public static void init() {
		AeroClient.EVENTS.subscribe(TickEvent.class, e -> tick());
		HitTracker.addListener(new HitTracker.Listener() {
			@Override
			public void onKill(EntityLivingBase target) {
				if (now != null && !(target instanceof EntityPlayer)) {
					now.mobs++;
				}
			}
		});
	}

	/** Called by the game when you break a block. */
	public static void mined() {
		if (now != null) {
			now.mined++;
		}
	}

	/** Called by the game when you place a block. */
	public static void placed() {
		if (now != null) {
			now.placed++;
		}
	}

	private static void tick() {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.world == null || mc.player == null) {
			inWorld = false;
			return;
		}
		if (!inWorld) {
			inWorld = true;
			now = new Stats();
			now.startMs = System.currentTimeMillis();
			now.place = placeName(mc);
			lastX = mc.player.posX;
			lastZ = mc.player.posZ;
			startLevel = maxLevel = mc.player.experienceLevel;
			wasDead = false;
		}
		double dx = mc.player.posX - lastX, dz = mc.player.posZ - lastZ;
		lastX = mc.player.posX;
		lastZ = mc.player.posZ;
		double step = Math.sqrt(dx * dx + dz * dz);
		if (step < 12.0D) { // more than that in one tick is a teleport, not walking
			now.distance += step;
		}
		boolean dead = mc.player.getHealth() <= 0.0F;
		if (dead && !wasDead) {
			now.deaths++;
		}
		wasDead = dead;
		maxLevel = Math.max(maxLevel, mc.player.experienceLevel);
		now.levels = Math.max(0, maxLevel - startLevel);
	}

	private static String placeName(Minecraft mc) {
		try {
			if (HostWorld.inFriendsWorld()) {
				return "A friend's world";
			}
			if (mc.isIntegratedServerRunning()) {
				String n = HostWorld.loadedWorldName;
				return n == null || n.isEmpty() ? "Singleplayer" : n;
			}
			if (mc.getCurrentServerData() != null && mc.getCurrentServerData().serverName != null) {
				return mc.getCurrentServerData().serverName; // its name in your list, never its address
			}
		} catch (Throwable t) {
		}
		return "A server";
	}

	/**
	 * When you leave a world or server: the recap card (then {@code next}), if Session Recap is on and you played long
	 * enough; otherwise {@code next}.
	 */
	public static GuiScreen afterQuit(GuiScreen next) {
		Stats s = now;
		now = null;
		inWorld = false;
		SessionRecapModule m = SessionRecapModule.get();
		if (s == null || m == null || !m.isEnabled()) {
			return next;
		}
		s.endMs = System.currentTimeMillis();
		if (s.minutes() < m.minMinutes()) {
			return next;
		}
		return new AeroSessionRecapScreen(next, s);
	}
}
