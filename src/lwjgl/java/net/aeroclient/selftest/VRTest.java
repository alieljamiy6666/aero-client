package net.aeroclient.selftest;

import static net.aeroclient.selftest.SelfTest.log;
import static net.aeroclient.selftest.SelfTest.pause;
import static net.aeroclient.selftest.SelfTest.problem;
import static net.aeroclient.selftest.SelfTest.then;
import static net.aeroclient.selftest.SelfTest.until;

import java.util.List;

import net.aeroclient.vr.VR;
import net.aeroclient.vr.VRInput;
import net.aeroclient.vr.VRKeyboard;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.entity.monster.EntityHusk;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;

/**
 * TEST ONLY: VR (-Daero.selftest=vr) with a pretend headset: both eyes are drawn (side by side in the window),
 * menus are 1280x720, the sticks walk and turn, walking in your room walks you (not through walls), your head in a
 * block goes dark, the pointer clicks menus, X/Y/B open and close things, aiming reaches as far as a mouse would
 * (not farther), the trigger attacks, swinging hits, and leaving VR puts the screen back.
 */
final class VRTest {

	private static final Minecraft mc = Minecraft.getMinecraft();
	private static double x0, z0;
	private static float yaw0;
	private static int eyes0, hits0, wallZ;

	private VRTest() {
	}

	private static void expect(String what, boolean ok) {
		log("vr check: " + what + " = " + (ok ? "yes" : "NO"));
		if (!ok) {
			problem(what);
		}
	}

	/** Points the right controller at a spot in the world. */
	private static void aimAt(double x, double y, double z) {
		double[] o = new double[3], dir = new double[3];
		if (!VR.aim(mc, 1.0F, o, dir)) {
			problem("no right controller");
			return;
		}
		double dx = x - o[0], dy = y - o[1], dz = z - o[2];
		float mcYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		float mcPitch = (float) Math.toDegrees(Math.atan2(-dy, Math.sqrt(dx * dx + dz * dz)));
		float roomYaw = 180.0F - VR.testWorldYaw() - mcYaw; // (turning left is positive in the headset)
		AeroExtras.testAimYaw = MathHelper.wrapDegrees(roomYaw - AeroExtras.testHeadYaw);
		AeroExtras.testAimPitch = -mcPitch;
	}

	private static double[] ahead(double dist) {
		float yaw = mc.player.rotationYaw;
		return new double[] { mc.player.posX - Math.sin(Math.toRadians(yaw)) * dist, mc.player.posY,
				mc.player.posZ + Math.cos(Math.toRadians(yaw)) * dist };
	}

	private static String at(double[] p, double dy) {
		return String.format(java.util.Locale.ROOT, "%.2f %.2f %.2f", p[0], p[1] + dy, p[2]);
	}

	private static EntityHusk zombie() {
		List<EntityHusk> list = mc.world.getEntitiesWithinAABB(EntityHusk.class, mc.player.getEntityBoundingBox().expandXyz(8.0D));
		return list.isEmpty() ? null : list.get(0);
	}

	/** Points at a key on the VR keyboard and pulls the trigger. */
	private static void typeKey(String key) {
		then(() -> {
			double[] spot = VRKeyboard.testSpot(key);
			if (spot == null) {
				problem("no key " + key);
				return;
			}
			aimAt(spot[0], spot[1], spot[2]);
		});
		pause(4);
		then(() -> AeroExtras.testTrigger[1] = 1.0F);
		pause(3);
		then(() -> AeroExtras.testTrigger[1] = 0.0F);
		pause(4);
	}

	private static String chatText() {
		if (!(mc.currentScreen instanceof GuiChat)) {
			return "(no chat)";
		}
		try {
			java.lang.reflect.Field f = GuiChat.class.getDeclaredField("inputField");
			f.setAccessible(true);
			return ((net.minecraft.client.gui.GuiTextField) f.get(mc.currentScreen)).getText();
		} catch (Exception e) {
			return "(" + e + ")";
		}
	}

