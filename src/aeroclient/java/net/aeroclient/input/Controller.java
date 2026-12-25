package net.aeroclient.input;

import net.aeroclient.photo.AeroPhotoModeScreen;
import net.aeroclient.photo.AeroPhotoPreviewScreen;
import net.aeroclient.photo.PhotoMode;
import net.lax1dude.eaglercraft.Display;
import net.lax1dude.eaglercraft.Gamepad;
import net.lax1dude.eaglercraft.GamepadConstants;
import net.lax1dude.eaglercraft.Mouse;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AeroScreenInput;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.MovementInput;

/**
 * Controller support (Xbox, PlayStation, Switch Pro and most others the browser knows). Playing: left stick moves,
 * right stick looks, A jump, B sneak, X inventory, Y swap hands, LT use or place, RT attack or mine, LB and RB
 * the hotbar, left stick click sprint, right stick click camera view, D-pad up chat, D-pad down drop, Back the
 * player list, Start the pause menu. In menus: the left stick moves a cursor, A clicks, X right-clicks, Y moves a
 * stack across, B goes back, the D-pad is the arrow keys. In Photo Mode: right stick turns the camera, LT and RT
 * zoom, A takes the photo, B leaves.
 */
public final class Controller {

	/** Settings, set by the Controller module. */
	public static boolean enabled = true, invertY = false;
	/** For the self-test: no real controller, the sticks and buttons come from {@link #testSticks} and {@link #testButton}. */
	public static boolean testMode;
	public static float lookSpeed = 5.0F, deadzone = 0.2F;

	private static float lx, ly, rx, ry;
	private static boolean active;
	private static long lastInput, lastFrame, lastPick;
	/** The menu cursor, in screen pixels (0,0 = top left). */
	private static float cursorX = -1, cursorY = -1;
	private static boolean cursorOn, aHeld;
	private static long aDownAt;
	private static int lastMouseX = -1, lastMouseY = -1;

	private Controller() {
	}

	/** True while a controller is connected and being used. */
	public static boolean active() {
		return enabled && active;
	}

	private static float dz(float v) {
		float a = Math.abs(v);
		if (a < deadzone) {
			return 0.0F;
		}
		return Math.signum(v) * (a - deadzone) / (1.0F - deadzone);
	}

	/** Every frame: reads the controller and uses it. */
	public static void frame() {
		Minecraft mc = Minecraft.getMinecraft();
		long now = System.currentTimeMillis();
		float dt = lastFrame == 0 ? 0.0F : Math.min(0.1F, (now - lastFrame) / 1000.0F);
		lastFrame = now;
		if (!enabled) {
			active = false;
			cursorOn = false;
			return;
		}
		if (testMode) {
			useSticks(mc, dt);
			return;
		}
		try {
			Gamepad.update();
		} catch (Throwable t) {
			active = false;
			return;
		}
		if (!Gamepad.isValid() && now - lastPick > 1000L) { // a controller was plugged in: use the first one
			lastPick = now;
			try {
				if (Gamepad.getValidDeviceCount() > 0) {
					Gamepad.setSelectedDevice(0);
					net.aeroclient.AeroClient.LOGGER.info("Controller connected: " + Gamepad.getDeviceName(0));
					net.aeroclient.toast.Toasts.info("Controller connected", "Sticks move and look, A jumps. Start opens the menu.");
					Gamepad.update();
				}
			} catch (Throwable t) {
			}
		}
		if (!Gamepad.isValid()) {
			if (active) {
				releaseAll(mc);
			}
			active = false;
			cursorOn = false;
			return;
		}
		lx = dz(Gamepad.getAxis(GamepadConstants.GAMEPAD_AXIS_LEFT_STICK_X));
		ly = dz(Gamepad.getAxis(GamepadConstants.GAMEPAD_AXIS_LEFT_STICK_Y));
		rx = dz(Gamepad.getAxis(GamepadConstants.GAMEPAD_AXIS_RIGHT_STICK_X));
		ry = dz(Gamepad.getAxis(GamepadConstants.GAMEPAD_AXIS_RIGHT_STICK_Y));
		if (lx != 0 || ly != 0 || rx != 0 || ry != 0) {
			lastInput = now;
		}
		while (Gamepad.next()) {
			lastInput = now;
			active = true;
			button(mc, Gamepad.getEventButton(), Gamepad.getEventButtonState());
		}
		if (now - lastInput < 30000L) {
			active = true;
		}
		if (!active) {
			return;
		}
		useSticks(mc, dt);
	}

