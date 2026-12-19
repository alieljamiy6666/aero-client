package net.aeroclient.social;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.lax1dude.eaglercraft.opengl.ImageData;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;

/**
 * Emoji in chats, drawn in this computer's own emoji style (Windows, Mac,
 * ChromeOS or Android look), because Minecraft's font has no emoji.
 *
 * Text is split into plain runs (drawn with the game's font) and emoji
 * (drawn as small pictures, made once by the browser and kept). Also has
 * the emoji for the picker.
 */
public final class Emoji {

	/** Emoji are drawn this many GUI pixels wide (the game's letters are 8 tall). */
	public static final int SIZE = 9;
	private static final int TEX = 32; // made at this size, drawn smaller

	private static final Map<String, ResourceLocation> textures = new HashMap<>();
	private static final Map<String, Boolean> missing = new HashMap<>();

	/** The picker's tabs: a name, the tab's icon emoji, and its emoji. */
	public static final String[] TAB_NAMES = { "Smileys", "People", "Animals", "Food", "Fun", "Things", "Symbols" };
	public static final String[][] TABS = {
			split("😀 😃 😄 😁 😆 😅 🤣 😂 🙂 🙃 😉 😊 😇 🥰 😍 🤩 😘 😋 😛 😜 🤪 😝 🤑 🤗 🤭 🤫 🤔 🤐 🤨 😐 😑 😶 😏 😒 🙄 😬 😌 😔 "
					+ "😪 🤤 😴 😷 🤒 🤕 🤢 🤮 🥵 🥶 🥴 😵 🤯 🤠 🥳 😎 🤓 🧐 😕 😟 🙁 😮 😯 😲 😳 🥺 😦 😧 😨 😰 😥 😢 😭 😱 😖 😣 😞 "
					+ "😓 😩 😫 🥱 😤 😡 😠 🤬 😈 👿 💀 ☠️ 💩 🤡 👻 👽 🤖 😺 😸 😹 😻 😼 🙈 🙉 🙊"),
			split("👋 🤚 🖐️ ✋ 🖖 👌 🤏 ✌️ 🤞 🤟 🤘 🤙 👈 👉 👆 👇 ☝️ 👍 👎 ✊ 👊 🤛 🤜 👏 🙌 👐 🤲 🤝 🙏 💪 🦾 🧠 👀 👁️ 👅 👄 "
					+ "👶 🧒 👦 👧 🧑 👱 👨 👩 🧓 👴 👵 🙋 🙇 🤦 🤷 🧑‍💻 🧑‍🎨 🧑‍🚀 🦸 🦹 🧙 🧚 🧛 🧜 🧝 🧞 🧟 🏃 🕺 💃 🧍"),
			split("🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🐔 🐧 🐦 🐤 🦆 🦅 🦉 🦇 🐺 🐗 🐴 🦄 🐝 🐛 🦋 🐌 🐞 🐜 🕷️ 🐢 🐍 "
					+ "🦎 🐙 🦑 🦀 🐡 🐠 🐟 🐬 🐳 🐋 🦈 🐊 🐅 🐘 🦒 🐪 🐄 🐖 🐑 🐐 🦌 🐕 🐈 🐓 🦃 🦜 🐇 🐁 🌵 🎄 🌲 🌳 🌴 🌱 🌿 🍀 🍁 "
					+ "🍄 🌷 🌹 🌻 🌼 🌸 🌍 🌙 ⭐ 🌟 ✨ ⚡ 🔥 🌈 ☀️ ⛅ ☁️ 🌧️ ⛈️ ❄️ ☃️ 🌊 💧"),
			split("🍏 🍎 🍐 🍊 🍋 🍌 🍉 🍇 🍓 🍒 🍑 🥭 🍍 🥥 🥝 🍅 🥑 🥦 🥕 🌽 🥔 🍠 🥐 🍞 🥖 🧀 🥚 🍳 🥞 🥓 🥩 🍗 🍖 🌭 🍔 🍟 "
					+ "🍕 🥪 🌮 🌯 🥗 🍝 🍜 🍣 🍱 🥟 🍤 🍙 🍚 🍦 🍧 🍨 🍩 🍪 🎂 🍰 🧁 🍫 🍬 🍭 🍮 🍯 🥛 ☕ 🍵 🧃 🥤 🧋"),
			split("⚽ 🏀 🏈 ⚾ 🎾 🏐 🏉 🎱 🏓 🏸 🥅 🏒 🏏 ⛳ 🏹 🎣 🥊 🥋 🛹 ⛸️ 🎿 🏂 🏆 🥇 🥈 🥉 🏅 🎖️ 🎮 🕹️ 🎲 🧩 ♟️ 🎯 🎳 🎰 "
					+ "🎨 🎬 🎤 🎧 🎼 🎹 🥁 🎷 🎺 🎸 🎻 🎉 🎊 🎈 🎁 🎀 🎃 🎄 🎆 🎇 🧨"),
			split("⛏️ 🗡️ ⚔️ 🛡️ 🏹 🪓 🔨 🧰 🪵 🧱 💎 🪙 💰 🔑 🗝️ 🚪 🛏️ 🧭 🗺️ 🏠 🏰 🏯 ⛺ 🌋 🗻 🚀 🛸 🚗 🚲 ⛵ ✈️ 🚁 📱 💻 ⌨️ 🖥️ "
					+ "🖱️ 💡 🔦 🕯️ 📚 📖 ✏️ 🖊️ 📝 📌 📎 ✂️ 📦 🔒 🔓 🔔 ⏰ ⌛ 📷 📺 📻 🧪 🧲 💣 🎒 👑 👓 🕶️ 🧢 👕 👟"),
			split("❤️ 🧡 💛 💚 💙 💜 🖤 🤍 🤎 💔 ❣️ 💕 💞 💓 💗 💖 💘 💝 💯 💢 💥 💫 💦 💨 💬 💭 💤 ✅ ❌ ❓ ❗ ‼️ ⁉️ ⚠️ 🚫 ⛔ "
					+ "🔞 ♻️ 🔴 🟠 🟡 🟢 🔵 🟣 ⚫ ⚪ 🟥 🟧 🟨 🟩 🟦 🟪 ⬛ ⬜ ➡️ ⬅️ ⬆️ ⬇️ 🔁 🔄 ➕ ➖ ✖️ ➗ 🆗 🆒 🆕 🆓 🔟") };

