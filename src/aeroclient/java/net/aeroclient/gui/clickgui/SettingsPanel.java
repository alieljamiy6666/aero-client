package net.aeroclient.gui.clickgui;

import java.util.ArrayList;
import java.util.List;

import net.aeroclient.module.Module;
import net.aeroclient.module.setting.Setting;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.minecraft.client.gui.FontRenderer;

/**
 * The panel that slides in from the right when you click a module's gear.
 * It shows the module's name, an on/off switch, its description, and one row
 * per setting, plus "Toggle Key" at the top and "Reset to defaults" at the
 * bottom. Long lists scroll smoothly with the mouse wheel.
 *
 * Settings with a "show only when" rule appear and disappear as you change
 * the setting they depend on.
 */
public final class SettingsPanel {

	private static final float HEADER_H = 26.0F;
	private static final float ROW_GAP = 2.0F;
	/** The description line under each setting. */
	private static final float DESC_H = 10.0F;
	private static final float TAB_H = 15.0F;
	/** A heading above a group of settings ("POSITION", "VISIBILITY"...). */
	private static final float SECTION_H = 14.0F;

	private final PanelHost gui;
	private final List<SettingRow> rows = new ArrayList<>();
	private final Animation.Fader slide = new Animation.Fader(200.0F);
	private final Animation.Fader backHover = new Animation.Fader(120.0F);
	private final Animation.Fader switchHover = new Animation.Fader(120.0F);
	private final Animation.Fader moduleOn = new Animation.Fader(150.0F);

	private Module module;
	private boolean open = false;

	// tabs (like "General", "Players", "Mobs"): shown when a module has more than one
	private final List<String> tabs = new ArrayList<>();
	private String tab = "General";
	private String generalName = "General"; // what the first tab is called ("Settings" in the HUD Design Studio)
	// the HUD Design Studio's look: no back/name/switch header, room at the top for the studio's own title
	private boolean showHeader = true;
	private float topInset = 0.0F;
	private String filter = ""; // only settings whose name has this (the studio's search box)
	private final List<float[]> tabBoxes = new ArrayList<>();

	// where the gui wants the panel (set every frame) and where it actually is (while sliding)
	private float x, y, w, h, drawX;
	private float rowsTop, rowsBottom;
	private float scroll, scrollTarget, maxScroll;

	private List<String> descLines = new ArrayList<>();
	private float descWidth = -1.0F;

	private SettingRow highlight; // a setting found by searching: it glows for a moment
	private long highlightAt;

	private SettingRow dragging;
	private KeybindRow listening;
	private TextRow editing;
	private DropdownRow openDropdown;

	public SettingsPanel(PanelHost gui) {
		this.gui = gui;
	}

	// ---------------- opening and closing ----------------

	public void open(Module module) {
		if (this.module != module) {
			this.module = module;
			this.rows.clear();
			this.rows.add(new KeybindRow(this, "Toggle Key", "The key that turns " + module.getName() + " on and off.",
					null, module::getKeybind, module::setKeybind));
			for (Setting<?> s : module.getSettings()) {
				SettingRow row = SettingRow.create(this, s);
				if (row != null) {
					this.rows.add(row);
				}
			}
			boolean headings = false;
			for (Setting<?> s : module.getSettings()) {
				headings |= s.getSection() != null;
			}
			if (headings) { // the toggle key goes with the module's own settings, after the headed groups
				SettingRow key = this.rows.remove(0);
				int at = this.rows.size();
				for (int i = 0; i < this.rows.size(); i++) {
					SettingRow r = this.rows.get(i);
					if (r.setting != null && r.setting.getSection() == null && "General".equals(r.setting.getTab())) {
						at = i;
						break;
					}
				}
				this.rows.add(at, key);
			}
			this.rows.add(new ResetRow(this, module));
			this.tabs.clear();
			this.tabs.addAll(module.getTabs());
			this.tab = this.tabs.get(0);
			this.scroll = this.scrollTarget = 0.0F;
			this.descWidth = -1.0F;
			this.moduleOn.snap(module.isEnabled());
		}
		this.open = true;
		cancelInput();
	}

