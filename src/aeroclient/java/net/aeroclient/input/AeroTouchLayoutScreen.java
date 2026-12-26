package net.aeroclient.input;

import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.minecraft.client.gui.GuiScreen;

/**
 * Edit Button Layout: drag any touch button (or the stick) to where your thumbs like it, and make it bigger or
 * smaller. Saved in Touch Controls. Works with a finger or a mouse.
 */
public class AeroTouchLayoutScreen extends GuiScreen implements TouchDirect {

	private final GuiScreen parent;
	private int picked = -1;
	private boolean dragging, sizing;
	private float grabDX, grabDY;
	private float px, py, pw, ph; // the panel
	private float sliderX, sliderY, sliderW;
	private float[] resetOne, resetAll, done;

	public AeroTouchLayoutScreen(GuiScreen parent) {
		this.parent = parent;
	}

	@Override
	public boolean doesGuiPauseGame() {
		return true;
	}

	/** Which part (button or stick) is under this spot, or -1. */
	private int partAt(float x, float y) {
		int best = -1;
		float bestD = Float.MAX_VALUE;
		for (int b = 0; b < TouchControls.PARTS; b++) {
			float[] p = TouchControls.part(b);
			float dx = x - p[0], dy = y - p[1], d = dx * dx + dy * dy, r = p[2] * 1.15F + 2;
			if (d <= r * r && d < bestD) {
				bestD = d;
				best = b;
			}
		}
		return best;
	}

	private void layoutPanel() {
		this.pw = Math.min(290, this.width - 20);
		this.ph = 74;
		this.px = this.width / 2.0F - this.pw / 2;
		// in the middle, a little up (the buttons are usually round the edges)
		this.py = Math.max(4, this.height * 0.3F - this.ph / 2);
		float bw = (this.pw - 20) / 3.0F, by = this.py + this.ph - 20;
		this.resetOne = new float[] { this.px + 6, by, bw, 15 };
		this.resetAll = new float[] { this.px + 10 + bw, by, bw, 15 };
		this.done = new float[] { this.px + 14 + bw * 2, by, bw, 15 };
		this.sliderX = this.px + 12;
		this.sliderY = this.py + 38;
		this.sliderW = this.pw - 24;
	}

	private static boolean in(float[] r, float x, float y) {
		return r != null && x >= r[0] && x < r[0] + r[2] && y >= r[1] && y < r[1] + r[3];
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		layoutPanel();
		if (this.mc.world == null) {
			this.drawDefaultBackground();
		} else {
			RenderUtil.rect(0, 0, this.width, this.height, 0x55000000);
		}
		TouchControls.drawForEditor(this.picked);
		// the panel
		RenderUtil.shadow(this.px, this.py, this.pw, this.ph, 8, 8, 0x66000000);
		RenderUtil.roundedRect(this.px, this.py, this.pw, this.ph, 8, Theme.withAlpha(Theme.panel, 0.95F));
		RenderUtil.roundedOutline(this.px, this.py, this.pw, this.ph, 8, 1, Theme.border);
		TextUtil.drawCentered(this.fontRendererObj, "Edit Button Layout", this.width / 2.0F, this.py + 6, Theme.accentLight);
		if (this.picked < 0) {
			TextUtil.drawCenteredTrimmed(this.fontRendererObj, "Drag a button to move it. Tap one to resize it.", this.width / 2.0F,
					this.py + 20, (int) this.pw - 10, Theme.text);
			TextUtil.drawCenteredTrimmed(this.fontRendererObj, "The stick works on the side its circle is on.", this.width / 2.0F,
					this.py + 32, (int) this.pw - 10, Theme.textFaded);
		} else {
			float size = TouchControls.partSize(this.picked);
			TextUtil.drawCenteredTrimmed(this.fontRendererObj, TouchControls.partName(this.picked) + ": size " + Math.round(size * 100) + "%",
					this.width / 2.0F, this.py + 20, (int) this.pw - 10, Theme.text);
			float f = (size - 0.5F) / 1.5F;
			RenderUtil.roundedRect(this.sliderX, this.sliderY, this.sliderW, 5, 2.5F, 0xFF2B3646);
			RenderUtil.roundedRect(this.sliderX, this.sliderY, Math.max(5, this.sliderW * f), 5, 2.5F, Theme.accent);
			RenderUtil.circle(this.sliderX + this.sliderW * f, this.sliderY + 2.5F, 5, 0xFFFFFFFF);
		}
		button(this.resetOne, this.picked >= 0 ? "Reset This" : "Reset", this.picked >= 0, mouseX, mouseY, false);
		button(this.resetAll, "Reset All", true, mouseX, mouseY, false);
		button(this.done, "Done", true, mouseX, mouseY, true);
	}

