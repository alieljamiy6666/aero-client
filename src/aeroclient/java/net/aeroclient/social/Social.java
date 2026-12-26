package net.aeroclient.social;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

import net.aeroclient.AeroClient;
import net.aeroclient.account.AeroAccount;
import net.aeroclient.account.AeroHttp;
import net.aeroclient.account.AeroServer;
import net.aeroclient.event.TickEvent;
import net.lax1dude.eaglercraft.internal.EnumEaglerConnectionState;
import net.lax1dude.eaglercraft.internal.IWebSocketClient;
import net.lax1dude.eaglercraft.internal.IWebSocketFrame;
import net.lax1dude.eaglercraft.internal.PlatformNetworking;

/**
 * Friends, friend requests, group chats and messages with your Aero account.
 *
 * Everything you see comes from the Aero server. While you're logged in the
 * game keeps a "live" connection to it, so new messages, friend requests,
 * friends coming online and calls show up straight away, in menus and while
 * you play (singleplayer or multiplayer). Nothing here is sent to the
 * Minecraft server you're playing on.
 */
public final class Social {

	/** One friend. */
	public static final class Friend {
		public final String name;
		public boolean online;
		public String status = "";
		public int unread;
		public long last;
		public long lastSeen;
		/** The chat's last message, for the chat list ("" when there isn't one). */
		public String previewFrom = "", previewText = "";

		Friend(String name) {
			this.name = name;
		}
	}

	/** One group chat. */
	public static final class Group {
		public final int id;
		public String name;
		public String owner;
		public List<String> members = new ArrayList<>();
		public int unread;
		public long last;
		public String previewFrom = "", previewText = "";

		Group(int id) {
			this.id = id;
		}
	}

	/** One message in a chat. {@code from} is "" for notes like "Ali made the group". */
	public static final class Message {
		public final long id;
		public final String from;
		public final String text;
		public final long at;
		public boolean pending; // sent, waiting for the server to say OK
		public boolean failed;
		/** A picture, GIF or voice message with it ("" when there isn't one). */
		public String mediaId = "", mediaKind = "";
		public int mediaW, mediaH, mediaDur;

		void media(JSONObject m) {
			if (m != null) {
				this.mediaId = m.optString("id", "");
				this.mediaKind = m.optString("kind", "");
				this.mediaW = m.optInt("w", 0);
				this.mediaH = m.optInt("h", 0);
				this.mediaDur = m.optInt("dur", 0);
			}
		}

		Message(long id, String from, String text, long at) {
			this.id = id;
			this.from = from;
			this.text = text;
			this.at = at;
		}
	}

	/** A chat's messages so far (oldest first). */
	public static final class Chat {
		public final String key; // "dm:<name in lower case>" or "g:<id>"
		public final List<Message> messages = new ArrayList<>();
		public boolean loaded, loading, more;

		Chat(String key) {
			this.key = key;
		}
	}

	/** Something happened (for the Social screen and the HUD to react to). */
	public interface Listener {
		void changed();
	}

	public static final List<Friend> friends = new ArrayList<>();
	public static final List<String> incoming = new ArrayList<>();
	public static final List<String> outgoing = new ArrayList<>();
	public static final List<String> blocked = new ArrayList<>();
	public static final List<Group> groups = new ArrayList<>();
	private static final Map<String, Chat> chats = new HashMap<>();
	private static final List<Listener> listeners = new ArrayList<>();

	public static String myStatus = "";
	/** Your friend code, like Ali_93028 (the built-in network has these; "" otherwise). */
	public static String myCode = "";
	/** Which preset skin each player uses (for their head in the chat list). */
	public static final Map<String, Integer> skins = new HashMap<>();
	/** How many people a group chat can have. */
	public static int maxGroup = 24;
	private static int sentSkin = -2;
	/** The chat open in the Social screen (its new messages don't count as unread), or null. */
	public static String viewing = null;

	private static boolean installed = false, loadedOnce = false, refreshing = false;
	private static String lastError = "";
	private static IWebSocketClient live;
	private static String liveFor = ""; // the token the live connection was opened with
	private static long liveRetryAt = 0L, liveBackoff = 3000L, lastPing = 0L, lastRefresh = 0L;
	private static boolean liveUp = false;

	private Social() {
	}

	/** Starts keeping in touch with the Aero server. Called once at startup. */
	public static void install() {
		if (installed) {
			return;
		}
		installed = true;
		AeroClient.EVENTS.subscribe(TickEvent.class, e -> tick());
		Calls.install();
	}

