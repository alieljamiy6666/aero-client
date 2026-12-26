package net.aeroclient.module.chat;

import java.util.Locale;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.toast.Toasts;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;

/**
 * Lets a server show Aero players a pop-up instead of a plain chat line. The server sends a normal message that starts
 * with a tag:
 *
 * <pre>
 * [Popup] Bedwars starting! | Get to your island
 * [Popup!] Lava is rising | Climb up!       (a warning)
 * [Popup+] You won! | +50 coins             (good news)
 * </pre>
 *
 * The part before "|" is the title, the rest is the text (both optional colors are removed). Players without Aero
 * just see the message in chat, so it works for everyone. Only messages that start with the tag count, so a player
 * typing "[Popup]" in chat (their message starts with their name) can't make one. At most one new pop-up a second.
 * Skript example: {@code send "[Popup] Bedwars starting! | Get ready" to all players}.
 */
public class ServerPopupsModule extends Module {

	private static ServerPopupsModule instance;
	private static final int MAX_TITLE = 60, MAX_TEXT = 140;

	private final BooleanSetting keepInChat = add(new BooleanSetting("Keep in Chat",
			"Also show the message in chat, like players without Aero see it.", false));

	private long lastAt;
	private int shown;
	private String last = "";

	public ServerPopupsModule() {
		super("Server Pop-ups", "Servers can show you pop-ups (messages that start with [Popup]).", Category.CHAT, 0);
		instance = this;
		enabledByDefault();
	}

	/** Called for each chat message before it's shown: true if it became a pop-up and should stay out of chat. */
	public static boolean handle(ITextComponent message) {
		ServerPopupsModule m = instance;
		if (m == null || !m.isEnabled() || message == null) {
			return false;
		}
		String raw = TextFormatting.getTextWithoutFormattingCodes(message.getUnformattedText());
		if (raw == null) {
			return false;
		}
		raw = raw.trim();
		Toasts.Kind kind;
		String rest;
		String lower = raw.toLowerCase(Locale.ROOT);
		if (lower.startsWith("[popup!]")) {
			kind = Toasts.Kind.WARNING;
			rest = raw.substring(8);
		} else if (lower.startsWith("[popup+]")) {
			kind = Toasts.Kind.SUCCESS;
			rest = raw.substring(8);
		} else if (lower.startsWith("[popup]")) {
			kind = Toasts.Kind.INFO;
			rest = raw.substring(7);
		} else {
			return false;
		}
		rest = rest.trim();
		if (rest.isEmpty()) {
			return !m.keepInChat.isOn();
		}
		int bar = rest.indexOf('|');
		String title = (bar >= 0 ? rest.substring(0, bar) : rest).trim();
		String text = bar >= 0 ? rest.substring(bar + 1).trim() : "";
		if (title.isEmpty()) {
			title = "Server";
		}
		title = cut(title, MAX_TITLE);
		text = cut(text, MAX_TEXT);
		// at most one new pop-up a second (the same one again just stays up)
		long now = System.currentTimeMillis();
		String key = title + "|" + text;
		if (now - m.lastAt < 1000L && !key.equals(m.last)) {
			return !m.keepInChat.isOn(); // (too many at once: the rest are skipped)
		}
		m.lastAt = now;
		m.last = key;
		m.shown++;
		Toasts.show(kind, "server-popup:" + key, title, text, 5000L);
		return !m.keepInChat.isOn();
	}

	private static String cut(String s, int max) {
		return s.length() <= max ? s : s.substring(0, max - 3).trim() + "...";
	}

	/** Self-test: how many pop-ups have been shown. */
	public static int shownCount() {
		return instance == null ? 0 : instance.shown;
	}

	/** Self-test: forget the one-a-second wait. */
	public static void testReset() {
		if (instance != null) {
			instance.lastAt = 0L;
		}
	}
}
