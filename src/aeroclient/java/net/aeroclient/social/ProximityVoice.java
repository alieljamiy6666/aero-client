package net.aeroclient.social;

import java.util.HashMap;
import java.util.Map;

import net.aeroclient.account.AeroAccount;
import net.aeroclient.world.HostWorld;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.MathHelper;

/**
 * Proximity voice for the Friends Party: when party friends are in the same world as you, their voices get quieter
 * the farther away their player is, and come from the left or right. Friends somewhere else (a menu, another server)
 * are heard normally, or not at all (a setting).
 *
 * To know which player in the world is which friend, each game tells the party its player name and which world it's
 * in, as a short party chat line that stays out of the chat ("[Game] voice Steve 3f2a91c0"). The world is only a
 * scrambled code (the same world gives the same code), never an address, and nobody's position is ever sent: each
 * game works the distance out from the players it can already see.
 */
public final class ProximityVoice {

	private static final String TAG = "[Game] voice ";
	/** What each party friend said: name (lower case) to {player name, world code}. */
	private static final Map<String, String[]> where = new HashMap<>();
	/** The volume and left/right last given to each voice: name (lower case) to {volume, pan}. */
	private static final Map<String, float[]> applied = new HashMap<>();
	private static String lastSent = "";
	private static long lastSentAt, lastResend;
	private static int ticks, lastVoiceCount = -1;

	private ProximityVoice() {
	}

	/** A code for the world you're in (the same for everyone in it), or "-" when you're not in one. */
	public static String worldCode() {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.world == null || mc.player == null) {
			return "-";
		}
		String key;
		if (HostWorld.inFriendsWorld()) {
			key = "host:" + HostWorld.friendsWorldHost().toLowerCase();
		} else if (HostWorld.isHosting()) {
			key = "host:" + AeroAccount.getUsername().toLowerCase();
		} else if (mc.isIntegratedServerRunning()) {
			key = "solo:" + AeroAccount.getUsername().toLowerCase(); // (nobody else can be in it)
		} else {
			String ip = mc.getCurrentServerData() != null ? mc.getCurrentServerData().serverIP : "";
			key = "mp:" + (ip == null ? "" : ip.toLowerCase().trim());
		}
		return Integer.toHexString((key + "/" + mc.player.dimension).hashCode());
	}

	/** The line this game tells the party: its player name and world code. */
	static String presence() {
		Minecraft mc = Minecraft.getMinecraft();
		return mc.player == null ? "- -" : mc.player.getName() + " " + worldCode();
	}

	/** True if a party chat line is where a friend is for the voice chat (it's remembered and kept out of the chat). */
	static boolean handle(String from, String text) {
		if (text == null || !text.startsWith(TAG)) {
			return false;
		}
		String[] p = text.substring(TAG.length()).trim().split(" ");
		if (from != null && !from.isEmpty() && p.length == 2 && p[0].length() <= 16 && p[1].length() <= 12) {
			where.put(from.toLowerCase(), new String[] { p[0], p[1] });
		}
		return true;
	}

	/** Left the party or its voice chat: forget everything. */
	static void reset() {
		where.clear();
		applied.clear();
		lastSent = "";
		lastVoiceCount = -1;
	}

	/**
	 * How loud a voice is and where it comes from, for a friend this far away: {volume 0 to 1, pan -1 left to 1 right}.
	 * listenerYaw is where you look; dx and dz are where they are from you.
	 */
	public static float[] mix(double distance, float listenerYaw, double dx, double dz, float hearing, boolean stereo) {
		float near = 4.0F, far = Math.max(near + 1.0F, hearing);
		float v = (float) Math.max(0.0D, Math.min(1.0D, 1.0D - (distance - near) / (far - near)));
		v = v * v; // (fades like a real voice: quickly at first)
		float pan = 0.0F;
		if (stereo && distance > 1.0D) {
			float toThem = (float) Math.toDegrees(Math.atan2(-dx, dz));
			float rel = MathHelper.wrapDegrees(toThem - listenerYaw);
			pan = (float) Math.sin(Math.toRadians(rel)) * 0.85F;
		}
		return new float[] { v, pan };
	}

	/** Every game tick while in the party's voice chat. */
	static void tick() {
		Minecraft mc = Minecraft.getMinecraft();
		long now = System.currentTimeMillis();
		// tell the party where you are: when it changes, when someone new joins the voice, and once a minute
		int voices = 0;
		for (Party.Member m : Party.members()) {
			if (m.voice && m.online) {
				voices++;
			}
		}
		String me = presence();
		boolean changed = !me.equals(lastSent) || voices != lastVoiceCount;
		if ((changed && now - lastSentAt > 3000L) || now - lastSentAt > 60000L) {
			lastSent = me;
			lastVoiceCount = voices;
			lastSentAt = now;
			Party.say(TAG + me, null);
		}
		if (++ticks % 4 != 0) {
			return;
		}
		boolean on = SocialModule.proximityOn();
		boolean resend = now - lastResend > 2000L; // (a voice that just started needs its volume too)
		if (resend) {
			lastResend = now;
		}
		String myWorld = worldCode();
		for (Party.Member m : Party.members()) {
			if (!m.voice || m.name.equalsIgnoreCase(Party.me())) {
				continue;
			}
			float[] vp = volumeFor(m.name, on, myWorld);
			float vol = vp[0], pan = vp[1];
			float[] last = applied.get(m.name.toLowerCase());
			if (resend || last == null || Math.abs(last[0] - vol) > 0.02F || Math.abs(last[1] - pan) > 0.03F) {
				applied.put(m.name.toLowerCase(), new float[] { vol, pan });
				AeroExtras.partyVolume(m.name, vol, pan);
			}
		}
	}

	/** How loud a party friend should be right now and from which side: {volume, pan}. */
	public static float[] volumeFor(String name, boolean on, String myWorld) {
		Minecraft mc = Minecraft.getMinecraft();
		String[] w = where.get(name.toLowerCase());
		if (!on || w == null) { // (off, or a friend with an older Aero Client that never says where it is: heard normally)
			return new float[] { 1.0F, 0.0F };
		}
		if ("-".equals(myWorld) || !myWorld.equals(w[1])) {
			return new float[] { SocialModule.hearElsewhere() ? 1.0F : 0.0F, 0.0F }; // somewhere else
		}
		for (EntityPlayer p : mc.world.playerEntities) {
			if (p != mc.player && p.getName().equalsIgnoreCase(w[0])) {
				return mix(mc.player.getDistanceToEntity(p), mc.player.rotationYaw, p.posX - mc.player.posX, p.posZ - mc.player.posZ,
						SocialModule.hearingDistance(), SocialModule.stereoVoice());
			}
		}
		return new float[] { 0.0F, 0.0F }; // in your world, but too far away to see
	}

	/** Self-test: a party chat line arrived. */
	public static boolean testHandle(String from, String text) {
		return handle(from, text);
	}

	/** How loud this party friend is right now (1 = normal), for the "who's talking" list. */
	public static float volumeOf(String name) {
		float[] v = name == null ? null : applied.get(name.toLowerCase());
		return v == null ? 1.0F : v[0];
	}
}
