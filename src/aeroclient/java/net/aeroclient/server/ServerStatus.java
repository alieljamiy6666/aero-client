package net.aeroclient.server;

import java.util.Arrays;

import org.json.JSONArray;
import org.json.JSONObject;

import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.internal.EnumServerRateLimit;
import net.lax1dude.eaglercraft.internal.IServerQuery;
import net.lax1dude.eaglercraft.internal.QueryResponse;
import net.lax1dude.eaglercraft.profile.EaglerSkinTexture;
import net.lax1dude.eaglercraft.socket.AddressResolver;
import net.lax1dude.eaglercraft.socket.RateLimitTracker;
import net.lax1dude.eaglercraft.socket.ServerQueryDispatch;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;

/**
 * Asks a server how it's doing (players online, its message of the day and
 * its icon) without joining it, the same way the server list does. Used for
 * the Youth Center SMP button on the title screen and the Server Info screen.
 *
 * The server's icon is its real logo, straight from the server. The last one
 * it sent is saved on this computer, so it shows right away next time, even
 * when the server can't be reached.
 *
 * Call {@link #update()} every tick while the answer is on screen. It asks
 * once, then again every {@link #REFRESH_MS}, and never more often than that,
 * so it's gentle on the server.
 */
public final class ServerStatus {

	/** The status of Youth Center SMP. */
	public static final ServerStatus FEATURED = new ServerStatus(YouthCenter.ADDRESS, "aeroFeaturedIcon");

	/** How often to ask again while the answer is on screen. */
	public static final long REFRESH_MS = 30000L;
	/** Give up on an answer after this long. */
	private static final long TIMEOUT_MS = 7000L;
	/** The Refresh button can't ask more often than this. */
	private static final long MIN_MANUAL_MS = 5000L;
	/** After the answer, wait this long at most for the server's icon. */
	private static final long ICON_WAIT_MS = 3000L;
	/** A server icon is 64x64 pixels, 4 bytes each (red, green, blue, alpha). */
	private static final int ICON_BYTES = 64 * 64 * 4;

	public enum State {
		/** Haven't asked yet, or still waiting for the first answer. */
		PINGING,
		/** The server answered. */
		ONLINE,
		/** No answer: the server is down or the address is wrong. */
		OFFLINE,
		/** The server said we're asking too often. */
		BUSY
	}

	private String address; // not final only so tests can point it at a test server
	private final String iconKey;
	private IServerQuery query;
	private long sentAt;
	private long answeredAt; // when this round's answer came; 0 = not yet
	private boolean iconComing, iconArrived;
	private long lastDone; // when the last answer (or failure) came; 0 = ask now
	private long lastUpdate; // when update() was last called
	private State state = State.PINGING;
	private int online = -1, max = -1;
	private long ping = -1L;
	private String motd = "";

	private final ResourceLocation iconLocation;
	private EaglerSkinTexture iconTexture;
	private byte[] iconBytes;
	private boolean iconLoaded; // the saved icon was looked for

	/**
	 * @param iconKey name to save the server's icon under on this computer,
	 *                or null to not save it
	 */
	public ServerStatus(String address, String iconKey) {
		this.address = address;
		this.iconKey = iconKey;
		this.iconLocation = new ResourceLocation("aeroclient:server/live_icon_" + Integer.toHexString(address.hashCode()));
	}

	/** Call every tick while the status is shown. */
	public void update() {
		long now = EagRuntime.steadyTimeMillis();
		boolean wasAway = this.lastUpdate != 0L && now - this.lastUpdate > 5000L;
		this.lastUpdate = now;
		if (wasAway && this.query != null) {
			// the screen was closed while waiting: that old question is stale, so ask again now
			stop();
			this.lastDone = 0L;
		}
		if (this.query == null) {
			if (this.lastDone == 0L || now - this.lastDone >= REFRESH_MS) {
				start(now);
			}
			return;
		}
		try {
			poll(now);
		} catch (Throwable t) {
			stop();
			finish(now, State.OFFLINE);
		}
	}

	/** Ask again right away (the Refresh button), unless we just asked. */
	public void refresh() {
		long now = EagRuntime.steadyTimeMillis();
		if (this.query == null && now - this.lastDone >= MIN_MANUAL_MS) {
			this.lastDone = 0L;
		}
	}

	/** Stop waiting for an answer (for example when connecting to the server). */
	public void stop() {
		if (this.query != null) {
			try {
				this.query.close();
			} catch (Throwable t) {
				// already closed
			}
			this.query = null;
			if (this.state == State.PINGING) {
				this.lastDone = 0L; // ask again next time it's shown
			}
		}
	}

	private void start(long now) {
		this.sentAt = now;
		this.answeredAt = 0L;
		this.iconComing = false;
		this.iconArrived = false;
		if (RateLimitTracker.isLockedOut(this.address)) {
			finish(now, State.BUSY);
			return;
		}
		try {
			this.query = ServerQueryDispatch.sendServerQuery(AddressResolver.resolveURI(this.address), "MOTD");
		} catch (Throwable t) {
			this.query = null;
		}
		if (this.query == null) {
			finish(now, State.OFFLINE);
		}
		// While asking again, the old numbers stay on screen instead of flashing "Pinging".
	}

