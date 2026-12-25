package net.aeroclient.photo;

import java.io.IOException;

import net.aeroclient.screenshot.Screenshots;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.Display;
import net.lax1dude.eaglercraft.Mouse;
import net.minecraft.client.gui.GuiScreen;

/**
 * Photo Mode: the camera circles around you; drag to turn it, scroll to move it closer or farther, Space to take the
 * photo (then pick a look and save it), Esc to leave. Nothing but the world is in the picture.
 */
public class AeroPhotoModeScreen extends GuiScreen {

	private boolean snap, toPreview, hideHint;
	private int lastX, lastY;
	private boolean dragging;

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	public void initGui() {
		PhotoMode.start();
		this.toPreview = false;
	}

	@Override
	public void onGuiClosed() {
		if (!this.toPreview) {
			PhotoMode.stop();
		}
	}

	/** Takes the photo on the next frame, before anything is drawn over the world. */
	public void takePhoto() {
		this.snap = true;
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		switch (keyCode) {
		case 1: // Esc
		case 64: // F6
			this.mc.displayGuiScreen(null);
			break;
		case 57: // Space
		case 28: // Enter
			takePhoto();
			break;
		case 35: // H hides the hint
			this.hideHint = !this.hideHint;
			break;
		case 203: // arrows turn the camera
			PhotoMode.turn(-5.0F, 0.0F);
			break;
		case 205:
			PhotoMode.turn(5.0F, 0.0F);
			break;
		case 200:
			PhotoMode.turn(0.0F, -5.0F);
			break;
		case 208:
			PhotoMode.turn(0.0F, 5.0F);
			break;
		case 13: // = or +
		case 78:
			PhotoMode.zoom(-0.5F);
			break;
		case 12: // -
		case 74:
			PhotoMode.zoom(0.5F);
			break;
		default:
			break;
		}
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		this.dragging = true;
		this.lastX = mouseX;
		this.lastY = mouseY;
	}

	@Override
	protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
		if (this.dragging) {
			PhotoMode.turn((mouseX - this.lastX) * 0.8F, (mouseY - this.lastY) * 0.8F);
			this.lastX = mouseX;
			this.lastY = mouseY;
		}
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int state) {
		this.dragging = false;
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		if (wheel != 0) {
			PhotoMode.zoom(wheel > 0 ? -0.4F : 0.4F);
		}
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		if (this.snap) { // the world is drawn and nothing is on top of it yet
			this.snap = false;
			int w = Display.getWidth(), h = Display.getHeight();
			byte[] rgb = Screenshots.grab(w, h);
			if (rgb != null) {
				this.toPreview = true;
				this.mc.displayGuiScreen(new AeroPhotoPreviewScreen(this, rgb, w, h));
				return;
			}
		}
		if (this.hideHint) {
			return;
		}
		String hint = "Drag to turn  -  Scroll to zoom  -  Space: take photo  -  H: hide this  -  Esc: leave";
		int tw = this.fontRendererObj.getStringWidth(hint);
		if (tw > this.width - 16) {
			hint = "Drag: turn  -  Scroll: zoom  -  Space: photo  -  Esc: leave";
			tw = this.fontRendererObj.getStringWidth(hint);
		}
		float bx = this.width / 2.0F - tw / 2.0F - 8, by = this.height - 22;
		RenderUtil.roundedRect(bx, by, tw + 16, 16, 7.0F, 0x99101318);
		TextUtil.drawCentered(this.fontRendererObj, hint, this.width / 2.0F, by + 4, Theme.text);
		RenderUtil.roundedRect(this.width / 2.0F - 30, 6, 60, 13, 6.0F, 0x99101318);
		TextUtil.drawCentered(this.fontRendererObj, "Photo Mode", this.width / 2.0F, 9, Theme.accentLight);
	}
}