	/** Opens a module's settings and points out one setting (from searching for it). */
	public void open(Module module, String settingName) {
		open(module);
		this.highlight = null;
		if (settingName == null) {
			return;
		}
		for (SettingRow row : this.rows) {
			if (row.setting != null && row.setting.getName().equals(settingName)) {
				this.tab = row.setting.getTab(); // its tab first
			}
		}
		float offset = 0.0F;
		String prev = null;
		boolean headings = tabHasHeadings();
		for (SettingRow row : this.rows) {
			if (!shown(row)) {
				continue;
			}
			String sec = sectionOf(row, headings);
			if (sec != null && !sec.equals(prev)) {
				offset += SECTION_H;
			}
			if (sec != null) {
				prev = sec;
			}
			if (row.setting != null && row.setting.getName().equals(settingName)) {
				this.highlight = row;
				this.highlightAt = net.minecraft.client.Minecraft.getSystemTime();
				this.scroll = this.scrollTarget = Math.max(0.0F, offset - 20.0F); // clamped when drawn
				return;
			}
			offset += rowHeight(row) + ROW_GAP;
		}
	}

	/** Calls the first tab something else (the HUD Design Studio says "Settings", like OneClient). */
	public void setGeneralTabName(String name) {
		this.generalName = name;
	}

	/** Hides the back arrow, name, switch and description (the HUD Design Studio draws its own title). */
	public void setShowHeader(boolean show) {
		this.showHeader = show;
	}

	/** Leaves this much room at the top of the panel for the host to draw in. */
	public void setTopInset(float inset) {
		this.topInset = inset;
	}

	/** Shows only settings whose name contains this (empty for all). */
	public void setFilter(String text) {
		String f = text == null ? "" : text.trim().toLowerCase();
		if (!f.equals(this.filter)) {
			this.filter = f;
			this.scroll = this.scrollTarget = 0.0F;
		}
	}

	/** Where the panel is drawn this frame (it slides in from the side). */
	public float getDrawX() {
		return this.drawX;
	}

	/** Shows one tab, if the module has it (like "Designer"). */
	public void showTab(String name) {
		if (this.tabs.contains(name) && !name.equals(this.tab)) {
			this.tab = name;
			this.scroll = this.scrollTarget = 0.0F;
			cancelInput();
		}
	}

	/**
	 * Escape inside the panel: closes an open dropdown or stops waiting for a
	 * key or for typing. True if there was something to close.
	 */
	public boolean dismissOverlay() {
		if (this.openDropdown != null || this.listening != null || this.editing != null) {
			cancelInput();
			return true;
		}
		return false;
	}

	/** True if the row is on the tab that's showing (and its "show only when" rule allows it). */
	private boolean shown(SettingRow row) {
		if (!row.isVisible()) {
			return false;
		}
		if (!this.filter.isEmpty()) { // searching: every tab, matching names only
			return row.setting != null && row.setting.getName().toLowerCase().contains(this.filter);
		}
		if (this.tabs.size() <= 1) {
			return true;
		}
		if (row instanceof ResetRow) {
			return true; // "Reset to defaults" is on every tab
		}
		return row.setting == null ? this.tab.equals(this.tabs.get(0)) : row.setting.getTab().equals(this.tab);
	}

	/** True when some setting on the tab that's showing has a heading. */
	private boolean tabHasHeadings() {
		for (SettingRow row : this.rows) {
			if (row.setting != null && row.setting.getSection() != null && shown(row)) {
				return true;
			}
		}
		return false;
	}

	/** The heading a row sits under (rows without one go under "GENERAL" when others have one). */
	private static String sectionOf(SettingRow row, boolean headings) {
		if (row instanceof ResetRow || !headings) {
			return null;
		}
		String s = row.setting == null ? null : row.setting.getSection();
		return s != null ? s : "GENERAL";
	}

	/** A row's height plus the description line under it. */
	private float rowHeight(SettingRow row) {
		return row.getHeight() + (row.description.isEmpty() ? 0.0F : DESC_H);
	}

	public void close() {
		this.open = false;
		cancelInput();
	}

	/** Stops any drag, key listening or open dropdown. */
	public void cancelInput() {
		if (this.dragging != null) {
			this.dragging.mouseReleased();
			this.dragging = null;
		}
		this.listening = null;
		if (this.editing != null) {
			this.editing.stopEditing();
		}
		setOpenDropdown(null);
	}

	public boolean isOpen() {
		return this.open;
	}

	/** True while the panel is open or still sliding away. */
	public boolean isShowing() {
		return this.module != null && (this.open || this.slide.get() > 0.0F);
	}

	public float getProgress() {
		return this.slide.get();
	}

	public Module getModule() {
		return this.module;
	}

	/** True when the rows should react to the mouse (open, not animating away, nothing on top). */
	boolean isInteractive() {
		return this.open && this.listening == null && this.openDropdown == null && !this.gui.isClosing();
	}

	// ---------------- state the rows use ----------------

	void setDragging(SettingRow row) {
		this.dragging = row;
	}

	public KeybindRow getListening() {
		return this.listening;
	}

