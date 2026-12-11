package net.aeroclient.module.chat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.aeroclient.chat.ChatText;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.theme.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;

/**
 * Search old chat messages: press Ctrl+F while chat is open and type. Chat
 * then shows only the messages with that text (the whole history Better Chat
 * keeps). Ctrl+F or Escape ends the search and brings back what you were
 * typing.
 */
public class ChatSearchModule extends Module {

	private static ChatSearchModule instance;

	private static final int KEY_F = 33, KEY_ESCAPE = 1, KEY_ENTER = 28, KEY_NUMPAD_ENTER = 156, KEY_PAGE_UP = 201,
			KEY_PAGE_DOWN = 209;

	private static boolean searching;
	private static String query = "";
	private static String draft = "";
	private static int labelWidth;

	private static final List<ChatLine> found = new ArrayList<>();
	private static String foundQuery;
	private static int foundFrom = -1;
	private static ChatLine foundNewest;
	private static int foundMessages;

	public ChatSearchModule() {
		super("Chat Search", "Press Ctrl+F in chat to search old messages.", Category.CHAT, 0);
		instance = this;
		enabledByDefault();
	}

	private static boolean on() {
		return instance != null && instance.isEnabled();
	}

	@Override
	protected void onDisable() {
		searching = false;
		query = "";
	}

	/** Chat was opened: start without a search. */
	public static void onChatOpened() {
		searching = false;
		query = "";
	}

	/**
	 * A key was pressed in chat. Returns true if Chat Search used it (so chat
	 * doesn't).
	 */
	public static boolean keyTyped(GuiTextField field, char c, int key) {
		if (!on()) {
			return false;
		}
		Minecraft mc = Minecraft.getMinecraft();
		if (key == KEY_F && GuiScreen.isCtrlKeyDown()) {
			if (searching) {
				stop(field);
			} else {
				searching = true;
				draft = field.getText();
				field.setText("");
				query = "";
				mc.ingameGUI.getChatGUI().resetScroll();
			}
			return true;
		}
		if (!searching) {
			return false;
		}
		if (key == KEY_ESCAPE) {
			stop(field);
			return true;
		}
		if (key == KEY_PAGE_UP || key == KEY_PAGE_DOWN) {
			return false; // scrolling still works
		}
		if (key == KEY_ENTER || key == KEY_NUMPAD_ENTER) {
			return true; // nothing to send while searching
		}
		field.textboxKeyTyped(c, key);
		if (!field.getText().equals(query)) {
			query = field.getText();
			mc.ingameGUI.getChatGUI().resetScroll();
		}
		return true;
	}

	private static void stop(GuiTextField field) {
		searching = false;
		query = "";
		field.setText(draft);
		field.setCursorPositionEnd();
		Minecraft.getMinecraft().ingameGUI.getChatGUI().resetScroll();
	}

	/** True while the chat box is a search box. */
	public static boolean isSearching() {
		return on() && searching;
	}

	/** How far right the chat input starts (room for the "Search" label). */
	public static int inputOffset(FontRenderer font) {
		if (!isSearching()) {
			return 0;
		}
		labelWidth = font.getStringWidth("Search") + 10;
		return labelWidth;
	}

	/**
	 * The chat lines to show: all of them, or while searching only the lines
	 * of messages that contain the search text.
	 */
	public static List<ChatLine> filter(List<ChatLine> drawn, boolean chatOpen) {
		if (!chatOpen || !isSearching() || query.isEmpty()) {
			return drawn;
		}
		ChatLine newest = drawn.isEmpty() ? null : drawn.get(0);
		if (!query.equals(foundQuery) || drawn.size() != foundFrom || newest != foundNewest) {
			foundQuery = query;
			foundFrom = drawn.size();
			foundNewest = newest;
			found.clear();
			foundMessages = 0;
			String q = query.toLowerCase(Locale.ROOT);
			Object lastSource = null;
			boolean lastMatched = false;
			for (ChatLine line : drawn) {
				Object source = line.aeroSource != null ? line.aeroSource : line.getChatComponent();
				if (source != lastSource) {
					lastSource = source;
					String text = line.aeroSource != null ? ChatText.plain(line.aeroSource)
							: ChatText.plain(line.getChatComponent());
					lastMatched = text.toLowerCase(Locale.ROOT).contains(q);
					if (lastMatched) {
						foundMessages++;
					}
				}
				if (lastMatched) {
					found.add(line);
				}
			}
		}
		return found;
	}

	/** Draws the "Search" label and the number of results on the chat input bar. */
	public static void drawBar(FontRenderer font, int screenW, int screenH, String typed) {
		if (!on()) {
			return;
		}
		int y = screenH - 12;
		if (isSearching()) {
			RenderUtil.roundedRect(3, screenH - 13.5F, labelWidth - 4, 10, 3.0F, Theme.withAlpha(Theme.accent, 0.85F));
			font.drawStringWithShadow("Search", 6, y, 0xFFFFFFFF);
			String result = query.isEmpty() ? "Type to search chat. Esc to stop."
					: foundMessages == 0 ? "Nothing found" : foundMessages == 1 ? "1 message" : foundMessages + " messages";
			int x = query.isEmpty() ? labelWidth + 2 : screenW - 6 - font.getStringWidth(result);
			font.drawStringWithShadow(result, x, y, query.isEmpty() ? 0xFF8B95A5 : 0xFFB8C2D0);
		} else if (typed.isEmpty()) {
			String hint = "Ctrl+F: search chat";
			font.drawStringWithShadow(hint, screenW - 6 - font.getStringWidth(hint), y, 0xFF6B7280);
		}
	}
}
