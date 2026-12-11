package net.aeroclient.module.chat;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import net.aeroclient.chat.ChatText;
import net.aeroclient.event.ChatReceiveEvent;
import net.aeroclient.event.WorldLoadEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.util.text.ChatType;
import net.minecraft.util.text.ITextComponent;

/**
 * Hides chat spam from players: the same message said again soon after,
 * someone sending lots of messages very fast, and messages that are mostly
 * symbols. Server messages are never hidden, and neither are yours.
 */
public class SpamFilterModule extends Module {

	private final BooleanSetting repeats = add(new BooleanSetting("Repeated Messages",
			"Hide a message a player already said in the last 60 seconds.", true));
	private final NumberSetting perPlayer = add(new NumberSetting("Max Per Player",
			"Most messages one player can show every 10 seconds (0 = no limit).", 5, 0, 20, 1));
	private final BooleanSetting symbols = add(new BooleanSetting("Symbol Spam",
			"Hide long messages that are mostly symbols.", true));

	private final Map<String, Long> recent = new HashMap<>();
	private final Map<String, ArrayDeque<Long>> rates = new HashMap<>();
	private String lastText;

	public SpamFilterModule() {
		super("Spam Filter", "Hides repeated messages, floods and symbol spam from players.", Category.CHAT, 0);
		listen(ChatReceiveEvent.class, e -> {
			if (!e.isCancelled() && e.getType() != ChatType.GAME_INFO && isSpam(e.getMessage())) {
				e.setCancelled(true);
			}
		});
		listen(WorldLoadEvent.class, e -> {
			this.recent.clear();
			this.rates.clear();
		});
	}

	private boolean isSpam(ITextComponent message) {
		String text = ChatText.plain(message);
		boolean consecutive = text.equals(this.lastText);
		this.lastText = text;
		String sender = ChatText.sender(message);
		if (sender == null || (this.mc.player != null && sender.equals(this.mc.player.getName()))) {
			return false;
		}
		long now = Minecraft.getSystemTime();
		if (this.symbols.isOn() && mostlySymbols(text, sender)) {
			return true;
		}
		if (this.repeats.isOn()) {
			Long seen = this.recent.get(text);
			// a repeat right after itself is left to Chat Stacking, if it's on
			if (seen != null && now - seen < 60000L && !(consecutive && ChatStackingModule.active())) {
				return true;
			}
			this.recent.put(text, now);
			if (this.recent.size() > 300) {
				for (Iterator<Long> it = this.recent.values().iterator(); it.hasNext();) {
					if (now - it.next() > 60000L) {
						it.remove();
					}
				}
			}
		}
		int max = this.perPlayer.getInt();
		if (max > 0) {
			ArrayDeque<Long> times = this.rates.computeIfAbsent(sender, k -> new ArrayDeque<>());
			while (!times.isEmpty() && now - times.peekFirst() > 10000L) {
				times.pollFirst();
			}
			if (times.size() >= max) {
				return true;
			}
			times.addLast(now);
		}
		return false;
	}

	/** Long messages where most characters (after the name) aren't letters, numbers or spaces. */
	private static boolean mostlySymbols(String text, String sender) {
		int start = text.indexOf(sender);
		String body = start >= 0 ? text.substring(start + sender.length()) : text;
		if (body.length() < 24) {
			return false;
		}
		int other = 0;
		for (int i = 0; i < body.length(); i++) {
			char c = body.charAt(i);
			if (!Character.isLetterOrDigit(c) && !Character.isWhitespace(c)) {
				other++;
			}
		}
		return other * 2 > body.length();
	}
}
