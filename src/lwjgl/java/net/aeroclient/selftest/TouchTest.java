package net.aeroclient.selftest;

import static net.aeroclient.selftest.SelfTest.log;
import static net.aeroclient.selftest.SelfTest.pause;
import static net.aeroclient.selftest.SelfTest.problem;
import static net.aeroclient.selftest.SelfTest.then;

import net.aeroclient.AeroClient;
import net.aeroclient.input.TouchControls;
import net.aeroclient.input.TouchInput;
import net.aeroclient.module.Module;
import net.aeroclient.replay.AeroReplayScreen;
import net.aeroclient.replay.ReplayRecorder;
import net.aeroclient.replay.ReplayViewer;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;

/** TEST ONLY: 4.0.0 phones and tablets, with pretend touches and pretend phone-keyboard typing, in the self-test world. */
final class TouchTest {

	private static final Minecraft mc = Minecraft.getMinecraft();
	private static double startX, startZ;
	private static float startYaw;
	private static BlockPos target;

	private TouchTest() {
	}

	private static void expect(String what, boolean ok) {
		log("touch check: " + what + " = " + (ok ? "yes" : "NO"));
		if (!ok) {
			problem(what);
		}
	}

	/** A pretend touch at (x, y) in GUI units. */
	private static void touch(int type, int id, float gx, float gy) {
		float k = mc.displayWidth / (float) mc.scaledResolution.getScaledWidth();
		AeroExtras.testTouch(type, id, Math.round(gx * k), Math.round(gy * k));
	}

	private static void tapButton(String name) {
		float[] b = TouchControls.buttonAt(name);
		touch(0, 7, b[0], b[1]);
		touch(2, 7, b[0], b[1]);
	}

	private static float sw() {
		return mc.scaledResolution.getScaledWidth();
	}

	private static float sh() {
		return mc.scaledResolution.getScaledHeight();
	}

