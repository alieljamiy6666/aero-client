package net.aeroclient.emote;

import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.Keyboard;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiInventory;

/**
 * The emote wheel: eight emotes in a circle around a preview of you doing the one you point at. Hold Y and let go
 * on one, or click (tap) one, or press 1 to 8.
 */
public class AeroEmoteWheelScreen extends GuiScreen {

	private final int key;
	private final long openedAt = System.currentTimeMillis();
	private int hovered = -1;
	/** Self-test: point at this one (-1: wherever the mouse is). */
	public int testPoint = -1;
	private boolean keyHeld;
	private float cx, cy, radius;
	private final float[] bx = new float[8], by = new float[8];
	private float bw, bh;

	public AeroEmoteWheelScreen(int key) {
		this.key = key;
		// opened with the key held down: letting go picks (opened another way, it stays open until you pick)
		this.keyHeld = key > 0 && key < 256 && Keyboard.isKeyDown(key);
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	private void layout() {
		this.cx = this.width / 2.0F;
		this.cy = this.height / 2.0F;
		this.radius = Math.max(58.0F, Math.min(100.0F, Math.min(this.width, this.height) * 0.33F));
		this.bw = 62;
		this.bh = 18;
		for (int i = 0; i < 8; i++) {
			double a = Math.toRadians(-90.0D + i * 45.0D);
			this.bx[i] = this.cx + (float) Math.cos(a) * this.radius * (i % 4 == 0 ? 0.9F : 1.12F) - this.bw / 2;
			this.by[i] = this.cy + (float) Math.sin(a) * this.radius * 0.9F - this.bh / 2;
		}
	}

	/** Which emote the mouse points at: on a button, or in its direction away from the middle. */
	private int pick(int mouseX, int mouseY) {
		for (int i = 0; i < 8; i++) {
			if (mouseX >= this.bx[i] - 3 && mouseX < this.bx[i] + this.bw + 3 && mouseY >= this.by[i] - 3 && mouseY < this.by[i] + this.bh + 3) {
				return i;
			}
		}
		float dx = mouseX - this.cx, dy = mouseY - this.cy;
		if (dx * dx + dy * dy < 30 * 30) {
			return -1;
		}
		double deg = Math.toDegrees(Math.atan2(dy, dx)) + 90.0D + 22.5D;
		return (int) Math.floor(((deg % 360.0D) + 360.0D) % 360.0D / 45.0D) % 8;
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		layout();
		this.hovered = this.testPoint >= 0 ? this.testPoint : pick(mouseX, mouseY);
		// hold the key and let go on one to do it
		if (this.keyHeld && (this.key <= 0 || this.key >= 256 || !Keyboard.isKeyDown(this.key))) {
			this.keyHeld = false;
			if (System.currentTimeMillis() - this.openedAt > 300L && this.hovered >= 0) {
				choose(this.hovered);
				return;
			}
		}
		RenderUtil.rect(0, 0, this.width, this.height, 0x66000000);
		// the middle: you, doing the emote you point at
		RenderUtil.circle(this.cx, this.cy, 40, Theme.withAlpha(Theme.panel, 0.92F));
		Emotes.setPreview(this.hovered + 1);
		if (this.mc.player != null) {
			Emotes.drawingPreview(true);
			try {
				GuiInventory.drawEntityOnScreen((int) this.cx, (int) (this.cy + 30), 30, (this.cx - mouseX) * 0.2F,
						(this.cy - 20 - mouseY) * 0.2F, this.mc.player);
			} finally {
				Emotes.drawingPreview(false);
			}
		}
		// the eight emotes
		for (int i = 0; i < 8; i++) {
			boolean hov = i == this.hovered;
			if (hov) {
				RenderUtil.glow(this.bx[i], this.by[i], this.bw, this.bh, 9, 5, Theme.withAlpha(Theme.accent, 0.5F));
			}
			RenderUtil.roundedRect(this.bx[i], this.by[i], this.bw, this.bh, 9, hov ? Theme.accent : Theme.withAlpha(Theme.panel, 0.94F));
			String label = Emotes.NAMES[i];
			TextUtil.drawCentered(this.fontRendererObj, label, this.bx[i] + this.bw / 2, this.by[i] + 5, hov ? 0xFF0B1220 : Theme.text);
			// its number key
			RenderUtil.circle(this.bx[i] + 1, this.by[i] + 1, 5, hov ? 0xFF0B1220 : Theme.accent);
			TextUtil.drawCentered(this.fontRendererObj, String.valueOf(i + 1), this.bx[i] + 1.5F, this.by[i] - 3,
					hov ? Theme.accent : 0xFF0B1220);
		}
		// a line above the wheel saying how it works
		String hint = net.aeroclient.social.Party.inParty() ? "Emotes  -  your party sees them too" : (net.aeroclient.input.TouchInput.touchMode() ? "Emotes  -  tap one" : "Emotes  -  point at one and let go, or click one");
		float hy = Math.max(4, this.by[0] - 18);
		int hw = this.fontRendererObj.getStringWidth(hint);
		RenderUtil.roundedRect(this.cx - hw / 2.0F - 8, hy - 3, hw + 16, 14, 7, Theme.withAlpha(Theme.panel, 0.9F));
		TextUtil.drawCentered(this.fontRendererObj, hint, this.cx, hy, Theme.textFaded);
	}

	/** Self-test: pick this one, like clicking it. */
	public void testChoose(int i) {
		choose(i);
	}

	private void choose(int i) {
		this.mc.displayGuiScreen(null);
		Emotes.setPreview(0);
		if (i >= 0 && i < 8) {
			EmotesModule.doEmote(i + 1);
		}
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
		layout();
		int i = pick(mouseX, mouseY);
		if (i >= 0) {
			choose(i);
		} else if (mouseButton == 0) {
			float dx = mouseX - this.cx, dy = mouseY - this.cy;
			if (dx * dx + dy * dy > (this.radius + 40) * (this.radius + 40)) {
				choose(-1); // outside the wheel: close it
			}
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) {
		if (keyCode >= 2 && keyCode <= 9) { // 1 to 8
			choose(keyCode - 2);
			return;
		}
		if (keyCode == 1 || keyCode == this.key && !this.keyHeld) {
			choose(-1);
		}
	}

	@Override
	public void onGuiClosed() {
		Emotes.setPreview(0);
	}
}