	public static boolean available() {
		return AeroServer.isSetUp() && AeroAccount.isLoggedIn();
	}

	public static boolean isLive() {
		return liveUp;
	}

	public static boolean loadedOnce() {
		return loadedOnce;
	}

	public static String lastError() {
		return lastError;
	}

	public static void listen(Listener l) {
		if (!listeners.contains(l)) {
			listeners.add(l);
		}
	}

	public static void unlisten(Listener l) {
		listeners.remove(l);
	}

	public static void changed() {
		for (Listener l : new ArrayList<>(listeners)) {
			l.changed();
		}
	}

	public static int onlineCount() {
		int n = 0;
		for (Friend f : friends) {
			if (f.online) {
				n++;
			}
		}
		return n;
	}

	/** Unread messages in every chat, plus friend requests waiting for you. */
	public static int badgeCount() {
		int n = incoming.size();
		for (Friend f : friends) {
			n += f.unread;
		}
		for (Group g : groups) {
			n += g.unread;
		}
		return n;
	}

	public static Friend friend(String name) {
		for (Friend f : friends) {
			if (f.name.equalsIgnoreCase(name)) {
				return f;
			}
		}
		return null;
	}

	public static Group group(int id) {
		for (Group g : groups) {
			if (g.id == id) {
				return g;
			}
		}
		return null;
	}

	/** Draws someone's face (their built-in skin; yours is your own skin). */
	public static void drawHead(String name, float x, float y, float size) {
		net.minecraft.util.ResourceLocation skin;
		if (name.equalsIgnoreCase(AeroAccount.getUsername())) {
			skin = net.lax1dude.eaglercraft.profile.EaglerProfile.getActiveSkinResourceLocation();
		} else {
			Integer id = skins.get(name);
			skin = net.lax1dude.eaglercraft.profile.DefaultSkins.getSkinFromId(id == null ? 0 : id).location;
		}
		net.minecraft.client.Minecraft.getMinecraft().getTextureManager().bindTexture(skin);
		net.lax1dude.eaglercraft.opengl.GlStateManager.enableBlend();
		net.lax1dude.eaglercraft.opengl.GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		net.lax1dude.eaglercraft.opengl.GlStateManager.pushMatrix();
		net.lax1dude.eaglercraft.opengl.GlStateManager.translate(x, y, 0.0F);
		net.lax1dude.eaglercraft.opengl.GlStateManager.scale(size / 8.0F, size / 8.0F, 1.0F);
		net.minecraft.client.gui.Gui.drawScaledCustomSizeModalRect(0, 0, 8.0F, 8.0F, 8, 8, 8, 8, 64.0F, 64.0F);
		net.minecraft.client.gui.Gui.drawScaledCustomSizeModalRect(0, 0, 40.0F, 8.0F, 8, 8, 8, 8, 64.0F, 64.0F);
		net.lax1dude.eaglercraft.opengl.GlStateManager.popMatrix();
	}

	public static String dmKey(String name) {
		return "dm:" + name.toLowerCase();
	}

	public static Chat chat(String key) {
		Chat c = chats.get(key);
		if (c == null) {
			c = new Chat(key);
			chats.put(key, c);
		}
		return c;
	}

	// ---------------- the live connection ----------------

	private static void tick() {
		if (!available()) {
			if (live != null) {
				closeLive();
			}
			if (loadedOnce) {
				clearAll();
			}
			return;
		}
		long now = System.currentTimeMillis();
		String token = AeroAccount.getToken();
		if (live != null && !token.equals(liveFor)) {
			closeLive(); // logged in as someone else
			clearAll();
		}
		if (live == null && now >= liveRetryAt) {
			openLive(token);
		}
		if (live != null) {
			EnumEaglerConnectionState st = live.getState();
			if (st == EnumEaglerConnectionState.CONNECTED) {
				if (!liveUp) {
					liveUp = true;
					liveBackoff = 3000L;
					refresh(); // catch up on anything that happened while we weren't connected
					Party.load();
				}
				IWebSocketFrame f;
				while ((f = live.getNextStringFrame()) != null) {
					handle(f.getString());
				}
				live.clearBinaryFrames();
				if (now - lastPing > 25000L) {
					lastPing = now;
					live.send("{\"type\":\"ping\"}");
				}
			} else if (st.isClosed()) {
				closeLive();
				liveRetryAt = now + liveBackoff;
				liveBackoff = Math.min(60000L, liveBackoff * 2);
			}
		}
		// a light refresh now and then, in case something was missed
		if (now - lastRefresh > (loadedOnce ? 120000L : 10000L)) {
			refresh();
		}
		Calls.tick();
		Party.tick();
		net.aeroclient.world.HostWorld.tick();
	}

