package net.aeroclient.gui.clickgui;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.aeroclient.AeroClient;
import net.aeroclient.event.KeyEvent;
import net.aeroclient.gui.AeroBranding;
import net.aeroclient.gui.AeroMenuBackground;
import net.aeroclient.gui.AeroProfilesScreen;
import net.aeroclient.gui.AeroSettingsScreen;
import net.aeroclient.gui.HudEditorScreen;
import net.aeroclient.module.Category;
import net.aeroclient.module.Favorites;
import net.aeroclient.module.Module;
import net.aeroclient.module.ModulePacks;
import net.aeroclient.module.setting.ButtonSetting;
import net.aeroclient.module.setting.Setting;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.Keyboard;
import net.lax1dude.eaglercraft.Mouse;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.profile.EaglerProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;

/**
 * The Aero Client menu, opened with Right Shift. Laid out like OneClient's
 * mods page:
 *
 * <pre>
 * +--------------+------------------------------------------------+
 * | A Aero Client| (<)(>) Mods 152            [ search...    ]  X |
 * | [ Edit HUD ] | (All)(Favorites)(PvP)(HUD)(Render)(...)         |
 * | MODS & OPT.  | +------+ +------+ +------+ +------+ +------+    |
 * |  Mods        | | icon | | icon | | icon | | icon | | icon |    |
 * |  Packs       | |[name]| |[name]| |[name]| |[name]| |[name]|    |
 * |  ...         | +------+ +------+ +------+ +------+ +------+    |
 * | PERSONAL...  |                                                 |
 * | AERO CLIENT  |   (a module's settings fill this whole side)    |
 * | (face) Name  |                                                 |
 * +--------------+------------------------------------------------+
 * </pre>
 *
 * The arrows go back and forward between pages (like a browser). It fades and
 * grows in when it opens, darkens the game behind it, and fits small screens
 * (the sidebar shrinks to icons).
 */
public class ClickGuiScreen extends GuiScreen implements PanelHost {

	/** The key that opens and closes the menu: Right Shift, unless it was changed (the launcher's setup can). */
	public static int MENU_KEY = 54;
	public static final int DEFAULT_MENU_KEY = 54;

	/** The menu key's name for messages, like "Right Shift" or "M". */
	public static String menuKeyName() {
		switch (MENU_KEY) {
		case 54:
			return "Right Shift";
		case 42:
			return "Left Shift";
		case 157:
			return "Right Ctrl";
		case 29:
			return "Left Ctrl";
		case 184:
			return "Right Alt";
		case 210:
			return "Insert";
		case 199:
			return "Home";
		case 207:
			return "End";
		case 201:
			return "Page Up";
		case 209:
			return "Page Down";
		case 211:
			return "Delete";
		default:
			return net.aeroclient.keybinds.Keybinds.keyName(MENU_KEY);
		}
	}

	private static final float HEADER_H = 28.0F;
	private static final float CHIP_H = 14.0F;
	private static final float PAD = 10.0F;
	private static final float GAP = 6.0F;
	private static final float CARD_MIN_W = 86.0F;
	private static final long TOOLTIP_DELAY_MS = 450L;
	private static final long TOAST_MS = 2200L;
	private static final float PACK_H = 74.0F, PACK_MIN_W = 150.0F;
	private static final float SHORTCUT_H = 16.0F;

	/** The kinds of modules, as chips along the top of the Mods page. */
	private static final Category[] CHIPS = { Category.ALL, Category.FAVORITES, Category.PVP, Category.HUD,
			Category.RENDER, Category.PERFORMANCE, Category.CHAT, Category.UTILITY, Category.COSMETICS, Category.MISC };

	// the sidebar: pages of this menu and other screens
	private static final int NAV_MODS = 0, NAV_PACKS = 1, NAV_PROFILES = 2, NAV_KEYBINDS = 3, NAV_BENCHMARK = 4,
			NAV_THEMES = 5, NAV_COSMETICS = 6, NAV_PREFERENCES = 7, NAV_CHANGELOG = 8, NAV_CREDITS = 9;
	private static final String[] NAV_NAMES = { "Mods", "Packs", "Profiles", "Keybinds", "Benchmark", "Themes",
			"Cosmetics", "Preferences", "Changelog", "Credits" };
	private static final PixelIcons.Icon[] NAV_ICONS = { PixelIcons.ALL, PixelIcons.PACKS, PixelIcons.PROFILE,
			PixelIcons.KEYBOARD, PixelIcons.GAUGE, PixelIcons.PALETTE, PixelIcons.CAPE, PixelIcons.GEAR,
			PixelIcons.BOOK, PixelIcons.HEART };
	private static final String[] SECTIONS = { "MODS & OPTIONS", "PERSONALIZATION", "AERO CLIENT" };
	private static final int[] SECTION_START = { NAV_MODS, NAV_THEMES, NAV_CHANGELOG };

	private static final String CREDIT_TEXT = AeroClient.getDisplayName() + " - Made by " + AeroClient.AUTHOR;

	/** The page you were looking at last time, so the menu reopens there. */
	private static Category lastCategory = Category.ALL;
	private static final int PAGE_MODS = 0, PAGE_PACKS = 1, PAGE_THEMES = 2;
	private static int lastPage = PAGE_MODS;
	private static boolean installed = false;

	/** One place in the menu, for the back and forward arrows. */
	private static final class View {
		final int page;
		final Category category;
		final String query;
		final Module module;

		View(int page, Category category, String query, Module module) {
			this.page = page;
			this.category = category;
			this.query = query;
			this.module = module;
		}

		boolean same(View o) {
			return o != null && o.page == this.page && o.category == this.category && o.query.equals(this.query)
					&& o.module == this.module;
		}
	}

	private final GuiScreen parent;
	private final List<ModuleCard> allCards = new ArrayList<>();
	private final List<ModuleCard> shownCards = new ArrayList<>();
	private final SettingsPanel panel = new SettingsPanel(this);
	private final Animation.Fader appear = new Animation.Fader(170.0F);
	private final Animation.Fader[] navHover = new Animation.Fader[NAV_NAMES.length];
	private final Animation.Fader[] chipHover = new Animation.Fader[CHIPS.length];
	private final Animation.Fader hudHover = new Animation.Fader(120.0F);
	private final Animation.Fader backHover = new Animation.Fader(120.0F), forwardHover = new Animation.Fader(120.0F);
	private final Animation.Fader closeHover = new Animation.Fader(120.0F);
	private final Animation.Fader searchFocus = new Animation.Fader(150.0F);
	private final ArrayDeque<View> backStack = new ArrayDeque<>(), forwardStack = new ArrayDeque<>();

	private Category category = lastCategory;
	private int page = lastPage;
	private GuiTextField search;
	private String query = "";
	private boolean closing = false, finished = false;

	// layout (GUI units), worked out in initGui
	private float winX, winY, winW, winH, sideW, contentX, contentY, contentW;
	private float gridTop, gridBottom, searchX, searchY, searchW;
	private boolean narrow;
	private int columns = 1;
	private float cardW, gridHeight;

	// the sidebar's list
	private float navTop, navStep, navItemH;
	private boolean navLabels;

	// the chips: where each one is (before scrolling sideways), and how far they're scrolled
	private final float[] chipX = new float[CHIPS.length], chipW = new float[CHIPS.length];
	private float chipScroll, chipScrollTarget, chipMax;
	/** A chip pressed but not let go yet: dragging sideways scrolls the row (phones), letting go picks it. */
	private int pendingChip = -1;
	private float chipDragX, chipDragScroll;
	private boolean chipDragged;

	// scrolling and animation
	private float scroll, scrollTarget, maxScroll;
	private boolean draggingBar = false;
	private float barGrab;
	private long lastFrame = -1L;
	private float frameSeconds = 0.0F;
	private float selectionY = -1.0F, chipSelX = -1.0F, chipSelW = 0.0F;
	private long contentChangedAt = 0L;
	private float scale = 1.0F, centerX, centerY;

	// headline text, rebuilt only when the list changes
	private String title = "", subtitle = "";

	// the Packs page: where each pack's card is (before scrolling)
	private final float[] packX = new float[ModulePacks.PACKS.length], packY = new float[ModulePacks.PACKS.length];
	private float packW;
	private final Animation.Fader[] packHover = new Animation.Fader[ModulePacks.PACKS.length];

	// search shortcuts: screens whose name matches the search, shown as buttons above the results
	private final List<Shortcuts.Shortcut> shortcuts = new ArrayList<>();
	private final List<float[]> shortcutBoxes = new ArrayList<>();

	// tooltip: whatever the mouse is over this frame, and since when
	private Object tipKey, tipKeyThisFrame;
	private String tipText, tipTextThisFrame;
	private long tipSince;

	private String toast = null;
	private long toastAt;

	public ClickGuiScreen(GuiScreen parent) {
		this.parent = parent;
		for (Module m : AeroClient.MODULES.getModules()) {
			this.allCards.add(new ModuleCard(m));
		}
		Collections.sort(this.allCards, (a, b) -> a.module.getName().compareToIgnoreCase(b.module.getName()));
		for (int i = 0; i < NAV_NAMES.length; i++) {
			this.navHover[i] = new Animation.Fader(120.0F);
		}
		for (int i = 0; i < CHIPS.length; i++) {
			this.chipHover[i] = new Animation.Fader(120.0F);
		}
		for (int i = 0; i < this.packHover.length; i++) {
			this.packHover[i] = new Animation.Fader(120.0F);
		}
		if (this.category == Category.PACKS) { // from before Packs moved to the sidebar
			this.category = Category.ALL;
			this.page = PAGE_PACKS;
		}
	}

