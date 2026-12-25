package net.aeroclient.selftest;

import static net.aeroclient.selftest.SelfTest.log;
import static net.aeroclient.selftest.SelfTest.pause;
import static net.aeroclient.selftest.SelfTest.problem;
import static net.aeroclient.selftest.SelfTest.show;
import static net.aeroclient.selftest.SelfTest.then;

import net.aeroclient.AeroClient;
import net.aeroclient.challenges.AeroChallengesScreen;
import net.aeroclient.challenges.Challenges;
import net.aeroclient.challenges.SeasonalEvent;
import net.aeroclient.input.Controller;
import net.aeroclient.module.Module;
import net.aeroclient.module.cosmetics.HatsModule;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.Setting;
import net.aeroclient.photo.AeroPhotoModeScreen;
import net.aeroclient.photo.AeroPhotoPreviewScreen;
import net.aeroclient.photo.PhotoMode;
import net.aeroclient.screenshot.Screenshots;
import net.lax1dude.eaglercraft.GamepadConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** TEST ONLY: Batch 5 (Photo Mode, Challenges, Seasonal Events, Accessibility, Controller) in the self-test world. */
final class FunTest {

	private static final Minecraft mc = Minecraft.getMinecraft();
	private static int photosBefore;
	private static long placedBefore;
	private static double startX, startZ;
	private static float startYaw;
	private static int scaleBefore;

	private FunTest() {
	}

	private static void expect(String what, boolean ok) {
		log("fun check: " + what + " = " + (ok ? "yes" : "NO"));
		if (!ok) {
			problem(what);
		}
	}

	private static void setting(String module, String name, boolean on) {
		Module m = AeroClient.MODULES.getModule(module);
		for (Setting<?> s : m.getSettings()) {
			if (s.getName().equals(name)) {
				((BooleanSetting) s).set(on);
			}
		}
	}

