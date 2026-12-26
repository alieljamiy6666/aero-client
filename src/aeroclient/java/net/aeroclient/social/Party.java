package net.aeroclient.social;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

import net.aeroclient.AeroClient;
import net.aeroclient.account.AeroAccount;
import net.aeroclient.account.AeroHttp;
import net.aeroclient.gui.clickgui.PixelIcons;
import net.aeroclient.toast.Toasts;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;

/**
 * Friends Party (Step 39): a few friends who play together. Up to 8 people,
 * one leader. Anyone in it can invite their own friends; the leader picks a
 * server and presses Play, and everyone's game follows. The party has a voice
 * chat (party.js in the browser): everyone hears everyone, through the relay.
 *
 * The party itself lives on the Aero server; this keeps the game's copy up to
 * date from the live connection ("party" events) and runs the voice chat.
 */
public final class Party {

	/** Someone in the party. */
	public static final class Member {
		public final String name;
		public int skin;
		public boolean online, voice, muted;

		Member(String name) {
			this.name = name;
		}
	}

	/** A line of party chat. */
	public static final class ChatLine {
		public final String from, text;
		public final long at;

		ChatLine(String from, String text, long at) {
			this.from = from;
			this.text = text;
			this.at = at;
		}
	}

	/** An invite waiting for you. */
	public static final class Invite {
		public final int party, size;
		public final String from;

		Invite(int party, String from, int size) {
			this.party = party;
			this.from = from;
			this.size = size;
		}
	}

	private static final ResourceLocation ENGINE = new ResourceLocation("aeroclient/party.js");

	private static int id = 0; // 0: not in a party
	private static String leader = "";
	private static final List<Member> members = new ArrayList<>();
	private static final List<Invite> invites = new ArrayList<>();
	private static int max = 8;
	private static boolean loading = false;
	private static final List<ChatLine> chat = new ArrayList<>(); // this party's chat (not kept anywhere)

	// the voice chat
	private static boolean engineLoaded = false;
	private static boolean inVoice = false, joiningVoice = false, voiceUnavailable = false, leftVoiceByHand = false;
	private static int voiceAgreedFor = 0; // the party whose voice chat the player said yes to
	/**
	 * True once you joined a party (or a friend joined yours) while the game is
	 * open. Only then the main menu becomes the party lobby: loading Aero
	 * Client always opens the normal main menu, even if a party is still there.
	 */
	private static boolean lobbyArmed = false;
	private static boolean synced = false; // got the party once already (what came at start-up isn't "just joined")

	public static boolean lobbyArmed() {
		return lobbyArmed && inParty() && members.size() >= 2;
	}
	private static boolean muted = false, mutedSet = false;
	private static String sentPeers = "";
	private static final Set<String> talking = new HashSet<>();
	private static long lastTalkPoll = 0L;

	private Party() {
	}

	// ---------------- what the menus show ----------------

	public static boolean inParty() {
		return id != 0;
	}

	public static int id() {
		return id;
	}

	public static String leader() {
		return leader;
	}

	public static boolean isLeader() {
		return inParty() && leader.equalsIgnoreCase(me());
	}

	public static List<Member> members() {
		return Collections.unmodifiableList(members);
	}

	public static List<Invite> invites() {
		return Collections.unmodifiableList(invites);
	}

	public static int max() {
		return max;
	}

	/** The party chat, oldest first. */
	public static List<ChatLine> chat() {
		return Collections.unmodifiableList(chat);
	}

	/** Sends a line to the party chat. */
	public static void say(String text, Social.Done done) {
		String t = text == null ? "" : text.trim();
		if (t.isEmpty() || !inParty()) {
			return;
		}
		if (!t.startsWith("[Game] ") && !t.startsWith("[Emote] ")) { // mini-game moves and emotes stay out of the chat
			addChat(me(), t, System.currentTimeMillis());
		}
		post("/api/party/chat", new JSONObject().put("text", t), (ok, msg, j) -> {
			if (!ok) {
				addChat("", "Not sent: " + msg, System.currentTimeMillis());
			}
			if (done != null) {
				done.done(ok, msg, j);
			}
		});
	}

	private static void addChat(String from, String text, long at) {
		chat.add(new ChatLine(from, text, at));
		while (chat.size() > 50) {
			chat.remove(0);
		}
		Social.changed();
	}

	public static String me() {
		return AeroAccount.getUsername();
	}

