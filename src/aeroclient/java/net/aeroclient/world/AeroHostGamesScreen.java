package net.aeroclient.world;

import java.io.IOException;
import java.util.List;

import net.aeroclient.gui.AeroPanel;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;

/** Host World game modes: pick Hide and Seek, Build Battle or Race, set it up, and start (or stop) it. */
public class AeroHostGamesScreen extends GuiScreen {

	private static final int ID_BACK = 1, ID_START = 2, ID_STOP = 3, ID_MODE = 10, ID_OPT1 = 20, ID_OPT2 = 21, ID_OPT3 = 22;
	private static final int[] HIDE = { 30, 60, 90 }, SEEK = { 3, 5, 10 }, BUILD = { 3, 5, 10 }, RACE = { 5, 10, 15 };

	private static HostGames.Mode picked = HostGames.Mode.HIDE_AND_SEEK;

	private final GuiScreen parent;
	private final Animation.Fader appear = new Animation.Fader(250.0F);
	private GuiTextField themeField;
	private float panelX, panelY, panelW, panelH;

	public AeroHostGamesScreen(GuiScreen parent) {
		this.parent = parent;
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		this.panelW = Math.min(300, this.width - 12);
		this.panelH = Math.min(this.height - 8, 196);
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH) / 2.0F);
		int cx = this.width / 2, bottom = (int) (this.panelY + this.panelH) - 26;
		this.themeField = null;
		if (HostGames.running() != null) {
			this.buttonList.add(new GuiButton(ID_STOP, cx - 100, bottom, 98, 20, "Stop Game"));
			this.buttonList.add(new GuiButton(ID_BACK, cx + 2, bottom, 98, 20, "Back"));
			return;
		}
		int bw = ((int) this.panelW - 28) / 3, y = (int) this.panelY + 34;
		HostGames.Mode[] modes = HostGames.Mode.values();
		for (int i = 0; i < modes.length; i++) {
			GuiButton b = new GuiButton(ID_MODE + i, (int) this.panelX + 10 + i * (bw + 4), y, bw, 20,
					TextUtil.trim(this.fontRendererObj, modes[i].title, bw - 6));
			this.buttonList.add(b);
		}
		y += 56;
		switch (picked) {
		case HIDE_AND_SEEK:
			this.buttonList.add(new GuiButton(ID_OPT1, cx - 100, y, 200, 20, seekerLabel()));
			this.buttonList.add(new GuiButton(ID_OPT2, cx - 100, y + 24, 98, 20, "Hide: " + HostGames.hideSeconds + "s"));
			this.buttonList.add(new GuiButton(ID_OPT3, cx + 2, y + 24, 98, 20, "Seek: " + HostGames.seekMinutes + " min"));
			break;
		case BUILD_BATTLE:
			this.themeField = new GuiTextField(0, this.fontRendererObj, cx - 98, y + 2, 140, 16);
			this.themeField.setMaxStringLength(30);
			this.themeField.setText(HostGames.theme);
			this.buttonList.add(new GuiButton(ID_OPT1, cx + 46, y, 54, 20, "Random"));
			this.buttonList.add(new GuiButton(ID_OPT2, cx - 100, y + 24, 200, 20, "Build time: " + HostGames.buildMinutes + " min"));
			break;
		case RACE:
			this.buttonList.add(new GuiButton(ID_OPT1, cx - 100, y, 200, 20, HostGames.finishSet
					? "Finish: " + HostGames.finishX + ", " + HostGames.finishY + ", " + HostGames.finishZ + " (set again)"
					: "Set the Finish Where I Stand"));
			this.buttonList.add(new GuiButton(ID_OPT2, cx - 100, y + 24, 200, 20, "Time limit: " + HostGames.raceMinutes + " min"));
			break;
		default:
			break;
		}
		GuiButton start = new GuiButton(ID_START, cx - 100, bottom, 98, 20, "Start");
		start.enabled = (HostGames.whyNot() == null || HostGames.allowSolo) && (picked != HostGames.Mode.RACE || HostGames.finishSet);
		this.buttonList.add(start);
		this.buttonList.add(new GuiButton(ID_BACK, cx + 2, bottom, 98, 20, "Back"));
	}

	private static String seekerLabel() {
		return "Seeker: " + (HostGames.seeker.isEmpty() ? "Random" : HostGames.seeker);
	}

	private static int next(int[] options, int now) {
		for (int i = 0; i < options.length; i++) {
			if (options[i] == now) {
				return options[(i + 1) % options.length];
			}
		}
		return options[0];
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		if (this.themeField != null) {
			HostGames.theme = this.themeField.getText();
		}
		switch (button.id) {
		case ID_BACK:
			this.mc.displayGuiScreen(this.parent);
			return;
		case ID_STOP:
			HostGames.stop();
			break;
		case ID_START:
			HostGames.start(picked);
			this.mc.displayGuiScreen(null); // go play
			return;
		case ID_OPT1:
			if (picked == HostGames.Mode.HIDE_AND_SEEK) {
				List<String> ps = HostGames.players();
				int i = ps.indexOf(HostGames.seeker);
				HostGames.seeker = i + 1 < ps.size() ? ps.get(i + 1) : "";
			} else if (picked == HostGames.Mode.BUILD_BATTLE) {
				HostGames.theme = HostGames.THEMES[(int) (Math.random() * HostGames.THEMES.length)];
			} else {
				HostGames.setFinishHere();
			}
			break;
		case ID_OPT2:
			if (picked == HostGames.Mode.HIDE_AND_SEEK) {
				HostGames.hideSeconds = next(HIDE, HostGames.hideSeconds);
			} else if (picked == HostGames.Mode.BUILD_BATTLE) {
				HostGames.buildMinutes = next(BUILD, HostGames.buildMinutes);
			} else {
				HostGames.raceMinutes = next(RACE, HostGames.raceMinutes);
			}
			break;
		case ID_OPT3:
			HostGames.seekMinutes = next(SEEK, HostGames.seekMinutes);
			break;
		default:
			if (button.id >= ID_MODE && button.id < ID_MODE + HostGames.Mode.values().length) {
				picked = HostGames.Mode.values()[button.id - ID_MODE];
			}
			break;
		}
		initGui();
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 1) {
			this.mc.displayGuiScreen(this.parent);
			return;
		}
		if (this.themeField != null) {
			this.themeField.textboxKeyTyped(typedChar, keyCode);
			HostGames.theme = this.themeField.getText();
		}
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		super.mouseClicked(mouseX, mouseY, mouseButton);
		if (this.themeField != null) {
			this.themeField.mouseClicked(mouseX, mouseY, mouseButton);
		}
	}

	@Override
	public void updateScreen() {
		if (this.themeField != null) {
			this.themeField.updateCursorCounter();
		}
		if ((HostGames.running() != null) != (this.buttonList.size() == 2)) {
			initGui(); // the game started or ended
		}
	}

	private static String about(HostGames.Mode m) {
		switch (m) {
		case HIDE_AND_SEEK:
			return "Hiders hide while the seeker can't see. Found hiders join the seekers!";
		case BUILD_BATTLE:
			return "Everyone builds the same theme, then visits each build and votes 1-5 in chat.";
		default:
			return "Set a finish, stand at the start, go! Everyone is teleported to you first.";
		}
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		float x = this.panelX, y = this.panelY, w = this.panelW;
		AeroPanel.draw(x, y, w, this.panelH, a);
		float cx = this.width / 2.0F;
		TextUtil.drawCentered(this.fontRendererObj, "Game Modes", cx, y + 8, Theme.accentLight);
		HostGames.Mode run = HostGames.running();
		if (run != null) {
			TextUtil.drawCentered(this.fontRendererObj, run.title + " is on", cx, y + 40, Theme.text);
			TextUtil.drawCenteredTrimmed(this.fontRendererObj, HostGames.status(), cx, y + 56, (int) w - 20, Theme.textFaded);
			super.drawScreen(mouseX, mouseY, partialTicks);
			return;
		}
		String why = HostGames.whyNot();
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, why != null ? why : "For you and your friends in your world.", cx, y + 20,
				(int) w - 20, why != null ? 0xFFFDE68A : Theme.textFaded);
		for (GuiButton b : this.buttonList) {
			if (b.id == ID_MODE + picked.ordinal()) {
				RenderUtil.roundedRect(b.xPosition - 1.5F, b.yPosition - 1.5F, b.width + 3, 23, 5.0F, Theme.withAlpha(Theme.accent, 0.9F * a));
			}
		}
		List<String> lines = this.fontRendererObj.listFormattedStringToWidth(about(picked), (int) w - 20);
		for (int i = 0; i < Math.min(2, lines.size()); i++) {
			TextUtil.drawCentered(this.fontRendererObj, lines.get(i), cx, y + 59 + i * 10, Theme.textFaded);
		}
		if (this.themeField != null) {
			this.fontRendererObj.drawString("Theme:", (int) cx - 98, this.themeField.yPosition - 10, Theme.textFaded);
			this.themeField.drawTextBox();
			if (this.themeField.getText().isEmpty() && !this.themeField.isFocused()) {
				this.fontRendererObj.drawString("Random", this.themeField.xPosition + 4, this.themeField.yPosition + 4, 0xFF8A93A0);
			}
		}
		super.drawScreen(mouseX, mouseY, partialTicks);
	}
}
