package net.aeroclient.input;

import net.aeroclient.gui.clickgui.PixelIcons;
import net.aeroclient.gui.clickgui.PixelIcons.Icon;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.MovementInput;
import net.minecraft.util.math.RayTraceResult;

/**
 * The touch buttons while playing on a phone or tablet:
 * <ul>
 * <li>left side: a stick that appears where your thumb goes down; push it to the edge to sprint;</li>
 * <li>anywhere else: drag to look; tap to use or place (or hit what you're looking at); hold still to break;</li>
 * <li>right side: jump, sneak, use (eat, bow, shield) and attack;</li>
 * <li>top right: pause, inventory, chat, camera view and the Aero menu;</li>
 * <li>the hotbar: tap a slot to pick it, hold it to drop the item.</li>
 * </ul>
 * Everything aims with the crosshair in the middle, like the mouse does.
 */
public final class TouchControls {

	// settings (from the Touch Controls module)
	public static boolean enabled = true;
	/** 0 = only on touch screens, 1 = always, 2 = never. */
	public static int show;
	public static float size = 1.0F, lookSpeed = 1.0F, opacity = 0.6F;
	public static boolean tapToUse = true;
	/**
	 * Holding Attack on a mob or player keeps hitting: again each time the attack is fully charged, and at most twice a
	 * second (a mob can't be hurt again for half a second after a hit anyway, so faster would be wasted; slower than
	 * tapping, so it's fair, not an auto-clicker). Blocks keep breaking and Use keeps
	 * using (eating, drawing a bow, placing) as long as you hold, like holding a mouse button.
	 */
	public static boolean holdToKeepHitting = true;
	private static final long MIN_HIT_GAP = 500L;
	private static long lastHit;
	private static int heldHits;
	/** A word under each button, so it's clear what it does. */
	public static boolean labels = true;
	/** How many more times the "how to play" tip shows (set by the module, which remembers it). */
	public static int tipsLeft = 3;

	private static final int JUMP = 0, SNEAK = 1, USE = 2, ATTACK = 3, PAUSE = 4, INVENTORY = 5, CHAT = 6, VIEW = 7, MODS = 8, EMOTE = 9, COUNT = 10;
	private static final String[] TIPS = { "Jump", "Sneak", "Use", "Attack", "Pause", "Inventory", "Chat", "Camera", "Aero", "Emote" };
	/** The word shown under each button. */
	private static final String[] LABELS = { "Jump", "Sneak", "Use", "Attack", "Pause", "Items", "Chat", "View", "Mods", "Emote" };
	private static final float[] bx = new float[COUNT], by = new float[COUNT], br = new float[COUNT];
	/** Your own layout: for each button (and the stick, last) where its middle is (part of the screen across and down) and
	 * its size (1 = normal); -1 across means it's where it normally is. */
	public static final int STICK_PART = COUNT, PARTS = COUNT + 1;
	private static final float[][] custom = new float[PARTS][];
	/** Where the stick waits (the faint circle), and which side of the screen it works on. */
	private static float hintX, hintY;
	private static boolean stickLeft = true;
	private static final int[] holder = new int[COUNT];
	/** A quick tap still holds a button this long (ms), so the game sees it (Jump didn't jump on quick taps). */
	private static final long MIN_HOLD = 160L;
	private static final long[] heldUntil = new long[COUNT];
	/** The notch and rounded corners, in GUI units (top, right, bottom, left), and when they were last checked. */
	private static float insetT, insetR, insetB, insetL;
	private static long insetsAt;

	private static final Icon JUMP_ICON = Icon.of("...#...", "..###..", ".#####.", "#######", "..###..", "..###..", "..###..");
	private static final Icon SNEAK_ICON = Icon.of("..###..", "..###..", "..###..", "#######", ".#####.", "..###..", "...#...");
	private static final Icon SWORD = Icon.of("......##", ".....###", "....###.", "#..###..", ".####...", "..##....", ".#.#....", "#...#...");
	private static final Icon HAND = Icon.of(".#.#.#..", ".#.#.#..", ".#.#.#.#", ".#######", "########", ".#######", "..#####.", "..#####.");
	private static final Icon PAUSE_ICON = Icon.of("##.##", "##.##", "##.##", "##.##", "##.##", "##.##");
	private static final Icon SMILE = Icon.of(".#####.", "#.....#", "#.#.#.#", "#.....#", "#.#.#.#", "#..#..#", ".#####.");
	private static final Icon CHEST = Icon.of("########", "#......#", "#......#", "###..###", "#..##..#", "#......#", "#......#", "########");

