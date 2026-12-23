package net.aeroclient.gui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import net.aeroclient.AeroClient;
import net.aeroclient.config.ConfigManager;
import net.aeroclient.gui.clickgui.ClickGuiScreen;
import net.aeroclient.gui.clickgui.Widgets;
import net.aeroclient.hud.HudModule;
import net.aeroclient.module.Module;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.Keyboard;
import net.lax1dude.eaglercraft.Mouse;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;

/**
 * The HUD editor: every HUD module that's turned on can be dragged anywhere
 * on the screen and resized.
 *
 * <ul>
 * <li>Drag an element to move it. It snaps to the screen edges, the center
 * lines and other elements, with a guide line showing what it snapped to.
 * Hold Shift (or turn Snapping off) to place it freely.</li>
 * <li>Scroll over an element, or drag its corner handle, to resize it.</li>
 * <li>Right-click an element to open its settings. Arrow keys nudge the
 * selected element by one step.</li>
 * <li>"Reset Layout" puts every element back where it started (it asks first).</li>
 * </ul>
 *
 * Positions are saved as a corner or edge to stick to plus a fraction of the
 * screen size, so the layout still fits after the window is resized.
 */
public class HudEditorScreen extends GuiScreen implements net.aeroclient.gui.clickgui.PanelHost {

	/** Snap elements while dragging (saved with the client settings). */
	public static boolean snapping = true;

	private static final float SNAP_DISTANCE = 4.0F; // how close (in GUI units) before something snaps
	private static final float EDGE_GAP = 2.0F; // elements snap this far from the screen edges
	private static final float HANDLE = 7.0F; // size of the resize handle
	private static final long CONFIRM_MS = 3000L;
	private static final long SCALE_LABEL_MS = 900L;
	private static final int BTN_RESET = 0, BTN_SNAP = 1, BTN_DONE = 2, BUTTONS = 3;
	private static final String HINT_1 = "Drag to move  -  Scroll or drag the corner to resize";
	private static final String HINT_2 = "Click one to design it  -  Hold Shift to move freely";
	private static final long TOOLTIP_DELAY_MS = 450L;

	private final GuiScreen parent;
	private final List<HudModule> elements = new ArrayList<>();
	private final List<Animation.Fader> elementHover = new ArrayList<>();
	private final Animation.Fader appear = new Animation.Fader(200.0F);
	private final Animation.Fader toolbar = new Animation.Fader(160.0F);
	private final Animation.Fader[] buttonHover = new Animation.Fader[BUTTONS];
	private final float[] buttonX = new float[BUTTONS], buttonW = new float[BUTTONS];
	private float buttonY;

	private HudModule dragging, resizing, selected;
	private float grabX, grabY; // where inside the element the mouse grabbed it
	private float resizeLeft, resizeTop, resizeStartScale, resizeStartDistance;
	private float guideX = Float.NaN, guideY = Float.NaN; // snap lines to draw while dragging
	private long resetArmedAt = -1L;
	private HudModule scaleLabelFor;
	private long scaleLabelAt;

	/** The layout when the editor opened, to tell whether anything changed. */
	private final String layoutAtStart = layoutSnapshot();

	// the HUD Design Studio: the picked element's settings and designer, in a panel on the side
	private final net.aeroclient.gui.clickgui.SettingsPanel studio = new net.aeroclient.gui.clickgui.SettingsPanel(this);
	private final Animation.Fader studioCloseHover = new Animation.Fader(120.0F);
	private float studioX, studioY, studioW, studioH;
	private boolean studioLeft = false; // on the left when the picked element is on the right
	private boolean panelDragging = false;
	private net.minecraft.client.gui.GuiTextField studioSearch;
	private HudModule pressedOn; // a click (not a drag) on an element opens the studio for it
	private float pressX, pressY;
	private long lastFrame = -1L;
	private float frameSeconds = 0.0F;
	private Object tipKey, tipKeyThisFrame;
	private String tipText, tipTextThisFrame;
	private long tipSince;

	public HudEditorScreen(GuiScreen parent) {
		this.parent = parent;
		for (int i = 0; i < BUTTONS; i++) {
			this.buttonHover[i] = new Animation.Fader(120.0F);
		}
	}

	// ---------------- setup ----------------

	@Override
	public void initGui() {
		this.elements.clear();
		this.elementHover.clear();
		for (Module m : AeroClient.MODULES.getModules()) {
			if (m instanceof HudModule && m.isEnabled()) {
				this.elements.add((HudModule) m);
				this.elementHover.add(new Animation.Fader(120.0F));
			}
		}
		if (this.selected != null && !this.elements.contains(this.selected)) {
			this.selected = null;
		}

		// toolbar: three pill buttons in a row, just under the middle of the screen
		this.buttonW[BTN_RESET] = Math.max(this.fontRendererObj.getStringWidth("Reset Layout"),
				this.fontRendererObj.getStringWidth("Click again to reset")) + 20;
		this.buttonW[BTN_SNAP] = this.fontRendererObj.getStringWidth("Snapping: Off") + 20;
		this.buttonW[BTN_DONE] = Math.max(60, this.fontRendererObj.getStringWidth("Done") + 20);
		float total = this.buttonW[0] + this.buttonW[1] + this.buttonW[2] + 12;
		float x = (this.width - total) / 2.0F;
		for (int i = 0; i < BUTTONS; i++) {
			this.buttonX[i] = Math.round(x);
			x += this.buttonW[i] + 6;
		}
		this.buttonY = Math.round(this.height / 2.0F + 10);
		this.studio.setGeneralTabName("Settings");
		this.studio.setShowHeader(false); // the studio draws its own title
		this.studio.setTopInset(54.0F);
		placeStudio();
	}

