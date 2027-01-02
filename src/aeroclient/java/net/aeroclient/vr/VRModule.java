package net.aeroclient.vr;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.ButtonSetting;
import net.aeroclient.module.setting.ModeSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.lax1dude.eaglercraft.internal.AeroExtras;

/**
 * VR settings (Meta Quest 2, 3, 3S and other headsets, in the headset's browser). Turning this off stops VR from
 * starting.
 */
public class VRModule extends Module {

	private static VRModule instance;

	private final ButtonSetting enter = add(new ButtonSetting("Enter VR",
			"Play in your VR headset. Open Aero Client in the headset's browser (like the Quest Browser) first.",
			VR::askToEnter));
	private final BooleanSetting button = add(new BooleanSetting("Show Enter VR Button",
			"On a VR headset, show a blue Enter VR button in the corner of the screen.", true));
	private final ModeSetting sharpness = add(new ModeSetting("Sharpness",
			"How many pixels the headset gets. Auto picks for your headset (a bit lower on a Quest 2 so it stays smooth). "
					+ "Used the next time you enter VR.",
			"Auto", "Auto", "Smooth", "Balanced", "Sharp", "Sharpest"));
	private final ModeSetting screen = add(new ModeSetting("Screen Size",
			"How big the floating menu screen is.", "Big", "Small", "Medium", "Big", "Huge"));
	private final ModeSetting turning = add(new ModeSetting("Turning",
			"How the right stick turns you. Snap turns in steps (easiest on your stomach).", "Snap", "Snap", "Smooth"));
	private final NumberSetting snapAngle = add(new NumberSetting("Snap Angle", "Degrees for each snap turn.", 30, 15, 90, 15));
	private final NumberSetting smoothSpeed = add(new NumberSetting("Smooth Turn Speed", "Degrees per second.", 120, 30, 360, 10));
	private final ModeSetting height = add(new ModeSetting("Height",
			"Real Size: you're your real height. Steve's Height: the world is scaled so your eyes are where Steve's are. "
					+ "Seated: for playing sitting down.",
			"Real Size", "Real Size", "Steve's Height", "Seated"));
	private final ButtonSetting resetHeight = add(new ButtonSetting("Reset Height",
			"Stand (or sit) the way you'll play, then press this while in VR.", VR::resetHeight));
	private final ModeSetting hotbar = add(new ModeSetting("Hotbar",
			"On Your Wrist: the hotbar, hearts, food and XP lie on your other arm, facing you (touch a slot with "
					+ "your pointing hand to pick it, or push the right stick up or down). In Front: they float in front of you "
					+ "with the rest of the HUD.",
			"On Your Wrist", "On Your Wrist", "In Front"));
	private final ModeSetting hudMods = add(new ModeSetting("HUD Mods",
			"On Your Watch: FPS, CPS, TPS, ping, coordinates and the other HUD mods are on the wrist of the hand you "
					+ "point with (look at it like a watch). In Front: on the floating screen, where you placed them.",
			"On Your Watch", "On Your Watch", "In Front"));
	private final ModeSetting walk = add(new ModeSetting("Walk Direction",
			"The left stick walks where you look, or where your left controller points.", "Head", "Head", "Controller"));
	private final BooleanSetting leftHanded = add(new BooleanSetting("Left-Handed",
			"Swap the hands: the left controller attacks and points.", false));
	private final BooleanSetting swing = add(new BooleanSetting("Swing to Hit",
			"Swing your hand at a mob to hit it (same reach and cooldown as clicking).", true));
	private final BooleanSetting swingMine = add(new BooleanSetting("Swing to Mine",
			"Swing your tool (or fist) into a block to mine it, the same speed and reach as holding attack on it.", true));
	private final BooleanSetting armMoves = add(new BooleanSetting("Move With Your Arms",
			"Swing both arms like running to walk (faster swings sprint), swim with breaststrokes, row boats with your "
					+ "arms, and hold the grip on a ladder to hang on (pull down to climb).", true));
	private final BooleanSetting bow = add(new BooleanSetting("Two-Hand Bow",
			"Hold a bow, pull its string back with your other hand's trigger, and let go to shoot.", true));
	private final BooleanSetting handUse = add(new BooleanSetting("Use Things With Your Hands",
			"Push doors and gates open, flip levers, eat and drink at your mouth, put armor on where it goes, dip a bucket, "
					+ "feed and pet animals, and reach over your shoulder for your backpack (squeeze the grip there).", true));
	private final BooleanSetting handContainers = add(new BooleanSetting("Chests and Tables in the World",
			"Chests, crafting tables, furnaces and enchanting tables open right there in the world: lift a chest's lid or "
					+ "touch a table and pull the trigger; then touch or point at a slot and pull the trigger.", true));
	private final BooleanSetting throwing = add(new BooleanSetting("Throwing",
			"Hold the grip and throw to throw snowballs, eggs, ender pearls and potions (tools and weapons fly out of your "
					+ "hand). Flick a fishing rod to cast it, and yank it to reel in.", true));
	private final BooleanSetting vignette = add(new BooleanSetting("Comfort Vignette",
			"Darken the edges of your view while the stick moves or turns you. Helps with motion sickness.", true));
	private final BooleanSetting haptics = add(new BooleanSetting("Vibration",
			"The controllers buzz a little when you hit, mine or click.", true));

