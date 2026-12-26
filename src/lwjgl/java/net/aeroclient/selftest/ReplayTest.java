package net.aeroclient.selftest;

import static net.aeroclient.selftest.SelfTest.log;
import static net.aeroclient.selftest.SelfTest.pause;
import static net.aeroclient.selftest.SelfTest.problem;
import static net.aeroclient.selftest.SelfTest.show;
import static net.aeroclient.selftest.SelfTest.then;

import net.aeroclient.AeroClient;
import net.aeroclient.input.Controller;
import net.aeroclient.module.Module;
import net.aeroclient.replay.AeroReplayScreen;
import net.aeroclient.replay.editor.EditProject;
import net.aeroclient.replay.editor.ReplayEditor;
import net.aeroclient.replay.AeroReplaysScreen;
import net.aeroclient.replay.Replay;
import net.aeroclient.replay.ReplayRecorder;
import net.aeroclient.replay.ReplayViewer;
import net.aeroclient.replay.Replays;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;

/** TEST ONLY: Batch 6 (Replays) in the self-test world. */
final class ReplayTest {

	private static final Minecraft mc = Minecraft.getMinecraft();
	private static BlockPos pillar;
	private static double[] lookAtFirst;
	private static int savedBefore;

	private ReplayTest() {
	}

	private static void expect(String what, boolean ok) {
		log("replay check: " + what + " = " + (ok ? "yes" : "NO"));
		if (!ok) {
			problem(what);
		}
	}

	private static void press(int id) {
		try {
			for (net.minecraft.client.gui.GuiButton b : net.minecraft.client.gui.AeroSelfTestAccess.buttons(mc.currentScreen)) {
				if (b.id == id) {
					java.lang.reflect.Method m = net.minecraft.client.gui.GuiScreen.class.getDeclaredMethod("actionPerformed",
							net.minecraft.client.gui.GuiButton.class);
					m.setAccessible(true);
					m.invoke(mc.currentScreen, b);
					return;
				}
			}
			problem("no button " + id);
		} catch (Exception e) {
			problem("pressing " + id + ": " + e);
		}
	}

