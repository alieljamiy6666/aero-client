package net.aeroclient.gui;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.toast.Toasts;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.Keyboard;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.ImageData;
import net.lax1dude.eaglercraft.profile.CustomSkin;
import net.lax1dude.eaglercraft.profile.DefaultSkins;
import net.lax1dude.eaglercraft.profile.EaglerProfile;
import net.lax1dude.eaglercraft.profile.EaglerSkinTexture;
import net.lax1dude.eaglercraft.profile.SkinConverter;
import net.lax1dude.eaglercraft.profile.SkinModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.util.ResourceLocation;

/**
 * The skin editor: paint your skin pixel by pixel, with a 3D preview that turns as you drag it. Tools: pencil,
 * eraser (for the hat and jacket layers), fill (stays inside one side of a body part), color picker (or right-click).
 * Mirror paints both sides of the body at once. Zoom in on one part (like just the face) with the arrows above the
 * picture. Saving makes a new custom skin and wears it; the skin you had stays in your list.
 */
public class AeroSkinEditorScreen extends GuiScreen {

	private static final int ID_SAVE = 1, ID_CANCEL = 2, ID_UNDO = 3, ID_REDO = 4, ID_MIRROR = 5, ID_ARMS = 6,
			ID_RESET = 7, ID_PREV = 8, ID_NEXT = 9, ID_TOOL = 20;
	private static final int PENCIL = 0, ERASER = 1, FILL = 2, PICKER = 3, UNDO_MAX = 40;
	private static final String[] TOOLS = { "Pencil", "Eraser", "Fill", "Picker" };
	private static final String[] VIEWS = { "Whole Skin", "Face", "Head", "Hat Layer", "Body", "Jacket Layer",
			"Right Arm", "Left Arm", "Right Leg", "Left Leg" };
	private static final int[][] VIEW_RECT = { { 0, 0, 64, 64 }, { 8, 8, 8, 8 }, { 0, 0, 32, 16 }, { 32, 0, 32, 16 },
			{ 16, 16, 24, 16 }, { 16, 32, 24, 16 }, { 40, 16, 16, 16 }, { 32, 48, 16, 16 }, { 0, 16, 16, 16 },
			{ 16, 48, 16, 16 } };
	/** Colors to pick from (normal 0xRRGGBB order). */
	private static final int[] PALETTE = { 0xFFFFFF, 0xC6C6C6, 0x7F7F7F, 0x3F3F3F, 0x101010, 0x8B5A2B, 0xF2C9A0,
			0xD9A066, 0xA86B3C, 0x6B3F1F, 0x3B2414, 0xE8D7A5, 0xE53935, 0xFB8C00, 0xFDD835, 0x7CB342, 0x2E7D32, 0x26C6DA,
			0x4FA3F7, 0x1E50C8, 0x1A237E, 0x8E24AA, 0xEC407A, 0x7B1F1F };

	private static boolean mirror = true;
	private static int view;
	private static ModelPlayer steve, alex;

	private final GuiScreen parent;
	private final Animation.Fader appear = new Animation.Fader(250.0F);
	/** The skin's 64x64 pixels, in the game's texture order (0xAABBGGRR). */
	private int[] px;
	private int[] opened;
	private boolean slim, openedSlim, changed;
	private int tool = PENCIL, color = 0xFF4FA3F7; // color: 0xAARRGGBB
	private float hue = 0.58F;
	private final Deque<int[]> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
	private int[][] rects;
	private int[] faceAt;
	private EaglerSkinTexture canvasTex, previewTex;
	private ResourceLocation canvasLoc, previewLoc;
	private boolean dirty = true;
	private GuiTextField name;
	private float panelX, panelY, panelW, panelH, canvasX, canvasY, scale, rightX, rightW, previewY, previewH, palY;
	private int bh, cell;
	private boolean stroking, turning;
	private int lastCell = -1, lastMouseX;
	private float yaw = 25.0F;
	private long lastTurn;
	private String note;
	private long noteUntil, escAt;
	private final List<GuiButton> toolButtons = new ArrayList<>();

	public AeroSkinEditorScreen(GuiScreen parent) {
		this.parent = parent;
		loadCurrent();
		this.opened = this.px.clone();
		this.openedSlim = this.slim;
		layoutFaces();
	}

	// ------------------------------------------------------------------ the skin

