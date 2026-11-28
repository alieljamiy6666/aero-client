package net.aeroclient.server;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ResourceLocation;

/**
 * Youth Center SMP, Aero Client's featured server: its name, address,
 * icon and games, in one place.
 *
 * Aero Client is for every Eaglercraft player and works on any server. This
 * one server is just pinned to the top of the server list and gets a quick
 * Join button on the title screen.
 */
public final class YouthCenter {

	public static final String NAME = "Youth Center SMP";
	/** The address players connect to. eagler.host servers use secure websockets (wss). */
	public static final String ADDRESS = "wss://YouthCenterSmp.eagler.host";
	/** The address without "wss://", for showing on screen. */
	public static final String DISPLAY_ADDRESS = "YouthCenterSmp.eagler.host";
	/** Shown until the server has sent its real icon at least once (or if it has none). */
	public static final ResourceLocation PLACEHOLDER_ICON = new ResourceLocation("aeroclient/server/yc_icon.png");

	/** One of the server's games, for the Server Info screen. */
	public static final class Game {
		public final String name;
		/** A few words shown on the game's card. */
		public final String tag;
		/** One sentence, shown when the mouse is over the card. */
		public final String description;
		public final ResourceLocation icon;

		Game(String id, String name, String tag, String description) {
			this.name = name;
			this.tag = tag;
			this.description = description;
			this.icon = new ResourceLocation("aeroclient/server/games/" + id + ".png");
		}
	}

	public static final List<Game> GAMES = Collections.unmodifiableList(Arrays.asList(
			new Game("parkour", "Parkour", "Solo or co-op",
					"Beat a stage to unlock the next one. Play alone or with a friend."),
			new Game("bedwars", "Bedwars", "Teams of 1 to 4",
					"Guard your bed, buy gear in the shop and break everyone else's bed."),
			new Game("kitpvp", "KitPvP", "Kits and duels",
					"Pick a kit and fight. There's a 1v1 duel arena too."),
			new Game("floor_is_lava", "Floor is Lava", "Last one standing",
					"Don't touch the lava! The last player still standing wins."),
			new Game("oneblock", "OneBlock", "Solo or friends",
					"Mine one magic block over and over to grow your own island."),
			new Game("pillars_of_fortune", "Pillars of Fortune", "Random items",
					"Everyone starts on a pillar and gets random items. Last one left wins.")));

	/** Shown under the games: how to pick one once you're in. */
	public static final String HOW_TO_PLAY = "Use the compass in your hotbar to pick a game.";

	private YouthCenter() {
	}

	/**
	 * A fresh server entry for Youth Center SMP. It's marked as a default
	 * entry, so it's never written into your saved server list, and as
	 * featured, so it can't be edited, deleted or moved.
	 */
	public static ServerData newServerData() {
		ServerData data = new ServerData(NAME, ADDRESS, false);
		data.isDefault = true;
		data.aeroFeatured = true;
		return data;
	}

	/**
	 * The server's icon: its real logo, as sent by the server (and saved from
	 * last time), or a placeholder if it has never been reached.
	 */
	public static ResourceLocation icon() {
		ResourceLocation real = ServerStatus.FEATURED.icon();
		return real != null ? real : PLACEHOLDER_ICON;
	}

	/** True if this server entry is the pinned Youth Center SMP one. */
	public static boolean isFeatured(ServerData data) {
		return data != null && data.aeroFeatured;
	}

	/**
	 * True if an address points at Youth Center SMP, however it was typed
	 * (with or without "wss://", a trailing slash, the port, or capitals).
	 */
	public static boolean isAddress(String address) {
		if (address == null) {
			return false;
		}
		String a = address.trim().toLowerCase();
		if (a.startsWith("wss://")) {
			a = a.substring(6);
		} else if (a.startsWith("ws://")) {
			a = a.substring(5);
		}
		int slash = a.indexOf('/');
		if (slash != -1) {
			a = a.substring(0, slash);
		}
		if (a.endsWith(":443") || a.endsWith(":80")) {
			a = a.substring(0, a.lastIndexOf(':'));
		}
		return a.equals("youthcentersmp.eagler.host");
	}

	/** True while you're playing on Youth Center SMP. */
	public static boolean isPlayingHere(Minecraft mc) {
		ServerData data = mc.getCurrentServerData();
		return data != null && mc.world != null && isAddress(data.serverIP);
	}

	/** Connects to Youth Center SMP. If you leave or get kicked, you come back to {@code parent}. */
	public static void join(Minecraft mc, GuiScreen parent) {
		ServerStatus.FEATURED.stop(); // its ping isn't needed while connecting
		mc.displayGuiScreen(new GuiConnecting(parent, mc, newServerData()));
	}
}