	/** Opens the menu on top of {@code parent} (null = back to the game when it closes). */
	public static void open(GuiScreen parent) {
		Minecraft.getMinecraft().displayGuiScreen(new ClickGuiScreen(parent));
	}

	/** Opens the menu with one module's settings already showing (used by the HUD editor's right-click). */
	public static void openSettings(GuiScreen parent, Module module) {
		ClickGuiScreen gui = new ClickGuiScreen(parent);
		gui.page = PAGE_MODS;
		gui.panel.open(module);
		Minecraft.getMinecraft().displayGuiScreen(gui);
	}

	/** Makes Right Shift open the menu while playing. Called once at startup. */
	public static void install() {
		if (installed) {
			return;
		}
		installed = true;
		AeroClient.EVENTS.subscribe(KeyEvent.class, e -> {
			if (e.isPressed() && !e.isRepeat() && e.getKey() == MENU_KEY
					&& Minecraft.getMinecraft().currentScreen == null) {
				open(null);
			}
		});
	}

	// ---------------- layout ----------------

	@Override
	public void initGui() {
		Keyboard.enableRepeatEvents(true);
		this.winW = Math.min(this.width - 12, 540);
		this.winH = Math.min(this.height - 12, 320);
		this.winX = Math.round((this.width - this.winW) / 2.0F);
		this.winY = Math.round((this.height - this.winH) / 2.0F);
		this.narrow = this.winW < 400;
		this.sideW = this.narrow ? 30 : 108;
		this.contentX = this.winX + this.sideW;
		this.contentY = this.winY + HEADER_H;
		this.contentW = this.winW - this.sideW;
		this.gridBottom = this.winY + this.winH - 4;
		this.centerX = this.winX + this.winW / 2.0F;
		this.centerY = this.winY + this.winH / 2.0F;

		float inner = this.contentW - PAD * 2;
		this.columns = Math.max(1, Math.min(6, (int) ((inner + GAP) / (CARD_MIN_W + GAP))));
		this.cardW = (float) Math.floor((inner - GAP * (this.columns - 1)) / this.columns);

		// the sidebar list: as roomy as fits, without the section names on short windows
		this.navTop = this.winY + 50;
		float room = this.winY + this.winH - 24 - this.navTop;
		this.navLabels = !this.narrow && (room - SECTIONS.length * 11.0F) / NAV_NAMES.length >= 11.0F;
		float labels = this.navLabels ? SECTIONS.length * 11.0F : 0.0F;
		this.navStep = Math.max(9.0F, Math.min(16.0F, (room - labels) / NAV_NAMES.length));
		this.navItemH = Math.min(14.0F, this.navStep - 1.0F);

		// the chips: placed once, and scrolled sideways when they don't all fit
		float cx = 0.0F;
		for (int i = 0; i < CHIPS.length; i++) {
			this.chipW[i] = this.fontRendererObj.getStringWidth(CHIPS[i].getDisplayName()) + 14;
			this.chipX[i] = cx;
			cx += this.chipW[i] + 4;
		}
		this.chipMax = Math.max(0.0F, cx - 4 - (this.contentW - PAD * 2));
		this.chipScrollTarget = Math.min(this.chipScrollTarget, this.chipMax);

		// search box: on the right of the header, before the close button
		this.searchW = Math.max(60, Math.min(150, this.contentW - 150));
		this.searchX = this.winX + this.winW - 30 - this.searchW;
		this.searchY = this.winY + 6;
		String text = this.search == null ? "" : this.search.getText();
		this.search = new GuiTextField(0, this.fontRendererObj, (int) this.searchX + 18, (int) this.searchY + 4,
				(int) this.searchW - 32, 10);
		this.search.setEnableBackgroundDrawing(false);
		this.search.setMaxStringLength(32);
		this.search.setText(text);
		this.search.setFocused(true);
		this.search.setCanLoseFocus(false);

		// a module's settings fill the whole right side
		this.panel.setBounds(this.contentX + 4, this.contentY + 1, this.contentW - 8, this.winH - HEADER_H - 5);

		refilter(false);
	}

	private boolean showingPacks() {
		return this.page == PAGE_PACKS && this.query.trim().isEmpty();
	}

	/** The Themes page: the look, the accent color and animations. */
	private boolean showingThemes() {
		return this.page == PAGE_THEMES && this.query.trim().isEmpty();
	}

	/** Where the cards start: lower when search shortcuts take a row above them. */
	private float cardsTop() {
		return this.gridTop + (this.shortcuts.isEmpty() ? 0.0F : SHORTCUT_H + 6.0F);
	}

	/** Rebuilds the list of cards for the current page and search, and places them in the grid. */
	private void refilter(boolean resetScroll) {
		String q = this.query.trim().toLowerCase();
		this.gridTop = this.contentY + (showingPacks() || showingThemes() ? 2.0F : CHIP_H + 6.0F);
		this.shownCards.clear();
		this.shortcuts.clear();
		if (!q.isEmpty()) {
			this.shortcuts.addAll(Shortcuts.find(q));
		}
		for (ModuleCard card : this.allCards) {
			Module m = card.module;
			card.matchedSetting = null;
			boolean match;
			if (q.isEmpty()) {
				match = this.category == Category.FAVORITES ? Favorites.has(m)
						: this.category == Category.ALL || m.getCategory() == this.category;
			} else {
				match = m.getName().toLowerCase().contains(q) || m.getDescription().toLowerCase().contains(q);
				if (!match) { // search everything: settings count too
					for (Setting<?> setting : m.getSettings()) {
						if (!(setting instanceof ButtonSetting) && setting.getName().toLowerCase().contains(q)) {
							card.matchedSetting = setting.getName();
							match = true;
							break;
						}
					}
				}
			}
			if (match && !showingPacks() && !showingThemes()) {
				this.shownCards.add(card);
			}
		}
		float top = cardsTop();
		for (int i = 0; i < this.shownCards.size(); i++) {
			ModuleCard card = this.shownCards.get(i);
			card.x = this.contentX + PAD + (i % this.columns) * (this.cardW + GAP);
			card.y = top + 4 + (i / this.columns) * (ModuleCard.HEIGHT + GAP);
			card.w = this.cardW;
		}
		int rows = (this.shownCards.size() + this.columns - 1) / this.columns;
		this.gridHeight = rows == 0 ? 0 : rows * (ModuleCard.HEIGHT + GAP) - GAP + 10 + (top - this.gridTop);
		if (showingPacks()) {
			float inner = this.contentW - PAD * 2;
			int cols = inner >= PACK_MIN_W * 2 + GAP ? 2 : 1;
			this.packW = (float) Math.floor((inner - GAP * (cols - 1)) / cols);
			for (int i = 0; i < ModulePacks.PACKS.length; i++) {
				this.packX[i] = this.contentX + PAD + (i % cols) * (this.packW + GAP);
				this.packY[i] = this.gridTop + 4 + (i / cols) * (PACK_H + GAP);
			}
			int packRows = (ModulePacks.PACKS.length + cols - 1) / cols;
			this.gridHeight = packRows * (PACK_H + GAP) - GAP + 10;
		}
		this.maxScroll = Math.max(0, this.gridHeight - (this.gridBottom - this.gridTop));
		if (resetScroll) {
			this.scroll = this.scrollTarget = 0;
			this.contentChangedAt = Minecraft.getSystemTime();
		} else {
			this.scrollTarget = Math.min(this.scrollTarget, this.maxScroll);
		}

		int n = this.shownCards.size();
		this.title = !q.isEmpty() ? "Search" : this.page == PAGE_PACKS ? "Packs" : this.page == PAGE_THEMES ? "Themes" : "Mods";
		this.subtitle = showingPacks() ? ModulePacks.PACKS.length + " packs" : showingThemes() ? "" : Integer.toString(n);
		if (showingThemes()) {
			this.maxScroll = 0.0F;
			this.scroll = this.scrollTarget = 0.0F;
		}
	}

	// ---------------- pages, back and forward ----------------

	private View currentView() {
		return new View(this.page, this.category, this.query, this.panel.isOpen() ? this.panel.getModule() : null);
	}

	/** Goes somewhere in the menu, remembering where you were for the back arrow. */
	private void go(View v) {
		View now = currentView();
		if (now.same(v)) {
			return;
		}
		this.backStack.push(now);
		while (this.backStack.size() > 40) {
			this.backStack.removeLast();
		}
		this.forwardStack.clear();
		show(v);
	}

	private void show(View v) {
		boolean listChanged = v.page != this.page || v.category != this.category || !v.query.equals(this.query);
		this.page = v.page;
		this.category = v.category;
		lastPage = v.page;
		lastCategory = v.category;
		if (!v.query.equals(this.query)) {
			this.query = v.query;
			this.search.setText(v.query);
		}
		if (listChanged) {
			refilter(true);
			scrollChipIntoView();
		}
		if (v.module != null) {
			this.panel.open(v.module);
		} else {
			this.panel.close();
		}
	}

	/** The back arrow (also the back button on a module's settings, and Escape there). */
	@Override
	public void goBack() {
		if (this.backStack.isEmpty()) {
			if (this.panel.isOpen()) { // opened straight to a module's settings
				this.forwardStack.push(currentView());
				this.panel.close();
			}
			return;
		}
		this.forwardStack.push(currentView());
		show(this.backStack.pop());
	}