	private static void openLive(String token) {
		if (AeroServer.builtIn()) {
			liveFor = token;
			live = new net.aeroclient.account.NetLive(token); // the built-in network
			return;
		}
		String base = AeroServer.url();
		String ws = base.startsWith("https://") ? "wss://" + base.substring(8)
				: base.startsWith("http://") ? "ws://" + base.substring(7) : null;
		if (ws == null) {
			return;
		}
		liveFor = token;
		try {
			live = PlatformNetworking.openWebSocket(ws + "/api/live?t=" + token);
		} catch (Throwable t) {
			live = null;
		}
		if (live == null) {
			liveRetryAt = System.currentTimeMillis() + liveBackoff;
			liveBackoff = Math.min(60000L, liveBackoff * 2);
		}
	}

	private static void closeLive() {
		if (live != null) {
			try {
				live.close();
			} catch (Throwable t) {
			}
		}
		live = null;
		if (liveUp) {
			liveUp = false;
			for (Friend f : friends) {
				f.online = false; // we don't know any more
			}
			changed();
		}
	}

	/** Sends something on the live connection (calls use this). False when it isn't connected. */
	public static boolean liveSend(JSONObject obj) {
		if (live == null || !liveUp) {
			return false;
		}
		try {
			live.send(obj.toString());
			return true;
		} catch (Throwable t) {
			return false;
		}
	}

	private static void clearAll() {
		friends.clear();
		incoming.clear();
		outgoing.clear();
		blocked.clear();
		groups.clear();
		chats.clear();
		skins.clear();
		sentSkin = -2;
		loadedOnce = false;
		Calls.reset();
		Party.reset();
		net.aeroclient.world.HostWorld.reset();
		changed();
	}

	private static void handle(String text) {
		JSONObject e;
		try {
			e = new JSONObject(text);
		} catch (Throwable t) {
			return;
		}
		String type = e.optString("type", "");
		switch (type) {
		case "message":
			gotMessage(e);
			break;
		case "friend-request":
			if (!incoming.contains(e.optString("name"))) {
				incoming.add(0, e.optString("name"));
			}
			SocialModule.notifyRequest(e.optString("name"));
			changed();
			break;
		case "friend-accepted":
			SocialModule.notifyAccepted(e.optString("name"));
			refresh();
			break;
		case "presence": {
			Friend f = friend(e.optString("name"));
			if (f != null) {
				if (e.has("online")) {
					boolean was = f.online;
					f.online = e.optBoolean("online");
					if (f.online && !was) {
						SocialModule.notifyOnline(f.name);
					}
				}
				if (e.has("status")) {
					f.status = e.optString("status", "");
				}
				if (e.has("skin")) {
					skins.put(f.name, e.optInt("skin", 0));
				}
				if (e.has("online") && !f.online) {
					f.lastSeen = System.currentTimeMillis();
				}
				sortFriends();
				changed();
			}
			break;
		}
		case "social-changed":
			refresh();
			break;
		case "call":
		case "call-answer":
		case "call-end":
		case "call-failed":
		case "rtc":
			Calls.handle(e);
			break;
		case "party":
		case "party-invite":
		case "party-declined":
		case "party-play":
		case "party-rtc":
		case "party-chat":
			Party.handle(e);
			break;
		case "world-invite":
		case "world-rtc":
		case "world-end":
			net.aeroclient.world.HostWorld.handle(e);
			break;
		default:
			break;
		}
	}