	private void loadCurrent() {
		int[] p = null;
		try {
			int c = EaglerProfile.customSkinId, s = EaglerProfile.presetSkinId;
			if (s == -1 && c >= 0 && c < EaglerProfile.customSkins.size()) {
				CustomSkin skin = EaglerProfile.customSkins.get(c);
				if (skin.texture != null && skin.texture.length == 16384) {
					p = EaglerSkinTexture.convertToInt(skin.texture);
					this.slim = skin.model == SkinModel.ALEX;
				}
			} else if (s >= 0 && s < DefaultSkins.defaultSkinsMap.length && DefaultSkins.defaultSkinsMap[s] != null) {
				DefaultSkins d = DefaultSkins.defaultSkinsMap[s];
				if (d.model == SkinModel.STEVE || d.model == SkinModel.ALEX || d.model == SkinModel.ZOMBIE) {
					p = loadPicture(d.location); // (the special 3D-model skins don't use the normal layout)
					this.slim = d.model == SkinModel.ALEX;
				}
			}
		} catch (Throwable t) {
			p = null;
		}
		if (p == null) {
			p = loadPicture(DefaultSkins.DEFAULT_STEVE.location);
			this.slim = false;
		}
		if (p == null) {
			p = new int[4096];
			for (int i = 0; i < p.length; i++) {
				p[i] = 0xFF8A8A8A;
			}
		}
		this.px = p;
	}

	private static int[] loadPicture(ResourceLocation loc) {
		try {
			InputStream in = Minecraft.getMinecraft().getResourceManager().getResource(loc).getInputStream();
			ImageData img = TextureUtil.readBufferedImage(in);
			if (img != null && img.width == 64 && img.height == 32) {
				ImageData full = new ImageData(64, 64, true);
				SkinConverter.convert64x32to64x64(img, full);
				img = full;
			}
			return img != null && img.width == 64 && img.height == 64 ? img.pixels.clone() : null;
		} catch (Throwable t) {
			return null;
		}
	}

	/**
	 * Where each side of each body part sits on the skin picture, so Fill stays inside one side and Mirror knows
	 * which pixel is on the other side of the body. Box: x, y, width, height, depth, the box on the other side.
	 */
	private void layoutFaces() {
		int aw = this.slim ? 3 : 4;
		int[][] boxes = { { 0, 0, 8, 8, 8, 0 }, { 32, 0, 8, 8, 8, 1 }, { 16, 16, 8, 12, 4, 2 }, { 16, 32, 8, 12, 4, 3 },
				{ 40, 16, aw, 12, 4, 5 }, { 32, 48, aw, 12, 4, 4 }, { 40, 32, aw, 12, 4, 7 }, { 48, 48, aw, 12, 4, 6 },
				{ 0, 16, 4, 12, 4, 9 }, { 16, 48, 4, 12, 4, 8 }, { 0, 32, 4, 12, 4, 11 }, { 0, 48, 4, 12, 4, 10 } };
		this.rects = new int[boxes.length * 6][];
		this.faceAt = new int[4096];
		java.util.Arrays.fill(this.faceAt, -1);
		for (int b = 0; b < boxes.length; b++) {
			int u = boxes[b][0], v = boxes[b][1], w = boxes[b][2], h = boxes[b][3], d = boxes[b][4];
			int[][] faces = { { u + d, v, w, d }, { u + d + w, v, w, d }, { u, v + d, d, h }, { u + d, v + d, w, h },
					{ u + d + w, v + d, d, h }, { u + d + w + d, v + d, w, h } };
			for (int f = 0; f < 6; f++) {
				int r = b * 6 + f;
				// x, y, w, h, box, side, base layer (1) or the outer layer (0), the box on the other side
				this.rects[r] = new int[] { faces[f][0], faces[f][1], faces[f][2], faces[f][3], b, f,
						b == 0 || b == 2 || b == 4 || b == 5 || b == 8 || b == 9 ? 1 : 0, boxes[b][5] };
				for (int y = faces[f][1]; y < faces[f][1] + faces[f][3]; y++) {
					for (int x = faces[f][0]; x < faces[f][0] + faces[f][2]; x++) {
						this.faceAt[y * 64 + x] = r;
					}
				}
			}
		}
	}

	/** The pixel on the other side of the body (or -1). */
	private int mirrorOf(int i) {
		int r = this.faceAt[i];
		if (r < 0) {
			return -1;
		}
		int[] a = this.rects[r];
		int side = a[5] == 2 ? 4 : a[5] == 4 ? 2 : a[5]; // right side <-> left side; front, back, top and bottom stay
		int[] b = this.rects[a[7] * 6 + side];
		int fx = i % 64 - a[0], fy = i / 64 - a[1];
		if (b[2] != a[2] || b[3] != a[3]) {
			return -1;
		}
		return (b[1] + fy) * 64 + b[0] + (b[2] - 1 - fx);
	}

