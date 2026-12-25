package net.aeroclient.world;

import java.nio.charset.StandardCharsets;

import org.json.JSONArray;
import org.json.JSONObject;

import net.aeroclient.AeroClient;
import net.aeroclient.account.AeroAccount;
import net.aeroclient.account.AeroHttp;
import net.aeroclient.gui.clickgui.PixelIcons;
import net.aeroclient.social.Social;
import net.aeroclient.toast.Toasts;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.lax1dude.eaglercraft.sp.SingleplayerServerController;
import net.lax1dude.eaglercraft.sp.gui.GuiScreenIntegratedServerBusy;
import net.lax1dude.eaglercraft.sp.ipc.IPCPacket07ImportWorld;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiCreateWorld;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiScreen;

/**
 * Send a world to a friend (or to yourself on another computer, signed in as a friend account), over Host World's
 * connections: through the built-in network, so nobody sees anyone's IP. The friend is asked first and can say no.
 * <p>
 * How it goes: the sender makes a backup of the world and offers it (a Host World invite whose id starts with "wt-");
 * if the friend accepts, they connect like joining a world, the backup goes across in pieces ([1] size and name, then
 * [2] pieces), and they answer [3] "got it" (or [4] "no thanks"). The world is added to their world list the next time
 * it's open (it needs the world worker, which isn't running while you play).
 */
public final class WorldTransfer {

	public static final int MAX_BYTES = 48 * 1024 * 1024;
	private static final int PIECE = 32 * 1024;
	private static final byte HEADER = 1, DATA = 2, GOT_IT = 3, NO_THANKS = 4;

	// ---- sending ----
	private static String sendTo = "", sendId = "", sendName = "";
	private static byte[] sendData;
	private static long offeredAt, lastOffer;
	private static boolean sending;

	// ---- receiving ----
	private static String offerFrom = "", offerId = "", offerText = "";
	private static long offerAt;
	private static boolean asked, accepted;
	private static String recvFrom = "", recvId = "", recvName = "";
	private static byte[] recvData;
	private static int recvTotal = -1, recvHave;
	private static long closeAt;

	// ---- received, waiting for the world list ----
	private static byte[] pendingData;
	private static String pendingName = "";

	private WorldTransfer() {
	}

	/** True while this id is one of ours (Host World passes its connection details to us). */
	public static boolean isOurs(String from, String id) {
		if (id == null || !id.startsWith("wt-")) {
			return false;
		}
		return id.equals(sendId) && from.equalsIgnoreCase(sendTo) || id.equals(recvId) && from.equalsIgnoreCase(recvFrom)
				|| id.equals(offerId) && from.equalsIgnoreCase(offerFrom);
	}

	/** Busy sending or getting a world. */
	public static boolean busy() {
		return !sendTo.isEmpty() || !recvFrom.isEmpty();
	}

	public static String status() {
		if (!sendTo.isEmpty()) {
			return sending ? "Sending \"" + sendName + "\" to " + sendTo + "..." : "Waiting for " + sendTo + " to accept...";
		}
		if (!recvFrom.isEmpty()) {
			return recvTotal > 0 ? "Getting \"" + recvName + "\" from " + recvFrom + ": " + (recvHave * 100L / recvTotal) + "%"
					: "Connecting to " + recvFrom + "...";
		}
		return "";
	}

	// ---------------- sending ----------------