	private void goForward() {
		if (!this.forwardStack.isEmpty()) {
			this.backStack.push(currentView());
			show(this.forwardStack.pop());
		}
	}

	private void selectCategory(Category c) {
		go(new View(PAGE_MODS, c, "", null));
	}

	private void scrollChipIntoView() {
		for (int i = 0; i < CHIPS.length; i++) {
			if (CHIPS[i] == this.category) {
				float viewW = this.contentW - PAD * 2;
				if (this.chipX[i] < this.chipScrollTarget) {
					this.chipScrollTarget = Math.max(0.0F, this.chipX[i] - 20.0F);
				} else if (this.chipX[i] + this.chipW[i] > this.chipScrollTarget + viewW) {
					this.chipScrollTarget = Math.min(this.chipMax, this.chipX[i] + this.chipW[i] - viewW + 20.0F);
				}
			}
		}
	}

	// ---------------- small helpers used by the other parts ----------------

	@Override
	public boolean isClosing() {
		return this.closing;
	}

	/** Fraction to move toward a target this frame: frame-rate independent smoothing. */
	@Override
	public float smoothing(float speed) {
		if (!Animation.enabled) {
			return 1.0F;
		}
		return 1.0F - (float) Math.exp(-speed * this.frameSeconds);
	}

	/** Something under the mouse that has a tooltip; it shows after a short wait. */
	@Override
	public void offerTooltip(Object key, String text) {
		this.tipKeyThisFrame = key;
		this.tipTextThisFrame = text;
	}

	private void showToast(String text) {
		this.toast = text;
		this.toastAt = Minecraft.getSystemTime();
	}

	private float toLocalX(float mouseX) {
		return this.centerX + (mouseX - this.centerX) / this.scale;
	}

	private float toLocalY(float mouseY) {
		return this.centerY + (mouseY - this.centerY) / this.scale;
	}

	private void close() {
		if (!this.closing) {
			this.closing = true;
			this.panel.cancelInput();
			this.draggingBar = false;
		}
	}

	// ---------------- drawing ----------------

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		long now = Minecraft.getSystemTime();
		this.frameSeconds = this.lastFrame < 0L ? 0.0F : Math.min(0.1F, (now - this.lastFrame) / 1000.0F);
		this.lastFrame = now;

		float a = this.appear.update(!this.closing);
		if (this.closing && a <= 0.0F) {
			if (!this.finished) {
				this.finished = true;
				this.mc.displayGuiScreen(this.parent);
				GuiScreen next = this.mc.currentScreen;
				if (next != null && next != this) {
					next.drawScreen(mouseX, mouseY, partialTicks); // draw it now, so there's no empty frame
				}
			}
			return;
		}

		// behind the menu: the menu sky (on the title screen) or the game, darkened
		if (this.mc.world == null) {
			AeroMenuBackground.drawForScreen(this.mc, this.width, this.height);
		}
		drawDarkening(a);

		this.scale = 0.94F + 0.06F * a;
		float mx = toLocalX(mouseX), my = toLocalY(mouseY);
		this.tipKeyThisFrame = null;
		this.tipTextThisFrame = null;

		GlStateManager.pushMatrix();
		GlStateManager.translate(this.centerX, this.centerY, 0.0F);
		GlStateManager.scale(this.scale, this.scale, 1.0F);
		GlStateManager.translate(-this.centerX, -this.centerY, 0.0F);

		drawWindow(a);
		drawSidebar(mx, my, a);
		drawHeader(mx, my, a);
		drawGrid(mx, my, a);
		if (!showingPacks() && !showingThemes()) {
			drawChips(mx, my, a);
		}
		this.panel.draw(this.fontRendererObj, mx, my, a);
		drawToast(a);
		drawTooltip(mx, my, a, now);

		GlStateManager.popMatrix();

