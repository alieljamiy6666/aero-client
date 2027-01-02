package net.aeroclient.vr;

import java.util.List;

import net.lax1dude.eaglercraft.Display;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.AeroScreenInput;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.network.play.client.CPacketPlayer;
import net.minecraft.util.EnumHand;
import net.minecraft.util.MovementInput;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;

/**
 * VR controllers. Playing: left stick walks, right stick turns (left/right) and changes the hotbar (up/down, hold to
 * keep going), right trigger attacks or mines, left trigger (or right grip) uses or places, A jumps, B sneaks, X opens
 * the inventory, Y the pause menu (it has a Chat button), left stick click sprints, right stick click swaps hands.
 * Swinging at a mob hits it (same reach and cooldown as clicking); the rest of what your body does (swinging into
 * blocks, running with your arms, swimming, rowing, ladders, the two-hand bow, throwing) is in {@link VRBody}. In
 * menus: point with the right controller, trigger clicks, grip (or left trigger) right-clicks, A moves a stack across,
 * B/X/Y go back, right stick scrolls. Left-handed swaps the two hands.
 */
public final class VRInput {

	private static final int TRIGGER = 0, SQUEEZE = 1, CLICK = 2, BUTTON_A = 3, BUTTON_B = 4;
	private static final boolean[][] held = new boolean[2][5], was = new boolean[2][5];
	private static boolean attack, use, jump, sneak, sprint, swap;
	private static boolean snapReady = true, hotbarReady = true;
	private static int touchedSlot = -1;
	private static long hotbarRepeatAt;
	private static float scrollLeft;
	/** Left stick (for walking). */
	static float walkX, walkY;
	static float turnSpeed; // degrees per second being turned smoothly (for the comfort vignette)
	// the pointer on the floating screen
	private static boolean onScreen;
	private static double across, down, pointDistance;
	private static boolean menuLeft, menuRight;
	private static long menuLeftAt;
	private static int lastX = -1, lastY = -1;
	// swinging
	private static final double[] lastTip = new double[3];
	private static boolean hasLastTip;
	private static long lastSwingHit, lastMineBuzz;
	private static float lastSentYaw = Float.NaN, lastSentPitch = Float.NaN;
	/** Self-test: how many times swinging hit something. */
	public static int swingHits;

	private VRInput() {
	}

	/** The hand that points, attacks and holds your main item (1 right, 0 left). */
	static int mainHand() {
		return VRModule.leftHanded() ? 0 : 1;
	}

	static void reset() {
		for (int h = 0; h < 2; h++) {
			for (int i = 0; i < 5; i++) {
				held[h][i] = was[h][i] = false;
			}
		}
		attack = use = jump = sneak = sprint = swap = false;
		VRBody.reset();
		VRHands.reset();
		onScreen = false;
		menuLeft = menuRight = false;
		hasLastTip = false;
		walkX = walkY = 0;
	}