	public static boolean isMember(String name) {
		for (Member m : members) {
			if (m.name.equalsIgnoreCase(name)) {
				return true;
			}
		}
		return false;
	}

	/** True when this browser can do the party voice chat (the desktop test build can't). */
	public static boolean voiceSupported() {
		loadEngine();
		return AeroExtras.partySupported();
	}

	public static boolean inVoice() {
		return inVoice;
	}

	public static boolean muted() {
		return muted;
	}

	public static boolean noMic() {
		return inVoice && AeroExtras.partyNoMic();
	}

	public static boolean isTalking(String name) {
		return talking.contains(name.toLowerCase());
	}

	/** Everyone talking right now (for the in-game list). */
	public static List<String> talkingNow() {
		List<String> out = new ArrayList<>();
		for (Member m : members) {
			if (talking.contains(m.name.toLowerCase())) {
				out.add(m.name);
			}
		}
		return out;
	}

	// ---------------- keeping up to date ----------------

	/** Gets the party (and invites) from the server. */
	static void load() {
		if (!Social.available() || loading) {
			return;
		}
		loading = true;
		AeroHttp.request("/api/party", null, AeroAccount.getToken(), (status, json) -> {
			loading = false;
			if (status != 200) {
				return;
			}
			apply(json.optJSONObject("party"));
			synced = true;
			max = json.optInt("max", 8);
			invites.clear();
			JSONArray a = json.optJSONArray("invites");
			for (int i = 0; a != null && i < a.length(); i++) {
				JSONObject o = a.optJSONObject(i);
				if (o != null && o.optInt("party") != id) {
					invites.add(new Invite(o.optInt("party"), o.optString("from", ""), o.optInt("size", 1)));
				}
			}
			Social.changed();
		});
	}

	/** The party as the server sees it (null: not in one). */
	private static void apply(JSONObject p) {
		if (p == null || p.optInt("id") != id) {
			chat.clear(); // a new party (or none): a fresh chat
		}
		if (p == null) {
			id = 0;
			leader = "";
			lobbyArmed = false;
			members.clear();
			stopVoice(false);
			Social.changed();
			return;
		}
		id = p.optInt("id");
		leader = p.optString("leader", "");
		max = p.optInt("max", max);
		members.clear();
		JSONArray a = p.optJSONArray("members");
		for (int i = 0; a != null && i < a.length(); i++) {
			JSONObject o = a.optJSONObject(i);
			if (o == null) {
				continue;
			}
			Member m = new Member(o.optString("name", ""));
			m.skin = o.optInt("skin", 0);
			m.online = o.optBoolean("online");
			m.voice = o.optBoolean("voice");
			m.muted = o.optBoolean("muted");
			members.add(m);
			Social.skins.put(m.name, m.skin); // their face, even if they're not your friend
		}
		for (int i = invites.size() - 1; i >= 0; i--) {
			if (invites.get(i).party == id) {
				invites.remove(i);
			}
		}
		if (inVoice) {
			sendPeers();
		}
		Social.changed();
	}

	static void reset() {
		voiceAgreedFor = 0;
		lobbyArmed = false;
		synced = false;
		stopVoice(false);
		id = 0;
		leader = "";
		members.clear();
		invites.clear();
		chat.clear();
		voiceUnavailable = false;
		leftVoiceByHand = false;
	}

