package net.aeroclient.module.hud;

import java.util.List;

import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.TextHudModule;
import net.aeroclient.module.setting.BooleanSetting;
import net.lax1dude.eaglercraft.sp.SingleplayerServerController;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.network.NetHandlerPlayClient;

/**
 * Shows which server you're on (its name from your server list, or its
 * address) and how many players are online. In singleplayer it says so.
 */
public class ServerInfoModule extends TextHudModule {

	private final BooleanSetting showAddress = add(new BooleanSetting("Show Address",
			"Show the server's address instead of the name from your server list.", false));
	private final BooleanSetting showPlayers = add(
			new BooleanSetting("Show Players", "Show how many players are online.", true));

	private static ServerInfoModule instance;
	private int shownPlayers = -1;
	private String playersText = "";

	public ServerInfoModule() {
		super("Server Info", "Shows the server name and how many players are online (in singleplayer, the TPS).", 0, Anchor.TOP_RIGHT, 0.008F,
				0.065F);
		instance = this;
	}

	/**
	 * True while this module shows the singleplayer TPS. The game's own small
	 * TPS text in the top-right corner is hidden then, because it would sit
	 * right under this box.
	 */
	public static boolean replacesTpsText() {
		return instance != null && instance.isEnabled() && instance.mc.getCurrentServerData() == null
				&& SingleplayerServerController.isWorldRunning();
	}

	/** "20/20" from the singleplayer server, or "-" if it hasn't said lately. */
	private static String tpsText() {
		List<String> lines = SingleplayerServerController.getTPS();
		if (lines == null || lines.isEmpty() || SingleplayerServerController.getTPSAge() > 20000L) {
			return "-";
		}
		String first = lines.get(0);
		return first.startsWith("TPS: ") ? first.substring(5) : first;
	}

	@Override
	protected long refreshInterval() {
		return 500L;
	}

	private String serverText() {
		if (isPreview()) {
			return this.showAddress.isOn() ? "play.example.net" : "Example Server";
		}
		ServerData data = this.mc.getCurrentServerData();
		if (data == null && net.aeroclient.world.HostWorld.inFriendsWorld()) {
			return net.aeroclient.world.HostWorld.friendsWorldHost() + "'s world";
		}
		if (data == null) {
			return net.aeroclient.world.HostWorld.isHosting() ? "Hosting your world" : "Singleplayer";
		}
		String text = this.showAddress.isOn() ? data.serverIP : data.serverName;
		return text == null || text.isEmpty() ? (data.serverIP == null ? "-" : data.serverIP) : text;
	}

	private int playerCount() {
		if (isPreview()) {
			return 8;
		}
		NetHandlerPlayClient connection = this.mc.getConnection();
		return connection == null ? 0 : connection.getPlayerInfoMap().size();
	}

	@Override
	protected void refresh() {
		setLine(0, "Server: ", serverText());
		if (!isPreview() && replacesTpsText()) {
			// singleplayer: you're the only player, so the server's speed is more useful
			setLine(1, "TPS: ", tpsText());
			setLineCount(2);
		} else if (this.showPlayers.isOn()) {
			int players = playerCount();
			if (players != this.shownPlayers) {
				this.shownPlayers = players;
				this.playersText = Integer.toString(players);
			}
			setLine(1, "Players: ", this.playersText);
			setLineCount(2);
		} else {
			setLineCount(1);
		}
	}
}
