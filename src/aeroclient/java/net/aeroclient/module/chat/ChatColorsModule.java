package net.aeroclient.module.chat;

import net.aeroclient.chat.ChatText;
import net.aeroclient.event.ChatReceiveEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.ModeSetting;
import net.minecraft.util.text.ChatType;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;

/**
 * Colors for chat text that has no color of its own: the text of plain
 * messages, and the names of players who send messages, with your own name
 * in a different color. Anything the server colored (ranks, prefixes,
 * announcements) keeps its colors.
 */
public class ChatColorsModule extends Module {

	private static final String[] COLORS = { "Normal", "White", "Gray", "Aqua", "Blue", "Green", "Yellow", "Gold",
			"Light Purple", "Red" };

	private final ModeSetting text = add(new ModeSetting("Text", "Color for message text with no color of its own.",
			"Normal", COLORS));
	private final ModeSetting names = add(new ModeSetting("Names", "Color for the names of players who send messages.",
			"Aqua", COLORS));
	private final ModeSetting yourName = add(new ModeSetting("Your Name", "Color for your own name in chat.",
			"Gold", COLORS));

	public ChatColorsModule() {
		super("Chat Colors", "Colors for player names and uncolored chat text.", Category.CHAT, 0);
		listen(ChatReceiveEvent.class, e -> {
			if (!e.isCancelled() && e.getType() != ChatType.GAME_INFO) {
				e.setMessage(recolor(e.getMessage()));
			}
		});
	}

	private static TextFormatting color(String name) {
		switch (name) {
		case "White":
			return TextFormatting.WHITE;
		case "Gray":
			return TextFormatting.GRAY;
		case "Aqua":
			return TextFormatting.AQUA;
		case "Blue":
			return TextFormatting.BLUE;
		case "Green":
			return TextFormatting.GREEN;
		case "Yellow":
			return TextFormatting.YELLOW;
		case "Gold":
			return TextFormatting.GOLD;
		case "Light Purple":
			return TextFormatting.LIGHT_PURPLE;
		case "Red":
			return TextFormatting.RED;
		default:
			return null;
		}
	}

	private ITextComponent recolor(ITextComponent message) {
		TextFormatting textColor = color(this.text.get());
		// the sender's name is recolored only where it has no color of its own
		String sender = ChatText.sender(message);
		String nameText = sender;
		boolean mine = sender != null && this.mc.player != null && sender.equals(this.mc.player.getName());
		TextFormatting nameColor = color(mine ? this.yourName.get() : this.names.get());
		if (textColor == null && (nameText == null || nameColor == null)) {
			return message;
		}
		boolean[] nameDone = { false };
		return ChatText.rebuild(message, (t, style, out) -> {
			if (style.getColor() != null || t.indexOf('§') >= 0) {
				out.add(ChatText.piece(t, style)); // the server colored this piece
				return false;
			}
			if (!nameDone[0] && nameColor != null && t.equals(nameText)) {
				nameDone[0] = true;
				out.add(ChatText.piece(t, style.setColor(nameColor)));
				return true;
			}
			if (textColor != null) {
				out.add(ChatText.piece(t, style.setColor(textColor)));
				return true;
			}
			out.add(ChatText.piece(t, style));
			return false;
		});
	}
}