	static void plan() {
		then(() -> {
			mc.player.sendChatMessage("/gamemode creative");
			mc.player.sendChatMessage("/kill @e[type=!player]");
			mc.player.sendChatMessage("/time set 1000");
			mc.player.sendChatMessage("/fill ~-6 ~ ~-6 ~6 ~5 ~6 air");
			Module hb = AeroClient.MODULES.getModule("AeroHitbox");
			if (hb != null) {
				hb.setEnabled(false);
			}
			TouchInput.testStart();
		});
		pause(30);
		then(() -> {
			mc.ingameGUI.getChatGUI().clearChatMessages(true);
			expect("touch mode is on", TouchInput.touchMode());
			expect("the touch buttons show", TouchControls.showing());
			expect("no pause menu without a mouse grab", mc.currentScreen == null);
			mc.player.rotationYaw = 0.0F;
			mc.player.rotationPitch = 0.0F;
			startX = mc.player.posX;
			startZ = mc.player.posZ;
		});
		// the stick walks you forward
		then(() -> {
			touch(0, 1, sw() * 0.2F, sh() * 0.7F);
			touch(1, 1, sw() * 0.2F, sh() * 0.7F - 40);
		});
		pause(30);
		then(() -> log("SHOW Touch controls while walking"));
		pause(10);
		then(() -> {
			touch(2, 1, sw() * 0.2F, sh() * 0.7F - 40);
			double moved = Math.hypot(mc.player.posX - startX, mc.player.posZ - startZ);
			log("walked " + Math.round(moved * 10) / 10.0 + " blocks");
			expect("the stick walks you", moved > 1.5);
			startYaw = mc.player.rotationYaw;
		});
		// dragging looks around
		then(() -> touch(0, 2, sw() * 0.6F, sh() * 0.5F));
		pause(2);
		for (int i = 1; i <= 6; i++) {
			final int step = i;
			then(() -> touch(1, 2, sw() * 0.6F + step * 10, sh() * 0.5F));
			pause(1);
		}
		then(() -> {
			touch(2, 2, sw() * 0.6F + 60, sh() * 0.5F);
			float turned = mc.player.rotationYaw - startYaw;
			log("turned " + Math.round(turned) + " degrees");
			expect("dragging turns you", turned > 15);
		});
		// jump
		then(() -> {
			float[] b = TouchControls.buttonAt("Jump");
			touch(0, 3, b[0], b[1]);
		});
		pause(3);
		then(() -> {
			expect("the jump button jumps", mc.player.motionY > 0 || !mc.player.onGround);
			float[] b = TouchControls.buttonAt("Jump");
			touch(2, 3, b[0], b[1]);
		});
		pause(20);
		// sneak toggles
		then(() -> tapButton("Sneak"));
		pause(4);
		then(() -> {
			expect("sneak turns on", TouchControls.sneaking() && mc.player.isSneaking());
			tapButton("Sneak");
		});
		pause(4);
		then(() -> expect("and off again", !TouchControls.sneaking() && !mc.player.isSneaking()));
		// the hotbar
		then(() -> {
			float left = sw() / 2 - 91;
			touch(0, 4, left + 4 * 20 + 10, sh() - 10);
			touch(2, 4, left + 4 * 20 + 10, sh() - 10);
		});
		pause(3);
		then(() -> expect("tapping the hotbar picks a slot", mc.player.inventory.currentItem == 4));
		// hold to break, tap to place
		then(() -> {
			target = new BlockPos(mc.player.posX, mc.player.posY - 1, mc.player.posZ + 2);
			mc.player.sendChatMessage("/setblock " + target.getX() + " " + target.getY() + " " + target.getZ() + " stone");
			mc.player.sendChatMessage("/replaceitem entity @p slot.hotbar.4 gold_block 16"); // (the world has to know, too)
			mc.player.rotationYaw = 0.0F;
			mc.player.rotationPitch = 0.0F;
		});
		pause(10);
		then(() -> { // look at the stone
			double dx = target.getX() + 0.5 - mc.player.posX, dz = target.getZ() + 0.5 - mc.player.posZ;
			double dy = target.getY() + 0.5 - (mc.player.posY + mc.player.getEyeHeight());
			mc.player.rotationYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
			mc.player.rotationPitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
		});
		pause(4);
		then(() -> {
			expect("the stone is there", mc.world.getBlockState(target).getBlock() == Blocks.STONE);
			touch(0, 5, sw() * 0.62F, sh() * 0.4F); // hold still
		});
		pause(14);
		then(() -> touch(2, 5, sw() * 0.62F, sh() * 0.4F));
		pause(6);
		then(() -> expect("holding breaks the block", mc.world.getBlockState(target).getBlock() == Blocks.AIR));
		then(() -> mc.player.sendChatMessage("/setblock " + target.getX() + " " + target.getY() + " " + target.getZ() + " stone"));
		pause(8);
		then(() -> { // a quick tap places the gold block on the stone
			touch(0, 6, sw() * 0.62F, sh() * 0.4F);
			touch(2, 6, sw() * 0.62F, sh() * 0.4F);
		});
		pause(8);
		then(() -> {
			boolean placed = false;
			for (net.minecraft.util.EnumFacing side : net.minecraft.util.EnumFacing.values()) {
				placed |= mc.world.getBlockState(target.offset(side)).getBlock() == Blocks.GOLD_BLOCK;
			}
			expect("a tap places a block", placed);
		});
		// chat and the phone keyboard
		then(() -> tapButton("Chat"));
		pause(6);
		then(() -> {
			expect("the chat button opens chat", mc.currentScreen instanceof GuiChat);
			expect("the phone keyboard opens for chat", TouchInput.keyboardWanted());
			AeroExtras.testType("hi there\bE");
		});
		pause(4);
		then(() -> {
			String typed = mc.currentScreen instanceof GuiChat ? net.minecraft.client.gui.AeroSelfTestAccess.chatText((GuiChat) mc.currentScreen) : "?";
			log("typed: " + typed);
			expect("typing on the phone keyboard writes in chat", "hi therE".equals(typed));
			AeroExtras.testType("\n");
		});
		pause(6);
		then(() -> {
			expect("enter sends it and closes chat", mc.currentScreen == null);
			expect("the keyboard closes again", !TouchInput.keyboardWanted());
		});
		// the pause button, and tapping a menu button
		then(() -> tapButton("Pause"));
		pause(6);
		then(() -> expect("the pause button pauses", mc.currentScreen instanceof GuiIngameMenu));
		then(() -> log("SHOW Touch: the pause menu"));
		pause(10);
		then(() -> {
			for (GuiButton b : net.minecraft.client.gui.AeroSelfTestAccess.buttons(mc.currentScreen)) {
				if (b.id == 4) { // Back to Game
					touch(0, 8, b.xPosition + b.width / 2.0F, b.yPosition + net.minecraft.client.gui.AeroSelfTestAccess.height(b) / 2.0F);
					touch(2, 8, b.xPosition + b.width / 2.0F, b.yPosition + net.minecraft.client.gui.AeroSelfTestAccess.height(b) / 2.0F);
				}
			}
		});
		pause(8);
		then(() -> expect("a tap on Back to Game closes the menu", mc.currentScreen == null));
		// the Replay Editor on a touch screen
		then(() -> {
			net.aeroclient.replay.Replay r = ReplayRecorder.instantReplay();
			if (r == null || ReplayViewer.whyNot(r) != null) {
				problem("no instant replay to open");
				return;
			}
			mc.displayGuiScreen(new AeroReplayScreen(null, r, true));
		});
		pause(6);
		then(() -> {
			ReplayViewer.setPlaying(false);
			ReplayViewer.setFreePose(ReplayViewer.currentPose());
			ReplayViewer.setCamera(ReplayViewer.CAM_FREE);
		});
		pause(6);
		then(() -> log("SHOW Touch: Replay Editor with fly buttons"));
		pause(10);
		then(() -> mc.displayGuiScreen(null));
		pause(10);
		then(() -> {
			expect("back in the game after the editor", mc.currentScreen == null && !ReplayViewer.active());
			log("SHOW Touch controls");
		});
		pause(10);
		then(() -> log("DONE: " + SelfTest.problems + " problems"));
		pause(20);
		then(() -> mc.shutdown());
	}
}