	/** Makes a backup of the world and offers it to a friend (the world list's right-click, Send to a Friend). */
	public static void send(GuiScreen back, String friend, String folder, String shown) {
		if (busy()) {
			Toasts.info("One at a time", status());
			return;
		}
		if (HostWorld.isHosting() || HostWorld.inFriendsWorld()) {
			Toasts.info("Not while in Host World", "Leave Host World first, then send the world.");
			return;
		}
		WorldBackup.export(back, folder, shown, data -> {
			if (data == null) {
				return;
			}
			if (data.length > MAX_BYTES) {
				Toasts.error("World too big to send", "Worlds up to 48 MB can be sent. Use Download Backup instead.");
				return;
			}
			ice(ok -> {
				if (!ok) {
					Toasts.error("Couldn't send", "Check your internet, then try again.");
					return;
				}
				sendTo = friend;
				sendId = "wt-" + Long.toString(System.currentTimeMillis(), 36) + Integer.toString((int) (Math.random() * 1e6), 36);
				sendName = shown;
				sendData = data;
				sending = false;
				offeredAt = System.currentTimeMillis();
				lastOffer = 0L;
				AeroClient.LOGGER.info("World transfer: offering \"" + shown + "\" (" + data.length + " bytes) to " + friend);
				Toasts.info("Sending your world", "Waiting for " + friend + " to accept.");
			});
		});
	}

	private interface Ok {
		void done(boolean ok);
	}

	/** Gets the connection settings, like Host World. */
	private static void ice(Ok then) {
		HostWorld.ensureEngine();
		AeroHttp.request("/api/turn", null, AeroAccount.getToken(), (status, json) -> {
			if (status != 200) {
				then.done(false);
				return;
			}
			AeroExtras.worldSetIce(new JSONObject().put("iceServers", json.optJSONArray("iceServers") == null ? new JSONArray()
					: json.optJSONArray("iceServers")).put("policy", json.optString("policy", "relay")).toString());
			then.done(true);
		});
	}

	private static void offer() {
		Social.liveSend(new JSONObject().put("type", "world-invite").put("to", sendTo).put("id", sendId)
				.put("world", sendName + " (" + size(sendData.length) + ")"));
	}

	private static String size(int bytes) {
		return bytes >= 1048576 ? (bytes / 1048576) + "." + (bytes % 1048576 * 10 / 1048576) + " MB" : (bytes / 1024 + 1) + " KB";
	}

	private static void endSend(String why) {
		if (!sendTo.isEmpty()) {
			Social.liveSend(new JSONObject().put("type", "world-end").put("to", sendTo).put("id", sendId));
			AeroExtras.worldClose(sendTo);
			AeroClient.LOGGER.info("World transfer: sending to " + sendTo + " ended (" + why + ")");
		}
		sendTo = sendId = sendName = "";
		sendData = null;
		sending = false;
	}

	// ---------------- receiving ----------------

	/** A friend offers a world (from Host World's live events). */
	public static void offered(String from, String id, String text) {
		if (Social.friend(from) == null || id.equals(recvId) || id.equals(offerId) && asked) {
			return; // friends only; and the sender repeats the offer until it's answered
		}
		if (busy()) {
			return;
		}
		offerFrom = from;
		offerId = id;
		offerText = text == null ? "a world" : text;
		offerAt = System.currentTimeMillis();
		asked = false;
		Minecraft mc = Minecraft.getMinecraft();
		Toasts.show(Toasts.Kind.INFO, "worldsend", from + " wants to send you a world",
				"\"" + offerText + "\"" + (mc.world != null ? " - press Esc to answer." : ""), 8000L);
	}

	/** The sender gave up or the world ended. */
	public static void ended(String from, String id) {
		if (id.equals(offerId) && from.equalsIgnoreCase(offerFrom)) {
			offerFrom = offerId = "";
		}
		if (id.equals(recvId) && from.equalsIgnoreCase(recvFrom)) {
			if (recvTotal < 0 || recvHave < recvTotal) {
				Toasts.warning("World not received", recvFrom + " stopped sending.");
			}
			endRecv();
		}
		if (id.equals(sendId) && from.equalsIgnoreCase(sendTo)) {
			Toasts.info("World not sent", sendTo + " said no thanks.");
			endSend("declined");
		}
	}

	private static void ask() {
		asked = true;
		final String from = offerFrom, id = offerId, text = offerText;
		net.aeroclient.social.AeroAskScreen.ask(PixelIcons.HOME, from + " wants to send you a world",
				"\"" + text + "\" will be added to your singleplayer worlds.", null, "Accept", () -> accept(from, id));
	}