	private void button(float[] r, String label, boolean enabled, int mouseX, int mouseY, boolean accent) {
		boolean hov = enabled && in(r, mouseX, mouseY);
		int col = accent ? (hov ? Theme.accentLight : Theme.accent) : hov ? Theme.border : Theme.panelHover;
		RenderUtil.roundedRect(r[0], r[1], r[2], r[3], 5, col);
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, label, r[0] + r[2] / 2, r[1] + 4, (int) r[2] - 4,
				accent ? 0xFF0B1220 : enabled ? Theme.text : 0xFF5B6472);
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
		layoutPanel();
		if (in(this.done, mouseX, mouseY)) {
			close();
			return;
		}
		if (in(this.resetAll, mouseX, mouseY)) {
			TouchControls.resetLayout();
			this.picked = -1;
			save();
			return;
		}
		if (in(this.resetOne, mouseX, mouseY)) {
			if (this.picked >= 0) {
				TouchControls.resetPart(this.picked);
				save();
			}
			return;
		}
		if (this.picked >= 0 && mouseX >= this.sliderX - 6 && mouseX < this.sliderX + this.sliderW + 6 && mouseY >= this.sliderY - 6
				&& mouseY < this.sliderY + 11) {
			this.sizing = true;
			size(mouseX);
			return;
		}
		int b = partAt(mouseX, mouseY);
		if (b >= 0) {
			float[] p = TouchControls.part(b);
			this.picked = b;
			this.dragging = true;
			this.grabDX = p[0] - mouseX;
			this.grabDY = p[1] - mouseY;
		} else if (!(mouseX >= this.px && mouseX < this.px + this.pw && mouseY >= this.py && mouseY < this.py + this.ph)) {
			this.picked = -1;
		}
	}

	private void size(int mouseX) {
		float f = Math.max(0, Math.min(1, (mouseX - this.sliderX) / this.sliderW));
		float[] p = TouchControls.part(this.picked);
		float size = Math.round((0.5F + f * 1.5F) * 20) / 20.0F; // steps of 5%
		TouchControls.movePart(this.picked, p[0], p[1], size);
	}

	@Override
	protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
		if (this.sizing && this.picked >= 0) {
			size(mouseX);
		} else if (this.dragging && this.picked >= 0) {
			TouchControls.movePart(this.picked, mouseX + this.grabDX, mouseY + this.grabDY, TouchControls.partSize(this.picked));
		}
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int state) {
		if (this.dragging || this.sizing) {
			save();
		}
		this.dragging = false;
		this.sizing = false;
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) {
		if (keyCode == 1) {
			close();
		}
	}

	private void save() {
		TouchControlsModule m = TouchControlsModule.get();
		if (m != null) {
			m.saveLayout();
		}
	}

	private void close() {
		save();
		this.mc.displayGuiScreen(this.parent);
	}

	/** Self-test: move a part, like dragging it. */
	public void testDrag(int part, float x, float y) {
		this.picked = part;
		TouchControls.movePart(part, x, y, TouchControls.partSize(part));
		save();
	}

	/** Self-test: pick a part and set its size. */
	public void testSize(int part, float size) {
		this.picked = part;
		float[] p = TouchControls.part(part);
		TouchControls.movePart(part, p[0], p[1], size);
		save();
	}
}