		if (this.winY + this.winH + 14 <= this.height) {
			Widgets.textCentered(this.fontRendererObj, CREDIT_TEXT, this.width / 2.0F, this.height - 11,
					Theme.textFaded, a * 0.8F);
		}
	}

	private static final int DARK_TOP = 0x99060A10, DARK_BOTTOM = 0xCC060A10;

	/**
	 * Darkens everything behind the menu. Once the menu is fully open, the part
	 * hidden behind the window is skipped (it would be covered anyway), which
	 * saves a lot of work on slow graphics chips.
	 */
	private void drawDarkening(float a) {
		if (a < 0.99F) {
			RenderUtil.gradientV(0, 0, this.width, this.height, Widgets.fade(DARK_TOP, a), Widgets.fade(DARK_BOTTOM, a));
			return;
		}
		float x0 = this.winX + 12, y0 = this.winY + 12, x1 = this.winX + this.winW - 12, y1 = this.winY + this.winH - 12;
		RenderUtil.beginBatch(false);
		darkStrip(0, 0, this.width, y0); // above
		darkStrip(0, y1, this.width, this.height); // below
		darkStrip(0, y0, x0, y1); // left
		darkStrip(x1, y0, this.width, y1); // right
		RenderUtil.endBatch();
	}

	private void darkStrip(float x0, float y0, float x1, float y1) {
		int top = Theme.mix(DARK_TOP, DARK_BOTTOM, y0 / this.height);
		int bottom = Theme.mix(DARK_TOP, DARK_BOTTOM, y1 / this.height);
		RenderUtil.batchGradientV(x0, y0, x1, y1, top, bottom);
	}

	private void drawWindow(float a) {
		float x = this.winX, y = this.winY, w = this.winW, h = this.winH;
		if (a >= 0.99F) {
			RenderUtil.glowOuter(x, y, w, h, 12.0F, 22.0F, Widgets.fade(Theme.accent, 0.07F));
		} else {
			RenderUtil.glow(x, y, w, h, 12.0F, 22.0F, Widgets.fade(Theme.accent, 0.07F * a));
		}
		Widgets.panel(x, y, w, h, 12.0F, 0xFF2B3646, 0xFF151B24, 0xFF0C1016, 16.0F, 0, a);
		// the sidebar sits in its own darker panel
		RenderUtil.roundedRect(x + 3, y + 3, this.sideW - 5, h - 6, 10.0F, Widgets.fade(0x66080B10, a));
		// a thin line of accent light along the top edge
		float mid = x + w / 2.0F;
		RenderUtil.gradientH(x + 24, y + 1, mid, y + 2, 0, Widgets.fade(Theme.accent, 0.8F * a));
		RenderUtil.gradientH(mid, y + 1, x + w - 24, y + 2, Widgets.fade(Theme.accent, 0.8F * a), 0);
		// under the header
		RenderUtil.rect(this.contentX + 6, this.contentY - 1, x + w - 6, this.contentY, Widgets.fade(0x16FFFFFF, a));
	}

	// ---------------- the sidebar ----------------

	private float hudX() {
		return this.narrow ? this.winX + 6 : this.winX + 9;
	}

	private float hudW() {
		return this.narrow ? this.sideW - 11 : this.sideW - 17;
	}

	private float hudY() {
		return this.winY + 28;
	}

	private float navY(int i) {
		float y = this.navTop + i * this.navStep;
		if (this.navLabels) {
			for (int s = 0; s < SECTION_START.length; s++) {
				if (i >= SECTION_START[s]) {
					y += 11.0F;
				}
			}
		}
		return y;
	}

	private int navAt(float mx, float my) {
		if (mx < this.winX + 4 || mx >= this.contentX - 2) {
			return -1;
		}
		for (int i = 0; i < NAV_NAMES.length; i++) {
			if (my >= navY(i) && my < navY(i) + this.navItemH) {
				return i;
			}
		}
		return -1;
	}

	private void drawSidebar(float mx, float my, float a) {
		boolean interactive = !this.closing;
		// the logo and name
		AeroBranding.drawEmblem(this.mc, (int) (this.narrow ? this.winX + 8 : this.winX + 10), (int) this.winY + 7,
				14, a);
		if (!this.narrow) {
			Widgets.text(this.fontRendererObj, "Aero", this.winX + 29, this.winY + 10, Theme.accentLight, a);
			Widgets.text(this.fontRendererObj, "Client", this.winX + 29 + this.fontRendererObj.getStringWidth("Aero "),
					this.winY + 10, Theme.text, a);
		}

		// Edit HUD: a big accent button, like OneClient's
		boolean overHud = interactive && Widgets.inside(mx, my, hudX(), hudY(), hudW(), 16);
		float hh = this.hudHover.update(overHud);
		if (overHud) {
			Widgets.handCursor();
			if (this.narrow) {
				offerTooltip("hud", "Edit HUD");
			}
		}
		RenderUtil.roundedRect(hudX(), hudY(), hudW(), 16, 6.0F,
				Widgets.fade(Theme.mix(Theme.accent, 0xFFFFFFFF, 0.15F * hh), a));
		if (this.narrow) {
			PixelIcons.MOVE.drawCentered(hudX() + hudW() / 2.0F, hudY() + 8, 1.0F, Widgets.fade(0xFFFFFFFF, a));
		} else {
			float tw = this.fontRendererObj.getStringWidth("Edit HUD") + 12;
			float tx = hudX() + (hudW() - tw) / 2.0F;
			PixelIcons.MOVE.draw(tx, hudY() + 4, 1.0F, Widgets.fade(0xFFFFFFFF, a));
			Widgets.text(this.fontRendererObj, "Edit HUD", tx + 12, hudY() + 4, 0xFFFFFFFF, a);
		}

		// the list
		int selected = this.page == PAGE_PACKS ? NAV_PACKS : this.page == PAGE_THEMES ? NAV_THEMES : NAV_MODS;
		float target = navY(selected);
		this.selectionY = this.selectionY < 0 ? target
				: this.selectionY + (target - this.selectionY) * smoothing(18.0F);
		float left = this.winX + 7, width = this.sideW - 13;
		RenderUtil.roundedRect(left, this.selectionY, width, this.navItemH, 5.0F,
				Widgets.fade(Theme.accent, (this.query.isEmpty() ? 0.18F : 0.08F) * a));

		if (this.navLabels) {
			for (int s = 0; s < SECTIONS.length; s++) {
				Widgets.text(this.fontRendererObj, SECTIONS[s], this.winX + 10, navY(SECTION_START[s]) - 10,
						0xFF4B5563, a);
			}
		}
		int hovered = interactive ? navAt(mx, my) : -1;
		float textDy = (this.navItemH - 8.0F) / 2.0F;
		for (int i = 0; i < NAV_NAMES.length; i++) {
			float y = navY(i);
			float h = this.navHover[i].update(i == hovered);
			if (i == hovered) {
				Widgets.handCursor();
				if (this.narrow) {
					offerTooltip(NAV_NAMES[i], NAV_NAMES[i]);
				}
			}
			if (h > 0.01F && i != selected) {
				RenderUtil.roundedRect(left, y, width, this.navItemH, 5.0F, Widgets.fade(0x0FFFFFFF, h * a));
			}
			boolean sel = i == selected;
			int color = sel ? Theme.accentLight : Theme.mix(0xFF8B95A5, 0xFFFFFFFF, h);
			PixelIcons.Icon icon = NAV_ICONS[i];
			float iconX = this.narrow ? this.winX + this.sideW / 2.0F - 4 : this.winX + 13;
			icon.draw(Math.round(iconX + (8 - icon.getWidth()) / 2.0F),
					Math.round(y + textDy + (8 - icon.getHeight()) / 2.0F), 1.0F, Widgets.fade(color, a));
			if (!this.narrow) {
				Widgets.text(this.fontRendererObj, NAV_NAMES[i], this.winX + 26, y + textDy, color, a);
			}
		}

		// you, at the bottom
		float fy = this.winY + this.winH - 19;
		String name = EaglerProfile.getName();
		float faceX = this.narrow ? this.winX + this.sideW / 2.0F - 5 : this.winX + 11;
		drawFace(faceX, fy, a);
		if (!this.narrow) {
			Widgets.text(this.fontRendererObj, TextUtil.trim(this.fontRendererObj, name, (int) this.sideW - 36),
					this.winX + 26, fy + 1, Theme.text, a);
		} else if (interactive && Widgets.inside(mx, my, faceX, fy, 10, 10)) {
			offerTooltip("face", name);
		}
	}

	/** Your skin's face, 10 units wide. */
	private void drawFace(float x, float y, float a) {
		if (a < 0.05F) {
			return;
		}
		this.mc.getTextureManager().bindTexture(EaglerProfile.getActiveSkinResourceLocation());
		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		GlStateManager.color(1.0F, 1.0F, 1.0F, a);
		GlStateManager.pushMatrix();
		GlStateManager.translate(x, y, 0.0F);
		GlStateManager.scale(1.25F, 1.25F, 1.0F);
		Gui.drawScaledCustomSizeModalRect(0, 0, 8.0F, 8.0F, 8, 8, 8, 8, 64.0F, 64.0F);
		Gui.drawScaledCustomSizeModalRect(0, 0, 40.0F, 8.0F, 8, 8, 8, 8, 64.0F, 64.0F);
		GlStateManager.popMatrix();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
	}

	private void navClicked(int i) {
		switch (i) {
		case NAV_MODS:
			go(new View(PAGE_MODS, this.category, "", null));
			break;
		case NAV_PACKS:
			go(new View(PAGE_PACKS, this.category, "", null));
			break;
		case NAV_PROFILES:
			this.mc.displayGuiScreen(new AeroProfilesScreen(this));
			break;
		case NAV_KEYBINDS:
			this.mc.displayGuiScreen(new net.aeroclient.gui.AeroKeybindsScreen(this));
			break;
		case NAV_BENCHMARK:
			this.mc.displayGuiScreen(new net.aeroclient.gui.AeroBenchmarkScreen(this, false));
			break;
		case NAV_THEMES:
			go(new View(PAGE_THEMES, this.category, "", null));
			break;
		case NAV_COSMETICS:
			this.mc.displayGuiScreen(new net.aeroclient.gui.AeroWardrobeScreen(this));
			break;
		case NAV_PREFERENCES:
			this.mc.displayGuiScreen(new AeroSettingsScreen(this));
			break;
		case NAV_CHANGELOG:
			this.mc.displayGuiScreen(new net.aeroclient.gui.AeroChangelogScreen(this, false));
			break;
		case NAV_CREDITS:
			this.mc.displayGuiScreen(new net.aeroclient.gui.AeroCreditsScreen(this));
			break;
		default:
			break;
		}
	}

	// ---------------- the header ----------------

	private float arrowX(boolean forward) {
		return this.contentX + (forward ? 28 : 13);
	}

	private float arrowY() {
		return this.winY + 14;
	}

	private boolean overArrow(boolean forward, float mx, float my) {
		float dx = mx - arrowX(forward), dy = my - arrowY();
		return dx * dx + dy * dy <= 7.5F * 7.5F;
	}

	private float closeX() {
		return this.winX + this.winW - 15;
	}

	private boolean overClose(float mx, float my) {
		float dx = mx - closeX(), dy = my - arrowY();
		return dx * dx + dy * dy <= 9.0F * 9.0F;
	}

	private void drawHeader(float mx, float my, float a) {
		boolean interactive = !this.closing;

		// back and forward
		for (int f = 0; f < 2; f++) {
			boolean forward = f == 1;
			boolean can = forward ? !this.forwardStack.isEmpty() : !this.backStack.isEmpty() || this.panel.isOpen();
			boolean over = interactive && can && overArrow(forward, mx, my);
			float h = (forward ? this.forwardHover : this.backHover).update(over);
			if (over) {
				Widgets.handCursor();
				offerTooltip(forward ? "fwd" : "back", forward ? "Forward" : "Back");
			}
			if (h > 0.01F) {
				RenderUtil.circle(arrowX(forward), arrowY(), 7.5F, Widgets.fade(0x1FFFFFFF, h * a));
			}
			(forward ? PixelIcons.FORWARD : PixelIcons.BACK).drawCentered(arrowX(forward), arrowY(), 1.0F,
					Widgets.fade(can ? Theme.mix(0xFFB8C2D0, 0xFFFFFFFF, h) : 0xFF3B4555, a));
		}

		// the page's name, and a count (or the module whose settings are open)
		float tx = this.contentX + 40;
		Widgets.text(this.fontRendererObj, this.title, tx, this.winY + 10, 0xFFFFFFFF, a);
		float after = tx + this.fontRendererObj.getStringWidth(this.title) + 5;
		String sub = this.panel.isOpen() ? "> " + this.panel.getModule().getName() : this.subtitle;
		Widgets.text(this.fontRendererObj, TextUtil.trim(this.fontRendererObj, sub, (int) (this.searchX - 6 - after)),
				after, this.winY + 10, this.panel.isOpen() ? Theme.accentLight : 0xFF5B6575, a);

		// search box
		boolean overSearch = interactive && Widgets.inside(mx, my, this.searchX, this.searchY, this.searchW, 16);
		if (overSearch) {
			Widgets.textCursor();
		}
		float f = this.searchFocus.update(!this.query.isEmpty() || overSearch);
		RenderUtil.roundedRect(this.searchX, this.searchY, this.searchW, 16, 8.0F,
				Widgets.fade(Theme.mix(0xFF2B3646, Theme.accent, 0.7F * f), a));
		RenderUtil.roundedRect(this.searchX + 1, this.searchY + 1, this.searchW - 2, 14, 7.0F,
				Widgets.fade(0xFF0C1117, a));
		PixelIcons.SEARCH.draw(this.searchX + 6, this.searchY + 4, 1.0F,
				Widgets.fade(Theme.mix(Theme.textFaded, Theme.accentLight, f), a));
		if (this.query.isEmpty()) {
			Widgets.text(this.fontRendererObj,
					TextUtil.trim(this.fontRendererObj, "Search mods...", (int) this.searchW - 34),
					this.searchX + 18, this.searchY + 4, 0xFF5B6575, a);
		} else {
			boolean overClear = interactive && overClear(mx, my);
			if (overClear) {
				Widgets.handCursor();
			}
			PixelIcons.CLOSE.drawCentered(this.searchX + this.searchW - 9, this.searchY + 8, 1.0F,
					Widgets.fade(overClear ? 0xFFFFFFFF : Theme.textFaded, a));
		}
		if (a > 0.05F) {
			this.search.setTextColor(Widgets.fade(0xFFE5E7EB, a));
			this.search.drawTextBox();
		}

		// close
		boolean overClose = interactive && overClose(mx, my);
		float ch = this.closeHover.update(overClose);
		if (overClose) {
			Widgets.handCursor();
			offerTooltip("close", "Close (Right Shift)");
		}
		if (ch > 0.01F) {
			RenderUtil.circle(closeX(), arrowY(), 9.0F, Widgets.fade(Theme.danger, 0.22F * ch * a));
		}
		PixelIcons.CLOSE.drawCentered(closeX(), arrowY(), 1.0F,
				Widgets.fade(Theme.mix(0xFF8B95A5, 0xFFFCA5A5, ch), a));
	}

	private boolean overClear(float mx, float my) {
		return !this.query.isEmpty() && Widgets.inside(mx, my, this.searchX + this.searchW - 17, this.searchY, 17, 16);
	}

	// ---------------- the chips ----------------

	private float chipsY() {
		return this.contentY + 4;
	}

	/** Self-test: the category chips row on screen ({y of its middle, how far it's scrolled, the selected category}). */
	public float[] testChips() {
		float local = chipsY() + CHIP_H / 2.0F;
		return new float[] { this.centerY + (local - this.centerY) * this.scale, this.chipScroll, this.category.ordinal() };
	}

	private int chipAt(float mx, float my) {
		if (my < chipsY() || my >= chipsY() + CHIP_H || mx < this.contentX + PAD - 2
				|| mx >= this.winX + this.winW - PAD + 2) {
			return -1;
		}
		for (int i = 0; i < CHIPS.length; i++) {
			float x = this.contentX + PAD + this.chipX[i] - this.chipScroll;
			if (mx >= x && mx < x + this.chipW[i]) {
				return i;
			}
		}
		return -1;
	}

	private void drawChips(float mx, float my, float a) {
		this.chipScrollTarget = Math.max(0.0F, Math.min(this.chipMax, this.chipScrollTarget));
		this.chipScroll += (this.chipScrollTarget - this.chipScroll) * smoothing(16.0F);
		boolean interactive = !this.closing && !this.panel.isShowing();
		float left = this.contentX + PAD, right = this.winX + this.winW - PAD, y = chipsY();
		float searching = this.query.isEmpty() ? 1.0F : 0.4F;

		// the selected chip's highlight slides between chips
		int sel = -1;
		for (int i = 0; i < CHIPS.length; i++) {
			if (CHIPS[i] == this.category) {
				sel = i;
			}
		}
		RenderUtil.pushClip(left - 1, y - 1, right + 1, y + CHIP_H + 1);
		if (sel >= 0) {
			float tx = left + this.chipX[sel] - this.chipScroll;
			if (this.chipSelX < 0) {
				this.chipSelX = tx;
				this.chipSelW = this.chipW[sel];
			}
			float s = smoothing(18.0F);
			this.chipSelX += (tx - this.chipSelX) * s;
			this.chipSelW += (this.chipW[sel] - this.chipSelW) * s;
		}
		int hovered = interactive ? chipAt(mx, my) : -1;
		for (int i = 0; i < CHIPS.length; i++) {
			float x = left + this.chipX[i] - this.chipScroll;
			float h = this.chipHover[i].update(i == hovered);
			if (x + this.chipW[i] < left - 2 || x > right + 2) {
				continue;
			}
			if (i == hovered) {
				Widgets.handCursor();
			}
			RenderUtil.roundedRect(x, y, this.chipW[i], CHIP_H, 5.0F,
					Widgets.fade(Theme.mix(0xFF1C2430, 0xFF283241, h), a));
		}
		if (sel >= 0) {
			RenderUtil.roundedRect(this.chipSelX, y, this.chipSelW, CHIP_H, 5.0F,
					Widgets.fade(Theme.accent, searching * a));
		}
		for (int i = 0; i < CHIPS.length; i++) {
			float x = left + this.chipX[i] - this.chipScroll;
			if (x + this.chipW[i] < left - 2 || x > right + 2) {
				continue;
			}
			boolean on = i == sel && this.query.isEmpty();
			int color = on ? 0xFFFFFFFF : Theme.mix(0xFF9AA6B6, 0xFFFFFFFF, this.chipHover[i].get());
			if (CHIPS[i] == Category.FAVORITES && !on) {
				color = Theme.mix(color, ModuleCard.STAR_GOLD, 0.45F);
			}
			Widgets.textCentered(this.fontRendererObj, CHIPS[i].getDisplayName(), x + this.chipW[i] / 2.0F, y + 3,
					color, a);
		}
		RenderUtil.popClip();
		// fade the ends when there's more to scroll to
		if (this.chipScroll > 0.5F) {
			RenderUtil.gradientH(left - 1, y, left + 16, y + CHIP_H, Widgets.fade(0xFF121820, a), 0);
		}
		if (this.chipScroll < this.chipMax - 0.5F) {
			RenderUtil.gradientH(right - 16, y, right + 1, y + CHIP_H, 0, Widgets.fade(0xFF111720, a));
		}
	}

	// ---------------- the grid ----------------

	private boolean isInGrid(float mx, float my) {
		return mx >= this.contentX && mx < this.winX + this.winW && my >= this.gridTop && my < this.gridBottom;
	}

	private void drawGrid(float mx, float my, float a) {
		this.scrollTarget = Math.max(0, Math.min(this.maxScroll, this.scrollTarget));
		this.scroll += (this.scrollTarget - this.scroll) * smoothing(16.0F);

		float since = (Minecraft.getSystemTime() - this.contentChangedAt) / 180.0F;
		float ca = Animation.easeOut(since);
		float ga = a * ca;

		if (showingPacks()) {
			drawPacks(mx, my, a, ga);
			return;
		}
		if (showingThemes()) {
			drawThemes(mx, my, a, ga);
			return;
		}
		drawShortcuts(mx, my, a);

		if (this.shownCards.isEmpty()) {
			float cy = (cardsTop() + this.gridBottom) / 2.0F - 10;
			float cx = this.contentX + this.contentW / 2.0F;
			boolean favs = this.query.isEmpty() && this.category == Category.FAVORITES;
			String main = favs ? "No favorites yet" : this.query.isEmpty() ? "No mods here yet"
					: this.shortcuts.isEmpty() ? "No mods found" : "No mods found, but try the buttons above";
			String sub = favs ? "Hover a mod and click its star to keep it here."
					: this.query.isEmpty() ? "New mods will show up here as they're added."
					: "Try a different word. Setting names work too.";
			(favs ? PixelIcons.STAR_EMPTY : PixelIcons.SEARCH).drawCentered(cx, cy - 12, 2.0F,
					Widgets.fade(0xFF2B3646, ga));
			Widgets.textCentered(this.fontRendererObj, main, cx, cy + 6, Theme.text, ga);
			Widgets.textCentered(this.fontRendererObj,
					TextUtil.trim(this.fontRendererObj, sub, (int) this.contentW - 16), cx, cy + 18, Theme.textFaded,
					ga);
			return;
		}

		float offset = (1.0F - ca) * 6.0F;
		boolean interactive = !this.closing && !this.panel.isShowing() && isInGrid(mx, my) && !this.draggingBar;
		RenderUtil.pushClip(this.contentX + 1, cardsTop(), this.winX + this.winW - 1, this.gridBottom);
		for (int i = 0; i < this.shownCards.size(); i++) {
			ModuleCard card = this.shownCards.get(i);
			float top = card.y - this.scroll - offset;
			if (top + ModuleCard.HEIGHT < cardsTop() - 8 || top > this.gridBottom + 8) {
				continue; // scrolled out of view: skip drawing it
			}
			card.draw(this.fontRendererObj, this.scroll + offset, mx, my, interactive, ga);
			if (interactive && card.isOver(mx, my, this.scroll + offset)) {
				if (card.isOverGear(mx, my, this.scroll + offset)) {
					offerTooltip(card, "Settings");
				} else if (card.isOverStar(mx, my, this.scroll + offset)) {
					offerTooltip(PixelIcons.STAR, Favorites.has(card.module) ? "Remove from Favorites" : "Add to Favorites");
				} else if (card.matchedSetting != null) {
					offerTooltip(card, "Click to open its settings at \"" + card.matchedSetting + "\"");
				} else {
					offerTooltip(card, "§f" + card.module.getName() + "\n§7" + card.module.getDescription()
							+ "\n§8Click: on/off. Right-click or gear: settings.");
				}
			}
		}
		// while settings are open, sink the cards into the background
		float dim = this.panel.getProgress();
		if (dim > 0.01F) {
			RenderUtil.roundedRect(this.contentX + 1, this.gridTop, this.winX + this.winW - this.contentX - 2,
					this.gridBottom - this.gridTop, 9.0F, Widgets.fade(0xFF0C1016, 0.6F * dim * a));
		}
		RenderUtil.popClip();

		// scrollbar, only when the cards don't all fit
		if (this.maxScroll > 0.5F) {
			float trackX = this.winX + this.winW - 6, trackTop = this.gridTop + 2, trackH = this.gridBottom - this.gridTop - 4;
			float handleH = barHandleHeight(trackH);
			float handleY = trackTop + (trackH - handleH) * (this.scroll / this.maxScroll);
			boolean over = !this.closing && Widgets.inside(mx, my, trackX - 3, trackTop, 9, trackH);
			RenderUtil.pill(trackX, trackTop, 3, trackH, Widgets.fade(0x14FFFFFF, a));
			RenderUtil.pill(trackX, handleY, 3, handleH,
					Widgets.fade(Theme.accent, (over || this.draggingBar ? 1.0F : 0.7F) * a));
		}
	}

	/** The Packs page: one card per pack, with what it does and a button to turn it on or off. */
	private void drawPacks(float mx, float my, float a, float ga) {
		boolean interactive = !this.closing && !this.panel.isShowing() && isInGrid(mx, my) && !this.draggingBar;
		RenderUtil.pushClip(this.contentX + 1, this.gridTop, this.winX + this.winW - 1, this.gridBottom);
		for (int i = 0; i < ModulePacks.PACKS.length; i++) {
			ModulePacks.Pack pack = ModulePacks.PACKS[i];
			float x = this.packX[i], y = this.packY[i] - this.scroll, w = this.packW;
			boolean over = interactive && Widgets.inside(mx, my, x, y, w, PACK_H);
			float h = this.packHover[i].update(over);
			boolean on = pack.isOn();
			int total = pack.found().size(), count = pack.onCount();
			int edge = Theme.mix(Theme.mix(0xFF29323F, 0xFF3D4A5E, h), Theme.accent, on ? 0.8F : 0.0F);
			Widgets.panel(x, y, w, PACK_H, 8.0F, edge, Theme.mix(0xFF19212C, 0xFF1F2936, h), 0xFF131921, 5.0F,
					on ? Widgets.fade(Theme.accent, 0.2F) : 0, ga);
			PixelIcons.PACKS.draw(x + 8, y + 7, 1.0F, Widgets.fade(on ? Theme.accentLight : Theme.textFaded, ga));
			Widgets.text(this.fontRendererObj, pack.name + " Pack", x + 21, y + 7, on ? Theme.accentLight : 0xFFFFFFFF, ga);
			Widgets.textRight(this.fontRendererObj, count + "/" + total + " on", x + w - 8, y + 7,
					on ? Theme.accentLight : 0xFF6B7585, ga);
			List<String> lines = this.fontRendererObj.listFormattedStringToWidth(pack.description, (int) w - 16);
			for (int l = 0; l < Math.min(3, lines.size()); l++) {
				Widgets.text(this.fontRendererObj, lines.get(l), x + 8, y + 20 + l * 9, 0xFF8792A2, ga);
			}
			// the button
			String label = on ? "Turn off" : "Turn on";
			float bw = this.fontRendererObj.getStringWidth(label) + 16, bx = x + w - bw - 7, by = y + PACK_H - 20;
			boolean overButton = over && Widgets.inside(mx, my, bx, by, bw, 14);
			if (overButton) {
				Widgets.handCursor();
			}
			int bg = on ? (overButton ? 0xFF3B4555 : 0xFF2B3646) : Theme.mix(Theme.accent, 0xFFFFFFFF, overButton ? 0.15F : 0.0F);
			RenderUtil.pill(bx, by, bw, 14, Widgets.fade(bg, ga));
			Widgets.textCentered(this.fontRendererObj, label, bx + bw / 2.0F, by + 3, on ? Theme.text : 0xFF0B1220, ga);
			Widgets.text(this.fontRendererObj, total + " modules", x + 8, by + 3, 0xFF5B6575, ga);
			if (over && !overButton) {
				offerTooltip(pack, packTooltip(pack));
			}
		}
		RenderUtil.popClip();
	}

	private static String packTooltip(ModulePacks.Pack pack) {
		StringBuilder b = new StringBuilder();
		List<Module> found = pack.found();
		for (int i = 0; i < found.size(); i++) {
			Module m = found.get(i);
			b.append(i == 0 ? "" : (i % 3 == 0 ? ",\n" : ", ")).append(m.isEnabled() ? "§b" : "§7").append(m.getName());
		}
		b.append(pack.canUndo() ? "\n§8Turn off puts back what Turn on changed." : "\n§8Turn off turns all of these off.");
		return b.toString();
	}

	/** Buttons for screens that match the search, like "Wardrobe" or "Theme Maker". */
	private void drawShortcuts(float mx, float my, float a) {
		this.shortcutBoxes.clear();
		if (this.shortcuts.isEmpty()) {
			return;
		}
		float x = this.contentX + PAD, y = this.gridTop + 2, right = this.winX + this.winW - PAD;
		boolean interactive = !this.closing && !this.panel.isShowing();
		for (Shortcuts.Shortcut sc : this.shortcuts) {
			String label = "Open " + sc.name;
			float w = this.fontRendererObj.getStringWidth(label) + 20;
			if (x + w > right) {
				break;
			}
			boolean over = interactive && Widgets.inside(mx, my, x, y, w, SHORTCUT_H);
			if (over) {
				Widgets.handCursor();
			}
			RenderUtil.pill(x, y, w, SHORTCUT_H, Widgets.fade(Theme.mix(Theme.accent, 0xFFFFFFFF, over ? 0.2F : 0.0F), a));
			RenderUtil.pill(x + 1, y + 1, w - 2, SHORTCUT_H - 2, Widgets.fade(over ? 0xFF16202C : 0xFF101722, a));
			PixelIcons.PLAY.drawCentered(x + 9, y + SHORTCUT_H / 2.0F, 1.0F, Widgets.fade(Theme.accentLight, a));
			Widgets.text(this.fontRendererObj, label, x + 15, y + 4, Theme.text, a);
			this.shortcutBoxes.add(new float[] { x, y, w });
			x += w + 4;
		}
	}

	private float barHandleHeight(float trackH) {
		float viewH = this.gridBottom - this.gridTop;
		return Math.max(16.0F, trackH * viewH / Math.max(viewH, this.gridHeight));
	}

	private void drawToast(float a) {
		if (this.toast == null) {
			return;
		}
		long age = Minecraft.getSystemTime() - this.toastAt;
		if (age > TOAST_MS) {
			this.toast = null;
			return;
		}
		float t = Math.min(Animation.easeOut(age / 150.0F), Animation.clamp01((TOAST_MS - age) / 300.0F)) * a;
		float tw = this.fontRendererObj.getStringWidth(this.toast) + 20;
		float tx = this.centerX - tw / 2.0F, ty = this.winY + this.winH - 26 + (1.0F - t) * 6.0F;
		RenderUtil.shadow(tx, ty, tw, 18, 9.0F, 6.0F, Widgets.fade(0x99000000, t));
		RenderUtil.pill(tx, ty, tw, 18, Widgets.fade(Theme.accent, t));
		RenderUtil.pill(tx + 1, ty + 1, tw - 2, 16, Widgets.fade(0xFF101722, t));
		Widgets.textCentered(this.fontRendererObj, this.toast, this.centerX, ty + 5, Theme.text, t);
	}

	private void drawTooltip(float mx, float my, float a, long now) {
		if (this.tipKeyThisFrame != this.tipKey) {
			this.tipKey = this.tipKeyThisFrame;
			this.tipSince = now;
		}
		this.tipText = this.tipTextThisFrame;
		if (this.tipKey == null || this.tipText == null || this.closing) {
			return;
		}
		long shown = now - this.tipSince - TOOLTIP_DELAY_MS;
		if (shown > 0) {
			boolean below = my < this.contentY; // header buttons: show it under the mouse, not over the buttons
			Widgets.tooltip(this.fontRendererObj, this.tipText, (int) mx, (int) my, (int) (this.winX + this.winW),
					(int) (this.winY + this.winH), below, Animation.easeOut(shown / 120.0F) * a);
		}
	}

	// ---------------- the Themes page ----------------

	private static final String[] THEME_NAMES = { "Aero Glass Dark", "Aero Glass Light", "Minecraft Dark",
			"Minecraft Light" };
	private static final float THEME_PREVIEW_H = 52.0F, THEME_CARD_H = 70.0F, THEME_ROW_H = 34.0F;
	private final Animation.Fader[] themeHover = { new Animation.Fader(120.0F), new Animation.Fader(120.0F),
			new Animation.Fader(120.0F), new Animation.Fader(120.0F) };
	private final Animation.Fader customHover = new Animation.Fader(120.0F);
	private final Animation.Fader animHover = new Animation.Fader(120.0F);
	private final Animation.Fader animOn = new Animation.Fader(160.0F);

	private int themeColumns() {
		return this.contentW - PAD * 2 >= 4 * 80 + 3 * 8 ? 4 : 2;
	}

	private float themeCardW() {
		int cols = themeColumns();
		return (float) Math.floor((this.contentW - PAD * 2 - 8 * (cols - 1)) / cols);
	}

	private float themeCardX(int i) {
		return this.contentX + PAD + (i % themeColumns()) * (themeCardW() + 8);
	}

	private float themeCardY(int i) {
		return this.gridTop + 6 + (i / themeColumns()) * (THEME_CARD_H + 8);
	}

	/** Where the rows under the cards start: Accent Color, then Animations. */
	private float themeRowsY() {
		int rows = (THEME_NAMES.length + themeColumns() - 1) / themeColumns();
		return this.gridTop + 6 + rows * (THEME_CARD_H + 8) + 2;
	}

	private static boolean themeIsCurrent(int i) {
		boolean light = i == 1 || i == 3, glass = i < 2;
		return net.aeroclient.theme.Theme.lightMode == light && net.aeroclient.gui.AeroButtonStyle.enabled == glass;
	}

	private float swatchX(int i) {
		float right = this.winX + this.winW - PAD - 8 - customW() - 10;
		return right - (Theme.ACCENT_COLORS.length - 1 - i) * 15;
	}

	private float customW() {
		return this.fontRendererObj.getStringWidth("Custom...") + 12;
	}

	private void drawThemes(float mx, float my, float a, float ga) {
		boolean interactive = !this.closing && !this.panel.isShowing();
		float cw = themeCardW();
		for (int i = 0; i < THEME_NAMES.length; i++) {
			float x = themeCardX(i), y = themeCardY(i);
			boolean over = interactive && Widgets.inside(mx, my, x, y, cw, THEME_CARD_H);
			float h = this.themeHover[i].update(over);
			boolean cur = themeIsCurrent(i);
			if (over) {
				Widgets.handCursor();
			}
			int edge = cur ? Theme.accent : Theme.mix(0xFF29323F, 0xFF3D4A5E, h);
			Widgets.panel(x, y - h * 1.5F, cw, THEME_CARD_H, 7.0F, edge, Theme.mix(0xFF1A222D, 0xFF202A37, h),
					0xFF141A22, 4.0F, cur ? Widgets.fade(Theme.accent, 0.18F) : 0, ga);
			drawThemePreview(i, x + 5, y + 5 - h * 1.5F, cw - 10, THEME_PREVIEW_H - 6, ga);
			Widgets.textCentered(this.fontRendererObj, TextUtil.trim(this.fontRendererObj, THEME_NAMES[i], (int) cw - 6),
					x + cw / 2.0F, y + THEME_PREVIEW_H + 4 - h * 1.5F, cur ? Theme.accentLight : Theme.text, ga);
		}

		// Accent Color
		float rx = this.contentX + PAD, rw = this.contentW - PAD * 2, ry = themeRowsY();
		Widgets.panel(rx, ry, rw, THEME_ROW_H - 4, 7.0F, 0xFF29323F, 0xFF1A222D, 0xFF141A22, 3.0F, 0, ga);
		PixelIcons.PALETTE.draw(rx + 9, ry + 11, 1.0F, Widgets.fade(Theme.accentLight, ga));
		Widgets.text(this.fontRendererObj, "Accent Color", rx + 24, ry + 6, Theme.text, ga);
		Widgets.text(this.fontRendererObj, TextUtil.trim(this.fontRendererObj, "The color of buttons, switches and highlights",
				(int) (swatchX(0) - rx - 34)), rx + 24, ry + 16, Theme.textFaded, ga);
		int sel = Theme.accentPresetIndex();
		for (int i = 0; i < Theme.ACCENT_COLORS.length; i++) {
			float sx = swatchX(i), sy = ry + 15;
			boolean over = interactive && Widgets.inside(mx, my, sx - 6, sy - 6, 12, 12);
			if (over) {
				Widgets.handCursor();
				offerTooltip("swatch" + i, Theme.ACCENT_NAMES[i]);
			}
			if (i == sel) {
				RenderUtil.circle(sx, sy, 6.5F, Widgets.fade(0xFFFFFFFF, ga));
			}
			RenderUtil.circle(sx, sy, over ? 5.5F : 5.0F, Widgets.fade(Theme.ACCENT_COLORS[i], ga));
		}
		float bx = this.winX + this.winW - PAD - 8 - customW(), by = ry + 8;
		boolean overCustom = interactive && Widgets.inside(mx, my, bx, by, customW(), 14);
		float ch = this.customHover.update(overCustom);
		if (overCustom) {
			Widgets.handCursor();
			offerTooltip("custom", "The Theme Maker: any color, panel tints and more");
		}
		RenderUtil.roundedRect(bx, by, customW(), 14, 5.0F,
				Widgets.fade(sel < 0 ? Theme.accent : Theme.mix(0xFF29323F, 0xFF3D4A5E, ch), ga));
		Widgets.textCentered(this.fontRendererObj, "Custom...", bx + customW() / 2.0F, by + 3, 0xFFFFFFFF, ga);

		// Animations
		float ay = ry + THEME_ROW_H;
		Widgets.panel(rx, ay, rw, THEME_ROW_H - 4, 7.0F, 0xFF29323F, 0xFF1A222D, 0xFF141A22, 3.0F, 0, ga);
		PixelIcons.PLAY.draw(rx + 9, ay + 11, 1.0F, Widgets.fade(Theme.accentLight, ga));
		Widgets.text(this.fontRendererObj, "Animations", rx + 24, ay + 6, Theme.text, ga);
		Widgets.text(this.fontRendererObj, TextUtil.trim(this.fontRendererObj,
				"Smooth sliding and fading in Aero's menus (off: everything snaps)", (int) rw - 60), rx + 24, ay + 16,
				Theme.textFaded, ga);
		float swx = rx + rw - 10 - Widgets.SWITCH_W, swy = ay + 10;
		boolean overSwitch = interactive && Widgets.inside(mx, my, swx - 3, swy - 3, Widgets.SWITCH_W + 6, Widgets.SWITCH_H + 6);
		if (overSwitch) {
			Widgets.handCursor();
		}
		Widgets.drawSwitch(swx, swy, this.animOn.update(Animation.enabled), this.animHover.update(overSwitch), ga);
	}

	/** A tiny picture of the menu in one of the four looks (drawn in its real colors, even in light mode). */
	private void drawThemePreview(int i, float x, float y, float w, float h, float a) {
		boolean light = i == 1 || i == 3, glass = i < 2;
		Theme.pause();
		try {
			int bg = light ? 0xFFF1F4F8 : 0xFF141A22, side = light ? 0xFFE2E8F0 : 0xFF0E1218;
			int tile = light ? 0xFFFFFFFF : 0xFF1F2834, line = light ? 0xFFCBD5E1 : 0xFF2B3646;
			float r = glass ? 5.0F : 0.0F;
			if (glass) {
				RenderUtil.roundedRect(x, y, w, h, r, Widgets.fade(bg, a));
				RenderUtil.roundedRect(x + 2, y + 2, w * 0.28F, h - 4, 4.0F, Widgets.fade(side, a));
			} else {
				RenderUtil.rect(x, y, x + w, y + h, Widgets.fade(line, a));
				RenderUtil.rect(x + 1, y + 1, x + w - 1, y + h - 1, Widgets.fade(bg, a));
				RenderUtil.rect(x + 2, y + 2, x + 2 + w * 0.28F, y + h - 2, Widgets.fade(side, a));
			}
			// the sidebar's lines (the first is the "Edit HUD" button)
			float sx = x + 5, sw = w * 0.28F - 6;
			for (int k = 0; k < 5; k++) {
				float ly = y + 6 + k * 7;
				int c = k == 0 ? Theme.accent : k == 1 ? Theme.mix(Theme.accent, bg, 0.6F) : line;
				if (glass) {
					RenderUtil.roundedRect(sx, ly, sw, k == 0 ? 5 : 3, 1.5F, Widgets.fade(c, a));
				} else {
					RenderUtil.rect(sx, ly, sx + sw, ly + (k == 0 ? 5 : 3), Widgets.fade(c, a));
				}
			}
			// the tiles: a picture and a name bar
			float gx = x + w * 0.28F + 6, gw = w - (gx - x) - 4;
			float tw = (gw - 4) / 3.0F, th = (h - 12) / 2.0F;
			for (int k = 0; k < 6; k++) {
				float tx = gx + (k % 3) * (tw + 2), ty = y + 4 + (k / 3) * (th + 3);
				int bar = k % 2 == 0 ? Theme.accent : line;
				if (glass) {
					RenderUtil.roundedRect(tx, ty, tw, th, 3.0F, Widgets.fade(tile, a));
					RenderUtil.roundedRect(tx + 1.5F, ty + th - 5, tw - 3, 3.5F, 1.5F, Widgets.fade(bar, a));
				} else { // square, with the Minecraft button's light and dark edges
					RenderUtil.rect(tx, ty, tx + tw, ty + th, Widgets.fade(light ? 0xFF9CA3AF : 0xFF3A3A3A, a));
					RenderUtil.rect(tx + 1, ty + 1, tx + tw - 1, ty + th - 1, Widgets.fade(tile, a));
					RenderUtil.rect(tx + 1, ty + th - 5, tx + tw - 1, ty + th - 1.5F, Widgets.fade(bar, a));
				}
			}
		} finally {
			Theme.resume();
		}
	}

	private void themesClicked(float mx, float my) {
		float cw = themeCardW();
		for (int i = 0; i < THEME_NAMES.length; i++) {
			if (Widgets.inside(mx, my, themeCardX(i), themeCardY(i), cw, THEME_CARD_H)) {
				Theme.lightMode = i == 1 || i == 3;
				net.aeroclient.gui.AeroButtonStyle.enabled = i < 2;
				Theme.themeChanged();
				net.aeroclient.config.ConfigManager.markDirty();
				Widgets.click(1.0F);
				showToast(THEME_NAMES[i]);
				return;
			}
		}
		float ry = themeRowsY();
		for (int i = 0; i < Theme.ACCENT_COLORS.length; i++) {
			if (Widgets.inside(mx, my, swatchX(i) - 6, ry + 9, 12, 12)) {
				Theme.setAccent(Theme.ACCENT_COLORS[i]);
				net.aeroclient.config.ConfigManager.markDirty();
				Widgets.click(1.0F);
				return;
			}
		}
		float bx = this.winX + this.winW - PAD - 8 - customW();
		if (Widgets.inside(mx, my, bx, ry + 8, customW(), 14)) {
			Widgets.click(1.0F);
			this.mc.displayGuiScreen(new net.aeroclient.gui.AeroThemeScreen(this));
			return;
		}
		float rx = this.contentX + PAD, rw = this.contentW - PAD * 2, ay = ry + THEME_ROW_H;
		if (Widgets.inside(mx, my, rx, ay, rw, THEME_ROW_H - 4)) {
			Animation.enabled = !Animation.enabled;
			net.aeroclient.config.ConfigManager.markDirty();
			Widgets.click(Animation.enabled ? 1.1F : 0.9F);
		}
	}

	// ---------------- mouse ----------------

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		if (this.closing) {
			return;
		}
		float mx = toLocalX(mouseX), my = toLocalY(mouseY);

		if (this.panel.overlayClicked(mx, my)) {
			return; // closed a dropdown or cancelled "press a key"
		}

		// header
		if (mouseButton == 0) {
			if (overClose(mx, my)) {
				Widgets.click(1.0F);
				close();
				return;
			}
			if (overArrow(false, mx, my)) {
				Widgets.click(1.0F);
				goBack();
				return;
			}
			if (overArrow(true, mx, my)) {
				Widgets.click(1.0F);
				goForward();
				return;
			}
			if (overClear(mx, my)) {
				this.search.setText("");
				onSearchChanged();
				Widgets.click(1.0F);
				return;
			}
			if (Widgets.inside(mx, my, this.searchX, this.searchY, this.searchW, 16)) {
				this.search.mouseClicked((int) mx, (int) my, mouseButton); // move the text cursor
				return;
			}
		}

		// sidebar
		if (mx < this.contentX) {
			if (mouseButton == 0) {
				if (Widgets.inside(mx, my, hudX(), hudY(), hudW(), 16)) {
					Widgets.click(1.0F);
					this.mc.displayGuiScreen(new HudEditorScreen(this));
					return;
				}
				int n = navAt(mx, my);
				if (n >= 0) {
					Widgets.click(1.0F);
					navClicked(n);
				}
			}
			return;
		}

		// a module's settings: clicks go to them
		if (this.panel.isOpen()) {
			if (this.panel.contains(mx, my)) {
				this.panel.mouseClicked(mx, my, mouseButton);
			}
			return;
		}

		// chips
		if (!showingPacks() && !showingThemes() && mouseButton == 0) {
			int c = chipAt(mx, my);
			if (c >= 0) {
				this.pendingChip = c; // (picked when let go, unless the row was dragged)
				this.chipDragX = mx;
				this.chipDragScroll = this.chipScrollTarget;
				this.chipDragged = false;
				return;
			}
		}

		// scrollbar
		if (this.maxScroll > 0.5F && mouseButton == 0) {
			float trackX = this.winX + this.winW - 6, trackTop = this.gridTop + 2, trackH = this.gridBottom - this.gridTop - 4;
			if (Widgets.inside(mx, my, trackX - 3, trackTop, 9, trackH)) {
				float handleH = barHandleHeight(trackH);
				float handleY = trackTop + (trackH - handleH) * (this.scroll / this.maxScroll);
				this.barGrab = (my >= handleY && my < handleY + handleH) ? my - handleY : handleH / 2.0F;
				this.draggingBar = true;
				dragBar(my);
				return;
			}
		}

		// search shortcuts
		if (mouseButton == 0) {
			for (int i = 0; i < this.shortcutBoxes.size() && i < this.shortcuts.size(); i++) {
				float[] box = this.shortcutBoxes.get(i);
				if (Widgets.inside(mx, my, box[0], box[1], box[2], SHORTCUT_H)) {
					Widgets.click(1.0F);
					this.shortcuts.get(i).open(this);
					return;
				}
			}
		}

		// themes
		if (showingThemes()) {
			if (mouseButton == 0 && isInGrid(mx, my)) {
				themesClicked(mx, my);
			}
			return;
		}

		// packs
		if (showingPacks() && isInGrid(mx, my) && mouseButton == 0) {
			for (int i = 0; i < ModulePacks.PACKS.length; i++) {
				float x = this.packX[i], y = this.packY[i] - this.scroll;
				if (!Widgets.inside(mx, my, x, y, this.packW, PACK_H)) {
					continue;
				}
				ModulePacks.Pack pack = ModulePacks.PACKS[i];
				String label = pack.isOn() ? "Turn off" : "Turn on";
				float bw = this.fontRendererObj.getStringWidth(label) + 16;
				if (Widgets.inside(mx, my, x + this.packW - bw - 7, y + PACK_H - 20, bw, 14)) {
					Widgets.click(1.0F);
					if (pack.isOn()) {
						int n = pack.turnOff();
						showToast(pack.name + " Pack off (" + n + (n == 1 ? " module)" : " modules)"));
					} else {
						int n = pack.turnOn();
						showToast(pack.name + " Pack on (" + n + (n == 1 ? " module" : " modules") + " turned on)");
					}
				}
				return;
			}
			return;
		}

		// tiles
		if (isInGrid(mx, my) && my >= cardsTop()) {
			for (int i = 0; i < this.shownCards.size(); i++) {
				ModuleCard card = this.shownCards.get(i);
				if (!card.isOver(mx, my, this.scroll)) {
					continue;
				}
				if (mouseButton == 0 && card.isOverStar(mx, my, this.scroll) && !card.isOverGear(mx, my, this.scroll)) {
					boolean fav = Favorites.toggle(card.module);
					Widgets.click(fav ? 1.2F : 0.8F);
					showToast(fav ? card.module.getName() + " added to Favorites"
							: card.module.getName() + " removed from Favorites");
					if (this.category == Category.FAVORITES && this.query.isEmpty()) {
						refilter(false);
					}
				} else if (mouseButton == 1 || (mouseButton == 0 && card.isOverGear(mx, my, this.scroll))
						|| (mouseButton == 0 && card.matchedSetting != null)) {
					go(new View(this.page, this.category, this.query, card.module));
					if (card.matchedSetting != null) {
						this.panel.open(card.module, card.matchedSetting);
					}
					Widgets.click(1.0F);
				} else if (mouseButton == 0) {
					card.module.toggle();
					Widgets.click(card.module.isEnabled() ? 1.1F : 0.9F);
				}
				return;
			}
		}
	}

	private void dragBar(float my) {
		float trackTop = this.gridTop + 2, trackH = this.gridBottom - this.gridTop - 4;
		float handleH = barHandleHeight(trackH);
		float f = Animation.clamp01((my - this.barGrab - trackTop) / Math.max(1.0F, trackH - handleH));
		this.scrollTarget = this.scroll = f * this.maxScroll;
	}

	@Override
	protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
		float mx = toLocalX(mouseX), my = toLocalY(mouseY);
		if (this.pendingChip >= 0) { // drag the chips sideways to see the rest (on phones they don't all fit)
			float dx = mx - this.chipDragX;
			if (Math.abs(dx) > 5.0F) {
				this.chipDragged = true;
			}
			if (this.chipDragged) {
				this.chipScrollTarget = Math.max(0.0F, Math.min(this.chipMax, this.chipDragScroll - dx));
				this.chipScroll = this.chipScrollTarget;
			}
			return;
		}
		if (this.draggingBar) {
			dragBar(my);
		} else {
			this.panel.mouseDragged(mx, my);
		}
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int state) {
		if (this.pendingChip >= 0) {
			int c = this.pendingChip;
			this.pendingChip = -1;
			if (!this.chipDragged && c < CHIPS.length) {
				Widgets.click(1.0F);
				selectCategory(CHIPS[c]);
			}
		}
		this.draggingBar = false;
		this.panel.mouseReleased();
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		if (wheel == 0 || this.closing) {
			return;
		}
		int direction = wheel > 0 ? 1 : -1;
		float mx = toLocalX(Mouse.getEventX() * this.width / (float) this.mc.displayWidth);
		float my = toLocalY(this.height - Mouse.getEventY() * this.height / (float) this.mc.displayHeight - 1);
		if (this.panel.mouseWheel(mx, my, direction)) {
			return;
		}
		if (this.panel.isOpen()) {
			return;
		}
		if (!showingPacks() && !showingThemes() && this.chipMax > 0.0F && my >= chipsY() - 2 && my < chipsY() + CHIP_H + 2
				&& mx >= this.contentX) {
			this.chipScrollTarget = Math.max(0.0F, Math.min(this.chipMax, this.chipScrollTarget - direction * 40.0F));
			return;
		}
		if (isInGrid(mx, my)) {
			this.scrollTarget = Math.max(0, Math.min(this.maxScroll, this.scrollTarget - direction * 34.0F));
		}
	}

	// ---------------- keyboard ----------------

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (this.closing) {
			return;
		}
		boolean repeat = Keyboard.isRepeatEvent();
		if (this.panel.textTyped(typedChar, keyCode)) {
			return; // typing in a text setting (like Auto GG's message)
		}
		if (keyCode != 0 && !repeat && this.panel.keyTyped(keyCode)) {
			return; // a key button was waiting for a key
		}
		if (this.panel.getListening() != null) {
			return; // still waiting for a real key (this was just a typed letter)
		}
		if (keyCode == MENU_KEY) {
			if (!repeat) {
				close();
			}
			return;
		}
		if (keyCode == 1) { // Escape steps back one thing at a time
			if (repeat) {
				return;
			}
			if (this.panel.getOpenDropdown() != null) {
				this.panel.setOpenDropdown(null);
			} else if (this.panel.isOpen()) {
				goBack();
			} else if (!this.query.isEmpty()) {
				this.search.setText("");
				onSearchChanged();
			} else {
				close();
			}
			return;
		}
		if (this.search.textboxKeyTyped(typedChar, keyCode)) {
			onSearchChanged();
		}
	}

	private void onSearchChanged() {
		String text = this.search.getText();
		if (!text.equals(this.query)) {
			this.query = text;
			refilter(true);
			if (!text.isEmpty() && this.panel.isOpen()) {
				this.panel.close();
			}
		}
	}

	@Override
	public void updateScreen() {
		this.search.updateCursorCounter();
	}

	@Override
	public void onGuiClosed() {
		Keyboard.enableRepeatEvents(false);
		this.panel.cancelInput();
		lastCategory = this.category;
		lastPage = this.page;
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}
}
