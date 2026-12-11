package net.aeroclient.module.chat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.aeroclient.chat.ChatText;
import net.aeroclient.event.ChatReceiveEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.ModeSetting;
import net.aeroclient.module.setting.StringSetting;
import net.minecraft.util.text.ChatType;
import net.minecraft.util.text.ITextComponent;

/**
 * Hides chat messages with words you don't want to see, or covers just those
 * words with stars. Only changes your own chat.
 */
public class ChatFilterModule extends Module {

	private final StringSetting words = add(new StringSetting("Words",
			"Words to filter, separated by commas (not case-sensitive).", "", 300));
	private final ModeSetting action = add(new ModeSetting("Action", "Hide the whole message, or cover the words with ***.",
			"Censor Words", "Censor Words", "Hide Message"));

	private String compiledFrom;
	private Pattern pattern;

	public ChatFilterModule() {
		super("Chat Filter", "Hides messages with words you choose, or stars them out.", Category.CHAT, 0);
		listen(ChatReceiveEvent.class, e -> {
			if (e.isCancelled() || e.getType() == ChatType.GAME_INFO) {
				return;
			}
			Pattern p = pattern();
			if (p == null || !p.matcher(ChatText.plain(e.getMessage())).find()) {
				return;
			}
			if ("Hide Message".equals(this.action.get())) {
				e.setCancelled(true);
			} else {
				e.setMessage(censor(e.getMessage(), p));
			}
		});
	}

	/** The words as one pattern; rebuilt only when the list changes. */
	private Pattern pattern() {
		String w = this.words.get();
		if (!w.equals(this.compiledFrom)) {
			this.compiledFrom = w;
			List<String> parts = new ArrayList<>();
			for (String s : w.split(",")) {
				s = s.trim();
				if (!s.isEmpty()) {
					parts.add(Pattern.quote(s.toLowerCase(Locale.ROOT)));
				}
			}
			this.pattern = parts.isEmpty() ? null
					: Pattern.compile("(?i)(?<![\\p{L}\\p{N}])(" + String.join("|", parts) + ")(?![\\p{L}\\p{N}])");
		}
		return this.pattern;
	}

	private static ITextComponent censor(ITextComponent message, Pattern p) {
		return ChatText.rebuild(message, (text, style, out) -> {
			Matcher m = p.matcher(text);
			if (!m.find()) {
				out.add(ChatText.piece(text, style));
				return false;
			}
			StringBuilder sb = new StringBuilder();
			int last = 0;
			do {
				sb.append(text, last, m.start());
				for (int i = m.start(); i < m.end(); i++) {
					sb.append(Character.isWhitespace(text.charAt(i)) ? ' ' : '*');
				}
				last = m.end();
			} while (m.find());
			sb.append(text.substring(last));
			out.add(ChatText.piece(sb.toString(), style));
			return true;
		});
	}
}