	private static boolean trigger(int b) {
		return !testMode && Gamepad.getButtonState(b);
	}

	private static void useSticks(Minecraft mc, float dt) {
		GuiScreen s = mc.currentScreen;
		if (s instanceof AeroPhotoModeScreen) {
			float deg = (90.0F + lookSpeed * 25.0F) * dt;
			PhotoMode.turn(rx * deg, (invertY ? -ry : ry) * deg);
			if (trigger(GamepadConstants.GAMEPAD_LEFT_TRIGGER)) {
				PhotoMode.zoom(-3.0F * dt);
			}
			if (trigger(GamepadConstants.GAMEPAD_RIGHT_TRIGGER)) {
				PhotoMode.zoom(3.0F * dt);
			}
			return;
		}
		if (s == null && mc.player != null) {
			cursorOn = false;
			float deg = (90.0F + lookSpeed * 25.0F) * dt; // degrees this frame at full tilt
			float curve = 1.0F; // gentle at first, faster at the edge
			float yaw = rx * Math.abs(rx) * curve * deg, pitch = ry * Math.abs(ry) * curve * deg;
			if (yaw != 0 || pitch != 0) {
				mc.player.setAngles(yaw / 0.15F, (invertY ? pitch : -pitch) / 0.15F);
			}
		} else if (s != null) {
			moveCursor(mc, s, dt);
		}
	}

	private static void moveCursor(Minecraft mc, GuiScreen s, float dt) {
		int mx = Mouse.getX(), my = Mouse.getY();
		if (lastMouseX >= 0 && (mx != lastMouseX || my != lastMouseY)) {
			cursorOn = false; // the real mouse moved: it's in charge again
		}
		lastMouseX = mx;
		lastMouseY = my;
		if (lx == 0 && ly == 0 && !cursorOn) {
			return;
		}
		int w = Display.getWidth(), h = Display.getHeight();
		if (!cursorOn) {
			cursorOn = true;
			cursorX = mx;
			cursorY = h - my;
		}
		float speed = Math.max(w, h) * 0.55F * dt;
		cursorX = Math.max(0, Math.min(w - 1, cursorX + lx * Math.abs(lx) * speed * 1.6F));
		cursorY = Math.max(0, Math.min(h - 1, cursorY + ly * Math.abs(ly) * speed * 1.6F));
		if (aHeld) {
			AeroScreenInput.drag(s, scaledX(), scaledY(), 0, System.currentTimeMillis() - aDownAt);
		}
	}

	/** The menu cursor in menu units, or -1. */
	public static int scaledX() {
		Minecraft mc = Minecraft.getMinecraft();
		return (int) (cursorX * mc.scaledResolution.getScaledWidth() / Math.max(1, Display.getWidth()));
	}

	public static int scaledY() {
		Minecraft mc = Minecraft.getMinecraft();
		return (int) (cursorY * mc.scaledResolution.getScaledHeight() / Math.max(1, Display.getHeight()));
	}

	/** True while the controller's cursor is used in menus (instead of the mouse). */
	public static boolean cursorOn() {
		return enabled && cursorOn && Minecraft.getMinecraft().currentScreen != null;
	}

	private static void bind(KeyBinding k, boolean down) {
		int code = k.getKeyCode();
		if (code == 0) {
			return;
		}
		KeyBinding.setKeyBindState(code, down);
		if (down) {
			KeyBinding.onTick(code);
		}
	}