	void setListening(KeybindRow row) {
		this.listening = row;
	}

	/** The text box being typed in, or null. */
	TextRow getEditing() {
		return this.editing;
	}

	void setEditing(TextRow row) {
		if (this.editing != null && this.editing != row) {
			TextRow old = this.editing;
			this.editing = null;
			old.stopEditing();
		}
		this.editing = row;
	}

	public DropdownRow getOpenDropdown() {
		return this.openDropdown;
	}

	public void setOpenDropdown(DropdownRow row) {
		if (this.openDropdown != null && this.openDropdown != row) {
			this.openDropdown.resetAnimation();
		}
		this.openDropdown = row;
	}

	float getTop() {
		return this.rowsTop;
	}

	float getBottom() {
		return this.rowsBottom;
	}

	/** How far to move toward a target this frame, for smooth (time-based) gliding. */
	float smoothing(float speed) {
		return this.gui.smoothing(speed);
	}

	// ---------------- layout and drawing ----------------

	public void setBounds(float x, float y, float w, float h) {
		this.x = x;
		this.y = y;
		this.w = w;
		this.h = h;
	}

	public boolean contains(float mx, float my) {
		return isShowing() && Widgets.inside(mx, my, this.drawX, this.y, this.w, this.h);
	}

	private float backX() {
		return this.drawX + 14.0F;
	}

	private float switchX() {
		return this.drawX + this.w - Widgets.SWITCH_W - 10.0F;
	}

	private boolean overBack(float mx, float my) {
		return Widgets.inside(mx, my, this.drawX + 4, this.y + 4, 20, 18);
	}

	private boolean overSwitch(float mx, float my) {
		return Widgets.inside(mx, my, switchX() - 4, this.y + 4, Widgets.SWITCH_W + 8, 18);
	}

