package net.aeroclient.module.hud;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.HudModule;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.util.RenderUtil;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.text.TextFormatting;

/**
 * The scoreboard on the right side of the screen, which servers use for
 * things like your rank, coins and the server address, as a HUD element you
 * can drag anywhere and resize. You can also hide the red numbers, which are
 * usually meaningless on servers, and turn on text shadows.
 */
public class ScoreboardModule extends HudModule {

	private static final int MAX_LINES = 15;
	private static ScoreboardModule instance;

	private final BooleanSetting numbers = add(new BooleanSetting("Red Numbers",
			"Show the red numbers on the right.", false));
	private final BooleanSetting shadow = add(new BooleanSetting("Text Shadow", "Draw shadows under the text.", false));
	private final BooleanSetting titleBar = add(new BooleanSetting("Title Background",
			"A darker band behind the title, like Minecraft's.", true));

	private final List<String> names = new ArrayList<>();
	private final List<String> values = new ArrayList<>();
	private String title = "";
	private float width;
	private long lastUpdate;

	public ScoreboardModule() {
		super("Scoreboard Editor", "Move, resize and restyle the scoreboard; hide the red numbers.", 0,
				Anchor.MIDDLE_RIGHT, 0.0F, 0.0F, true);
		instance = this;
	}

	/** True when this module draws the scoreboard instead of Minecraft. */
	public static boolean replacesVanilla() {
		return instance != null && instance.isEnabled();
	}

	private static float[] vanillaArea;
	private static long vanillaAreaAt;
	private static float vanillaW, vanillaH;

	/**
	 * Where Minecraft's own scoreboard is on screen ({x, y, width, height}) when
	 * this module is off and a server shows one, so Auto Arrange can keep other
	 * HUD elements off it. Null when there's none. Worked out at most 4 times a second.
	 */
	public static float[] vanillaArea(float screenW, float screenH) {
		if (instance == null || instance.isEnabled() || instance.mc.gameSettings.hideGUI) {
			return null;
		}
		long now = System.currentTimeMillis();
		if (now - vanillaAreaAt < 250L && screenW == vanillaW && screenH == vanillaH) {
			return vanillaArea;
		}
		vanillaAreaAt = now;
		vanillaW = screenW;
		vanillaH = screenH;
		vanillaArea = null;
		ScoreObjective objective = instance.objective();
		if (objective == null) {
			return null;
		}
		FontRenderer font = instance.mc.fontRendererObj;
		Scoreboard scoreboard = objective.getScoreboard();
		int width = font.getStringWidth(objective.getDisplayName());
		int lines = 0;
		List<Score> list = new ArrayList<>();
		for (Score s : scoreboard.getSortedScores(objective)) {
			if (s.getPlayerName() != null && !s.getPlayerName().startsWith("#")) {
				list.add(s);
			}
		}
		for (int i = Math.max(0, list.size() - MAX_LINES); i < list.size(); i++) {
			Score s = list.get(i);
			String line = ScorePlayerTeam.formatPlayerName(scoreboard.getPlayersTeam(s.getPlayerName()),
					s.getPlayerName()) + ": " + TextFormatting.RED + s.getScorePoints();
			width = Math.max(width, font.getStringWidth(line));
			lines++;
		}
		// the same sums Minecraft uses to place it (GuiIngame.renderScoreboard)
		float bottom = (int) screenH / 2 + lines * 9 / 3;
		float top = bottom - lines * 9 - 10;
		float left = (int) screenW - width - 5;
		vanillaArea = new float[] { left, top, width + 5, bottom - top };
		return vanillaArea;
	}

	/** The objective shown on the side, the same way Minecraft picks it (your team's color first). */
	private ScoreObjective objective() {
		if (this.mc.world == null || this.mc.player == null) {
			return null;
		}
		Scoreboard scoreboard = this.mc.world.getScoreboard();
		ScorePlayerTeam team = scoreboard.getPlayersTeam(this.mc.player.getName());
		if (team != null) {
			int color = team.getChatFormat().getColorIndex();
			if (color >= 0) {
				ScoreObjective o = scoreboard.getObjectiveInDisplaySlot(3 + color);
				if (o != null) {
					return o;
				}
			}
		}
		return scoreboard.getObjectiveInDisplaySlot(1);
	}

