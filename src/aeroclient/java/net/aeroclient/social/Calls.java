package net.aeroclient.social;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.json.JSONArray;
import org.json.JSONObject;

import net.aeroclient.AeroClient;
import net.aeroclient.account.AeroAccount;
import net.aeroclient.account.AeroHttp;
import net.aeroclient.gui.clickgui.PixelIcons;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;

/**
 * Voice calls and screen sharing with one friend at a time (browser only).
 *
 * Calling: you ring them, their game shows "Ali is calling" (with a sound),
 * and when they answer, the two games connect through the Aero server's TURN
 * relay, so neither sees the other's IP address. You can talk while you
 * play, mute yourself, and share your screen; their screen shows up in a
 * small window you can move around.
 */
public final class Calls {

	public enum State {
		IDLE, RINGING_OUT, RINGING_IN, CONNECTING, IN_CALL
	}

	private static final long RING_MS = 30000L;
	private static final ResourceLocation ENGINE = new ResourceLocation("aeroclient/calls.js");

	private static State state = State.IDLE;
	private static String peer = "", id = "", kind = "voice";
	private static boolean caller, muted;
	private static long since;
	private static String message = ""; // the last thing to tell the player ("Sam declined", "Calls need...")
	private static long messageAt;
	private static boolean installed = false;

	private Calls() {
	}

	static void install() {
		if (installed) {
			return;
		}
		installed = true;
		try (InputStream in = Minecraft.getMinecraft().getResourceManager().getResource(ENGINE).getInputStream()) {
			java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
			byte[] buf = new byte[8192];
			int n;
			while ((n = in.read(buf)) > 0) {
				out.write(buf, 0, n);
			}
			AeroExtras.callsInstall(new String(out.toByteArray(), StandardCharsets.UTF_8));
		} catch (Throwable t) {
			AeroClient.LOGGER.warn("Couldn't load the call engine: " + t);
		}
	}

	/** True when this browser can make calls (the desktop test build can't). */
	public static boolean supported() {
		return AeroExtras.callsSupported();
	}

	public static boolean canShareScreen() {
		return AeroExtras.callCanShare();
	}

	public static State state() {
		return state;
	}

	public static String peer() {
		return peer;
	}

	public static String kind() {
		return kind;
	}

	public static boolean muted() {
		return muted;
	}

	public static boolean sharing() {
		return AeroExtras.callSharing();
	}

	public static boolean watching() {
		return AeroExtras.callWatching();
	}

	public static boolean noMic() {
		return AeroExtras.callNoMic();
	}

	/** How loud your microphone is, 0 to 1 (for the meter in the call). */
	public static float micLevel() {
		return (float) AeroExtras.callMicLevel();
	}

	/** How loud your friend is right now, 0 to 1. */
	public static float theirLevel() {
		return (float) AeroExtras.callTheirLevel();
	}

	/** True when the browser holds sound back until you click the page. */
	public static boolean soundBlocked() {
		return AeroExtras.callSoundBlocked();
	}

	/** Seconds since the call connected (or started ringing). */
	public static long seconds() {
		return (System.currentTimeMillis() - since) / 1000L;
	}

	/** The latest thing to tell the player about calls (empty after a while). */
	public static String message() {
		return System.currentTimeMillis() - messageAt < 6000L ? message : "";
	}

	private static void say(String text) {
		message = text;
		messageAt = System.currentTimeMillis();
		Social.changed();
	}

	private static String newId() {
		String chars = "abcdefghijklmnopqrstuvwxyz0123456789";
		StringBuilder sb = new StringBuilder();
		java.util.Random r = new java.util.Random();
		for (int i = 0; i < 16; i++) {
			sb.append(chars.charAt(r.nextInt(chars.length())));
		}
		return sb.toString();
	}

	// ---------------- what the player does ----------------

	/**
	 * Calls always go through a relay (never straight to the friend), so this
	 * is true: say so where the player decides.
	 */
	static String privacyNote(String who) {
		return "Your internet address (IP) stays hidden: calls go through a relay, locked so only " + who
				+ " can hear and see them.";
	}

