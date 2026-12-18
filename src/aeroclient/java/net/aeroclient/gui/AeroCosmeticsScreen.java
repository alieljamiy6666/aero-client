package net.aeroclient.gui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import net.aeroclient.cosmetics.Cape;
import net.aeroclient.cosmetics.CapePreview;
import net.aeroclient.cosmetics.Capes;
import net.aeroclient.gui.clickgui.Widgets;
import net.aeroclient.module.cosmetics.CosmeticsModule;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.Mouse;
import net.lax1dude.eaglercraft.internal.FileChooserResult;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;

/**
 * The Cosmetics menu: a rotating 3D preview of you on the left, and every
 * cape on the right. Click a cape to wear it (it's saved straight away).
 * "Load Image" lets you use your own cape picture.
 */
public class AeroCosmeticsScreen extends GuiScreen {

	private static final int ID_DONE = 1;
	private static final float CARD_W = 36.0F, CARD_H = 54.0F, GAP = 6.0F, HEADER_H = 14.0F;
	private static final String LOAD = "+load", REMOVE = "+remove";

	/** A clickable spot in the grid: a cape id, or LOAD / REMOVE. */
	private static final class Card {
		final String id;
		final float x, y, w, h;

		Card(String id, float x, float y, float w, float h) {
			this.id = id;
			this.x = x;
			this.y = y;
			this.w = w;
			this.h = h;
		}
	}

	private final GuiScreen parent;
	private final Animation.Fader appear = new Animation.Fader(250.0F);
	private final Animation.Fader shareFade = new Animation.Fader(150.0F);
	private final Animation.Fader animFade = new Animation.Fader(150.0F);
	private final List<Card> cards = new ArrayList<>();

	private float panelX, panelY, panelW, panelH;
	private float previewX, previewY, previewW, previewH;
	private float gridX, gridY, gridW, gridH;
	private float scroll, scrollTarget, maxScroll;

	private float yaw = 160.0F;
	private boolean dragging;
	private int lastMouseX;
	private long lastFrame;

	private boolean waitingForFile;
	private String status = "";
	private int statusColor;

