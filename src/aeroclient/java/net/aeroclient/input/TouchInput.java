package net.aeroclient.input;

import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiEditSign;

/**
 * Phones and tablets. Every frame this reads the touches since last time and sends them on: while playing, to the
 * touch buttons ({@link TouchControls}); in menus, as mouse clicks. In menus a quick tap clicks, dragging up and down
 * scrolls, dragging sideways drags (sliders), and holding still for half a second is a right-click. Text typed on the
 * phone keyboard goes into the game, and the keyboard opens by itself when a text box is in use.
 *
 * Touch mode turns on with the first touch (or right away on phones) and off again when a real mouse is clicked.
 */
public final class TouchInput {

	private static final int PENDING = 0, DRAG = 1, SCROLL = 2, DONE = 3, PINCH = 4;

	private static boolean started, supported;
	private static boolean touchMode;
	/** Self-test: act as if this were a touch screen. */
	public static boolean testMode;

	// the menu gesture (one finger, plus a second one for pinching)
	private static int primary = -1, second = -1;
	private static int mode;
	private static int x0, y0, lastX, lastY, secondX, secondY;
	private static long downAt;
	private static float scrollLeft;
	private static float pinchDist;

	/** The screen last frame: when a new one opens, the pretend mouse moves away (no stray highlight or item tooltip). */
	private static GuiScreen lastScreen;

	// text boxes
	private static GuiTextField focusedField;
	private static GuiScreen focusedScreen;
	private static final StringBuilder rects = new StringBuilder();
	private static int lastWant = -1;
	private static String lastRects = "";

	private TouchInput() {
	}

	/** Self-test: from now on, act as a touch screen (in touch mode). */
	public static void testStart() {
		testMode = true;
		started = false;
	}

	/** True while touches are how you play (the touch buttons show). */
	public static boolean touchMode() {
		return touchMode;
	}

	public static boolean supported() {
		return supported;
	}

	/** Every frame, before drawing. */
	public static void frame() {
		Minecraft mc = Minecraft.getMinecraft();
		if (!started) {
			started = true;
			supported = testMode || AeroExtras.touchDevice();
			if (supported) {
				AeroExtras.touchStart();
				if (testMode || AeroExtras.touchPrimary() || AeroExtras.likelyMobile()) {
					setTouchMode(true); // a phone or tablet: touch from the start
				}
				net.aeroclient.AeroClient.LOGGER.info("Touch screen found" + (touchMode ? ": touch controls on" : ""));
			}
		}
		if (!supported) {
			return;
		}
		// a real mouse click (the browser tells us) means the mouse is back
		if (touchMode && !AeroExtras.touchModeOn() && !testMode) {
			setTouchMode(false);
		}
		String events = AeroExtras.touchPoll();
		if (events != null && !events.isEmpty()) {
			int start = 0;
			while (start < events.length()) {
				int end = events.indexOf(';', start);
				if (end < 0) {
					end = events.length();
				}
				handle(events, start, end, mc);
				start = end + 1;
			}
		}
		if (touchMode) {
			if (mc.currentScreen != lastScreen) {
				lastScreen = mc.currentScreen;
				if (lastScreen != null && primary < 0 && !(lastScreen instanceof TouchDirect)) {
					mouse(-100, -100, 0, 0);
				}
			}
			if (mc.currentScreen != null || mc.player == null) {
				menuUpdate(mc);
			}
			TouchControls.frame(mc);
		}
		// the phone keyboard
		String typed = AeroExtras.phoneKeyPoll();
		if (typed != null) {
			for (int i = 0; i < typed.length(); i++) {
				char c = typed.charAt(i);
				if (c == '\b') {
					AeroExtras.touchKey(14, (char) 8);
				} else if (c == '\n' || c == '\r') {
					AeroExtras.touchKey(28, (char) 13);
				} else if (c == 27) { // the phone's back button: like Esc
					AeroExtras.touchKey(1, (char) 0);
				} else if (c >= ' ') {
					AeroExtras.touchKey(0, c);
				}
			}
		}
		int want = touchMode && wantsKeyboard(mc) ? 1 : 0;
		TouchControls.addRects(mc);
		String r = rects.toString();
		rects.setLength(0);
		if (want != lastWant || !r.equals(lastRects)) {
			AeroExtras.phoneKeyboard(want, r);
			lastWant = want;
			lastRects = r;
		}
	}

