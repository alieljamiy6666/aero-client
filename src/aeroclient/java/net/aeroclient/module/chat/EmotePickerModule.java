package net.aeroclient.module.chat;

import java.util.Locale;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiTextField;

/**
 * Symbols and text faces for chat: click the smiley at the end of the chat
 * box to pick one, or type a code like :shrug: or :heart: and it's swapped in
 * when you send the message.
 */
public class EmotePickerModule extends Module {

	private static EmotePickerModule instance;

	/** Single symbols, shown in a grid. */
	private static final String[][] SYMBOLS = { { ":heart:", "\u2764" }, { ":star:", "\u2605" },
			{ ":smile:", "\u263a" }, { ":sad:", "\u2639" }, { ":check:", "\u2714" }, { ":x:", "\u2716" },
			{ ":arrow:", "\u279c" }, { ":music:", "\u266a" }, { ":sun:", "\u2600" }, { ":snow:", "\u2744" },
			{ ":skull:", "\u2620" }, { ":swords:", "\u2694" }, { ":flower:", "\u273f" }, { ":diamond:", "\u2666" },
			{ ":spade:", "\u2660" }, { ":club:", "\u2663" } };

	/** Text faces, shown in a list. */
	private static final String[][] FACES = { { ":shrug:", "\u00af\\_(\u30c4)_/\u00af" },
			{ ":tableflip:", "(\u256f\u00b0\u25a1\u00b0)\u256f\ufe35 \u253b\u2501\u253b" },
			{ ":unflip:", "\u252c\u2500\u252c \u30ce( \u309c-\u309c\u30ce)" }, { ":cool:", "(\u2310\u25a0_\u25a0)" },
			{ ":wave:", "(^_^)/" }, { ":hug:", "(\u3063\u25d4\u25e1\u25d4)\u3063" }, { ":yay:", "\\(^o^)/" },
			{ ":meh:", "(-_-)" } };

	private static final int CELL = 24, FACE_W = 100, FACE_H = 14, COLS = 8, PAD = 5;

	private final BooleanSetting codes = add(new BooleanSetting("Emote Codes",
			"Swap codes like :shrug: for the emote when you send a message.", true));

	private static boolean open;

	public EmotePickerModule() {
		super("Emote Picker", "Symbols and text faces for chat, from a picker or :codes:.", Category.CHAT, 0);
		instance = this;
		enabledByDefault();
	}

	private static boolean on() {
		return instance != null && instance.isEnabled();
	}

	@Override
	protected void onDisable() {
		open = false;
	}

	/** Chat was opened: the picker starts closed. */
	public static void onChatOpened() {
		open = false;
	}

	/** Space on the right of the chat box taken by the picker's button. */
	public static int buttonSpace() {
		return on() ? 14 : 0;
	}

	/** Swaps :codes: for emotes in a message about to be sent (not in most commands, like /login). */
	public static String replaceCodes(String message) {
		if (!on() || !instance.codes.isOn() || message.indexOf(':') < 0) {
			return message;
		}
		if (message.startsWith("/")) {
			String cmd = message.split(" ", 2)[0].toLowerCase(Locale.ROOT);
			if (!(cmd.equals("/msg") || cmd.equals("/tell") || cmd.equals("/w") || cmd.equals("/r")
					|| cmd.equals("/reply") || cmd.equals("/m") || cmd.equals("/whisper") || cmd.equals("/me")
					|| cmd.equals("/pm"))) {
				return message;
			}
		}
		String out = message;
		for (String[] e : SYMBOLS) {
			out = out.replace(e[0], e[1]);
		}
		for (String[] e : FACES) {
			out = out.replace(e[0], e[1]);
		}
		return out.length() > 256 ? message : out;
	}

	private static int panelW() {
		return Math.max(COLS * CELL, FACE_W * 2) + PAD * 2;
	}

	private static int panelH() {
		int rows = (SYMBOLS.length + COLS - 1) / COLS;
		int faceRows = (FACES.length + 1) / 2;
		return PAD + rows * CELL + 4 + faceRows * FACE_H + PAD;
	}

