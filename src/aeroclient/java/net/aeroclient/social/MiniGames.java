package net.aeroclient.social;

import net.aeroclient.account.AeroAccount;
import net.aeroclient.toast.Toasts;
import net.minecraft.client.Minecraft;

/**
 * Party mini-games while you wait: Tic-Tac-Toe and Connect Four against someone in your party. Moves go through the
 * party chat as short lines that Aero Client keeps out of the chat ("[Game] ttt move 4f2a 5"), so nothing new is
 * needed on the network. One game at a time.
 * <p>
 * invite &lt;to&gt; &lt;id&gt; / accept &lt;id&gt; / decline &lt;id&gt; / move &lt;id&gt; &lt;spot&gt; / quit &lt;id&gt;. Whoever asked plays first
 * (X, or red in Connect Four).
 */
public final class MiniGames {

	public static final String TTT = "ttt", C4 = "c4";
	private static final String TAG = "[Game] ";

	/** The game being played (or offered). */
	public static final class Game {
		public final String kind, id, opponent;
		public final boolean iStart;
		public boolean started, over;
		/** Tic-Tac-Toe: 9 spots; Connect Four: 7 columns x 6 rows (row 0 at the bottom). 0 empty, 1 first player, 2 second. */
		public final int[] board;
		public int turn = 1, winner = 0, moves;
		public long changedAt = System.currentTimeMillis();

		Game(String kind, String id, String opponent, boolean iStart) {
			this.kind = kind;
			this.id = id;
			this.opponent = opponent;
			this.iStart = iStart;
			this.board = new int[TTT.equals(kind) ? 9 : 42];
		}

		public int me() {
			return this.iStart ? 1 : 2;
		}

		public boolean myTurn() {
			return this.started && !this.over && this.turn == me();
		}

		public String title() {
			return TTT.equals(this.kind) ? "Tic-Tac-Toe" : "Connect Four";
		}
	}

	private static Game game;
	/** An invite to you: kind, id, from. */
	private static String inviteKind = "", inviteId = "", inviteFrom = "";

	private MiniGames() {
	}

	public static Game current() {
		return game;
	}

	public static String inviteFrom() {
		return inviteFrom;
	}

	public static String inviteKind() {
		return TTT.equals(inviteKind) ? "Tic-Tac-Toe" : "Connect Four";
	}

	private static void say(String line) {
		Party.say(TAG + line, null);
	}

	// ---------------- what you do ----------------

	/** Asks someone in your party to play. */
	public static void challenge(String who, String kind) {
		if (!Party.inParty()) {
			return;
		}
		if (game != null && !game.over) {
			say(game.kind + " quit " + game.id);
		}
		String id = Long.toString(System.currentTimeMillis() % 1679616L, 36) + Integer.toString((int) (Math.random() * 36), 36);
		game = new Game(kind, id, who, true);
		say(kind + " invite " + who + " " + id);
		Toasts.info(game.title(), "Asked " + who + " to play. You go first.");
		open();
	}

	public static void acceptInvite() {
		if (inviteId.isEmpty()) {
			return;
		}
		game = new Game(inviteKind, inviteId, inviteFrom, false);
		game.started = true;
		say(inviteKind + " accept " + inviteId);
		inviteKind = inviteId = inviteFrom = "";
		open();
	}

	public static void declineInvite() {
		if (!inviteId.isEmpty()) {
			say(inviteKind + " decline " + inviteId);
		}
		inviteKind = inviteId = inviteFrom = "";
	}

	public static void quit() {
		if (game != null && !game.over) {
			say(game.kind + " quit " + game.id);
		}
		game = null;
	}

	/** Plays a spot (Tic-Tac-Toe 0-8) or a column (Connect Four 0-6). False if it can't go there. */
	public static boolean play(int spot) {
		if (game == null || !game.myTurn() || !place(game, spot, game.me())) {
			return false;
		}
		say(game.kind + " move " + game.id + " " + spot);
		return true;
	}

	private static void open() {
		Minecraft mc = Minecraft.getMinecraft();
		if (!(mc.currentScreen instanceof AeroMiniGameScreen) && mc.world == null) {
			mc.displayGuiScreen(new AeroMiniGameScreen(mc.currentScreen));
		}
	}

	// ---------------- the rules ----------------