	private static void setTouchMode(boolean on) {
		touchMode = on;
		AeroExtras.touchMode(on);
		if (!on) {
			TouchControls.releaseAll(Minecraft.getMinecraft());
		}
	}

	private static void handle(String events, int start, int end, Minecraft mc) {
		int[] v = new int[4];
		int n = 0, num = 0;
		boolean neg = false, any = false;
		for (int i = start; i <= end && n < 4; i++) {
			char c = i < end ? events.charAt(i) : ' ';
			if (c == '-') {
				neg = true;
			} else if (c >= '0' && c <= '9') {
				num = num * 10 + (c - '0');
				any = true;
			} else if (any) {
				v[n++] = neg ? -num : num;
				num = 0;
				neg = false;
				any = false;
			}
		}
		if (n < 4) {
			return;
		}
		if (!touchMode) {
			setTouchMode(true);
		}
		int type = v[0], id = v[1], x = v[2], y = v[3];
		if (mc.currentScreen != null || mc.player == null) {
			if (TouchControls.owns(id)) { // a finger from before a menu opened: just let go of it
				TouchControls.touch(mc, 3, id, x, y);
				return;
			}
			menuTouch(mc, type, id, x, y);
		} else {
			if (id == primary || id == second) { // a finger from a menu that just closed: ignore it
				if (type >= 2) {
					if (id == primary) {
						primary = -1;
					} else {
						second = -1;
					}
				}
				return;
			}
			TouchControls.touch(mc, type, id, x, y);
		}
	}

	// ---------------- menus ----------------

	private static float guiScale(Minecraft mc) {
		return Math.max(1.0F, mc.displayWidth / (float) Math.max(1, mc.scaledResolution.getScaledWidth()));
	}

	private static void mouse(int x, int y, int button, int type) {
		AeroExtras.touchMouse(x, y, button, type, 0.0F);
	}

	private static void menuTouch(Minecraft mc, int type, int id, int x, int y) {
		GuiScreen s = mc.currentScreen;
		boolean direct = s instanceof TouchDirect;
		float slop = Math.max(8.0F, mc.displayHeight / 70.0F);
		switch (type) {
		case 0: // a finger down
			if (primary < 0 && TouchControls.closeHit(x / guiScale(mc), y / guiScale(mc))) {
				primary = id; // the X in the corner: close the screen (this finger does nothing else)
				mode = DONE;
				TouchControls.closeScreen(mc);
				break;
			}
			if (primary < 0) {
				primary = id;
				x0 = lastX = x;
				y0 = lastY = y;
				downAt = System.currentTimeMillis();
				scrollLeft = 0;
				mouse(x, y, 0, 0); // the "mouse" goes there first
				if (direct) {
					mouse(x, y, 0, 1);
					mode = DRAG;
				} else {
					mode = PENDING;
				}
			} else if (second < 0) {
				second = id;
				secondX = x;
				secondY = y;
				if (s instanceof TouchPinch) {
					if (mode == DRAG) {
						mouse(lastX, lastY, 0, 2); // let go of whatever the first finger was dragging
					}
					mode = PINCH;
					pinchDist = dist(lastX, lastY, secondX, secondY);
				}
			}
			break;
		case 1: // moving
			if (id == second) {
				secondX = x;
				secondY = y;
			} else if (id == primary) {
				int dy = y - lastY;
				lastX = x;
				lastY = y;
				switch (mode) {
				case PENDING:
					if (dist(x, y, x0, y0) > slop) {
						if (s instanceof GuiContainer || Math.abs(x - x0) > Math.abs(y - y0)) {
							mouse(x0, y0, 0, 1); // dragging: an item, a slider
							mouse(x, y, 0, 0);
							mode = DRAG;
						} else {
							mode = SCROLL;
							scroll(mc, x, y, y - y0);
						}
					}
					break;
				case DRAG:
					mouse(x, y, 0, 0);
					break;
				case SCROLL:
					scroll(mc, x, y, dy);
					break;
				default:
					break;
				}
			} else {
				break;
			}
			if (mode == PINCH && primary >= 0 && second >= 0 && s instanceof TouchPinch) {
				float d = dist(lastX, lastY, secondX, secondY);
				if (pinchDist > 4 && d > 4) {
					float k = guiScale(mc);
					((TouchPinch) s).pinch(d / pinchDist, (lastX + secondX) / 2.0F / k, (lastY + secondY) / 2.0F / k);
				}
				pinchDist = d;
			}
			break;
		default: // lifted (2) or cancelled (3)
			if (id == second) {
				second = -1;
				if (mode == PINCH) {
					mode = DONE;
				}
			} else if (id == primary) {
				if (mode == PENDING && type == 2) { // a tap: click
					mouse(x0, y0, 0, 1);
					mouse(x0, y0, 0, 2);
				} else if (mode == DRAG) {
					mouse(x, y, 0, 2);
				}
				primary = -1;
				mode = DONE;
				if (!direct) {
					mouse(-100, -100, 0, 0); // and the "mouse" goes away, so nothing looks hovered
				}
			}
			break;
		}
	}