	// fingers
	private static final int NONE = 0, STICK = 1, LOOK = 2, BUTTON = 3, HOTBAR = 4;
	private static final int MAX_FINGERS = 10;
	private static final int[] fid = new int[MAX_FINGERS], role = new int[MAX_FINGERS], which = new int[MAX_FINGERS];
	private static final float[] fx0 = new float[MAX_FINGERS], fy0 = new float[MAX_FINGERS], fx = new float[MAX_FINGERS],
			fy = new float[MAX_FINGERS];
	private static final long[] fdown = new long[MAX_FINGERS];
	private static final boolean[] fmoved = new boolean[MAX_FINGERS], fdone = new boolean[MAX_FINGERS];

	// the stick and what's held
	private static float stickCX, stickCY, stickR, stickVX, stickVY;
	private static boolean stickOn, sneakOn, mining, sprinting, keysHeld;
	private static long stickFullSince;
	private static float sw, sh, s;

	static {
		for (int i = 0; i < MAX_FINGERS; i++) {
			fid[i] = -1;
		}
		for (int i = 0; i < COUNT; i++) {
			holder[i] = -1;
		}
	}

	private TouchControls() {
	}

	/**
	 * Adds the squares the buttons cover ({x, y, w, h} in GUI units) when they're
	 * in use, so Auto Arrange slides info panels out from under them. (Also while a
	 * menu is open, so panels don't jump about when one opens.)
	 */
	public static void coveredAreas(float screenW, float screenH, java.util.List<float[]> into) {
		Minecraft mc = Minecraft.getMinecraft();
		if (!inUse(mc)) {
			return;
		}
		layout(mc);
		if (Math.abs(screenW - sw) > 1.0F || Math.abs(screenH - sh) > 1.0F) {
			return; // (a differently sized preview, like a thumbnail)
		}
		float label = labels ? 8.0F : 0.0F; // (the name under the button)
		for (int b = 0; b < COUNT; b++) {
			if (br[b] > 0.0F) {
				into.add(new float[] { bx[b] - br[b] - 1.0F, by[b] - br[b] - 1.0F, br[b] * 2.0F + 2.0F, br[b] * 2.0F + 2.0F + label });
			}
		}
		// Eaglercraft's singleplayer stats ("TPS: 20/20"), moved to the top left
		if (net.minecraft.client.gui.GuiOverlayDebug.statsShownRecently()) {
			into.add(net.minecraft.client.gui.GuiOverlayDebug.statsArea());
		}
	}

	/** The buttons are in use (touch mode, or always on), menu open or not. */
	private static boolean inUse(Minecraft mc) {
		return enabled && show != 2 && mc.player != null && (show == 1 || TouchInput.touchMode());
	}

	/** True when buttons sit in the top right corner, where Eaglercraft puts its "TPS: 20/20" text (it moves left). */
	public static boolean cornerTaken() {
		Minecraft mc = Minecraft.getMinecraft();
		if (!inUse(mc)) {
			return false;
		}
		layout(mc);
		for (int b = 0; b < COUNT; b++) {
			if (br[b] > 0.0F && by[b] - br[b] < 20.0F && bx[b] + br[b] > sw - 60.0F) {
				return true;
			}
		}
		return false;
	}

	/** True when the buttons are showing (touch mode, playing, no menu open). */
	public static boolean showing() {
		Minecraft mc = Minecraft.getMinecraft();
		if (!enabled || show == 2 || mc.player == null || mc.currentScreen != null) {
			return false;
		}
		return show == 1 || TouchInput.touchMode();
	}

