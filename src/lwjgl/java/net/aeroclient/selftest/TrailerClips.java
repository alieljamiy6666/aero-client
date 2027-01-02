package net.aeroclient.selftest;

import static net.aeroclient.selftest.SelfTest.log;
import static net.aeroclient.selftest.SelfTest.pause;
import static net.aeroclient.selftest.SelfTest.then;
import static net.aeroclient.selftest.SelfTest.until;

import net.aeroclient.AeroClient;
import net.aeroclient.module.Module;
import net.aeroclient.vr.VR;
import net.aeroclient.vr.VRModule;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.settings.KeyBinding;

/**
 * TEST ONLY (-Daero.selftest=trailer -Daero.trailer.clips=1, with -Daero.trailer=computer|vr|phone): moving
 * gameplay for the trailers. Each clip is marked in the log ("SELFTEST CLIP name begin" ... "SELFTEST CLIP end") so
 * a screen recorder can record just that part. The camera moves every frame (smooth), the way a camera person
 * would film it.
 */
final class TrailerClips {

	private static final Minecraft mc = Minecraft.getMinecraft();
	private static double ox, oy, oz;
	private static double motionStart;

	private TrailerClips() {
	}

	private static void clip(String name, int ticks) {
		begin(name);
		pause(ticks);
		end();
		pause(4);
	}

	private static void begin(String name) {
		then(() -> {
			log("CLIP " + name + " begin");
			Recorder.begin("/tmp/trailer2/clips/" + System.getProperty("aero.trailer", "computer") + "_" + name + ".mp4");
		});
	}

	private static void end() {
		then(() -> {
			Recorder.end();
			log("CLIP end");
		});
	}

	private static double ease(double t) {
		t = Math.max(0, Math.min(1, t));
		return t * t * (3 - 2 * t);
	}

	/** The camera flies from a to b (offsets from the start spot), turning as it goes, over this many seconds. */
	private static void camera(double[] a, double[] b, float yaw0, float yaw1, float pitch0, float pitch1, double seconds) {
		final double start = Recorder.seconds();
		AeroExtras.testEachFrame = () -> {
			EntityPlayerSP p = mc.player;
			if (p == null) {
				return;
			}
			double t = (Recorder.seconds() - start) / seconds, e = ease(t);
			double x = ox + a[0] + (b[0] - a[0]) * e, y = oy + a[1] + (b[1] - a[1]) * e, z = oz + a[2] + (b[2] - a[2]) * e;
			place(p, x, y, z, (float) (yaw0 + (yaw1 - yaw0) * e), (float) (pitch0 + (pitch1 - pitch0) * e));
		};
	}