	private void poll(long now) {
		IServerQuery q = this.query;
		q.update();
		EnumServerRateLimit limit = q.getRateLimit();
		if (limit != null && limit != EnumServerRateLimit.OK) {
			if (limit == EnumServerRateLimit.BLOCKED) {
				RateLimitTracker.registerBlock(this.address);
			} else if (limit == EnumServerRateLimit.LOCKED_OUT) {
				RateLimitTracker.registerLockOut(this.address);
			}
			stop();
			finish(now, State.BUSY);
			return;
		}
		QueryResponse answer = null;
		while (q.responsesAvailable() > 0) {
			QueryResponse pkt = q.getResponse();
			if (pkt != null && "motd".equalsIgnoreCase(pkt.responseType) && pkt.isResponseJSON()) {
				answer = pkt;
			}
		}
		if (answer != null && this.answeredAt == 0L) {
			JSONObject json = answer.getResponseJSON();
			read(json);
			this.ping = Math.max(0L, answer.clientTime - this.sentAt);
			this.iconComing = json.optBoolean("icon", false);
			if (!this.iconComing) {
				forgetIcon(); // the server has no icon (any more)
			}
			this.answeredAt = now;
			this.state = State.ONLINE; // show the numbers now; the icon may still be on its way
		}
		while (q.binaryResponsesAvailable() > 0) {
			byte[] icon = q.getBinaryResponse(); // the server's icon comes right after the answer
			if (offerIcon(icon)) {
				this.iconArrived = true;
			}
		}
		if (this.answeredAt != 0L) {
			if (!this.iconComing || this.iconArrived || !q.isOpen() || now - this.answeredAt > ICON_WAIT_MS) {
				stop();
				finish(now, State.ONLINE);
			}
		} else if ((!q.isOpen() && now - this.sentAt > 2000L) || now - this.sentAt > TIMEOUT_MS) {
			boolean limited = RateLimitTracker.isProbablyLockedOut(this.address);
			stop();
			finish(now, limited ? State.BUSY : State.OFFLINE);
		}
	}

	private void read(JSONObject json) {
		JSONArray lines = json.optJSONArray("motd");
		if (lines == null || lines.length() == 0) {
			this.motd = "";
		} else if (lines.length() == 1) {
			this.motd = lines.optString(0, "");
		} else {
			this.motd = lines.optString(0, "") + "\n" + lines.optString(1, "");
		}
		this.online = json.optInt("online", -1);
		this.max = json.optInt("max", -1);
	}

	private void finish(long now, State result) {
		this.state = result;
		this.lastDone = now;
	}

	// ---------------- the server's icon ----------------

	/**
	 * Takes a server icon (64x64, red/green/blue/alpha bytes), shows it and
	 * saves it on this computer. The server list also hands icons in here.
	 * Returns false if it wasn't a valid icon.
	 */
	public boolean offerIcon(byte[] icon) {
		if (icon == null || icon.length != ICON_BYTES) {
			return false;
		}
		this.iconLoaded = true;
		if (this.iconBytes != null && Arrays.equals(this.iconBytes, icon)) {
			return true; // same as before
		}
		showIcon(icon);
		if (this.iconKey != null) {
			try {
				EagRuntime.setStorage(this.iconKey, icon);
			} catch (Throwable t) {
				// couldn't save it: it still shows until the game closes
			}
		}
		return true;
	}

	/**
	 * The server's real icon, or null if it hasn't sent one yet (and none was
	 * saved from before). Call from the render thread.
	 */
	public ResourceLocation icon() {
		if (!this.iconLoaded) {
			this.iconLoaded = true;
			if (this.iconKey != null) {
				try {
					byte[] saved = EagRuntime.getStorage(this.iconKey);
					if (saved != null && saved.length == ICON_BYTES) {
						showIcon(saved);
					}
				} catch (Throwable t) {
					// nothing saved yet
				}
			}
		}
		return this.iconTexture != null ? this.iconLocation : null;
	}

	private void showIcon(byte[] icon) {
		this.iconBytes = icon.clone();
		int[] pixels = new int[64 * 64];
		for (int i = 0, j; i < pixels.length; ++i) { // same layout as the server list's icons
			j = i << 2;
			pixels[i] = (icon[j] & 0xFF) | ((icon[j + 1] & 0xFF) << 8) | ((icon[j + 2] & 0xFF) << 16)
					| ((icon[j + 3] & 0xFF) << 24);
		}
		if (this.iconTexture != null) {
			this.iconTexture.copyPixelsIn(pixels);
		} else {
			this.iconTexture = new EaglerSkinTexture(pixels, 64, 64);
			Minecraft.getMinecraft().getTextureManager().loadTexture(this.iconLocation, this.iconTexture);
		}
	}

	private void forgetIcon() {
		this.iconLoaded = true;
		if (this.iconTexture != null) {
			Minecraft.getMinecraft().getTextureManager().deleteTexture(this.iconLocation);
			this.iconTexture = null;
		}
		if (this.iconBytes != null && this.iconKey != null) {
			try {
				EagRuntime.setStorage(this.iconKey, null);
			} catch (Throwable t) {
				// nothing to remove
			}
		}
		this.iconBytes = null;
	}

	// ---------------- the answer ----------------

	public State state() {
		return this.state;
	}

	/** Players online, or -1 if unknown. */
	public int online() {
		return this.online;
	}

	/** The most players the server allows, or -1 if unknown. */
	public int max() {
		return this.max;
	}

	/** How long the answer took, in milliseconds, or -1 if unknown. */
	public long ping() {
		return this.ping;
	}

	/** The message of the day, up to two lines separated by '\n' (may have color codes). */
	public String motd() {
		return this.motd;
	}

	/** One line of the message of the day (0 or 1), or "" if there isn't one. */
	public String motdLine(int line) {
		String[] parts = this.motd.split("\n", -1);
		return line < parts.length ? parts[line].trim() : "";
	}

	/** For example "12/50 online", "Pinging...", "Offline". */
	public String summary() {
		switch (this.state) {
		case ONLINE:
			return this.max > 0 ? this.online + "/" + this.max + " online" : Math.max(0, this.online) + " online";
		case OFFLINE:
			return "Offline";
		case BUSY:
			return "Server busy";
		default:
			return "Pinging...";
		}
	}
}