	public void draw(FontRenderer font, float mx, float my, float alpha) {
		float p = this.slide.update(this.open);
		if (this.module == null || p <= 0.0F) {
			if (!this.open) {
				this.module = null;
			}
			return;
		}
		float a = alpha * p;
		this.drawX = this.x + (1.0F - p) * 26.0F;
		float px = this.drawX, py = this.y, pw = this.w, ph = this.h;

		Widgets.panel(px, py, pw, ph, 9.0F, 0xFF2B3646, 0xFF171E29, 0xFF10151C, 12.0F, 0, a);

		boolean interactive = isInteractive();
		float divY;
		if (this.showHeader) {
		// header: back arrow, name, on/off switch
		float bh = this.backHover.update(interactive && overBack(mx, my));
		if (bh > 0.01F) {
			RenderUtil.circle(backX(), py + 13, 8.0F, Widgets.fade(0x1FFFFFFF, bh * a));
		}
		PixelIcons.BACK.drawCentered(backX(), py + 13, 1.0F, Widgets.fade(Theme.mix(Theme.textFaded, 0xFFFFFFFF, bh), a));
		float on = this.moduleOn.update(this.module.isEnabled());
		int nameColor = Theme.mix(0xFFFFFFFF, Theme.accentLight, on);
		Widgets.text(font, TextUtil.trim(font, this.module.getName(), (int) (pw - 64)), px + 26, py + 9, nameColor, a);
		float sh = this.switchHover.update(interactive && overSwitch(mx, my));
		Widgets.drawSwitch(switchX(), py + 8, on, sh, a);
		if (interactive && (overBack(mx, my) || overSwitch(mx, my))) {
			Widgets.handCursor();
		}

		// description, wrapped to the panel's width (worked out again only when the width changes)
		float textW = pw - 24;
		if (textW != this.descWidth) {
			this.descWidth = textW;
			this.descLines = font.listFormattedStringToWidth(this.module.getDescription(), (int) textW);
			if (this.descLines.size() > 3) {
				this.descLines = new ArrayList<>(this.descLines.subList(0, 3));
			}
		}
		float dy = py + HEADER_H;
		for (int i = 0; i < this.descLines.size(); i++) {
			Widgets.text(font, this.descLines.get(i), px + 12, dy + i * 10, Theme.textFaded, a);
		}
		divY = dy + this.descLines.size() * 10 + 3;
		RenderUtil.rect(px + 10, divY, px + pw - 10, divY + 1, Widgets.fade(0x1AFFFFFF, a));
		} else {
			divY = py + this.topInset - 5;
		}

		// tabs, when the module has more than one
		this.tabBoxes.clear();
		float tabsBottom = divY;
		if (this.tabs.size() > 1 && this.filter.isEmpty()) {
			float tx = px + 10, ty = divY + 5;
			for (String t : this.tabs) {
				String label = "General".equals(t) ? this.generalName : t;
				PixelIcons.Icon icon = "Settings".equals(label) ? PixelIcons.GEAR : "Designer".equals(label) ? PixelIcons.PALETTE : null;
				float tw = font.getStringWidth(label) + 14 + (icon != null ? 11 : 0);
				if (tx + tw > px + pw - 10) {
					tx = px + 10; // wrap to another line
					ty += TAB_H + 3;
				}
				boolean sel = t.equals(this.tab);
				boolean over = interactive && Widgets.inside(mx, my, tx, ty, tw, TAB_H);
				if (over && !sel) {
					Widgets.handCursor();
				}
				RenderUtil.roundedRect(tx, ty, tw, TAB_H, 5.0F, Widgets.fade(sel ? Theme.accent
						: over ? 0x33FFFFFF : 0x14FFFFFF, a));
				int tc = sel ? 0xFFFFFFFF : 0xFFB8C2D0;
				if (icon != null) {
					icon.draw(tx + 7, ty + 4, 1.0F, Widgets.fade(tc, a));
					Widgets.text(font, label, tx + 18, ty + 4, tc, a);
				} else {
					Widgets.textCentered(font, label, tx + tw / 2.0F, ty + 4, tc, a);
				}
				this.tabBoxes.add(new float[] { tx, ty, tw });
				tx += tw + 4;
			}
			tabsBottom = ty + TAB_H + 2;
		}

		// rows (scrolling, clipped to the panel)
		this.rowsTop = tabsBottom + 2;
		this.rowsBottom = py + ph - 4;
		float viewH = this.rowsBottom - this.rowsTop;
		float total = contentHeight();
		this.maxScroll = Math.max(0.0F, total - viewH);
		this.scrollTarget = Math.max(0.0F, Math.min(this.maxScroll, this.scrollTarget));
		this.scroll += (this.scrollTarget - this.scroll) * smoothing(16.0F);
		boolean bar = this.maxScroll > 0.5F;
		float rowX = px + 12, rowW = pw - 24 - (bar ? 4 : 0);

		RenderUtil.pushClip(px + 1, this.rowsTop, px + pw - 1, this.rowsBottom);
		float ry = this.rowsTop + 4 - this.scroll;
		boolean mouseInRows = my >= this.rowsTop && my < this.rowsBottom;
		float rmx = mouseInRows ? mx : -10000.0F, rmy = mouseInRows ? my : -10000.0F;
		String prevSection = null;
		boolean headings = tabHasHeadings();
		for (int i = 0; i < this.rows.size(); i++) {
			SettingRow row = this.rows.get(i);
			if (!shown(row)) {
				continue;
			}
			String sec = sectionOf(row, headings);
			if (sec != null && !sec.equals(prevSection)) { // a heading above this group
				if (ry + SECTION_H > this.rowsTop - 2 && ry < this.rowsBottom + 2) {
					Widgets.text(font, sec, rowX, ry + 3, 0xFF6B7585, a);
					RenderUtil.rect(rowX + font.getStringWidth(sec) + 5, ry + 6.5F, rowX + rowW, ry + 7.5F,
							Widgets.fade(0x12FFFFFF, a));
				}
				ry += SECTION_H;
			}
			if (sec != null) {
				prevSection = sec;
			}
			row.x = rowX;
			row.y = ry;
			row.w = rowW;
			float rh = rowHeight(row);
			if (ry + rh > this.rowsTop - 2 && ry < this.rowsBottom + 2) {
				if (row == this.highlight) {
					long age = net.minecraft.client.Minecraft.getSystemTime() - this.highlightAt;
					float glow = age < 600L ? 1.0F : Animation.clamp01(1.0F - (age - 600L) / 1400.0F);
					if (glow > 0.0F) {
						RenderUtil.roundedRect(rowX - 4, ry - 1, rowW + 8, rh + 2, 5.0F,
								Widgets.fade(Theme.accent, 0.22F * glow * a));
					} else {
						this.highlight = null;
					}
				}
				row.draw(font, rmx, rmy, a);
				if (!row.description.isEmpty()) { // the line explaining it, under the row
					Widgets.text(font, TextUtil.trim(font, row.description, (int) rowW), rowX, ry + row.getHeight() - 1,
							0xFF6B7585, a);
				}
				if (interactive && row.isOverLine(rmx, rmy)) {
					this.gui.offerTooltip(row, row.getTooltip());
				}
			}
			ry += rh + ROW_GAP;
		}
		if (!this.filter.isEmpty() && ry == this.rowsTop + 4 - this.scroll) {
			Widgets.text(font, "No settings found", rowX, ry + 2, Theme.textFaded, a);
		}
		RenderUtil.popClip();

		if (bar) {
			float trackH = viewH - 8;
			float handleH = Math.max(14.0F, trackH * viewH / total);
			float handleY = this.rowsTop + 4 + (trackH - handleH) * (this.scroll / this.maxScroll);
			RenderUtil.pill(px + pw - 8, this.rowsTop + 4, 3, trackH, Widgets.fade(0x1AFFFFFF, a));
			RenderUtil.pill(px + pw - 8, handleY, 3, handleH, Widgets.fade(Theme.accent, 0.8F * a));
		}

		if (this.openDropdown != null) {
			this.openDropdown.drawList(font, mx, my, a);
		}
	}

