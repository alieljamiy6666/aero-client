package net.aeroclient.toast;

import java.util.ArrayList;
import java.util.List;

import net.aeroclient.gui.clickgui.ClickGuiScreen;
import net.aeroclient.gui.clickgui.PixelIcons;
import net.aeroclient.module.Module;
import net.aeroclient.module.misc.NotificationsModule;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.init.SoundEvents;

/**
 * Small rounded pop-ups that slide in from a corner of the screen, like
 * "Fullbright: ON" or "Screenshot saved". They show over the game and over
 * menus, stack up (at most {@link #MAX_VISIBLE} at a time) and slide away by
 * themselves after a few seconds.
 *
 * Anything can show one:
 * <pre>
 * Toasts.success("Saved", "Your HUD layout is saved.");
 * Toasts.error("Something went wrong", "Try again.");
 * </pre>
 * The Notifications module decides which corner they use and whether module
 * toggles show up. Errors always show, even with Notifications off, because
 * they're important.
 */
public final class Toasts {

	public enum Kind {
		INFO, SUCCESS, WARNING, ERROR, MODULE_ON, MODULE_OFF
	}

	public static final int MAX_VISIBLE = 4;
	private static final long SLIDE_MS = 260L;
	private static final long SHORT_MS = 2200L, NORMAL_MS = 3500L, LONG_MS = 6000L;
	private static final float MARGIN = 6.0F, GAP = 4.0F, MIN_W = 120.0F, MAX_TEXT_W = 190.0F;
	private static final int YELLOW = 0xFFFACC15;

	private static final class Toast {
		Kind kind;
		String key; // toasts with the same key replace each other instead of stacking
		String title;
		List<String> lines;
		long shownAt;
		long duration;
		float y = Float.NaN; // where it's drawn now (slides smoothly to its spot in the stack)
		float width, height;

		long leaveAt() {
			return this.shownAt + SLIDE_MS + this.duration;
		}
	}

	private static final List<Toast> toasts = new ArrayList<>(); // newest first
	private static long lastFrame = 0L;

	private Toasts() {
	}

	// ---------------- showing toasts ----------------

	/** Something happened, for example "Screenshot saved". */
	public static void success(String title, String text) {
		if (NotificationsModule.showsGeneral()) {
			show(Kind.SUCCESS, null, title, text, NORMAL_MS);
		}
	}

	/** Good to know, no action needed. */
	public static void info(String title, String text) {
		if (NotificationsModule.showsGeneral()) {
			show(Kind.INFO, null, title, text, NORMAL_MS);
		}
	}

	/** Worth a look, for example two keys that clash. */
	public static void warning(String title, String text) {
		if (NotificationsModule.showsGeneral()) {
			show(Kind.WARNING, null, title, text, LONG_MS);
		}
	}

	/** Something went wrong. Always shown, even with Notifications turned off. */
	public static void error(String title, String text) {
		show(Kind.ERROR, null, title, text, LONG_MS);
	}

	/**
	 * A module was turned on or off with its key. Pressing the key again
	 * updates the same toast instead of stacking a new one. Not shown while
	 * the Aero menu is open, because its switches already show the change.
	 */
	public static void moduleToggled(Module module) {
		Minecraft mc = Minecraft.getMinecraft();
		if (!NotificationsModule.showsModuleToggles() || mc.currentScreen instanceof ClickGuiScreen) {
			return;
		}
		boolean on = module.isEnabled();
		show(on ? Kind.MODULE_ON : Kind.MODULE_OFF, "module:" + module.getName(), module.getName(),
				on ? "Turned on" : "Turned off", SHORT_MS);
	}