	// ---------------- HUD Design Studio ----------------

	/** Puts the studio on the right, or on the left when the picked element is on the right. */
	private void placeStudio() {
		this.studioW = Math.min(220.0F, Math.max(160.0F, this.width * 0.38F));
		this.studioH = this.height - 16;
		this.studioY = 8;
		if (this.selected != null) {
			float ex = this.selected.getX(this.width), ew = this.selected.getWidth();
			this.studioLeft = ex + ew / 2.0F > this.width / 2.0F;
		}
		this.studioX = this.studioLeft ? 8.0F : this.width - 8.0F - this.studioW;
		this.studio.setBounds(this.studioX, this.studioY, this.studioW, this.studioH);
		float sw = Math.min(100.0F, this.studioW - 60.0F);
		String text = this.studioSearch == null ? "" : this.studioSearch.getText();
		boolean focused = this.studioSearch != null && this.studioSearch.isFocused();
		this.studioSearch = new net.minecraft.client.gui.GuiTextField(7, this.fontRendererObj,
				(int) (this.studioX + this.studioW - 10 - sw + 16), (int) (this.studioY + 10), (int) sw - 20, 10);
		this.studioSearch.setEnableBackgroundDrawing(false);
		this.studioSearch.setMaxStringLength(24);
		this.studioSearch.setText(text);
		this.studioSearch.setFocused(focused);
	}

	private float searchBoxX() {
		return this.studioX + this.studioW - 10 - Math.min(100.0F, this.studioW - 60.0F);
	}

	/** Opens the studio for one element. */
	private void openStudio(HudModule e) {
		this.selected = e;
		placeStudio();
		if (!this.studio.isOpen() || this.studio.getModule() != e) {
			if (this.studio.getModule() != e) { // a new element: start without a search
				this.studioSearch.setText("");
				this.studio.setFilter("");
			}
			this.studio.open(e);
		}
	}

	private boolean overStudio(float mx, float my) {
		return this.studio.isOpen() && Widgets.inside(mx, my, this.studioX, this.studioY, this.studioW, this.studioH);
	}

	private float studioCloseX() {
		return this.studioX + 14;
	}

	private float studioCloseY() {
		return this.studioY + 13;
	}

	private boolean overStudioClose(float mx, float my) {
		float dx = mx - studioCloseX(), dy = my - studioCloseY();
		return this.studio.isOpen() && dx * dx + dy * dy <= 8.0F * 8.0F;
	}

	private boolean overStudioSearch(float mx, float my) {
		return this.studio.isOpen() && Widgets.inside(mx, my, searchBoxX(), this.studioY + 6, this.studioX + this.studioW - 10 - searchBoxX(), 15);
	}

	/**
	 * The HUD Design Studio, like OneClient's: close and search along the top,
	 * the title and the element's name, then the Settings and Designer tabs
	 * (drawn by the settings panel, which fills the whole side).
	 */
	private void drawStudio(float mx, float my, float a) {
		if (!this.studio.isShowing()) {
			return;
		}
		this.studio.draw(this.fontRendererObj, mx, my, a); // the panel, its tabs and settings
		float p = this.studio.getProgress() * a;
		float x = this.studio.getDrawX(), y = this.studioY, w = this.studioW;
		// close
		boolean over = overStudioClose(mx, my);
		float ch = this.studioCloseHover.update(over);
		if (over) {
			Widgets.handCursor();
			offerTooltip("studioClose", "Close the studio");
		}
		if (ch > 0.01F) {
			RenderUtil.circle(x + 14, y + 13, 8.0F, Widgets.fade(0x1FFFFFFF, ch * p));
		}
		net.aeroclient.gui.clickgui.PixelIcons.CLOSE.drawCentered(x + 14, y + 13, 1.0F,
				Widgets.fade(Theme.mix(0xFF8B95A5, 0xFFFFFFFF, ch), p));
		// search
		float sx = searchBoxX() - (this.studioX - x), sw = x + w - 10 - sx;
		boolean focused = this.studioSearch.isFocused();
		boolean overSearch = overStudioSearch(mx, my);
		if (overSearch) {
			Widgets.textCursor();
		}
		RenderUtil.roundedRect(sx, y + 6, sw, 15, 7.0F,
				Widgets.fade(focused ? Theme.accent : (overSearch ? 0xFF3D4A5E : 0xFF2B3646), p));
		RenderUtil.roundedRect(sx + 1, y + 7, sw - 2, 13, 6.0F, Widgets.fade(0xFF0C1117, p));
		net.aeroclient.gui.clickgui.PixelIcons.SEARCH.draw(sx + 5, y + 10, 1.0F, Widgets.fade(Theme.textFaded, p));
		if (this.studioSearch.getText().isEmpty() && !focused) {
			Widgets.text(this.fontRendererObj, "Search...", sx + 16, y + 10, 0xFF5B6575, p);
		}
		this.studioSearch.xPosition = (int) (sx + 16);
		this.studioSearch.setTextColor(Widgets.fade(0xFFE5E7EB, p));
		if (p > 0.05F) {
			this.studioSearch.drawTextBox();
		}
		// title: a grip, "HUD Design Studio", and which element
		for (int k = 0; k < 3; k++) {
			RenderUtil.rect(x + 11, y + 29 + k * 3, x + 12, y + 30 + k * 3, Widgets.fade(0xFF5B6575, p));
			RenderUtil.rect(x + 14, y + 29 + k * 3, x + 15, y + 30 + k * 3, Widgets.fade(0xFF5B6575, p));
		}
		Widgets.text(this.fontRendererObj, "HUD Design Studio", x + 20, y + 28, 0xFFFFFFFF, p);
		Module m = this.studio.getModule();
		if (m != null) {
			Widgets.text(this.fontRendererObj, net.aeroclient.util.TextUtil.trim(this.fontRendererObj,
					m.getName() + " / Aero Client", (int) w - 30), x + 20, y + 39, Theme.textFaded, p);
		}
	}

