package net.aeroclient.gui;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.toast.Toasts;
import net.aeroclient.util.BugReports;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.Mouse;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;

/**
 * Report a bug: pick what went wrong, say what happened in a few words, then copy the report (or save it as a file)
 * and send it to the Aero Client team. The report has no private info (see net.aeroclient.util.Privacy), and the
 * screen shows exactly what will be copied.
 */
public class AeroBugReportScreen extends GuiScreen {

	private static final int ID_KIND = 100, ID_COPY = 1, ID_SAVE = 2, ID_DONE = 3, LINE_H = 9;

	private final GuiScreen parent;
	private final Animation.Fader appear = new Animation.Fader(250.0F);
	private GuiTextField note;
	private int kind = -1;
	private String report = "";
	private final List<String> wrapped = new ArrayList<>();
	private int scroll;
	private float panelX, panelY, panelW, panelH, previewY, previewH;

	public AeroBugReportScreen(GuiScreen parent) {
		this.parent = parent;
	}

	/** Opens the screen already set to one kind of problem (for example "Crashed" after a world crashed). */
	public AeroBugReportScreen(GuiScreen parent, String kindName) {
		this(parent);
		for (int i = 0; i < BugReports.KINDS.length; i++) {
			if (BugReports.KINDS[i].equals(kindName)) {
				this.kind = i;
			}
		}
	}