	/** Reads the lines again, at most 10 times a second. */
	private void update() {
		long now = System.currentTimeMillis();
		if (now - this.lastUpdate < 100L && this.lastUpdate != 0L) {
			return;
		}
		this.lastUpdate = now;
		this.names.clear();
		this.values.clear();
		ScoreObjective objective = isPreview() ? null : objective();
		if (objective == null) {
			if (isEditing() || isPreview()) {
				this.title = TextFormatting.AQUA + "" + TextFormatting.BOLD + "AERO CLIENT";
				String[] example = { "", "Rank: " + TextFormatting.GREEN + "Member", "Coins: " + TextFormatting.GOLD + "250",
						"Kills: 7", "", TextFormatting.YELLOW + "your.server.here" };
				for (int i = 0; i < example.length; i++) {
					this.names.add(example[i]);
					this.values.add(String.valueOf(example.length - i));
				}
			} else {
				this.title = "";
			}
		} else {
			Scoreboard scoreboard = objective.getScoreboard();
			Collection<Score> sorted = scoreboard.getSortedScores(objective);
			List<Score> list = new ArrayList<>();
			for (Score s : sorted) {
				if (s.getPlayerName() != null && !s.getPlayerName().startsWith("#")) {
					list.add(s);
				}
			}
			// the 15 highest, highest at the top
			int from = Math.max(0, list.size() - MAX_LINES);
			for (int i = list.size() - 1; i >= from; i--) {
				Score s = list.get(i);
				ScorePlayerTeam team = scoreboard.getPlayersTeam(s.getPlayerName());
				this.names.add(ScorePlayerTeam.formatPlayerName(team, s.getPlayerName()));
				this.values.add(String.valueOf(s.getScorePoints()));
			}
			this.title = objective.getDisplayName();
		}
		FontRenderer font = this.mc.fontRendererObj;
		float w = font.getStringWidth(this.title);
		for (int i = 0; i < this.names.size(); i++) {
			float line = font.getStringWidth(this.names.get(i));
			if (this.numbers.isOn()) {
				line += font.getStringWidth(": " + this.values.get(i));
			}
			w = Math.max(w, line);
		}
		this.width = w;
	}

	@Override
	protected boolean hasContent() {
		update();
		return !this.title.isEmpty() || !this.names.isEmpty();
	}

	@Override
	protected float getContentWidth() {
		update();
		return this.width;
	}

	@Override
	protected float getContentHeight() {
		update();
		return (this.names.size() + 1) * 9.0F + 1.0F;
	}

	@Override
	protected void renderContent(boolean editing) {
		update();
		FontRenderer font = this.mc.fontRendererObj;
		boolean shade = this.shadow.isOn();
		if (this.titleBar.isOn()) {
			float pad = getPadding();
			RenderUtil.rect(-pad, -pad, this.width + pad, 9.0F, 0x30000000);
		}
		draw(font, this.title, this.width / 2.0F - font.getStringWidth(this.title) / 2.0F, 0.0F, shade);
		float y = 10.0F;
		for (int i = 0; i < this.names.size(); i++) {
			draw(font, this.names.get(i), 0.0F, y, shade);
			if (this.numbers.isOn()) {
				String v = TextFormatting.RED + this.values.get(i);
				draw(font, v, this.width - font.getStringWidth(v), y, shade);
			}
			y += 9.0F;
		}
	}

	private static void draw(FontRenderer font, String text, float x, float y, boolean shadow) {
		if (shadow) {
			font.drawStringWithShadow(text, x, y, 0xFFFFFFFF);
		} else {
			font.drawString(text, (int) x, (int) y, 0xFFFFFFFF);
		}
	}

	@Override
	public boolean onVrWatch() {
		return false; // (VR: it stays in front of you, with the chat)
	}
}
