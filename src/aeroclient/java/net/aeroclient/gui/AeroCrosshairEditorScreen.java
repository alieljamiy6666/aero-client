package net.aeroclient.gui;

import java.io.IOException;

import net.aeroclient.gui.clickgui.Widgets;
import net.aeroclient.module.pvp.CrosshairModule;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/**
 * The Crosshair Editor: draw your own crosshair on a 15 by 15 grid. Left
 * click (or drag) draws, right click erases. Mirror copies what you draw to
 * all four sides, so it stays even. "Use It" switches Custom Crosshair to
 * your drawing. It only changes how the crosshair looks.
 */
public class AeroCrosshairEditorScreen extends GuiScreen {

	private static final int ID_USE = 1, ID_CANCEL = 2, ID_CLEAR = 3, ID_MIRROR = 4, ID_PRESET = 10;
	private static final String[] PRESETS = { "Plus", "Dot", "X", "Circle", "Arrow" };
	private static final int N = CrosshairModule.GRID;
	/** Backgrounds for the preview: sky, grass and stone. */
	private static final int[] BACKS = { 0xFF7BA4F7, 0xFF5D8C3A, 0xFF7A7A7A };

	private static boolean mirror = true;

	private final GuiScreen parent;
	private final Animation.Fader appear = new Animation.Fader(250.0F);
	private final boolean[] px;
	private float panelX, panelY, panelW, panelH, gridX, gridY, cell, sideX, sideW;
	private int painting = -1; // -1 = not dragging, 1 = drawing, 0 = erasing
	private GuiButton mirrorButton;

	public AeroCrosshairEditorScreen(GuiScreen parent) {
		this.parent = parent;
		CrosshairModule m = CrosshairModule.get();
		this.px = m != null ? m.getPixels() : new boolean[N * N];
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		this.panelW = Math.min(340, this.width - 16);
		this.panelH = Math.min(206, this.height - 40);
		this.panelX = Math.round(this.width / 2.0F - this.panelW / 2.0F);
		this.panelY = Math.max(4, Math.round((this.height - this.panelH - 26) / 2.0F));
		this.cell = Math.max(6, Math.min(11, (int) ((this.panelH - 40) / N)));
		this.gridX = this.panelX + 12;
		this.gridY = this.panelY + 26;
		this.sideX = this.gridX + this.cell * N + 12;
		this.sideW = this.panelX + this.panelW - 12 - this.sideX;

		int bx = (int) this.sideX, bw = (int) this.sideW, half = (bw - 4) / 2;
		int y = (int) this.panelY + 26;
		this.mirrorButton = new GuiButton(ID_MIRROR, bx, y, half, 20, mirrorLabel());
		this.buttonList.add(this.mirrorButton);
		this.buttonList.add(new GuiButton(ID_CLEAR, bx + half + 4, y, half, 20, "Clear"));
		int third = (bw - 8) / 3;
		for (int i = 0; i < PRESETS.length; i++) {
			int row = i / 3, col = i % 3;
			this.buttonList.add(new GuiButton(ID_PRESET + i, bx + col * (third + 4), y + 34 + row * 22, third, 20, PRESETS[i]));
		}
		int by = (int) (this.panelY + this.panelH) + 6;
		this.buttonList.add(new GuiButton(ID_USE, this.width / 2 - 100, by, 98, 20, "Use It"));
		this.buttonList.add(new GuiButton(ID_CANCEL, this.width / 2 + 2, by, 98, 20, "Cancel"));
	}

