package net.aeroclient.module.cosmetics;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

import net.aeroclient.account.AeroAccount;
import net.aeroclient.account.AeroHttp;
import net.aeroclient.cosmetics.Capes;
import net.aeroclient.event.ServerJoinEvent;
import net.aeroclient.event.TickEvent;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.lax1dude.eaglercraft.crypto.SHA256Digest;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Aero+: Aero players on the same multiplayer server see each other's Aero
 * cape, hat and wings, and a small blue Aero badge next to each other's name.
 *
 * It needs an Aero account. While you're on a multiplayer server, the game
 * sends one small request a minute to the Aero server with a scrambled code
 * for the server's address (never the address), your in-game name and the
 * cosmetics you're wearing, and gets back the other Aero players there.
 * It's on by default, but does nothing without an Aero account or in
 * singleplayer. Turn off "Share My Look" to stay hidden (you still see others). Only
 * built-in cosmetics are shared, never your own cape picture. Players who
 * don't use Aero Client see nothing different.
 */
public class AeroPlusModule extends Module {

	private static AeroPlusModule instance;
	private static final long FIRST_MS = 3000L, EVERY_MS = 60000L, RETRY_MS = 180000L;
	private static final int MAX_PLAYERS = 200;

	private final BooleanSetting share = add(new BooleanSetting("Share My Look",
			"Let other Aero players on the same server see your cape, hat, wings and badge.", true));
	private final BooleanSetting showCosmetics = add(new BooleanSetting("Show Their Cosmetics",
			"Show other Aero players' capes, hats and wings.", true));
	private final BooleanSetting showBadge = add(new BooleanSetting("Show Aero Badge",
			"Show a small blue badge next to the names of Aero players.", true));

	/** The others' looks, by in-game name (lower case). */
	private final Map<String, Look> others = new HashMap<>();
	private String serverKey = null;
	private long nextAt = 0L;
	private boolean waiting = false;
	private static boolean badgeNext = false;

	private static final class Look {
		final String cape, hat, wings;

		Look(String cape, String hat, String wings) {
			this.cape = cape;
			this.hat = hat;
			this.wings = wings;
		}
	}

	public AeroPlusModule() {
		super("Aero+", "Aero players on the same server see each other's cosmetics and an Aero badge.",
				Category.COSMETICS, 0);
		enabledByDefault(); // it does nothing until you log in to an Aero account and join a server
		instance = this;
		this.share.onChange(v -> this.nextAt = System.currentTimeMillis() + 500L); // tell the server soon
		listen(ServerJoinEvent.class, e -> joined());
		listen(TickEvent.class, e -> tick());
	}

	@Override
	protected void onDisable() {
		if (this.serverKey != null && AeroAccount.isLoggedIn()) {
			send(false); // tell the server we're gone, so we don't show up for 3 more minutes
		}
		this.others.clear();
		this.serverKey = null;
	}

	private void joined() {
		this.others.clear();
		this.serverKey = null;
		this.nextAt = System.currentTimeMillis() + FIRST_MS;
	}

	/** A scrambled code for the server's address, so the Aero server never learns which server you play on. */
	static String hash(String address) {
		byte[] in = ("aero+" + address.trim().toLowerCase()).getBytes(StandardCharsets.UTF_8);
		SHA256Digest d = new SHA256Digest();
		d.update(in, 0, in.length);
		byte[] out = new byte[32];
		d.doFinal(out, 0);
		StringBuilder sb = new StringBuilder(64);
		for (byte b : out) {
			sb.append(Character.forDigit((b >> 4) & 15, 16)).append(Character.forDigit(b & 15, 16));
		}
		return sb.toString();
	}

	private String currentServer() {
		Minecraft mc = this.mc;
		if (mc.world == null || mc.player == null) {
			return null;
		}
		ServerData data = mc.getCurrentServerData(); // only set while you're on a multiplayer server
		return data == null || data.serverIP == null || data.serverIP.isEmpty() ? null : hash(data.serverIP);
	}

	private void tick() {
		String server = currentServer();
		if (server == null || !AeroAccount.isLoggedIn()) {
			if (!this.others.isEmpty()) {
				this.others.clear();
			}
			this.serverKey = null;
			return;
		}
		if (!server.equals(this.serverKey)) {
			this.serverKey = server;
			this.others.clear();
			this.nextAt = Math.min(this.nextAt, System.currentTimeMillis() + FIRST_MS);
		}
		if (!this.waiting && System.currentTimeMillis() >= this.nextAt) {
			send(this.share.isOn());
		}
	}