	private static void layout(Minecraft mc) {
		sw = mc.scaledResolution.getScaledWidth();
		sh = mc.scaledResolution.getScaledHeight();
		readInsets();
		float it = insetT, ir = insetR, ib = insetB, il = insetL;
		s = Math.max(14.0F, Math.min(34.0F, sh * 0.11F)) * size;
		float m = s * 0.45F, gap = s * 0.25F;
		// jump at the bottom right, use above it, attack to its left, sneak beside jump (or above attack if the hotbar's in the way)
		br[JUMP] = s * 1.05F;
		bx[JUMP] = sw - m - br[JUMP] - ir; // (clear of the notch and rounded corners)
		by[JUMP] = sh - m - br[JUMP] - 4 - ib;
		br[USE] = s * 0.85F;
		bx[USE] = bx[JUMP];
		by[USE] = by[JUMP] - br[JUMP] - gap - br[USE];
		br[ATTACK] = s * 0.85F;
		bx[ATTACK] = bx[USE] - br[USE] - gap - br[ATTACK];
		by[ATTACK] = by[USE] + br[USE] * 0.35F;
		br[SNEAK] = s * 0.8F;
		bx[SNEAK] = bx[JUMP] - br[JUMP] - gap - br[SNEAK];
		by[SNEAK] = by[JUMP] + br[JUMP] - br[SNEAK];
		if (bx[SNEAK] - br[SNEAK] < sw / 2 + 95 || by[SNEAK] + br[SNEAK] > sh - 23 && bx[SNEAK] - br[SNEAK] < sw / 2 + 95) { // beside the hotbar there's no room
			bx[SNEAK] = bx[ATTACK] - br[ATTACK] - gap - br[SNEAK];
			by[SNEAK] = by[ATTACK] + br[ATTACK] * 0.6F;
		}
		// the small buttons along the top right
		int[] top = { PAUSE, INVENTORY, CHAT, VIEW, EMOTE, MODS };
		// (smaller if the row wouldn't fit across a narrow screen)
		float r = Math.min(s * 0.5F, (sw - 4 - il - ir - m * 0.6F - (top.length - 1) * gap * 0.8F) / (top.length * 2.0F));
		for (int i = 0; i < top.length; i++) {
			br[top[i]] = r;
			bx[top[i]] = sw - m * 0.6F - r - ir - i * (r * 2 + gap * 0.8F);
			by[top[i]] = m * 0.6F + r + it;
		}
		stickR = s * 1.25F;
		hintX = stickR + s * 0.6F + il;
		hintY = sh - stickR - s * 0.6F - ib;
		// your own layout (Edit Button Layout)
		for (int b = 0; b < PARTS; b++) {
			float[] c = custom[b];
			if (c == null || c[0] < 0) {
				continue;
			}
			float scale = Math.max(0.5F, Math.min(2.0F, c[2]));
			if (b == STICK_PART) {
				stickR *= scale;
				hintX = Math.max(stickR + 2, Math.min(sw - stickR - 2, c[0] * sw));
				hintY = Math.max(stickR + 2, Math.min(sh - stickR - 2, c[1] * sh));
			} else {
				br[b] *= scale;
				bx[b] = Math.max(br[b] + 1, Math.min(sw - br[b] - 1, c[0] * sw));
				by[b] = Math.max(br[b] + 1, Math.min(sh - br[b] - 1, c[1] * sh));
			}
		}
		stickLeft = hintX < sw / 2;
	}

	/** The notch and rounded corners (iPhones held sideways), checked every second (they move when you turn it). */
	private static void readInsets() {
		long now = System.currentTimeMillis();
		if (now - insetsAt < 1000L) {
			return;
		}
		insetsAt = now;
		try {
			String[] v = net.lax1dude.eaglercraft.internal.AeroExtras.safeArea().split(",");
			float pageW = Float.parseFloat(v[4]);
			float k = pageW > 0 ? sw / pageW : 0; // GUI units for each page pixel
			insetT = Math.min(sh * 0.2F, Float.parseFloat(v[0]) * k);
			insetR = Math.min(sw * 0.2F, Float.parseFloat(v[1]) * k);
			insetB = Math.min(sh * 0.2F, Float.parseFloat(v[2]) * k);
			insetL = Math.min(sw * 0.2F, Float.parseFloat(v[3]) * k);
		} catch (RuntimeException e) {
			insetT = insetR = insetB = insetL = 0;
		}
	}

	// ---------------- the close button (touch screens have no E or Esc key) ----------------

	private static float closeX, closeY, closeR;

	/** Screens you can't leave without a key: the inventory, chests and the like (chat has its own Exit Chat button). */
	private static boolean closeable(net.minecraft.client.gui.GuiScreen s) {
		return s instanceof net.minecraft.client.gui.inventory.GuiContainer;
	}

	private static boolean closeShown(Minecraft mc) {
		return enabled && show != 2 && TouchInput.touchMode() && mc.player != null && closeable(mc.currentScreen);
	}

	/** Draws a big X in the top right corner of those screens (after the screen). */
	public static void drawClose() {
		Minecraft mc = Minecraft.getMinecraft();
		if (!closeShown(mc)) {
			return;
		}
		layout(mc);
		closeR = Math.max(11.0F, s * 0.55F);
		closeX = sw - closeR - 6 - insetR;
		closeY = closeR + 6 + insetT;
		GlStateManager.disableDepth();
		GlStateManager.enableBlend();
		RenderUtil.circle(closeX, closeY, closeR + 1, 0x99FFFFFF);
		RenderUtil.circle(closeX, closeY, closeR, 0xE6101318);
		PixelIcons.CLOSE.drawCentered(closeX, closeY, Math.max(1.0F, (float) Math.floor(closeR / 6.0F)), 0xFFFFFFFF);
		label(mc, "Close", closeX, closeY + closeR + 2, 0xFFFFFFFF, 0.7F, true);
		GlStateManager.enableDepth();
	}

