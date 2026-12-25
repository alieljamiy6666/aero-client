package net.aeroclient.photo;

import java.io.IOException;

import net.aeroclient.gui.AeroPanel;
import net.aeroclient.screenshot.Screenshots;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.toast.Toasts;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;

/**
 * The photo you just took: pick a look (filter), a frame and darker corners, then save it to your Aero gallery
 * (Screenshots), take it again, or leave.
 */
public class AeroPhotoPreviewScreen extends GuiScreen {

	private static final int ID_FILTER_PREV = 1, ID_FILTER_NEXT = 2, ID_FRAME_PREV = 3, ID_FRAME_NEXT = 4, ID_VIGNETTE = 5,
			ID_RETAKE = 6, ID_SAVE = 7, ID_LEAVE = 8, PREVIEW_MAX = 640;

	private static int filter, frame;
	private static boolean vignette;

	private final AeroPhotoModeScreen photoScreen;
	private final Animation.Fader appear = new Animation.Fader(200.0F);
	private final byte[] rgb;
	private final int w, h;
	private byte[] small;
	private int sw, sh;
	private DynamicTexture tex;
	private ResourceLocation loc;
	private int texW, texH;
	private boolean dirty = true, back;

	public AeroPhotoPreviewScreen(AeroPhotoModeScreen photoScreen, byte[] rgb, int w, int h) {
		this.photoScreen = photoScreen;
		this.rgb = rgb;
		this.w = w;
		this.h = h;
		// a smaller copy for the preview, so changing the look is instant
		this.sw = Math.min(PREVIEW_MAX, w);
		this.sh = Math.max(1, Math.round(this.sw * (float) h / w));
		this.small = new byte[this.sw * this.sh * 3];
		for (int y = 0; y < this.sh; y++) {
			int sy = y * h / this.sh;
			for (int x = 0; x < this.sw; x++) {
				int sx = x * w / this.sw, o = (y * this.sw + x) * 3, i = (sy * w + sx) * 3;
				this.small[o] = rgb[i];
				this.small[o + 1] = rgb[i + 1];
				this.small[o + 2] = rgb[i + 2];
			}
		}
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		int cx = this.width / 2, by = this.height - 50;
		this.buttonList.add(new GuiButton(ID_FILTER_PREV, cx - 190, by, 20, 20, "<"));
		this.buttonList.add(new GuiButton(ID_FILTER_NEXT, cx - 74, by, 20, 20, ">"));
		this.buttonList.add(new GuiButton(ID_FRAME_PREV, cx - 50, by, 20, 20, "<"));
		this.buttonList.add(new GuiButton(ID_FRAME_NEXT, cx + 66, by, 20, 20, ">"));
		this.buttonList.add(new GuiButton(ID_VIGNETTE, cx + 90, by, 100, 20, vignette ? "Dark Corners: On" : "Dark Corners: Off"));
		int ry = this.height - 26;
		this.buttonList.add(new GuiButton(ID_RETAKE, cx - 154, ry, 100, 20, "Take Again"));
		this.buttonList.add(new GuiButton(ID_SAVE, cx - 50, ry, 100, 20, "Save Photo"));
		this.buttonList.add(new GuiButton(ID_LEAVE, cx + 54, ry, 100, 20, "Leave"));
		if (this.width < 400) { // narrow screens: everything a bit closer together
			int x = cx - 150;
			int[] xs = { x, x + 92, x + 116, x + 208, x + 232 };
			for (GuiButton b : this.buttonList) {
				if (b.id <= ID_VIGNETTE) {
					b.xPosition = xs[b.id - 1];
				}
				if (b.id == ID_VIGNETTE) {
					b.width = 68;
					b.displayString = vignette ? "Corners: On" : "Corners: Off";
				}
			}
		}
	}

	@Override
	public void onGuiClosed() {
		if (this.loc != null) {
			this.mc.getTextureManager().deleteTexture(this.loc);
			this.loc = null;
			this.tex = null;
		}
		if (!this.back) {
			PhotoMode.stop();
		}
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		switch (button.id) {
		case ID_FILTER_PREV:
			filter = (filter + PhotoFilters.FILTERS.length - 1) % PhotoFilters.FILTERS.length;
			break;
		case ID_FILTER_NEXT:
			filter = (filter + 1) % PhotoFilters.FILTERS.length;
			break;
		case ID_FRAME_PREV:
			frame = (frame + PhotoFilters.FRAMES.length - 1) % PhotoFilters.FRAMES.length;
			break;
		case ID_FRAME_NEXT:
			frame = (frame + 1) % PhotoFilters.FRAMES.length;
			break;
		case ID_VIGNETTE:
			vignette = !vignette;
			initGui();
			break;
		case ID_RETAKE:
			this.back = true;
			this.mc.displayGuiScreen(this.photoScreen);
			return;
		case ID_SAVE:
			save();
			return;
		case ID_LEAVE:
			this.mc.displayGuiScreen(null);
			return;
		default:
			return;
		}
		this.dirty = true;
	}