	/**
	 * Shows a toast. If one with the same {@code key} is still on screen, it's
	 * updated in place (and stays a little longer) instead.
	 */
	public static void show(Kind kind, String key, String title, String text, long durationMs) {
		long now = Minecraft.getSystemTime();
		Toast t = null;
		if (key != null) {
			for (Toast existing : toasts) {
				if (key.equals(existing.key)) {
					t = existing;
					break;
				}
			}
		}
		boolean isNew = t == null;
		if (isNew) {
			t = new Toast();
			t.key = key;
			t.shownAt = now;
			toasts.add(0, t);
		} else if (now - t.shownAt > SLIDE_MS) {
			t.shownAt = now - SLIDE_MS; // already in (or sliding out): keep it in place, no new slide
		}
		t.kind = kind;
		t.title = title == null ? "" : title;
		t.duration = durationMs;
		layout(t, text);
		// too many: the oldest ones leave early
		int visible = 0;
		for (Toast other : toasts) {
			if (now < other.leaveAt()) {
				if (++visible > MAX_VISIBLE) {
					other.duration = Math.max(0L, now - other.shownAt - SLIDE_MS);
				}
			}
		}
		if (isNew && NotificationsModule.playsSound()) {
			try {
				Minecraft.getMinecraft().getSoundHandler()
						.playSound(PositionedSoundRecord.getMasterRecord(SoundEvents.UI_TOAST_IN, 1.0F));
			} catch (Throwable e) {
				// no sound: the toast still shows
			}
		}
	}

	/** Removes every toast right away (for tests and screenshots). */
	public static void clear() {
		toasts.clear();
	}

	private static void layout(Toast t, String text) {
		FontRenderer font = Minecraft.getMinecraft().fontRendererObj;
		t.lines = new ArrayList<>();
		if (text != null && !text.isEmpty()) {
			List<String> wrapped = font.listFormattedStringToWidth(text, (int) MAX_TEXT_W);
			for (int i = 0; i < wrapped.size() && i < 3; i++) {
				t.lines.add(wrapped.get(i));
			}
		}
		float textW = font.getStringWidth(t.title);
		for (String line : t.lines) {
			textW = Math.max(textW, font.getStringWidth(line));
		}
		t.width = Math.max(MIN_W, Math.min(MAX_TEXT_W, textW) + 36.0F);
		t.height = t.lines.isEmpty() ? 22.0F : 17.0F + t.lines.size() * 10.0F + 3.0F;
	}

	// ---------------- drawing ----------------

	/** Called every frame, after the game and any menu are drawn. */
	public static void render(int screenW, int screenH) {
		long now = Minecraft.getSystemTime();
		float dt = lastFrame == 0L ? 0.0F : Math.min(0.1F, (now - lastFrame) / 1000.0F);
		lastFrame = now;
		if (toasts.isEmpty()) {
			return;
		}
		for (int i = toasts.size() - 1; i >= 0; i--) {
			if (now >= toasts.get(i).leaveAt() + SLIDE_MS) {
				toasts.remove(i);
			}
		}
		Minecraft mc = Minecraft.getMinecraft();
		if (toasts.isEmpty() || (mc.gameSettings.hideGUI && mc.currentScreen == null)) {
			return; // F1 hides them in game (they still time out)
		}
		String corner = NotificationsModule.corner();
		boolean right = corner.endsWith("Right");
		boolean bottom = corner.startsWith("Bottom");

		GlStateManager.pushMatrix();
		GlStateManager.translate(0.0F, 0.0F, 400.0F); // above everything else
		GlStateManager.disableDepth();
		try {
			float stack = MARGIN;
			if (bottom && mc.world != null && mc.currentScreen == null) {
				float widest = 0.0F;
				for (Toast t : toasts) {
					widest = Math.max(widest, t.width);
				}
				if (widest + MARGIN > screenW / 2.0F - 92.0F) {
					stack += 24.0F; // narrow screens: stay above the hotbar
				}
			}
			for (Toast t : toasts) {
				float target = bottom ? screenH - stack - t.height : stack;
				if (Float.isNaN(t.y)) {
					t.y = target;
				} else {
					t.y += (target - t.y) * Math.min(1.0F, dt * 14.0F);
				}
				float in = Animation.easeOut(Animation.clamp01((now - t.shownAt) / (float) SLIDE_MS));
				float out = Animation.clamp01((now - t.leaveAt()) / (float) SLIDE_MS);
				float shown = in * (1.0F - out * out);
				float slide = (1.0F - shown) * (t.width + MARGIN + 4.0F);
				float x = right ? screenW - MARGIN - t.width + slide : MARGIN - slide;
				draw(mc.fontRendererObj, t, x, t.y, shown, now);
				stack += (t.height + GAP) * shown; // leaving toasts give their space back smoothly
			}
		} finally {
			GlStateManager.enableDepth();
			GlStateManager.popMatrix();
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		}
	}