	/** Draws the smiley button and, when open, the picker. */
	public static void draw(FontRenderer font, int screenW, int screenH, int mouseX, int mouseY) {
		if (!on()) {
			return;
		}
		int bx = screenW - 13, by = screenH - 13;
		boolean hover = mouseX >= bx && mouseX < bx + 11 && mouseY >= by && mouseY < by + 11;
		RenderUtil.roundedRect(bx, by, 11, 11, 3.0F, open ? Theme.withAlpha(Theme.accent, 0.9F)
				: hover ? 0x60FFFFFF : 0x30FFFFFF);
		font.drawString("\u263a", bx + 2.5F, by + 2, 0xFFFFFFFF, false);
		if (!open) {
			return;
		}
		int w = panelW(), h = panelH();
		int x = screenW - w - 2, y = screenH - 16 - h;
		RenderUtil.roundedRect(x, y, w, h, 5.0F, 0xF0141922);
		RenderUtil.roundedRectEdge(x, y, w, h, 5.0F, 0x30FFFFFF);
		String tip = null;
		for (int i = 0; i < SYMBOLS.length; i++) {
			int cx = x + PAD + (i % COLS) * CELL, cy = y + PAD + (i / COLS) * CELL;
			boolean in = mouseX >= cx && mouseX < cx + CELL && mouseY >= cy && mouseY < cy + CELL;
			if (in) {
				RenderUtil.roundedRect(cx, cy, CELL, CELL, 3.0F, 0x30FFFFFF);
				tip = SYMBOLS[i][0];
			}
			String s = SYMBOLS[i][1];
			font.drawString(s, cx + (CELL - font.getStringWidth(s)) / 2.0F, cy + (CELL - 8) / 2.0F, 0xFFFFFFFF, false);
		}
		int fy = y + PAD + ((SYMBOLS.length + COLS - 1) / COLS) * CELL + 4;
		for (int i = 0; i < FACES.length; i++) {
			int cx = x + PAD + (i % 2) * FACE_W, cy = fy + (i / 2) * FACE_H;
			boolean in = mouseX >= cx && mouseX < cx + FACE_W - 2 && mouseY >= cy && mouseY < cy + FACE_H;
			if (in) {
				RenderUtil.roundedRect(cx, cy, FACE_W - 2, FACE_H, 3.0F, 0x30FFFFFF);
				tip = FACES[i][0];
			}
			// long faces are drawn a little smaller so they fit their box
			int fw = font.getStringWidth(FACES[i][1]);
			float k = Math.min(1.0F, (FACE_W - 8) / (float) Math.max(1, fw));
			GlStateManager.pushMatrix();
			GlStateManager.translate(cx + 3, cy + (FACE_H - 8 * k) / 2.0F, 0.0F);
			GlStateManager.scale(k, k, 1.0F);
			font.drawString(FACES[i][1], 0, 0, 0xFFE5E7EB, false);
			GlStateManager.popMatrix();
		}
		if (tip != null && instance.codes.isOn()) {
			int tw = font.getStringWidth(tip);
			RenderUtil.roundedRect(x + w - tw - 8, y - 13, tw + 6, 11, 3.0F, 0xE0141922);
			font.drawString(tip, x + w - tw - 5, y - 11, 0xFF8B95A5, false);
		}
	}

	/** A click in chat. Returns true if the picker used it. */
	public static boolean mouseClicked(GuiTextField field, int screenW, int screenH, int mouseX, int mouseY) {
		if (!on()) {
			return false;
		}
		int bx = screenW - 13, by = screenH - 13;
		if (mouseX >= bx && mouseX < bx + 11 && mouseY >= by && mouseY < by + 11) {
			open = !open;
			return true;
		}
		if (!open) {
			return false;
		}
		int w = panelW(), h = panelH();
		int x = screenW - w - 2, y = screenH - 16 - h;
		if (mouseX < x || mouseX >= x + w || mouseY < y || mouseY >= y + h) {
			open = false;
			return false;
		}
		for (int i = 0; i < SYMBOLS.length; i++) {
			int cx = x + PAD + (i % COLS) * CELL, cy = y + PAD + (i / COLS) * CELL;
			if (mouseX >= cx && mouseX < cx + CELL && mouseY >= cy && mouseY < cy + CELL) {
				field.writeText(SYMBOLS[i][1]);
				return true;
			}
		}
		int fy = y + PAD + ((SYMBOLS.length + COLS - 1) / COLS) * CELL + 4;
		for (int i = 0; i < FACES.length; i++) {
			int cx = x + PAD + (i % 2) * FACE_W, cy = fy + (i / 2) * FACE_H;
			if (mouseX >= cx && mouseX < cx + FACE_W - 2 && mouseY >= cy && mouseY < cy + FACE_H) {
				field.writeText(FACES[i][1]);
				return true;
			}
		}
		return true; // a click on the panel's background
	}

	/** True while the picker is open (Escape closes it first). */
	public static boolean closeIfOpen() {
		if (on() && open) {
			open = false;
			return true;
		}
		return false;
	}
}