	/** Saves the full-size photo with the look and frame picked. */
	public void save() {
		byte[] out = PhotoFilters.apply(this.rgb, this.w, this.h, filter, vignette);
		int[] f = PhotoFilters.framed(this.w, this.h, frame);
		out = PhotoFilters.frame(out, this.w, this.h, frame);
		String name = Screenshots.save(out, f[0], f[1]);
		Toasts.success("Photo saved", "It's in your screenshots (Aero Settings, Screenshots).");
		net.aeroclient.AeroClient.LOGGER.info("Photo Mode: saved " + name + " (" + PhotoFilters.FILTERS[filter] + ", "
				+ PhotoFilters.FRAMES[frame] + ")");
		this.mc.displayGuiScreen(null);
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 1) {
			this.back = true;
			this.mc.displayGuiScreen(this.photoScreen); // Esc: back to taking photos
		}
	}

	private void rebuild() {
		byte[] p = PhotoFilters.apply(this.small, this.sw, this.sh, filter, vignette);
		int[] f = PhotoFilters.framed(this.sw, this.sh, frame);
		p = PhotoFilters.frame(p, this.sw, this.sh, frame);
		if (this.tex == null || this.texW != f[0] || this.texH != f[1]) {
			if (this.loc != null) {
				this.mc.getTextureManager().deleteTexture(this.loc);
			}
			this.tex = new DynamicTexture(f[0], f[1]);
			this.texW = f[0];
			this.texH = f[1];
			this.loc = this.mc.getTextureManager().getDynamicTextureLocation("aero_photo", this.tex);
		}
		int[] data = this.tex.getTextureData();
		for (int i = 0, n = f[0] * f[1]; i < n; i++) { // the game's textures want 0xAABBGGRR
			data[i] = 0xFF000000 | ((p[i * 3 + 2] & 0xFF) << 16) | ((p[i * 3 + 1] & 0xFF) << 8) | (p[i * 3] & 0xFF);
		}
		this.tex.updateDynamicTexture();
		this.dirty = false;
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		if (this.dirty) {
			rebuild();
		}
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		// the photo, as big as fits above the buttons
		float maxW = this.width - 20, maxH = this.height - 80;
		float k = Math.min(maxW / this.texW, maxH / this.texH);
		int dw = (int) (this.texW * k), dh = (int) (this.texH * k);
		int dx = (this.width - dw) / 2, dy = 8 + (int) ((maxH - dh) / 2);
		AeroPanel.inset(dx - 4, dy - 4, dw + 8, dh + 8, 6.0F, a);
		GlStateManager.enableTexture2D();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		Theme.pause();
		this.mc.getTextureManager().bindTexture(this.loc);
		Gui.drawScaledCustomSizeModalRect(dx, dy, 0, 0, this.texW, this.texH, dw, dh, this.texW, this.texH);
		Theme.resume();
		int by = this.height - 50, cx = this.width / 2;
		boolean narrow = this.width < 400;
		float filterMid = narrow ? cx - 150 + 56 : cx - 122, frameMid = narrow ? cx - 150 + 172 : cx + 18;
		TextUtil.drawCentered(this.fontRendererObj, PhotoFilters.FILTERS[filter], filterMid, by + 6, Theme.text);
		TextUtil.drawCentered(this.fontRendererObj, "Look", filterMid, by - 9, Theme.textFaded);
		TextUtil.drawCentered(this.fontRendererObj, PhotoFilters.FRAMES[frame], frameMid, by + 6, Theme.text);
		TextUtil.drawCentered(this.fontRendererObj, "Frame", frameMid, by - 9, Theme.textFaded);
		super.drawScreen(mouseX, mouseY, partialTicks);
	}

	/** For the self-test: pick a look and a frame. */
	public static void choose(int filterIndex, int frameIndex, boolean darkCorners) {
		filter = filterIndex;
		frame = frameIndex;
		vignette = darkCorners;
	}
}
