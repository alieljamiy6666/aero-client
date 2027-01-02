package net.aeroclient.selftest;

import static net.aeroclient.selftest.SelfTest.log;
import static net.aeroclient.selftest.SelfTest.pause;
import static net.aeroclient.selftest.SelfTest.then;
import static net.aeroclient.selftest.SelfTest.until;

import net.aeroclient.AeroClient;
import net.aeroclient.input.TouchInput;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.vr.VR;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.minecraft.client.Minecraft;
import net.minecraft.client.tutorial.TutorialSteps;

/**
 * TEST ONLY (-Daero.selftest=trailer; add -Daero.trailer=phone or =vr): clean pictures for the trailers, in a normal
 * world with animals around, with no test clutter (HUD modules off, chat and hints cleared). Computer: the world
 * with and without the HUD, the mods menu over it and the title screen. Phone: playing with the touch buttons, the
 * emote wheel and the mods menu. VR: the world, your hands with a sword and the wrist hotbar.
 */
final class TrailerShots {

	private static final Minecraft mc = Minecraft.getMinecraft();

	private TrailerShots() {
	}

	private static void clean() {
		for (Module m : AeroClient.MODULES.getModules()) {
			if (m.isEnabled() && (m.getCategory() == Category.HUD || "AeroHitbox".equals(m.getName()))) {
				m.setEnabled(false);
			}
		}
		mc.ingameGUI.getChatGUI().clearChatMessages(true);
		mc.gameSettings.field_193631_S = TutorialSteps.NONE;
		mc.func_193032_ao().func_193292_a(TutorialSteps.NONE);
		mc.func_193033_an().func_191788_b();
	}

	static void plan() {
		String kind = System.getProperty("aero.trailer", "computer");
		then(() -> {
			if ("phone".equals(kind) && !TouchInput.touchMode()) {
				TouchInput.testStart();
			}
			mc.displayGuiScreen(null);
			mc.player.sendChatMessage("/gamemode creative");
			mc.player.sendChatMessage("/time set 3000");
			mc.player.sendChatMessage("/weather clear");
			mc.player.sendChatMessage("/gamerule doDaylightCycle false");
			mc.player.sendChatMessage("/gamerule sendCommandFeedback false");
			mc.player.sendChatMessage("/replaceitem entity @p slot.hotbar.0 diamond_sword");
			mc.player.sendChatMessage("/replaceitem entity @p slot.hotbar.1 grass 64");
			mc.player.sendChatMessage("/replaceitem entity @p slot.hotbar.2 oak_planks 64");
			mc.player.sendChatMessage("/replaceitem entity @p slot.hotbar.3 torch 64");
			mc.player.sendChatMessage("/replaceitem entity @p slot.hotbar.4 bread 16");
			mc.gameSettings.renderDistanceChunks = "phone".equals(kind) ? 8 : 10;
			mc.gameSettings.fancyGraphics = true;
			mc.renderGlobal.loadRenderers();
			mc.player.inventory.currentItem = 0;
		});
		pause(40);
		then(() -> {
			double x = mc.player.posX, z = mc.player.posZ;
			String[] mobs = { "sheep", "sheep", "cow", "sheep", "pig", "horse", "chicken", "cow" };
			for (int i = 0; i < mobs.length; i++) { // (animals ahead of you, not moving)
				double a = -0.9 + 1.8 * i / (mobs.length - 1);
				mc.player.sendChatMessage(String.format(java.util.Locale.ROOT, "/summon %s %.1f ~ %.1f {NoAI:1b,PersistenceRequired:1b,Rotation:[%df,0f]}",
						mobs[i], x + Math.sin(a) * (6 + i % 3 * 2), z + Math.cos(a) * (6 + i % 3 * 2), 180 + i * 37 % 120 - 60));
			}
			mc.player.rotationYaw = mc.player.prevRotationYaw = 0.0F;
			mc.player.rotationPitch = mc.player.prevRotationPitch = 12.0F;
			clean();
		});
		pause(500); // (the world around gets built)
		then(() -> clean());
		pause(10);
		if (Boolean.getBoolean("aero.trailer.clips")) { // (moving clips for a screen recorder, not pictures)
			if ("vr".equals(kind)) {
				TrailerClips.vr();
			} else if ("phone".equals(kind)) {
				TrailerClips.phone();
			} else {
				TrailerClips.computer();
			}
		} else if ("vr".equals(kind)) {
			vr();
		} else if ("phone".equals(kind)) {
			phone();
		} else {
			computer();
		}
		then(() -> log("DONE: " + SelfTest.problems + " problems"));
		pause(20);
		then(() -> mc.shutdown());
	}

