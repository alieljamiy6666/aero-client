package net.aeroclient.world;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.aeroclient.AeroClient;
import net.aeroclient.event.ChatReceiveEvent;
import net.aeroclient.event.TickEvent;
import net.aeroclient.toast.Toasts;
import net.lax1dude.eaglercraft.sp.SingleplayerServerController;
import net.lax1dude.eaglercraft.sp.ipc.IPCPacket1DAeroCommand;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.util.math.MathHelper;

/**
 * Host World game modes, run by the host's game: Hide and Seek, Build Battle and Race. They use normal server
 * commands (titles, timers, teams, teleports, game modes), sent by the host's own game to its own world server, so
 * friends never get cheats. Everything is put back when the game ends or is stopped.
 */
public final class HostGames {

	public enum Mode {
		HIDE_AND_SEEK("Hide and Seek"), BUILD_BATTLE("Build Battle"), RACE("Race");

		public final String title;

		Mode(String title) {
			this.title = title;
		}
	}

	public static final String[] THEMES = { "Castle", "Treehouse", "Rocket", "Dragon", "Pirate ship", "Giant food", "Car",
			"Underwater base", "Robot", "Haunted house", "Volcano", "Train", "Snowman", "Lighthouse", "Spaceship", "Animal" };

	private static Mode mode;
	private static String phase = "";
	private static int ticks, phaseTicks;
	private static String status = "";

	// options (set on the screen)
	public static int hideSeconds = 60, seekMinutes = 5, buildMinutes = 5, raceMinutes = 10;
	public static String seeker = ""; // "" = random
	public static String theme = "";
	public static int finishX, finishY, finishZ;
	public static boolean finishSet;

	// Hide and Seek
	private static final List<String> hiders = new ArrayList<>(), seekers = new ArrayList<>();
	// Build Battle
	private static final List<String> builders = new ArrayList<>();
	private static final Map<String, Map<String, Integer>> votes = new LinkedHashMap<>();
	private static int showing;
	// Race
	private static final List<String> finished = new ArrayList<>();
	private static List<String> racers = new ArrayList<>();

	/** TEST ONLY: lets the desktop self-test start a game alone. */
	public static boolean allowSolo = false;
	/** A game whose world closed before it ended: put back next time your world is open. */
	private static Mode leftover;
	/** Everyone's game mode before the game, to put back after (the host's own too, not the friends' setting). */
	private static final java.util.Map<String, String> modesBefore = new java.util.LinkedHashMap<>();

	private static final Pattern CHAT = Pattern.compile("^<([A-Za-z0-9_]{1,16})> ([1-5])$");
	private static final Pattern RACE_DONE = Pattern.compile("^\\[Race\\] ([A-Za-z0-9_]{1,16}) finished!$");
	private static boolean installed;

	private HostGames() {
	}

	public static void install() {
		if (installed) {
			return;
		}
		installed = true;
		AeroClient.EVENTS.subscribe(TickEvent.class, e -> tick());
		AeroClient.EVENTS.subscribe(ChatReceiveEvent.class, e -> chat(e.getMessage() == null ? "" : e.getMessage().getUnformattedText()));
	}

	public static Mode running() {
		return mode;
	}

	public static String status() {
		return status;
	}