	static void plan() {
		then(() -> {
			mc.player.sendChatMessage("/gamemode creative");
			mc.player.sendChatMessage("/kill @e[type=!player]");
			mc.player.sendChatMessage("/time set 1000");
			Module hb = AeroClient.MODULES.getModule("AeroHitbox");
			if (hb != null) {
				hb.setEnabled(false);
			}
		});
		pause(30);
		then(() -> mc.ingameGUI.getChatGUI().clearChatMessages(true));

		// Photo Mode: the camera in front of you, a look and a frame, saved to the gallery
		then(() -> {
			photosBefore = Screenshots.list().size();
			mc.player.rotationYaw = 0.0F;
			mc.player.rotationPitch = 0.0F;
			mc.displayGuiScreen(new AeroPhotoModeScreen());
			PhotoMode.turn(25.0F, 5.0F);
		});
		pause(20);
		then(() -> expect("photo mode camera on", PhotoMode.active() && mc.gameSettings.hideGUI));
		then(() -> log("SHOW Photo Mode"));
		pause(16);
		then(() -> {
			AeroPhotoPreviewScreen.choose(4, 2, true); // Old Photo, Instant Photo, dark corners
			((AeroPhotoModeScreen) mc.currentScreen).takePhoto();
		});
		pause(20);
		then(() -> expect("photo preview open", mc.currentScreen instanceof AeroPhotoPreviewScreen));
		then(() -> log("SHOW Photo Mode: your photo"));
		pause(16);
		then(() -> ((AeroPhotoPreviewScreen) mc.currentScreen).save());
		pause(60);
		then(() -> {
			expect("photo saved to the gallery", Screenshots.list().size() == photosBefore + 1);
			expect("photo mode off after saving", !PhotoMode.active() && !mc.gameSettings.hideGUI);
		});

		// Challenges: real block placing counts; finishing today's and the event's
		then(() -> {
			placedBefore = Challenges.totalOf("placed");
			mc.player.sendChatMessage("/replaceitem entity @p slot.hotbar." + mc.player.inventory.currentItem + " snow");
		});
		pause(15);
		then(() -> {
			BlockPos ground = new BlockPos(mc.player).add(2, -1, -3);
			mc.playerController.processRightClickBlock(mc.player, mc.world, ground, EnumFacing.UP,
					new Vec3d(ground.getX() + 0.5, ground.getY() + 1.0, ground.getZ() + 0.5), EnumHand.MAIN_HAND);
		});
		pause(10);
		then(() -> expect("placing a block counts", Challenges.totalOf("placed") == placedBefore + 1));
		show("Challenges: today", () -> new AeroChallengesScreen(null));
		then(() -> {
			Challenges.Challenge[] today = Challenges.today();
			Challenges.testAdd(today[0].goal, today[0].target);
			log("finished: " + today[0].title);
		});
		pause(10);
		then(() -> expect("first daily challenge done", Challenges.dailyDone(0)));
		then(() -> expect("first badge earned", Challenges.hasBadge("first")));
		then(() -> {
			SeasonalEvent ev = SeasonalEvent.current();
			expect("an event is on (Dec 25: Winter Wonderland)", ev != null && "winter".equals(ev.key));
			if (ev != null) {
				for (Challenges.Challenge c : ev.challenges()) {
					Challenges.testAdd(c.goal, c.target);
				}
			}
		});
		pause(10);
		then(() -> expect("Santa Hat unlocked", Challenges.unlocked("Santa Hat")));
		show("Challenges: event", () -> new AeroChallengesScreen(null, true));
		then(() -> {
			mc.displayGuiScreen(new AeroChallengesScreen(null));
		});
		pause(4);
		then(() -> {
			try { // the Badges tab
				java.lang.reflect.Field f = AeroChallengesScreen.class.getDeclaredField("tab");
				f.setAccessible(true);
				f.setInt(null, 2);
			} catch (Exception e) {
				problem("badges tab: " + e);
			}
		});
		pause(10);
		then(() -> log("SHOW Challenges: badges"));
		pause(16);
		then(() -> {
			HatsModule.wear("Santa Hat");
			mc.displayGuiScreen(null);
			mc.gameSettings.thirdPersonView = 2;
		});
		pause(30);
		then(() -> log("SHOW Santa Hat"));
		pause(16);
		then(() -> mc.gameSettings.thirdPersonView = 0);
		show("Wardrobe with event hats", () -> new net.aeroclient.gui.AeroWardrobeScreen(null));

		// Accessibility: easy-read text and high-contrast menus
		then(() -> {
			Module a = AeroClient.MODULES.getModule("Accessibility");
			a.setEnabled(true);
			setting("Accessibility", "Easy-Read Text", true);
			setting("Accessibility", "High-Contrast Menus", true);
		});
		pause(4);
		show("Accessibility: easy-read and high contrast", () -> new AeroChallengesScreen(null));
		then(() -> {
			setting("Accessibility", "Easy-Read Text", false);
			setting("Accessibility", "High-Contrast Menus", false);
			AeroClient.MODULES.getModule("Accessibility").setEnabled(false);
			mc.displayGuiScreen(null);
		});
		pause(4);
		// Bigger Text sets the GUI scale to Auto, and turning it off puts your own scale back
		then(() -> {
			scaleBefore = mc.gameSettings.guiScale;
			mc.gameSettings.guiScale = 2;
			AeroClient.MODULES.getModule("Accessibility").setEnabled(true);
			setting("Accessibility", "Bigger Text", true);
		});
		pause(3);
		then(() -> {
			expect("Bigger Text sets the GUI scale to Auto", mc.gameSettings.guiScale == 0);
			setting("Accessibility", "Bigger Text", false);
		});
		pause(3);
		then(() -> {
			expect("turning Bigger Text off puts the GUI scale back", mc.gameSettings.guiScale == 2);
			AeroClient.MODULES.getModule("Accessibility").setEnabled(false);
			mc.gameSettings.guiScale = scaleBefore;
			mc.gameSettings.saveOptions();
		});
		pause(3);

		// Controller: a pretend controller walks, looks, jumps, opens the inventory and closes it
		then(() -> {
			Controller.testMode = true;
			startX = mc.player.posX;
			startZ = mc.player.posZ;
			startYaw = mc.player.rotationYaw;
			Controller.testSticks(0.0F, -1.0F, 0.6F, 0.0F); // walk forward, turn right
		});
		pause(20);
		then(() -> {
			Controller.testSticks(0, 0, 0, 0);
			double moved = Math.sqrt((mc.player.posX - startX) * (mc.player.posX - startX)
					+ (mc.player.posZ - startZ) * (mc.player.posZ - startZ));
			log("controller: moved " + moved + ", turned " + (mc.player.rotationYaw - startYaw));
			expect("left stick walks", moved > 1.0D);
			expect("right stick looks", Math.abs(mc.player.rotationYaw - startYaw) > 5.0F);
			Controller.testButton(GamepadConstants.GAMEPAD_X, true);
			Controller.testButton(GamepadConstants.GAMEPAD_X, false);
		});
		pause(6);
		then(() -> {
			expect("X opens the inventory", mc.currentScreen instanceof GuiContainer);
			Controller.testSticks(0.5F, 0.3F, 0, 0); // the menu cursor
		});
		pause(10);
		then(() -> {
			Controller.testSticks(0, 0, 0, 0);
			expect("the menu cursor is on", Controller.cursorOn());
			log("SHOW Controller: inventory cursor");
		});
		pause(16);
		then(() -> {
			Controller.testButton(GamepadConstants.GAMEPAD_B, true);
			Controller.testButton(GamepadConstants.GAMEPAD_B, false);
		});
		pause(6);
		then(() -> {
			expect("B closes the menu", mc.currentScreen == null);
			Controller.testMode = false;
		});
		then(() -> log("DONE: " + SelfTest.problems + " problems"));
		pause(20);
		then(() -> mc.shutdown());
	}

	static ItemStack unused() {
		return new ItemStack(Blocks.SNOW);
	}
}