	/** True if a tap here (GUI units) is on the close button. */
	public static boolean closeHit(float x, float y) {
		Minecraft mc = Minecraft.getMinecraft();
		if (!closeShown(mc) || closeR <= 0) {
			return false;
		}
		float dx = x - closeX, dy = y - closeY, r = closeR * 1.3F;
		return dx * dx + dy * dy <= r * r;
	}

	/** Closes the screen like E or Esc would. */
	public static void closeScreen(Minecraft mc) {
		if (mc.currentScreen instanceof net.minecraft.client.gui.inventory.GuiContainer && mc.player != null) {
			mc.player.closeScreen(); // (anything held on the finger goes back, like pressing E)
		} else {
			mc.displayGuiScreen(null);
		}
	}

	// ---------------- your own layout ----------------

	/** The layout as text (for saving): "b:x,y,size;..." for the parts you moved. */
	public static String layoutText() {
		StringBuilder out = new StringBuilder();
		for (int b = 0; b < PARTS; b++) {
			float[] c = custom[b];
			if (c != null && c[0] >= 0) {
				if (out.length() > 0) {
					out.append(';');
				}
				out.append(b).append(':').append(Math.round(c[0] * 1000) / 1000.0F).append(',').append(Math.round(c[1] * 1000) / 1000.0F)
						.append(',').append(Math.round(c[2] * 100) / 100.0F);
			}
		}
		return out.toString();
	}

	/** Reads a saved layout (anything it can't read is left where it normally is). */
	public static void setLayoutText(String text) {
		for (int b = 0; b < PARTS; b++) {
			custom[b] = null;
		}
		if (text == null || text.isEmpty()) {
			return;
		}
		for (String part : text.split(";")) {
			try {
				int colon = part.indexOf(':');
				String[] v = part.substring(colon + 1).split(",");
				int b = Integer.parseInt(part.substring(0, colon).trim());
				if (b >= 0 && b < PARTS && v.length == 3) {
					float x = Float.parseFloat(v[0]), y = Float.parseFloat(v[1]), size = Float.parseFloat(v[2]);
					if (x >= 0 && x <= 1 && y >= 0 && y <= 1 && size >= 0.5F && size <= 2.0F) {
						custom[b] = new float[] { x, y, size };
					}
				}
			} catch (RuntimeException e) {
				// (skip a part that doesn't read)
			}
		}
	}

	/** The layout editor: how many parts there are, and each one's place and size right now (GUI units). */
	public static float[] part(int b) {
		layout(Minecraft.getMinecraft());
		return b == STICK_PART ? new float[] { hintX, hintY, stickR } : new float[] { bx[b], by[b], br[b] };
	}

	public static String partName(int b) {
		return b == STICK_PART ? "Move Stick" : LABELS[b];
	}

	/** The size you picked for a part (1 = normal). */
	public static float partSize(int b) {
		return custom[b] != null && custom[b][0] >= 0 ? custom[b][2] : 1.0F;
	}

	/** Puts a part here (GUI units) at this size. */
	public static void movePart(int b, float x, float y, float size) {
		Minecraft mc = Minecraft.getMinecraft();
		layout(mc);
		custom[b] = new float[] { Math.max(0, Math.min(1, x / sw)), Math.max(0, Math.min(1, y / sh)), Math.max(0.5F, Math.min(2.0F, size)) };
	}

	public static void resetPart(int b) {
		custom[b] = null;
	}

	public static void resetLayout() {
		for (int b = 0; b < PARTS; b++) {
			custom[b] = null;
		}
	}

	// ---------------- touches ----------------

	/** True if this finger belongs to the touch buttons. */
	static boolean owns(int id) {
		return slot(id) >= 0;
	}

	private static int slot(int id) {
		for (int i = 0; i < MAX_FINGERS; i++) {
			if (fid[i] == id) {
				return i;
			}
		}
		return -1;
	}