	private static void button(Minecraft mc, int b, boolean down) {
		GuiScreen s = mc.currentScreen;
		if (s instanceof AeroPhotoModeScreen) {
			if (down && b == GamepadConstants.GAMEPAD_A) {
				((AeroPhotoModeScreen) s).takePhoto();
			} else if (down && (b == GamepadConstants.GAMEPAD_B || b == GamepadConstants.GAMEPAD_START)) {
				mc.displayGuiScreen(null);
			}
			return;
		}
		if (s instanceof AeroPhotoPreviewScreen && down) {
			if (b == GamepadConstants.GAMEPAD_A && !cursorOn) {
				((AeroPhotoPreviewScreen) s).save();
				return;
			}
		}
		if (s != null) {
			menuButton(mc, s, b, down);
			return;
		}
		if (mc.player == null) {
			return;
		}
		switch (b) {
		case GamepadConstants.GAMEPAD_A:
			bind(mc.gameSettings.keyBindJump, down);
			break;
		case GamepadConstants.GAMEPAD_B:
			bind(mc.gameSettings.keyBindSneak, down);
			break;
		case GamepadConstants.GAMEPAD_X:
			bind(mc.gameSettings.keyBindInventory, down);
			break;
		case GamepadConstants.GAMEPAD_Y:
			bind(mc.gameSettings.keyBindSwapHands, down);
			break;
		case GamepadConstants.GAMEPAD_LEFT_TRIGGER:
			bind(mc.gameSettings.keyBindUseItem, down);
			break;
		case GamepadConstants.GAMEPAD_RIGHT_TRIGGER:
			bind(mc.gameSettings.keyBindAttack, down);
			break;
		case GamepadConstants.GAMEPAD_LEFT_BUTTON:
		case GamepadConstants.GAMEPAD_DPAD_LEFT:
			if (down) {
				mc.player.inventory.currentItem = (mc.player.inventory.currentItem + 8) % 9;
			}
			break;
		case GamepadConstants.GAMEPAD_RIGHT_BUTTON:
		case GamepadConstants.GAMEPAD_DPAD_RIGHT:
			if (down) {
				mc.player.inventory.currentItem = (mc.player.inventory.currentItem + 1) % 9;
			}
			break;
		case GamepadConstants.GAMEPAD_LEFT_STICK_BUTTON:
			bind(mc.gameSettings.keyBindSprint, down);
			break;
		case GamepadConstants.GAMEPAD_RIGHT_STICK_BUTTON:
			bind(mc.gameSettings.keyBindTogglePerspective, down);
			break;
		case GamepadConstants.GAMEPAD_DPAD_UP:
			bind(mc.gameSettings.keyBindChat, down);
			break;
		case GamepadConstants.GAMEPAD_DPAD_DOWN:
			bind(mc.gameSettings.keyBindDrop, down);
			break;
		case GamepadConstants.GAMEPAD_BACK:
			bind(mc.gameSettings.keyBindPlayerList, down);
			break;
		case GamepadConstants.GAMEPAD_START:
			if (down) {
				releaseAll(mc);
				mc.displayInGameMenu();
			}
			break;
		default:
			break;
		}
	}