	/** Events from the live connection. */
	static void handle(JSONObject e) {
		switch (e.optString("type", "")) {
		case "party": {
			boolean was = inParty();
			String oldLeader = leader;
			int before = members.size();
			boolean wasSynced = synced;
			apply(e.optJSONObject("party"));
			synced = true;
			if (wasSynced && was && inParty() && members.size() >= 2 && before < members.size()) {
				lobbyArmed = true; // a friend joined your party just now
			}
			if (e.optBoolean("kicked")) {
				Toasts.warning("Out of the party", e.optString("by", "The leader") + " took you out of the party.");
			} else if (!e.optString("left", "").isEmpty() && inParty()) {
				Toasts.show(Toasts.Kind.INFO, "party", e.optString("left") + " left the party", "", 3000L);
			} else if (was && inParty() && !oldLeader.equalsIgnoreCase(leader) && isLeader()) {
				Toasts.info("You lead the party now", "You pick where the party plays.");
			}
			break;
		}
		case "party-invite": {
			int pid = e.optInt("party");
			for (int i = invites.size() - 1; i >= 0; i--) {
				if (invites.get(i).party == pid) {
					invites.remove(i);
				}
			}
			invites.add(0, new Invite(pid, e.optString("from", ""), e.optInt("size", 1)));
			SocialModule.notifyPartyInvite(e.optString("from", ""));
			Social.changed();
			break;
		}
		case "party-chat":
			if (ProximityVoice.handle(e.optString("from", ""), e.optString("text", ""))
					|| MiniGames.handle(e.optString("from", ""), e.optString("text", ""))
					|| net.aeroclient.emote.Emotes.handle(e.optString("from", ""), e.optString("text", ""))) {
				break; // a mini-game move or an emote, not something to show in the chat
			}
			SharedWaypoints.seen(e.optString("from", ""), e.optString("text", ""));
			net.aeroclient.access.ReadAloud.friend(e.optString("from", ""), e.optString("text", "")); // Read Chat Aloud
			addChat(e.optString("from", ""), e.optString("text", ""), e.optLong("at", System.currentTimeMillis()));
			SocialModule.notifyPartyChat(e.optString("from", ""), e.optString("text", ""));
			break;
		case "party-declined":
			Toasts.show(Toasts.Kind.INFO, "party", e.optString("name") + " can't join right now", "", 3000L);
			break;
		case "party-play":
			SocialModule.followParty(e.optString("by", ""), e.optString("address", ""), e.optString("name", ""));
			break;
		case "party-rtc": {
			JSONObject data = e.optJSONObject("data");
			if (inVoice && data != null) {
				AeroExtras.partySignal(e.optString("from", ""), data.toString());
			}
			break;
		}
		default:
			break;
		}
	}