	private void put(int i, int abgr) {
		if (i < 0 || i >= 4096 || this.faceAt[i] < 0) {
			return;
		}
		this.px[i] = abgr;
		if (mirror) {
			int m = mirrorOf(i);
			if (m >= 0) {
				this.px[m] = abgr;
			}
		}
		this.dirty = true;
		this.changed = true;
	}

	private void fill(int i, int abgr) {
		fillOne(i, abgr);
		if (mirror) {
			int m = mirrorOf(i);
			if (m >= 0) {
				fillOne(m, abgr);
			}
		}
		this.dirty = true;
		this.changed = true;
	}

	private void fillOne(int start, int abgr) {
		int r = this.faceAt[start];
		if (r < 0 || this.px[start] == abgr) {
			return;
		}
		int[] a = this.rects[r];
		int target = this.px[start];
		boolean[] seen = new boolean[4096];
		int[] stack = new int[4096];
		int sp = 0;
		stack[sp++] = start;
		seen[start] = true;
		while (sp > 0) {
			int i = stack[--sp], x = i % 64, y = i / 64;
			this.px[i] = abgr;
			int[] next = { x > a[0] ? i - 1 : -1, x < a[0] + a[2] - 1 ? i + 1 : -1, y > a[1] ? i - 64 : -1,
					y < a[1] + a[3] - 1 ? i + 64 : -1 };
			for (int n : next) {
				if (n >= 0 && !seen[n] && this.px[n] == target) {
					seen[n] = true;
					stack[sp++] = n;
				}
			}
		}
	}

	private void remember() {
		this.undo.push(this.px.clone());
		while (this.undo.size() > UNDO_MAX) {
			this.undo.removeLast();
		}
		this.redo.clear();
	}

	/** Like the game: the inner layer has no see-through spots (they'd look black in game anyway). */
	private int[] solid() {
		int[] out = this.px.clone();
		for (int i = 0; i < 4096; i++) {
			int r = this.faceAt[i];
			if (r >= 0 && this.rects[r][6] == 1) {
				out[i] |= 0xFF000000;
			}
		}
		return out;
	}

	private static int toTex(int argb) {
		return ImageData.swapRB(argb | 0xFF000000);
	}

	private static int toScreen(int abgr) {
		return ImageData.swapRB(abgr);
	}

	private void say(String text) {
		this.note = text;
		this.noteUntil = Minecraft.getSystemTime() + 3500L;
	}

