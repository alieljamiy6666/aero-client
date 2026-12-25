package net.aeroclient.social;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import net.aeroclient.account.AeroAccount;
import net.aeroclient.gui.AeroPanel;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/**
 * Party mini-games: pick someone in your party and a game (Tic-Tac-Toe or Connect Four), answer an invite, and play.
 * See MiniGames for how moves get across.
 */
public class AeroMiniGameScreen extends GuiScreen {

	private static final int ID_BACK = 1, ID_ACCEPT = 2, ID_DECLINE = 3, ID_AGAIN = 4, ID_LEAVE = 5, ID_PICK = 100;
	private static final int TTT_CELL = 30, C4_CELL = 20;

	private final GuiScreen parent;
	private final Animation.Fader appear = new Animation.Fader(250.0F);
	private final List<String> others = new ArrayList<>();
	private float panelX, panelY, panelW, panelH, boardX, boardY;
	private String shownState = "";

	public AeroMiniGameScreen(GuiScreen parent) {
		this.parent = parent;
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	private String state() {
		MiniGames.Game g = MiniGames.current();
		if (g != null) {
			return "game:" + g.kind + g.started + g.over;
		}
		return !MiniGames.inviteFrom().isEmpty() ? "invite" : "pick:" + Party.members().size();
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		this.shownState = state();
		this.panelW = Math.min(280, this.width - 16);
		this.panelH = Math.min(this.height - 8, 210);
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH) / 2.0F);
		int cx = this.width / 2, bottom = (int) (this.panelY + this.panelH) - 26;
		MiniGames.Game g = MiniGames.current();
		if (g != null) {
			int bw = TTT_KIND(g) ? 3 * TTT_CELL : 7 * C4_CELL, bh = TTT_KIND(g) ? 3 * TTT_CELL : 6 * C4_CELL;
			this.boardX = cx - bw / 2.0F;
			this.boardY = this.panelY + 36 + Math.max(0, (this.panelH - 36 - 62 - bh) / 2.0F);
			if (g.over) {
				this.buttonList.add(new GuiButton(ID_AGAIN, cx - 100, bottom, 64, 20, "Again"));
			}
			this.buttonList.add(new GuiButton(ID_LEAVE, cx - 32, bottom, 64, 20, g.over ? "Done" : "Leave"));
			this.buttonList.add(new GuiButton(ID_BACK, cx + 36, bottom, 64, 20, "Back"));
			return;
		}
		if (!MiniGames.inviteFrom().isEmpty()) {
			this.buttonList.add(new GuiButton(ID_ACCEPT, cx - 100, (int) this.panelY + 70, 98, 20, "Play"));
			this.buttonList.add(new GuiButton(ID_DECLINE, cx + 2, (int) this.panelY + 70, 98, 20, "No thanks"));
			this.buttonList.add(new GuiButton(ID_BACK, cx - 50, bottom, 100, 20, "Back"));
			return;
		}
		this.others.clear();
		String me = AeroAccount.getUsername();
		for (Party.Member m : Party.members()) {
			if (!m.name.equalsIgnoreCase(me) && this.others.size() < 5) {
				this.others.add(m.name);
			}
		}
		for (int i = 0; i < this.others.size(); i++) {
			int y = (int) this.panelY + 44 + i * 24;
			this.buttonList.add(new GuiButton(ID_PICK + i * 2, cx + 2, y, 66, 20, "Tic-Tac-Toe"));
			this.buttonList.add(new GuiButton(ID_PICK + i * 2 + 1, cx + 72, y, 66, 20, "Connect 4"));
		}
		this.buttonList.add(new GuiButton(ID_BACK, cx - 50, bottom, 100, 20, "Back"));
	}

	private static boolean TTT_KIND(MiniGames.Game g) {
		return MiniGames.TTT.equals(g.kind);
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		MiniGames.Game g = MiniGames.current();
		switch (button.id) {
		case ID_BACK:
			this.mc.displayGuiScreen(this.parent);
			return;
		case ID_ACCEPT:
			MiniGames.acceptInvite();
			break;
		case ID_DECLINE:
			MiniGames.declineInvite();
			break;
		case ID_AGAIN:
			if (g != null) {
				MiniGames.challenge(g.opponent, g.kind);
			}
			break;
		case ID_LEAVE:
			MiniGames.quit();
			break;
		default:
			if (button.id >= ID_PICK) {
				int i = (button.id - ID_PICK) / 2;
				if (i < this.others.size()) {
					MiniGames.challenge(this.others.get(i), (button.id - ID_PICK) % 2 == 0 ? MiniGames.TTT : MiniGames.C4);
				}
			}
			break;
		}
		initGui();
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		super.mouseClicked(mouseX, mouseY, mouseButton);
		MiniGames.Game g = MiniGames.current();
		if (g == null || !g.myTurn() || mouseButton != 0) {
			return;
		}
		if (TTT_KIND(g)) {
			int c = (int) Math.floor((mouseX - this.boardX) / TTT_CELL), r = (int) Math.floor((mouseY - this.boardY) / TTT_CELL);
			if (c >= 0 && c < 3 && r >= 0 && r < 3) {
				MiniGames.play(r * 3 + c);
			}
		} else {
			int c = (int) Math.floor((mouseX - this.boardX) / C4_CELL);
			if (c >= 0 && c < 7 && mouseY >= this.boardY - 10 && mouseY < this.boardY + 6 * C4_CELL) {
				MiniGames.play(c);
			}
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) {
		if (keyCode == 1) {
			this.mc.displayGuiScreen(this.parent);
		}
	}

	@Override
	public void updateScreen() {
		if (!state().equals(this.shownState)) {
			initGui(); // an invite came, they accepted, the game ended...
		}
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		float x = this.panelX, y = this.panelY, w = this.panelW;
		AeroPanel.draw(x, y, w, this.panelH, a);
		float cx = this.width / 2.0F;
		MiniGames.Game g = MiniGames.current();
		if (g != null) {
			TextUtil.drawCentered(this.fontRendererObj, g.title() + " with " + g.opponent, cx, y + 8, Theme.accentLight);
			String status;
			int color = Theme.text;
			if (!g.started) {
				status = "Waiting for " + g.opponent + " to say yes...";
			} else if (g.over) {
				status = g.winner == g.me() ? "You win!" : g.winner != 0 ? g.opponent + " wins" : "It's a draw";
				color = g.winner == g.me() ? Theme.success : Theme.text;
			} else {
				status = g.myTurn() ? "Your turn" : g.opponent + "'s turn";
				color = g.myTurn() ? Theme.accentLight : Theme.textFaded;
			}
			TextUtil.drawCentered(this.fontRendererObj, status, cx, y + 21, color);
			if (TTT_KIND(g)) {
				drawTicTacToe(g, mouseX, mouseY, a);
			} else {
				drawConnectFour(g, mouseX, mouseY, a);
			}
		} else if (!MiniGames.inviteFrom().isEmpty()) {
			TextUtil.drawCentered(this.fontRendererObj, "Mini-games", cx, y + 8, Theme.accentLight);
			TextUtil.drawCenteredTrimmed(this.fontRendererObj, MiniGames.inviteFrom() + " wants to play " + MiniGames.inviteKind() + ".",
					cx, y + 40, (int) w - 20, Theme.text);
		} else {
			TextUtil.drawCentered(this.fontRendererObj, "Mini-games", cx, y + 8, Theme.accentLight);
			TextUtil.drawCenteredTrimmed(this.fontRendererObj, this.others.isEmpty() ? "Invite a friend to your party to play."
					: "Pick someone in your party and a game:", cx, y + 22, (int) w - 20, Theme.textFaded);
			for (int i = 0; i < this.others.size(); i++) {
				float ry = y + 44 + i * 24;
				Social.drawHead(this.others.get(i), cx - 128, ry + 2, 16);
				TextUtil.drawTrimmed(this.fontRendererObj, this.others.get(i), cx - 106, ry + 6, 104, Theme.text);
			}
		}
		super.drawScreen(mouseX, mouseY, partialTicks);
	}

	private void drawTicTacToe(MiniGames.Game g, int mouseX, int mouseY, float a) {
		float bx = this.boardX, by = this.boardY;
		for (int i = 0; i < 9; i++) {
			float cx = bx + (i % 3) * TTT_CELL, cy = by + (i / 3) * TTT_CELL;
			boolean hover = g.myTurn() && g.board[i] == 0 && mouseX >= cx && mouseX < cx + TTT_CELL && mouseY >= cy && mouseY < cy + TTT_CELL;
			RenderUtil.roundedRect(cx + 2, cy + 2, TTT_CELL - 4, TTT_CELL - 4, 5.0F,
					Theme.withAlpha(hover ? 0xFF2B3A50 : 0xFF1B2330, a));
			int v = g.board[i];
			if (v != 0) {
				String s = v == 1 ? "X" : "O";
				int col = v == g.me() ? Theme.accentLight : 0xFFFF8A80;
				net.lax1dude.eaglercraft.opengl.GlStateManager.pushMatrix();
				net.lax1dude.eaglercraft.opengl.GlStateManager.translate(cx + TTT_CELL / 2.0F, cy + TTT_CELL / 2.0F - 6, 0);
				net.lax1dude.eaglercraft.opengl.GlStateManager.scale(2.0F, 2.0F, 1.0F);
				this.fontRendererObj.drawStringWithShadow(s, -this.fontRendererObj.getStringWidth(s) / 2.0F, 0, col);
				net.lax1dude.eaglercraft.opengl.GlStateManager.popMatrix();
			}
		}
		TextUtil.drawCentered(this.fontRendererObj, "You are " + (g.me() == 1 ? "X" : "O"), this.width / 2.0F,
				by + 3 * TTT_CELL + 6, Theme.textFaded);
	}

	private void drawConnectFour(MiniGames.Game g, int mouseX, int mouseY, float a) {
		float bx = this.boardX, by = this.boardY;
		RenderUtil.roundedRect(bx - 3, by - 3, 7 * C4_CELL + 6, 6 * C4_CELL + 6, 6.0F, Theme.withAlpha(0xFF1E3A8A, a));
		int hoverCol = g.myTurn() && mouseX >= bx && mouseX < bx + 7 * C4_CELL && mouseY >= by - 10 && mouseY < by + 6 * C4_CELL
				? (int) ((mouseX - bx) / C4_CELL) : -1;
		for (int r = 0; r < 6; r++) {
			for (int c = 0; c < 7; c++) {
				int v = g.board[r * 7 + c];
				float px = bx + c * C4_CELL + C4_CELL / 2.0F, py = by + (5 - r) * C4_CELL + C4_CELL / 2.0F;
				int col = v == 0 ? (c == hoverCol ? 0xFF33415C : 0xFF0E1218) : v == 1 ? 0xFFEF4444 : 0xFFFACC15;
				RenderUtil.circle(px, py, C4_CELL / 2.0F - 2.0F, Theme.withAlpha(col, a));
			}
		}
		TextUtil.drawCentered(this.fontRendererObj, "You are " + (g.me() == 1 ? "red" : "yellow") + " \u00b7 click a column",
				this.width / 2.0F, by + 6 * C4_CELL + 6, Theme.textFaded);
	}
}