	private static void menuButton(Minecraft mc, GuiScreen s, int b, boolean down) {
		if (!cursorOn && (b == GamepadConstants.GAMEPAD_A || b == GamepadConstants.GAMEPAD_X || b == GamepadConstants.GAMEPAD_Y)) {
			// the cursor appears where the mouse was, and the press clicks there
			int h = Display.getHeight();
			cursorX = Mouse.getX();
			cursorY = h - Mouse.getY();
			cursorOn = true;
		}
		int x = scaledX(), y = scaledY();
		switch (b) {
		case GamepadConstants.GAMEPAD_A:
			if (down) {
				aHeld = true;
				aDownAt = System.currentTimeMillis();
				AeroScreenInput.press(s, x, y, 0);
			} else if (aHeld) {
				aHeld = false;
				if (mc.currentScreen == s) {
					AeroScreenInput.release(s, x, y, 0);
				}
			}
			break;
		case GamepadConstants.GAMEPAD_X:
			if (down) {
				AeroScreenInput.press(s, x, y, 1);
			} else if (mc.currentScreen == s) {
				AeroScreenInput.release(s, x, y, 1);
			}
			break;
		case GamepadConstants.GAMEPAD_Y:
			if (down && s instanceof GuiContainer) {
				((GuiContainer) s).aeroQuickMove();
			}
			break;
		case GamepadConstants.GAMEPAD_B:
		case GamepadConstants.GAMEPAD_START:
			if (down) {
				AeroScreenInput.key(s, (char) 0, 1); // Esc
			}
			break;
		case GamepadConstants.GAMEPAD_DPAD_UP:
			if (down) {
				AeroScreenInput.key(s, (char) 0, 200);
			}
			break;
		case GamepadConstants.GAMEPAD_DPAD_DOWN:
			if (down) {
				AeroScreenInput.key(s, (char) 0, 208);
			}
			break;
		case GamepadConstants.GAMEPAD_DPAD_LEFT:
			if (down) {
				AeroScreenInput.key(s, (char) 0, 203);
			}
			break;
		case GamepadConstants.GAMEPAD_DPAD_RIGHT:
			if (down) {
				AeroScreenInput.key(s, (char) 0, 205);
			}
			break;
		default:
			break;
		}
	}

	/** Lets go of every held key (when a menu opens or the controller goes away), so nothing stays pressed. */
	private static void releaseAll(Minecraft mc) {
		KeyBinding[] keys = { mc.gameSettings.keyBindJump, mc.gameSettings.keyBindSneak, mc.gameSettings.keyBindUseItem,
				mc.gameSettings.keyBindAttack, mc.gameSettings.keyBindSprint, mc.gameSettings.keyBindPlayerList };
		for (KeyBinding k : keys) {
			if (k.getKeyCode() != 0) {
				KeyBinding.setKeyBindState(k.getKeyCode(), false);
			}
		}
		lx = ly = rx = ry = 0;
	}

	/** Called by the game's movement code: the left stick walks, as far as it's pushed. */
	public static void move(MovementInput in) {
		if (!active() || Minecraft.getMinecraft().currentScreen != null || (lx == 0 && ly == 0)) {
			return;
		}
		in.moveStrafe = Math.max(-1.0F, Math.min(1.0F, in.moveStrafe - lx));
		in.field_192832_b = Math.max(-1.0F, Math.min(1.0F, in.field_192832_b - ly));
		in.forwardKeyDown |= ly < -0.5F;
		in.backKeyDown |= ly > 0.5F;
		in.leftKeyDown |= lx < -0.5F;
		in.rightKeyDown |= lx > 0.5F;
	}

	/** Draws the menu cursor (an arrow) over the menu. */
	public static void drawCursor() {
		if (!cursorOn()) {
			return;
		}
		float x = scaledX(), y = scaledY();
		GlStateManager.disableTexture2D();
		GlStateManager.enableBlend();
		net.aeroclient.util.RenderUtil.beginBatch(false);
		for (int i = 0; i < 9; i++) { // a white arrow with a dark edge
			net.aeroclient.util.RenderUtil.batchRect(x - 0.5F, y + i - 0.5F, x + i * 0.6F + 1.5F, y + i + 1.5F, 0xFF101318);
		}
		for (int i = 0; i < 8; i++) {
			net.aeroclient.util.RenderUtil.batchRect(x, y + i, x + i * 0.6F + 1.0F, y + i + 1.0F, 0xFFFFFFFF);
		}
		net.aeroclient.util.RenderUtil.endBatch();
		GlStateManager.enableTexture2D();
	}

	/** For the self-test: a pretend controller (sticks -1..1). */
	public static void testSticks(float leftX, float leftY, float rightX, float rightY) {
		lx = leftX;
		ly = leftY;
		rx = rightX;
		ry = rightY;
		active = true;
		lastInput = System.currentTimeMillis();
	}

	/** For the self-test: a pretend button press or release. */
	public static void testButton(int b, boolean down) {
		active = true;
		button(Minecraft.getMinecraft(), b, down);
	}
}