	/** Who is in the world right now (names as the game knows them), you first. */
	public static List<String> players() {
		List<String> out = new ArrayList<>();
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.player == null || mc.getConnection() == null) {
			return out;
		}
		out.add(mc.player.getName());
		for (NetworkPlayerInfo i : mc.getConnection().getPlayerInfoMap()) {
			String n = i.getGameProfile().getName();
			if (!out.contains(n)) {
				out.add(n);
			}
		}
		return out;
	}

	private static void cmd(String c) {
		SingleplayerServerController.sendIPCPacket(new IPCPacket1DAeroCommand(c));
	}

	private static String json(String s) {
		return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
	}

	private static void title(String title, String sub, String color) {
		cmd("title @a times 5 40 10");
		if (sub != null) {
			cmd("title @a subtitle {\"text\":" + json(sub) + ",\"color\":\"white\"}");
		}
		cmd("title @a title {\"text\":" + json(title) + ",\"color\":\"" + color + "\"}");
	}

	private static void bar(String text) {
		cmd("title @a actionbar {\"text\":" + json(text) + ",\"color\":\"aqua\"}");
	}

	private static void say(String text) {
		cmd("tellraw @a {\"text\":" + json("[" + mode.title + "] " + text) + ",\"color\":\"gold\"}");
	}

	private static String clock(int seconds) {
		return (seconds / 60) + ":" + (seconds % 60 < 10 ? "0" : "") + (seconds % 60);
	}

	/** True if a game can start: you host your world and at least one friend is in it. */
	public static String whyNot() {
		if (!HostWorld.inOwnWorld()) {
			return "Open your world first.";
		}
		if (!HostWorld.isHosting()) {
			return "Start hosting first.";
		}
		if (players().size() < 2) {
			return "Wait for a friend to join.";
		}
		return null;
	}

	// ---------------- start and stop ----------------

	public static void start(Mode m) {
		if (mode != null || whyNot() != null && !allowSolo) {
			return;
		}
		mode = m;
		ticks = 0;
		Minecraft mc = Minecraft.getMinecraft();
		cmd("gamerule sendCommandFeedback false"); // no "Your game mode has been updated" in everyone's chat
		cmd("effect @a clear");
		rememberModes();
		List<String> all = players();
		switch (m) {
		case HIDE_AND_SEEK: {
			hiders.clear();
			seekers.clear();
			String s = seeker.isEmpty() || !all.contains(seeker) ? all.get((int) (Math.random() * all.size())) : seeker;
			seekers.add(s);
			for (String p : all) {
				if (!p.equals(s)) {
					hiders.add(p);
				}
			}
			cmd("difficulty peaceful");
			cmd("gamemode adventure @a");
			cmd("scoreboard teams add aero_hide Hiders");
			cmd("scoreboard teams add aero_seek Seekers");
			cmd("scoreboard teams option aero_hide friendlyfire false");
			cmd("scoreboard teams option aero_seek friendlyfire false");
			cmd("scoreboard teams option aero_hide nametagVisibility hideForOtherTeams");
			cmd("scoreboard teams option aero_seek color red");
			cmd("scoreboard teams option aero_hide color green");
			for (String h : hiders) {
				cmd("scoreboard teams join aero_hide " + h);
			}
			cmd("scoreboard teams join aero_seek " + s);
			cmd("effect " + s + " blindness " + (hideSeconds + 2) + " 1 true");
			cmd("effect " + s + " slowness " + hideSeconds + " 6 true"); // Slowness VII: can't walk
			title("Hide!", s + " is the seeker", "green");
			say(s + " is the seeker. Everyone else has " + hideSeconds + " seconds to hide!");
			phase = "hide";
			break;
		}
		case BUILD_BATTLE: {
			builders.clear();
			builders.addAll(all);
			votes.clear();
			String t = theme.trim().isEmpty() ? THEMES[(int) (Math.random() * THEMES.length)] : theme.trim();
			theme = t;
			int x = MathHelper.floor(mc.player.posX), z = MathHelper.floor(mc.player.posZ);
			cmd("gamemode creative @a");
			cmd("spreadplayers " + x + " " + z + " 24 " + (20 + all.size() * 12) + " false @a");
			title("Build: " + t, buildMinutes + " minutes. Then everyone votes!", "yellow");
			say("The theme is \"" + t + "\". Build near where you landed. " + buildMinutes + " minutes!");
			phase = "mark";
			break;
		}
		case RACE: {
			finished.clear();
			racers = all;
			int x = MathHelper.floor(mc.player.posX), y = MathHelper.floor(mc.player.posY), z = MathHelper.floor(mc.player.posZ);
			cmd("gamemode adventure @a");
			cmd("scoreboard players tag @a remove aero_done");
			cmd("tp @a " + x + " " + y + " " + z);
			cmd("effect @a slowness 5 6 true"); // Slowness VII: nobody walks off before GO
			say("Race to " + finishX + ", " + finishY + ", " + finishZ + " (follow the sparkles)!");
			phase = "countdown";
			break;
		}
		default:
			break;
		}
		phaseTicks = 0;
		AeroClient.LOGGER.info("Host World game: " + m.title + " started");
	}

	/** Ends the game now and puts everything back. */
	public static void stop() {
		if (mode == null) {
			return;
		}
		say("The game is over.");
		cleanUp();
	}

	private static void rememberModes() {
		modesBefore.clear();
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.player != null && mc.playerController != null) {
			modesBefore.put(mc.player.getName(), mc.playerController.getCurrentGameType().getName());
		}
		if (mc.getConnection() != null) {
			for (NetworkPlayerInfo i : mc.getConnection().getPlayerInfoMap()) {
				String n = i.getGameProfile().getName();
				if (i.getGameType() != null && i.getGameType() != net.minecraft.world.GameType.NOT_SET && !modesBefore.containsKey(n)) {
					modesBefore.put(n, i.getGameType().getName());
				}
			}
		}
	}

	private static void cleanUp() {
		Mode m = mode;
		mode = null;
		phase = "";
		status = "";
		cmd("effect @a clear");
		// friends who joined during the game get the Host World setting; everyone else gets back what they had
		String gm = HostWorld.gameMode == 1 ? "creative" : HostWorld.gameMode == 2 ? "adventure" : "survival";
		cmd("gamemode " + gm + " @a");
		for (java.util.Map.Entry<String, String> e : modesBefore.entrySet()) {
			if (e.getKey().matches("[A-Za-z0-9_]{1,16}")) {
				cmd("gamemode " + e.getValue() + " " + e.getKey());
			}
		}
		modesBefore.clear();
		if (m == Mode.HIDE_AND_SEEK) {
			cmd("scoreboard objectives remove aero_found");
			cmd("scoreboard teams remove aero_hide");
			cmd("scoreboard teams remove aero_seek");
			cmd("difficulty " + HostWorld.difficulty);
		} else if (m == Mode.BUILD_BATTLE) {
			cmd("kill @e[type=armor_stand,tag=aero_plot]");
		} else if (m == Mode.RACE) {
			cmd("scoreboard players tag @a remove aero_done");
		}
		cmd("gamerule sendCommandFeedback true");
		AeroClient.LOGGER.info("Host World game: " + (m == null ? "?" : m.title) + " ended");
	}

	// ---------------- every tick ----------------

	private static void tick() {
		if (mode == null) {
			if (leftover != null && HostWorld.inOwnWorld() && SingleplayerServerController.isWorldRunning()
					&& Minecraft.getMinecraft().player != null) {
				mode = leftover; // a game that was cut off: put its teams, effects and game modes back
				leftover = null;
				cleanUp();
			}
			return;
		}
		if (!HostWorld.inOwnWorld() || !SingleplayerServerController.isWorldRunning()) {
			leftover = mode; // the world closed mid-game: tidy up next time it's open
			mode = null;
			phase = "";
			status = "";
			return;
		}
		ticks++;
		phaseTicks++;
		boolean second = phaseTicks % 20 == 0;
		switch (mode) {
		case HIDE_AND_SEEK:
			tickHide(second);
			break;
		case BUILD_BATTLE:
			tickBuild(second);
			break;
		case RACE:
			tickRace(second);
			break;
		default:
			break;
		}
	}

	private static void tickHide(boolean second) {
		int sec = phaseTicks / 20;
		if ("hide".equals(phase)) {
			int left = hideSeconds - sec;
			status = "Hiding: " + left + "s";
			if (second) {
				bar("Hiding time: " + left + "s");
			}
			if (left <= 0) {
				cmd("effect " + seekers.get(0) + " clear");
				cmd("scoreboard objectives add aero_found stat.damageTaken Found");
				cmd("scoreboard players reset * aero_found");
				cmd("scoreboard objectives setdisplay sidebar aero_found");
				title("Ready or not!", seekers.get(0) + " is coming", "red");
				say("Seekers: hit hiders to find them. Found hiders join the seekers!");
				phase = "seek";
				phaseTicks = 0;
			}
			return;
		}
		int left = seekMinutes * 60 - sec;
		status = "Seeking: " + clock(Math.max(0, left)) + ", " + hiders.size() + " hiding";
		if (second) {
			bar(hiders.size() + " hiding \u00b7 " + clock(Math.max(0, left)) + " left");
			// a hider who got hurt (in peaceful, adventure mode and no friendly fire: a seeker hit them) is found
			ScoreObjective o = Minecraft.getMinecraft().world.getScoreboard().getObjective("aero_found");
			if (o != null) {
				Collection<Score> scores = Minecraft.getMinecraft().world.getScoreboard().getSortedScores(o);
				for (Score s : scores) {
					String n = s.getPlayerName();
					if (s.getScorePoints() > 0 && hiders.contains(n)) {
						hiders.remove(n);
						seekers.add(n);
						cmd("scoreboard teams join aero_seek " + n);
						cmd("title @a subtitle {\"text\":" + json(n + " was found!") + "}");
						cmd("title @a title {\"text\":\"\"}");
						say(n + " was found! " + hiders.size() + " still hiding.");
					}
				}
			}
			if (hiders.isEmpty()) {
				title("Seekers win!", "Everyone was found", "red");
				say("Everyone was found. Seekers win!");
				cleanUp();
			} else if (left <= 0) {
				title("Hiders win!", String.join(", ", hiders) + " stayed hidden", "green");
				say("Time's up! " + String.join(", ", hiders) + " stayed hidden. Hiders win!");
				cleanUp();
			}
		}
	}

	private static void tickBuild(boolean second) {
		int sec = phaseTicks / 20;
		if ("mark".equals(phase)) {
			if (phaseTicks == 30) { // after the spread: a marker where each builder landed, to visit when voting
				for (String b : builders) {
					cmd("execute " + b + " ~ ~ ~ summon armor_stand ~ ~ ~ {Tags:[\"aero_plot\",\"aero_plot_" + b
							+ "\"],Invisible:1b,Marker:1b,NoGravity:1b,Invulnerable:1b}");
				}
				phase = "build";
				phaseTicks = 0;
			}
			return;
		}
		if ("build".equals(phase)) {
			int left = buildMinutes * 60 - sec;
			status = "Building \"" + theme + "\": " + clock(Math.max(0, left));
			if (second) {
				bar("Build: " + theme + " \u00b7 " + clock(Math.max(0, left)));
				if (left == 60) {
					title("1 minute left!", null, "yellow");
				}
			}
			if (left <= 0) {
				cmd("gamemode adventure @a");
				title("Time's up!", "Now everyone votes", "yellow");
				phase = "vote";
				showing = -1;
				phaseTicks = 19 * 20; // the first build right away
			}
			return;
		}
		// voting: 20 seconds per build, everyone types 1 to 5 in chat
		if (second && sec % 20 == 0) {
			showing++;
			if (showing >= builders.size()) {
				results();
				cleanUp();
				return;
			}
			String b = builders.get(showing);
			cmd("tp @a @e[type=armor_stand,tag=aero_plot_" + b + ",c=1]");
			title(b + "'s build", "Vote in chat: type 1 to 5", "aqua");
		}
		if (showing >= 0 && showing < builders.size()) {
			status = "Voting on " + builders.get(showing) + "'s build: " + (20 - sec % 20) + "s";
			if (second) {
				bar("Type 1 (meh) to 5 (amazing) in chat \u00b7 " + (20 - sec % 20) + "s");
			}
		}
	}

	private static void results() {
		String best = "";
		double bestScore = -1;
		StringBuilder all = new StringBuilder();
		for (String b : builders) {
			Map<String, Integer> v = votes.get(b);
			double avg = 0;
			if (v != null && !v.isEmpty()) {
				for (int x : v.values()) {
					avg += x;
				}
				avg /= v.size();
			}
			if (all.length() > 0) {
				all.append(", ");
			}
			all.append(b).append(" ").append(((int) (avg * 10)) / 10.0);
			if (avg > bestScore) {
				bestScore = avg;
				best = b;
			}
		}
		title(best + " wins!", "Best build: " + theme, "gold");
		say("Scores: " + all + ". " + best + " wins!");
	}

	private static void tickRace(boolean second) {
		int sec = phaseTicks / 20;
		if ("countdown".equals(phase)) {
			if (second && sec <= 3) {
				int n = 3 - sec + 1;
				if (n >= 1) {
					title(String.valueOf(n), null, "yellow");
				}
			}
			if (sec >= 4) {
				cmd("effect @a clear");
				title("GO!", null, "green");
				phase = "race";
				phaseTicks = 0;
			}
			return;
		}
		int left = raceMinutes * 60 - sec;
		status = "Racing: " + finished.size() + " of " + racers.size() + " finished, " + clock(Math.max(0, left));
		if (phaseTicks % 10 == 0) {
			String at = "x=" + finishX + ",y=" + finishY + ",z=" + finishZ + ",r=3";
			cmd("particle endRod " + finishX + " " + (finishY + 1) + " " + finishZ + " 0.3 1.5 0.3 0.01 12 force");
			cmd("execute @a[" + at + ",tag=!aero_done] ~ ~ ~ tellraw @a [{\"text\":\"[Race] \"},{\"selector\":\"@s\"},{\"text\":\" finished!\"}]");
			cmd("scoreboard players tag @a[" + at + "] add aero_done");
		}
		if (second) {
			bar(finished.size() + " of " + racers.size() + " finished \u00b7 " + clock(Math.max(0, left)));
		}
		if (finished.size() >= racers.size() || left <= 0) {
			StringBuilder places = new StringBuilder();
			for (int i = 0; i < finished.size(); i++) {
				places.append(i == 0 ? "" : ", ").append(i + 1).append(". ").append(finished.get(i));
			}
			title(finished.isEmpty() ? "Nobody finished" : finished.get(0) + " wins!", places.length() > 0 ? places.toString() : null, "gold");
			say(finished.isEmpty() ? "Time's up, nobody finished." : "Places: " + places);
			cleanUp();
		}
	}

	/** Chat the host's game gets: Build Battle votes ("<Sam> 4") and Race finishes. */
	private static void chat(String text) {
		if (mode == null || text == null) {
			return;
		}
		if (mode == Mode.RACE && "race".equals(phase)) {
			Matcher m = RACE_DONE.matcher(text.trim());
			if (m.matches() && !finished.contains(m.group(1))) {
				finished.add(m.group(1));
				int place = finished.size();
				cmd("title " + m.group(1) + " title {\"text\":\"#" + place + "\",\"color\":\"gold\"}");
			}
		} else if (mode == Mode.BUILD_BATTLE && "vote".equals(phase) && showing >= 0 && showing < builders.size()) {
			Matcher m = CHAT.matcher(text.trim());
			String voter = m.matches() ? m.group(1) : null;
			String b = builders.get(showing);
			if (voter != null && !voter.equals(b)) {
				votes.computeIfAbsent(b, k -> new LinkedHashMap<>()).put(voter, Integer.parseInt(m.group(2)));
			}
		}
	}

	/** Race: the finish is where you stand now. */
	public static void setFinishHere() {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.player == null) {
			return;
		}
		finishX = MathHelper.floor(mc.player.posX);
		finishY = MathHelper.floor(mc.player.posY);
		finishZ = MathHelper.floor(mc.player.posZ);
		finishSet = true;
		Toasts.success("Finish set", finishX + ", " + finishY + ", " + finishZ + ". Go to the start, then press Start.");
	}
}
