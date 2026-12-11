package net.aeroclient.server;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;

/**
 * Remembers the last server you joined, so Auto Reconnect and Quick Rejoin
 * can connect to it again (Minecraft forgets it as soon as you leave).
 */
public final class Servers {

	private static ServerData last;

	private Servers() {
	}

	/** Called when you join a server (null for singleplayer). */
	public static void remember(ServerData data) {
		last = data; // Minecraft drops its own reference when you leave, so this one stays valid
	}

	/** The last server you were on, or null. */
	public static ServerData last() {
		return last;
	}

	/** Connects to a server, with the server list as the screen to go back to. */
	public static void connect(Minecraft mc, ServerData data) {
		mc.displayGuiScreen(new GuiConnecting(new GuiMultiplayer(new GuiMainMenu()), mc, data));
	}

	/** Leaves the server you're on and joins it again straight away. */
	public static boolean rejoin(Minecraft mc) {
		ServerData data = last;
		if (data == null || mc.world == null || mc.isIntegratedServerRunning()) {
			return false;
		}
		mc.world.sendQuittingDisconnectingPacket();
		mc.loadWorld(null);
		connect(mc, data);
		return true;
	}
}
