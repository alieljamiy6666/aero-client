package net.aeroclient.chat;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;

/**
 * Helpers the chat modules share: reading a message as plain text, finding
 * who sent it, and rebuilding a message piece by piece (to censor a word or
 * make coordinates clickable) without losing any piece's own colors.
 */
public final class ChatText {

	/** "&lt;Name&gt; message", the vanilla chat format, after any timestamps. */
	private static final Pattern ANGLE = Pattern.compile("^(?:[^A-Za-z0-9_<\\s]{1,3} )?<([A-Za-z0-9_]{1,16})> "); // may start with a friend star
	private static final Pattern WORDS = Pattern.compile("[A-Za-z0-9_]{1,16}");

	private ChatText() {
	}

	/** The message as plain text, without colors or formatting codes. */
	public static String plain(ITextComponent message) {
		String s = TextFormatting.getTextWithoutFormattingCodes(message.getUnformattedText());
		return s == null ? "" : s;
	}

	/** True if a player with exactly this name is online (in the Tab list). */
	public static boolean isOnline(String name) {
		NetHandlerPlayClient c = Minecraft.getMinecraft().getConnection();
		return c != null && name != null && c.getPlayerInfo(name) != null;
	}

	/**
	 * The name of the player who sent this chat message, or null for server
	 * messages. Works with vanilla chat ("&lt;Name&gt; hi"), and with server
	 * formats like "[Rank] Name: hi" or "Name » hi" when Name is online.
	 */
	public static String sender(ITextComponent message) {
		if (message instanceof TextComponentTranslation) {
			TextComponentTranslation t = (TextComponentTranslation) message;
			String key = t.getKey();
			if ("chat.type.text".equals(key) || "chat.type.emote".equals(key)) {
				Object[] args = t.getFormatArgs();
				if (args.length > 0) {
					String n = args[0] instanceof ITextComponent ? ((ITextComponent) args[0]).getUnformattedText()
							: String.valueOf(args[0]);
					n = TextFormatting.getTextWithoutFormattingCodes(n);
					return n != null && WORDS.matcher(n).matches() ? n : null;
				}
			}
		}
		String text = plain(message);
		Matcher m = ANGLE.matcher(text);
		if (m.find()) {
			return m.group(1);
		}
		// the name is just before the first ":", "»" or ">" near the start
		int end = -1;
		for (int i = 0, n = Math.min(text.length(), 64); i < n; i++) {
			char c = text.charAt(i);
			if (c == ':' || c == '»' || c == '>') {
				end = i;
				break;
			}
		}
		if (end <= 0) {
			return null;
		}
		Matcher w = WORDS.matcher(text.substring(0, end));
		String found = null;
		while (w.find()) {
			if (isOnline(w.group())) {
				found = w.group(); // the last online name before the separator (after any rank)
			}
		}
		return found;
	}

	/** Makes one piece of text with its own copy of a style. */
	public static ITextComponent piece(String text, Style style) {
		TextComponentString s = new TextComponentString(text);
		s.setStyle(style);
		return s;
	}

	/** Turns one piece of a message into new pieces. */
	public interface PieceMapper {
		/**
		 * Adds the replacement for this piece to out. Returns true if it changed
		 * anything.
		 */
		boolean map(String text, Style style, List<ITextComponent> out);
	}

	/**
	 * Rebuilds a message piece by piece. Every piece keeps its own colors and
	 * click actions. Returns the original message if nothing changed.
	 */
	public static ITextComponent rebuild(ITextComponent message, PieceMapper mapper) {
		List<ITextComponent> out = new ArrayList<>();
		boolean changed = false;
		for (ITextComponent part : message) {
			String t = part.getUnformattedComponentText();
			if (t.isEmpty()) {
				continue;
			}
			changed |= mapper.map(t, part.getStyle().createDeepCopy(), out);
		}
		if (!changed) {
			return message;
		}
		ITextComponent root = new TextComponentString("");
		for (ITextComponent c : out) {
			root.appendSibling(c);
		}
		return root;
	}
}
