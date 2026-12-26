package net.aeroclient.selftest;

import static net.aeroclient.selftest.SelfTest.log;
import static net.aeroclient.selftest.SelfTest.pause;
import static net.aeroclient.selftest.SelfTest.problem;
import static net.aeroclient.selftest.SelfTest.then;

import java.util.List;

import net.aeroclient.AeroClient;
import net.aeroclient.buildplan.AeroBuildPlansScreen;
import net.aeroclient.buildplan.BuildPlan;
import net.aeroclient.buildplan.BuildPlansModule;
import net.aeroclient.gui.AeroMusicScreen;
import net.aeroclient.module.Module;
import net.aeroclient.module.chat.ServerPopupsModule;
import net.aeroclient.module.performance.AutoSmoothModule;
import net.aeroclient.module.performance.RenderScaleModule;
import net.aeroclient.module.utility.MusicPlayerModule;
import net.aeroclient.replay.AeroReplayScreen;
import net.aeroclient.replay.AeroReplaySendScreen;
import net.aeroclient.replay.Replay;
import net.aeroclient.replay.ReplayRecorder;
import net.aeroclient.replay.Replays;
import net.aeroclient.replay.ReplayViewer;
import net.aeroclient.replay.editor.EditProject;
import net.aeroclient.replay.editor.ReplayEditor;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.minecraft.client.Minecraft;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;

/** TEST ONLY: 4.3.0 (-Daero.selftest=v43): Auto Smooth, titles, slow motion, music, sending replays, pop-ups, build plans. */
final class V43Test {

	private static final Minecraft mc = Minecraft.getMinecraft();
	private static int distanceBefore, popupsBefore;
	private static String replayName, received, planName;
	private static BlockPos base;

	private V43Test() {
	}

	private static void expect(String what, boolean ok) {
		log("v43 check: " + what + " = " + (ok ? "yes" : "NO"));
		if (!ok) {
			problem(what);
		}
	}

	private static AeroReplayScreen editor() {
		return mc.currentScreen instanceof AeroReplayScreen ? (AeroReplayScreen) mc.currentScreen : null;
	}