	static void releaseAll(Minecraft mc) {
		bind(mc.gameSettings.keyBindAttack, false);
		bind(mc.gameSettings.keyBindUseItem, false);
		bind(mc.gameSettings.keyBindJump, false);
		bind(mc.gameSettings.keyBindSneak, false);
		bind(mc.gameSettings.keyBindSprint, false);
		bind(mc.gameSettings.keyBindSwapHands, false);
		reset();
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

	/** Holds a key down while `now` is true (and presses it once when it starts). */
	private static boolean hold(KeyBinding k, boolean before, boolean now) {
		if (now != before) {
			bind(k, now);
		}
		return now;
	}

	private static float dz(float v) {
		float a = Math.abs(v);
		return a < 0.15F ? 0.0F : Math.signum(v) * (a - 0.15F) / 0.85F;
	}

	private static boolean pressed(int h, int b) {
		return held[h][b] && !was[h][b];
	}

	private static boolean released(int h, int b) {
		return !held[h][b] && was[h][b];
	}

	/** The pointer on the menu, in menu units (or far away when not pointing at it). */
	static int pointerX(Minecraft mc) {
		return onScreen ? (int) (across * mc.scaledResolution.getScaledWidth()) : -1000;
	}

	static int pointerY(Minecraft mc) {
		return onScreen ? (int) (down * mc.scaledResolution.getScaledHeight()) : -1000;
	}

	static boolean pointing() {
		return onScreen || VRKeyboard.pointing();
	}

	static double pointDistance() {
		return VRKeyboard.pointing() ? VRKeyboard.distance() : pointDistance;
	}

	static void buzz(int hand, float strength, int ms) {
		if (VRModule.haptics()) {
			AeroExtras.vrHaptic(hand, strength, ms);
		}
	}

	/** Every VR frame. */
	static void frame(Minecraft mc, float pt) {
		float[] d = VR.d;
		int m = mainHand(), o = 1 - m;
		for (int h = 0; h < 2; h++) {
			int c = VR.HAND0 + h * VR.HAND_STRIDE;
			boolean here = d[c] > 0.5F;
			for (int i = 0; i < 5; i++) {
				was[h][i] = held[h][i];
			}
			float trig = here ? d[c + VR.H_TRIGGER] : 0, squeeze = here ? d[c + VR.H_SQUEEZE] : 0;
			held[h][TRIGGER] = held[h][TRIGGER] ? trig > 0.35F : trig > 0.6F;
			held[h][SQUEEZE] = held[h][SQUEEZE] ? squeeze > 0.35F : squeeze > 0.6F;
			held[h][CLICK] = here && d[c + VR.H_STICK_CLICK] > 0.5F;
			held[h][BUTTON_A] = here && d[c + VR.H_A] > 0.5F;
			held[h][BUTTON_B] = here && d[c + VR.H_B] > 0.5F;
		}
		int cm = VR.HAND0 + m * VR.HAND_STRIDE, co = VR.HAND0 + o * VR.HAND_STRIDE;
		float rsx = d[cm] > 0.5F ? dz(d[cm + VR.H_SX]) : 0, rsy = d[cm] > 0.5F ? dz(d[cm + VR.H_SY]) : 0;
		walkX = d[co] > 0.5F ? dz(d[co + VR.H_SX]) : 0;
		walkY = d[co] > 0.5F ? dz(d[co + VR.H_SY]) : 0;

		// the pointer on the floating screen
		onScreen = false;
		if (d[cm] > 0.5F && VRPanels.menu) {
			double[] origin = new double[3], dir = new double[3], out = new double[3];
			VR.offsetAt(cm + VR.H_AIM, origin);
			VR.directionAt(cm + VR.H_AIM + 3, 0, 0, -1, dir);
			if (VRPanels.hit(origin, dir, out)) {
				onScreen = true;
				across = out[0];
				down = out[1];
				pointDistance = out[2];
			}
			if (VRKeyboard.hit(origin, dir) && (!onScreen || VRKeyboard.distance() < pointDistance)) {
				onScreen = false; // (the keyboard is in front of the menu: it gets the pointer)
			}
		} else {
			VRKeyboard.notPointing();
		}

		GuiScreen s = mc.currentScreen;
		if (s != null) {
			VRBody.stop();
			if (attack || use || jump || sneak || sprint || swap) {
				releaseGameKeys(mc);
			}
			walkX = walkY = 0;
			turnSpeed = 0;
			menu(mc, s, m, o, rsy);
		} else {
			menuLeft = menuRight = false;
			game(mc, pt, m, o, rsx, rsy);
		}
		orient(mc, pt, m);
	}

	private static void releaseGameKeys(Minecraft mc) {
		attack = hold(mc.gameSettings.keyBindAttack, attack, false);
		use = hold(mc.gameSettings.keyBindUseItem, use, false);
		jump = hold(mc.gameSettings.keyBindJump, jump, false);
		sneak = hold(mc.gameSettings.keyBindSneak, sneak, false);
		sprint = hold(mc.gameSettings.keyBindSprint, sprint, false);
		swap = hold(mc.gameSettings.keyBindSwapHands, swap, false);
	}

	private static void menu(Minecraft mc, GuiScreen s, int m, int o, float rsy) {
		int x = pointerX(mc), y = pointerY(mc);
		if (VRKeyboard.pointing() && !menuLeft) { // typing on the keyboard
			if (pressed(m, TRIGGER)) {
				VRKeyboard.press(mc, s);
				buzz(m, 0.2F, 12);
			} else if (held[m][TRIGGER]) {
				VRKeyboard.held(s);
			}
		}
		if (released(m, TRIGGER)) {
			VRKeyboard.released();
		}
		if (VRKeyboard.pointing() && !menuLeft) {
			// (the menu doesn't get this trigger)
		} else if (pressed(m, TRIGGER)) {
			if (onScreen) {
				menuLeft = true;
				menuLeftAt = System.currentTimeMillis();
				AeroScreenInput.press(s, x, y, 0);
				buzz(m, 0.25F, 15);
			}
		} else if (held[m][TRIGGER] && menuLeft && onScreen && (x != lastX || y != lastY)) {
			AeroScreenInput.drag(s, x, y, 0, System.currentTimeMillis() - menuLeftAt);
		} else if (released(m, TRIGGER) && menuLeft) {
			menuLeft = false;
			if (mc.currentScreen == s) {
				AeroScreenInput.release(s, x, y, 0);
			}
		}
		boolean right = held[m][SQUEEZE] || held[o][TRIGGER];
		if (right && !menuRight && onScreen) {
			menuRight = true;
			AeroScreenInput.press(s, x, y, 1);
			buzz(m, 0.2F, 15);
		} else if (!right && menuRight) {
			menuRight = false;
			if (mc.currentScreen == s) {
				AeroScreenInput.release(s, x, y, 1);
			}
		}
		lastX = x;
		lastY = y;
		if (pressed(m, BUTTON_A) && s instanceof GuiContainer) {
			((GuiContainer) s).aeroQuickMove();
		}
		if (pressed(m, BUTTON_B) || pressed(o, BUTTON_A) || pressed(o, BUTTON_B)) {
			AeroScreenInput.key(s, (char) 0, 1); // Esc: back, or close the inventory
		}
		// the right stick scrolls lists
		if (rsy != 0 && onScreen) {
			scrollLeft += rsy * VR.frameSeconds * 12.0F;
			while (Math.abs(scrollLeft) >= 1.0F) {
				float dir = Math.signum(scrollLeft);
				int gx = (int) (across * mc.displayWidth), gy = (int) (down * mc.displayHeight);
				AeroExtras.touchMouse(gx, Display.getHeight() - mc.displayHeight + gy, -1, 3, -dir * 120.0F);
				scrollLeft -= dir;
			}
		} else {
			scrollLeft = 0;
		}
	}

	private static void game(Minecraft mc, float pt, int m, int o, float rsx, float rsy) {
		EntityPlayerSP p = mc.player;
		if (p == null) {
			return;
		}
		// your body first (Vivecraft-style: swinging, arm moves, the bow, throwing), then the buttons
		boolean[] trig = { held[0][TRIGGER], held[1][TRIGGER] }, grip = { held[0][SQUEEZE], held[1][SQUEEZE] };
		boolean[] trigPressed = { pressed(0, TRIGGER), pressed(1, TRIGGER) };
		boolean[] gripPressed = { pressed(0, SQUEEZE), pressed(1, SQUEEZE) };
		VRBody.frame(mc, pt, m, o, trig, grip, trigPressed);
		VRContainers.frame(mc, pt, m, o, trigPressed); // (chests and tables in the world, the backpack)
		VRHands.frame(mc, pt, m, o, trigPressed, gripPressed); // (doors, eating, armor, buckets, animals, the backpack)
		boolean tap = VRBody.takeTapUse();
		attack = hold(mc.gameSettings.keyBindAttack, attack, (held[m][TRIGGER] && !VRBody.triggerForBow(m)
				&& !VRContainers.onPanel(m) && !VRHands.touching(m)) || VRBody.mining());
		use = hold(mc.gameSettings.keyBindUseItem, use, (held[o][TRIGGER] && !VRBody.triggerForBow(o) && !VRContainers.onPanel(o)
				&& !VRHands.touching(o))
				|| (held[m][SQUEEZE] && !VRBody.grabbing() && !VRBody.gripForThrow()) || VRBody.bowDrawing || tap);
		jump = hold(mc.gameSettings.keyBindJump, jump, held[m][BUTTON_A] || VRBody.jump);
		sneak = hold(mc.gameSettings.keyBindSneak, sneak, held[m][BUTTON_B] || VRBody.sneak);
		sprint = hold(mc.gameSettings.keyBindSprint, sprint, held[o][CLICK] || VRBody.sprint);
		if (VRBody.takeTapDrop()) { // (a thrown tool or weapon: it flies where you threw it)
			double[] toward = VRBody.actionDirection(mc, pt);
			if (toward != null) {
				face(mc, VR.yawOf(toward), VR.pitchOf(toward));
			}
			p.dropItem(false);
			p.swingArm(EnumHand.MAIN_HAND);
		}
		swap = hold(mc.gameSettings.keyBindSwapHands, swap, held[m][CLICK]);
		if (pressed(o, BUTTON_A)) {
			bind(mc.gameSettings.keyBindInventory, true);
			bind(mc.gameSettings.keyBindInventory, false);
		}
		if (pressed(o, BUTTON_B)) {
			releaseGameKeys(mc);
			mc.displayInGameMenu();
			return;
		}
		// right stick: turning, and the hotbar
		turnSpeed = 0;
		if (Math.abs(rsy) > Math.abs(rsx) * 1.25F) {
			rsx = 0; // (mostly up or down: that's the hotbar, not turning)
		}
		if (VRModule.snapTurn()) {
			if (Math.abs(rsx) > 0.7F && snapReady) {
				snapReady = false;
				VR.turn(Math.signum(rsx) * VRModule.snapAngle());
			} else if (Math.abs(rsx) < 0.3F) {
				snapReady = true;
			}
		} else if (rsx != 0) {
			turnSpeed = rsx * VRModule.smoothSpeed();
			VR.turn(turnSpeed * VR.frameSeconds);
		}
		// (up and down on the right stick: the next or last slot; hold it to keep going)
		long t = System.currentTimeMillis();
		if (Math.abs(rsy) > 0.6F && rsx == 0) {
			if (hotbarReady || t >= hotbarRepeatAt) {
				hotbarRepeatAt = t + (hotbarReady ? 450L : 160L);
				hotbarReady = false;
				p.inventory.currentItem = (p.inventory.currentItem + (rsy > 0 ? 1 : 8)) % 9;
				buzz(m, 0.15F, 10);
			}
		} else if (Math.abs(rsy) < 0.3F) {
			hotbarReady = true;
		}
		wristTouch(p, m, o);
		// a little buzz while mining, and when a hit lands
		long now = System.currentTimeMillis();
		if (mc.playerController != null && mc.playerController.getIsHittingBlock() && now - lastMineBuzz > 200L) {
			lastMineBuzz = now;
			buzz(m, 0.12F, 15);
		}
		if (pressed(m, TRIGGER) && mc.objectMouseOver != null && mc.objectMouseOver.typeOfHit == RayTraceResult.Type.ENTITY) {
			buzz(m, 0.6F, 50);
		}
		swing(mc, pt, m);
	}

	/**
	 * Touching a slot of the hotbar above your other hand with your pointing hand picks it. Only moving onto a slot picks it, so a
	 * hand resting there doesn't undo the stick (and sliding along the arm goes slot by slot).
	 */
	private static void wristTouch(EntityPlayerSP p, int m, int o) {
		float[] d = VR.d;
		int cm = VR.HAND0 + m * VR.HAND_STRIDE, co = VR.HAND0 + o * VR.HAND_STRIDE;
		if (!VR.wristShown || d[cm] < 0.5F || d[co] < 0.5F || VRContainers.backpackOpen()) {
			touchedSlot = -1;
			return;
		}
		double[] pm = new double[3], fwd = new double[3], c = new double[3], r = new double[3], u = new double[3], n = new double[3];
		if (!VRDraw.hotbarFrame(c, r, u, n)) {
			touchedSlot = -1;
			return;
		}
		VR.offsetAt(cm + VR.H_GRIP, pm);
		VR.directionAt(cm + VR.H_GRIP + 3, 0, 0, -1, fwd);
		// (the front of the pointing controller, on the hotbar)
		double dx = pm[0] + fwd[0] * 0.05D - c[0], dy = pm[1] + fwd[1] * 0.05D - c[1], dz = pm[2] + fwd[2] * 0.05D - c[2];
		double across = (dx * r[0] + dy * r[1] + dz * r[2]) / VRDraw.WRIST_W + 0.5D;
		double down = 0.5D - (dx * u[0] + dy * u[1] + dz * u[2]) / VRDraw.WRIST_H, front = dx * n[0] + dy * n[1] + dz * n[2];
		int slot = -1;
		if (front > -0.05D && front < 0.07D && across >= 0.0D && across <= 1.0D && down > 0.45D && down < 1.25D) {
			double units = across * VRDraw.WRIST_UNITS_W - (VRDraw.WRIST_UNITS_W * 0.5D - 91.0D);
			slot = (int) Math.floor(units / 20.0D);
			if (slot < 0 || slot > 8) {
				slot = -1;
			}
		}
		if (slot >= 0 && slot != touchedSlot && slot != p.inventory.currentItem) {
			p.inventory.currentItem = slot;
			buzz(m, 0.3F, 20);
			buzz(o, 0.2F, 20);
		}
		touchedSlot = slot;
	}

	/** Swinging your hand at a mob hits it: vanilla reach (from your eyes), at most twice a second, facing it. */
	private static void swing(Minecraft mc, float pt, int m) {
		int c = VR.HAND0 + m * VR.HAND_STRIDE;
		if (!VRModule.swingToHit() || VR.d[c] < 0.5F || mc.player == null || mc.world == null || VRBody.running()) {
			hasLastTip = false;
			return;
		}
		double[] feet = new double[3], grip = new double[3], fwd = new double[3], tip = new double[3];
		VR.feet(mc, pt, feet);
		VR.offsetAt(c + VR.H_GRIP, grip);
		VR.directionAt(c + VR.H_GRIP + 3, 0, 0, -1, fwd);
		for (int i = 0; i < 3; i++) {
			tip[i] = feet[i] + grip[i] + fwd[i] * 0.45D; // the end of what you hold
		}
		if (!hasLastTip) {
			System.arraycopy(tip, 0, lastTip, 0, 3);
			hasLastTip = true;
			return;
		}
		double dx = tip[0] - lastTip[0], dy = tip[1] - lastTip[1], dz = tip[2] - lastTip[2];
		double speed = Math.sqrt(dx * dx + dy * dy + dz * dz) / Math.max(0.001F, VR.frameSeconds);
		Vec3d from = new Vec3d(lastTip[0], lastTip[1], lastTip[2]), to = new Vec3d(tip[0], tip[1], tip[2]);
		System.arraycopy(tip, 0, lastTip, 0, 3);
		long now = System.currentTimeMillis();
		if (speed < 2.2D || now - lastSwingHit < 500L) {
			return;
		}
		EntityPlayerSP p = mc.player;
		Vec3d eye = p.getPositionEyes(pt);
		AxisAlignedBB area = new AxisAlignedBB(from.xCoord, from.yCoord, from.zCoord, to.xCoord, to.yCoord, to.zCoord).expandXyz(0.3D);
		List<Entity> list = mc.world.getEntitiesWithinAABBExcludingEntity(p, area);
		Entity best = null;
		for (Entity e : list) {
			if (!(e instanceof EntityLivingBase) || !e.canBeCollidedWith() || e.isDead || e == p.getRidingEntity()) {
				continue;
			}
			AxisAlignedBB box = e.getEntityBoundingBox().expandXyz(Math.max(0.1D, e.getCollisionBorderSize()));
			if (!box.isVecInside(to) && box.calculateIntercept(from, to) == null) {
				continue;
			}
			Vec3d center = new Vec3d(e.posX, e.posY + e.height * 0.5D, e.posZ);
			Vec3d near = new Vec3d(MathHelper.clamp(eye.xCoord, box.minX, box.maxX),
					MathHelper.clamp(eye.yCoord, box.minY, box.maxY), MathHelper.clamp(eye.zCoord, box.minZ, box.maxZ));
			if (eye.distanceTo(near) > 3.0D || !p.canEntityBeSeen(e)) {
				continue; // (vanilla reach, measured from your eyes, and no hitting through walls)
			}
			if (best == null || center.distanceTo(eye) < best.getDistanceToEntity(p)) {
				best = e;
			}
		}
		if (best == null) {
			return;
		}
		lastSwingHit = now;
		Vec3d center = new Vec3d(best.posX, best.posY + best.height * 0.5D, best.posZ);
		face(mc, (float) Math.toDegrees(Math.atan2(-(center.xCoord - eye.xCoord), center.zCoord - eye.zCoord)),
				(float) Math.toDegrees(Math.atan2(-(center.yCoord - eye.yCoord),
						Math.sqrt((center.xCoord - eye.xCoord) * (center.xCoord - eye.xCoord)
								+ (center.zCoord - eye.zCoord) * (center.zCoord - eye.zCoord)))));
		mc.playerController.attackEntity(p, best);
		p.swingArm(EnumHand.MAIN_HAND);
		swingHits++;
		buzz(m, 0.8F, 60);
	}

	/** Turns you toward a world direction (like moving the mouse there) before using something your hand touches. */
	static void faceToward(Minecraft mc, double[] dir) {
		face(mc, VR.yawOf(dir), VR.pitchOf(dir));
	}

	/**
	 * Holds the use key down without a new click (eating at your mouth: the game keeps eating while it's held, and
	 * stops when it lets go).
	 */
	static void holdUseQuietly(Minecraft mc, boolean down) {
		int code = mc.gameSettings.keyBindUseItem.getKeyCode();
		if (code != 0 && !use) {
			KeyBinding.setKeyBindState(code, down);
		}
	}

	/** Turns you to this direction and tells the server (before an action, the same as moving the mouse there). */
	private static void face(Minecraft mc, float yaw, float pitch) {
		EntityPlayerSP p = mc.player;
		p.rotationYaw += MathHelper.wrapDegrees(yaw - p.rotationYaw);
		p.rotationPitch = MathHelper.clamp(pitch, -90.0F, 90.0F);
		if (p.connection != null && (Float.isNaN(lastSentYaw) || Math.abs(MathHelper.wrapDegrees(p.rotationYaw - lastSentYaw)) > 0.5F
				|| Math.abs(p.rotationPitch - lastSentPitch) > 0.5F)) {
			p.connection.sendPacket(new CPacketPlayer.Rotation(p.rotationYaw, p.rotationPitch, p.onGround));
			lastSentYaw = p.rotationYaw;
			lastSentPitch = p.rotationPitch;
		}
	}

	/** Before attacking, mining, using or letting go of a bow: you face where the controller points. */
	public static void faceAim(Minecraft mc) {
		if (!VR.on() || mc.player == null) {
			return;
		}
		double[] act = VRBody.actionDirection(mc, 1.0F); // (the block you swing at, the bow's arrow, a throw)
		if (act != null) {
			face(mc, VR.yawOf(act), VR.pitchOf(act));
			return;
		}
		double[] o = new double[3], dir = new double[3];
		if (VR.aim(mc, 1.0F, o, dir)) {
			face(mc, VR.yawOf(dir), VR.pitchOf(dir));
		}
	}

	/** You look where your head looks (or, while attacking, using or drawing a bow, where your hand points). */
	private static void orient(Minecraft mc, float pt, int m) {
		EntityPlayerSP p = mc.player;
		if (p == null) {
			return;
		}
		double[] dir = new double[3], o = new double[3];
		boolean aiming = mc.currentScreen == null && (attack || use || p.isHandActive());
		double[] act = mc.currentScreen == null ? VRBody.actionDirection(mc, pt) : null;
		if (act != null) {
			dir = act;
		} else if (aiming && VR.aim(mc, pt, o, dir)) {
			// (set above)
		} else {
			VR.directionAt(VR.HEAD + 3, 0, 0, -1, dir);
		}
		p.rotationYaw += MathHelper.wrapDegrees(VR.yawOf(dir) - p.rotationYaw);
		p.rotationPitch = MathHelper.clamp(VR.pitchOf(dir), -90.0F, 90.0F);
	}

	/**
	 * Called by the game's movement code: the left stick walks where you look (or where the left hand points), and your
	 * arms walk, run, swim, climb and row (the same as the movement keys).
	 */
	public static void move(MovementInput in) {
		if (!VR.on()) {
			return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.currentScreen != null || mc.player == null) {
			return;
		}
		float s2 = 0, f2 = 0;
		double now = Math.toRadians(mc.player.rotationYaw);
		if (walkX != 0 || walkY != 0) {
			double[] dir = new double[3];
			int o = 1 - mainHand();
			if (VRModule.walkWithController() && VR.d[VR.HAND0 + o * VR.HAND_STRIDE] > 0.5F) {
				VR.directionAt(VR.HAND0 + o * VR.HAND_STRIDE + VR.H_AIM + 3, 0, 0, -1, dir);
			} else {
				VR.directionAt(VR.HEAD + 3, 0, 0, -1, dir);
			}
			double dr = Math.toRadians(VR.yawOf(dir)) - now;
			float s = -walkX, f = -walkY;
			s2 += (float) (s * Math.cos(dr) - f * Math.sin(dr));
			f2 += (float) (s * Math.sin(dr) + f * Math.cos(dr));
		}
		double[] arms = VRBody.wantedMove();
		if (arms != null) { // (a world direction: forward is (-sin yaw, cos yaw), left is (cos yaw, sin yaw))
			f2 += (float) ((arms[0] * -Math.sin(now) + arms[1] * Math.cos(now)) * arms[2]);
			s2 += (float) ((arms[0] * Math.cos(now) + arms[1] * Math.sin(now)) * arms[2]);
		}
		if (mc.player.getRidingEntity() instanceof net.minecraft.entity.item.EntityBoat) { // rowing
			int m = mainHand();
			boolean l = VRBody.rowingLeft(m), r = VRBody.rowingRight(m);
			in.forwardKeyDown |= l && r;
			in.rightKeyDown |= l && !r; // (the left paddle turns you right)
			in.leftKeyDown |= r && !l;
			if (l && r) {
				f2 += 1.0F;
			}
		}
		if (s2 == 0 && f2 == 0) {
			return;
		}
		in.moveStrafe = MathHelper.clamp(in.moveStrafe + s2, -1.0F, 1.0F);
		in.field_192832_b = MathHelper.clamp(in.field_192832_b + f2, -1.0F, 1.0F);
		in.forwardKeyDown |= f2 > 0.5F;
		in.backKeyDown |= f2 < -0.5F;
		in.leftKeyDown |= s2 > 0.5F;
		in.rightKeyDown |= s2 < -0.5F;
	}

	/** True while the stick moves or turns you (for the comfort vignette). */
	static boolean stickMoving() {
		return walkX != 0 || walkY != 0 || turnSpeed != 0;
	}
}