	private static String mirrorLabel() {
		return "Mirror: " + (mirror ? "ON" : "OFF");
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws java.io.IOException {
		if (keyCode == 1) { // Escape goes back to where you came from, not out to the game
			this.mc.displayGuiScreen(this.parent);
			return;
		}
		super.keyTyped(typedChar, keyCode);
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		if (button.id == ID_USE) {
			CrosshairModule m = CrosshairModule.get();
			if (m != null) {
				m.setPixels(this.px);
				m.usePixelArt();
			}
			this.mc.displayGuiScreen(this.parent);
		} else if (button.id == ID_CANCEL) {
			this.mc.displayGuiScreen(this.parent);
		} else if (button.id == ID_CLEAR) {
			java.util.Arrays.fill(this.px, false);
		} else if (button.id == ID_MIRROR) {
			mirror = !mirror;
			button.displayString = mirrorLabel();
		} else if (button.id >= ID_PRESET && button.id < ID_PRESET + PRESETS.length) {
			preset(PRESETS[button.id - ID_PRESET]);
		}
	}

	/** Fills the grid with a ready-made crosshair to start from. */
	private void preset(String name) {
		java.util.Arrays.fill(this.px, false);
		int c = N / 2;
		switch (name) {
		case "Dot":
			for (int y = c - 1; y <= c + 1; y++) {
				for (int x = c - 1; x <= c + 1; x++) {
					set(x, y, Math.abs(x - c) + Math.abs(y - c) < 2);
				}
			}
			break;
		case "X":
			for (int i = 2; i <= 5; i++) {
				set(c - i, c - i, true);
				set(c + i, c - i, true);
				set(c - i, c + i, true);
				set(c + i, c + i, true);
			}
			set(c, c, true);
			break;
		case "Circle":
			for (int y = 0; y < N; y++) {
				for (int x = 0; x < N; x++) {
					double d = Math.sqrt((x - c) * (x - c) + (y - c) * (y - c));
					set(x, y, d > 4.5 && d < 5.6);
				}
			}
			set(c, c, true);
			break;
		case "Arrow":
			for (int i = 0; i <= 4; i++) {
				set(c - i, c + i, true);
				set(c + i, c + i, true);
			}
			break;
		default: // Plus
			for (int i = 2; i <= 5; i++) {
				set(c - i, c, true);
				set(c + i, c, true);
				set(c, c - i, true);
				set(c, c + i, true);
			}
			break;
		}
	}

	private void set(int x, int y, boolean on) {
		if (x >= 0 && y >= 0 && x < N && y < N) {
			this.px[y * N + x] = on;
		}
	}

	/** Draws (or erases) one pixel, and its mirror images when Mirror is on. */
	private void paint(int x, int y, boolean on) {
		set(x, y, on);
		if (mirror) {
			int mx = N - 1 - x, my = N - 1 - y;
			set(mx, y, on);
			set(x, my, on);
			set(mx, my, on);
		}
	}

	private int cellAt(float mouseX, float mouseY) {
		int x = (int) Math.floor((mouseX - this.gridX) / this.cell), y = (int) Math.floor((mouseY - this.gridY) / this.cell);
		return x >= 0 && y >= 0 && x < N && y < N ? y * N + x : -1;
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		super.mouseClicked(mouseX, mouseY, mouseButton);
		int c = cellAt(mouseX, mouseY);
		if (c >= 0 && (mouseButton == 0 || mouseButton == 1)) {
			this.painting = mouseButton == 0 ? 1 : 0;
			paint(c % N, c / N, this.painting == 1);
		}
	}

	@Override
	protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
		if (this.painting >= 0) {
			int c = cellAt(mouseX, mouseY);
			if (c >= 0) {
				paint(c % N, c / N, this.painting == 1);
			}
		}
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int state) {
		super.mouseReleased(mouseX, mouseY, state);
		this.painting = -1;
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		float x = this.panelX, y = this.panelY, w = this.panelW, h = this.panelH;
		AeroPanel.draw(x, y, w, h, a);
		this.fontRendererObj.drawStringWithShadow("Crosshair Editor", x + 12, y + 9, Theme.accentLight);
		TextUtil.drawTrimmed(this.fontRendererObj, "Left click draws, right click erases.", x + 106, y + 9, (int) w - 116,
				Theme.textFaded);

		// the grid
		CrosshairModule m = CrosshairModule.get();
		int color = m != null ? m.getColor() | 0xFF000000 : 0xFFFFFFFF;
		float gs = this.cell * N;
		RenderUtil.rect(this.gridX - 1, this.gridY - 1, this.gridX + gs + 1, this.gridY + gs + 1, 0xFF2B3646);
		int hover = cellAt(mouseX, mouseY);
		Theme.pause(); // the drawing keeps its real colors
		RenderUtil.beginBatch(false);
		for (int cy = 0; cy < N; cy++) {
			for (int cx = 0; cx < N; cx++) {
				float x0 = this.gridX + cx * this.cell, y0 = this.gridY + cy * this.cell;
				boolean middle = cx == N / 2 && cy == N / 2;
				int back = ((cx + cy) & 1) == 0 ? 0xFF1A2029 : 0xFF151A22;
				if (middle) {
					back = 0xFF233042;
				}
				int c = this.px[cy * N + cx] ? color : back;
				if (cy * N + cx == hover && !this.px[hover]) {
					c = Theme.mix(back, color, 0.3F);
				}
				RenderUtil.batchRect(x0, y0, x0 + this.cell, y0 + this.cell, c);
			}
		}
		RenderUtil.endBatch();
		Theme.resume();
		// guides through the middle
		float mid = this.cell * (N / 2) + this.cell / 2.0F;
		RenderUtil.rect(this.gridX + mid - 0.5F, this.gridY, this.gridX + mid + 0.5F, this.gridY + gs, 0x30FFFFFF);
		RenderUtil.rect(this.gridX, this.gridY + mid - 0.5F, this.gridX + gs, this.gridY + mid + 0.5F, 0x30FFFFFF);

		// the preview, at its real size, on sky, grass and stone
		float py = this.panelY + 26 + 34 + 2 * 22 + 6;
		this.fontRendererObj.drawString("How it looks in game:", (int) this.sideX, (int) py, Theme.textFaded);
		float bw = (this.sideW - 8) / 3.0F, bh = Math.min(44, this.panelY + this.panelH - 10 - (py + 12));
		float unit = (m != null ? Math.round(m.getPixelSize()) : 2) * this.width / (float) Math.max(1, this.mc.displayWidth);
		float o = this.width / (float) Math.max(1, this.mc.displayWidth);
		for (int i = 0; i < BACKS.length; i++) {
			float bx = this.sideX + i * (bw + 4), byy = py + 12;
			Theme.pause();
			RenderUtil.roundedRect(bx, byy, bw, bh, 6.0F, BACKS[i]);
			RenderUtil.pushClip(bx, byy, bx + bw, byy + bh);
			CrosshairModule.drawPixels(this.px, bx + bw / 2.0F, byy + bh / 2.0F, unit, o, color,
					m != null ? m.getOutlineColor() : 0xCC000000);
			RenderUtil.popClip();
			Theme.resume();
		}
		if (m != null && !m.isEnabled()) {
			TextUtil.drawTrimmed(this.fontRendererObj, "\"Use It\" turns Custom Crosshair on.", this.sideX,
					py + 16 + bh, (int) this.sideW, Theme.textFaded);
		}
		if (Widgets.inside(mouseX, mouseY, this.gridX, this.gridY, gs, gs)) {
			Widgets.handCursor();
		}
		super.drawScreen(mouseX, mouseY, partialTicks);
	}
}