	// ------------------------------------------------------------------ the screen

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	public void initGui() {
		Keyboard.enableRepeatEvents(true);
		if (this.canvasTex == null) {
			this.canvasTex = new EaglerSkinTexture(this.px.clone(), 64, 64);
			this.previewTex = new EaglerSkinTexture(solid(), 64, 64);
			this.canvasLoc = new ResourceLocation("aeroclient:skin_editor/canvas");
			this.previewLoc = new ResourceLocation("aeroclient:skin_editor/preview");
			this.mc.getTextureManager().loadTexture(this.canvasLoc, this.canvasTex);
			this.mc.getTextureManager().loadTexture(this.previewLoc, this.previewTex);
		}
		this.buttonList.clear();
		this.toolButtons.clear();
		this.panelW = Math.min(470, this.width - 8);
		this.panelH = Math.min(320, this.height - 8);
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH) / 2.0F);
		float x = this.panelX, y = this.panelY, w = this.panelW, h = this.panelH;
		float contentH = h - 26 - 30;
		this.bh = contentH >= 186 ? 16 : 12;
		int lx = (int) x + 8, ly = (int) y + 26, lw = 64, step = this.bh + 2;
		for (int i = 0; i < TOOLS.length; i++) {
			GuiButton b = new GuiButton(ID_TOOL + i, lx, ly + i * step, lw, this.bh, TOOLS[i]);
			this.toolButtons.add(b);
			this.buttonList.add(b);
		}
		int oy = ly + 4 * step + 5;
		this.buttonList.add(new GuiButton(ID_MIRROR, lx, oy, lw, this.bh, "Mirror"));
		this.buttonList.add(new GuiButton(ID_ARMS, lx, oy + step, lw, this.bh, this.slim ? "Slim Arms" : "Wide Arms"));
		int uy = oy + 2 * step + 5;
		GuiButton u = new GuiButton(ID_UNDO, lx, uy, lw, this.bh, "Undo");
		GuiButton r = new GuiButton(ID_REDO, lx, uy + step, lw, this.bh, "Redo");
		u.enabled = !this.undo.isEmpty();
		r.enabled = !this.redo.isEmpty();
		this.buttonList.add(u);
		this.buttonList.add(r);
		this.buttonList.add(new GuiButton(ID_RESET, lx, uy + 2 * step, lw, this.bh, "Reset"));

		this.rightW = w >= 400 ? 112 : 96;
		this.cell = (int) this.rightW / 8;
		this.rightX = x + w - 8 - this.rightW;
		float cx0 = x + 8 + lw + 8, cw = this.rightX - 8 - cx0;
		int vy = (int) y + 26;
		this.buttonList.add(new GuiButton(ID_PREV, (int) cx0, vy, 18, 16, "<"));
		this.buttonList.add(new GuiButton(ID_NEXT, (int) (cx0 + cw) - 18, vy, 18, 16, ">"));
		float top = y + 46, ch = y + h - 32 - top;
		int[] v = VIEW_RECT[view];
		// pixels as big as fit, in whole screen pixels so every skin pixel is the same size
		int sf = Math.max(1, new net.minecraft.client.gui.ScaledResolution(this.mc).getScaleFactor());
		float fit = Math.min(cw / v[2], ch / v[3]);
		this.scale = Math.max(1.0F / sf, Math.min(24.0F, (float) Math.floor(fit * sf) / sf));
		this.canvasX = (int) (cx0 + (cw - v[2] * this.scale) / 2.0F);
		this.canvasY = (int) (top + (ch - v[3] * this.scale) / 2.0F);

		// right side: the 3D preview, then the colors
		float palH = 20 + 3 * (this.cell + 1) + 2 + 13 + 10 + 2;
		this.palY = y + h - 32 - palH;
		this.previewY = y + 26;
		this.previewH = this.palY - 6 - this.previewY;

		String keep = this.name == null ? "My Skin" : this.name.getText();
		this.name = new GuiTextField(0, this.fontRendererObj, (int) (x + w) - 168, (int) y + 8, 156, 12);
		this.name.setMaxStringLength(24);
		this.name.setText(keep);
		this.name.setEnableBackgroundDrawing(false);
		int by = (int) (y + h) - 26;
		int bw = w >= 400 ? 86 : 66;
		this.buttonList.add(new GuiButton(ID_CANCEL, (int) (x + w) - 8 - 2 * bw - 4, by, bw, 20, "Cancel"));
		this.buttonList.add(new GuiButton(ID_SAVE, (int) (x + w) - 8 - bw, by, bw, 20, "Save Skin"));
	}

	@Override
	public void onGuiClosed() {
		Keyboard.enableRepeatEvents(false);
		if (this.canvasLoc != null) {
			this.mc.getTextureManager().deleteTexture(this.canvasLoc);
			this.mc.getTextureManager().deleteTexture(this.previewLoc);
			this.canvasTex = null;
			this.previewTex = null;
		}
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		if (button.id >= ID_TOOL && button.id < ID_TOOL + TOOLS.length) {
			this.tool = button.id - ID_TOOL;
			if (this.tool == ERASER) {
				say("The eraser is for the hat and jacket layers.");
			}
		} else if (button.id == ID_MIRROR) {
			mirror = !mirror;
			say(mirror ? "Mirror on: painting one side paints the other side too." : "Mirror off.");
		} else if (button.id == ID_ARMS) {
			this.slim = !this.slim;
			this.changed = true;
			layoutFaces();
			button.displayString = this.slim ? "Slim Arms" : "Wide Arms";
		} else if (button.id == ID_UNDO && !this.undo.isEmpty()) {
			this.redo.push(this.px);
			this.px = this.undo.pop();
			this.dirty = true;
			initGui();
		} else if (button.id == ID_REDO && !this.redo.isEmpty()) {
			this.undo.push(this.px);
			this.px = this.redo.pop();
			this.dirty = true;
			initGui();
		} else if (button.id == ID_RESET) {
			remember();
			this.px = this.opened.clone();
			this.slim = this.openedSlim;
			layoutFaces();
			this.dirty = true;
			this.changed = false;
			initGui();
			say("Back to the skin you started with. (Undo brings your work back.)");
		} else if (button.id == ID_PREV || button.id == ID_NEXT) {
			view = (view + (button.id == ID_NEXT ? 1 : VIEWS.length - 1)) % VIEWS.length;
			initGui();
		} else if (button.id == ID_CANCEL) {
			this.mc.displayGuiScreen(this.parent);
		} else if (button.id == ID_SAVE) {
			save();
		}
	}

	private void save() {
		int[] out = solid();
		byte[] raw = new byte[16384];
		for (int i = 0; i < 4096; i++) {
			int j = i << 2, k = out[i];
			raw[j] = (byte) (k >>> 24);
			raw[j + 1] = (byte) (k >>> 16);
			raw[j + 2] = (byte) (k >>> 8);
			raw[j + 3] = (byte) k;
		}
		String nm = this.name.getText().replaceAll("[^A-Za-z0-9_ .()-]", "").trim();
		int k = EaglerProfile.addCustomSkin(nm.isEmpty() ? "My Skin" : nm, raw);
		if (k < 0) {
			say("Couldn't save the skin. Try again.");
			return;
		}
		CustomSkin skin = EaglerProfile.customSkins.get(k);
		skin.model = this.slim ? SkinModel.ALEX : SkinModel.STEVE;
		EaglerProfile.presetSkinId = -1;
		EaglerProfile.customSkinId = k;
		EaglerProfile.save();
		Toasts.info("Skin saved", "You're wearing \"" + skin.name + "\". Others see it next time you join.");
		this.mc.displayGuiScreen(this.parent);
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 1) {
			long now = Minecraft.getSystemTime();
			if (this.changed && now - this.escAt > 2500L) {
				this.escAt = now;
				say("Press Esc again to leave without saving.");
				return;
			}
			this.mc.displayGuiScreen(this.parent);
			return;
		}
		boolean ctrl = isCtrlKeyDown();
		if (ctrl && keyCode == 44) { // Ctrl+Z
			actionPerformed(new GuiButton(ID_UNDO, 0, 0, ""));
			return;
		}
		if (ctrl && keyCode == 21) { // Ctrl+Y
			actionPerformed(new GuiButton(ID_REDO, 0, 0, ""));
			return;
		}
		if (this.name.isFocused()) {
			this.name.textboxKeyTyped(typedChar, keyCode);
			return;
		}
		switch (keyCode) {
		case 48: // B
		case 25: // P
			this.tool = PENCIL;
			break;
		case 18: // E
			this.tool = ERASER;
			break;
		case 33: // F
			this.tool = FILL;
			break;
		case 23: // I
			this.tool = PICKER;
			break;
		case 50: // M
			for (GuiButton b : this.buttonList) {
				if (b.id == ID_MIRROR) {
					actionPerformed(b);
				}
			}
			break;
		default:
			break;
		}
	}

	private int cellAt(int mouseX, int mouseY) {
		int[] v = VIEW_RECT[view];
		if (mouseX < this.canvasX || mouseY < this.canvasY) {
			return -1;
		}
		int cx = (int) ((mouseX - this.canvasX) / this.scale), cy = (int) ((mouseY - this.canvasY) / this.scale);
		if (cx >= v[2] || cy >= v[3]) {
			return -1;
		}
		return (v[1] + cy) * 64 + v[0] + cx;
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		super.mouseClicked(mouseX, mouseY, mouseButton);
		this.name.mouseClicked(mouseX, mouseY, mouseButton);
		if (clickColors(mouseX, mouseY)) {
			return;
		}
		if (mouseX >= this.rightX && mouseX < this.rightX + this.rightW && mouseY >= this.previewY
				&& mouseY < this.previewY + this.previewH) {
			this.turning = true;
			this.lastMouseX = mouseX;
			return;
		}
		int i = cellAt(mouseX, mouseY);
		if (i < 0 || this.faceAt[i] < 0) {
			return;
		}
		if (mouseButton == 1 || this.tool == PICKER) {
			pick(i);
			return;
		}
		if (mouseButton != 0) {
			return;
		}
		remember();
		if (this.tool == FILL) {
			fill(i, toTex(this.color));
		} else {
			put(i, this.tool == ERASER ? 0 : toTex(this.color));
			this.stroking = true;
			this.lastCell = i;
		}
		initGuiButtonsState();
	}

	private void pick(int i) {
		int c = this.px[i];
		if ((c >>> 24) == 0) {
			say("That spot is see-through.");
			return;
		}
		this.color = toScreen(c) | 0xFF000000;
		if (this.tool == PICKER) {
			this.tool = PENCIL;
		}
	}

	private void initGuiButtonsState() {
		for (GuiButton b : this.buttonList) {
			if (b.id == ID_UNDO) {
				b.enabled = !this.undo.isEmpty();
			} else if (b.id == ID_REDO) {
				b.enabled = !this.redo.isEmpty();
			}
		}
	}

	@Override
	protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
		if (this.turning) {
			this.yaw += (mouseX - this.lastMouseX) * 2.0F;
			this.lastMouseX = mouseX;
			this.lastTurn = Minecraft.getSystemTime();
			return;
		}
		if (!this.stroking) {
			return;
		}
		int i = cellAt(mouseX, mouseY);
		if (i < 0 || i == this.lastCell) {
			return;
		}
		int abgr = this.tool == ERASER ? 0 : toTex(this.color);
		if (this.lastCell >= 0) { // a line from the last pixel, so fast strokes don't leave gaps
			int x0 = this.lastCell % 64, y0 = this.lastCell / 64, x1 = i % 64, y1 = i / 64;
			int dx = Math.abs(x1 - x0), dy = -Math.abs(y1 - y0), sx = x0 < x1 ? 1 : -1, sy = y0 < y1 ? 1 : -1, err = dx + dy;
			while (true) {
				put(y0 * 64 + x0, abgr);
				if (x0 == x1 && y0 == y1) {
					break;
				}
				int e2 = 2 * err;
				if (e2 >= dy) {
					err += dy;
					x0 += sx;
				}
				if (e2 <= dx) {
					err += dx;
					y0 += sy;
				}
			}
		} else {
			put(i, abgr);
		}
		this.lastCell = i;
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int state) {
		super.mouseReleased(mouseX, mouseY, state);
		this.stroking = false;
		this.turning = false;
		this.lastCell = -1;
	}

	@Override
	public void updateScreen() {
		this.name.updateCursorCounter();
	}

	// ------------------------------------------------------------------ colors

	private float swatchX(int i) {
		return this.rightX + (i % 8) * this.cell;
	}

	private float swatchY(int i) {
		return this.palY + 20 + (i / 8) * (this.cell + 1);
	}

	private boolean clickColors(int mx, int my) {
		for (int i = 0; i < PALETTE.length; i++) {
			if (mx >= swatchX(i) && mx < swatchX(i) + this.cell - 2 && my >= swatchY(i) && my < swatchY(i) + this.cell - 2) {
				this.color = 0xFF000000 | PALETTE[i];
				if (this.tool != PENCIL && this.tool != FILL) {
					this.tool = PENCIL;
				}
				return true;
			}
		}
		float sy = this.palY + 20 + 3 * (this.cell + 1) + 2;
		if (mx >= this.rightX && mx < this.rightX + this.rightW && my >= sy && my < sy + 10) {
			this.hue = (mx - this.rightX) / this.rightW;
			this.color = Theme.hsv(this.hue, 0.85F, 0.95F) | 0xFF000000;
			return true;
		}
		sy += 13;
		if (mx >= this.rightX && mx < this.rightX + this.rightW && my >= sy && my < sy + 10) {
			this.color = shade((mx - this.rightX) / this.rightW) | 0xFF000000;
			return true;
		}
		return false;
	}

	/** Light to dark of the chosen hue: white, the color, then black. */
	private int shade(float t) {
		if (t < 0.5F) {
			return Theme.hsv(this.hue, 0.85F * t * 2.0F, 1.0F - 0.05F * t * 2.0F);
		}
		return Theme.hsv(this.hue, 0.85F, 0.95F * (1.0F - (t - 0.5F) * 2.0F) + 0.0F);
	}

	// ------------------------------------------------------------------ drawing

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		if (this.dirty && this.canvasTex != null) {
			this.canvasTex.copyPixelsIn(this.px.clone());
			this.previewTex.copyPixelsIn(solid());
			this.dirty = false;
		}
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		float x = this.panelX, y = this.panelY, w = this.panelW, h = this.panelH;
		AeroPanel.draw(x, y, w, h, a);
		this.fontRendererObj.drawStringWithShadow("Skin Editor", x + 10, y + 9, Theme.accentLight);
		AeroPanel.inset(x + w - 172, y + 5, 164, 17, 5.0F, a);
		this.name.drawTextBox();

		int[] v = VIEW_RECT[view];
		float cx0 = x + 8 + 60 + 8, cw = this.rightX - 8 - cx0;
		TextUtil.drawCentered(this.fontRendererObj, VIEWS[view], cx0 + cw / 2.0F, y + 30, Theme.text);
		drawCanvas(v, mouseX, mouseY);
		drawPreview(a);
		drawColors(mouseX, mouseY);

		boolean noting = this.note != null && Minecraft.getSystemTime() < this.noteUntil;
		String hint = noting ? this.note : "Right-click picks a color. Drag the player to turn it.";
		int hw = (int) (this.width / 2.0F + w / 2.0F) - 8 - 2 * (w >= 400 ? 86 : 66) - 4 - 6 - (int) (x + 10);
		List<String> lines = this.fontRendererObj.listFormattedStringToWidth(hint, Math.max(40, hw));
		for (int i = 0; i < Math.min(2, lines.size()); i++) {
			this.fontRendererObj.drawString(lines.get(i), (int) x + 10, (int) (y + h) - (lines.size() > 1 ? 25 : 20) + i * 10,
					noting ? Theme.accentLight : Theme.textFaded);
		}
		super.drawScreen(mouseX, mouseY, partialTicks);
		GuiButton t = this.toolButtons.get(this.tool); // the tool you're using gets a blue outline
		RenderUtil.roundedOutline(t.xPosition - 1, t.yPosition - 1, t.width + 2, this.bh + 2, 5.0F, 1.5F, Theme.accent);
		if (mirror) { // and so does Mirror while it's on
			for (GuiButton b : this.buttonList) {
				if (b.id == ID_MIRROR) {
					RenderUtil.roundedOutline(b.xPosition - 1, b.yPosition - 1, b.width + 2, this.bh + 2, 5.0F, 1.5F, Theme.accent);
				}
			}
		}
	}

	private void drawCanvas(int[] v, int mouseX, int mouseY) {
		float s = this.scale, x0 = this.canvasX, y0 = this.canvasY;
		RenderUtil.roundedRect(x0 - 3, y0 - 3, v[2] * s + 6, v[3] * s + 6, 4.0F, 0xFF10151D);
		// the parts of the picture the game uses are lighter (the rest isn't on your player)
		RenderUtil.beginBatch(false);
		for (int[] r : this.rects) {
			int rx0 = Math.max(r[0], v[0]), ry0 = Math.max(r[1], v[1]);
			int rx1 = Math.min(r[0] + r[2], v[0] + v[2]), ry1 = Math.min(r[1] + r[3], v[1] + v[3]);
			if (rx1 > rx0 && ry1 > ry0) {
				RenderUtil.batchRect(x0 + (rx0 - v[0]) * s, y0 + (ry0 - v[1]) * s, x0 + (rx1 - v[0]) * s,
						y0 + (ry1 - v[1]) * s, r[6] == 1 ? 0xFF3A4352 : 0xFF2C3440);
			}
		}
		if (v[2] * v[3] <= 1024) { // a checkerboard shows the see-through spots when zoomed in
			for (int yy = 0; yy < v[3]; yy++) {
				for (int xx = 0; xx < v[2]; xx++) {
					int i = (v[1] + yy) * 64 + v[0] + xx;
					if (this.faceAt[i] >= 0 && ((xx + yy) & 1) == 0) {
						RenderUtil.batchRect(x0 + xx * s, y0 + yy * s, x0 + (xx + 1) * s, y0 + (yy + 1) * s, 0x18FFFFFF);
					}
				}
			}
		}
		RenderUtil.endBatch();

		GlStateManager.enableTexture2D();
		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		this.mc.getTextureManager().bindTexture(this.canvasLoc);
		Gui.drawScaledCustomSizeModalRect((int) x0, (int) y0, v[0], v[1], v[2], v[3], (int) (v[2] * s), (int) (v[3] * s), 64.0F, 64.0F);

		RenderUtil.beginBatch(false);
		if (s >= 6) { // thin lines between pixels when zoomed in
			for (int i = 1; i < v[2]; i++) {
				RenderUtil.batchRect(x0 + i * s, y0, x0 + i * s + 0.5F, y0 + v[3] * s, 0x30000000);
			}
			for (int i = 1; i < v[3]; i++) {
				RenderUtil.batchRect(x0, y0 + i * s, x0 + v[2] * s, y0 + i * s + 0.5F, 0x30000000);
			}
		}
		int hover = cellAt(mouseX, mouseY);
		if (hover >= 0 && this.faceAt[hover] >= 0) {
			outline(hover, v, 0xFFFFFFFF);
			int m = mirror ? mirrorOf(hover) : -1;
			if (m >= 0 && m != hover) {
				outline(m, v, 0x99FFFFFF);
			}
		}
		RenderUtil.endBatch();
	}

	private void outline(int i, int[] v, int color) {
		int xx = i % 64 - v[0], yy = i / 64 - v[1];
		if (xx < 0 || yy < 0 || xx >= v[2] || yy >= v[3]) {
			return;
		}
		float s = this.scale, x0 = this.canvasX + xx * s, y0 = this.canvasY + yy * s, t = s >= 6 ? 1.0F : 0.5F;
		RenderUtil.batchRect(x0 - t, y0 - t, x0 + s + t, y0, color);
		RenderUtil.batchRect(x0 - t, y0 + s, x0 + s + t, y0 + s + t, color);
		RenderUtil.batchRect(x0 - t, y0, x0, y0 + s, color);
		RenderUtil.batchRect(x0 + s, y0, x0 + s + t, y0 + s, color);
	}

	private void drawPreview(float a) {
		float x = this.rightX, y = this.previewY, w = this.rightW, h = this.previewH;
		AeroPanel.inset(x, y, w, h, 7.0F, a);
		if (h < 50) {
			return; // too small to see on this screen size
		}
		if (steve == null) {
			steve = new ModelPlayer(0.0F, false);
			steve.isChild = false;
			alex = new ModelPlayer(0.0F, true);
			alex.isChild = false;
		}
		long now = Minecraft.getSystemTime();
		if (!this.turning && now - this.lastTurn > 1500L) {
			this.yaw += 0.4F; // turns slowly by itself until you drag it
		}
		ModelPlayer model = this.slim ? alex : steve;
		float size = Math.min((h - 14) / 2.1F, 46.0F);
		float feetY = y + h - 7;
		GlStateManager.enableTexture2D();
		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		GlStateManager.disableCull();
		GlStateManager.enableDepth();
		GlStateManager.enableAlpha();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.pushMatrix();
		GlStateManager.translate(x + w / 2.0F, feetY - size * 1.5F, 100.0F);
		GlStateManager.scale(size, size, size);
		GlStateManager.rotate(180.0F, 1.0F, 0.0F, 0.0F);
		GlStateManager.scale(1.0F, -1.0F, 1.0F);
		RenderHelper.enableGUIStandardItemLighting();
		GlStateManager.translate(0.0F, 0.5F, 0.0F);
		GlStateManager.rotate(-10.0F, 1.0F, 0.0F, 0.0F);
		GlStateManager.rotate(this.yaw, 0.0F, 1.0F, 0.0F);
		GlStateManager.translate(0.0F, -0.5F, 0.0F);
		this.mc.getTextureManager().bindTexture(this.previewLoc);
		model.render(null, 0.0F, 0.0F, (now % 2000000L) / 50.0F, 0.0F, 0.0F, 0.0625F);
		GlStateManager.popMatrix();
		RenderHelper.disableStandardItemLighting();
		GlStateManager.disableLighting();
		GlStateManager.disableDepth();
		GlStateManager.enableCull();
	}

	private void drawColors(int mouseX, int mouseY) {
		float x = this.rightX, y = this.palY;
		RenderUtil.roundedRect(x, y, 30, 14, 4.0F, 0xFF10151D);
		RenderUtil.roundedRect(x + 1, y + 1, 28, 12, 3.0F, this.color);
		String hex = String.valueOf(Integer.toHexString(0x1000000 | (this.color & 0xFFFFFF))).substring(1).toUpperCase();
		this.fontRendererObj.drawString("#" + hex, (int) x + 35, (int) y + 3, Theme.textFaded);
		RenderUtil.beginBatch(false);
		for (int i = 0; i < PALETTE.length; i++) {
			float sx = swatchX(i), sy = swatchY(i), in = this.cell - 2;
			boolean on = (this.color & 0xFFFFFF) == PALETTE[i];
			RenderUtil.batchRect(sx - 1, sy - 1, sx + in + 1, sy + in + 1, on ? Theme.accent : 0xFF10151D);
			RenderUtil.batchRect(sx, sy, sx + in, sy + in, 0xFF000000 | PALETTE[i]);
		}
		float sy = y + 20 + 3 * (this.cell + 1) + 2;
		int n = (int) this.rightW / 2;
		for (int i = 0; i < n; i++) { // the rainbow, then light-to-dark of the chosen color
			float t0 = i / (float) n, sx = x + i * 2;
			RenderUtil.batchRect(sx, sy, sx + 2, sy + 10, Theme.hsv(t0, 0.85F, 0.95F) | 0xFF000000);
			RenderUtil.batchRect(sx, sy + 13, sx + 2, sy + 23, shade(t0) | 0xFF000000);
		}
		float hx = x + this.hue * this.rightW;
		RenderUtil.batchRect(hx - 1, sy - 1, hx + 1, sy + 11, 0xFFFFFFFF);
		RenderUtil.endBatch();
	}
}