	/** Moving a finger up or down scrolls, like a mouse wheel: about a line for every finger move of a line. */
	private static void scroll(Minecraft mc, int x, int y, float dy) {
		float step = 14.0F * guiScale(mc);
		scrollLeft += dy;
		while (Math.abs(scrollLeft) >= step) {
			float dir = Math.signum(scrollLeft);
			AeroExtras.touchMouse(x, y, -1, 3, dir * 120.0F);
			scrollLeft -= dir * step;
		}
	}

	private static void menuUpdate(Minecraft mc) {
		// holding still for half a second: a right-click
		if (primary >= 0 && mode == PENDING && System.currentTimeMillis() - downAt > 500L) {
			mouse(x0, y0, 1, 1);
			mouse(x0, y0, 1, 2);
			mode = DONE;
		}
	}

	private static float dist(float ax, float ay, float bx, float by) {
		float dx = ax - bx, dy = ay - by;
		return (float) Math.sqrt(dx * dx + dy * dy);
	}

	// ---------------- text boxes and the phone keyboard ----------------

	/** A text box was clicked into or out of (from the text box itself). */
	public static void fieldFocused(GuiTextField f, boolean focused) {
		if (focused) {
			focusedField = f;
			focusedScreen = Minecraft.getMinecraft().currentScreen;
		} else if (focusedField == f) {
			focusedField = null;
		}
	}

	/** A text box was drawn this frame (GUI units): tapping there opens the keyboard. */
	public static void fieldDrawn(int x, int y, int w, int h) {
		if (!touchMode) {
			return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		addRect(mc, x, y, w, h);
	}

	/** A place on screen (GUI units) where a tap should open the phone keyboard. */
	public static void addRect(Minecraft mc, float x, float y, float w, float h) {
		float k = guiScale(mc);
		if (rects.length() > 600) {
			return;
		}
		if (rects.length() > 0) {
			rects.append(';');
		}
		rects.append((int) (x * k)).append(',').append((int) (y * k)).append(',').append((int) (w * k)).append(',')
				.append((int) (h * k));
	}

	/** Whether the menu open now wants typing (a text box in use, chat, a sign or a book): for VR's keyboard too. */
	public static boolean typingWanted(Minecraft mc) {
		return wantsKeyboard(mc);
	}

	private static boolean wantsKeyboard(Minecraft mc) {
		GuiScreen s = mc.currentScreen;
		if (s == null) {
			return false;
		}
		if (s instanceof GuiChat || s instanceof GuiEditSign) {
			return true;
		}
		if (net.aeroclient.module.utility.InventorySearchModule.typing(s)) { // the inventory's search box
			return true;
		}
		if (s instanceof net.minecraft.client.gui.GuiScreenBook && mc.player != null) { // writing in a book and quill
			net.minecraft.item.ItemStack held = mc.player.getHeldItemMainhand();
			return !held.func_190926_b() && held.getItem() == net.minecraft.init.Items.WRITABLE_BOOK;
		}
		return focusedField != null && focusedScreen == s && focusedField.isFocused() && focusedField.getVisible();
	}

	/** Self-test: whether this frame would want the keyboard (worked out now). */
	public static boolean wantsKeyboardNow() {
		return touchMode && wantsKeyboard(Minecraft.getMinecraft());
	}

	/** Self-test: whether the phone keyboard would be up. */
	public static boolean keyboardWanted() {
		return lastWant == 1;
	}
}