	private void send(boolean sharing) {
		String server = this.serverKey;
		if (server == null || this.mc.player == null) {
			return;
		}
		JSONObject body = new JSONObject();
		body.put("server", server);
		body.put("name", this.mc.player.getName());
		body.put("share", sharing);
		if (sharing) {
			String cape = CosmeticsModule.active() ? CosmeticsModule.selectedId() : null;
			body.put("cape", cape != null && Capes.isBuiltIn(cape) ? cape : JSONObject.NULL);
			String hat = HatsModule.current(), wings = WingsModule.current();
			body.put("hat", hat == null ? JSONObject.NULL : hat);
			body.put("wings", wings == null ? JSONObject.NULL : wings);
		}
		this.waiting = true;
		this.nextAt = System.currentTimeMillis() + EVERY_MS;
		AeroHttp.request("/api/presence", body, AeroAccount.getToken(), (status, json) -> {
			this.waiting = false;
			if (status != 200) {
				this.nextAt = System.currentTimeMillis() + RETRY_MS; // server busy or offline: try again later
				return;
			}
			if (!server.equals(this.serverKey)) {
				return; // we moved to another server while waiting
			}
			this.others.clear();
			JSONArray players = json.optJSONArray("players");
			for (int i = 0; players != null && i < players.length() && i < MAX_PLAYERS; i++) {
				JSONObject p = players.optJSONObject(i);
				if (p == null) {
					continue;
				}
				String name = p.optString("name", "");
				if (name.isEmpty() || name.length() > 16) {
					continue;
				}
				String cape = p.optString("cape", null), hat = p.optString("hat", null),
						wings = p.optString("wings", null);
				this.others.put(name.toLowerCase(), new Look(Capes.isBuiltIn(cape) ? cape : null,
						known(hat, HatsModule.HATS), known(wings, WingsModule.WINGS)));
			}
			AeroClientLog.found(this.others.size());
		});
	}

	private static String known(String name, String[] list) {
		if (name == null) {
			return null;
		}
		for (String s : list) {
			if (s.equals(name)) {
				return s;
			}
		}
		return null; // a cosmetic this version doesn't have
	}

	private static Look lookOf(Entity e) {
		if (instance == null || !instance.isEnabled() || !(e instanceof EntityPlayer) || instance.others.isEmpty()) {
			return null;
		}
		return instance.others.get(e.getName().toLowerCase());
	}

	private static Look cosmeticsOf(Entity e) {
		return instance != null && instance.showCosmetics.isOn() ? lookOf(e) : null;
	}

	/** The built-in cape another Aero player is wearing, or null. */
	public static String capeOf(Entity player) {
		Look l = cosmeticsOf(player);
		return l == null ? null : l.cape;
	}

	/** The hat another Aero player is wearing, or null. */
	public static String hatOf(Entity player) {
		Look l = cosmeticsOf(player);
		return l == null ? null : l.hat;
	}

	/** The wings another Aero player is wearing, or null. */
	public static String wingsOf(Entity player) {
		Look l = cosmeticsOf(player);
		return l == null ? null : l.wings;
	}

	/** How many other Aero players are on this server right now. */
	public static int othersHere() {
		return instance == null || !instance.isEnabled() ? 0 : instance.others.size();
	}

	/**
	 * Called just before a name tag is drawn: the next name tag gets the Aero
	 * badge if it's this Aero player's name (not the score line under it).
	 */
	public static void beforeNameTag(Entity e, String text) {
		badgeNext = instance != null && instance.showBadge.isOn() && lookOf(e) != null && text != null
				&& text.contains(e.getName());
	}

	/** True if the name tag being drawn gets the Aero badge. */
	public static boolean badgeNext() {
		return badgeNext;
	}

	/** Draws the badge to the left of a name tag box that starts at left (if this name tag gets one). */
	public static void drawBadge(FontRenderer font, float left, float top) {
		if (!badgeNext) {
			return;
		}
		badgeNext = false;
		RenderUtil.roundedRect(left - 11.0F, top, 10.0F, 10.0F, 3.0F, 0xFF3B82F6);
		font.drawString("A", (int) (left - 8.5F), (int) (top + 1.0F), 0xFFFFFFFF, false);
	}

	/** Forgets a badge that wasn't drawn (so it can't land on the wrong name tag). */
	public static void afterNameTag() {
		badgeNext = false;
	}

	/** Log lines for testing. */
	private static final class AeroClientLog {
		private static int last = -1;

		static void found(int n) {
			if (n != last) {
				last = n;
				net.aeroclient.AeroClient.LOGGER.info("Aero+: " + n + " other Aero player(s) on this server");
			}
		}
	}
}