	private static void draw(FontRenderer font, Toast t, float x, float y, float alpha, long now) {
		if (alpha <= 0.01F) {
			return;
		}
		float w = t.width, h = t.height;
		int color = kindColor(t.kind);
		RenderUtil.shadow(x, y + 1.0F, w, h, 8.0F, 6.0F, Theme.withAlpha(0xFF000000, 0.45F * alpha));
		RenderUtil.roundedRect(x, y, w, h, 8.0F, Theme.withAlpha(Theme.mix(0xFF2B3646, color, 0.35F), alpha));
		RenderUtil.roundedRectGradient(x + 1.0F, y + 1.0F, w - 2.0F, h - 2.0F, 7.0F,
				Theme.withAlpha(0xFF1A2230, 0.97F * alpha), Theme.withAlpha(0xFF111720, 0.97F * alpha));

		// the icon on the left
		float iconX = x + 13.0F, iconY = y + (t.lines.isEmpty() ? h / 2.0F : 11.0F);
		drawIcon(t.kind, iconX, iconY, color, alpha);

		// the text
		float tx = x + 26.0F;
		int maxW = (int) (w - 32.0F);
		float titleY = t.lines.isEmpty() ? y + (h - 8.0F) / 2.0F : y + 6.0F;
		TextUtil.drawTrimmed(font, t.title, tx, titleY, maxW, Theme.withAlpha(0xFFFFFFFF, alpha));
		for (int i = 0; i < t.lines.size(); i++) {
			TextUtil.drawTrimmed(font, t.lines.get(i), tx, y + 17.0F + i * 10.0F, maxW,
					Theme.withAlpha(Theme.textFaded, alpha));
		}

		// a thin bar along the bottom that shrinks as time runs out
		float left = 1.0F - Animation.clamp01((now - t.shownAt - SLIDE_MS) / (float) Math.max(1L, t.duration));
		if (left > 0.0F && left < 1.0F) {
			float barW = (w - 16.0F) * left;
			RenderUtil.roundedRect(x + 8.0F, y + h - 2.5F, barW, 1.5F, 0.75F, Theme.withAlpha(color, 0.55F * alpha));
		}
	}

	private static void drawIcon(Kind kind, float cx, float cy, int color, float alpha) {
		if (kind == Kind.MODULE_ON || kind == Kind.MODULE_OFF) { // a little on/off switch
			boolean on = kind == Kind.MODULE_ON;
			RenderUtil.pill(cx - 7.0F, cy - 4.0F, 14.0F, 8.0F, Theme.withAlpha(on ? Theme.accent : 0xFF3B4555, alpha));
			RenderUtil.circle(on ? cx + 3.0F : cx - 3.0F, cy, 3.0F, Theme.withAlpha(0xFFF8FAFC, alpha));
			return;
		}
		RenderUtil.circle(cx, cy, 7.0F, Theme.withAlpha(color, alpha));
		int ink = Theme.withAlpha(0xFF0E1116, alpha);
		switch (kind) {
		case SUCCESS:
			PixelIcons.CHECK.drawCentered(cx, cy, 1.0F, ink);
			break;
		case INFO:
			PixelIcons.INFO.drawCentered(cx, cy, 1.0F, ink);
			break;
		default: // warning and error: an exclamation mark
			RenderUtil.rect(cx - 0.5F, cy - 4.0F, cx + 1.5F, cy + 1.0F, ink);
			RenderUtil.rect(cx - 0.5F, cy + 2.0F, cx + 1.5F, cy + 4.0F, ink);
			break;
		}
	}

	private static int kindColor(Kind kind) {
		switch (kind) {
		case SUCCESS:
			return Theme.success;
		case WARNING:
			return YELLOW;
		case ERROR:
			return Theme.danger;
		case MODULE_OFF:
			return 0xFF6B7280;
		default:
			return Theme.accent;
		}
	}
}