	// ---------------- the little toolbar under the picked element ----------------

	private static final int TOOL_STUDIO = 0, TOOL_HIDE = 1, TOOL_LOCK = 2, TOOL_REMOVE = 3, TOOLS = 4;
	private static final String[] TOOL_TIPS = { "Settings (HUD Design Studio)", "Hide it (turn it off)",
			"Lock its position", "Remove it from the HUD" };
	private final Animation.Fader[] toolHover = { new Animation.Fader(120.0F), new Animation.Fader(120.0F),
			new Animation.Fader(120.0F), new Animation.Fader(120.0F) };

	private float toolsX(HudModule e) {
		float w = TOOLS * 13 + 2;
		float x = e.getX(this.width) + e.getWidth() / 2.0F - w / 2.0F;
		return Math.max(2, Math.min(this.width - w - 2, x));
	}

	private float toolsY(HudModule e) {
		float y = e.getY(this.height) + e.getHeight() + 3;
		if (y + 13 > this.height - 2) {
			y = e.getY(this.height) - 16; // no room below: above it
		}
		return y;
	}

	private int toolAt(float mx, float my) {
		HudModule e = this.selected;
		if (e == null || this.dragging != null || this.resizing != null) {
			return -1;
		}
		float x = toolsX(e), y = toolsY(e);
		for (int i = 0; i < TOOLS; i++) {
			if (Widgets.inside(mx, my, x + 1 + i * 13, y, 13, 13)) {
				return i;
			}
		}
		return -1;
	}

	private void drawTools(float mx, float my, float a) {
		HudModule e = this.selected;
		if (e == null || this.dragging != null || this.resizing != null) {
			return;
		}
		float x = toolsX(e), y = toolsY(e);
		RenderUtil.roundedRect(x, y, TOOLS * 13 + 2, 13, 4.0F, Widgets.fade(0xE6101722, a));
		int over = toolAt(mx, my);
		for (int i = 0; i < TOOLS; i++) {
			float h = this.toolHover[i].update(i == over);
			float cx = x + 1 + i * 13 + 6.5F, cy = y + 6.5F;
			if (h > 0.01F) {
				RenderUtil.roundedRect(cx - 6, cy - 6, 12, 12, 3.0F, Widgets.fade(i == TOOL_REMOVE ? Theme.danger : Theme.accent, 0.3F * h * a));
			}
			net.aeroclient.gui.clickgui.PixelIcons.Icon icon = i == TOOL_STUDIO ? net.aeroclient.gui.clickgui.PixelIcons.GEAR
					: i == TOOL_HIDE ? (e.isEnabled() ? net.aeroclient.gui.clickgui.PixelIcons.RENDER : net.aeroclient.gui.clickgui.PixelIcons.EYE_OFF)
					: i == TOOL_LOCK ? (e.isLocked() ? net.aeroclient.gui.clickgui.PixelIcons.LOCK : net.aeroclient.gui.clickgui.PixelIcons.UNLOCK)
					: net.aeroclient.gui.clickgui.PixelIcons.TRASH;
			int c = i == TOOL_LOCK && e.isLocked() ? Theme.accentLight : Theme.mix(0xFFB8C2D0, 0xFFFFFFFF, h);
			icon.drawCentered(cx, cy, 1.0F, Widgets.fade(c, a));
			if (i == over) {
				Widgets.handCursor();
				String tip = i == TOOL_HIDE && !e.isEnabled() ? "Show it again (turn it on)"
						: i == TOOL_LOCK && e.isLocked() ? "Unlock its position" : TOOL_TIPS[i];
				offerTooltip("tool" + i, tip);
			}
		}
	}

