package net.aeroclient.world;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

import net.aeroclient.AeroClient;
import net.aeroclient.account.AeroAccount;
import net.aeroclient.account.AeroHttp;
import net.aeroclient.social.Social;
import net.aeroclient.toast.Toasts;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.lax1dude.eaglercraft.internal.IPCPacketData;
import net.lax1dude.eaglercraft.sp.SingleplayerServerController;
import net.lax1dude.eaglercraft.sp.internal.ClientPlatformSingleplayer;
import net.lax1dude.eaglercraft.sp.ipc.IPCPacket0CPlayerChannel;
import net.lax1dude.eaglercraft.sp.ipc.IPCPacket17ConfigureLAN;
import net.aeroclient.gui.clickgui.PixelIcons;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ResourceLocation;

/**
 * Host World: play your singleplayer world with friends.
 *
 * <p>The host picks who can join (all friends, or only friends they invite),
 * the game mode, difficulty and cheats. Friends get an invite and join with
 * one click. Each friend's game connects to the host's game through the
 * built-in network (world.js "net": the same free relays as chat, locked
 * with a key only those two have, with receipts and resending so every
 * packet arrives in order), so no one sees anyone's internet address. The
 * host's game passes the packets to the world's server (the browser worker
 * that runs every singleplayer world) on a channel of its own ("W:name").
 * The world server already handles more than one player; this is the part
 * that was missing.
 *
 * <p>Invites and connection details go on the live connection (built-in
 * network or Aero server), between friends only.
 */
public final class HostWorld {

	public enum Who {
		FRIENDS, INVITED
	}

	/** Someone invited you to their world. */
	public static final class Invite {
		public final String from, id, world;
		public final long at = System.currentTimeMillis();

		Invite(String from, String id, String world) {
			this.from = from;
			this.id = id;
			this.world = world;
		}
	}

	public static final int MAX_FRIENDS = 7; // 8 players with you
	private static final String CHANNEL = "W:";
	private static final ResourceLocation ENGINE = new ResourceLocation("aeroclient/world.js");
	private static boolean engineLoaded = false;

	// hosting
	private static boolean hosting = false;
	private static boolean keptAwake = false;
	private static boolean starting = false;
	private static String session = "";
	private static Who who = Who.FRIENDS;
	public static int gameMode = 0, difficulty = 2;
	public static boolean cheats = false;
	private static final Set<String> invited = new HashSet<>(); // lower case
	private static final Map<String, Long> sentAt = new java.util.HashMap<>(); // when each friend last got the invite (lower case)
	private static int inviteCheck = 0;
	private static final Map<String, String> joined = new LinkedHashMap<>(); // lower case -> name

	// joining someone's world
	private static final List<Invite> invites = new ArrayList<>();
	private static final Set<String> dismissed = new HashSet<>(); // "from|id" of invites you said "Not now" to
	private static String joinHost = "", joinId = "";
	private static boolean saidInWorld; // logged "in X's world" for this join
	private static String lastMode = ""; // the game mode the host gave you, to tell you when it changes

	private HostWorld() {
	}

	// ---------------- what screens ask ----------------

	/** True in the browser with the friends features on (Host World needs both). */
	public static boolean supported() {
		loadEngine();
		return AeroExtras.worldSupported() && Social.available();
	}

	/** In a singleplayer world of your own, so it can be hosted. */
	public static boolean inOwnWorld() {
		Minecraft mc = Minecraft.getMinecraft();
		return mc.world != null && mc.isSingleplayer() && SingleplayerServerController.isWorldRunning();
	}

	/** Set by the main menu's Host World button: open the settings once a world loads. */
	public static boolean hostAfterLoad = false;

	/** Playing in a friend's hosted world right now. */
	public static boolean inFriendsWorld() {
		Minecraft mc = Minecraft.getMinecraft();
		return mc.getConnection() != null && mc.getConnection().getNetworkManager() instanceof AeroWorldNetworkManager;
	}

	/** Whose world you're joining or playing in ("" when none). */
	public static String friendsWorldHost() {
		return joinHost;
	}

	public static boolean isHosting() {
		return hosting;
	}

	public static boolean isStarting() {
		return starting;
	}

	public static Who who() {
		return who;
	}

	public static List<String> players() {
		return new ArrayList<>(joined.values());
	}

	public static boolean isInvited(String name) {
		return invited.contains(name.toLowerCase());
	}