	static void plan() {
		then(() -> {
			mc.player.sendChatMessage("/gamemode creative");
			mc.player.sendChatMessage("/kill @e[type=!player]");
			mc.player.sendChatMessage("/time set 1000");
			mc.player.sendChatMessage("/weather clear");
			mc.player.sendChatMessage("/fill ~-12 ~ ~-12 ~12 ~8 ~12 air");
			mc.ingameGUI.getChatGUI().clearChatMessages(true);
		});
		pause(30);

		// ---------------- Auto Smooth ----------------
		then(() -> {
			Module m = AeroClient.MODULES.getModule("Auto Smooth");
			expect("Auto Smooth is in the mod list", m != null);
			Module rd = AeroClient.MODULES.getModule("Auto Render Distance");
			if (rd != null) {
				rd.setEnabled(false);
			}
			Module rs = AeroClient.MODULES.getModule("Render Scale");
			if (rs != null) {
				rs.setEnabled(false);
			}
			mc.gameSettings.renderDistanceChunks = 8;
			distanceBefore = 8;
			m.setEnabled(false);
			m.setEnabled(true);
			expect("starts at full sharpness", AutoSmoothModule.scale() > 0.999F);
			for (int i = 0; i < 5; i++) {
				AutoSmoothModule.testStep(true); // slow: sharpness down a step each time
			}
			log("Auto Smooth after 5 slow steps: " + AutoSmoothModule.status() + ", world drawn at " + RenderScaleModule.currentPercent() + "%");
			expect("slow: sharpness goes down to 50%", RenderScaleModule.currentPercent() == 50);
			AutoSmoothModule.testStep(true);
			expect("then fewer particles", AutoSmoothModule.status().contains("fewer particles"));
			AutoSmoothModule.testStep(true);
			expect("then render distance one less", mc.gameSettings.renderDistanceChunks == distanceBefore - 1);
		});
		pause(20);
		then(() -> log("SHOW Auto Smooth: lowered while slow"));
		pause(4);
		then(() -> {
			for (int i = 0; i < 8; i++) {
				AutoSmoothModule.testStep(false); // smooth again: everything comes back, last taken first
			}
			log("Auto Smooth after smooth steps: " + AutoSmoothModule.status());
			expect("smooth again: render distance back", mc.gameSettings.renderDistanceChunks == distanceBefore);
			expect("smooth again: full sharpness and particles back", AutoSmoothModule.scale() > 0.999F && !AutoSmoothModule.status().contains("fewer"));
			mc.gameSettings.renderDistanceChunks = 6; // you change it yourself...
		});
		pause(4);
		then(() -> {
			AutoSmoothModule.testStep(true);
			AutoSmoothModule.testStep(true);
			AutoSmoothModule.testStep(true);
			AutoSmoothModule.testStep(true);
			AutoSmoothModule.testStep(true);
			AutoSmoothModule.testStep(true);
			AutoSmoothModule.testStep(true); // (down to render distance 5)
			AeroClient.MODULES.getModule("Auto Smooth").setEnabled(false);
			expect("turned off: your own render distance (6) comes back", mc.gameSettings.renderDistanceChunks == 6);
			expect("turned off: full sharpness", RenderScaleModule.currentPercent() == 100);
			mc.gameSettings.renderDistanceChunks = distanceBefore;
		});
		pause(10);

		// ---------------- server pop-ups ----------------
		then(() -> {
			popupsBefore = ServerPopupsModule.shownCount();
			ServerPopupsModule.testReset();
			mc.player.sendChatMessage("/tellraw @p {\"text\":\"[Popup] Bedwars starting! | Get to your island\"}");
		});
		pause(15);
		then(() -> {
			expect("a server's [Popup] message becomes a pop-up", ServerPopupsModule.shownCount() == popupsBefore + 1);
			log("SHOW Server pop-up");
			ServerPopupsModule.testReset();
			boolean player = ServerPopupsModule.handle(new TextComponentString("<Steve> [Popup] free diamonds | click here"));
			expect("a player can't make one (their message starts with their name)", !player);
			ServerPopupsModule.testReset();
			expect("[Popup!] makes a warning one", ServerPopupsModule.handle(new TextComponentString("[Popup!] Lava is rising | Climb up!")));
			ServerPopupsModule.testReset();
			expect("an ordinary message stays a chat line", !ServerPopupsModule.handle(new TextComponentString("Welcome to the server")));
		});
		pause(30);

		// ---------------- build plans ----------------
		then(() -> {
			expect("build plans work in your own world", BuildPlansModule.allowed());
			BlockPos me = new BlockPos(mc.player.posX, mc.player.posY, mc.player.posZ);
			base = me.add(3, 0, 3);
			mc.player.sendChatMessage("/fill " + base.getX() + " " + base.getY() + " " + base.getZ() + " " + (base.getX() + 2) + " "
					+ (base.getY() + 2) + " " + (base.getZ() + 2) + " minecraft:planks");
			mc.player.sendChatMessage("/setblock " + (base.getX() + 1) + " " + (base.getY() + 3) + " " + (base.getZ() + 1) + " minecraft:glowstone");
		});
		pause(20);
		then(() -> {
			BuildPlansModule m = BuildPlansModule.get();
			m.setEnabled(true);
			m.corner1 = base;
			m.corner2 = base.add(2, 3, 2);
			planName = m.saveMarked();
			expect("a build is saved as a plan (28 blocks)", planName != null && BuildPlansModule.load(planName) != null
					&& BuildPlansModule.load(planName).blockCount() == 28);
			BuildPlan p = BuildPlansModule.load(planName);
			byte[] b = p.toBytes();
			BuildPlan again = BuildPlan.fromBytes(b);
			expect("a plan reads back the same", again != null && again.blockCount() == 28 && again.sx == 3 && again.sy == 4);
			m.corner1 = m.corner2 = null;
			m.place(p, false);
			m.origin = base.add(-7, 0, 0); // next to the real one
		});
		pause(15);
		then(() -> {
			int[] pr = BuildPlansModule.get().progress();
			log("plan: " + pr[0] + " of " + pr[1] + " placed, " + pr[2] + " wrong, " + BuildPlansModule.get().ghostCount() + " ghost blocks");
			expect("the ghost shows every block still to place", pr[1] == 28 && pr[0] == 0 && BuildPlansModule.get().ghostCount() == 28);
			BlockPos o = BuildPlansModule.get().origin;
			mc.player.sendChatMessage("/fill " + o.getX() + " " + o.getY() + " " + o.getZ() + " " + (o.getX() + 2) + " " + o.getY() + " "
					+ (o.getZ() + 2) + " minecraft:planks");
			// stand back and look at the ghost (and the real one beside it)
			mc.player.sendChatMessage("/tp @p " + (o.getX() + 4.5) + " " + (o.getY() + 2) + " " + (o.getZ() + 9.5) + " 165 18");
		});
		pause(20);
		then(() -> {
			int[] pr = BuildPlansModule.get().progress();
			expect("placing blocks counts them as done (9 of 28)", pr[0] == 9 && BuildPlansModule.get().ghostCount() == 19);
			log("SHOW Build plan ghost");
		});
		pause(6);
		then(() -> {
			BuildPlansModule.get().turn();
			mc.displayGuiScreen(new AeroBuildPlansScreen(null));
		});
		pause(15);
		then(() -> {
			expect("turned, it still has 28 blocks", BuildPlansModule.get().progress()[1] == 28);
			log("SHOW Build Plans screen");
		});
		pause(6);
		then(() -> {
			mc.displayGuiScreen(null);
			BuildPlansModule.get().clearPlaced();
			BuildPlansModule.delete(planName);
			expect("a deleted plan is gone", !BuildPlansModule.list().contains(planName));
			mc.player.sendChatMessage("/fill ~-12 ~ ~-12 ~12 ~8 ~12 air");
		});
		pause(15);

		// ---------------- the Music Player ----------------
		then(() -> {
			AeroExtras.testMusic = true;
			MusicPlayerModule m = MusicPlayerModule.get();
			for (String s : new java.util.ArrayList<>(m.songs())) {
				m.remove(m.songs().indexOf(s));
			}
			m.addSong("Night Ride.mp3", new byte[1200]);
			m.addSong("Blocky Beats.ogg", new byte[900]);
			m.addSong("Sunrise.wav", new byte[700]);
			List<String> songs = m.songs();
			expect("three songs added (kept in the browser)", songs.size() == 3);
			m.play(0);
			expect("a song plays", m.playing() && m.current() == 0);
			expect("Minecraft's music waits while yours plays", MusicPlayerModule.holdsMinecraftMusic());
			m.next();
			expect("Next goes to the next song", m.current() == 1);
			m.previous();
			expect("Back goes to the song before", m.current() == 0);
			m.seek(90.0F);
			expect("the bar jumps into the song", AeroExtras.musicPosition() >= 89.0F);
			m.previous();
			expect("Back after a while starts the song again", AeroExtras.musicPosition() < 2.0F && m.current() == 0);
			m.nextRepeat();
			expect("Repeat: This Song", MusicPlayerModule.REPEAT_ONE.equals(m.repeatMode()));
			m.nextRepeat();
			m.nextRepeat();
			m.setVolume(0.7F);
			expect("volume", Math.abs(AeroExtras.testVolume - 0.7F) < 0.01F);
			m.seek(60.0F);
			mc.displayGuiScreen(new AeroMusicScreen(null));
		});
		pause(15);
		then(() -> log("SHOW Music Player"));
		pause(4);
		then(() -> {
			MusicPlayerModule m = MusicPlayerModule.get();
			m.playPause();
			expect("pause: Minecraft's music may play again", !m.playing() && !MusicPlayerModule.holdsMinecraftMusic());
			mc.displayGuiScreen(null);
			// walk a little, so there's something to replay
			mc.player.motionX = 0.3D;
		});
		pause(60);

		// ---------------- the Replay Editor: titles, slow motion, music ----------------
		then(() -> {
			Replay r = ReplayRecorder.instantReplay();
			expect("a replay to edit", r != null && r.length() > 20);
			mc.displayGuiScreen(new AeroReplayScreen(null, r, true));
		});
		pause(20);
		then(() -> {
			AeroReplayScreen ed = editor();
			ReplayEditor.seek(ReplayEditor.replay().length() / 2);
			ed.testSlowMo();
			List<EditProject.Key> speed = ReplayEditor.project().keys(EditProject.SPEED);
			double mid = ReplayEditor.replay().length() / 2 + 10;
			double[] v = ReplayEditor.project().eval(EditProject.SPEED, mid);
			StringBuilder keys = new StringBuilder();
			for (EditProject.Key k : speed) {
				keys.append(k.tick).append('=').append(k.v[0]).append(' ');
			}
			log("slow motion: replay " + ReplayEditor.replay().length() + " ticks, playhead " + Math.round(ReplayViewer.time()) + ", speed keys " + keys
					+ ", at " + Math.round(mid) + ": " + (v == null ? "none" : v[0]));
			expect("Slow Motion adds 4 speed keyframes, 25% in the middle", speed.size() == 4 && v != null && Math.abs(v[0] - 0.25) < 0.01);
			double[] before = ReplayEditor.project().eval(EditProject.SPEED, ReplayEditor.replay().length() / 2 - 12);
			expect("...and it ramps smoothly into it", before != null && before[0] < 1.0 && before[0] > 0.25);
			EditProject.Key t = ed.testAddTitle("AERO CLIENT");
			t.v[0] = 30; // (long enough to see)
			expect("a title shows at the playhead", ReplayEditor.project().titleAt(ReplayViewer.time() + 5) == t);
			expect("titles fade in", EditProject.titleAlpha(t, t.tick + 2) < 0.5F && EditProject.titleAlpha(t, t.tick + 20) > 0.99F);
			MusicPlayerModule mp = MusicPlayerModule.get();
			ReplayEditor.project().musicId = mp.songs().get(0);
			ReplayEditor.project().musicName = mp.songs().get(0);
			ReplayEditor.project().musicVolume = 0.6D;
			ReplayEditor.project().musicStart = 12;
			EditProject back = EditProject.fromJson(ReplayEditor.project().toJson());
			expect("titles and music are saved with the edits", back.keys(EditProject.TITLES).size() == 1
					&& "AERO CLIENT".equals(back.keys(EditProject.TITLES).get(0).text) && back.musicId.equals(mp.songs().get(0))
					&& Math.abs(back.musicVolume - 0.6) < 0.01 && back.musicStart == 12);
			ReplayEditor.seek(t.tick + 20);
		});
		pause(15);
		then(() -> log("SHOW Replay title card"));
		pause(4);
		then(() -> {
			editor().testExportWindow();
		});
		pause(10);
		then(() -> log("SHOW Export with music"));
		pause(4);
		then(() -> {
			AeroExtras.testVideoMusic = "";
			int[] range = ReplayEditor.defaultRange();
			ReplayEditor.startExport(range[0], range[1], 30, 4000000);
			log("export with music asked for: " + AeroExtras.testVideoMusic);
			String first = MusicPlayerModule.get().songs().get(0); // ("Blocky Beats.ogg": the list is in ABC order)
			expect("the export gets the song, its volume and where to start", AeroExtras.testVideoMusic.equals(
					MusicPlayerModule.songBytes(first).length + " bytes " + MusicPlayerModule.mime(first) + " volume 0.6 from 12.0"));
			mc.displayGuiScreen(null);
		});
		pause(15);

		// ---------------- sending a replay to a friend ----------------
		then(() -> {
			Replay r = ReplayRecorder.instantReplay();
			replayName = Replays.save(r);
			expect("a replay saved to send", replayName != null);
			byte[] packed = Replays.pack(replayName);
			expect("a replay packs into one file to send", packed != null && Replays.packedInfo(packed) != null);
			received = Replays.saveReceived(packed, "Sam");
			expect("a friend's replay is saved", received != null && received.startsWith("from-Sam"));
			boolean listed = false;
			for (Replays.Info i : Replays.list()) {
				if (i.name.equals(received)) {
					listed = "Sam".equals(i.from) && i.here();
				}
			}
			expect("...and listed as from Sam, watchable here", listed);
			expect("junk isn't taken as a replay", Replays.saveReceived(new byte[] { 1, 2, 3, 4, 5, 6, 7, 8, 9 }, "Sam") == null);
			for (Replays.Info i : Replays.list()) {
				if (i.name.equals(replayName)) {
					mc.displayGuiScreen(new AeroReplaySendScreen(null, i));
				}
			}
		});
		pause(12);
		then(() -> log("SHOW Send a replay"));
		pause(4);
		then(() -> {
			mc.displayGuiScreen(new net.aeroclient.replay.AeroReplaysScreen(null));
		});
		pause(12);
		then(() -> log("SHOW Replays with Send"));
		pause(4);
		then(() -> {
			Replays.delete(received);
			Replays.delete(replayName);
			MusicPlayerModule m = MusicPlayerModule.get();
			while (!m.songs().isEmpty()) {
				m.remove(0);
			}
			AeroExtras.testMusic = false;
			mc.displayGuiScreen(null);
		});
		pause(10);
		then(() -> log("DONE: " + SelfTest.problems + " problems"));
		pause(20);
		then(() -> mc.shutdown());
	}
}
