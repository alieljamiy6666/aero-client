package net.aeroclient.access;

import net.aeroclient.toast.Toasts;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.minecraft.client.Minecraft;
import net.minecraft.util.text.TextFormatting;

/**
 * Read Chat Aloud: says chat messages with a voice that's on this computer. Only offline voices are used, so what
 * people write is never sent anywhere to be spoken. If this computer has no offline voice, it says so once.
 */
public final class ReadAloud {

	private static boolean warned;

	private ReadAloud() {
	}

	/** A message in the game's chat (servers, worlds). */
	public static void chat(String plain) {
		AccessibilityModule m = AccessibilityModule.get();
		if (m == null || !m.readAloud()) {
			return;
		}
		String text = TextFormatting.getTextWithoutFormattingCodes(plain);
		if (text == null || text.trim().isEmpty()) {
			return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		String me = mc.player != null ? mc.player.getName() : "";
		boolean mention = !me.isEmpty() && text.toLowerCase().contains(me.toLowerCase());
		boolean whisper = text.contains("whispers to you") || text.contains("-> me]") || text.contains("-> you]");
		if (m.onlyMentions() && !mention && !whisper) {
			return;
		}
		// "<Steve> hi" reads as "Steve says hi"
		if (text.startsWith("<") && text.indexOf('>') > 1) {
			int e = text.indexOf('>');
			text = text.substring(1, e) + " says " + text.substring(e + 1).trim();
		}
		say(text, m);
	}

	/** A message from an Aero friend or the party. */
	public static void friend(String from, String text) {
		AccessibilityModule m = AccessibilityModule.get();
		if (m == null || !m.readAloud() || !m.readFriends() || text == null || text.startsWith("[Game] ")) {
			return;
		}
		say(from + " says " + text, m);
	}

	private static void say(String text, AccessibilityModule m) {
		if (text.length() > 220) {
			text = text.substring(0, 220);
		}
		String r = AeroExtras.speak(text, m.rate());
		if (("online-only".equals(r) || "none".equals(r)) && !warned) {
			warned = true;
			Toasts.info("Can't read chat aloud here", "online-only".equals(r)
					? "This computer has no offline voice, and chat is never sent online to be read."
					: "This browser can't speak.");
		}
	}

	public static void stop() {
		AeroExtras.speechStop();
	}
}
