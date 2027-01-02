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
	private static int eyes0, hits0, wallZ, slotBefore, mines0, throws0, arrows0;
	private static int[] mineAt;
	private static double y0;
	private static int climbY;
	private static int[] pool;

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

	/** Puts an item in a hotbar slot on both sides (creative mode: like picking it from the creative inventory). */
	private static void give(int slot, net.minecraft.item.ItemStack stack) {
		mc.player.inventory.setInventorySlotContents(slot, stack);
		mc.playerController.sendSlotPacket(stack, 36 + slot);
	}

	private static long motionStart;

	/** Moves the pretend controllers every frame (seconds since now), like a real swing or throw. */
	private static void motion(java.util.function.DoubleConsumer f) {
		motionStart = System.nanoTime();
		AeroExtras.testVrEachFrame = () -> f.accept((System.nanoTime() - motionStart) / 1.0E9D);
	}

	private static void stopMotion() {
		AeroExtras.testVrEachFrame = null;
		for (int h = 0; h < 2; h++) {
			AeroExtras.testHandX[h] = AeroExtras.testHandY[h] = AeroExtras.testHandZ[h] = 0.0F;
			AeroExtras.testTrigger[h] = AeroExtras.testGrip[h] = 0.0F;
		}
		AeroExtras.testAimYaw = 0.0F;
		AeroExtras.testAimPitch = -10.0F;
		AeroExtras.testLeftYaw = 0.0F;
		AeroExtras.testLeftPitch = -10.0F;
	}

	/** Room offsets (for testHandX/Z) that move a hand by this much in the world. */
	private static double[] roomDelta(double dx, double dz) {
		double a = -Math.toRadians(VR.testWorldYaw());
		return new double[] { dx * Math.cos(a) + dz * Math.sin(a), -dx * Math.sin(a) + dz * Math.cos(a) };
	}

	private static <T extends net.minecraft.entity.Entity> int count(Class<T> type) {
		return mc.world.getEntitiesWithinAABB(type, mc.player.getEntityBoundingBox().expandXyz(24.0D)).size();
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
			AeroExtras.testHeadPitch = -40.0F; // look down at your left arm, held across you like a watch
			AeroExtras.testLeftYaw = -90.0F; // (the left controller pointing right)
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

		// ---------------- the hotbar: the right stick scrolls it (and a hand resting on it doesn't undo that) ----------------
		then(() -> {
			mc.player.inventory.currentItem = 0;
			AeroExtras.testStickY[1] = 1.0F;
		});
		pause(4);
		then(() -> {
			expect("pushing the right stick down picks the next slot", mc.player.inventory.currentItem == 1);
			expect("and doesn't turn you", Math.abs(MathHelper.wrapDegrees(mc.player.rotationYaw - yaw0)) < 45.0F);
		});
		pause(16);
		then(() -> {
			log("vr hotbar after holding the stick: " + mc.player.inventory.currentItem);
			expect("holding the stick keeps going", mc.player.inventory.currentItem >= 3);
			AeroExtras.testStickY[1] = 0.0F;
		});
		pause(4);
		then(() -> {
			AeroExtras.testStickY[1] = -1.0F;
			slotBefore = mc.player.inventory.currentItem;
		});
		pause(3);
		then(() -> {
			AeroExtras.testStickY[1] = 0.0F;
			expect("pushing it up goes back a slot", mc.player.inventory.currentItem == (slotBefore + 8) % 9);
		});

		// ---------------- the HUD mods on a watch on your pointing hand ----------------
		then(() -> {
			net.aeroclient.module.Module fps = net.aeroclient.AeroClient.MODULES.getModule("FPS");
			net.aeroclient.module.Module cps = net.aeroclient.AeroClient.MODULES.getModule("CPS Counter");
			net.aeroclient.module.Module tps = net.aeroclient.AeroClient.MODULES.getModule("Server TPS");
			for (net.aeroclient.module.Module mod : new net.aeroclient.module.Module[] { fps, cps, tps }) {
				if (mod != null) {
					mod.setEnabled(true);
				}
			}
			expect("the FPS mod is there", fps != null);
			mc.player.inventory.currentItem = 0;
			AeroExtras.testHeadPitch = -30.0F; // look at your right wrist, raised across in front of you like a watch
			AeroExtras.testAimYaw = 75.0F;
			AeroExtras.testAimPitch = 10.0F;
			AeroExtras.testHandX[1] = -0.18F;
			AeroExtras.testHandY[1] = 0.12F;
			AeroExtras.testHandZ[1] = 0.02F;
		});
		pause(20);
		then(() -> {
			log("vr watch: " + net.aeroclient.hud.HudWatch.count + " HUD mods, " + net.aeroclient.hud.HudWatch.width + "x"
					+ net.aeroclient.hud.HudWatch.height);
			expect("the HUD mods are on the watch", net.aeroclient.hud.HudWatch.on && net.aeroclient.hud.HudWatch.count >= 2);
			expect("looking at your wrist shows the watch", VR.testWatchAlpha() > 0.5F);
			log("SHOW VR watch");
		});
		pause(16);
		then(() -> {
			AeroExtras.testHeadPitch = 0.0F;
			stopMotion();
		});
		pause(6);

		// ---------------- swing your pickaxe into a block to mine it ----------------
		then(() -> mc.player.sendChatMessage("/fill ~-5 ~ ~-3 ~5 ~4 ~16 air")); // (a clear space ahead, you face +Z)
		pause(8);
		then(() -> {
			mc.player.inventory.currentItem = 1; // (the iron pickaxe)
			double[] b = ahead(1.6D);
			mineAt = new int[] { MathHelper.floor(b[0]), MathHelper.floor(mc.player.posY + 1.0D), MathHelper.floor(b[2]) };
			// (three blocks side by side, so your right hand's swing goes into one of them wherever you stand)
			mc.player.sendChatMessage("/fill " + (mineAt[0] - 1) + " " + mineAt[1] + " " + mineAt[2] + " " + (mineAt[0] + 1) + " "
					+ mineAt[1] + " " + mineAt[2] + " stone");
		});
		pause(10);
		then(() -> {
			mines0 = net.aeroclient.vr.VRBody.swingMines;
			net.aeroclient.vr.VRBody.testTopSpeed = 0;
			// (a quick stab forward from your chest into the stone)
			motion(t -> {
				double reach = Math.min(1.0D, t * 4.0D);
				float yaw = (float) Math.toRadians(AeroExtras.testHeadYaw);
				AeroExtras.testHandZ[1] = (float) (-Math.cos(yaw) * reach);
				AeroExtras.testHandX[1] = (float) (-Math.sin(yaw) * reach);
				AeroExtras.testHandY[1] = 0.25F;
				AeroExtras.testAimPitch = 0.0F;
			});
		});
		pause(16);
		then(() -> {
			boolean gone = false;
			for (int dx = -1; dx <= 1; dx++) {
				gone |= mc.world.isAirBlock(new net.minecraft.util.math.BlockPos(mineAt[0] + dx, mineAt[1], mineAt[2]));
			}
			log("vr swing mines " + (net.aeroclient.vr.VRBody.swingMines - mines0) + ", block gone " + gone + ", tool speed "
					+ net.aeroclient.vr.VRBody.testTopSpeed + ", tool end " + net.aeroclient.vr.VRBody.testLastTip + ", block "
					+ mineAt[0] + " " + mineAt[1] + " " + mineAt[2] + ", you " + mc.player.posX + " " + mc.player.posY + " "
					+ mc.player.posZ + " yaw " + mc.player.rotationYaw);
			expect("swinging your pickaxe into a block mines it", net.aeroclient.vr.VRBody.swingMines > mines0 && gone);
			stopMotion();
			mc.player.sendChatMessage("/fill " + (mineAt[0] - 1) + " " + mineAt[1] + " " + mineAt[2] + " " + (mineAt[0] + 1) + " "
					+ mineAt[1] + " " + mineAt[2] + " air");
		});
		pause(6);

		// ---------------- swinging both arms runs (VR swing sprint) ----------------
		then(() -> {
			x0 = mc.player.posX;
			z0 = mc.player.posZ;
			yaw0 = mc.player.rotationYaw;
			motion(t -> {
				float a = (float) (Math.sin(t * Math.PI * 2.0D * 1.7D) * 0.24D);
				AeroExtras.testHandY[0] = a;
				AeroExtras.testHandY[1] = -a;
			});
		});
		pause(30);
		then(() -> {
			double dx = mc.player.posX - x0, dz = mc.player.posZ - z0;
			double fx = -Math.sin(Math.toRadians(yaw0)), fz = Math.cos(Math.toRadians(yaw0));
			double along = dx * fx + dz * fz;
			log("vr arm-swing ran " + along + " forward, sprinting " + mc.player.isSprinting() + ", strongest swing "
					+ net.aeroclient.vr.VRBody.testMaxEnergy);
			expect("swinging your arms runs forward", along > 2.5D);
			expect("fast swings sprint", mc.player.isSprinting());
			stopMotion();
		});
		pause(10);
		then(() -> {
			x0 = mc.player.posX;
			z0 = mc.player.posZ;
		});
		pause(10);
		then(() -> expect("and you stop when your arms stop",
				Math.abs(mc.player.posX - x0) + Math.abs(mc.player.posZ - z0) < 0.3D));

		// ---------------- throwing a snowball ----------------
		then(() -> {
			give(5, new net.minecraft.item.ItemStack(net.minecraft.init.Items.SNOWBALL, 16));
			mc.player.inventory.currentItem = 5;
			throws0 = count(net.minecraft.entity.projectile.EntitySnowball.class);
			AeroExtras.testGrip[1] = 1.0F;
		});
		pause(4);
		then(() -> motion(t -> {
			double d = Math.min(0.7D, t * 5.0D);
			float yaw = (float) Math.toRadians(AeroExtras.testHeadYaw);
			AeroExtras.testHandZ[1] = (float) (-Math.cos(yaw) * d);
			AeroExtras.testHandX[1] = (float) (-Math.sin(yaw) * d);
			AeroExtras.testHandY[1] = (float) (0.3D + d * 0.3D);
			if (t > 0.1D) {
				AeroExtras.testGrip[1] = 0.0F; // (let go while the hand moves)
			}
		}));
		until("a thrown snowball", () -> count(net.minecraft.entity.projectile.EntitySnowball.class) > throws0, 30);
		then(() -> {
			int n = count(net.minecraft.entity.projectile.EntitySnowball.class);
			log("vr snowballs flying: " + n + " (were " + throws0 + "), throws " + net.aeroclient.vr.VRBody.throwsDone);
			expect("throwing with the grip throws a snowball", n > throws0);
			stopMotion();
		});
		pause(6);

		// ---------------- the two-hand bow ----------------
		then(() -> {
			give(6, new net.minecraft.item.ItemStack(net.minecraft.init.Items.BOW));
			give(7, new net.minecraft.item.ItemStack(net.minecraft.init.Items.ARROW, 16));
			mc.player.inventory.currentItem = 6;
			arrows0 = count(net.minecraft.entity.projectile.EntityArrow.class);
			AeroExtras.testHandX[0] = 0.36F; // (the left hand goes to the bow in your right hand)
			AeroExtras.testHandY[0] = 0.02F;
		});
		pause(6);
		then(() -> AeroExtras.testTrigger[0] = 1.0F); // grab the string
		pause(3);
		then(() -> {
			expect("the trigger at the bow grabs the string", net.aeroclient.vr.VRBody.testBowDrawing());
			float yaw = (float) Math.toRadians(AeroExtras.testHeadYaw);
			AeroExtras.testHandZ[0] = (float) (Math.cos(yaw) * 0.45D); // pull it back toward you
			AeroExtras.testHandX[0] = 0.36F + (float) (Math.sin(yaw) * 0.45D);
		});
		pause(8);
		then(() -> {
			log("SHOW VR bow drawn");
			expect("drawing the string pulls the bow", mc.player.isHandActive());
		});
		pause(20);
		then(() -> AeroExtras.testTrigger[0] = 0.0F); // let go
		pause(6);
		then(() -> {
			List<net.minecraft.entity.projectile.EntityArrow> list = mc.world.getEntitiesWithinAABB(
					net.minecraft.entity.projectile.EntityArrow.class, mc.player.getEntityBoundingBox().expandXyz(40.0D));
			log("vr arrows: " + list.size() + " (were " + arrows0 + ")");
			expect("letting go of the string shoots an arrow", list.size() > arrows0);
			if (!list.isEmpty()) {
				net.minecraft.entity.projectile.EntityArrow a = list.get(list.size() - 1);
				double fx = -Math.sin(Math.toRadians(mc.player.rotationYaw)), fz = Math.cos(Math.toRadians(mc.player.rotationYaw));
				double along = (a.posX - mc.player.posX) * fx + (a.posZ - mc.player.posZ) * fz;
				log("vr arrow " + along + " blocks ahead");
				expect("the arrow flies forward (from the string through the bow)", along > 3.0D);
			}
			stopMotion();
			mc.player.sendChatMessage("/kill @e[type=arrow]");
			mc.player.sendChatMessage("/kill @e[type=item]");
		});
		pause(6);

		// ---------------- flick a fishing rod to cast it ----------------
		then(() -> {
			give(8, new net.minecraft.item.ItemStack(net.minecraft.init.Items.FISHING_ROD));
			mc.player.inventory.currentItem = 8;
		});
		pause(4);
		then(() -> motion(t -> {
			double d = Math.min(0.6D, t * 5.0D);
			float yaw = (float) Math.toRadians(AeroExtras.testHeadYaw);
			AeroExtras.testHandZ[1] = (float) (-Math.cos(yaw) * d);
			AeroExtras.testHandX[1] = (float) (-Math.sin(yaw) * d);
			AeroExtras.testHandY[1] = (float) (d * 0.4D);
		}));
		pause(8);
		then(() -> {
			log("vr fishing: casts " + net.aeroclient.vr.VRBody.casts + ", bobber " + (mc.player.fishEntity != null));
			expect("flicking a fishing rod casts it", mc.player.fishEntity != null);
			stopMotion();
		});
		pause(6);
		then(() -> {
			if (mc.player.fishEntity != null) {
				mc.player.fishEntity.setDead();
				mc.player.fishEntity = null;
			}
			mc.player.inventory.currentItem = 0;
		});
		pause(4);

		// ---------------- climbing a ladder: hold the grip and pull down ----------------
		then(() -> {
			int bx = MathHelper.floor(mc.player.posX), by = MathHelper.floor(mc.player.posY), bz = MathHelper.floor(mc.player.posZ) + 2;
			// (a tall ladder, so you're still on it after climbing)
			mc.player.sendChatMessage("/fill " + (bx - 1) + " " + by + " " + (bz - 1) + " " + (bx + 1) + " " + (by + 12) + " " + (bz + 1) + " air");
			mc.player.sendChatMessage("/fill " + bx + " " + by + " " + (bz + 1) + " " + bx + " " + (by + 12) + " " + (bz + 1) + " stone");
			mc.player.sendChatMessage("/fill " + bx + " " + by + " " + bz + " " + bx + " " + (by + 11) + " " + bz + " ladder 2");
			mc.player.sendChatMessage(String.format(java.util.Locale.ROOT, "/tp @p %.1f %d %.1f 0 0", bx + 0.5D, by, bz + 0.5D));
			climbY = by;
		});
		pause(20);
		then(() -> {
			y0 = mc.player.posY;
			expect("you're on the ladder", mc.player.isOnLadder());
			AeroExtras.testGrip[0] = AeroExtras.testGrip[1] = 1.0F;
			motion(t -> { // (hand over hand: each pulls down, then reaches up again)
				double a = (t * 1.6D) % 1.0D, b = (t * 1.6D + 0.5D) % 1.0D;
				AeroExtras.testHandY[0] = (float) (0.3D - a * 0.5D);
				AeroExtras.testHandY[1] = (float) (0.3D - b * 0.5D);
			});
		});
		pause(50);
		then(() -> {
			log("vr climbed " + (mc.player.posY - y0));
			expect("pulling down on a ladder climbs it", mc.player.posY - y0 > 1.2D);
			AeroExtras.testVrEachFrame = null; // (still holding on, not pulling)
		});
		pause(10);
		then(() -> y0 = mc.player.posY);
		pause(20);
		then(() -> {
			log("vr holding the ladder: moved " + (mc.player.posY - y0));
			expect("holding the grip on a ladder hangs on (no sliding)", Math.abs(mc.player.posY - y0) < 0.2D);
			stopMotion();
		});
		pause(40);
		then(() -> {
			expect("letting go slides you back down", mc.player.posY < y0 - 0.5D);
			int bx = MathHelper.floor(mc.player.posX), bz = MathHelper.floor(mc.player.posZ);
			mc.player.sendChatMessage("/fill " + (bx - 1) + " " + climbY + " " + (bz - 1) + " " + (bx + 1) + " " + (climbY + 12) + " " + (bz + 1) + " air");
			mc.player.sendChatMessage(String.format(java.util.Locale.ROOT, "/tp @p %.1f %d %.1f 0 0", bx + 0.5D, climbY, bz - 1.5D));
		});
		pause(20);

		// ---------------- swimming with breaststrokes, rowing a boat ----------------
		then(() -> {
			pool = new int[] { MathHelper.floor(mc.player.posX), MathHelper.floor(mc.player.posY), MathHelper.floor(mc.player.posZ) };
			int x = pool[0], y = pool[1], z = pool[2];
			mc.player.sendChatMessage("/fill " + (x - 3) + " " + y + " " + (z - 2) + " " + (x + 3) + " " + (y + 3) + " " + (z + 24) + " air");
			mc.player.sendChatMessage("/fill " + (x - 3) + " " + (y - 3) + " " + (z - 2) + " " + (x + 3) + " " + (y - 1) + " " + (z + 24) + " stone");
			mc.player.sendChatMessage("/fill " + (x - 2) + " " + (y - 2) + " " + (z - 1) + " " + (x + 2) + " " + (y - 1) + " " + (z + 23) + " water");
		});
		pause(30);
		then(() -> {
			x0 = mc.player.posX;
			z0 = mc.player.posZ;
			expect("you're in the water", mc.player.isInWater());
			motion(t -> { // (both hands sweep back, then glide forward again)
				double a = (t * 1.5D) % 1.0D;
				float back = (float) (a < 0.6D ? a / 0.6D * 0.5D : 0.5D - (a - 0.6D) / 0.4D * 0.5D);
				float yaw = (float) Math.toRadians(AeroExtras.testHeadYaw);
				AeroExtras.testHandZ[0] = AeroExtras.testHandZ[1] = (float) (Math.cos(yaw) * back);
				AeroExtras.testHandX[0] = AeroExtras.testHandX[1] = (float) (Math.sin(yaw) * back);
			});
		});
		pause(50);
		then(() -> {
			double moved = (mc.player.posZ - z0) * Math.cos(Math.toRadians(mc.player.rotationYaw))
					- (mc.player.posX - x0) * Math.sin(Math.toRadians(mc.player.rotationYaw));
			log("vr swam " + moved + " forward");
			expect("breaststrokes swim you forward", moved > 1.0D);
			stopMotion();
			// (on the water, not in it: a boat under water throws you out after 3 seconds)
			mc.player.sendChatMessage(String.format(java.util.Locale.ROOT, "/summon boat %.2f %d %.2f {Rotation:[0f,0f]}",
					mc.player.posX, pool[1], mc.player.posZ + 1.5D));
		});
		pause(20);
		then(() -> {
			List<net.minecraft.entity.item.EntityBoat> boats = mc.world.getEntitiesWithinAABB(net.minecraft.entity.item.EntityBoat.class,
					mc.player.getEntityBoundingBox().expandXyz(6.0D));
			if (boats.isEmpty()) {
				problem("no boat");
				return;
			}
			mc.playerController.interactWithEntity(mc.player, boats.get(0), net.minecraft.util.EnumHand.MAIN_HAND);
		});
		pause(20);
		then(() -> {
			expect("you sit in the boat", mc.player.getRidingEntity() instanceof net.minecraft.entity.item.EntityBoat);
			if (mc.player.getRidingEntity() != null) {
				x0 = mc.player.getRidingEntity().posX;
				z0 = mc.player.getRidingEntity().posZ;
			}
			motion(t -> { // (both arms pull the oars back, then reach forward again)
				double a = (t * 1.2D) % 1.0D;
				float back = (float) (a < 0.5D ? a / 0.5D * 0.5D : 0.5D - (a - 0.5D) / 0.5D * 0.5D);
				float yaw = (float) Math.toRadians(AeroExtras.testHeadYaw);
				AeroExtras.testHandZ[0] = AeroExtras.testHandZ[1] = (float) (Math.cos(yaw) * back);
				AeroExtras.testHandX[0] = AeroExtras.testHandX[1] = (float) (Math.sin(yaw) * back);
			});
		});
		pause(40);
		then(() -> {
			net.minecraft.entity.Entity boat = mc.player.getRidingEntity();
			double moved = boat == null ? 0 : Math.sqrt((boat.posX - x0) * (boat.posX - x0) + (boat.posZ - z0) * (boat.posZ - z0));
			log("vr rowed " + moved + " (riding " + mc.player.getRidingEntity() + ", fastest pull back "
					+ net.aeroclient.vr.VRBody.testRowBack + ")");
			expect("rowing with both arms moves the boat", moved > 1.5D);
			stopMotion();
			AeroExtras.testB[1] = true; // (B: sneak, to get out)
		});
		pause(6);
		then(() -> {
			AeroExtras.testB[1] = false;
			mc.player.sendChatMessage("/kill @e[type=boat]");
			mc.player.sendChatMessage("/kill @e[type=item]");
		});
		pause(6);
		then(() -> { // (the pool back to ground, and you back on it)
			int x = pool[0], y = pool[1], z = pool[2];
			mc.player.sendChatMessage("/fill " + (x - 3) + " " + (y - 3) + " " + (z - 2) + " " + (x + 3) + " " + (y - 2) + " " + (z + 24) + " dirt");
			mc.player.sendChatMessage("/fill " + (x - 3) + " " + (y - 1) + " " + (z - 2) + " " + (x + 3) + " " + (y - 1) + " " + (z + 24) + " grass");
			mc.player.sendChatMessage(String.format(java.util.Locale.ROOT, "/tp @p %.1f %d %.1f 0 0", x + 0.5D, y, z + 0.5D));
		});
		pause(6);
		then(() -> mc.player.sendChatMessage("/fill ~-4 ~-1 ~-20 ~4 ~3 ~20 air 0 replace flowing_water"));
		pause(30);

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
			mc.player.sendChatMessage("/fill ~-6 ~ ~-4 ~6 ~3 ~4 air");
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

		// the Chat button in the pause menu (VR has no T key)
		press(AeroExtras.testB, 0);
		until("the pause menu again", () -> mc.currentScreen instanceof GuiIngameMenu, 60);
		pause(10);
		then(() -> {
			int w = mc.scaledResolution.getScaledWidth(), h = mc.scaledResolution.getScaledHeight();
			double bx = (VR.appMode() ? 234 : 298) + 25, by = h - 16; // "Chat"
			double[] spot = VR.testScreenSpot(bx / w, by / h, 1.0F);
			aimAt(spot[0], spot[1], spot[2]);
		});
		pause(6);
		then(() -> AeroExtras.testTrigger[1] = 1.0F);
		pause(3);
		then(() -> AeroExtras.testTrigger[1] = 0.0F);
		pause(10);
		then(() -> {
			expect("the pause menu's Chat button opens chat", mc.currentScreen instanceof GuiChat);
			expect("with the keyboard up", VRKeyboard.testFull());
		});
		press(AeroExtras.testB, 1);
		pause(6);
		then(() -> expect("B closes chat", mc.currentScreen == null));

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