	private void toolPressed(int i) {
		HudModule e = this.selected;
		if (e == null) {
			return;
		}
		Widgets.click(1.0F);
		switch (i) {
		case TOOL_STUDIO:
			if (this.studio.isOpen() && this.studio.getModule() == e) {
				this.studio.close();
			} else {
				openStudio(e);
			}
			break;
		case TOOL_HIDE:
			e.toggle(); // stays in the editor (faded) so it can be turned back on
			break;
		case TOOL_LOCK:
			for (net.aeroclient.module.setting.Setting<?> st : e.getSettings()) {
				if (st.getName().equals("Lock Position") && st instanceof net.aeroclient.module.setting.BooleanSetting) {
					((net.aeroclient.module.setting.BooleanSetting) st).set(Boolean.valueOf(!e.isLocked()));
				}
			}
			ConfigManager.markDirty();
			break;
		default: // remove: off, and out of the editor
			if (e.isEnabled()) {
				e.toggle();
			}
			if (this.studio.getModule() == e) {
				this.studio.close();
			}
			this.selected = null;
			int k = this.elements.indexOf(e);
			if (k >= 0) {
				this.elements.remove(k);
				this.elementHover.remove(k);
			}
			net.aeroclient.toast.Toasts.info(e.getName() + " removed", "Turn it back on in the Mods menu (" + net.aeroclient.gui.clickgui.ClickGuiScreen.menuKeyName() + ").");
			break;
		}
	}

	@Override
	public boolean isClosing() {
		return false;
	}

	@Override
	public float smoothing(float speed) {
		if (!Animation.enabled) {
			return 1.0F;
		}
		return 1.0F - (float) Math.exp(-speed * this.frameSeconds);
	}

	@Override
	public void offerTooltip(Object key, String text) {
		this.tipKeyThisFrame = key;
		this.tipTextThisFrame = text;
	}

	/** The studio's back button: closes it. */
	@Override
	public void goBack() {
		this.studio.close();
	}

	private void drawTooltip(float mx, float my, float a, long now) {
		if (this.tipKeyThisFrame != this.tipKey) {
			this.tipKey = this.tipKeyThisFrame;
			this.tipSince = now;
		}
		this.tipText = this.tipTextThisFrame;
		if (this.tipKey == null || this.tipText == null) {
			return;
		}
		long shown = now - this.tipSince - TOOLTIP_DELAY_MS;
		if (shown > 0) {
			Widgets.tooltip(this.fontRendererObj, this.tipText, (int) mx, (int) my, this.width, this.height, false,
					Animation.easeOut(shown / 120.0F) * a);
		}
	}

	private boolean isResetArmed() {
		return this.resetArmedAt >= 0L && Minecraft.getSystemTime() - this.resetArmedAt < CONFIRM_MS;
	}

	private String buttonLabel(int i) {
		switch (i) {
		case BTN_RESET:
			return isResetArmed() ? "Click again to reset" : "Reset Layout";
		case BTN_SNAP:
			return snapping ? "Snapping: On" : "Snapping: Off";
		default:
			return "Done";
		}
	}

	private boolean isToolbarUsable() {
		return this.dragging == null && this.resizing == null && this.toolbar.get() > 0.5F;
	}

	private int buttonAt(float mx, float my) {
		if (!isToolbarUsable()) {
			return -1;
		}
		for (int i = 0; i < BUTTONS; i++) {
			if (Widgets.inside(mx, my, this.buttonX[i], this.buttonY, this.buttonW[i], 18)) {
				return i;
			}
		}
		return -1;
	}

	// ---------------- finding elements under the mouse ----------------

	private boolean isOver(HudModule e, float mx, float my) {
		float x = e.getX(this.width), y = e.getY(this.height);
		return Widgets.inside(mx, my, x, y, e.getWidth(), e.getHeight());
	}

	private boolean isOverHandle(HudModule e, float mx, float my) {
		float right = e.getX(this.width) + e.getWidth(), bottom = e.getY(this.height) + e.getHeight();
		return Widgets.inside(mx, my, right - HANDLE, bottom - HANDLE, HANDLE + 2, HANDLE + 2);
	}

	/** The top-most element under the mouse (later ones are drawn on top), or null. */
	private HudModule elementAt(float mx, float my) {
		for (int i = this.elements.size() - 1; i >= 0; i--) {
			if (isOver(this.elements.get(i), mx, my)) {
				return this.elements.get(i);
			}
		}
		return null;
	}