	private static void press(boolean[] buttons, int hand) {
		then(() -> buttons[hand] = true);
		pause(3);
		then(() -> buttons[hand] = false);
		pause(6);
	}

	static void plan() {
		then(() -> {
			mc.player.sendChatMessage("/gamemode creative");
			mc.player.sendChatMessage("/kill @e[type=!player]");
			mc.player.sendChatMessage("/time set 1000");
			mc.player.sendChatMessage("/weather clear");
			mc.player.sendChatMessage("/fill ~-15 ~ ~-15 ~15 ~10 ~15 air");
			mc.player.rotationPitch = 0;
			mc.ingameGUI.getChatGUI().clearChatMessages(true);
		});
		pause(30);

		// ---------------- into VR ----------------
		then(() -> {
			expect("the pause menu has no VR button without a headset", !VR.supported());
			AeroExtras.testVR = true;
			AeroExtras.testHeadYaw = 0;
			AeroExtras.testHeadPitch = 0;
			AeroExtras.testHeadX = AeroExtras.testHeadZ = 0;
			AeroExtras.testHeadY = 1.6F;
			mc.player.rotationYaw = 0.0F; // (facing south: "ahead" is +Z)
			mc.player.prevRotationYaw = 0.0F;
			yaw0 = 0.0F;
			VR.askToEnter();
		});
		until("VR to start", VR::on, 200);
		pause(20);
		then(() -> {
			expect("menus are 1280x720 in VR", mc.displayWidth == VR.GUI_W && mc.displayHeight == VR.GUI_H);
			expect("both eyes are drawn", VR.eyesDrawn >= 2 && AeroExtras.testVrEyes >= 2);
			expect("you still face the same way", Math.abs(MathHelper.wrapDegrees(mc.player.rotationYaw - yaw0)) < 2.0F);
			log("vr info " + AeroExtras.vrInfo());
			double[] pillar = ahead(4.0D), far = ahead(9.0D);
			mc.player.sendChatMessage("/setblock " + at(new double[] { pillar[0] + 1.5D, pillar[1], pillar[2] }, 0) + " stone");
			mc.player.sendChatMessage("/setblock " + at(new double[] { pillar[0] + 1.5D, pillar[1], pillar[2] }, 1) + " gold_block");
			mc.player.sendChatMessage("/setblock " + at(far, 1) + " diamond_block");
			mc.player.sendChatMessage("/setblock " + at(far, 0) + " stone");
			mc.player.inventory.currentItem = 0;
			mc.player.inventory.setInventorySlotContents(0, new net.minecraft.item.ItemStack(net.minecraft.init.Items.DIAMOND_SWORD));
			mc.player.inventory.offHandInventory.set(0, new net.minecraft.item.ItemStack(net.minecraft.init.Blocks.TORCH));
		});
		pause(30);
		// ---------------- reach: as far as a mouse, not farther ----------------
		then(() -> {
			double[] far = ahead(9.0D);
			aimAt(far[0], far[1] + 1.5D, far[2]);
		});
		pause(6);
		then(() -> {
			log("vr far aim: " + mc.objectMouseOver);
			expect("a block 9 away is out of reach",
					mc.objectMouseOver == null || mc.objectMouseOver.typeOfHit == RayTraceResult.Type.MISS);
			double[] near = ahead(4.0D);
			aimAt(near[0] + 1.5D, near[1] + 1.5D, near[2]);
		});
		pause(6);
		then(() -> {
			expect("a block 4 away is in reach",
					mc.objectMouseOver != null && mc.objectMouseOver.typeOfHit == RayTraceResult.Type.BLOCK);
			double[] z = ahead(2.6D);
			mc.player.sendChatMessage("/summon husk " + at(z, 0) + " {NoAI:1b,PersistenceRequired:1b,Rotation:[180f,0f]}");
		});
		pause(30);
		then(() -> {
			double[] g = ahead(2.0D);
			aimAt(g[0], g[1], g[2]); // the ground in front
		});
		pause(6);
		then(() -> log("SHOW VR playing"));
		pause(16);
		then(() -> {
			expect("pointing at the ground finds the block",
					mc.objectMouseOver != null && mc.objectMouseOver.typeOfHit == RayTraceResult.Type.BLOCK);
			// hands up in front of you: the sword in the right, the left empty (your arm)
			mc.player.inventory.offHandInventory.set(0, net.minecraft.item.ItemStack.field_190927_a);
			AeroExtras.testHeadPitch = -10.0F;
			AeroExtras.testAimPitch = 10.0F;
			AeroExtras.testAimYaw = 0.0F;
			for (int h = 0; h < 2; h++) {
				AeroExtras.testHandY[h] = 0.3F;
				AeroExtras.testHandZ[h] = -0.2F;
			}
		});
		pause(6);
		then(() -> log("SHOW VR hands"));
		pause(16);
		then(() -> {
			AeroExtras.testHeadPitch = 0.0F;
			for (int h = 0; h < 2; h++) {
				AeroExtras.testHandY[h] = 0.0F;
				AeroExtras.testHandZ[h] = 0.0F;
			}
		});
		pause(4);

		// ---------------- attacking with the trigger ----------------
		then(() -> {
			EntityHusk z = zombie();
			if (z == null) {
				problem("no zombie");
				return;
			}
			aimAt(z.posX, z.posY + 1.2D, z.posZ);
		});
		pause(6);
		then(() -> expect("pointing at the zombie finds it",
				mc.objectMouseOver != null && mc.objectMouseOver.typeOfHit == RayTraceResult.Type.ENTITY));
		then(() -> AeroExtras.testTrigger[1] = 1.0F);
		pause(4);
		then(() -> AeroExtras.testTrigger[1] = 0.0F);
		pause(20);
		then(() -> {
			EntityHusk z = zombie();
			expect("the trigger hits the zombie", z == null || z.getHealth() < z.getMaxHealth() || z.hurtTime > 0);
			log("vr zombie health " + (z == null ? "gone" : z.getHealth()));
		});

		// ---------------- swinging ----------------
		then(() -> {
			mc.player.sendChatMessage("/kill @e[type=husk]");
		});
		pause(10);
		then(() -> {
			double[] z = ahead(1.15D);
			mc.player.sendChatMessage("/summon husk " + at(z, 0) + " {NoAI:1b,PersistenceRequired:1b}");
			hits0 = VRInput.swingHits;
		});
		pause(30);
		then(() -> {
			AeroExtras.testAimYaw = 0;
			AeroExtras.testAimPitch = 0;
			AeroExtras.testHandX[1] = -0.7F;
			AeroExtras.testHandZ[1] = -0.35F;
			AeroExtras.testHandY[1] = 0.1F;
		});
		pause(4);
		then(() -> AeroExtras.testHandX[1] = 0.5F);
		pause(4);
		then(() -> {
			expect("swinging at the zombie hits it", VRInput.swingHits > hits0);
			AeroExtras.testHandX[1] = AeroExtras.testHandY[1] = AeroExtras.testHandZ[1] = 0;
			mc.player.sendChatMessage("/kill @e[type=husk]");
		});
		pause(10);

		// ---------------- the hotbar on your wrist ----------------
		then(() -> {
			mc.player.sendChatMessage("/gamemode survival");
			mc.player.inventory.setInventorySlotContents(1, new net.minecraft.item.ItemStack(net.minecraft.init.Items.IRON_PICKAXE));
			mc.player.inventory.setInventorySlotContents(2, new net.minecraft.item.ItemStack(net.minecraft.init.Blocks.CRAFTING_TABLE));
			mc.player.inventory.setInventorySlotContents(3, new net.minecraft.item.ItemStack(net.minecraft.init.Items.BREAD, 12));
			mc.player.inventory.currentItem = 0;
			AeroExtras.testHeadPitch = -40.0F; // look down at your left wrist
			AeroExtras.testLeftYaw = -90.0F; // the left controller across you, pointing right
			AeroExtras.testLeftPitch = 0.0F;
			AeroExtras.testHandX[0] = 0.22F;
			AeroExtras.testHandY[0] = 0.12F;
			AeroExtras.testHandZ[0] = 0.0F;
			AeroExtras.testAimPitch = -60.0F;
		});
		pause(30);
		then(() -> log("SHOW VR wrist hotbar"));
		pause(16);
		then(() -> {
			// touch slot 4 (the fifth) with the front of the right controller
			double[] spot = VR.testWristSlot(4), front = VR.testHandFront();
			double dx = spot[0] - front[0], dy = spot[1] - front[1], dz = spot[2] - front[2];
			double a = -Math.toRadians(VR.testWorldYaw());
			AeroExtras.testHandX[1] += (float) (dx * Math.cos(a) + dz * Math.sin(a));
			AeroExtras.testHandY[1] += (float) dy;
			AeroExtras.testHandZ[1] += (float) (-dx * Math.sin(a) + dz * Math.cos(a));
		});
		pause(6);
		then(() -> {
			expect("touching a slot on your wrist picks it", mc.player.inventory.currentItem == 4);
			AeroExtras.testHeadPitch = 0.0F;
			AeroExtras.testLeftYaw = 0.0F;
			AeroExtras.testLeftPitch = -10.0F;
			AeroExtras.testAimPitch = -10.0F;
			for (int h = 0; h < 2; h++) {
				AeroExtras.testHandX[h] = AeroExtras.testHandY[h] = AeroExtras.testHandZ[h] = 0.0F;
			}
			mc.player.inventory.currentItem = 0;
			mc.player.sendChatMessage("/gamemode creative");
		});
		pause(10);

		// ---------------- walking with the stick, turning ----------------
		then(() -> {
			x0 = mc.player.posX;
			z0 = mc.player.posZ;
			yaw0 = mc.player.rotationYaw;
			AeroExtras.testStickY[0] = -1.0F;
		});
		pause(20);
		then(() -> {
			AeroExtras.testStickY[0] = 0;
			double dx = mc.player.posX - x0, dz = mc.player.posZ - z0;
			double fx = -Math.sin(Math.toRadians(yaw0)), fz = Math.cos(Math.toRadians(yaw0));
			double along = dx * fx + dz * fz, side = Math.abs(dx * fz - dz * fx);
			log("vr walked " + along + " forward, " + side + " sideways");
			expect("the left stick walks where you look", along > 1.5D && side < 0.5D);
			yaw0 = mc.player.rotationYaw;
			AeroExtras.testStickX[1] = 1.0F;
		});
		pause(3);
		then(() -> AeroExtras.testStickX[1] = 0);
		pause(3);
		then(() -> {
			float turned = MathHelper.wrapDegrees(mc.player.rotationYaw - yaw0);
			log("vr turned " + turned);
			expect("the right stick snap-turns 30 degrees to the right", Math.abs(turned - 30.0F) < 2.0F);
		});

		// ---------------- walking in your room ----------------
		then(() -> {
			x0 = mc.player.posX;
			z0 = mc.player.posZ;
			AeroExtras.testHeadX += 0.6F;
		});
		pause(10);
		then(() -> {
			double moved = Math.sqrt((mc.player.posX - x0) * (mc.player.posX - x0) + (mc.player.posZ - z0) * (mc.player.posZ - z0));
			log("vr room walk moved " + moved);
			expect("walking 0.6 m in your room moves you 0.6 blocks", moved > 0.5D && moved < 0.7D);
			// a wall across your way (you face about +Z here), then walk into it in the room
			wallZ = MathHelper.floor(mc.player.posZ) + 2;
			int bx = MathHelper.floor(mc.player.posX), by = MathHelper.floor(mc.player.posY);
			mc.player.sendChatMessage("/fill " + (bx - 5) + " " + by + " " + wallZ + " " + (bx + 5) + " " + (by + 2) + " " + wallZ + " stone");
		});
		pause(20);
		then(() -> {
			x0 = mc.player.posX;
			z0 = mc.player.posZ;
			// (walk 2 m forward in the room, toward the wall)
			float ry = (float) Math.toRadians(AeroExtras.testHeadYaw);
			AeroExtras.testHeadX += (float) (-Math.sin(ry) * 2.0D);
			AeroExtras.testHeadZ += (float) (-Math.cos(ry) * 2.0D);
		});
		pause(24);
		then(() -> {
			log("vr walked into the wall: z " + z0 + " -> " + mc.player.posZ + " (wall at " + wallZ + ")");
			expect("walking in your room doesn't go through walls", mc.player.posZ < wallZ - 0.29D);
			expect("and your view stays out of the wall", !VR.testEyeInWall());
			double[] w = ahead(0.0D);
			log("vr (" + w[0] + ")");
			mc.player.sendChatMessage("/fill ~-4 ~ ~-4 ~4 ~3 ~4 air");
		});
		pause(10);

		// ---------------- head in a block: dark ----------------
		then(() -> AeroExtras.testHeadY = -0.35F);
		pause(6);
		then(() -> expect("your head in the ground goes dark", VR.testEyeInWall()));
		then(() -> log("SHOW VR head in a block"));
		pause(16);
		then(() -> AeroExtras.testHeadY = 1.6F);
		pause(6);

		// ---------------- menus: Y, pointing, clicking ----------------
		press(AeroExtras.testB, 0); // Y: the pause menu
		until("the pause menu", () -> mc.currentScreen instanceof GuiIngameMenu, 60);
		pause(10);
		then(() -> {
			double[] spot = VR.testScreenSpot(0.5D, 0.5D, 1.0F);
			aimAt(spot[0], spot[1], spot[2]);
		});
		pause(6);
		then(() -> {
			int w = mc.scaledResolution.getScaledWidth(), h = mc.scaledResolution.getScaledHeight();
			log("vr pointer " + VR.testPointerX() + "," + VR.testPointerY() + " of " + w + "x" + h);
			expect("the pointer is in the middle of the menu", Math.abs(VR.testPointerX() - w / 2) <= 3 && Math.abs(VR.testPointerY() - h / 2) <= 3);
		});
		then(() -> log("SHOW VR pause menu"));
		pause(16);
		then(() -> {
			int w = mc.scaledResolution.getScaledWidth(), h = mc.scaledResolution.getScaledHeight();
			double bx = w / 2.0D, by = h / 4.0D + 24 - 16 + 10; // "Back to Game"
			double[] spot = VR.testScreenSpot(bx / w, by / h, 1.0F);
			aimAt(spot[0], spot[1], spot[2]);
		});
		pause(6);
		then(() -> AeroExtras.testTrigger[1] = 1.0F);
		pause(3);
		then(() -> AeroExtras.testTrigger[1] = 0.0F);
		pause(10);
		then(() -> expect("clicking Back to Game with the pointer closes the menu", mc.currentScreen == null));

		press(AeroExtras.testA, 0); // X: the inventory
		until("the inventory", () -> mc.currentScreen instanceof GuiContainer, 60);
		pause(10);
		then(() -> {
			double[] spot = VR.testScreenSpot(0.42D, 0.45D, 1.0F);
			aimAt(spot[0], spot[1], spot[2]);
		});
		pause(6);
		then(() -> log("SHOW VR inventory"));
		pause(16);
		press(AeroExtras.testB, 1); // B: back
		pause(6);
		then(() -> expect("B closes the inventory", mc.currentScreen == null));

		// ---------------- the VR keyboard: typing in chat with the laser ----------------
		then(() -> mc.displayGuiScreen(new GuiChat()));
		pause(10);
		then(() -> expect("the keyboard comes up by itself for chat", VRKeyboard.testFull()));
		typeKey("h");
		typeKey("i");
		then(() -> expect("the keyboard typed \"hi\" into chat (" + chatText() + ")", "hi".equals(chatText())));
		then(() -> {
			double[] spot = VRKeyboard.testSpot("j");
			aimAt(spot[0], spot[1], spot[2]);
		});
		pause(6);
		then(() -> log("SHOW VR keyboard"));
		pause(16);
		typeKey("BACK");
		then(() -> expect("Del takes a letter away (" + chatText() + ")", "h".equals(chatText())));
		typeKey("HIDE");
		then(() -> expect("Hide puts the keyboard away (the small tab stays)", !VRKeyboard.testFull() && VRKeyboard.testShown()));
		typeKey("TAB");
		then(() -> expect("the Keyboard tab opens it again", VRKeyboard.testFull()));
		press(AeroExtras.testB, 1); // B: close chat
		pause(6);
		then(() -> expect("B closes chat, and the keyboard goes with it", mc.currentScreen == null && !VRKeyboard.testShown()));

		// ---------------- the HUD follows, out of VR ----------------
		then(() -> {
			eyes0 = VR.eyesDrawn;
			AeroExtras.testHeadYaw = 50.0F;
			AeroExtras.testAimYaw = 0;
			AeroExtras.testAimPitch = -20;
		});
		pause(30);
		then(() -> {
			expect("it keeps drawing", VR.eyesDrawn > eyes0 + 10);
			AeroExtras.testHeadYaw = 0;
		});
		pause(20);
		// ---------------- Save and Quit with the laser: the title screen, with Aero Client's place around you ----------------
		press(AeroExtras.testB, 0);
		until("the pause menu again", () -> mc.currentScreen instanceof GuiIngameMenu, 60);
		pause(10);
		then(() -> {
			int w = mc.scaledResolution.getScaledWidth(), h = mc.scaledResolution.getScaledHeight();
			double[] spot = VR.testScreenSpot(0.5D, (h / 4.0D + 120 - 16 + 10) / h, 1.0F); // "Save and Quit to Title"
			aimAt(spot[0], spot[1], spot[2]);
		});
		pause(6);
		then(() -> AeroExtras.testTrigger[1] = 1.0F);
		pause(3);
		then(() -> AeroExtras.testTrigger[1] = 0.0F);
		until("the title screen", () -> mc.world == null && mc.currentScreen != null
				&& mc.currentScreen.getClass().getSimpleName().contains("MainMenu"), 600);
		pause(40);
		then(() -> {
			expect("still in VR on the title screen", VR.on());
			double[] spot = VR.testScreenSpot(0.5D, 0.5D, 1.0F);
			aimAt(spot[0], spot[1], spot[2]);
		});
		pause(6);
		then(() -> log("SHOW VR title screen"));
		pause(16);
		then(() -> {
			AeroExtras.testHeadYaw = 150.0F; // look behind you: Aero Client's place all around
			AeroExtras.testHeadPitch = 10.0F;
		});
		pause(10);
		then(() -> log("SHOW VR title screen behind you"));
		pause(16);
		then(() -> {
			AeroExtras.testHeadYaw = 0.0F;
			AeroExtras.testHeadPitch = 0.0F;
		});
		pause(6);
		then(() -> AeroExtras.vrExit());
		until("VR to end", () -> !VR.on(), 60);
		pause(10);
		then(() -> {
			expect("leaving VR puts the screen size back", mc.displayWidth != VR.GUI_W || mc.displayHeight != VR.GUI_H);
			AeroExtras.testVR = false;
		});
		pause(10);
		then(() -> log("SHOW VR back to the screen"));
		pause(16);
		then(() -> log("DONE: " + SelfTest.problems + " problems"));
		pause(20);
		then(() -> mc.shutdown());
	}
}
