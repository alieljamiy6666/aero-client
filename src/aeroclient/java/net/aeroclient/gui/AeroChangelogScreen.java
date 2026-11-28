package net.aeroclient.gui;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import net.aeroclient.AeroClient;
import net.aeroclient.gui.clickgui.PixelIcons;
import net.aeroclient.onboarding.Onboarding;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.Mouse;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ResourceLocation;

/**
 * "What's new": the changes in each version of Aero Client. It opens by
 * itself once after an update, and any time from the version text on the
 * title screen or from Aero Settings.
 *
 * The list comes from assets/minecraft/aeroclient/changelog.txt.
 */
public class AeroChangelogScreen extends GuiScreen {

	private static final ResourceLocation CHANGELOG = new ResourceLocation("aeroclient/changelog.txt");
	private static final int YELLOW = 0xFFFACC15;

	/** One version: its number, a short title and its changes. */
	private static final class Version {
		String number, title;
		final List<String[]> items = new ArrayList<>(); // {kind, text}; kind is "+", "*", "x" or ""
	}

	private final GuiScreen parent;
	private final boolean afterUpdate;
	private final Animation.Fader appear = new Animation.Fader(260.0F);
	private final ScrollArea scroll = new ScrollArea();
	private final List<Version> versions = load();
	private float panelX, panelY, panelW, panelH;

	/**
	 * @param afterUpdate true when it opened by itself after an update (the
	 *                    button says "Got it!" instead of "Back")
	 */
	public AeroChangelogScreen(GuiScreen parent, boolean afterUpdate) {
		this.parent = parent;
		this.afterUpdate = afterUpdate;
	}

	private static List<Version> load() {
		List<Version> list = new ArrayList<>();
		try (InputStream in = Minecraft.getMinecraft().getResourceManager().getResource(CHANGELOG).getInputStream()) {
			BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
			Version current = null;
			String line;
			while ((line = reader.readLine()) != null) {
				line = line.trim();
				if (line.isEmpty() || line.startsWith("//")) {
					continue;
				}
				if (line.startsWith("#")) {
					current = new Version();
					String head = line.substring(1).trim();
					int bar = head.indexOf('|');
					current.number = (bar < 0 ? head : head.substring(0, bar)).trim();
					current.title = bar < 0 ? "" : head.substring(bar + 1).trim();
					list.add(current);
				} else if (current != null) {
					String kind = "";
					if (line.length() > 2 && line.charAt(1) == ' ' && "+*x".indexOf(line.charAt(0)) >= 0) {
						kind = line.substring(0, 1);
						line = line.substring(2).trim();
					}
					current.items.add(new String[] { kind, line });
				}
			}
		} catch (Throwable t) {
			AeroClient.LOGGER.warn("Couldn't read the changelog: " + t);
		}
		return list;
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		this.panelW = Math.min(380, this.width - 16);
		this.panelH = Math.min(232, this.height - 40);
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH - 28) / 2.0F);
		this.scroll.setBounds(this.panelX + 10, this.panelY + 34, this.panelW - 20, this.panelH - 42);
		this.scroll.setContentHeight(contentHeight());
		this.buttonList.add(new GuiButton(0, this.width / 2 - 60, (int) (this.panelY + this.panelH) + 6, 120, 20,
				this.afterUpdate ? "Got it!" : "Back"));
	}

	private int textWidth() {
		return (int) this.panelW - 20 - 30;
	}

	private float contentHeight() {
		float h = 4;
		for (Version v : this.versions) {
			h += 20;
			for (String[] item : v.items) {
				h += this.fontRendererObj.listFormattedStringToWidth(item[1], textWidth()).size() * 10 + 3;
			}
			h += 8;
		}
		return h;
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		close();
	}

	private void close() {
		Onboarding.changelogSeen();
		this.mc.displayGuiScreen(this.parent);
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 1) {
			close();
		}
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		this.scroll.scroll(Mouse.getEventDWheel());
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		if (mouseButton == 0 && this.scroll.mouseClicked(mouseX, mouseY)) {
			return;
		}
		super.mouseClicked(mouseX, mouseY, mouseButton);
	}

	@Override
	protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
		this.scroll.mouseDragged(mouseY);
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int state) {
		this.scroll.mouseReleased();
		super.mouseReleased(mouseX, mouseY, state);
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		AeroPanel.draw(this.panelX, this.panelY, this.panelW, this.panelH, a);
		String title = this.afterUpdate ? "What's new in Aero Client " + AeroClient.VERSION : "What's new";
		TextUtil.drawCentered(this.fontRendererObj, title, this.width / 2.0F, this.panelY + 12,
				Theme.withAlpha(0xFFFFFFFF, a));
		RenderUtil.rect(this.panelX + 14, this.panelY + 28, this.panelX + this.panelW - 14, this.panelY + 29,
				Theme.withAlpha(0xFFFFFFFF, 0.08F * a));

		this.scroll.begin();
		float x = this.panelX + 12;
		float y = this.panelY + 34 + 4 - this.scroll.offset();
		if (this.versions.isEmpty()) {
			TextUtil.drawCentered(this.fontRendererObj, "No changelog found.", this.width / 2.0F, y + 20, Theme.textFaded);
		}
		for (Version v : this.versions) {
			int pillW = this.fontRendererObj.getStringWidth(v.number) + 12;
			boolean current = v.number.equals(AeroClient.VERSION);
			RenderUtil.pill(x, y, pillW, 13, Theme.withAlpha(current ? Theme.accent : 0xFF3B4555, a));
			this.fontRendererObj.drawString(v.number, (int) x + 6, (int) y + 3, current ? 0xFF0E1116 : 0xFFFFFFFF);
			this.fontRendererObj.drawStringWithShadow(v.title, x + pillW + 6, y + 3, Theme.withAlpha(Theme.accentLight, a));
			y += 20;
			for (String[] item : v.items) {
				List<String> lines = this.fontRendererObj.listFormattedStringToWidth(item[1], textWidth());
				drawKind(item[0], x + 8, y + 4, a);
				for (int i = 0; i < lines.size(); i++) {
					this.fontRendererObj.drawStringWithShadow(lines.get(i), x + 20, y + i * 10,
							Theme.withAlpha(Theme.text, a));
				}
				y += lines.size() * 10 + 3;
			}
			y += 8;
		}
		this.scroll.end(a, mouseX, mouseY);
		super.drawScreen(mouseX, mouseY, partialTicks);
	}

	/** A small colored dot: "+" new (green), "*" better (blue), "x" fixed (yellow). */
	private void drawKind(String kind, float cx, float cy, float a) {
		if (kind.isEmpty()) {
			return;
		}
		int color = kind.equals("+") ? Theme.success : kind.equals("x") ? YELLOW : Theme.accent;
		RenderUtil.circle(cx, cy, 4.0F, Theme.withAlpha(color, a));
		int ink = Theme.withAlpha(0xFF0E1116, a);
		if (kind.equals("+")) {
			RenderUtil.rect(cx - 2, cy - 0.5F, cx + 2, cy + 0.5F, ink);
			RenderUtil.rect(cx - 0.5F, cy - 2, cx + 0.5F, cy + 2, ink);
		} else if (kind.equals("x")) {
			PixelIcons.CHECK.drawCentered(cx, cy, 0.75F, ink);
		} else {
			RenderUtil.circle(cx, cy, 1.5F, ink);
		}
	}
}