	// ---------------- drawing ----------------

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		long now = Minecraft.getSystemTime();
		this.frameSeconds = this.lastFrame < 0L ? 0.0F : Math.min(0.1F, (now - this.lastFrame) / 1000.0F);
		this.lastFrame = now;
		this.tipKeyThisFrame = null;
		this.tipTextThisFrame = null;
		net.aeroclient.hud.HudLayout.nextFrame(this.width, this.height);
		float a = this.appear.update(true);
		if (this.mc.world == null) {
			AeroMenuBackground.drawForScreen(this.mc, this.width, this.height);
		} else {
			RenderUtil.rect(0, 0, this.width, this.height, Widgets.fade(0x66000000, a));
		}
		float px = pixel();
		float cx = this.width / 2.0F, cy = this.height / 2.0F;
		RenderUtil.rect(cx - px / 2, 0, cx + px / 2, this.height, Widgets.fade(0x1FFFFFFF, a));
		RenderUtil.rect(0, cy - px / 2, this.width, cy + px / 2, Widgets.fade(0x1FFFFFFF, a));

		boolean inStudio = overStudio(mouseX, mouseY);
		boolean onTools = toolAt(mouseX, mouseY) >= 0;
		HudModule active = this.dragging != null ? this.dragging
				: (this.resizing != null ? this.resizing : inStudio || onTools ? null : elementAt(mouseX, mouseY));
		boolean overHandle = false;
		for (int i = 0; i < this.elements.size(); i++) {
			HudModule e = this.elements.get(i);
			boolean lit = e == active || e == this.selected;
			float h = this.elementHover.get(i).update(lit);
			float x = snap(e.getX(this.width)), y = snap(e.getY(this.height)), w = e.getWidth(), eh = e.getHeight();
			if (h > 0.01F) {
				RenderUtil.rect(x, y, x + w, y + eh, Widgets.fade(Theme.accent, 0.12F * h * a));
			}
			e.render(this.width, this.height, true);
			if (!e.isEnabled()) { // hidden with the eye: faded, so it can be shown again
				RenderUtil.rect(x, y, x + w, y + eh, Widgets.fade(0xAA0A0E14, a));
			}
			outline(x, y, w, eh, px, Widgets.fade(Theme.mix(0x55FFFFFF, Theme.accent, h), a));
			if (h > 0.01F && !e.isLocked()) { // resize handle in the bottom-right corner
				RenderUtil.roundedRect(x + w - HANDLE + 1, y + eh - HANDLE + 1, HANDLE, HANDLE, 2.0F,
						Widgets.fade(Theme.accent, h * a));
				RenderUtil.roundedRect(x + w - HANDLE + 3, y + eh - HANDLE + 3, HANDLE - 4, HANDLE - 4, 1.0F,
						Widgets.fade(0xFFFFFFFF, h * a));
			}
			if (e == active && this.dragging == null && !e.isLocked() && isOverHandle(e, mouseX, mouseY)) {
				overHandle = true;
			}
		}

		// snap guides
		if (this.dragging != null) {
			if (!Float.isNaN(this.guideX)) {
				RenderUtil.rect(this.guideX - px / 2, 0, this.guideX + px / 2, this.height, Widgets.fade(Theme.accent, a));
			}
			if (!Float.isNaN(this.guideY)) {
				RenderUtil.rect(0, this.guideY - px / 2, this.width, this.guideY + px / 2, Widgets.fade(Theme.accent, a));
			}
		}

		// name and size of the element being worked on
		HudModule labelFor = active != null ? active : this.selected;
		if (labelFor == null && this.scaleLabelFor != null
				&& Minecraft.getSystemTime() - this.scaleLabelAt < SCALE_LABEL_MS) {
			labelFor = this.scaleLabelFor;
		}
		if (labelFor != null) {
			drawLabel(labelFor, a);
		}

		// toolbar and hints (they get out of the way while you drag)
		float t = this.toolbar.update(this.dragging == null && this.resizing == null) * a;
		drawToolbar(mouseX, mouseY, t);
		// in front of the HUD's item pictures (they're drawn a little toward the camera)
		net.lax1dude.eaglercraft.opengl.GlStateManager.pushMatrix();
		net.lax1dude.eaglercraft.opengl.GlStateManager.translate(0.0F, 0.0F, 400.0F);
		drawTools(mouseX, mouseY, a);
		drawStudio(mouseX, mouseY, a);
		drawTooltip(mouseX, mouseY, a, now);
		net.lax1dude.eaglercraft.opengl.GlStateManager.popMatrix();

