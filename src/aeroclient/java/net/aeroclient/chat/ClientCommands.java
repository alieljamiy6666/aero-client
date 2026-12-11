package net.aeroclient.chat;

import net.aeroclient.module.chat.ChatLoggerModule;
import net.aeroclient.module.chat.ClickableCoordinatesModule;

/**
 * A few commands that Aero Client handles itself instead of sending them to
 * the server. They start with "/aero" so they can't clash with server
 * commands.
 */
public final class ClientCommands {

	private ClientCommands() {
	}

	/** Returns true if this message was an Aero command (so it isn't sent). */
	public static boolean handle(String message) {
		if (message == null || !message.startsWith("/aero")) {
			return false;
		}
		String[] parts = message.trim().split("\\s+");
		switch (parts[0].toLowerCase()) {
		case "/aero-mark":
			return ClickableCoordinatesModule.markCommand(parts);
		case "/aerolog":
			return ChatLoggerModule.downloadCommand();
		default:
			return false;
		}
	}
}