	public AeroCosmeticsScreen(GuiScreen parent) {
		this.parent = parent;
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		this.panelW = Math.min(480, this.width - 16);
		this.panelH = Math.min(290, this.height - 40);
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH - 28) / 2.0F);
		this.previewX = this.panelX + 10;
		this.previewY = this.panelY + 28;
		this.previewW = Math.min(140, this.panelW * 0.32F);
		this.previewH = this.panelH - 28 - 34;
		this.gridX = this.previewX + this.previewW + 10;
		this.gridY = this.previewY;
		this.gridW = this.panelX + this.panelW - 10 - this.gridX;
		this.gridH = this.previewH;
		this.buttonList.add(new GuiButton(ID_DONE, this.width / 2 - 100, (int) (this.panelY + this.panelH) + 6, 200, 20,
				"Done"));
		Capes.custom(); // load a saved picture now, so the grid knows about it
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
		if (button.id == ID_DONE) {
			this.mc.displayGuiScreen(this.parent);
		}
	}

	// ---------------- input ----------------

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		super.mouseClicked(mouseX, mouseY, mouseButton);
		if (mouseButton != 0) {
			return;
		}
		if (Widgets.inside(mouseX, mouseY, this.previewX, this.previewY, this.previewW, this.previewH)) {
			this.dragging = true; // drag to turn the preview
			this.lastMouseX = mouseX;
			return;
		}
		if (isOverShare(mouseX, mouseY)) {
			CosmeticsModule.setSharing(!CosmeticsModule.sharing());
			Widgets.click(1.0F);
			return;
		}
		if (isOverAnimated(mouseX, mouseY)) {
			CosmeticsModule.setAnimatedCapes(!CosmeticsModule.animatedCapes());
			Widgets.click(1.0F);
			return;
		}
		if (mouseY < this.gridY || mouseY >= this.gridY + this.gridH) {
			return;
		}
		for (Card c : this.cards) {
			if (Widgets.inside(mouseX, mouseY, c.x, c.y, c.w, c.h)) {
				Widgets.click(1.0F);
				clicked(c.id);
				return;
			}
		}
	}

	private void clicked(String id) {
		if (LOAD.equals(id)) {
			this.waitingForFile = true;
			setStatus("Pick a 64x32 PNG cape picture...", Theme.textFaded);
			EagRuntime.displayFileChooser("image/png", "png");
		} else if (REMOVE.equals(id)) {
			if (Capes.CUSTOM.equals(CosmeticsModule.selectedId())) {
				CosmeticsModule.select(Capes.NONE);
			}
			Capes.removeCustom();
			setStatus("Removed your cape picture.", Theme.textFaded);
		} else {
			CosmeticsModule.select(id);
			CosmeticsModule.turnOn(); // picking a cape turns cosmetics on if it was off
		}
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int state) {
		super.mouseReleased(mouseX, mouseY, state);
		this.dragging = false;
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		if (wheel != 0) {
			this.scrollTarget = Math.max(0, Math.min(this.maxScroll, this.scrollTarget - Integer.signum(wheel) * 30.0F));
		}
	}

	@Override
	public void updateScreen() {
		if (this.waitingForFile && EagRuntime.fileChooserHasResult()) {
			this.waitingForFile = false;
			FileChooserResult result = EagRuntime.getFileChooserResult();
			EagRuntime.clearFileChooserResult();
			if (result == null) {
				setStatus("", 0);
				return;
			}
			String error = Capes.loadCustom(result.fileData, result.fileName);
			if (error == null) {
				CosmeticsModule.select(Capes.CUSTOM);
				setStatus("Loaded your cape!", Theme.accentLight);
			} else {
				setStatus(error, 0xFFF87171);
			}
		}
	}

	private void setStatus(String text, int color) {
		this.status = text;
		this.statusColor = color;
	}

	private float shareX() {
		return this.panelX + 10;
	}

	private float shareY() {
		return this.panelY + this.panelH - 24;
	}

	private boolean isOverShare(int mx, int my) {
		return Widgets.inside(mx, my, shareX(), shareY() - 2, 122, 14);
	}

	private float animatedX() {
		return shareX() + 130;
	}

	private boolean isOverAnimated(int mx, int my) {
		return Widgets.inside(mx, my, animatedX(), shareY() - 2, 80, 14);
	}

	// ---------------- drawing ----------------

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		long now = Minecraft.getSystemTime();
		float dt = this.lastFrame == 0L ? 0.0F : Math.min(0.1F, (now - this.lastFrame) / 1000.0F);
		this.lastFrame = now;
		if (this.dragging && Mouse.isButtonDown(0)) {
			this.yaw += (mouseX - this.lastMouseX) * 2.0F;
			this.lastMouseX = mouseX;
		} else {
			this.dragging = false;
			this.yaw += 24.0F * dt; // slowly turns by itself
		}

		float py = this.panelY + (1.0F - a) * 12.0F;
		RenderUtil.shadow(this.panelX, py + 2, this.panelW, this.panelH, 10, 12, Theme.withAlpha(0xFF000000, 0.5F * a));
		RenderUtil.roundedRect(this.panelX, py, this.panelW, this.panelH, 10, Theme.withAlpha(0xFF2B3646, a));
		RenderUtil.roundedRectGradient(this.panelX + 1, py + 1, this.panelW - 2, this.panelH - 2, 9,
				Theme.withAlpha(0xFF151B24, 0.97F * a), Theme.withAlpha(0xFF0E1218, 0.97F * a));
		TextUtil.drawCentered(this.fontRendererObj, "Cosmetics", this.width / 2.0F, py + 9, Theme.accentLight);

		Card hovered = drawGrid(mouseX, mouseY, a);
		drawPreview(mouseX, mouseY, hovered, a);
		drawFooter(mouseX, mouseY, a);
		super.drawScreen(mouseX, mouseY, partialTicks);
	}

	private void drawPreview(int mouseX, int mouseY, Card hovered, float a) {
		RenderUtil.roundedRect(this.previewX, this.previewY, this.previewW, this.previewH, 8, Theme.withAlpha(0xFF2E3A4B, a));
		RenderUtil.roundedRectGradient(this.previewX + 1, this.previewY + 1, this.previewW - 2, this.previewH - 2, 7,
				Theme.withAlpha(0xFF1B2433, a), Theme.withAlpha(0xFF0B0F15, a));
		// a soft floor shadow under the feet
		float feetY = this.previewY + this.previewH - 30;
		RenderUtil.roundedRect(this.previewX + this.previewW / 2 - 22, feetY - 3, 44, 6, 3, Theme.withAlpha(0xFF000000, 0.35F * a));

		Cape shown = CosmeticsModule.selected();
		Cape hover = hovered != null ? Capes.get(hovered.id) : null;
		if (hover != null) {
			shown = hover; // try it on while the mouse is over it
		}
		float size = Math.min((this.previewH - 46) / 2.1F, this.previewW * 0.42F);
		if (a > 0.3F) {
			CapePreview.draw(this.previewX + this.previewW / 2, feetY, size, this.yaw, shown == null ? null : shown.texture());
		}

		String name;
		String sub;
		if (hovered != null && LOAD.equals(hovered.id)) {
			name = "Load Image";
			sub = "Use your own 64x32 PNG";
		} else if (hovered != null && REMOVE.equals(hovered.id)) {
			name = "Remove";
			sub = "Delete your cape picture";
		} else if (hovered != null && Capes.NONE.equals(hovered.id)) {
			name = "No Aero Cape";
			sub = "Your normal cape shows";
		} else if (shown == null) {
			name = "No Aero Cape";
			sub = "Pick one on the right";
		} else {
			name = shown.name;
			sub = shown.group == Cape.Group.YOURS ? (shown.frameCount() > 1 ? "Your picture, animated" : "Your picture")
					: shown.group.title;
		}
		float ty = this.previewY + this.previewH - 22;
		TextUtil.drawCentered(this.fontRendererObj, TextUtil.trim(this.fontRendererObj, name, (int) this.previewW - 8),
				this.previewX + this.previewW / 2, ty, Theme.accentLight);
		TextUtil.drawCentered(this.fontRendererObj, TextUtil.trim(this.fontRendererObj, sub, (int) this.previewW - 8),
				this.previewX + this.previewW / 2, ty + 10, Theme.textFaded);
		if (Widgets.inside(mouseX, mouseY, this.previewX, this.previewY, this.previewW, this.previewH - 26)) {
			Widgets.text(this.fontRendererObj, "Drag to turn", this.previewX + 6, this.previewY + 5, Theme.textFaded, a);
		}
	}

	/** Lays out and draws every card. Returns the one under the mouse, or null. */
	private Card drawGrid(int mouseX, int mouseY, float a) {
		this.maxScroll = Math.max(0, layout() - this.gridH);
		this.scrollTarget = Math.max(0, Math.min(this.maxScroll, this.scrollTarget));
		this.scroll += (this.scrollTarget - this.scroll) * 0.35F;
		layout(); // again, with the new scroll

		boolean inGrid = mouseY >= this.gridY && mouseY < this.gridY + this.gridH;
		Card hovered = null;
		String selected = CosmeticsModule.selectedId();
		RenderUtil.pushClip(this.gridX - 2, this.gridY, this.gridX + this.gridW + 2, this.gridY + this.gridH);
		for (Card c : this.cards) {
			if (c.id.startsWith("#")) { // a group title
				Widgets.text(this.fontRendererObj, c.id.substring(1), c.x, c.y + 2, Theme.textFaded, a);
				continue;
			}
			if (c.y + c.h < this.gridY || c.y > this.gridY + this.gridH) {
				continue;
			}
			boolean over = inGrid && Widgets.inside(mouseX, mouseY, c.x, c.y, c.w, c.h);
			if (over) {
				hovered = c;
			}
			boolean isSelected = c.id.equals(selected);
			int edge = isSelected ? Theme.accent : (over ? Theme.mix(0xFF2E3A4B, Theme.accent, 0.5F) : 0xFF2E3A4B);
			RenderUtil.roundedRect(c.x, c.y, c.w, c.h, 5, Theme.withAlpha(edge, a));
			RenderUtil.roundedRect(c.x + 1.5F, c.y + 1.5F, c.w - 3, c.h - 3, 4,
					Theme.withAlpha(over ? 0xFF1E2836 : 0xFF111722, a));
			Cape cape = Capes.get(c.id);
			ResourceLocation art = cape == null ? null : cape.texture();
			if (art != null) {
				drawCapeArt(art, c.x + 3, c.y + 3, c.w - 6, c.h - 6);
			} else if (Capes.NONE.equals(c.id)) {
				TextUtil.drawCentered(this.fontRendererObj, "None", c.x + c.w / 2, c.y + c.h / 2 - 4, Theme.textFaded);
			} else if (LOAD.equals(c.id)) {
				TextUtil.drawCentered(this.fontRendererObj, "+", c.x + c.w / 2, c.y + c.h / 2 - 9, Theme.accentLight);
				TextUtil.drawCentered(this.fontRendererObj, "Load", c.x + c.w / 2, c.y + c.h / 2 + 2, Theme.text);
			} else if (REMOVE.equals(c.id)) {
				TextUtil.drawCentered(this.fontRendererObj, "x", c.x + c.w / 2, c.y + c.h / 2 - 9, 0xFFF87171);
				TextUtil.drawCentered(this.fontRendererObj, "Del", c.x + c.w / 2, c.y + c.h / 2 + 2, Theme.text);
			}
			if (isSelected) {
				RenderUtil.roundedRect(c.x + c.w - 9, c.y - 2, 11, 11, 5.5F, Theme.withAlpha(Theme.accent, a));
				TextUtil.drawCentered(this.fontRendererObj, "✓".equals("") ? "" : "", c.x + c.w - 3.5F, c.y, 0xFFFFFFFF);
				net.aeroclient.gui.clickgui.PixelIcons.CHECK.drawCentered(c.x + c.w - 3.5F, c.y + 3.5F, 0.75F, 0xFFFFFFFF);
			}
		}
		RenderUtil.popClip();
		if (hovered != null) {
			Widgets.handCursor();
		}
		return hovered;
	}

	/** Places every card for the current scroll; returns the total height. */
	private float layout() {
		this.cards.clear();
		int columns = Math.max(1, (int) ((this.gridW + GAP) / (CARD_W + GAP)));
		float y = this.gridY - this.scroll;
		y = addGroup(Cape.Group.AERO, true, columns, y);
		y = addGroup(Cape.Group.YC, false, columns, y + 4);
		y = addGroup(Cape.Group.YOURS, false, columns, y + 4);
		return y + this.scroll - this.gridY;
	}

	private float addGroup(Cape.Group group, boolean withNone, int columns, float y) {
		this.cards.add(new Card("#" + group.title, this.gridX, y, this.gridW, HEADER_H));
		y += HEADER_H;
		List<String> ids = new ArrayList<>();
		if (withNone) {
			ids.add(Capes.NONE);
		}
		if (group == Cape.Group.YOURS) {
			if (Capes.custom() != null) {
				ids.add(Capes.CUSTOM);
			}
			ids.add(LOAD);
			if (Capes.custom() != null) {
				ids.add(REMOVE);
			}
		} else {
			for (Cape c : Capes.builtIn()) {
				if (c.group == group) {
					ids.add(c.id);
				}
			}
		}
		for (int i = 0; i < ids.size(); i++) {
			float x = this.gridX + (i % columns) * (CARD_W + GAP);
			float cy = y + (i / columns) * (CARD_H + GAP);
			this.cards.add(new Card(ids.get(i), x, cy, CARD_W, CARD_H));
		}
		int rows = (ids.size() + columns - 1) / columns;
		return y + rows * (CARD_H + GAP);
	}

	/** Draws the outside of a cape (the 10x16 part people see on your back), sharp like pixel art. */
	private static void drawCapeArt(ResourceLocation texture, float x, float y, float w, float h) {
		float artW = Math.min(w, h * 10.0F / 16.0F), artH = artW * 16.0F / 10.0F;
		float ax = x + (w - artW) / 2, ay = y + (h - artH) / 2;
		Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
		GlStateManager.enableTexture2D();
		GlStateManager.enableBlend();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		Tessellator t = Tessellator.getInstance();
		WorldRenderer wr = t.getWorldRenderer();
		float u0 = 1 / 32.0F, v0 = 1 / 32.0F, u1 = 11 / 32.0F, v1 = 17 / 32.0F; // capes are 32x32 textures
		wr.begin(7, DefaultVertexFormats.POSITION_TEX);
		wr.pos(ax, ay + artH, 0.0D).tex(u0, v1).endVertex();
		wr.pos(ax + artW, ay + artH, 0.0D).tex(u1, v1).endVertex();
		wr.pos(ax + artW, ay, 0.0D).tex(u1, v0).endVertex();
		wr.pos(ax, ay, 0.0D).tex(u0, v0).endVertex();
		t.draw();
	}

	private void drawFooter(int mouseX, int mouseY, float a) {
		boolean on = CosmeticsModule.sharing();
		float f = this.shareFade.update(on);
		boolean over = isOverShare(mouseX, mouseY);
		Widgets.drawSwitch(shareX(), shareY(), f, over ? 1.0F : 0.0F, a);
		Widgets.text(this.fontRendererObj, "Share with server", shareX() + 26, shareY() + 1, Theme.text, a);
		boolean overAnim = isOverAnimated(mouseX, mouseY);
		Widgets.drawSwitch(animatedX(), shareY(), this.animFade.update(CosmeticsModule.animatedCapes()),
				overAnim ? 1.0F : 0.0F, a);
		Widgets.text(this.fontRendererObj, "Animated", animatedX() + 26, shareY() + 1, Theme.text, a);
		if (overAnim) {
			Widgets.handCursor();
		}
		if (over) {
			Widgets.handCursor();
			Widgets.tooltip(this.fontRendererObj,
					"On servers that support Aero cape sharing, other Aero players see your cape and you see theirs. "
							+ "Only built-in capes are shared. Off by default.",
					mouseX, mouseY, this.width, this.height, false, a);
		}
		if (!this.status.isEmpty()) {
			String s = TextUtil.trim(this.fontRendererObj, this.status, (int) (this.panelW - 230));
			this.fontRendererObj.drawString(s, this.panelX + this.panelW - 10 - this.fontRendererObj.getStringWidth(s),
					shareY() + 1, this.statusColor, false);
		} else {
			String hint = "Only you see your cape unless sharing is on";
			hint = TextUtil.trim(this.fontRendererObj, hint, (int) (this.panelW - 230));
			this.fontRendererObj.drawString(hint, this.panelX + this.panelW - 10 - this.fontRendererObj.getStringWidth(hint),
					shareY() + 1, Theme.textFaded, false);
		}
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false; // so you can watch your cape in third person behind the menu
	}
}