	/** A touch while playing: type 0 down, 1 move, 2 up, 3 cancel; x and y in screen pixels. */
	static void touch(Minecraft mc, int type, int id, int px, int py) {
		if (!enabled || show == 2) {
			return;
		}
		layout(mc);
		float k = mc.displayWidth / Math.max(1.0F, sw);
		float x = px / k, y = py / k;
		if (type == 0) {
			int f = slot(-1);
			if (f < 0) {
				return;
			}
			fid[f] = id;
			fx0[f] = fx[f] = x;
			fy0[f] = fy[f] = y;
			fdown[f] = System.currentTimeMillis();
			fmoved[f] = false;
			fdone[f] = false;
			role[f] = NONE;
			// a button?
			for (int b = 0; b < COUNT; b++) {
				float dx = x - bx[b], dy = y - by[b], rr = br[b] * 1.15F;
				if (dx * dx + dy * dy <= rr * rr && holder[b] < 0) {
					role[f] = BUTTON;
					which[f] = b;
					holder[b] = id;
					heldUntil[b] = System.currentTimeMillis() + MIN_HOLD;
					press(mc, b);
					return;
				}
			}
			// the hotbar?
			int hs = hotbarSlot(x, y);
			if (hs >= 0) {
				role[f] = HOTBAR;
				which[f] = hs;
				mc.player.inventory.currentItem = hs;
				return;
			}
			// the stick (left side), or looking
			if (!stickOn && (stickLeft ? x < sw * 0.45F : x > sw * 0.55F) && y > sh * 0.3F) {
				role[f] = STICK;
				stickOn = true;
				stickCX = stickLeft ? Math.max(stickR + 4, Math.min(sw * 0.45F, x)) : Math.max(sw * 0.55F, Math.min(sw - stickR - 4, x));
				stickCY = Math.max(sh * 0.3F, Math.min(sh - stickR - 4, y));
				stickVX = stickVY = 0;
				return;
			}
			for (int o = 0; o < MAX_FINGERS; o++) {
				if (o != f && fid[o] >= 0 && role[o] == LOOK) {
					fid[f] = -1; // one finger looks at a time
					return;
				}
			}
			role[f] = LOOK;
			return;
		}
		int f = slot(id);
		if (f < 0) {
			return;
		}
		float dx = x - fx[f], dy = y - fy[f];
		fx[f] = x;
		fy[f] = y;
		if (!fmoved[f] && Math.abs(x - fx0[f]) + Math.abs(y - fy0[f]) > Math.max(5.0F, s * 0.25F)) {
			fmoved[f] = true;
		}
		if (type == 1) {
			switch (role[f]) {
			case STICK: {
				float vx = (x - stickCX) / stickR, vy = (y - stickCY) / stickR;
				float len = (float) Math.sqrt(vx * vx + vy * vy);
				if (len > 1) {
					vx /= len;
					vy /= len;
				}
				stickVX = vx;
				stickVY = vy;
				break;
			}
			case LOOK:
				if (mc.player != null) {
					float deg = 0.55F * lookSpeed;
					mc.player.setAngles(dx * deg / 0.15F, -dy * deg / 0.15F);
				}
				break;
			default:
				break;
			}
			return;
		}
		// lifted or cancelled
		switch (role[f]) {
		case STICK:
			stickOn = false;
			stickVX = stickVY = 0;
			break;
		case LOOK:
			if (mining) {
				mining = false;
			} else if (type == 2 && !fmoved[f] && !fdone[f] && tapToUse && System.currentTimeMillis() - fdown[f] < 350L) {
				tap(mc);
			}
			break;
		case BUTTON:
			holder[which[f]] = -1;
			release(mc, which[f]);
			break;
		default:
			break;
		}
		fid[f] = -1;
		role[f] = NONE;
	}

	/** A quick tap while looking: hit what's under the crosshair if it's a mob or player, otherwise use (place, open). */
	private static void tap(Minecraft mc) {
		RayTraceResult r = mc.objectMouseOver;
		mc.aeroTouchClick(r != null && r.typeOfHit == RayTraceResult.Type.ENTITY ? 0 : 1);
	}

	private static int hotbarSlot(float x, float y) {
		float left = sw / 2 - 91;
		if (y < sh - 23 || x < left || x >= left + 182) {
			return -1;
		}
		return Math.min(8, (int) ((x - left) / 20));
	}