	/** The call buttons: asks first, then rings them. */
	public static void askToCall(String name, boolean screen) {
		if (!SocialModule.callsOn()) {
			say("Calls are turned off in Aero Social's settings.");
			return;
		}
		if (screen) {
			AeroAskScreen.ask(PixelIcons.SCREEN, "Share your screen with " + name + "?",
					"You'll pick a tab, window or screen to show. " + name + " sees it until you press Stop. Your mic is on"
							+ " too (you can mute it).",
					privacyNote(name), "Share", () -> call(name, true));
		} else {
			AeroAskScreen.ask(PixelIcons.PHONE, "Call " + name + "?",
					"Your browser will ask to use your microphone. " + name + " hears you once they answer. You can mute"
							+ " or hang up any time.",
					privacyNote(name), "Call", () -> call(name, false));
		}
	}

	/** The answer button: asks first, then answers. */
	public static void askToAnswer() {
		if (state != State.RINGING_IN) {
			return;
		}
		String who = peer;
		boolean screen = "screen".equals(kind);
		AeroAskScreen.ask(screen ? PixelIcons.SCREEN : PixelIcons.PHONE, "Answer " + who + "'s call?",
				(screen ? who + " wants to show you their screen. " : "") + "Your browser will ask to use your microphone. "
						+ who + " hears you once you answer. You can mute or hang up any time.",
				privacyNote(who), "Answer", () -> {
					if (state == State.RINGING_IN && who.equals(peer)) {
						accept();
					}
				});
	}

	/** The share button in a call: asks before showing your screen (stopping doesn't ask). */
	public static void askToShare() {
		if (sharing()) {
			toggleShare();
			return;
		}
		String who = peer;
		AeroAskScreen.ask(PixelIcons.SCREEN, "Share your screen with " + who + "?",
				"You'll pick a tab, window or screen to show. " + who + " sees it until you press Stop.", privacyNote(who),
				"Share", Calls::toggleShare);
	}

	/** Rings a friend. {@code screen} = start by sharing your screen. */
	public static void call(String name, boolean screen) {
		if (!SocialModule.callsOn()) {
			say("Calls are turned off in Aero Social's settings.");
			return;
		}
		if (!supported()) {
			say("Calls work in the browser version of Aero Client.");
			return;
		}
		if (state != State.IDLE) {
			say("You're already in a call. Hang up first.");
			return;
		}
		Social.Friend f = Social.friend(name);
		if (f == null || !f.online) {
			say(name + " isn't online right now.");
			return;
		}
		if (screen) {
			if (!canShareScreen()) {
				say("This browser can't share your screen.");
				return;
			}
			AeroExtras.callPrepareShare(); // pick the screen now, while the click counts
		}
		peer = f.name;
		id = newId();
		kind = screen ? "screen" : "voice";
		caller = true;
		muted = false;
		state = State.RINGING_OUT;
		since = System.currentTimeMillis();
		if (!Social.liveSend(new JSONObject().put("type", "call").put("to", peer).put("id", id).put("kind", kind))) {
			reset();
			say("Not connected yet. Try again in a moment.");
			return;
		}
		Social.changed();
	}

	/** Answers the call that's ringing. */
	public static void accept() {
		if (state != State.RINGING_IN) {
			return;
		}
		if (!supported()) {
			decline();
			say("Calls work in the browser version of Aero Client.");
			return;
		}
		state = State.CONNECTING;
		since = System.currentTimeMillis();
		String callId = id;
		withRelay(ice -> {
			if (!callId.equals(id) || state != State.CONNECTING) {
				return;
			}
			if (ice == null) {
				decline();
				return;
			}
			Social.liveSend(new JSONObject().put("type", "call-answer").put("to", peer).put("id", id).put("accept", true)
					.put("kind", kind));
			startEngine(ice);
		});
		Social.changed();
	}

	public static void decline() {
		if (state == State.RINGING_IN || state == State.CONNECTING && !caller) {
			Social.liveSend(new JSONObject().put("type", "call-answer").put("to", peer).put("id", id).put("accept", false));
		}
		reset();
	}

	/** Ends the call (or stops ringing). */
	public static void hangUp() {
		if (state == State.RINGING_IN) {
			decline();
			return;
		}
		if (state != State.IDLE) {
			Social.liveSend(new JSONObject().put("type", "call-end").put("to", peer).put("id", id));
		}
		reset();
	}

	public static void toggleMute() {
		muted = !muted;
		AeroExtras.callMute(muted);
		Social.changed();
	}

	public static void toggleShare() {
		if (state != State.IN_CALL && state != State.CONNECTING) {
			return;
		}
		if (!canShareScreen()) {
			say("This browser can't share your screen.");
			return;
		}
		AeroExtras.callShare(!sharing());
		Social.changed();
	}

	public static void showScreen() {
		AeroExtras.callShowViewer();
	}