	public static List<Invite> invites() {
		long now = System.currentTimeMillis();
		invites.removeIf(i -> now - i.at > 30 * 60 * 1000L); // old invites run out
		return invites;
	}

	/** The name of the singleplayer world that was opened last (set when it starts). */
	public static String loadedWorldName = "";

	public static String worldName() {
		return loadedWorldName == null || loadedWorldName.isEmpty() ? "My world" : loadedWorldName;
	}

	// ---------------- hosting ----------------

	public interface Done {
		void done(boolean ok, String message);
	}

	/** Starts hosting the world you're in. */
	public static void start(Who whoCanJoin, int mode, int diff, boolean allowCheats, Done done) {
		if (!inOwnWorld()) {
			done.done(false, "Open one of your singleplayer worlds first.");
			return;
		}
		if (!supported()) {
			done.done(false, !Social.available() ? "Log in to your Aero account to host a world."
					: "Host World works in the browser version of Aero Client.");
			return;
		}
		who = whoCanJoin;
		gameMode = mode;
		difficulty = diff;
		cheats = allowCheats;
		applySettings();
		if (hosting) {
			done.done(true, "");
			return;
		}
		starting = true;
		AeroHttp.request("/api/turn", null, AeroAccount.getToken(), (status, json) -> {
			starting = false;
			if (status != 200) {
				done.done(false, json.optString("error", "Couldn't start hosting. Check your internet."));
				return;
			}
			AeroExtras.worldSetIce(new JSONObject().put("iceServers", json.optJSONArray("iceServers") == null ? new JSONArray()
					: json.optJSONArray("iceServers")).put("policy", json.optString("policy", "relay")).toString());
			hosting = true;
			session = newId();
			AeroClient.LOGGER.info("Host World: hosting \"" + worldName() + "\"");
			if (who == Who.FRIENDS) {
				for (Social.Friend f : Social.friends) {
					if (f.online) {
						invite(f.name);
					}
				}
			} else {
				for (String n : new ArrayList<>(invited)) {
					sendInvite(n);
				}
			}
			done.done(true, "");
		});
	}

	/** The world server: game mode and cheats for friends who join, and the difficulty. */
	private static void applySettings() {
		SingleplayerServerController.sendIPCPacket(new IPCPacket17ConfigureLAN(gameMode, cheats, new ArrayList<>()));
		SingleplayerServerController.setDifficulty(difficulty);
		Minecraft.getMinecraft().gameSettings.difficulty = net.minecraft.world.EnumDifficulty.getDifficultyEnum(difficulty);
	}

	/** Invites a friend (they get a pop-up and a Join button). */
	public static void invite(String name) {
		invited.add(name.toLowerCase());
		if (hosting) {
			sendInvite(name);
		}
	}

	private static void sendInvite(String name) {
		sentAt.put(name.toLowerCase(), System.currentTimeMillis());
		Social.liveSend(new JSONObject().put("type", "world-invite").put("to", name).put("id", session).put("world", worldName()));
	}

	/** Takes back an invite (and their invite card goes away). */
	public static void uninvite(String name) {
		sentAt.remove(name.toLowerCase());
		if (invited.remove(name.toLowerCase()) && hosting && !joined.containsKey(name.toLowerCase())) {
			Social.liveSend(new JSONObject().put("type", "world-end").put("to", name).put("id", session));
		}
	}

	public static boolean isJoined(String name) {
		return joined.containsKey(name.toLowerCase());
	}

	/** Changes who can join, the game mode, difficulty or cheats while hosting. */
	public static void update(Who whoCanJoin, int mode, int diff, boolean allowCheats) {
		boolean nowFriends = whoCanJoin == Who.FRIENDS && who != Who.FRIENDS;
		who = whoCanJoin;
		gameMode = mode;
		difficulty = diff;
		cheats = allowCheats;
		if (hosting) {
			applySettings();
			if (nowFriends) {
				for (Social.Friend f : Social.friends) {
					if (f.online && !invited.contains(f.name.toLowerCase())) {
						invite(f.name);
					}
				}
			}
		}
	}

	/** Takes a friend out of your world. */
	public static void kick(String name) {
		String key = name.toLowerCase();
		String n = joined.remove(key);
		if (n != null) {
			AeroExtras.worldClose(n);
			SingleplayerServerController.sendIPCPacket(new IPCPacket0CPlayerChannel(CHANNEL + n, false));
		}
		invited.remove(key);
	}