	private static boolean place(Game g, int spot, int who) {
		if (g.over) {
			return false;
		}
		if (TTT.equals(g.kind)) {
			if (spot < 0 || spot > 8 || g.board[spot] != 0) {
				return false;
			}
			g.board[spot] = who;
		} else {
			if (spot < 0 || spot > 6) {
				return false;
			}
			int row = -1;
			for (int r = 0; r < 6; r++) {
				if (g.board[r * 7 + spot] == 0) {
					row = r;
					break;
				}
			}
			if (row < 0) {
				return false; // that column is full
			}
			g.board[row * 7 + spot] = who;
		}
		g.moves++;
		g.turn = who == 1 ? 2 : 1;
		g.changedAt = System.currentTimeMillis();
		g.winner = winner(g);
		if (g.winner != 0 || g.moves >= g.board.length) {
			g.over = true;
		}
		return true;
	}

	/** 1 or 2 for a winner, 0 for none yet. */
	public static int winner(Game g) {
		if (TTT.equals(g.kind)) {
			int[][] lines = { { 0, 1, 2 }, { 3, 4, 5 }, { 6, 7, 8 }, { 0, 3, 6 }, { 1, 4, 7 }, { 2, 5, 8 }, { 0, 4, 8 }, { 2, 4, 6 } };
			for (int[] l : lines) {
				if (g.board[l[0]] != 0 && g.board[l[0]] == g.board[l[1]] && g.board[l[1]] == g.board[l[2]]) {
					return g.board[l[0]];
				}
			}
			return 0;
		}
		int[][] dirs = { { 1, 0 }, { 0, 1 }, { 1, 1 }, { 1, -1 } };
		for (int r = 0; r < 6; r++) {
			for (int c = 0; c < 7; c++) {
				int who = g.board[r * 7 + c];
				if (who == 0) {
					continue;
				}
				for (int[] d : dirs) {
					int k = 1;
					while (k < 4) {
						int rr = r + d[1] * k, cc = c + d[0] * k;
						if (rr < 0 || rr >= 6 || cc < 0 || cc >= 7 || g.board[rr * 7 + cc] != who) {
							break;
						}
						k++;
					}
					if (k == 4) {
						return who;
					}
				}
			}
		}
		return 0;
	}

	// ---------------- what others send ----------------

	/** A party chat line: true if it was a mini-game line (then it isn't shown in the chat). */
	public static boolean handle(String from, String text) {
		if (text == null || !text.startsWith(TAG)) {
			return false;
		}
		String[] p = text.substring(TAG.length()).trim().split(" ");
		String me = AeroAccount.getUsername();
		if (from == null || from.equalsIgnoreCase(me) || p.length < 3) {
			return true; // our own line coming back, or a broken one
		}
		String kind = p[0], what = p[1];
		if (!TTT.equals(kind) && !C4.equals(kind)) {
			return true;
		}
		switch (what) {
		case "invite":
			if (p.length >= 4 && p[2].equalsIgnoreCase(me)) {
				inviteKind = kind;
				inviteFrom = from;
				inviteId = p[3];
				net.aeroclient.AeroClient.LOGGER.info("Mini-game: " + from + " invited you to " + inviteKind());
				Toasts.show(Toasts.Kind.INFO, "minigame", from + " wants to play " + inviteKind(),
						"Open the party bar's ... menu, Mini-games, to answer.", 7000L);
				open();
			}
			break;
		case "accept":
			if (game != null && game.id.equals(p[2]) && from.equalsIgnoreCase(game.opponent)) {
				game.started = true;
				game.changedAt = System.currentTimeMillis();
				Toasts.info(game.title(), from + " is playing. Your turn!");
			}
			break;
		case "decline":
			if (game != null && game.id.equals(p[2]) && from.equalsIgnoreCase(game.opponent)) {
				Toasts.info(game.title(), from + " doesn't want to play right now.");
				game = null;
			}
			break;
		case "move":
			if (game != null && p.length >= 4 && game.id.equals(p[2]) && from.equalsIgnoreCase(game.opponent)) {
				try {
					int spot = Integer.parseInt(p[3]);
					int them = game.me() == 1 ? 2 : 1;
					if (game.turn == them) {
						place(game, spot, them);
					}
				} catch (NumberFormatException e) {
				}
			}
			break;
		case "quit":
			if (game != null && game.id.equals(p[2]) && from.equalsIgnoreCase(game.opponent) && !game.over) {
				game.over = true;
				game.winner = game.me();
				Toasts.info(game.title(), from + " left the game.");
			}
			if (p[2].equals(inviteId)) {
				inviteKind = inviteId = inviteFrom = "";
			}
			break;
		default:
			break;
		}
		Social.changed();
		return true;
	}
}