	private static void gotMessage(JSONObject e) {
		String chatId = e.optString("chat", "");
		String from = e.optString("from", "");
		String key;
		Group g = null;
		Friend f = null;
		if (chatId.startsWith("g:")) {
			key = chatId;
			try {
				g = group(Integer.parseInt(chatId.substring(2)));
			} catch (NumberFormatException ex) {
				return;
			}
			if (g == null) {
				refresh(); // a group we don't know yet
				return;
			}
		} else {
			f = friend(from);
			if (f == null) {
				return;
			}
			key = dmKey(from);
		}
		Chat c = chat(key);
		long id = e.optLong("id", 0L);
		for (Message m : c.messages) {
			if (m.id == id) {
				return; // already have it
			}
		}
		Message got = new Message(id, from, e.optString("text", ""), e.optLong("at", System.currentTimeMillis()));
		got.media(e.optJSONObject("media"));
		c.messages.add(got);
		SharedWaypoints.seen(from, got.text); // a waypoint a friend shared: waits in the Waypoints screen
		if (got.mediaKind.isEmpty()) {
			net.aeroclient.access.ReadAloud.friend(from, got.text); // Accessibility: Read Chat Aloud
		}
		String pv = got.mediaKind.isEmpty() ? got.text
				: got.mediaKind.equals("voice") ? "[voice message]" : got.mediaKind.equals("gif") ? "[GIF]"
						: got.mediaKind.equals("replay") ? "[replay]" : got.mediaKind.equals("plan") ? "[build plan]" : "[picture]";
		if (g != null) {
			g.previewFrom = from;
			g.previewText = pv;
			g.last = System.currentTimeMillis();
		} else {
			f.previewFrom = from;
			f.previewText = pv;
		}
		if (!key.equals(viewing)) {
			if (g != null) {
				g.unread++;
			} else {
				f.unread++;
				f.last = System.currentTimeMillis();
				sortFriends();
			}
			if (!from.isEmpty()) {
				SocialModule.notifyMessage(g != null ? g.name : null, from, pv);
			}
		}
		changed();
	}

	private static void sortFriends() {
		Collections.sort(friends, (a, b) -> a.online != b.online ? (a.online ? -1 : 1)
				: a.last != b.last ? Long.compare(b.last, a.last) : a.name.compareToIgnoreCase(b.name));
	}

	// ---------------- asking the server ----------------

	/** Result of an action: ok, or the server's message for the player. */
	public interface Done {
		void done(boolean ok, String message, JSONObject json);
	}

	private static void post(String path, JSONObject body, Done done) {
		AeroHttp.request(path, body, AeroAccount.getToken(), (status, json) -> {
			boolean ok = status == 200;
			String msg = ok ? "" : status == 0 ? json.optString("error", "Couldn't connect. Check your internet.")
					: json.optString("error", "Something went wrong (" + status + ").");
			if (status == 401) {
				msg = "Please log in to your Aero account again.";
			}
			if (done != null) {
				done.done(ok, msg, json);
			}
		});
	}

	/** Gets the whole list again (friends, requests, groups). */
	public static void refresh() {
		if (!available() || refreshing) {
			return;
		}
		refreshing = true;
		lastRefresh = System.currentTimeMillis();
		AeroHttp.request("/api/social", null, AeroAccount.getToken(), (status, json) -> {
			refreshing = false;
			if (status != 200) {
				lastError = json.optString("error", status == 0 ? "Couldn't connect. Check your internet." : "");
				changed();
				return;
			}
			lastError = "";
			apply(json);
		});
	}

	private static void apply(JSONObject json) {
		myStatus = json.optString("status", "");
		myCode = json.optString("code", "");
		maxGroup = json.optInt("maxGroup", 24);
		JSONObject sk = json.optJSONObject("skins");
		if (sk != null) {
			for (String k : sk.keySet()) {
				skins.put(k, sk.optInt(k, 0));
			}
		}
		// tell the server our skin, so friends see the right head
		int mySkin = net.lax1dude.eaglercraft.profile.EaglerProfile.presetSkinId;
		if (mySkin != sentSkin) {
			sentSkin = mySkin;
			post("/api/status", new JSONObject().put("skin", Math.max(0, mySkin)), null);
		}
		Map<String, Friend> old = new HashMap<>();
		for (Friend f : friends) {
			old.put(f.name.toLowerCase(), f);
		}
		friends.clear();
		JSONArray fa = json.optJSONArray("friends");
		for (int i = 0; fa != null && i < fa.length(); i++) {
			JSONObject o = fa.optJSONObject(i);
			if (o == null) {
				continue;
			}
			String name = o.optString("name", "");
			Friend f = old.containsKey(name.toLowerCase()) ? old.get(name.toLowerCase()) : new Friend(name);
			f.online = liveUp && o.optBoolean("online");
			f.status = o.optString("status", "");
			f.unread = dmKey(name).equals(viewing) ? 0 : o.optInt("unread", 0);
			f.last = o.optLong("last", 0L);
			f.lastSeen = o.optLong("lastSeen", 0L);
			JSONObject pv = o.optJSONObject("preview");
			f.previewFrom = pv == null ? "" : pv.optString("from", "");
			f.previewText = pv == null ? "" : pv.optString("text", "");
			friends.add(f);
		}
		sortFriends();
		names(json.optJSONArray("incoming"), incoming, true);
		names(json.optJSONArray("outgoing"), outgoing, true);
		names(json.optJSONArray("blocked"), blocked, false);
		groups.clear();
		JSONArray ga = json.optJSONArray("groups");
		for (int i = 0; ga != null && i < ga.length(); i++) {
			JSONObject o = ga.optJSONObject(i);
			if (o == null) {
				continue;
			}
			Group g = new Group(o.optInt("id"));
			g.name = o.optString("name", "Group");
			g.owner = o.optString("owner", "");
			JSONArray m = o.optJSONArray("members");
			for (int k = 0; m != null && k < m.length(); k++) {
				g.members.add(m.optString(k));
			}
			g.unread = ("g:" + g.id).equals(viewing) ? 0 : o.optInt("unread", 0);
			g.last = o.optLong("last", 0L);
			JSONObject pv = o.optJSONObject("preview");
			g.previewFrom = pv == null ? "" : pv.optString("from", "");
			g.previewText = pv == null ? "" : pv.optString("text", "");
			groups.add(g);
		}
		loadedOnce = true;
		changed();
	}