	/** Stops hosting: friends in your world go back to their menu. */
	public static void stop() {
		if (!hosting) {
			return;
		}
		hosting = false;
		Set<String> tell = new HashSet<>(invited);
		tell.addAll(joined.keySet());
		for (String n : joined.values()) {
			SingleplayerServerController.sendIPCPacket(new IPCPacket0CPlayerChannel(CHANNEL + n, false));
		}
		joined.clear();
		AeroExtras.worldCloseAll();
		for (Social.Friend f : Social.friends) {
			if (tell.contains(f.name.toLowerCase()) || who == Who.FRIENDS && f.online) {
				Social.liveSend(new JSONObject().put("type", "world-end").put("to", f.name).put("id", session));
			}
		}
		invited.clear();
		sentAt.clear();
		AeroClient.LOGGER.info("Host World: stopped hosting");
	}

	/**
	 * Friends who come online while you host get the invite too (everyone online in "All friends", the ones you
	 * invited in "Only invited"), and it's sent again now and then to friends who aren't in yet, so someone who
	 * restarted their game gets it back. Their game only pops up for a new invite, not for these repeats.
	 */
	private static void inviteNewcomers() {
		long now = System.currentTimeMillis();
		for (Social.Friend f : Social.friends) {
			String k = f.name.toLowerCase();
			Long at = sentAt.get(k);
			if (!f.online) {
				sentAt.remove(k);
			} else if ((who == Who.FRIENDS || invited.contains(k)) && !joined.containsKey(k) && (at == null || now - at > 45000L)) {
				invited.add(k);
				sendInvite(f.name);
			}
		}
	}

	private static boolean allowed(String peer) {
		Social.Friend f = Social.friend(peer);
		if (f == null) {
			return false; // friends only, always
		}
		return who == Who.FRIENDS || invited.contains(peer.toLowerCase());
	}

	// ---------------- joining ----------------

	/** Connects to a friend's world (the connecting screen calls this). False if it can't. */
	static boolean beginJoin(Invite inv, Done done) {
		if (!supported()) {
			done.done(false, "Joining a world works in the browser version of Aero Client.");
			return false;
		}
		joinHost = inv.from;
		saidInWorld = false;
		joinId = inv.id;
		AeroClient.LOGGER.info("Host World: joining " + inv.from + "'s world");
		AeroHttp.request("/api/turn", null, AeroAccount.getToken(), (status, json) -> {
			if (status != 200) {
				done.done(false, json.optString("error", "Couldn't connect. Check your internet."));
				return;
			}
			AeroExtras.worldSetIce(new JSONObject().put("iceServers", json.optJSONArray("iceServers") == null ? new JSONArray()
					: json.optJSONArray("iceServers")).put("policy", json.optString("policy", "relay")).toString());
			boolean started = AeroExtras.worldJoin(inv.from, inv.id);
			done.done(started, started ? "" : "Couldn't connect to " + inv.from + "'s world.");
		});
		return true;
	}

	static void endJoin() {
		if (!joinHost.isEmpty()) {
			AeroExtras.worldClose(joinHost);
		}
		joinHost = "";
		joinId = "";
	}