	/** The camera circles around a point (offset from the start spot), looking at it. */
	private static void orbit(double[] c, double radius, double height, float from, float turn, double seconds) {
		final double start = Recorder.seconds();
		AeroExtras.testEachFrame = () -> {
			EntityPlayerSP p = mc.player;
			if (p == null) {
				return;
			}
			double t = Math.min(1, (Recorder.seconds() - start) / seconds);
			double a = Math.toRadians(from + turn * t);
			double x = ox + c[0] + Math.sin(a) * radius, z = oz + c[2] - Math.cos(a) * radius, y = oy + c[1] + height;
			double dx = ox + c[0] - x, dy = oy + c[1] - y, dz = oz + c[2] - z;
			float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz)), pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
			place(p, x, y, z, yaw, pitch);
		};
	}

	private static void place(EntityPlayerSP p, double x, double y, double z, float yaw, float pitch) {
		p.setPosition(x, y, z);
		p.prevPosX = p.lastTickPosX = x;
		p.prevPosY = p.lastTickPosY = y;
		p.prevPosZ = p.lastTickPosZ = z;
		p.motionX = p.motionY = p.motionZ = 0;
		p.rotationYaw = p.prevRotationYaw = yaw;
		p.rotationPitch = p.prevRotationPitch = pitch;
		p.rotationYawHead = p.prevRotationYawHead = yaw;
	}

	/** Turns the player's view smoothly (a person moving the mouse), without moving them. */
	private static void look(float yaw0, float yaw1, float pitch0, float pitch1, double seconds) {
		final double start = Recorder.seconds();
		AeroExtras.testEachFrame = () -> {
			EntityPlayerSP p = mc.player;
			if (p == null) {
				return;
			}
			double e = ease((Recorder.seconds() - start) / seconds);
			p.rotationYaw = p.prevRotationYaw = (float) (yaw0 + (yaw1 - yaw0) * e);
			p.rotationPitch = p.prevRotationPitch = (float) (pitch0 + (pitch1 - pitch0) * e);
		};
	}

	private static void still() {
		AeroExtras.testEachFrame = null;
	}

	private static void mods(boolean on, String... names) {
		for (String n : names) {
			Module m = AeroClient.MODULES.getModule(n);
			if (m != null) {
				m.setEnabled(on);
			} else {
				log("no mod " + n);
			}
		}
	}

	private static void key(KeyBinding k, boolean down) {
		KeyBinding.setKeyBindState(k.getKeyCode(), down);
		if (down) {
			KeyBinding.onTick(k.getKeyCode());
		}
	}

	// ---------------- the computer trailer ----------------

	static void computer() {
		then(() -> {
			Recorder.steady();
			ox = mc.player.posX;
			oy = mc.player.posY;
			oz = mc.player.posZ;
			mc.player.sendChatMessage("/gamemode spectator");
			mc.player.sendChatMessage("/kill @e[type=item]");
			mc.gameSettings.hideGUI = true;
			mc.gameSettings.hudFps = false;
			mc.gameSettings.hudCoords = false;
			mc.gameSettings.chatVisibility = net.minecraft.entity.player.EntityPlayer.EnumChatVisibility.HIDDEN; // (not sent to the server: commands still work)
			mc.gameSettings.fovSetting = 80.0F;
		});
		pause(20);
		then(() -> camera(new double[] { -22, 20, -30 }, new double[] { 2, 9, -4 }, 25.0F, -5.0F, 28.0F, 22.0F, 6.0D));
		clip("fly_high", 120);
		then(() -> camera(new double[] { -3, 2.4, -12 }, new double[] { 0, 2.0, 1 }, 10.0F, 0.0F, 6.0F, 10.0F, 5.0D));
		clip("fly_low", 100);
		then(() -> orbit(new double[] { 0, 0, 7 }, 7.5D, 3.2D, -60.0F, 120.0F, 6.0D));
		clip("orbit", 120);
		then(() -> camera(new double[] { 10, 30, 20 }, new double[] { -10, 34, -6 }, 200.0F, 160.0F, 40.0F, 45.0F, 5.0D));
		clip("sky", 100);
		// playing: the HUD mods, walking through the field
		then(() -> {
			still();
			mc.player.sendChatMessage("/gamemode survival");
			mc.player.sendChatMessage("/tp @p " + String.format(java.util.Locale.ROOT, "%.1f %.1f %.1f", ox, oy, oz - 4));
			mc.gameSettings.hideGUI = false;
			mods(true, "CPS Counter", "Keystrokes", "Armor Status", "Coordinates", "Server TPS");
			mc.player.sendChatMessage("/replaceitem entity @p slot.armor.head diamond_helmet");
			mc.player.sendChatMessage("/replaceitem entity @p slot.armor.chest diamond_chestplate");
			mc.player.sendChatMessage("/replaceitem entity @p slot.armor.legs diamond_leggings");
			mc.player.sendChatMessage("/replaceitem entity @p slot.armor.feet diamond_boots");
			mc.player.inventory.currentItem = 0;
			mc.ingameGUI.getChatGUI().clearChatMessages(true);
		});
		pause(30);
		then(() -> {
			mc.player.rotationYaw = mc.player.prevRotationYaw = -15.0F;
			mc.player.rotationPitch = mc.player.prevRotationPitch = 5.0F;
			look(-15.0F, 15.0F, 5.0F, 8.0F, 5.0D);
			key(mc.gameSettings.keyBindForward, true);
		});
		clip("hud_walk", 90);
		then(() -> {
			key(mc.gameSettings.keyBindForward, false);
			still();
			// a husk in front of you, in the open field where you started
			mc.player.sendChatMessage(String.format(java.util.Locale.ROOT, "/tp @p %.1f %.1f %.1f 0 10", ox, oy, oz - 3));
			mc.player.sendChatMessage(String.format(java.util.Locale.ROOT, "/summon husk %.2f %.2f %.2f {NoAI:1b,PersistenceRequired:1b,Rotation:[180f,0f],Health:100f,Attributes:[{Name:\"generic.maxHealth\",Base:100}]}",
					ox, oy, oz - 0.6D));
			mods(true, "Damage Numbers", "Hit Color");
			mc.ingameGUI.getChatGUI().clearChatMessages(true);
		});
		pause(20);
		then(() -> {
			mc.player.rotationPitch = mc.player.prevRotationPitch = 12.0F;
			mc.ingameGUI.getChatGUI().clearChatMessages(true);
		});
		begin("pvp");
		for (int i = 0; i < 90; i++) {
			final int k = i;
			then(() -> {
				if (k % 12 == 0 && mc.objectMouseOver != null && mc.objectMouseOver.entityHit != null) {
					mc.playerController.attackEntity(mc.player, mc.objectMouseOver.entityHit);
					mc.player.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
				}
			});
		}
		end();
		pause(4);
		then(() -> {
			mc.player.sendChatMessage("/kill @e[type=husk]");
			mc.player.sendChatMessage("/gamemode creative");
			mc.displayGuiScreen(new net.aeroclient.gui.clickgui.ClickGuiScreen(null));
		});
		pause(20);
		clip("mods_menu", 70);
		then(() -> {
			mc.displayGuiScreen(null);
			mc.gameSettings.thirdPersonView = 2;
			mc.gameSettings.hideGUI = true;
			mc.player.sendChatMessage(String.format(java.util.Locale.ROOT, "/tp @p %.1f %.1f %.1f 180 10", ox, oy, oz + 2));
		});
		pause(10);
		then(() -> look(mc.player.rotationYaw, mc.player.rotationYaw + 140.0F, 10.0F, 18.0F, 6.0D));
		clip("third_person", 110);
		then(() -> {
			still();
			mc.gameSettings.thirdPersonView = 0;
			mc.gameSettings.hideGUI = false;
			mods(false, "CPS Counter", "Keystrokes", "Armor Status", "Coordinates", "Server TPS", "Damage Numbers", "Hit Color");
			mc.gameSettings.hudFps = true;
			mc.gameSettings.hudCoords = true;
			mc.gameSettings.chatVisibility = net.minecraft.entity.player.EntityPlayer.EnumChatVisibility.FULL;
		});
		pause(10);
	}

	// ---------------- the VR trailer ----------------

	private static double[] roomDelta(double dx, double dz) {
		double a = -Math.toRadians(VR.testWorldYaw());
		return new double[] { dx * Math.cos(a) + dz * Math.sin(a), -dx * Math.sin(a) + dz * Math.cos(a) };
	}

	/** Moves a hand's grip (or the right hand's front) to a world point, smoothly, in this many seconds. */
	private static void handTo(int h, double[] target, double seconds, boolean front) {
		double[] g = front ? VR.testFrontWorld() : VR.testGrip(h);
		float fx = AeroExtras.testHandX[h], fy = AeroExtras.testHandY[h], fz = AeroExtras.testHandZ[h];
		double[] r = roomDelta(target[0] - g[0], target[2] - g[2]);
		float tx = fx + (float) r[0], ty = fy + (float) (target[1] - g[1]), tz = fz + (float) r[1];
		final double start = Recorder.seconds();
		AeroExtras.testVrEachFrame = () -> {
			double k = ease((Recorder.seconds() - start) / seconds);
			AeroExtras.testHandX[h] = (float) (fx + (tx - fx) * k);
			AeroExtras.testHandY[h] = (float) (fy + (ty - fy) * k);
			AeroExtras.testHandZ[h] = (float) (fz + (tz - fz) * k);
		};
	}

	/** A wrist hotbar slot's spot in the world (the test gives it from your feet). */
	private static double[] wristSlot(int slot) {
		double[] o = VR.testWristSlot(slot), fw = VR.testFrontWorld(), fo = VR.testHandFront();
		return new double[] { o[0] + fw[0] - fo[0], o[1] + fw[1] - fo[1], o[2] + fw[2] - fo[2] };
	}

	private static double[] at(double x, double y, double z) {
		return new double[] { ox + x, oy + y, oz + z };
	}

	private static void handsDown() {
		AeroExtras.testVrEachFrame = null;
		for (int h = 0; h < 2; h++) {
			AeroExtras.testHandX[h] = AeroExtras.testHandZ[h] = 0.0F;
			AeroExtras.testHandY[h] = -0.25F;
			AeroExtras.testTrigger[h] = AeroExtras.testGrip[h] = 0.0F;
		}
		AeroExtras.testAimYaw = 0.0F;
		AeroExtras.testAimPitch = -10.0F;
		AeroExtras.testLeftYaw = 0.0F;
		AeroExtras.testLeftPitch = -10.0F;
		AeroExtras.testHeadYaw = 0.0F;
		AeroExtras.testHeadPitch = -8.0F;
	}

	private static void give(int slot, net.minecraft.item.ItemStack stack) {
		mc.player.inventory.setInventorySlotContents(slot, stack);
		mc.playerController.sendSlotPacket(stack, 36 + slot);
	}

	private static void cmd(String c) {
		mc.player.sendChatMessage(c);
	}

	private static String xyz(double x, double y, double z) {
		return String.format(java.util.Locale.ROOT, "%d %d %d", (int) Math.floor(ox + x), (int) Math.floor(oy + y), (int) Math.floor(oz + z));
	}

	static void vr() {
		then(() -> {
			Recorder.steady();
			AeroExtras.testOneEye = true;
			AeroExtras.testEyeFov = 75.0F;
			AeroExtras.testVR = true;
			AeroExtras.testHeadYaw = 0;
			AeroExtras.testHeadPitch = -8.0F;
			AeroExtras.testHeadX = AeroExtras.testHeadZ = 0;
			AeroExtras.testHeadY = 1.6F;
			mc.player.rotationYaw = mc.player.prevRotationYaw = 0.0F;
			cmd("/gamemode creative");
			cmd("/kill @e[type=item]");
			cmd("/fill ~-7 ~-1 ~-4 ~7 ~-1 ~12 grass");
			cmd("/fill ~-7 ~ ~-4 ~7 ~6 ~12 air");
			VRModule.testImmersive(true);
			net.aeroclient.vr.VRBody.testNoArmWalk = true;
			mc.gameSettings.hudFps = false;
			mc.gameSettings.hudCoords = false;
			mc.gameSettings.chatVisibility = net.minecraft.entity.player.EntityPlayer.EnumChatVisibility.HIDDEN;
			VR.askToEnter();
		});
		until("VR to start", VR::on, 200);
		pause(60);
		then(() -> {
			ox = Math.floor(mc.player.posX) + 0.5D;
			oy = mc.player.posY;
			oz = Math.floor(mc.player.posZ) + 0.5D;
			cmd(String.format(java.util.Locale.ROOT, "/tp @p %.1f %.1f %.1f 0 0", ox, oy, oz));
			mods(false, "Damage Numbers", "Hit Color", "Keystrokes", "Armor Status");
			mods(true, "FPS", "CPS Counter", "Server TPS", "Coordinates");
			for (String m : new String[] { "sheep", "cow", "pig", "sheep", "horse" }) {
				cmd(String.format(java.util.Locale.ROOT, "/summon %s %.1f %.1f %.1f {NoAI:1b,PersistenceRequired:1b,Rotation:[%df,0f]}",
						m, ox - 5 + Math.random() * 10, oy, oz + 8 + Math.random() * 3, (int) (Math.random() * 360)));
			}
			give(0, new net.minecraft.item.ItemStack(net.minecraft.init.Items.DIAMOND_SWORD));
			give(1, new net.minecraft.item.ItemStack(net.minecraft.init.Items.DIAMOND_PICKAXE));
			give(2, new net.minecraft.item.ItemStack(net.minecraft.init.Blocks.PLANKS, 16));
			give(3, new net.minecraft.item.ItemStack(net.minecraft.init.Items.BREAD, 8));
			give(4, new net.minecraft.item.ItemStack(net.minecraft.init.Items.WHEAT, 16));
			give(5, new net.minecraft.item.ItemStack(net.minecraft.init.Items.BOW));
			give(6, new net.minecraft.item.ItemStack(net.minecraft.init.Items.ARROW, 64));
			give(7, new net.minecraft.item.ItemStack(net.minecraft.init.Blocks.TORCH, 32));
			give(12, new net.minecraft.item.ItemStack(net.minecraft.init.Items.DIAMOND, 7));
			give(14, new net.minecraft.item.ItemStack(net.minecraft.init.Items.GOLDEN_APPLE, 2));
			give(20, new net.minecraft.item.ItemStack(net.minecraft.init.Items.ENDER_PEARL, 16));
			give(22, new net.minecraft.item.ItemStack(net.minecraft.init.Items.IRON_INGOT, 24));
			mc.player.inventory.currentItem = 0;
			mc.ingameGUI.getChatGUI().clearChatMessages(true);
			handsDown();
		});
		pause(30);
		then(() -> mc.ingameGUI.getChatGUI().clearChatMessages(true));

		// 1. the sword in your hand, looking around
		then(() -> {
			motionStart = Recorder.seconds();
			AeroExtras.testVrEachFrame = () -> {
				double t = Recorder.seconds() - motionStart;
				AeroExtras.testHeadYaw = (float) (Math.sin(t * 0.7D) * 22.0D);
				AeroExtras.testHeadPitch = (float) (-8.0D + Math.sin(t * 0.9D) * 4.0D);
				AeroExtras.testHandX[1] = 0.05F + (float) Math.sin(t * 1.3D) * 0.06F;
				AeroExtras.testHandY[1] = 0.12F + (float) Math.sin(t * 1.7D) * 0.05F;
				AeroExtras.testHandZ[1] = -0.05F;
				AeroExtras.testAimYaw = (float) (Math.sin(t * 0.7D) * 22.0D) - 15.0F;
				AeroExtras.testAimPitch = 35.0F;
			};
		});
		clip("vr_look", 90);

		// 2. the hotbar on your arm: touch the slots
		then(() -> {
			handsDown();
			AeroExtras.testHeadPitch = -40.0F;
			AeroExtras.testLeftYaw = -90.0F;
			AeroExtras.testLeftPitch = 0.0F;
			AeroExtras.testHandX[0] = 0.22F;
			AeroExtras.testHandY[0] = 0.12F;
			AeroExtras.testHandZ[0] = 0.0F;
			AeroExtras.testAimPitch = -60.0F;
			AeroExtras.testEyeFov = 50.0F;
		});
		pause(12);
		begin("vr_hotbar");
		for (int s = 1; s < 7; s++) {
			final int slot = s;
			then(() -> handTo(1, wristSlot(slot), 0.35D, true));
			pause(13);
		}
		end();
		pause(4);

		// 3. the watch on your wrist
		then(() -> {
			handsDown();
			mc.player.inventory.currentItem = 8;
			AeroExtras.testEyeFov = 50.0F;
			AeroExtras.testHeadPitch = -20.0F;
			AeroExtras.testAimYaw = 75.0F;
			AeroExtras.testAimPitch = 10.0F;
			AeroExtras.testHandX[1] = -0.18F;
			AeroExtras.testHandY[1] = 0.12F;
			AeroExtras.testHandZ[1] = 0.02F;
			motionStart = Recorder.seconds();
			AeroExtras.testVrEachFrame = () -> {
				double t = Recorder.seconds() - motionStart;
				AeroExtras.testHandY[1] = 0.12F + (float) Math.sin(t * 1.2D) * 0.02F;
				AeroExtras.testHeadYaw = 17.0F + (float) Math.sin(t * 0.8D) * 2.0F;
			};
		});
		clip("vr_watch", 60);

		// 4. swing the pickaxe into stone
		then(() -> {
			handsDown();
			AeroExtras.testEyeFov = 75.0F;
			mc.player.inventory.currentItem = 1;
			cmd("/fill " + xyz(-1, 0, 2) + " " + xyz(1, 1, 2) + " stone");
		});
		pause(10);
		then(() -> {
			motionStart = Recorder.seconds();
			AeroExtras.testVrEachFrame = () -> {
				double t = Recorder.seconds() - motionStart;
				int n = (int) (t / 0.55D);
				double ph = (t % 0.55D) / 0.55D;
				double stab = ph < 0.3D ? ph / 0.3D : ph < 0.55D ? 1.0D : 1.0D - (ph - 0.55D) / 0.45D;
				double side = new double[] { 0.0D, -0.6D, 0.6D, 0.0D, -0.6D, 0.6D }[n % 6];
				double up = n % 6 >= 3 ? 0.0D : -0.55D;
				AeroExtras.testHandX[1] = (float) (-0.2D + side - 0.0D);
				AeroExtras.testHandY[1] = (float) (up + 0.35D);
				AeroExtras.testHandZ[1] = (float) (-0.1D - stab * 0.75D);
				AeroExtras.testAimPitch = (float) (-5.0D + up * 20.0D);
				AeroExtras.testHeadPitch = -12.0F;
			};
		});
		clip("vr_mine", 75);

		// 5. push a door open
		then(() -> {
			handsDown();
			cmd("/fill " + xyz(-1, 0, 2) + " " + xyz(1, 2, 2) + " air");
			cmd("/setblock " + xyz(0, 0, 2) + " wooden_door 1");
			cmd("/setblock " + xyz(0, 1, 2) + " wooden_door 8");
			cmd("/setblock " + xyz(-1, 0, 2) + " cobblestone");
			cmd("/setblock " + xyz(-1, 1, 2) + " cobblestone");
			cmd("/setblock " + xyz(1, 0, 2) + " cobblestone");
			cmd("/setblock " + xyz(1, 1, 2) + " cobblestone");
		});
		pause(10);
		begin("vr_door");
		pause(14);
		then(() -> handTo(1, at(0.15, 1.3, 2.35), 0.5D, false));
		pause(30);
		end();
		pause(4);

		// 6. a chest: lift the lid, take the gold
		then(() -> {
			handsDown();
			cmd("/fill " + xyz(-1, 0, 2) + " " + xyz(1, 2, 2) + " air");
			cmd("/setblock " + xyz(0, 0, 2) + " chest 2");
			String[][] items = { { "0", "gold_ingot 12" }, { "2", "diamond 5" }, { "4", "emerald 9" }, { "10", "apple 3" },
					{ "13", "iron_ingot 20" }, { "20", "redstone 30" }, { "24", "golden_carrot 6" } };
			for (String[] it : items) {
				cmd("/replaceitem block " + xyz(0, 0, 2) + " slot.container." + it[0] + " minecraft:" + it[1]);
			}
			mc.player.inventory.currentItem = 7;
			AeroExtras.testHeadPitch = -24.0F;
			AeroExtras.testEyeFov = 55.0F;
		});
		pause(12);
		begin("vr_chest");
		then(() -> handTo(1, at(0, 0.45, 2.0), 0.4D, false));
		pause(12);
		then(() -> handTo(1, at(0, 1.05, 2.0), 0.3D, false));
		pause(22);
		then(() -> {
			double[] spot = net.aeroclient.vr.VRContainers.testCellSpot(false, 0, net.aeroclient.vr.VRContainers.TEST_SLOT);
			if (spot != null) {
				handTo(1, spot, 0.4D, true);
			}
		});
		pause(12);
		then(() -> AeroExtras.testTrigger[1] = 1.0F);
		pause(3);
		then(() -> AeroExtras.testTrigger[1] = 0.0F);
		pause(12);
		end();
		pause(4);
		then(() -> mc.player.closeScreen());

		// 7. a crafting table: planks on the grid, sticks out
		then(() -> {
			handsDown();
			cmd("/setblock " + xyz(0, 0, 2) + " air");
			cmd("/setblock " + xyz(0, 0, 1) + " crafting_table");
			mc.player.inventory.currentItem = 2;
			AeroExtras.testHeadPitch = -50.0F;
			AeroExtras.testEyeFov = 75.0F;
		});
		pause(12);
		begin("vr_craft");
		then(() -> handTo(1, at(0, 0.95, 0.9), 0.4D, false));
		pause(10);
		then(() -> AeroExtras.testTrigger[1] = 1.0F);
		pause(3);
		then(() -> AeroExtras.testTrigger[1] = 0.0F);
		pause(10);
		for (int cell : new int[] { 2, 5 }) {
			then(() -> {
				double[] spot = net.aeroclient.vr.VRContainers.testCellSpot(false, cell, net.aeroclient.vr.VRContainers.TEST_SLOT);
				if (spot != null) {
					handTo(1, spot, 0.35D, true);
				}
			});
			pause(9);
			then(() -> AeroExtras.testTrigger[1] = 1.0F);
			pause(3);
			then(() -> AeroExtras.testTrigger[1] = 0.0F);
			pause(4);
		}
		then(() -> {
			double[] spot = net.aeroclient.vr.VRContainers.testCellSpot(false, 0, net.aeroclient.vr.VRContainers.TEST_RESULT);
			if (spot != null) {
				handTo(1, spot, 0.35D, true);
			}
		});
		pause(9);
		then(() -> AeroExtras.testTrigger[1] = 1.0F);
		pause(3);
		then(() -> AeroExtras.testTrigger[1] = 0.0F);
		pause(12);
		end();
		pause(4);
		then(() -> {
			mc.player.closeScreen();
			cmd("/setblock " + xyz(0, 0, 1) + " air");
		});

		// 8. the two-hand bow
		then(() -> {
			handsDown();
			mc.player.inventory.currentItem = 5;
			AeroExtras.testHeadPitch = -2.0F;
			AeroExtras.testHandX[1] = -0.08F;
			AeroExtras.testHandY[1] = 0.36F;
			AeroExtras.testHandZ[1] = -0.42F;
			AeroExtras.testAimPitch = 4.0F;
			cmd(String.format(java.util.Locale.ROOT, "/summon armor_stand %.1f %.1f %.1f {NoGravity:1b}", ox, oy, oz + 9));
		});
		pause(12);
		begin("vr_bow");
		then(() -> {
			double[] g = VR.testGrip(1);
			handTo(0, new double[] { g[0] + 0.02D, g[1] - 0.02D, g[2] - 0.03D }, 0.4D, false);
		});
		pause(10);
		then(() -> AeroExtras.testTrigger[0] = 1.0F);
		pause(2);
		then(() -> {
			double[] g = VR.testGrip(1);
			handTo(0, new double[] { g[0] + 0.04D, g[1] - 0.02D, g[2] - 0.42D }, 0.7D, false);
		});
		pause(28);
		then(() -> AeroExtras.testTrigger[0] = 0.0F);
		pause(22);
		end();
		pause(4);
		then(() -> cmd("/kill @e[type=arrow]"));

		// 9. eat bread at your mouth
		then(() -> {
			handsDown();
			cmd("/gamemode survival");
			cmd("/effect @p minecraft:hunger 2 255");
			mc.player.inventory.currentItem = 3;
		});
		pause(50);
		begin("vr_eat");
		then(() -> {
			double[] head = VR.testHead();
			handTo(1, new double[] { head[0] - 0.02D, head[1] - 0.22D, head[2] + 0.32D }, 0.5D, false);
		});
		pause(18);
		then(() -> {
			double[] head = VR.testHead();
			handTo(1, new double[] { head[0] - 0.02D, head[1] - 0.13D, head[2] + 0.07D }, 0.35D, false);
		});
		pause(45);
		end();
		pause(4);

		// 10. feed and pet a cow
		then(() -> {
			handsDown();
			cmd(String.format(java.util.Locale.ROOT, "/summon cow %.2f %.2f %.2f {NoAI:1b,Rotation:[180f,0f]}", ox, oy, oz + 1.55D));
			mc.player.inventory.currentItem = 4;
			AeroExtras.testHeadPitch = -20.0F;
		});
		pause(16);
		begin("vr_pet");
		then(() -> handTo(1, at(0.05, 1.0, 1.3), 1.3D, false));
		pause(44);
		then(() -> {
			mc.player.inventory.currentItem = 8;
			double[] g = VR.testGrip(1);
			double[] r = roomDelta(0, 0);
			final float bx0 = AeroExtras.testHandX[1], by0 = AeroExtras.testHandY[1], bz0 = AeroExtras.testHandZ[1];
			motionStart = Recorder.seconds();
			AeroExtras.testVrEachFrame = () -> {
				double t = Recorder.seconds() - motionStart;
				AeroExtras.testHandX[1] = bx0 + (float) (Math.sin(t * 8.0D) * 0.11D);
				AeroExtras.testHandY[1] = by0 + 0.05F;
				AeroExtras.testHandZ[1] = bz0 - 0.05F;
			};
			if (g == null || r == null) {
				log("no hand");
			}
		});
		pause(35);
		end();
		pause(4);
		then(() -> {
			handsDown();
			cmd("/kill @e[type=cow,r=4]");
		});
		pause(8);

		// 11. the backpack over your shoulder
		then(() -> mc.player.inventory.currentItem = 8);
		pause(6);
		begin("vr_backpack");
		then(() -> {
			double[] head = VR.testHead();
			handTo(1, new double[] { head[0] + 0.15D, head[1] - 0.05D, head[2] - 0.2D }, 0.45D, false);
		});
		pause(12);
		then(() -> AeroExtras.testGrip[1] = 1.0F);
		pause(3);
		then(() -> AeroExtras.testGrip[1] = 0.0F);
		pause(2);
		then(() -> {
			AeroExtras.testHandX[0] = 0.15F;
			AeroExtras.testHandY[0] = 0.1F;
			AeroExtras.testHeadPitch = -30.0F;
			handTo(1, at(0.3, 1.1, 0.3), 0.4D, false);
		});
		pause(16);
		then(() -> {
			double[] spot = net.aeroclient.vr.VRContainers.testCellSpot(true, 12, net.aeroclient.vr.VRContainers.TEST_SLOT);
			if (spot != null) {
				handTo(1, spot, 0.4D, true);
			}
		});
		pause(10);
		then(() -> AeroExtras.testTrigger[1] = 1.0F);
		pause(3);
		then(() -> AeroExtras.testTrigger[1] = 0.0F);
		pause(14);
		end();
		pause(4);
		then(() -> handsDown());
		pause(4);
		then(() -> {
			double[] head = VR.testHead();
			handTo(1, new double[] { head[0] + 0.15D, head[1] - 0.05D, head[2] - 0.2D }, 0.3D, false);
		});
		pause(10);
		then(() -> AeroExtras.testGrip[1] = 1.0F);
		pause(3);
		then(() -> AeroExtras.testGrip[1] = 0.0F);
		pause(4);

		// 12. running by swinging your arms, down a long open field
		then(() -> {
			cmd("/effect @p minecraft:saturation 2 10");
			cmd("/fill " + xyz(-8, -1, 12) + " " + xyz(8, -1, 34) + " grass");
			cmd("/fill " + xyz(-8, 0, 12) + " " + xyz(8, 28, 34) + " air");
			cmd(String.format(java.util.Locale.ROOT, "/tp @p %.1f %.1f %.1f 0 0", ox, oy, oz - 3));
		});
		pause(14);
		then(() -> {
			handsDown();
			mc.player.inventory.currentItem = 0;
			net.aeroclient.vr.VRBody.testNoArmWalk = false;
			motionStart = Recorder.seconds();
			AeroExtras.testVrEachFrame = () -> {
				double t = Recorder.seconds() - motionStart;
				float a = (float) (Math.sin(t * Math.PI * 2.0D * 1.7D) * 0.24D);
				AeroExtras.testHandY[0] = -0.1F + a;
				AeroExtras.testHandY[1] = -0.1F - a;
				AeroExtras.testHeadPitch = -4.0F + (float) Math.sin(t * Math.PI * 2.0D * 3.4D) * 1.2F;
			};
		});
		pause(10);
		clip("vr_run", 100);
		then(() -> {
			handsDown();
			net.aeroclient.vr.VRBody.testNoArmWalk = false;
			VRModule.testImmersive(false);
			mc.gameSettings.chatVisibility = net.minecraft.entity.player.EntityPlayer.EnumChatVisibility.FULL;
			mc.gameSettings.hudFps = true;
			mc.gameSettings.hudCoords = true;
		});
		pause(10);
	}

	// ---------------- the phone trailer ----------------

	private static void touch(int type, int id, float gx, float gy) {
		float k = mc.displayWidth / (float) mc.scaledResolution.getScaledWidth();
		AeroExtras.testTouch(type, id, Math.round(gx * k), Math.round(gy * k));
	}

	private static float sw() {
		return mc.scaledResolution.getScaledWidth();
	}

	private static float sh() {
		return mc.scaledResolution.getScaledHeight();
	}

	private static void pressButton(String name, int id, boolean down) {
		float[] b = net.aeroclient.input.TouchControls.buttonAt(name);
		if (b == null) {
			log("no touch button " + name);
			return;
		}
		touch(down ? 0 : 2, id, b[0], b[1]);
	}

	private static void tapButton(String name, int id) {
		then(() -> pressButton(name, id, true));
		pause(3);
		then(() -> pressButton(name, id, false));
	}

	static void phone() {
		then(() -> {
			Recorder.steady();
			cmd("/gamemode creative");
			ox = Math.floor(mc.player.posX) + 0.5D;
			oy = mc.player.posY;
			oz = Math.floor(mc.player.posZ) + 0.5D;
			// an open, flat field to walk and build in
			cmd("/fill " + xyz(-7, -1, -4) + " " + xyz(7, -1, 22) + " grass");
			cmd("/fill " + xyz(-7, 0, -4) + " " + xyz(7, 6, 22) + " air");
			cmd("/kill @e[type=item]");
			cmd(String.format(java.util.Locale.ROOT, "/tp @p %.1f %.1f %.1f 0 5", ox, oy, oz));
			give(0, new net.minecraft.item.ItemStack(net.minecraft.init.Items.DIAMOND_SWORD));
			give(1, new net.minecraft.item.ItemStack(net.minecraft.init.Blocks.PLANKS, 64));
			give(2, new net.minecraft.item.ItemStack(net.minecraft.init.Blocks.GLASS, 64));
			give(3, new net.minecraft.item.ItemStack(net.minecraft.init.Items.DIAMOND_PICKAXE));
			give(4, new net.minecraft.item.ItemStack(net.minecraft.init.Blocks.BRICK_BLOCK, 64));
			give(5, new net.minecraft.item.ItemStack(net.minecraft.init.Items.BREAD, 16));
			mc.player.inventory.currentItem = 0;
			mc.gameSettings.hideGUI = false;
			mc.gameSettings.hudFps = false;
			mc.gameSettings.hudCoords = false;
			mc.gameSettings.chatVisibility = net.minecraft.entity.player.EntityPlayer.EnumChatVisibility.HIDDEN;
			mods(false, "FPS", "Damage Numbers", "Hit Color");
		});
		pause(30);
		then(() -> {
			mc.player.rotationYaw = mc.player.prevRotationYaw = 0.0F;
			mc.player.rotationPitch = mc.player.prevRotationPitch = 5.0F;
			mc.ingameGUI.getChatGUI().clearChatMessages(true);
		});
		pause(6);
		// looking around by dragging a finger on the right side
		then(() -> touch(0, 2, sw() * 0.62F, sh() * 0.45F));
		begin("phone_look");
		for (int i = 0; i < 70; i++) {
			final int k = i;
			then(() -> touch(1, 2, sw() * 0.62F + (float) Math.sin(k * 0.06D) * sw() * 0.1F, sh() * 0.45F + (float) Math.sin(k * 0.09D) * 6.0F));
		}
		then(() -> touch(2, 2, sw() * 0.62F, sh() * 0.45F));
		end();
		pause(4);
		then(() -> {
			mc.player.rotationYaw = mc.player.prevRotationYaw = 0.0F;
			mc.player.rotationPitch = mc.player.prevRotationPitch = 5.0F;
		});
		// walking with the stick, jumping now and then
		then(() -> touch(0, 1, sw() * 0.18F, sh() * 0.7F));
		begin("phone_walk");
		for (int i = 0; i < 80; i++) {
			final int k = i;
			then(() -> {
				double push = Math.min(1.0D, k / 6.0D);
				touch(1, 1, sw() * 0.18F + (float) Math.sin(k * 0.08D) * 8.0F, sh() * 0.7F - (float) (push * 38.0D));
				if (k % 30 == 15) {
					pressButton("Jump", 5, true);
				} else if (k % 30 == 19) {
					pressButton("Jump", 5, false);
				}
			});
		}
		then(() -> touch(2, 1, sw() * 0.18F, sh() * 0.7F));
		end();
		pause(10);
		// building: back in the open field, look down a little and tap Use while turning
		then(() -> {
			still();
			cmd(String.format(java.util.Locale.ROOT, "/tp @p %.1f %.1f %.1f 0 40", ox, oy, oz + 2));
		});
		pause(12);
		then(() -> {
			mc.player.rotationYaw = mc.player.prevRotationYaw = 0.0F;
			mc.player.inventory.currentItem = 1;
			look(mc.player.rotationYaw - 35.0F, mc.player.rotationYaw + 35.0F, 38.0F, 42.0F, 3.0D);
		});
		begin("phone_build");
		for (int i = 0; i < 90; i++) {
			final int k = i;
			then(() -> {
				if (k % 8 == 0) {
					pressButton("Use", 6, true);
				} else if (k % 8 == 3) {
					pressButton("Use", 6, false);
				}
			});
		}
		end();
		pause(4);
		// the hotbar: tap the slots
		then(() -> {
			still();
			mc.player.rotationPitch = mc.player.prevRotationPitch = 10.0F;
		});
		begin("phone_hotbar");
		for (int i = 0; i < 6; i++) {
			final int slot = i;
			then(() -> {
				float x = sw() / 2 - 91 + 20 * slot + 10, y = sh() - 11;
				touch(0, 7, x, y);
			});
			pause(3);
			then(() -> {
				float x = sw() / 2 - 91 + 20 * slot + 10, y = sh() - 11;
				touch(2, 7, x, y);
			});
			pause(6);
		}
		end();
		pause(4);
		// the mods menu and the emote wheel
		tapButton("Aero", 8);
		pause(10);
		clip("phone_mods", 50);
		then(() -> mc.displayGuiScreen(null));
		pause(10);
		tapButton("Emote", 9);
		pause(8);
		clip("phone_emote", 40);
		then(() -> {
			mc.displayGuiScreen(null);
			mc.gameSettings.hudFps = true;
			mc.gameSettings.hudCoords = true;
			mc.gameSettings.chatVisibility = net.minecraft.entity.player.EntityPlayer.EnumChatVisibility.FULL;
		});
		pause(10);
	}
}