	public VRModule() {
		super("VR", "Play in a VR headset (Meta Quest 2, 3, 3S and more) at real size, with your hands.",
				Category.RENDER, 0);
		instance = this;
		enabledByDefault();
		this.button.onChange(v -> AeroExtras.vrShowButton(v && isEnabled()));
	}

	@Override
	protected void onEnable() {
		AeroExtras.vrShowButton(showButton());
	}

	@Override
	protected void onDisable() {
		AeroExtras.vrShowButton(false);
		if (VR.on()) {
			VR.exit();
		}
	}

	static boolean allowed() {
		return instance == null || instance.isEnabled();
	}

	static boolean showButton() {
		return instance == null || (instance.isEnabled() && instance.button.get());
	}

	/** The headset's pixels (a scale), or -1 for Auto (the headset picks). */
	static float sharpness() {
		String s = instance == null ? "Auto" : instance.sharpness.get();
		return "Smooth".equals(s) ? 0.5F : "Balanced".equals(s) ? 0.7F : "Sharp".equals(s) ? 0.85F : "Sharpest".equals(s) ? 1.0F : -1.0F;
	}

	/** The floating menu screen: width and distance (meters). */
	static float[] screenSize() {
		String s = instance == null ? "Big" : instance.screen.get();
		return "Small".equals(s) ? new float[] { 1.2F, 1.6F } : "Medium".equals(s) ? new float[] { 1.5F, 1.7F }
				: "Huge".equals(s) ? new float[] { 2.9F, 2.4F } : new float[] { 2.0F, 1.9F };
	}

	static boolean snapTurn() {
		return instance == null || instance.turning.is("Snap");
	}

	static float snapAngle() {
		return instance == null ? 30.0F : instance.snapAngle.getFloat();
	}

	static float smoothSpeed() {
		return instance == null ? 120.0F : instance.smoothSpeed.getFloat();
	}

	static String heightMode() {
		return instance == null ? "Real Size" : instance.height.get();
	}

	static boolean wristHotbar() {
		return instance == null || instance.hotbar.is("On Your Wrist");
	}

	static boolean swingToMine() {
		return instance == null || instance.swingMine.isOn();
	}

	static boolean armMoves() {
		return instance == null || instance.armMoves.isOn();
	}

	static boolean twoHandBow() {
		return instance == null || instance.bow.isOn();
	}

	private static boolean immersiveTest;

	/** Self-test: turns the hand features on even if their settings are off. */
	public static void testImmersive(boolean on) {
		immersiveTest = on;
	}

	static boolean handUse() {
		return immersiveTest || instance == null || instance.handUse.isOn();
	}

	static boolean handContainers() {
		return immersiveTest || instance == null || instance.handContainers.isOn();
	}

	static boolean throwing() {
		return instance == null || instance.throwing.isOn();
	}

	static boolean hudWatch() {
		return instance == null || instance.hudMods.is("On Your Watch");
	}

	static boolean walkWithController() {
		return instance != null && instance.walk.is("Controller");
	}

	static boolean leftHanded() {
		return instance != null && instance.leftHanded.get();
	}

	static boolean swingToHit() {
		return instance == null || instance.swing.get();
	}

	static boolean vignette() {
		return instance == null || instance.vignette.get();
	}

	static boolean haptics() {
		return instance == null || instance.haptics.get();
	}
}