	static void reset() {
		boolean was = state != State.IDLE;
		AeroExtras.callHangup();
		state = State.IDLE;
		peer = "";
		id = "";
		muted = false;
		if (was) {
			Social.changed();
		}
	}

	// ---------------- the relay and the engine ----------------

	private interface Ice {
		void got(String json); // null = no relay
	}

	private static void withRelay(Ice then) {
		AeroHttp.request("/api/turn", null, AeroAccount.getToken(), (status, json) -> {
			if (status != 200) {
				say(json.optString("error", status == 0 ? "Couldn't connect. Check your internet." : "Calls aren't working right now."));
				then.got(null);
				return;
			}
			JSONArray servers = json.optJSONArray("iceServers");
			then.got(new JSONObject().put("iceServers", servers == null ? new JSONArray() : servers)
					.put("policy", json.optString("policy", "relay")).toString());
		});
	}

	private static void startEngine(String ice) {
		JSONObject o = new JSONObject(ice);
		o.put("id", id).put("peer", peer).put("caller", caller).put("kind", kind);
		AeroExtras.callStart(o.toString());
		if (muted) {
			AeroExtras.callMute(true);
		}
	}

	// ---------------- messages from the server ----------------

	static void handle(JSONObject e) {
		String type = e.optString("type", "");
		String from = e.optString("from", "");
		String callId = e.optString("id", "");
		switch (type) {
		case "call":
			if (state != State.IDLE || !SocialModule.callsOn()) { // busy (or calls are off): say no
				Social.liveSend(new JSONObject().put("type", "call-answer").put("to", from).put("id", callId)
						.put("accept", false));
				return;
			}
			peer = from;
			id = callId;
			kind = "screen".equals(e.optString("kind")) ? "screen" : "voice";
			caller = false;
			muted = false;
			state = State.RINGING_IN;
			since = System.currentTimeMillis();
			SocialModule.notifyCall(from, kind);
			Social.changed();
			return;
		case "call-failed":
			if (callId.equals(id)) {
				reset();
				say(e.optString("reason", "The call didn't go through."));
			}
			return;
		default:
			break;
		}
		if (!callId.equals(id) || !from.equalsIgnoreCase(peer)) {
			return; // about some other call
		}
		switch (type) {
		case "call-answer":
			if (state != State.RINGING_OUT) {
				return;
			}
			if (!e.optBoolean("accept")) {
				reset();
				say(from + " didn't answer.");
				return;
			}
			state = State.CONNECTING;
			since = System.currentTimeMillis();
			withRelay(ice -> {
				if (ice == null || !callId.equals(id)) {
					hangUp();
					return;
				}
				startEngine(ice);
			});
			Social.changed();
			return;
		case "call-end":
			reset();
			say(from + " hung up.");
			return;
		case "rtc":
			JSONObject data = e.optJSONObject("data");
			if (data != null && (state == State.CONNECTING || state == State.IN_CALL)) {
				AeroExtras.callSignal(data.toString());
			}
			return;
		default:
			return;
		}
	}

	/** Every tick: pass connection details along, notice when the call connects or drops, stop ringing. */
	static void tick() {
		if (state == State.IDLE) {
			return;
		}
		long now = System.currentTimeMillis();
		if ((state == State.RINGING_OUT || state == State.RINGING_IN) && now - since > RING_MS) {
			if (state == State.RINGING_OUT) {
				hangUp();
				say(peer.isEmpty() ? "No answer." : peer + " didn't answer.");
			} else {
				reset();
				SocialModule.notifyMissed(peer);
			}
			return;
		}
		String out;
		int n = 0;
		while (n++ < 20 && (out = AeroExtras.callTake()) != null) {
			try {
				Social.liveSend(new JSONObject().put("type", "rtc").put("to", peer).put("id", id)
						.put("data", new JSONObject(out)));
			} catch (Throwable t) {
				// a broken one: skip it
			}
		}
		String s = AeroExtras.callState();
		if (state == State.CONNECTING && "connected".equals(s)) {
			state = State.IN_CALL;
			since = now;
			Social.changed();
		} else if ("failed".equals(s) || s.startsWith("error:")) {
			String who = peer;
			hangUp();
			say("The call to " + who + " dropped. (" + (s.startsWith("error:") ? s.substring(6) : "connection lost") + ")");
		} else if (state == State.CONNECTING && now - since > 30000L) {
			String who = peer;
			hangUp();
			say("Couldn't connect the call to " + who + ".");
		}
	}
}
