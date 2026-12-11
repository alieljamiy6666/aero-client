package net.aeroclient.gui;

import java.io.IOException;

import net.aeroclient.module.utility.NotepadModule;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;

/**
 * The notepad: three pages of lines. Enter and the arrow keys move between
 * lines, Page Up and Page Down change pages, and everything saves by itself.
 */
public class AeroNotepadScreen extends GuiScreen {

	private static final int ID_DONE = 1, ID_PREV = 2, ID_NEXT = 3, ID_CLEAR = 4, LINE_H = 14;

	private static final int KEY_UP = 200, KEY_DOWN = 208, KEY_ENTER = 28, KEY_NUMPAD_ENTER = 156, KEY_PAGE_UP = 201,
			KEY_PAGE_DOWN = 209, KEY_BACK = 14, KEY_ESCAPE = 1;

	private final GuiScreen parent;
	private final Animation.Fader appear = new Animation.Fader(250.0F);
	private final GuiTextField[] lines = new GuiTextField[NotepadModule.LINES];
	private int page;
	private int focused;
	private float panelX, panelY, panelW, panelH;

	public AeroNotepadScreen(GuiScreen parent) {
		this.parent = parent;
		this.page = NotepadModule.get().lastPage();
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		this.panelW = Math.min(320, this.width - 16);
		this.panelH = 36 + NotepadModule.LINES * LINE_H + 36;
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH) / 2.0F);
		int left = (int) this.panelX + 14, w = (int) this.panelW - 28;
		NotepadModule m = NotepadModule.get();
		for (int i = 0; i < this.lines.length; i++) {
			GuiTextField f = new GuiTextField(i, this.fontRendererObj, left, (int) this.panelY + 32 + i * LINE_H, w, LINE_H);
			f.setEnableBackgroundDrawing(false);
			f.setMaxStringLength(NotepadModule.LINE_LENGTH);
			f.setText(m.line(this.page, i));
			f.setCursorPositionEnd();
			f.setFocused(i == this.focused);
			this.lines[i] = f;
		}
		int bottom = (int) (this.panelY + this.panelH) - 26;
		int cx = this.width / 2;
		GuiButton prev = new GuiButton(ID_PREV, cx - 150, bottom, 20, 20, "<");
		prev.enabled = this.page > 0;
		GuiButton next = new GuiButton(ID_NEXT, cx - 126, bottom, 20, 20, ">");
		next.enabled = this.page < NotepadModule.PAGES - 1;
		this.buttonList.add(prev);
		this.buttonList.add(next);
		this.buttonList.add(new GuiButton(ID_CLEAR, cx - 100, bottom, 96, 20, "Clear Page"));
		this.buttonList.add(new GuiButton(ID_DONE, cx + 4, bottom, 96, 20, "Done"));
	}

	private void save() {
		NotepadModule m = NotepadModule.get();
		for (int i = 0; i < this.lines.length; i++) {
			m.setLine(this.page, i, this.lines[i].getText());
		}
		m.setLastPage(this.page);
	}

	private void focus(int i) {
		i = Math.max(0, Math.min(this.lines.length - 1, i));
		this.lines[this.focused].setFocused(false);
		this.focused = i;
		this.lines[i].setFocused(true);
		this.lines[i].setCursorPositionEnd();
	}

	private void turn(int to) {
		if (to < 0 || to >= NotepadModule.PAGES || to == this.page) {
			return;
		}
		save();
		this.page = to;
		this.focused = 0;
		initGui();
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		switch (button.id) {
		case ID_PREV:
			turn(this.page - 1);
			break;
		case ID_NEXT:
			turn(this.page + 1);
			break;
		case ID_CLEAR:
			for (GuiTextField f : this.lines) {
				f.setText("");
			}
			focus(0);
			save();
			break;
		case ID_DONE:
			save();
			this.mc.displayGuiScreen(this.parent);
			break;
		default:
			break;
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		GuiTextField f = this.lines[this.focused];
		if (keyCode == KEY_ESCAPE) {
			save();
			this.mc.displayGuiScreen(this.parent);
		} else if (keyCode == KEY_UP) {
			focus(this.focused - 1);
		} else if (keyCode == KEY_DOWN || keyCode == KEY_ENTER || keyCode == KEY_NUMPAD_ENTER) {
			focus(this.focused + 1);
		} else if (keyCode == KEY_PAGE_UP) {
			turn(this.page - 1);
		} else if (keyCode == KEY_PAGE_DOWN) {
			turn(this.page + 1);
		} else if (keyCode == KEY_BACK && f.getText().isEmpty() && this.focused > 0) {
			focus(this.focused - 1); // backspace on an empty line goes back up
		} else {
			f.textboxKeyTyped(typedChar, keyCode);
		}
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		super.mouseClicked(mouseX, mouseY, mouseButton);
		for (int i = 0; i < this.lines.length; i++) {
			int y = (int) this.panelY + 32 + i * LINE_H;
			if (mouseX >= this.panelX + 8 && mouseX < this.panelX + this.panelW - 8 && mouseY >= y - 2 && mouseY < y + LINE_H - 2) {
				focus(i);
				this.lines[i].mouseClicked(mouseX, mouseY, mouseButton);
			}
		}
	}

	@Override
	public void onGuiClosed() {
		save();
	}

	@Override
	public void updateScreen() {
		this.lines[this.focused].updateCursorCounter();
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		float x = this.panelX, y = this.panelY, w = this.panelW;
		AeroPanel.draw(x, y, w, this.panelH, a);
		TextUtil.drawCentered(this.fontRendererObj, "Notepad", this.width / 2.0F, y + 8, Theme.accentLight);
		TextUtil.drawCentered(this.fontRendererObj, "Page " + (this.page + 1) + " of " + NotepadModule.PAGES
				+ "  ·  saves by itself", this.width / 2.0F, y + 19, Theme.textFaded);
		AeroPanel.inset(x + 8, y + 29, w - 16, NotepadModule.LINES * LINE_H + 4, 6.0F, a);
		for (int i = 0; i < this.lines.length; i++) {
			float ly = y + 32 + i * LINE_H;
			if (i == this.focused) {
				RenderUtil.roundedRect(x + 10, ly - 2, w - 20, LINE_H, 3.0F, Theme.withAlpha(Theme.accent, 0.10F));
			}
			if (i < this.lines.length - 1) {
				RenderUtil.rect(x + 14, ly + LINE_H - 3, x + w - 14, ly + LINE_H - 2, 0x14FFFFFF);
			}
			this.lines[i].drawTextBox();
		}
		super.drawScreen(mouseX, mouseY, partialTicks);
	}
}