		if (active != null || overHandle || (!inStudio && buttonAt(mouseX, mouseY) >= 0)) {
			Widgets.handCursor();
		}
	}

	/** One screen pixel, in GUI units, so lines are exactly one pixel thick. */
	private float pixel() {
		return this.width / (float) Math.max(1, this.mc.displayWidth);
	}

	private float snap(float v) {
		float p = pixel();
		return Math.round(v / p) * p;
	}

	private static void outline(float x, float y, float w, float h, float t, int color) {
		RenderUtil.beginBatch(false);
		RenderUtil.batchRect(x, y, x + w, y + t, color);
		RenderUtil.batchRect(x, y + h - t, x + w, y + h, color);
		RenderUtil.batchRect(x, y + t, x + t, y + h - t, color);
		RenderUtil.batchRect(x + w - t, y + t, x + w, y + h - t, color);
		RenderUtil.endBatch();
	}

	private void drawLabel(HudModule e, float a) {
		String text = e.getName() + "  " + Math.round(e.getWidth()) + " x " + Math.round(e.getHeight()) + "  "
				+ Math.round(e.getScale() * 100.0F) + "%" + (e.isLocked() ? "  (locked)" : "");
		float tw = this.fontRendererObj.getStringWidth(text) + 10;
		float x = e.getX(this.width) + (e.getWidth() - tw) / 2.0F, y = e.getY(this.height) - 15;
		if (y < 2) {
			y = e.getY(this.height) + e.getHeight() + 3; // no room above: show it underneath
		}
		x = Math.max(2, Math.min(x, this.width - tw - 2));
		RenderUtil.pill(x, y, tw, 12, Widgets.fade(Theme.accent, a));
		RenderUtil.pill(x + 1, y + 1, tw - 2, 10, Widgets.fade(0xF20E1218, a));
		Widgets.text(this.fontRendererObj, text, x + 5, y + 2, Theme.text, a);
	}

	private void drawToolbar(int mouseX, int mouseY, float t) {
		if (t <= 0.01F) {
			return;
		}
		float cx = this.width / 2.0F;
		// a dark card behind the hints and buttons, so they're easy to read over any background
		float cardW = Math.min(this.width - 8, Math.max(this.fontRendererObj.getStringWidth(HINT_1),
				this.buttonW[0] + this.buttonW[1] + this.buttonW[2] + 12) + 24);
		RenderUtil.shadow(cx - cardW / 2.0F, this.buttonY - 42, cardW, 68, 10.0F, 10.0F, Widgets.fade(0x99000000, t));
		RenderUtil.roundedRect(cx - cardW / 2.0F, this.buttonY - 42, cardW, 68, 10.0F, Widgets.fade(0xD90C1016, t));
		if (this.elements.isEmpty()) {
			Widgets.textCentered(this.fontRendererObj, "No HUD modules are on yet.", cx, this.buttonY - 34,
					Theme.text, t);
			Widgets.textCentered(this.fontRendererObj,
					TextUtil.trim(this.fontRendererObj, "Turn one on in the " + net.aeroclient.gui.clickgui.ClickGuiScreen.menuKeyName() + " menu, then come back.",
							this.width - 16),
					cx, this.buttonY - 22, Theme.textFaded, t);
		} else {
			Widgets.textCentered(this.fontRendererObj, TextUtil.trim(this.fontRendererObj, HINT_1, this.width - 16),
					cx, this.buttonY - 34, Theme.text, t);
			Widgets.textCentered(this.fontRendererObj, TextUtil.trim(this.fontRendererObj, HINT_2, this.width - 16),
					cx, this.buttonY - 22, Theme.textFaded, t);
		}

		int hovered = buttonAt(mouseX, mouseY);
		for (int i = 0; i < BUTTONS; i++) {
			float h = this.buttonHover[i].update(i == hovered);
			boolean armed = i == BTN_RESET && isResetArmed();
			boolean on = i == BTN_SNAP && snapping;
			int edge = armed ? Theme.danger : Theme.mix(0xFF2E3A4B, Theme.accent, i == BTN_DONE ? 0.6F + 0.4F * h : h);
			int fill = armed ? 0xFF3A1518 : Theme.mix(0xFF121820, 0xFF1C2532, h);
			float x = this.buttonX[i], y = this.buttonY, w = this.buttonW[i];
			RenderUtil.shadow(x, y + 1, w, 18, 9.0F, 5.0F, Widgets.fade(0x88000000, t));
			RenderUtil.pill(x, y, w, 18, Widgets.fade(edge, t));
			RenderUtil.pill(x + 1, y + 1, w - 2, 16, Widgets.fade(fill, t));
			int color = armed ? 0xFFFECACA : (on ? Theme.accentLight : Theme.mix(Theme.text, 0xFFFFFFFF, h));
			Widgets.textCentered(this.fontRendererObj, buttonLabel(i), x + w / 2.0F, y + 5, color, t);
		}
	}

	// ---------------- snapping ----------------

	/** Moves x onto a nearby edge, center line or other element, if one is close enough. */
	private float snapX(HudModule e, float x) {
		float w = e.getWidth();
		this.guideX = Float.NaN;
		float[] best = { SNAP_DISTANCE, x };
		trySnapX(best, x, w, EDGE_GAP);
		trySnapX(best, x, w, this.width / 2.0F);
		trySnapX(best, x, w, this.width - EDGE_GAP);
		for (HudModule other : this.elements) {
			if (other != e) {
				float ox = other.getX(this.width), ow = other.getWidth();
				trySnapX(best, x, w, ox);
				trySnapX(best, x, w, ox + ow / 2.0F);
				trySnapX(best, x, w, ox + ow);
			}
		}
		return best[1];
	}

	private float snapY(HudModule e, float y) {
		float h = e.getHeight();
		this.guideY = Float.NaN;
		float[] best = { SNAP_DISTANCE, y };
		trySnapY(best, y, h, EDGE_GAP);
		trySnapY(best, y, h, this.height / 2.0F);
		trySnapY(best, y, h, this.height - EDGE_GAP);
		for (HudModule other : this.elements) {
			if (other != e) {
				float oy = other.getY(this.height), oh = other.getHeight();
				trySnapY(best, y, h, oy);
				trySnapY(best, y, h, oy + oh / 2.0F);
				trySnapY(best, y, h, oy + oh);
			}
		}
		return best[1];
	}

	/**
	 * Tries lining up the element's left edge, middle and right edge with the
	 * line at {@code target}. best[0] is the closest distance so far, best[1]
	 * the position that gives it.
	 */
	private void trySnapX(float[] best, float x, float w, float target) {
		for (int part = 0; part < 3; part++) {
			float offset = w * part / 2.0F;
			float candidate = target - offset;
			float distance = Math.abs(x + offset - target);
			if (distance < best[0] && candidate >= 0.0F && candidate + w <= this.width) {
				best[0] = distance;
				best[1] = candidate;
				this.guideX = target;
			}
		}
	}

	private void trySnapY(float[] best, float y, float h, float target) {
		for (int part = 0; part < 3; part++) {
			float offset = h * part / 2.0F;
			float candidate = target - offset;
			float distance = Math.abs(y + offset - target);
			if (distance < best[0] && candidate >= 0.0F && candidate + h <= this.height) {
				best[0] = distance;
				best[1] = candidate;
				this.guideY = target;
			}
		}
	}

	// ---------------- mouse ----------------

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		// the HUD Design Studio first
		if (this.studio.overlayClicked(mouseX, mouseY)) {
			return; // closed a dropdown or cancelled "press a key"
		}
		if (overStudio(mouseX, mouseY)) {
			boolean search = overStudioSearch(mouseX, mouseY);
			this.studioSearch.setFocused(search);
			if (search) {
				this.studioSearch.mouseClicked(mouseX, mouseY, mouseButton);
			} else if (mouseButton == 0 && overStudioClose(mouseX, mouseY)) {
				Widgets.click(1.0F);
				this.studio.close();
			} else if (this.studio.contains(mouseX, mouseY)) {
				this.studio.mouseClicked(mouseX, mouseY, mouseButton);
				this.panelDragging = true;
			}
			return;
		}
		this.studioSearch.setFocused(false);
		if (mouseButton == 0) {
			int tool = toolAt(mouseX, mouseY);
			if (tool >= 0) {
				toolPressed(tool);
				return;
			}
		}
		if (mouseButton == 0) {
			int b = buttonAt(mouseX, mouseY);
			if (b >= 0) {
				Widgets.click(1.0F);
				pressButton(b);
				return;
			}
		}
		// resize handles first (top-most element first), then the elements themselves
		for (int i = this.elements.size() - 1; i >= 0; i--) {
			HudModule e = this.elements.get(i);
			if (mouseButton == 0 && !e.isLocked() && (e == this.selected || isOver(e, mouseX, mouseY))
					&& isOverHandle(e, mouseX, mouseY)) {
				this.resizing = e;
				this.selected = e;
				this.resizeLeft = e.getX(this.width);
				this.resizeTop = e.getY(this.height);
				this.resizeStartScale = e.getScale();
				this.resizeStartDistance = Math.max(6.0F, distance(mouseX, mouseY, this.resizeLeft, this.resizeTop));
				return;
			}
		}
		HudModule e = elementAt(mouseX, mouseY);
		if (e == null) {
			this.selected = null;
			this.studio.close();
			return;
		}
		this.selected = e;
		if (mouseButton == 1) {
			Widgets.click(1.0F);
			openStudio(e);
		} else if (mouseButton == 0) {
			this.pressedOn = e;
			this.pressX = mouseX;
			this.pressY = mouseY;
		}
		if (mouseButton == 0 && !e.isLocked()) {
			this.dragging = e;
			this.grabX = mouseX - e.getX(this.width);
			this.grabY = mouseY - e.getY(this.height);
		}
	}

	private static float distance(float x0, float y0, float x1, float y1) {
		float dx = x0 - x1, dy = y0 - y1;
		return (float) Math.sqrt(dx * dx + dy * dy);
	}

	private void pressButton(int b) {
		switch (b) {
		case BTN_RESET:
			if (isResetArmed()) {
				for (Module m : AeroClient.MODULES.getModules()) {
					if (m instanceof HudModule) {
						((HudModule) m).resetLayout();
					}
				}
				ConfigManager.markDirty();
				this.resetArmedAt = -1L;
			} else {
				this.resetArmedAt = Minecraft.getSystemTime();
			}
			break;
		case BTN_SNAP:
			snapping = !snapping;
			ConfigManager.markDirty();
			break;
		default:
			leave();
			break;
		}
	}

	@Override
	protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
		if (this.panelDragging) {
			this.studio.mouseDragged(mouseX, mouseY);
			return;
		}
		if (this.dragging != null) {
			float x = mouseX - this.grabX, y = mouseY - this.grabY;
			this.guideX = this.guideY = Float.NaN;
			if (snapping && !isShiftKeyDown()) {
				x = snapX(this.dragging, x);
				y = snapY(this.dragging, y);
			}
			this.dragging.setPosition(x, y, this.width, this.height);
		} else if (this.resizing != null) {
			float d = distance(mouseX, mouseY, this.resizeLeft, this.resizeTop);
			this.resizing.setScale(this.resizeStartScale * d / this.resizeStartDistance);
			this.resizing.setPosition(this.resizeLeft, this.resizeTop, this.width, this.height); // keep the top-left still
		}
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int state) {
		if (this.panelDragging) {
			this.panelDragging = false;
			this.studio.mouseReleased();
		}
		if (this.pressedOn != null) {
			if (distance(mouseX, mouseY, this.pressX, this.pressY) < 3.0F) {
				Widgets.click(1.0F);
				openStudio(this.pressedOn); // a click: design it
			} else if (this.studio.isOpen()) {
				placeStudio(); // dragged: keep the studio out of its way
			}
			this.pressedOn = null;
		}
		if (this.resizing != null) {
			this.scaleLabelFor = this.resizing;
			this.scaleLabelAt = Minecraft.getSystemTime();
		}
		this.dragging = null;
		this.resizing = null;
		this.guideX = this.guideY = Float.NaN;
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		if (wheel == 0 || this.dragging != null || this.resizing != null) {
			return;
		}
		int mx = Mouse.getEventX() * this.width / this.mc.displayWidth;
		int my = this.height - Mouse.getEventY() * this.height / this.mc.displayHeight - 1;
		if (overStudio(mx, my)) {
			this.studio.mouseWheel(mx, my, wheel > 0 ? 1 : -1);
			return;
		}
		HudModule e = elementAt(mx, my);
		if (e == null || e.isLocked()) {
			return;
		}
		// grow or shrink around the element's middle
		float centerX = e.getX(this.width) + e.getWidth() / 2.0F, centerY = e.getY(this.height) + e.getHeight() / 2.0F;
		e.setScale(e.getScale() + (wheel > 0 ? 0.05D : -0.05D));
		e.setPosition(centerX - e.getWidth() / 2.0F, centerY - e.getHeight() / 2.0F, this.width, this.height);
		this.selected = e;
		this.scaleLabelFor = e;
		this.scaleLabelAt = Minecraft.getSystemTime();
	}

	// ---------------- keyboard ----------------

	/** Goes back, with a "saved" pop-up if anything was moved, resized, or turned on or off. */
	private void leave() {
		if (!layoutSnapshot().equals(this.layoutAtStart)) {
			net.aeroclient.config.ConfigManager.markDirty();
			net.aeroclient.toast.Toasts.success("HUD layout saved", "It stays like this, even after a reload.");
		}
		this.studio.cancelInput();
		this.mc.displayGuiScreen(this.parent);
	}

	private static String layoutSnapshot() {
		StringBuilder sb = new StringBuilder();
		for (Module m : AeroClient.MODULES.getModules()) {
			if (m instanceof HudModule) {
				HudModule h = (HudModule) m;
				org.json.JSONObject json = new org.json.JSONObject();
				h.saveExtra(json);
				sb.append(h.getName()).append(h.isEnabled()).append(h.getScale()).append(json.toString()).append(';');
			}
		}
		return sb.toString();
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (this.studio.isOpen() && this.studioSearch.isFocused()) {
			if (keyCode == 1) { // Escape leaves the search box first
				this.studioSearch.setFocused(false);
				return;
			}
			if (this.studioSearch.textboxKeyTyped(typedChar, keyCode)) {
				this.studio.setFilter(this.studioSearch.getText());
			}
			return;
		}
		if (this.studio.isOpen()) {
			if (this.studio.textTyped(typedChar, keyCode)) {
				return; // typing in a text setting
			}
			if (keyCode != 0 && !Keyboard.isRepeatEvent() && this.studio.keyTyped(keyCode)) {
				return; // a key button was waiting for a key
			}
		}
		if (keyCode == 1) { // Escape steps back: a dropdown, then the studio, then the editor
			if (this.studio.dismissOverlay()) {
				return;
			}
			if (this.studio.isOpen()) {
				this.studio.close();
				return;
			}
			leave();
			return;
		}
		if (this.selected == null || this.selected.isLocked()) {
			return;
		}
		int step = isShiftKeyDown() ? 10 : 1;
		float dx = keyCode == 203 ? -step : (keyCode == 205 ? step : 0);
		float dy = keyCode == 200 ? -step : (keyCode == 208 ? step : 0);
		if (dx != 0 || dy != 0) {
			this.selected.setPosition(this.selected.getX(this.width) + dx, this.selected.getY(this.height) + dy,
					this.width, this.height);
		}
	}

	@Override
	public void updateScreen() {
		if (this.studioSearch != null) {
			this.studioSearch.updateCursorCounter();
		}
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}
}