	private Emoji() {
	}

	private static String[] split(String s) {
		return s.trim().split(" +");
	}

	// ---------------- finding emoji in text ----------------

	private static boolean isEmojiBase(int cp) {
		return (cp >= 0x1F000 && cp <= 0x1FAFF) || (cp >= 0x2600 && cp <= 0x27BF) || (cp >= 0x2300 && cp <= 0x23FF)
				|| (cp >= 0x2B00 && cp <= 0x2BFF) || cp == 0x203C || cp == 0x2049 || (cp >= 0x2190 && cp <= 0x21FF)
				|| cp == 0x3030 || cp == 0x303D || cp == 0x3297 || cp == 0x3299 || (cp >= 0x2934 && cp <= 0x2935)
				|| cp == 0x2122 || cp == 0x2139 || (cp >= 0x24C2 && cp <= 0x24C2) || (cp >= 0x25AA && cp <= 0x25FE);
	}

	private static boolean isJoiner(int cp) {
		return cp == 0xFE0F || cp == 0xFE0E || cp == 0x20E3 || (cp >= 0x1F3FB && cp <= 0x1F3FF)
				|| (cp >= 0xE0020 && cp <= 0xE007F);
	}

	/** One piece of text: plain words, or one emoji. */
	public static final class Run {
		public final String text;
		public final boolean emoji;

		Run(String text, boolean emoji) {
			this.text = text;
			this.emoji = emoji;
		}
	}

	/** Splits text into plain runs and emoji (whole sequences like 👍🏽 or 🧑‍💻 stay together). */
	public static List<Run> runs(String s) {
		List<Run> out = new ArrayList<>();
		StringBuilder plain = new StringBuilder();
		int i = 0, n = s.length();
		while (i < n) {
			int cp = s.codePointAt(i);
			boolean regional = cp >= 0x1F1E6 && cp <= 0x1F1FF;
			if (isEmojiBase(cp) || regional) {
				int start = i;
				i += Character.charCount(cp);
				if (regional && i < n) { // a flag is two of these
					int cp2 = s.codePointAt(i);
					if (cp2 >= 0x1F1E6 && cp2 <= 0x1F1FF) {
						i += Character.charCount(cp2);
					}
				}
				while (i < n) {
					int c = s.codePointAt(i);
					if (isJoiner(c)) {
						i += Character.charCount(c);
					} else if (c == 0x200D && i + 1 < n) { // zero-width joiner: the next one joins this emoji
						i += 1;
						if (i < n) {
							i += Character.charCount(s.codePointAt(i));
						}
					} else {
						break;
					}
				}
				if (plain.length() > 0) {
					out.add(new Run(plain.toString(), false));
					plain.setLength(0);
				}
				out.add(new Run(s.substring(start, i), true));
			} else {
				plain.appendCodePoint(cp);
				i += Character.charCount(cp);
			}
		}
		if (plain.length() > 0) {
			out.add(new Run(plain.toString(), false));
		}
		return out;
	}

	public static boolean hasEmoji(String s) {
		for (int i = 0; i < s.length();) {
			int cp = s.codePointAt(i);
			if (isEmojiBase(cp) || (cp >= 0x1F1E6 && cp <= 0x1F1FF)) {
				return true;
			}
			i += Character.charCount(cp);
		}
		return false;
	}

	// ---------------- measuring and drawing ----------------

	public static int width(FontRenderer font, String s) {
		if (!hasEmoji(s)) {
			return font.getStringWidth(s);
		}
		int w = 0;
		for (Run r : runs(s)) {
			w += r.emoji ? SIZE + 1 : font.getStringWidth(r.text);
		}
		return w;
	}