	private static void press(Minecraft mc, int b) {
		switch (b) {
		case SNEAK:
			if (mc.player != null && mc.player.capabilities.isFlying) {
				break; // flying: held to go down
			}
			sneakOn = !sneakOn;
			break;
		case USE:
			onTick(mc.gameSettings.keyBindUseItem);
			break;
		case ATTACK:
			onTick(mc.gameSettings.keyBindAttack);
			lastHit = System.currentTimeMillis(); // (that's the first hit)
			break;
		case PAUSE:
			releaseAll(mc);
			mc.displayInGameMenu();
			break;
		case INVENTORY:
			onTick(mc.gameSettings.keyBindInventory);
			break;
		case CHAT:
			onTick(mc.gameSettings.keyBindChat);
			break;
		case VIEW:
			mc.gameSettings.thirdPersonView = (mc.gameSettings.thirdPersonView + 1) % 3;
			break;
		case MODS:
			releaseAll(mc);
			net.aeroclient.gui.clickgui.ClickGuiScreen.open(null);
			break;
		case EMOTE:
			releaseAll(mc);
			if (net.aeroclient.emote.EmotesModule.get() != null && net.aeroclient.emote.EmotesModule.get().isEnabled()) {
				mc.displayGuiScreen(new net.aeroclient.emote.AeroEmoteWheelScreen(0));
			} else {
				net.aeroclient.toast.Toasts.info("Emotes are off", "Turn on Emotes in the Mods menu to use them.");
			}
			break;
		default:
			break;
		}
	}

	private static void release(Minecraft mc, int b) {
	}

	private static void onTick(KeyBinding k) {
		int code = k.getKeyCode();
		if (code != 0) {
			KeyBinding.onTick(code);
		}
	}

	private static void state(KeyBinding k, boolean down) {
		int code = k.getKeyCode();
		if (code != 0) {
			KeyBinding.setKeyBindState(code, down);
		}
	}

	// ---------------- every frame ----------------

	static void frame(Minecraft mc) {
		if (!showing()) {
			if (keysHeld) {
				releaseAll(mc);
			}
			return;
		}
		layout(mc);
		if (!mc.inGameHasFocus && mc.currentScreen == null) {
			mc.setIngameFocus();
		}
		long now = System.currentTimeMillis();
		// holding still while looking: break the block (or keep hitting)
		for (int f = 0; f < MAX_FINGERS; f++) {
			if (fid[f] >= 0 && role[f] == LOOK && !fmoved[f] && !mining && !fdone[f] && now - fdown[f] > 300L) {
				mining = true;
				fdone[f] = true;
				onTick(mc.gameSettings.keyBindAttack);
			}
			if (fid[f] >= 0 && role[f] == HOTBAR && !fdone[f] && now - fdown[f] > 550L) { // hold a slot: drop the item
				fdone[f] = true;
				if (mc.player != null && !mc.player.isSpectator()) {
					mc.player.dropItem(false);
				}
			}
		}
		// push the stick to the edge, forward, to sprint
		boolean full = stickOn && stickVY < -0.88F && Math.abs(stickVX) < 0.5F;
		if (!full) {
			stickFullSince = 0;
		} else if (stickFullSince == 0) {
			stickFullSince = now;
		}
		sprinting = full && now - stickFullSince > 200L;
		// holding Attack on a mob or player: hit again when the attack is fully charged (at most twice a second)
		if (holdToKeepHitting && holder[ATTACK] >= 0 && mc.player != null && mc.objectMouseOver != null
				&& mc.objectMouseOver.typeOfHit == RayTraceResult.Type.ENTITY && now - lastHit >= MIN_HIT_GAP
				&& mc.player.getCooledAttackStrength(0.0F) >= 1.0F) {
			lastHit = now;
			heldHits++;
			mc.aeroTouchClick(0);
		}
		boolean flying = mc.player != null && mc.player.capabilities.isFlying;
		state(mc.gameSettings.keyBindJump, held(JUMP, now));
		state(mc.gameSettings.keyBindSneak, flying ? held(SNEAK, now) : sneakOn);
		state(mc.gameSettings.keyBindUseItem, held(USE, now));
		state(mc.gameSettings.keyBindAttack, held(ATTACK, now) || mining);
		state(mc.gameSettings.keyBindSprint, sprinting);
		keysHeld = true;
	}

	/** Self-test: hits made by holding Attack. */
	public static int heldHits() {
		return heldHits;
	}

	/** A button is held: a finger is on it, or it was tapped a moment ago (a quick tap must last a game tick or two). */
	private static boolean held(int b, long now) {
		return holder[b] >= 0 || now < heldUntil[b];
	}

	/** Lets go of everything (a menu opened, or the mouse is back). */
	static void releaseAll(Minecraft mc) {
		for (int i = 0; i < MAX_FINGERS; i++) {
			fid[i] = -1;
			role[i] = NONE;
		}
		for (int i = 0; i < COUNT; i++) {
			holder[i] = -1;
			heldUntil[i] = 0;
		}
		stickOn = mining = sprinting = false;
		stickVX = stickVY = 0;
		if (keysHeld && mc.gameSettings != null) {
			state(mc.gameSettings.keyBindJump, false);
			state(mc.gameSettings.keyBindUseItem, false);
			state(mc.gameSettings.keyBindAttack, false);
			state(mc.gameSettings.keyBindSprint, false);
			state(mc.gameSettings.keyBindSneak, false);
		}
		keysHeld = false;
	}