	private static void computer() {
		then(() -> mc.gameSettings.hideGUI = true);
		pause(20);
		then(() -> log("SHOW Trailer world"));
		pause(16);
		then(() -> {
			mc.player.rotationYaw = mc.player.prevRotationYaw = 40.0F;
			mc.player.rotationPitch = mc.player.prevRotationPitch = 8.0F;
		});
		pause(30);
		then(() -> log("SHOW Trailer world 2"));
		pause(16);
		then(() -> {
			mc.gameSettings.hideGUI = false;
			mc.player.rotationYaw = mc.player.prevRotationYaw = 0.0F;
			mc.player.rotationPitch = mc.player.prevRotationPitch = 12.0F;
			clean();
		});
		pause(20);
		then(() -> log("SHOW Trailer playing"));
		pause(16);
		then(() -> mc.displayGuiScreen(new net.aeroclient.gui.clickgui.ClickGuiScreen(null)));
		pause(30);
		then(() -> log("SHOW Trailer mods menu"));
		pause(16);
		then(() -> {
			mc.displayGuiScreen(null);
			mc.gameSettings.thirdPersonView = 2;
			mc.gameSettings.hideGUI = true;
		});
		pause(30);
		then(() -> log("SHOW Trailer third person"));
		pause(16);
		then(() -> {
			mc.gameSettings.thirdPersonView = 0;
			mc.gameSettings.hideGUI = false;
		});
		// Better Grass: mining a grass block shows the cracks, not door or other random textures
		then(() -> {
			net.aeroclient.module.Module bg = net.aeroclient.AeroClient.MODULES.getModule("Better Grass");
			if (bg != null) {
				bg.setEnabled(true);
			} else {
				SelfTest.problem("no Better Grass mod");
			}
			mc.player.sendChatMessage("/gamemode survival");
			mc.player.rotationYaw = mc.player.prevRotationYaw = 0.0F;
			mc.player.rotationPitch = mc.player.prevRotationPitch = 62.0F;
			mc.player.inventory.currentItem = 4; // (bread: no tool, so it mines slowly)
			mc.renderGlobal.loadRenderers();
		});
		pause(40);
		then(() -> {
			net.minecraft.util.math.RayTraceResult r = mc.objectMouseOver;
			if (r == null || r.typeOfHit != net.minecraft.util.math.RayTraceResult.Type.BLOCK) {
				SelfTest.problem("not looking at a block for the Better Grass test");
				return;
			}
			minePos = r.getBlockPos();
			mineSide = r.sideHit;
			log("better grass: mining " + mc.world.getBlockState(minePos).getBlock().getLocalizedName());
			mc.playerController.clickBlock(minePos, mineSide);
		});
		for (int i = 0; i < 9; i++) {
			then(() -> {
				if (minePos != null) {
					mc.playerController.onPlayerDamageBlock(minePos, mineSide);
				}
			});
		}
		then(() -> log("SHOW Better Grass mining"));
		pause(2);
		then(() -> {
			if (minePos != null) {
				mc.playerController.resetBlockRemoving();
			}
			mc.player.sendChatMessage("/gamemode creative");
		});
		pause(10);
	}

	private static net.minecraft.util.math.BlockPos minePos;
	private static net.minecraft.util.EnumFacing mineSide;

	private static void phone() {
		then(() -> clean());
		pause(20);
		then(() -> log("SHOW Trailer phone playing"));
		pause(16);
		then(() -> {
			mc.player.rotationYaw = mc.player.prevRotationYaw = 40.0F;
			mc.player.rotationPitch = mc.player.prevRotationPitch = 8.0F;
			mc.gameSettings.thirdPersonView = 2;
		});
		pause(30);
		then(() -> log("SHOW Trailer phone third person"));
		pause(16);
		then(() -> {
			mc.gameSettings.thirdPersonView = 0;
			mc.displayGuiScreen(new net.aeroclient.gui.clickgui.ClickGuiScreen(null));
		});
		pause(30);
		then(() -> log("SHOW Trailer phone mods menu"));
		pause(16);
		then(() -> mc.displayGuiScreen(null));
	}

	private static void vr() {
		then(() -> {
			AeroExtras.testVR = true;
			AeroExtras.testHeadYaw = 0;
			AeroExtras.testHeadPitch = -8.0F;
			AeroExtras.testHeadX = AeroExtras.testHeadZ = 0;
			AeroExtras.testHeadY = 1.6F;
			mc.player.rotationYaw = mc.player.prevRotationYaw = 0.0F;
			VR.askToEnter();
		});
		until("VR to start", VR::on, 200);
		pause(60);
		then(() -> {
			clean();
			for (int h = 0; h < 2; h++) {
				AeroExtras.testHandY[h] = -0.6F;
			}
		});
		pause(30);
		then(() -> log("SHOW Trailer VR world"));
		pause(16);
		then(() -> { // the sword in your right hand, held up in front
			AeroExtras.testHandX[1] = 0.18F;
			AeroExtras.testHandY[1] = -0.25F;
			AeroExtras.testHandZ[1] = -0.35F;
			AeroExtras.testHeadPitch = -20.0F;
		});
		pause(30);
		then(() -> log("SHOW Trailer VR sword"));
		pause(16);
		then(() -> { // look at your left wrist: the hotbar (the same pose as the VR test)
			AeroExtras.testHeadPitch = -40.0F;
			AeroExtras.testLeftYaw = -90.0F;
			AeroExtras.testLeftPitch = 0.0F;
			AeroExtras.testHandX[0] = 0.22F;
			AeroExtras.testHandY[0] = 0.12F;
			AeroExtras.testHandZ[0] = 0.0F;
			AeroExtras.testHandX[1] = 0.0F;
			AeroExtras.testHandY[1] = -0.6F;
			AeroExtras.testHandZ[1] = 0.0F;
			AeroExtras.testAimPitch = -60.0F;
		});
		pause(40);
		then(() -> log("SHOW Trailer VR wrist"));
		pause(16);
		then(() -> AeroExtras.vrExit());
		until("VR to end", () -> !VR.on(), 60);
		then(() -> AeroExtras.testVR = false);
	}
}