	private float contentHeight() {
		float total = 8.0F;
		String prev = null;
		boolean headings = tabHasHeadings();
		for (int i = 0; i < this.rows.size(); i++) {
			SettingRow row = this.rows.get(i);
			if (shown(row)) {
				String sec = sectionOf(row, headings);
				if (sec != null && !sec.equals(prev)) {
					total += SECTION_H;
				}
				if (sec != null) {
					prev = sec;
				}
				total += rowHeight(row) + ROW_GAP;
			}
		}
		if (total <= 8.0F && !this.filter.isEmpty()) {
			total += 12.0F; // room for "No settings found"
		}
		return total;
	}

	// ---------------- input ----------------

	/**
	 * Clicks that must be handled before anything else: while a dropdown is
	 * open or a key button is waiting for a key. Returns true if the click was used.
	 */
	public boolean overlayClicked(float mx, float my) {
		if (this.openDropdown != null) {
			this.openDropdown.listClicked(mx, my);
			setOpenDropdown(null); // any click closes the list (picking a choice or clicking away)
			return true;
		}
		if (this.listening != null) {
			this.listening = null; // clicking anywhere cancels "press a key"
			return true;
		}
		if (this.editing != null && !this.editing.isOverBox(mx, my)) {
			this.editing.stopEditing(); // clicking somewhere else finishes typing (and the click still counts)
		}
		return false;
	}

	public void mouseClicked(float mx, float my, int button) {
		if (!this.open) {
			return;
		}
		if (button == 0 && this.showHeader && overBack(mx, my)) {
			this.gui.goBack(); // the same as the menu's back arrow
			Widgets.click(1.0F);
			return;
		}
		if (button == 0 && this.showHeader && overSwitch(mx, my)) {
			this.module.toggle();
			Widgets.click(this.module.isEnabled() ? 1.1F : 0.9F);
			return;
		}
		if (button == 0) {
			for (int i = 0; i < this.tabBoxes.size() && i < this.tabs.size(); i++) {
				float[] b = this.tabBoxes.get(i);
				if (Widgets.inside(mx, my, b[0], b[1], b[2], TAB_H)) {
					if (!this.tabs.get(i).equals(this.tab)) {
						this.tab = this.tabs.get(i);
						this.scroll = this.scrollTarget = 0.0F;
						cancelInput();
						Widgets.click(1.0F);
					}
					return;
				}
			}
		}
		if (my < this.rowsTop || my >= this.rowsBottom) {
			return;
		}
		for (int i = 0; i < this.rows.size(); i++) {
			SettingRow row = this.rows.get(i);
			if (shown(row) && row.mouseClicked(mx, my, button)) {
				return;
			}
		}
	}

	public void mouseDragged(float mx, float my) {
		if (this.dragging != null) {
			this.dragging.mouseDragged(mx, my);
		}
	}

	public void mouseReleased() {
		if (this.dragging != null) {
			this.dragging.mouseReleased();
			this.dragging = null;
		}
	}

	/** Mouse wheel over the panel. Returns true if the panel used it. */
	public boolean mouseWheel(float mx, float my, int direction) {
		if (!this.open || !contains(mx, my)) {
			return false;
		}
		if (this.openDropdown == null) {
			this.scrollTarget = Math.max(0.0F, Math.min(this.maxScroll, this.scrollTarget - direction * 28.0F));
		}
		return true;
	}

	/** Typing goes to the text box being edited. Returns true if used. */
	public boolean textTyped(char c, int key) {
		if (this.editing != null) {
			this.editing.typed(c, key);
			return true;
		}
		return false;
	}

	/** Keys go to a key button that's waiting for one. Returns true if used. */
	public boolean keyTyped(int key) {
		if (this.listening != null) {
			this.listening.keyPressed(key);
			return true;
		}
		return false;
	}
}