	/** Walking: the stick moves you like the W A S D keys, but by how far you push it. */
	public static void move(MovementInput in) {
		if (!stickOn || !showing() || (stickVX == 0 && stickVY == 0)) {
			return;
		}
		float dead = 0.12F;
		float vx = Math.abs(stickVX) < dead ? 0 : stickVX, vy = Math.abs(stickVY) < dead ? 0 : stickVY;
		in.moveStrafe = Math.max(-1.0F, Math.min(1.0F, in.moveStrafe - vx));
		in.field_192832_b = Math.max(-1.0F, Math.min(1.0F, in.field_192832_b - vy));
		in.forwardKeyDown |= vy < -0.5F;
		in.backKeyDown |= vy > 0.5F;
		in.leftKeyDown |= vx < -0.5F;
		in.rightKeyDown |= vx > 0.5F;
	}

	/** The chat button is a place where a tap should open the phone keyboard. */
	static void addRects(Minecraft mc) {
		if (showing()) {
			layout(mc);
			TouchInput.addRect(mc, bx[CHAT] - br[CHAT], by[CHAT] - br[CHAT], br[CHAT] * 2, br[CHAT] * 2);
		}
	}

	// ---------------- drawing ----------------

	/** Draws the buttons over the game (every frame, after the HUD). */
	public static void draw() {
		if (!showing()) {
			return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		layout(mc);
		GlStateManager.disableDepth();
		GlStateManager.enableBlend();
		drawParts(mc, -1, false);
		drawTip(mc);
		if (mc.displayHeight > mc.displayWidth) { // held upright: a hint to turn it
			String t = "Turn your device sideways for more room";
			int tw = mc.fontRendererObj.getStringWidth(t);
			RenderUtil.roundedRect(sw / 2 - tw / 2 - 6, sh * 0.28F, tw + 12, 13, 6, 0xAA101318);
			TextUtil.drawCentered(mc.fontRendererObj, t, sw / 2, sh * 0.28F + 3, Theme.text);
		}
		GlStateManager.enableDepth();
	}

	/** The layout editor: draws every button and the stick where they are (the picked one stands out). */
	public static void drawForEditor(int picked) {
		Minecraft mc = Minecraft.getMinecraft();
		layout(mc);
		GlStateManager.disableDepth();
		GlStateManager.enableBlend();
		drawParts(mc, picked, true);
		GlStateManager.enableDepth();
	}

	private static void drawParts(Minecraft mc, int picked, boolean editing) {
		int a = (int) (255 * Math.max(editing ? 0.75F : 0.15F, Math.min(1.0F, opacity)));
		int fill = (a * 2 / 3) << 24 | 0x101318, edge = (a / 2) << 24 | 0xFFFFFF, iconCol = Math.min(255, a + 60) << 24 | 0xFFFFFF;
		int on = Theme.withAlpha(Theme.accent, Math.min(1.0F, opacity + 0.2F));
		// the stick: where it is, or a faint hint where it can go
		if (stickOn && !editing) {
			RenderUtil.circle(stickCX, stickCY, stickR + 1, edge);
			RenderUtil.circle(stickCX, stickCY, stickR, fill);
			float kx = stickCX + stickVX * stickR * 0.75F, ky = stickCY + stickVY * stickR * 0.75F;
			RenderUtil.circle(kx, ky, stickR * 0.45F, sprinting ? on : iconCol);
		} else {
			float hx = hintX, hy = hintY;
			if (picked == STICK_PART) {
				RenderUtil.circle(hx, hy, stickR + 2.5F, Theme.accent);
			}
			RenderUtil.circle(hx, hy, stickR, (editing ? a / 2 : a / 4) << 24 | 0x101318);
			RenderUtil.circle(hx, hy, stickR * 0.45F, (a / 3) << 24 | 0xFFFFFF);
		}
		Icon[] icons = { JUMP_ICON, SNEAK_ICON, HAND, SWORD, PAUSE_ICON, CHEST, PixelIcons.CHAT, PixelIcons.EYE, PixelIcons.GEAR, SMILE };
		for (int b = 0; b < COUNT; b++) {
			boolean pressed = !editing && (holder[b] >= 0 || (b == SNEAK && sneakOn) || (b == ATTACK && mining));
			if (b == picked) {
				RenderUtil.circle(bx[b], by[b], br[b] + 2.5F, Theme.accent);
			}
			RenderUtil.circle(bx[b], by[b], br[b] + 1, edge);
			RenderUtil.circle(bx[b], by[b], br[b], pressed ? on : fill);
			boolean big = b <= ATTACK;
			float px = Math.max(1.0F, (float) Math.floor(br[b] / (big && labels ? 9.5F : 6.0F)));
			// big buttons: the icon a little higher, the word inside under it; small ones: the word under the button
			float iconY = big && labels ? by[b] - br[b] * 0.24F : by[b];
			icons[b].drawCentered(bx[b], iconY, px, pressed ? 0xFF0B1220 : iconCol);
			if (labels) {
				float ly = big ? by[b] + br[b] * 0.36F : by[b] + br[b] + 2;
				label(mc, LABELS[b], bx[b], ly, pressed && big ? 0xFF0B1220 : 0xFFFFFFFF, big ? 0.75F : 0.7F, !big || !pressed);
			}
		}
		if ((labels || editing) && (!stickOn || editing)) {
			float hx = hintX, hy = hintY;
			label(mc, "Move", hx, hy + stickR * 0.55F, 0xDDFFFFFF, 0.75F, true);
		}
	}

	/** A small word, centered at x (y is the top). */
	private static void label(Minecraft mc, String text, float x, float y, int color, float scale, boolean shadow) {
		GlStateManager.pushMatrix();
		GlStateManager.translate(x, y, 0);
		GlStateManager.scale(scale, scale, 1);
		int w = mc.fontRendererObj.getStringWidth(text);
		if (shadow) {
			mc.fontRendererObj.drawStringWithShadow(text, -w / 2.0F, 0, color);
		} else {
			mc.fontRendererObj.drawString(text, -w / 2, 0, color);
		}
		GlStateManager.popMatrix();
	}

	private static long tipShownAt;

	/** The first few times: a card saying how to play with touch, for a few seconds. */
	private static void drawTip(Minecraft mc) {
		long now = System.currentTimeMillis();
		if (tipShownAt == 0) {
			if (tipsLeft <= 0) {
				return;
			}
			tipShownAt = now;
			tipsLeft--;
			tipCountChanged = true;
		}
		long age = now - tipShownAt;
		if (age > 9000L) {
			return;
		}
		String[] dev = net.lax1dude.eaglercraft.internal.AeroExtras.deviceInfo().split("\\|");
		String title = dev.length > 2 && !"computer".equals(dev[0]) && !dev[2].isEmpty() ? "Touch controls on your " + dev[2] : "Touch controls";
		String[] lines = { title, "Left side: move (push all the way to run)", "Drag anywhere else: look around",
				"Tap: use or place  -  Hold still: break", "Tap a hotbar slot to pick it, hold it to drop",
				"Move the buttons: Mods, Touch Controls, Edit Button Layout" };
		float w = 0;
		for (String l : lines) {
			w = Math.max(w, mc.fontRendererObj.getStringWidth(l));
		}
		w += 16;
		float h = lines.length * 10 + 10, x = sw / 2 - w / 2, y = sh * 0.18F;
		float fade = age > 8000L ? (9000L - age) / 1000.0F : 1.0F;
		RenderUtil.roundedRect(x, y, w, h, 6, Theme.withAlpha(0xFF101318, 0.85F * fade));
		for (int i = 0; i < lines.length; i++) {
			int col = Theme.withAlpha(i == 0 ? Theme.accentLight : Theme.text, fade);
			TextUtil.drawCentered(mc.fontRendererObj, lines[i], sw / 2, y + 6 + i * 10, col);
		}
	}

	/** True once after the tip was shown (so the module can remember it). */
	static boolean tipCountChanged;

	/** Self-test: the middle of a button (GUI units). */
	public static float[] buttonAt(String name) {
		layout(Minecraft.getMinecraft());
		for (int i = 0; i < COUNT; i++) {
			if (TIPS[i].equalsIgnoreCase(name)) {
				return new float[] { bx[i], by[i] };
			}
		}
		return null;
	}

	/** Self-test: where the close X is ({x, y, radius} in GUI units; radius 0 when it isn't showing). */
	public static float[] closeSpot() {
		return new float[] { closeX, closeY, closeShown(Minecraft.getMinecraft()) ? closeR : 0 };
	}

	/** Self-test: whether sneak is toggled on. */
	public static boolean sneaking() {
		return sneakOn;
	}
}