	/** Join button on an invite: leaves the world you're in (asks first), then connects. */
	public static void join(Invite inv) {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.world == null) {
			invites.remove(inv);
			GuiScreen back = mc.currentScreen != null ? mc.currentScreen : new GuiMainMenu();
			mc.displayGuiScreen(new GuiJoinWorld(back, inv));
			return;
		}
		boolean own = mc.isIntegratedServerRunning();
		net.aeroclient.social.AeroAskScreen.ask(PixelIcons.HOME, "Join " + inv.from + "'s world?",
				own ? "Your world will be saved and closed first." + (hosting ? " Friends in it go back to their menu." : "")
						: "You'll leave the server you're on.",
				null, "Join", () -> {
					invites.remove(inv);
					if (own) {
						stop();
					}
					mc.world.sendQuittingDisconnectingPacket();
					mc.loadWorld(null);
					mc.shutdownIntegratedServer(new GuiJoinWorld(new GuiMainMenu(), inv));
				});
	}

	/** "Not now": the card goes, and the host's repeats of this invite don't bring it back. */
	public static void dismiss(Invite inv) {
		invites.remove(inv);
		dismissed.add(inv.from.toLowerCase() + "|" + inv.id);
	}

	// ---------------- events and every tick (from Social) ----------------

	/** Live events: world-invite, world-rtc, world-end. */
	public static void handle(JSONObject e) {
		String type = e.optString("type", ""), from = e.optString("from", ""), id = e.optString("id", "");
		if (from.isEmpty() || id.isEmpty()) {
			return;
		}
		if (id.startsWith("wt-")) { // a friend sending a world (World Transfer), not a world to join
			if ("world-invite".equals(type)) {
				WorldTransfer.offered(from, id, e.optString("world", "a world"));
			} else if ("world-end".equals(type)) {
				WorldTransfer.ended(from, id);
			} else if ("world-rtc".equals(type) && WorldTransfer.isOurs(from, id) && e.optJSONObject("data") != null) {
				loadEngine();
				AeroExtras.worldSignal(from, id, e.optJSONObject("data").toString());
			}
			return;
		}
		switch (type) {
		case "world-invite": {
			if (dismissed.contains(from.toLowerCase() + "|" + id)) {
				break;
			}
			boolean again = false;
			for (Invite i : invites) {
				again |= i.from.equalsIgnoreCase(from) && i.id.equals(id);
			}
			invites.removeIf(i -> i.from.equalsIgnoreCase(from));
			Invite inv = new Invite(from, id, e.optString("world", "their world"));
			invites.add(0, inv);
			if (!again) { // the host sends it again now and then: only pop up the first time
				Toasts.show(Toasts.Kind.INFO, "worldinvite", from + " invited you to their world",
						"\"" + inv.world + "\" - join from the main menu or Social (" + net.aeroclient.social.SocialModule.keyName() + ").", 8000L);
			}
			Social.changed();
			break;
		}
		case "world-end":
			invites.removeIf(i -> i.from.equalsIgnoreCase(from) && i.id.equals(id));
			Social.changed();
			break;
		case "world-rtc": {
			JSONObject data = e.optJSONObject("data");
			if (data == null) {
				return;
			}
			loadEngine();
			if (hosting && id.equals(session) || from.equalsIgnoreCase(joinHost) && id.equals(joinId)) {
				AeroExtras.worldSignal(from, id, data.toString());
			}
			break;
		}
		default:
			break;
		}
	}

	public static void tick() {
		Minecraft mc = Minecraft.getMinecraft();
		boolean awake = hosting || !joinHost.isEmpty();
		if (awake != keptAwake) { // hosting or in a friend's world: keep going when the game's tab is hidden
			keptAwake = awake;
			AeroExtras.setKeepAwake(awake);
		}
		if (hostAfterLoad && inOwnWorld() && mc.currentScreen == null && mc.player != null) {
			hostAfterLoad = false; // picked a world from the main menu's Host World: open the settings
			mc.displayGuiScreen(new HostWorldScreen(null));
		}
		WorldTransfer.tick(); // sending or getting a world
		if (!engineLoaded) {
			return;
		}
		if (!joinHost.isEmpty() && !(mc.currentScreen instanceof GuiJoinWorld) && !AeroExtras.worldIsOpen(joinHost)) {
			AeroClient.LOGGER.info("Host World: the connection to " + joinHost + "'s world is gone");
			endJoin(); // left their world (or it closed)
		}
		if (!joinHost.isEmpty() && !saidInWorld && mc.world != null && mc.player != null
				&& !(mc.currentScreen instanceof net.minecraft.client.gui.GuiDownloadTerrain)) {
			saidInWorld = true; // past the terrain screen: really playing in their world
			AeroClient.LOGGER.info("Host World: in " + joinHost + "'s world");
		}
		if (!joinHost.isEmpty() && saidInWorld && mc.playerController != null) {
			net.minecraft.world.GameType gt = mc.playerController.getCurrentGameType();
			String mode = gt == null ? "" : gt.getName();
			if (!mode.isEmpty() && !mode.equals(lastMode)) {
				if (!lastMode.isEmpty()) {
					String nice = Character.toUpperCase(mode.charAt(0)) + mode.substring(1);
					Toasts.info("Game mode: " + nice, joinHost + " changed how friends play.");
				}
				AeroClient.LOGGER.info("Host World: you play in " + mode + " now");
				lastMode = mode;
			}
		} else if (joinHost.isEmpty()) {
			lastMode = "";
		}
		// connection details to send
		String s;
		int n = 0;
		while (n++ < 50 && (s = AeroExtras.worldTake()) != null) {
			try {
				JSONObject o = new JSONObject(s);
				Social.liveSend(new JSONObject().put("type", "world-rtc").put("to", o.optString("to")).put("id", o.optString("id"))
						.put("data", o.optJSONObject("data")));
			} catch (Throwable t) {
			}
		}
		// friends asking to join, connecting, leaving
		n = 0;
		while (n++ < 50 && (s = AeroExtras.worldEvent()) != null) {
			try {
				JSONObject o = new JSONObject(s);
				event(o.optString("type", ""), o.optString("peer", ""));
			} catch (Throwable t) {
			}
		}
		if (hosting) {
			// friends' packets into the world server
			for (String peer : joined.values()) {
				byte[] data;
				int k = 0;
				while (k++ < 2000 && (data = AeroExtras.worldRecv(peer)) != null) {
					ClientPlatformSingleplayer.sendPacket(new IPCPacketData(CHANNEL + peer, data));
				}
			}
			if (!SingleplayerServerController.isWorldRunning() || Minecraft.getMinecraft().world == null) {
				stop(); // you left the world
			} else if (++inviteCheck % 100 == 0) {
				inviteNewcomers();
			}
		}
	}

	private static void event(String type, String peer) {
		if (WorldTransfer.event(type, peer)) {
			return; // a world being sent or received
		}
		if (peer.isEmpty() || peer.equalsIgnoreCase(joinHost)) {
			return; // our own connection to someone's world: the connecting screen and network manager handle it
		}
		switch (type) {
		case "request":
			if (hosting && allowed(peer) && joined.size() < MAX_FRIENDS && !joined.containsKey(peer.toLowerCase())) {
				AeroClient.LOGGER.info("Host World: " + peer + " asks to join: yes");
				AeroExtras.worldAccept(peer);
			} else {
				AeroClient.LOGGER.info("Host World: " + peer + " asks to join: no");
				AeroExtras.worldReject(peer);
			}
			break;
		case "open":
			if (!hosting) {
				AeroExtras.worldClose(peer);
				return;
			}
			joined.put(peer.toLowerCase(), peer);
			AeroClient.LOGGER.info("Host World: " + peer + " connected, logging in to the world");
			SingleplayerServerController.sendIPCPacket(new IPCPacket0CPlayerChannel(CHANNEL + peer, true));
			Toasts.show(Toasts.Kind.INFO, "worldjoin", peer + " is joining your world", "", 3000L);
			break;
		case "closed":
			AeroClient.LOGGER.info("Host World: " + peer + "'s connection closed");
			if (joined.remove(peer.toLowerCase()) != null) {
				SingleplayerServerController.sendIPCPacket(new IPCPacket0CPlayerChannel(CHANNEL + peer, false));
			}
			break;
		default:
			break;
		}
	}

	// ---------------- from the world server (SingleplayerServerController) ----------------

	/** A packet the world server sent on a friend's channel: on to them. True if it was one of ours. */
	public static boolean fromServer(String channel, byte[] data) {
		if (!channel.startsWith(CHANNEL)) {
			return false;
		}
		AeroExtras.worldSend(channel.substring(CHANNEL.length()), data);
		return true;
	}

	/** The world server closed a friend's channel (they left, or were kicked). */
	public static void channelClosed(String channel) {
		if (!channel.startsWith(CHANNEL)) {
			return;
		}
		String peer = channel.substring(CHANNEL.length());
		if (joined.remove(peer.toLowerCase()) != null) {
			AeroExtras.worldClose(peer);
		}
	}

	// ---------------- helpers ----------------

	/** World Transfer uses the same connections. */
	static void ensureEngine() {
		loadEngine();
	}

	private static void loadEngine() {
		if (engineLoaded) {
			return;
		}
		engineLoaded = true;
		try (InputStream in = Minecraft.getMinecraft().getResourceManager().getResource(ENGINE).getInputStream()) {
			java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
			byte[] buf = new byte[8192];
			int r;
			while ((r = in.read(buf)) > 0) {
				out.write(buf, 0, r);
			}
			AeroExtras.worldInstall(new String(out.toByteArray(), StandardCharsets.UTF_8));
		} catch (Throwable t) {
			AeroClient.LOGGER.warn("Couldn't load Host World's connections: " + t);
		}
	}

	private static String newId() {
		String chars = "abcdefghijklmnopqrstuvwxyz0123456789";
		StringBuilder sb = new StringBuilder("w");
		java.util.Random r = new java.util.Random();
		for (int i = 0; i < 15; i++) {
			sb.append(chars.charAt(r.nextInt(chars.length())));
		}
		return sb.toString();
	}

	/** Logging out or a new account: stop everything. */
	public static void reset() {
		stop();
		endJoin();
		invites.clear();
	}
}