	/** Every game tick (from Social): the voice chat. */
	static void tick() {
		if (!inParty() || members.size() < 2) {
			if (inVoice) {
				stopVoice(false);
			}
			if (!inParty()) {
				leftVoiceByHand = false;
			}
			return;
		}
		if (!inVoice && !joiningVoice && !voiceUnavailable && !leftVoiceByHand && voiceAgreedFor == id && SocialModule.partyVoiceOn()
				&& Social.isLive() && voiceSupported()) {
			startVoice();
		}
		if (inVoice) {
			ProximityVoice.tick(); // (party friends quieter the farther away they are)
			String s;
			int n = 0;
			while ((s = AeroExtras.partyTake()) != null && n++ < 50) {
				try {
					JSONObject o = new JSONObject(s);
					Social.liveSend(new JSONObject().put("type", "party-rtc").put("to", o.optString("to"))
							.put("data", o.optJSONObject("data")));
				} catch (Throwable t) {
				}
			}
			long now = System.currentTimeMillis();
			if (now - lastTalkPoll > 150L) {
				lastTalkPoll = now;
				talking.clear();
				try {
					JSONArray a = new JSONArray(AeroExtras.partyTalking());
					for (int i = 0; i < a.length(); i++) {
						talking.add(a.optString(i).toLowerCase());
					}
				} catch (Throwable t) {
				}
			}
		}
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
			AeroExtras.callsInstall(new String(out.toByteArray(), StandardCharsets.UTF_8));
		} catch (Throwable t) {
			AeroClient.LOGGER.warn("Couldn't load the party voice engine: " + t);
		}
	}

	private static void startVoice() {
		joiningVoice = true;
		if (!mutedSet) {
			muted = SocialModule.partyStartMuted();
			mutedSet = true;
		}
		AeroHttp.request("/api/turn", null, AeroAccount.getToken(), (status, json) -> {
			joiningVoice = false;
			if (!inParty()) {
				return;
			}
			if (status != 200) {
				if (status == 503) {
					voiceUnavailable = true; // this Aero server has no relay: no voice chat (the party still works)
					Toasts.show(Toasts.Kind.INFO, "partyvoice", "No party voice chat",
							"Voice chat isn't turned on for this Aero server yet.", 4000L);
				}
				return;
			}
			JSONArray servers = json.optJSONArray("iceServers");
			JSONObject o = new JSONObject().put("me", me()).put("muted", muted)
					.put("iceServers", servers == null ? new JSONArray() : servers)
					.put("policy", json.optString("policy", "relay"));
			AeroExtras.partyJoin(o.toString());
			inVoice = true;
			sentPeers = "";
			post("/api/party/voice", new JSONObject().put("voice", true).put("muted", muted), null);
			sendPeers();
		});
	}

	/** Leaves the voice chat (byHand: the player pressed leave, so don't join again by itself). */
	private static void stopVoice(boolean byHand) {
		if (byHand) {
			leftVoiceByHand = true;
		}
		if (!inVoice) {
			return;
		}
		inVoice = false;
		sentPeers = "";
		talking.clear();
		ProximityVoice.reset();
		AeroExtras.partyLeave();
		if (inParty()) {
			post("/api/party/voice", new JSONObject().put("voice", false), null);
		}
	}

	/** Tells party.js who else is in the voice chat. */
	private static void sendPeers() {
		JSONArray a = new JSONArray();
		for (Member m : members) {
			if (m.voice && m.online && !m.name.equalsIgnoreCase(me())) {
				a.put(m.name);
			}
		}
		String s = a.toString();
		if (!s.equals(sentPeers)) {
			sentPeers = s;
			AeroExtras.partyPeers(s);
		}
	}

	// ---------------- things the player does ----------------

	private static void post(String path, JSONObject body, Social.Done done) {
		AeroHttp.request(path, body, AeroAccount.getToken(), (status, json) -> {
			boolean ok = status == 200;
			String msg = ok ? "" : json.optString("error", status == 0 ? "Couldn't connect. Check your internet." : "Something went wrong.");
			if (ok && json.has("party")) {
				apply(json.optJSONObject("party"));
			}
			if (done != null) {
				done.done(ok, msg, json);
			}
		});
	}

	public static void invite(String name, Social.Done done) {
		post("/api/party/invite", new JSONObject().put("name", name), done);
	}

	/** Joins a friend's party. On the menus, that takes you to the party (the party lobby). */
	public static void accept(Invite inv, Social.Done done) {
		invites.remove(inv);
		leftVoiceByHand = false;
		String from = inv.from;
		post("/api/party/accept", new JSONObject().put("party", inv.party), (ok, msg, json) -> {
			if (ok) {
				lobbyArmed = true;
				Minecraft mc = Minecraft.getMinecraft();
				if (mc.world == null && !(mc.currentScreen instanceof net.aeroclient.gui.AeroMainMenu)) {
					mc.displayGuiScreen(new net.aeroclient.gui.AeroMainMenu()); // you're at the party now
				} else if (mc.world != null) {
					Toasts.show(Toasts.Kind.INFO, "party", "You joined " + from + "'s party", "", 3000L);
				}
			}
			if (done != null) {
				done.done(ok, msg, json);
			}
		});
	}

	public static void decline(Invite inv) {
		invites.remove(inv);
		Social.changed();
		post("/api/party/decline", new JSONObject().put("party", inv.party), null);
	}

	public static void leave(Social.Done done) {
		stopVoice(false);
		post("/api/party/leave", new JSONObject(), done);
	}

	public static void kick(String name, Social.Done done) {
		post("/api/party/kick", new JSONObject().put("name", name), done);
	}

	public static void promote(String name, Social.Done done) {
		post("/api/party/promote", new JSONObject().put("name", name), done);
	}

	/** The leader pressed Play: everyone else gets sent to the same server. */
	public static void play(String address, String name, Social.Done done) {
		post("/api/party/play", new JSONObject().put("address", address).put("name", name), done);
	}

	public static void setMuted(boolean on) {
		muted = on;
		mutedSet = true;
		AeroExtras.partyMute(on);
		if (inVoice) {
			post("/api/party/voice", new JSONObject().put("muted", on), null);
		}
	}

	/** The voice chat button: join it (it asks first), or leave it (and stay out until pressed again). */
	public static void toggleVoice() {
		if (inVoice) {
			stopVoice(true);
			Social.changed();
			return;
		}
		if (!SocialModule.partyVoiceOn()) {
			Toasts.show(Toasts.Kind.INFO, "partyvoice", "Party voice chat is off", "Turn it on in Aero Social's settings.", 4000L);
			return;
		}
		int party = id;
		String warning = "Your internet address (IP) stays hidden: voice goes through a relay, locked so only your party"
				+ " can hear it.";
		AeroAskScreen.ask(PixelIcons.MIC, "Join the party's voice chat?",
				"Your browser will ask to use your microphone. Everyone in your party hears you. You can mute or leave any time.",
				warning, "Join voice", () -> {
					if (id != party) {
						return;
					}
					voiceAgreedFor = party; // stays in for this party (also after a reconnect)
					leftVoiceByHand = false;
					voiceUnavailable = false;
					Social.changed();
				});
	}
}