	private static void names(JSONArray a, List<String> into, boolean objects) {
		into.clear();
		for (int i = 0; a != null && i < a.length(); i++) {
			into.add(objects ? a.optJSONObject(i).optString("name", "") : a.optString(i));
		}
	}

	private static Done thenRefresh(Done done) {
		return (ok, msg, json) -> {
			if (ok) {
				refresh();
			}
			if (done != null) {
				done.done(ok, msg, json);
			}
		};
	}

	public static void addFriend(String name, Done done) {
		post("/api/friends/request", new JSONObject().put("name", name), thenRefresh(done));
	}

	public static void accept(String name, Done done) {
		incoming.remove(name);
		post("/api/friends/accept", new JSONObject().put("name", name), thenRefresh(done));
	}

	public static void decline(String name, Done done) {
		incoming.remove(name);
		post("/api/friends/decline", new JSONObject().put("name", name), thenRefresh(done));
	}

	public static void cancelRequest(String name, Done done) {
		outgoing.remove(name);
		post("/api/friends/cancel", new JSONObject().put("name", name), thenRefresh(done));
	}

	public static void removeFriend(String name, Done done) {
		post("/api/friends/remove", new JSONObject().put("name", name), thenRefresh(done));
	}

	public static void block(String name, Done done) {
		post("/api/block", new JSONObject().put("name", name), thenRefresh(done));
	}

	public static void unblock(String name, Done done) {
		post("/api/unblock", new JSONObject().put("name", name), thenRefresh(done));
	}

	public static void report(String name, String reason, Done done) {
		post("/api/report", new JSONObject().put("name", name).put("reason", reason), done);
	}

	public static void setStatus(String status, Done done) {
		myStatus = status;
		post("/api/status", new JSONObject().put("status", status), done);
	}

	public static void createGroup(String name, List<String> members, Done done) {
		post("/api/groups/create", new JSONObject().put("name", name).put("members", new JSONArray(members)),
				thenRefresh(done));
	}

	public static void addToGroup(int id, String name, Done done) {
		post("/api/groups/add", new JSONObject().put("id", id).put("name", name), thenRefresh(done));
	}

	public static void leaveGroup(int id, Done done) {
		post("/api/groups/leave", new JSONObject().put("id", id), thenRefresh(done));
	}

	public static void renameGroup(int id, String name, Done done) {
		post("/api/groups/rename", new JSONObject().put("id", id).put("name", name), thenRefresh(done));
	}

	/** Loads a chat's newest messages (and marks them read). */
	public static void load(String key) {
		Chat c = chat(key);
		if (c.loading || !available()) {
			return;
		}
		c.loading = true;
		String q = key.startsWith("g:") ? "group=" + key.substring(2) : "with=" + urlEncode(key.substring(3));
		AeroHttp.request("/api/messages?" + q, null, AeroAccount.getToken(), (status, json) -> {
			c.loading = false;
			if (status != 200) {
				return;
			}
			List<Message> got = new ArrayList<>();
			JSONArray a = json.optJSONArray("messages");
			for (int i = 0; a != null && i < a.length(); i++) {
				JSONObject o = a.optJSONObject(i);
				Message m = new Message(o.optLong("id"), o.optString("from", ""), o.optString("text", ""), o.optLong("at"));
				m.media(o.optJSONObject("media"));
				got.add(m);
			}
			// keep messages still being sent
			for (Message m : c.messages) {
				if (m.pending || m.failed) {
					got.add(m);
				}
			}
			c.messages.clear();
			c.messages.addAll(got);
			c.loaded = true;
			c.more = json.optBoolean("more", false);
			markRead(key);
			changed();
		});
	}