	@Override
	public boolean doesGuiPauseGame() {
		return true;
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		this.panelW = Math.min(360, this.width - 12);
		this.panelH = Math.min(this.height - 8, 260);
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH) / 2.0F);
		int x0 = (int) this.panelX + 10, inner = (int) this.panelW - 20;
		int y = (int) this.panelY + 30;
		int bw = (inner - 8) / 3;
		for (int i = 0; i < BugReports.KINDS.length; i++) {
			GuiButton b = new GuiButton(ID_KIND + i, x0 + (i % 3) * (bw + 4), y + (i / 3) * 22, bw, 20,
					TextUtil.trim(this.fontRendererObj, BugReports.SHORT[i], bw - 6));
			this.buttonList.add(b);
		}
		y += 46;
		String keep = this.note == null ? "" : this.note.getText();
		this.note = new GuiTextField(0, this.fontRendererObj, x0 + 4, y + 4, inner - 8, 12);
		this.note.setEnableBackgroundDrawing(false);
		this.note.setMaxStringLength(200);
		this.note.setText(keep);
		this.note.setFocused(true);
		y += 22;
		this.previewY = y;
		int bottom = (int) (this.panelY + this.panelH) - 26;
		this.previewH = Math.max(LINE_H * 2 + 6, bottom - 6 - y);
		int cw = (inner - 8) / 3;
		this.buttonList.add(new GuiButton(ID_COPY, x0, bottom, cw, 20, "Copy Report"));
		this.buttonList.add(new GuiButton(ID_SAVE, x0 + cw + 4, bottom, cw, 20, "Save as File"));
		this.buttonList.add(new GuiButton(ID_DONE, x0 + (cw + 4) * 2, bottom, cw, 20, "Done"));
		rebuild();
	}

	private void rebuild() {
		this.report = BugReports.build(this.kind < 0 ? null : BugReports.KINDS[this.kind], this.note.getText());
		this.wrapped.clear();
		int w = (int) this.panelW - 34;
		for (String line : this.report.split("\n", -1)) {
			if (line.isEmpty()) {
				this.wrapped.add("");
			} else {
				this.wrapped.addAll(this.fontRendererObj.listFormattedStringToWidth(line, w * 4 / 3));
			}
		}
		this.scroll = Math.max(0, Math.min(this.scroll, maxScroll()));
	}

	private int visibleLines() {
		return Math.max(1, (int) ((this.previewH - 6) / LINE_H));
	}

	private int maxScroll() {
		return Math.max(0, this.wrapped.size() - visibleLines());
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		if (button.id >= ID_KIND && button.id < ID_KIND + BugReports.KINDS.length) {
			this.kind = button.id - ID_KIND;
			rebuild();
		} else if (button.id == ID_COPY) {
			rebuild();
			GuiScreen.setClipboardString(this.report);
			Toasts.success("Report copied", "Paste it in a message to the Aero Client team. It has no private info.");
		} else if (button.id == ID_SAVE) {
			rebuild();
			String name = "aero-bug-report-" + new SimpleDateFormat("yyyy-MM-dd-HHmm").format(new Date()) + ".txt";
			EagRuntime.downloadFileWithName(name, this.report.getBytes(StandardCharsets.UTF_8));
			Toasts.success("Report saved", name + " is in your downloads.");
		} else if (button.id == ID_DONE) {
			this.mc.displayGuiScreen(this.parent);
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 1) {
			this.mc.displayGuiScreen(this.parent);
			return;
		}
		String before = this.note.getText();
		this.note.textboxKeyTyped(typedChar, keyCode);
		if (!before.equals(this.note.getText())) {
			rebuild();
		}
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		super.mouseClicked(mouseX, mouseY, mouseButton);
		this.note.mouseClicked(mouseX, mouseY, mouseButton);
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		if (wheel != 0) {
			this.scroll = Math.max(0, Math.min(maxScroll(), this.scroll + (wheel > 0 ? -3 : 3)));
		}
	}

	@Override
	public void updateScreen() {
		this.note.updateCursorCounter();
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		float x = this.panelX, y = this.panelY, w = this.panelW;
		AeroPanel.draw(x, y, w, this.panelH, a);
		TextUtil.drawCentered(this.fontRendererObj, "Report a Bug", this.width / 2.0F, y + 7, Theme.accentLight);
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, "What went wrong? Private info is left out.", this.width / 2.0F,
				y + 18, (int) w - 20, Theme.textFaded);
		for (GuiButton b : this.buttonList) {
			if (b.id == ID_KIND + this.kind) {
				RenderUtil.roundedRect(b.xPosition - 1.5F, b.yPosition - 1.5F, b.width + 3, 23, 5.0F,
						Theme.withAlpha(Theme.accent, 0.9F * a));
			}
		}
		float ny = this.note.yPosition - 4;
		AeroPanel.inset(x + 10, ny, w - 20, 18, 5.0F, a);
		if (this.note.getText().isEmpty()) {
			this.fontRendererObj.drawString("What happened? (you can leave this empty)", this.note.xPosition + 6,
					this.note.yPosition, Theme.withAlpha(Theme.textFaded, 0.8F));
		}
		this.note.drawTextBox();
		AeroPanel.inset(x + 10, this.previewY, w - 20, this.previewH, 6.0F, a);
		int first = this.scroll, count = visibleLines();
		net.lax1dude.eaglercraft.opengl.GlStateManager.pushMatrix();
		net.lax1dude.eaglercraft.opengl.GlStateManager.translate(x + 15, this.previewY + 4, 0);
		net.lax1dude.eaglercraft.opengl.GlStateManager.scale(0.75F, 0.75F, 1.0F);
		for (int i = 0; i < count && first + i < this.wrapped.size(); i++) {
			String line = this.wrapped.get(first + i);
			this.fontRendererObj.drawString(line, 0, (int) (i * LINE_H / 0.75F), i + first < 2 ? Theme.accentLight : 0xFFC9D1DC);
		}
		net.lax1dude.eaglercraft.opengl.GlStateManager.popMatrix();
		if (maxScroll() > 0) {
			float trackH = this.previewH - 8;
			float barH = Math.max(10, trackH * count / this.wrapped.size());
			float barY = this.previewY + 4 + (trackH - barH) * this.scroll / maxScroll();
			RenderUtil.roundedRect(x + w - 15, barY, 3, barH, 1.5F, Theme.withAlpha(Theme.accent, 0.7F * a));
		}
		super.drawScreen(mouseX, mouseY, partialTicks);
	}
}