	/** Draws text with emoji at (x, y); returns where it ends. */
	public static float draw(FontRenderer font, String s, float x, float y, int color) {
		if (!hasEmoji(s)) {
			font.drawString(s, x, y, color, false);
			return x + font.getStringWidth(s);
		}
		float alpha = ((color >>> 24) & 255) / 255.0F;
		if ((color & 0xFC000000) == 0) {
			alpha = 1.0F;
		}
		for (Run r : runs(s)) {
			if (r.emoji) {
				drawEmoji(r.text, x, y - 1, SIZE, alpha);
				x += SIZE + 1;
			} else {
				font.drawString(r.text, x, y, color, false);
				x += font.getStringWidth(r.text);
			}
		}
		return x;
	}

	/** Cuts text to fit a width (adding "..."), keeping emoji whole. */
	public static String trim(FontRenderer font, String s, int maxW) {
		if (width(font, s) <= maxW) {
			return s;
		}
		int dots = font.getStringWidth("...");
		StringBuilder out = new StringBuilder();
		int w = 0;
		for (Run r : runs(s)) {
			if (r.emoji) {
				if (w + SIZE + 1 + dots > maxW) {
					break;
				}
				out.append(r.text);
				w += SIZE + 1;
			} else {
				for (int i = 0; i < r.text.length(); i++) {
					int cw = font.getCharWidth(r.text.charAt(i));
					if (w + cw + dots > maxW) {
						return out.append("...").toString();
					}
					out.append(r.text.charAt(i));
					w += cw;
				}
			}
		}
		return out.append("...").toString();
	}

	/** Breaks text into lines that fit a width (at spaces when it can), keeping emoji whole. */
	public static List<String> wrap(FontRenderer font, String s, int maxW) {
		List<String> lines = new ArrayList<>();
		for (String para : s.split("\n", -1)) {
			if (!hasEmoji(para)) {
				lines.addAll(font.listFormattedStringToWidth(para, maxW));
				continue;
			}
			// word by word
			StringBuilder line = new StringBuilder();
			int lineW = 0;
			for (String word : para.split("(?<= )")) {
				int ww = width(font, word);
				if (lineW + ww > maxW && line.length() > 0) {
					lines.add(line.toString().replaceAll(" +$", ""));
					line.setLength(0);
					lineW = 0;
				}
				if (ww > maxW) { // a very long word: break it up
					for (Run r : runs(word)) {
						String[] parts = r.emoji ? new String[] { r.text } : r.text.split("");
						for (String part : parts) {
							int pw = r.emoji ? SIZE + 1 : font.getStringWidth(part);
							if (lineW + pw > maxW && line.length() > 0) {
								lines.add(line.toString());
								line.setLength(0);
								lineW = 0;
							}
							line.append(part);
							lineW += pw;
						}
					}
				} else {
					line.append(word);
					lineW += ww;
				}
			}
			lines.add(line.toString());
		}
		return lines;
	}

	/** Draws one emoji as a picture (size x size GUI pixels). */
	public static void drawEmoji(String e, float x, float y, float size, float alpha) {
		ResourceLocation loc = texture(e);
		if (loc == null) {
			return;
		}
		Minecraft.getMinecraft().getTextureManager().bindTexture(loc);
		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		GlStateManager.color(1.0F, 1.0F, 1.0F, alpha);
		GlStateManager.pushMatrix();
		GlStateManager.translate(x, y, 0.0F);
		float k = size / TEX;
		GlStateManager.scale(k, k, 1.0F);
		Gui.drawModalRectWithCustomSizedTexture(0, 0, 0, 0, TEX, TEX, TEX, TEX);
		GlStateManager.popMatrix();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
	}

	private static ResourceLocation texture(String e) {
		ResourceLocation loc = textures.get(e);
		if (loc != null || missing.containsKey(e)) {
			return loc;
		}
		if (textures.size() > 400) { // plenty; forget the old ones
			for (ResourceLocation old : textures.values()) {
				Minecraft.getMinecraft().getTextureManager().deleteTexture(old);
			}
			textures.clear();
		}
		int[] px = AeroExtras.emojiPixels(e, TEX);
		boolean empty = true;
		if (px != null) {
			for (int p : px) {
				if ((p >>> 24) > 8) {
					empty = false;
					break;
				}
			}
		}
		if (px == null || empty) {
			missing.put(e, Boolean.TRUE); // this computer has no picture for it
			return null;
		}
		DynamicTexture tex = new DynamicTexture(TEX, TEX);
		// the picture comes as ARGB, the game's textures want red and blue the other way round
		System.arraycopy(ImageData.swapRB(px), 0, tex.getTextureData(), 0, px.length);
		tex.updateDynamicTexture();
		loc = Minecraft.getMinecraft().getTextureManager().getDynamicTextureLocation("aero_emoji", tex);
		textures.put(e, loc);
		return loc;
	}
}