	private static void accept(String from, String id) {
		if (!from.equalsIgnoreCase(offerFrom) || !id.equals(offerId)) {
			return;
		}
		offerFrom = offerId = "";
		ice(ok -> {
			if (!ok) {
				Toasts.error("Couldn't get the world", "Check your internet, then ask again.");
				return;
			}
			recvFrom = from;
			recvId = id;
			recvName = "";
			recvData = null;
			recvTotal = -1;
			recvHave = 0;
			closeAt = 0L;
			accepted = true;
			if (!AeroExtras.worldJoin(from, id)) {
				Toasts.error("Couldn't connect", "Couldn't connect to " + from + ".");
				endRecv();
			} else {
				AeroClient.LOGGER.info("World transfer: getting a world from " + from);
			}
		});
	}

	private static void endRecv() {
		if (!recvFrom.isEmpty()) {
			AeroExtras.worldClose(recvFrom);
		}
		recvFrom = recvId = recvName = "";
		recvData = null;
		recvTotal = -1;
		recvHave = 0;
		closeAt = 0L;
		accepted = false;
	}

	private static void got(byte[] b) {
		if (b == null || b.length == 0) {
			return;
		}
		if (b[0] == HEADER && b.length >= 5 && recvTotal < 0) {
			int total = ((b[1] & 0xFF) << 24) | ((b[2] & 0xFF) << 16) | ((b[3] & 0xFF) << 8) | (b[4] & 0xFF);
			if (total <= 0 || total > MAX_BYTES) {
				endRecv();
				return;
			}
			recvTotal = total;
			recvData = new byte[total];
			recvName = new String(b, 5, b.length - 5, StandardCharsets.UTF_8);
		} else if (b[0] == DATA && recvData != null) {
			int n = Math.min(b.length - 1, recvTotal - recvHave);
			System.arraycopy(b, 1, recvData, recvHave, n);
			recvHave += n;
			if (recvHave >= recvTotal) {
				finishRecv();
			}
		}
	}

	private static void finishRecv() {
		boolean epk = recvData.length > 8 && new String(recvData, 0, 8, StandardCharsets.US_ASCII).equals("EAGPKG$$");
		AeroExtras.worldSend(recvFrom, new byte[] { epk ? GOT_IT : NO_THANKS });
		closeAt = System.currentTimeMillis() + 4000L; // time for "got it" to get there
		if (!epk) {
			Toasts.error("World not added", "What " + recvFrom + " sent isn't a world.");
			return;
		}
		pendingData = recvData;
		pendingName = (recvName.isEmpty() ? "World" : recvName) + " from " + recvFrom;
		recvData = null;
		AeroClient.LOGGER.info("World transfer: got \"" + pendingName + "\" (" + pendingData.length + " bytes)");
		Toasts.success("World received", "\"" + pendingName + "\" - open Singleplayer to add it.");
	}

	/**
	 * The world list calls this when it opens: adds a received world (it needs the world worker, which is ready
	 * there). True if it started (and showed the "Importing" screen).
	 */
	public static boolean importPending(GuiScreen worldList, GuiScreen afterImport) {
		if (pendingData == null || !SingleplayerServerController.isReady()) {
			return false;
		}
		byte[] data = pendingData;
		String name = pendingName;
		pendingData = null;
		pendingName = "";
		Minecraft mc = Minecraft.getMinecraft();
		String folder = GuiCreateWorld.getUncollidingSaveDirName(mc.getSaveLoader(), name);
		SingleplayerServerController.importWorld(folder, data, IPCPacket07ImportWorld.WORLD_FORMAT_EAG, (byte) 0);
		mc.displayGuiScreen(new GuiScreenIntegratedServerBusy(afterImport, "singleplayer.busy.importing.1",
				"singleplayer.failed.importing.1", SingleplayerServerController::isReady));
		Toasts.success("World added", "\"" + name + "\" is in your worlds.");
		return true;
	}