	static void plan() {
		then(() -> {
			mc.player.sendChatMessage("/gamemode creative");
			mc.player.sendChatMessage("/kill @e[type=!player]");
			mc.player.sendChatMessage("/fill ~-12 ~ ~-12 ~12 ~8 ~12 air");
			mc.player.sendChatMessage("/time set 1000");
			Module hb = AeroClient.MODULES.getModule("AeroHitbox");
			if (hb != null) {
				hb.setEnabled(false);
			}
		});
		pause(30);
		then(() -> {
			mc.player.sendChatMessage("/gamemode survival");
			String[] hotbar = { "diamond_sword", "bow", "cooked_beef 12", "stone 64", "torch 30", "golden_apple 3", "iron_pickaxe",
					"water_bucket", "planks 40" };
			for (int i = 0; i < hotbar.length; i++) {
				mc.player.sendChatMessage("/replaceitem entity @p slot.hotbar." + i + " " + hotbar[i]);
			}
			mc.player.sendChatMessage("/replaceitem entity @p slot.weapon.offhand shield");
			mc.player.sendChatMessage("/replaceitem entity @p slot.armor.head iron_helmet");
			mc.player.sendChatMessage("/replaceitem entity @p slot.armor.chest diamond_chestplate");
			mc.player.sendChatMessage("/xp -1000L @p"); // (the test world is kept between runs: start from the same place)
			mc.player.sendChatMessage("/xp 7L");
			mc.player.sendChatMessage("/effect @p instant_health 1 5");
			mc.player.sendChatMessage("/effect @p instant_damage 1 0");
			mc.player.inventory.currentItem = 0;
		});
		pause(20);
		then(() -> {
			mc.player.sendChatMessage("/summon cow ~4 ~ ~6");
			mc.player.sendChatMessage("/summon zombie ~-4 ~ ~8 {NoAI:1b,PersistenceRequired:1b}");
			mc.ingameGUI.getChatGUI().clearChatMessages(true);
			mc.player.rotationYaw = 0.0F;
			mc.player.rotationPitch = 10.0F;
			savedBefore = Replays.list().size();
			// walk forward and turn with a pretend controller, so there's something to watch
			Controller.testMode = true;
			Controller.testSticks(0.0F, -0.8F, 0.25F, 0.0F);
		});
		pause(70);
		then(() -> {
			Controller.testSticks(0, 0, 0, 0);
			net.aeroclient.emote.AeroEmoteWheelScreen wheel = new net.aeroclient.emote.AeroEmoteWheelScreen(21);
			wheel.testPoint = 2; // Dance
			mc.displayGuiScreen(wheel);
		});
		pause(14);
		then(() -> log("SHOW Emote wheel"));
		pause(12);
		then(() -> {
			((net.aeroclient.emote.AeroEmoteWheelScreen) mc.currentScreen).testChoose(2);
			expect("the emote wheel starts a dance", net.aeroclient.emote.Emotes.emoteOf(mc.player) == 3 && mc.currentScreen == null);
			expect("the camera turns to face you for it", mc.gameSettings.thirdPersonView == 2);
		});
		pause(30);
		then(() -> log("SHOW Emote: dancing (F5)"));
		pause(66);
		then(() -> {
			expect("the dance ended and the camera came back", net.aeroclient.emote.Emotes.emoteOf(mc.player) == 0
					&& mc.gameSettings.thirdPersonView == 0);
			pillar = new BlockPos(mc.player).add(0, 0, 3);
			mc.player.sendChatMessage("/fill " + pillar.getX() + " " + pillar.getY() + " " + pillar.getZ() + " " + pillar.getX() + " "
					+ (pillar.getY() + 2) + " " + pillar.getZ() + " gold_block");
		});
		pause(30);
		then(() -> {
			Controller.testSticks(0.0F, 0.6F, -0.3F, 0.0F); // walk back a little
		});
		pause(30);
		then(() -> {
			Controller.testSticks(0, 0, 0, 0);
			Controller.testMode = false;
			expect("gold pillar placed", mc.world.getBlockState(pillar).getBlock() == Blocks.GOLD_BLOCK);
			expect("instant replay has a few seconds", ReplayRecorder.instantSeconds() >= 5);
			Replay r = ReplayRecorder.instantReplay();
			log("instant replay: " + (r == null ? "none" : r.length() + " ticks, " + r.actors.size() + " in it, " + r.blocks.size()
					+ " block changes"));
			expect("the pillar's blocks were recorded", r != null && r.blocks.size() >= 3);
			expect("you and the mobs are in it", r != null && r.actors.size() >= 3);
			if (r != null && r.self() != null) {
				Replay.State last = r.stateOf(r.length() - 1, r.self().id);
				float lowest = 99;
				for (int t = 0; t < r.length(); t++) {
					Replay.State s = r.stateOf(t, r.self().id);
					if (s != null && s.hud != null) {
						lowest = Math.min(lowest, s.hud.health);
					}
				}
				log("lowest health recorded: " + lowest);
				expect("your hotbar and hearts were recorded", last != null && last.hud != null && last.hud.items[0] != 0
						&& lowest > 0 && lowest < 20 && !last.hud.creative);
				expect("your armor and shield were recorded", last != null && last.armor != null && last.armor[1] != 0 && last.offItem != 0);
				int danced = 0;
				for (int t = 0; t < r.length(); t++) {
					Replay.State s = r.stateOf(t, r.self().id);
					if (s != null && s.emote == 3) {
						danced++;
					}
				}
				log("dance recorded in " + danced + " ticks");
				expect("your dance was recorded", danced > 40);
				try {
					Replay back = Replay.read(r.write());
					Replay.State b = back.stateOf(back.length() - 1, back.self().id);
					expect("saved and opened again, it's all still there", b != null && b.hud != null && b.hud.same(last.hud)
							&& b.armor != null && b.armor[1] == last.armor[1] && b.offItem == last.offItem);
				} catch (java.io.IOException e) {
					problem("replay file: " + e);
				}
			}
			if (r != null && r.self() != null) {
				int have = 0;
				for (int t = 0; t < r.length(); t++) {
					if (r.stateOf(t, r.self().id) != null) {
						have++;
					}
				}
				log("self actor " + r.self().id + " (" + r.self().name + ") in " + have + " of " + r.length() + " ticks; first: "
						+ (r.stateOf(0, r.self().id) == null ? "missing" : r.stateOf(0, r.self().id).y));
				for (Replay.Actor a : r.actors) {
					log("actor " + a.id + " " + a.name + " self " + a.self);
				}
			}
			mc.displayGuiScreen(new AeroReplayScreen(null, r, true));
		});
		pause(6);
		then(() -> {
			expect("watching", ReplayViewer.active());
			ReplayViewer.setPlaying(false);
			ReplayViewer.seek(0);
			ReplayViewer.setCamera(ReplayViewer.CAM_AROUND);
		});
		pause(10);
		then(() -> expect("at the start the pillar isn't there yet", mc.world.getBlockState(pillar).getBlock() == Blocks.AIR));
		then(() -> log("camera: " + ReplayViewer.debug()));
		then(() -> log("SHOW Replay: the start, around you"));
		pause(16);
		then(() -> {
			ReplayViewer.seek(ReplayViewer.replay().length() * 0.45);
			ReplayViewer.setCamera(ReplayViewer.CAM_YOU);
		});
		pause(10);
		then(() -> {
			log("camera: " + ReplayViewer.debug());
			expect("the You camera shows your hand", net.aeroclient.replay.ReplayPov.handShown());
			expect("the You camera shows your hotbar and hearts", net.aeroclient.replay.ReplayPov.hudShown());
		});
		then(() -> log("SHOW Replay: as you saw it"));
		pause(16);
		then(() -> {
			ReplayViewer.seek(ReplayViewer.replay().length() - 1);
			ReplayViewer.setCamera(ReplayViewer.CAM_FREE);
			ReplayViewer.turnCamera(0.0F, 25.0F);
			for (int i = 0; i < 10; i++) {
				ReplayViewer.moveCamera(-0.5F, 0.0F, 0.35F); // back and up
			}
		});
		pause(10);
		then(() -> expect("at the end the pillar is back", mc.world.getBlockState(pillar).getBlock() == Blocks.GOLD_BLOCK));
		then(() -> log("SHOW Replay: free camera (your own world)"));
		pause(16);
		// the Replay Editor: the game in a box, camera keyframes, the other tracks, undo
		then(() -> {
			expect("the game is drawn in the editor's box", ReplayEditor.viewport() != null);
			ReplayEditor.seek(0);
			ReplayViewer.setCamera(ReplayViewer.CAM_FREE);
			ReplayViewer.setFreePose(new double[] { pillar.getX() + 6, pillar.getY() + 4, pillar.getZ() - 6, 45, 25, 0 });
			ReplayEditor.cameraMovedByHand();
			editor().addCameraKey();
			ReplayEditor.seek(ReplayViewer.replay().length() * 0.7);
			ReplayViewer.setFreePose(new double[] { pillar.getX() - 5, pillar.getY() + 6, pillar.getZ() + 5, 225, 32, 0 });
			ReplayEditor.cameraMovedByHand();
			editor().addCameraKey();
			EditProject p = ReplayEditor.project();
			p.add(EditProject.FOV, (int) (ReplayViewer.replay().length() * 0.35), new double[] { 50 });
			p.add(EditProject.TIME, 0, new double[] { 1000 });
			p.add(EditProject.TIME, (int) (ReplayViewer.replay().length() * 0.7), new double[] { 13000 });
			expect("two camera keyframes", p.keys(EditProject.CAMERA).size() == 2);
			ReplayEditor.seek(ReplayViewer.replay().length() * 0.35); // halfway along the path
			ReplayEditor.selected = p.keys(EditProject.CAMERA).get(1);
			editor().show(3, 0);
		});
		pause(10);
		then(() -> {
			expect("the camera follows the keyframes", ReplayViewer.pathDriving());
			double[] pose = ReplayViewer.currentPose();
			log("path camera at " + (int) pose[0] + ", " + (int) pose[1] + ", " + (int) pose[2] + " yaw " + (int) pose[3]);
			expect("the camera is between its keyframes", pose[1] > pillar.getY() + 4.2 && pose[1] < pillar.getY() + 5.8);
			expect("the FOV keyframe is used", Math.abs(ReplayEditor.fov() - 50) < 1);
		});
		then(() -> ReplayEditor.seek(ReplayViewer.replay().length() * 0.66)); // near the second keyframe, looking at the pillar
		pause(6);
		then(() -> log("SHOW Replay Editor: camera keyframes"));
		pause(16);
		then(() -> editor().show(0, 0));
		pause(4);
		then(() -> log("SHOW Replay Editor: player list"));
		pause(16);
		then(() -> editor().show(1, 0));
		pause(4);
		then(() -> log("SHOW Replay Editor: visuals"));
		pause(16);
		then(() -> editor().show(1, 1));
		pause(4);
		then(() -> log("SHOW Replay Editor: export"));
		pause(16);
		// the new cameras: each one sits near who it follows and looks at them
		for (int mode = ReplayViewer.CAM_ORBIT; mode < ReplayViewer.CAM_COUNT; mode++) {
			final int m = mode;
			then(() -> {
				editor().show(2, 0);
				ReplayEditor.cameraMovedByHand();
				ReplayViewer.camDistance = 5.0F;
				ReplayViewer.camHeight = 1.0F;
				ReplayViewer.setCamera(m);
			});
			pause(4);
			then(() -> {
				double[] pose = ReplayViewer.currentPose();
				net.minecraft.entity.Entity self = ReplayViewer.ghostOfYou();
				double d = Math.sqrt(Math.pow(pose[0] - self.posX, 2) + Math.pow(pose[1] - self.posY - self.getEyeHeight(), 2)
						+ Math.pow(pose[2] - self.posZ, 2));
				log("camera " + ReplayViewer.CAM_NAMES[m] + ": " + Math.round(d * 10) / 10.0 + " blocks away, yaw " + Math.round(pose[3])
						+ ", pitch " + Math.round(pose[4]));
				expect(ReplayViewer.CAM_NAMES[m] + " camera works", ReplayViewer.camera() == m && !Double.isNaN(pose[0])
						&& (m == ReplayViewer.CAM_TRACK || d > 2.0 && d < 9.0));
			});
			if (mode == ReplayViewer.CAM_ORBIT || mode == ReplayViewer.CAM_TOP) {
				then(() -> log("SHOW Replay Editor camera: " + ReplayViewer.CAM_NAMES[m]));
				pause(12);
			}
		}
		// your dance, seen from the front
		then(() -> {
			int t = -1;
			Replay r = ReplayViewer.replay();
			for (int k = 0; k < r.length() && t < 0; k++) {
				Replay.State s = r.stateOf(k, r.self().id);
				if (s != null && s.emote == 3 && s.emoteAge >= 25) {
					t = k;
				}
			}
			ReplayEditor.project().on[EditProject.CAMERA] = false; // (not the camera keyframes)
			ReplayEditor.seek(Math.max(0, t));
			ReplayViewer.camDistance = 3.5F;
			ReplayViewer.camHeight = 0.6F;
			ReplayViewer.setCamera(ReplayViewer.CAM_FRONT);
		});
		pause(6);
		then(() -> expect("your ghost dances in the replay", net.aeroclient.emote.Emotes.emoteOf(ReplayViewer.ghostOfYou()) == 3));
		then(() -> log("SHOW Replay: your dance (Facing You camera)"));
		pause(12);
		then(() -> ReplayViewer.setCamera(ReplayViewer.CAM_YOU));
		pause(6);
		then(() -> log("SHOW Replay: You camera during your dance"));
		pause(12);
		// bug hunt: keyframes dragged over others, Look At cuts, Follow Behind after a jump, side panel clicks
		then(() -> {
			EditProject p = ReplayEditor.project();
			java.util.List<EditProject.Key> fov = p.keys(EditProject.FOV);
			int before = fov.size();
			EditProject.Key a = p.add(EditProject.FOV, 5, new double[] { 40 });
			p.add(EditProject.FOV, 9, new double[] { 80 });
			p.move(EditProject.FOV, a, 9); // dragged over the other one...
			p.move(EditProject.FOV, a, 13); // ...and on past it
			p.dropped(EditProject.FOV, a);
			expect("dragging a keyframe over another doesn't delete it", fov.size() == before + 2);
			p.move(EditProject.FOV, a, 9);
			p.dropped(EditProject.FOV, a);
			expect("letting go on another one replaces it", fov.size() == before + 1);
			fov.removeIf(k -> k.tick == 9);
		});
		then(() -> {
			EditProject p = ReplayEditor.project();
			p.on[EditProject.CAMERA] = false;
			int len = ReplayViewer.replay().length();
			p.add(EditProject.CUTS, (int) (len * 0.1), new double[] { ReplayViewer.CAM_TRACK, 4, 1, 90, 0 });
			ReplayViewer.setFreePose(new double[] { pillar.getX() + 20, pillar.getY() + 10, pillar.getZ(), 0, 0, 0 });
			ReplayViewer.setCamera(ReplayViewer.CAM_FREE);
			ReplayEditor.seek(len * 0.15);
		});
		pause(3);
		then(() -> {
			double[] first = ReplayViewer.currentPose();
			ReplayViewer.setFreePose(new double[] { pillar.getX() - 20, pillar.getY() + 2, pillar.getZ() + 7, 0, 0, 0 });
			ReplayViewer.setCamera(ReplayViewer.CAM_FREE);
			ReplayEditor.cameraMovedByHand();
			ReplayEditor.seek(ReplayViewer.replay().length() * 0.15);
			ReplayTest.lookAtFirst = first;
		});
		pause(3);
		then(() -> {
			double[] again = ReplayViewer.currentPose();
			log("look at cut: " + Math.round(lookAtFirst[0] * 10) / 10.0 + " / " + Math.round(again[0] * 10) / 10.0);
			expect("a Look At cut stands in the same place every time", ReplayViewer.camera() == ReplayViewer.CAM_TRACK
					&& Math.abs(lookAtFirst[0] - again[0]) < 0.01 && Math.abs(lookAtFirst[2] - again[2]) < 0.01);
			ReplayEditor.project().keys(EditProject.CUTS).clear();
			ReplayViewer.camDistance = 4.0F;
			ReplayViewer.camHeight = 1.0F;
			ReplayViewer.camTurn = 0.0F;
			ReplayViewer.setCamera(ReplayViewer.CAM_CHASE);
			ReplayEditor.cameraMovedByHand();
			ReplayEditor.seek(0);
		});
		pause(10);
		then(() -> ReplayEditor.seek(ReplayViewer.replay().length() * 0.95)); // a big jump
		pause(1);
		then(() -> {
			double[] pose = ReplayViewer.currentPose();
			net.minecraft.entity.Entity self = ReplayViewer.ghostOfYou();
			double d = Math.sqrt(Math.pow(pose[0] - self.posX, 2) + Math.pow(pose[2] - self.posZ, 2));
			log("follow behind right after a jump: " + Math.round(d * 10) / 10.0 + " blocks away");
			expect("Follow Behind jumps with the playhead (no long glide)", d < 6.0);
			ReplayViewer.setCamera(ReplayViewer.CAM_ORBIT);
			editor().show(2, 0);
			editor().testScrollSide(400);
		});
		pause(3);
		then(() -> {
			AeroReplayScreen s = editor();
			String exitTip = s.testTipAt(s.width - 10, 7), tabTip = s.testTipAt(s.width - 30, s.height * 0 + 14 + 9);
			log("after scrolling the side panel: X button = " + exitTip + ", tab = " + tabTip);
			expect("buttons scrolled out of sight don't take clicks", "Exit the replay (Esc)".equals(exitTip) && "".equals(tabTip));
			s.testScrollSide(0);
			ReplayEditor.project().on[EditProject.CAMERA] = true;
		});
		// Camera Cuts: the video switches cameras by itself
		then(() -> {
			EditProject p = ReplayEditor.project();
			p.on[EditProject.CAMERA] = false; // (the camera path would win)
			int len = ReplayViewer.replay().length();
			p.add(EditProject.CUTS, 0, new double[] { ReplayViewer.CAM_ORBIT, 5, 1, 0, 30 });
			p.add(EditProject.CUTS, (int) (len * 0.5), new double[] { ReplayViewer.CAM_CHASE, 4, 1.5, 0, 20 });
			ReplayEditor.seek(len * 0.2);
		});
		pause(4);
		then(() -> {
			expect("a camera cut switches to Orbit", ReplayViewer.camera() == ReplayViewer.CAM_ORBIT);
			ReplayEditor.seek(ReplayViewer.replay().length() * 0.7);
		});
		pause(4);
		then(() -> {
			expect("the next cut switches to Follow Behind", ReplayViewer.camera() == ReplayViewer.CAM_CHASE);
			ReplayEditor.selected = ReplayEditor.project().keys(EditProject.CUTS).get(1);
			editor().show(3, 0);
		});
		pause(4);
		then(() -> log("SHOW Replay Editor: camera cuts"));
		pause(12);
		then(() -> {
			ReplayEditor.project().on[EditProject.CAMERA] = true;
			ReplayEditor.project().keys(EditProject.CUTS).clear();
		});
		then(() -> {
			editor().show(3, 0);
			int before = ReplayEditor.project().keys(EditProject.CAMERA).size();
			ReplayEditor.remember();
			ReplayEditor.project().add(EditProject.CAMERA, 5, ReplayViewer.currentPose());
			ReplayEditor.undo();
			expect("undo takes the keyframe away", ReplayEditor.project().keys(EditProject.CAMERA).size() == before);
			ReplayEditor.redo();
			expect("redo puts it back", ReplayEditor.project().keys(EditProject.CAMERA).size() == before + 1);
			ReplayEditor.undo();
			ReplayEditor.shown = false;
		});
		pause(6);
		then(() -> expect("hidden editor: the game fills the screen", ReplayEditor.viewport() == null));
		then(() -> log("SHOW Replay Editor hidden"));
		pause(16);
		then(() -> ReplayEditor.shown = true);
		pause(4);
		then(() -> editor().saveClip()); // File, Save Clip
		pause(10);
		then(() -> expect("the clip was saved", Replays.list().size() == savedBefore + 1));
		then(() -> editor().exit());
		pause(10);
		then(() -> {
			expect("stopped watching", !ReplayViewer.active() && mc.getRenderViewEntity() == mc.player && !mc.gameSettings.hideGUI);
			expect("the pillar is still there after", mc.world.getBlockState(pillar).getBlock() == Blocks.GOLD_BLOCK);
		});
		show("Replays list", () -> new AeroReplaysScreen(null));
		then(() -> {
			Replays.Info newest = Replays.list().get(0);
			Replay r = Replays.load(newest.name);
			expect("the saved clip opens", r != null && r.length() > 20 && newest.here());
			expect("the clip's keyframes were saved with it", r != null && r.edits != null && r.edits.contains("tracks"));
			mc.displayGuiScreen(new AeroReplayScreen(null, r, false));
		});
		pause(10);
		then(() -> {
			expect("watching the saved clip", ReplayViewer.active());
			expect("its keyframes came back", ReplayEditor.project() != null
					&& ReplayEditor.project().keys(EditProject.CAMERA).size() == 2);
		});
		then(() -> mc.displayGuiScreen(null));
		pause(6);
		then(() -> {
			expect("stopped again", !ReplayViewer.active());
			mc.gameSettings.thirdPersonView = 0;
			net.aeroclient.emote.EmotesModule.doEmote(1); // wave...
			mc.displayGuiScreen(new AeroReplayScreen(null, ReplayRecorder.instantReplay(), true)); // ...and open a replay right away
		});
		pause(60);
		then(() -> mc.displayGuiScreen(null));
		pause(10);
		then(() -> {
			expect("after the replay, the camera isn't stuck facing you", mc.gameSettings.thirdPersonView == 0);
			ReplayRecorder.start();
			mc.player.sendChatMessage("/gamemode creative");
		});
		pause(50);
		then(() -> {
			Replays.saveRecording(ReplayRecorder.stop());
			expect("a recording was saved", Replays.list().size() == savedBefore + 2);
		});
		then(() -> log("DONE: " + SelfTest.problems + " problems"));
		pause(20);
		then(() -> mc.shutdown());
	}

	private static AeroReplayScreen editor() {
		return (AeroReplayScreen) net.minecraft.client.Minecraft.getMinecraft().currentScreen;
	}
}