	public static void markRead(String key) {
		if (key.startsWith("g:")) {
			try {
				Group g = group(Integer.parseInt(key.substring(2)));
				if (g != null) {
					g.unread = 0;
				}
			} catch (NumberFormatException e) {
			}
		} else {
			for (Friend f : friends) {
				if (dmKey(f.name).equals(key)) {
					f.unread = 0;
				}
			}
		}
	}

	/** Sends a message to a chat. It shows straight away, and is marked if it couldn't be sent. */
	public static void send(String key, String text) {
		text = text.trim();
		if (text.isEmpty() || !available()) {
			return;
		}
		Chat c = chat(key);
		Message m = new Message(-1L, AeroAccount.getUsername(), text, System.currentTimeMillis());
		m.pending = true;
		c.messages.add(m);
		JSONObject body = new JSONObject().put("text", text);
		if (key.startsWith("g:")) {
			body.put("group", Integer.parseInt(key.substring(2)));
		} else {
			Friend f = null;
			for (Friend x : friends) {
				if (dmKey(x.name).equals(key)) {
					f = x;
				}
			}
			body.put("with", f != null ? f.name : key.substring(3));
			if (f != null) {
				f.last = System.currentTimeMillis();
			}
		}
		if (key.startsWith("g:")) {
			Group g = group(Integer.parseInt(key.substring(2)));
			if (g != null) {
				g.previewFrom = "You";
				g.previewText = text;
				g.last = System.currentTimeMillis();
			}
		} else {
			for (Friend x : friends) {
				if (dmKey(x.name).equals(key)) {
					x.previewFrom = "You";
					x.previewText = text;
				}
			}
		}
		changed();
		post("/api/messages/send", body, (ok, msg, json) -> {
			m.pending = false;
			m.failed = !ok;
			if (!ok) {
				SocialModule.notifyError(msg);
			}
			changed();
		});
	}

	/** Sends a message with an uploaded picture/GIF/voice message. */
	static void sendMedia(String key, String mediaId, String kind, int w, int h, int dur, Media.Sent sent) {
		Chat c = chat(key);
		Message m = new Message(-1L, AeroAccount.getUsername(), "", System.currentTimeMillis());
		m.pending = true;
		m.mediaId = mediaId;
		m.mediaKind = kind;
		m.mediaW = w;
		m.mediaH = h;
		m.mediaDur = dur;
		c.messages.add(m);
		JSONObject body = new JSONObject().put("text", "").put("media", mediaId);
		if (key.startsWith("g:")) {
			body.put("group", Integer.parseInt(key.substring(2)));
		} else {
			Friend f = null;
			for (Friend x : friends) {
				if (dmKey(x.name).equals(key)) {
					f = x;
				}
			}
			body.put("with", f != null ? f.name : key.substring(3));
		}
		String what = kind.equals("voice") ? "[voice message]" : kind.equals("gif") ? "[GIF]" : kind.equals("replay") ? "[replay]"
				: kind.equals("plan") ? "[build plan]" : "[picture]";
		if (key.startsWith("g:")) {
			Group g = group(Integer.parseInt(key.substring(2)));
			if (g != null) {
				g.previewFrom = "You";
				g.previewText = what;
				g.last = System.currentTimeMillis();
			}
		} else {
			for (Friend x : friends) {
				if (dmKey(x.name).equals(key)) {
					x.previewFrom = "You";
					x.previewText = what;
					x.last = System.currentTimeMillis();
				}
			}
		}
		changed();
		post("/api/messages/send", body, (ok, msg, json) -> {
			m.pending = false;
			m.failed = !ok;
			changed();
			sent.done(ok, msg);
		});
	}

	private static String urlEncode(String s) {
		StringBuilder sb = new StringBuilder();
		for (byte b : s.getBytes(java.nio.charset.StandardCharsets.UTF_8)) {
			int c = b & 0xFF;
			if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_' || c == '-') {
				sb.append((char) c);
			} else {
				sb.append('%').append(Character.toUpperCase(Character.forDigit(c >> 4, 16)))
						.append(Character.toUpperCase(Character.forDigit(c & 15, 16)));
			}
		}
		return sb.toString();
	}
}
