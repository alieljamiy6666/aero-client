package net.aeroclient.gui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.Mouse;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.peyton.eagler.gui.GuiCredits;

/**
 * Everyone who made Aero Client possible. The full list of open-source code
 * and licenses that Eaglercraft uses is one click away ("Eaglercraft
 * Credits"), exactly as Eaglercraft ships it, and so is "What's New".
 * Opens from the Credits button and from the version text on the title
 * screen (Eaglercraft's first-start notice points players there).
 */
public class AeroCreditsScreen extends GuiScreen {

	private static final int ID_BACK = 0, ID_FULL = 1, ID_NEWS = 2;

	/** {section title, name, what they did} */
	private static final String[][] CREDITS = {
			{ "Aero Client", "AliEljamiy6666", "Made Aero Client: the idea, the design and every step of building it." },
			{ "Eaglercraft 1.12", "PeytonPlayz595", "Ported Minecraft 1.12 to the browser. Aero Client is built on this port." },
			{ "", "CatFoolYou and Leah Anderson", "Fixes and improvements to Eaglercraft 1.12." },
			{ "EaglercraftX", "lax1dude and ayunami2000", "Made the Eaglercraft engine that runs Minecraft in a browser." },
			{ "TeaVM", "Alexey Andreev", "Made TeaVM, which turns the Java code into the web version." },
			{ "Open source", "LWJGL, ANGLE, Guava, JSON-java, Netty and more",
					"Libraries Eaglercraft uses. The full list and licenses are under Eaglercraft Credits." },
			{ "Youth Center SMP", "The players and staff", "Aero Client's featured server." },
			{ "Minecraft", "Mojang Studios",
					"Made Minecraft. Aero Client is a fan-made project, not made by or connected to Mojang or Microsoft." },
			{ "", "And you", "Thanks for playing!" } };

	private final GuiScreen parent;
	private final Animation.Fader appear = new Animation.Fader(260.0F);
	private final ScrollArea scroll = new ScrollArea();
	private float panelX, panelY, panelW, panelH;
	private final List<List<String>> wrapped = new ArrayList<>();

	public AeroCreditsScreen(GuiScreen parent) {
		this.parent = parent;
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		this.panelW = Math.min(360, this.width - 16);
		this.panelH = Math.min(232, this.height - 40);
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH - 28) / 2.0F);
		this.scroll.setBounds(this.panelX + 10, this.panelY + 46, this.panelW - 20, this.panelH - 52);
		this.wrapped.clear();
		float h = 4;
		for (String[] c : CREDITS) {
			List<String> lines = this.fontRendererObj.listFormattedStringToWidth(c[2], (int) this.panelW - 60);
			this.wrapped.add(lines);
			h += (c[0].isEmpty() ? 0 : 14) + 11 + lines.size() * 10 + 8;
		}
		this.scroll.setContentHeight(h);
		int by = (int) (this.panelY + this.panelH) + 6;
		this.buttonList.add(new GuiButton(ID_NEWS, this.width / 2 - 154, by, 100, 20, "What's New"));
		this.buttonList.add(new GuiButton(ID_FULL, this.width / 2 - 50, by, 100, 20, "Eaglercraft Credits"));
		this.buttonList.add(new GuiButton(ID_BACK, this.width / 2 + 54, by, 100, 20, "Back"));
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		if (button.id == ID_FULL) {
			this.mc.displayGuiScreen(new GuiCredits(this, "/assets/eagler/credits.txt"));
		} else if (button.id == ID_NEWS) {
			this.mc.displayGuiScreen(new AeroChangelogScreen(this, false));
		} else {
			this.mc.displayGuiScreen(this.parent);
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 1) {
			this.mc.displayGuiScreen(this.parent);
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
		AeroBranding.drawLogo(this.mc, (int) (this.width / 2.0F - AeroBranding.LOGO_W / 2.0F), (int) this.panelY + 8, 1,
				false);
		RenderUtil.rect(this.panelX + 14, this.panelY + 42, this.panelX + this.panelW - 14, this.panelY + 43,
				Theme.withAlpha(0xFFFFFFFF, 0.08F * a));

		this.scroll.begin();
		float cx = this.width / 2.0F;
		float y = this.panelY + 46 + 4 - this.scroll.offset();
		for (int i = 0; i < CREDITS.length; i++) {
			String[] c = CREDITS[i];
			if (!c[0].isEmpty()) {
				String section = c[0].toUpperCase();
				int w = this.fontRendererObj.getStringWidth(section);
				RenderUtil.rect(cx - w / 2.0F - 24, y + 4, cx - w / 2.0F - 6, y + 5, Theme.withAlpha(Theme.accent, 0.6F * a));
				RenderUtil.rect(cx + w / 2.0F + 6, y + 4, cx + w / 2.0F + 24, y + 5, Theme.withAlpha(Theme.accent, 0.6F * a));
				TextUtil.drawCentered(this.fontRendererObj, section, cx, y, Theme.withAlpha(Theme.accentLight, a));
				y += 14;
			}
			TextUtil.drawCenteredTrimmed(this.fontRendererObj, c[1], cx, y, (int) this.panelW - 40,
					Theme.withAlpha(0xFFFFFFFF, a));
			y += 11;
			for (String line : this.wrapped.get(i)) {
				TextUtil.drawCentered(this.fontRendererObj, line, cx, y, Theme.withAlpha(Theme.textFaded, a));
				y += 10;
			}
			y += 8;
		}
		this.scroll.end(a, mouseX, mouseY);
		super.drawScreen(mouseX, mouseY, partialTicks);
	}
}