	public static boolean hasPending() {
		return pendingData != null;
	}

	// ---------------- connection events (from HostWorld) ----------------

	/** A connection happening for one of our transfers. True if it was ours (HostWorld skips it then). */
	public static boolean event(String type, String peer) {
		if (!sendTo.isEmpty() && peer.equalsIgnoreCase(sendTo)) {
			switch (type) {
			case "request":
				AeroExtras.worldAccept(peer);
				break;
			case "open":
				sending = true;
				startSending();
				break;
			case "closed":
				if (sendData != null) {
					Toasts.warning("World not sent", "The connection to " + sendTo + " closed.");
				}
				endSend("closed");
				break;
			default:
				break;
			}
			return true;
		}
		if (!recvFrom.isEmpty() && peer.equalsIgnoreCase(recvFrom)) {
			if ("closed".equals(type)) {
				if (recvTotal < 0 || recvHave < recvTotal) {
					Toasts.warning("World not received", "The connection to " + recvFrom + " closed.");
				}
				endRecv();
			}
			return true;
		}
		return false;
	}

	private static void startSending() {
		byte[] name = sendName.getBytes(StandardCharsets.UTF_8);
		byte[] head = new byte[5 + Math.min(name.length, 200)];
		int total = sendData.length;
		head[0] = HEADER;
		head[1] = (byte) (total >>> 24);
		head[2] = (byte) (total >>> 16);
		head[3] = (byte) (total >>> 8);
		head[4] = (byte) total;
		System.arraycopy(name, 0, head, 5, head.length - 5);
		AeroExtras.worldSend(sendTo, head);
		for (int at = 0; at < total; at += PIECE) {
			int n = Math.min(PIECE, total - at);
			byte[] piece = new byte[n + 1];
			piece[0] = DATA;
			System.arraycopy(sendData, at, piece, 1, n);
			AeroExtras.worldSend(sendTo, piece);
		}
		AeroClient.LOGGER.info("World transfer: \"" + sendName + "\" handed to the connection");
	}

	/** Every tick (from HostWorld, once the connection engine is loaded). */
	public static void tick() {
		long now = System.currentTimeMillis();
		Minecraft mc = Minecraft.getMinecraft();
		// sender: offer again now and then until it's answered; give up after 2 minutes
		if (!sendTo.isEmpty() && !sending) {
			if (now - offeredAt > 120000L) {
				Toasts.info("World not sent", sendTo + " didn't answer.");
				endSend("no answer");
			} else if (now - lastOffer > 15000L) {
				lastOffer = now;
				offer();
			}
		}
		if (!sendTo.isEmpty() && sending) {
			byte[] b;
			int k = 0;
			while (k++ < 50 && (b = AeroExtras.worldRecv(sendTo)) != null) {
				if (b.length > 0 && b[0] == GOT_IT) {
					Toasts.success("World sent", sendTo + " got \"" + sendName + "\".");
					sendData = null; // done: closing it isn't a failure
					endSend("done");
					break;
				} else if (b.length > 0 && b[0] == NO_THANKS) {
					Toasts.warning("World not sent", "Something went wrong on " + sendTo + "'s side.");
					sendData = null;
					endSend("failed");
					break;
				}
			}
		}
		// receiver: ask when a menu is open (not in the middle of playing); the offer lasts 2 minutes
		if (!offerFrom.isEmpty()) {
			if (now - offerAt > 120000L) {
				offerFrom = offerId = "";
			} else if (!asked && (mc.world == null || mc.currentScreen instanceof GuiIngameMenu)
					&& !(mc.currentScreen instanceof net.aeroclient.social.AeroAskScreen)) {
				ask();
			}
		}
		if (!recvFrom.isEmpty()) {
			byte[] b;
			int k = 0;
			while (k++ < 500 && (b = AeroExtras.worldRecv(recvFrom)) != null) {
				got(b);
			}
			if (closeAt > 0L && now > closeAt) {
				endRecv();
			}
		}
	}
}
