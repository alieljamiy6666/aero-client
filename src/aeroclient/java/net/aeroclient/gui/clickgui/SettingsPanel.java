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
final class SettingsPanel {

	private static final float HEADER_H = 26.0F;
	private static final float ROW_GAP = 2.0F;
	/** The description line under each setting. */
	private static final float DESC_H = 10.0F;
	private static final float TAB_H = 15.0F;

	private final ClickGuiScreen gui;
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

	SettingsPanel(ClickGuiScreen gui) {
		this.gui = gui;
	}

	// ---------------- opening and closing ----------------

	void open(Module module) {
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
	void open(Module module, String settingName) {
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
		for (SettingRow row : this.rows) {
			if (!shown(row)) {
				continue;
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

	/** True if the row is on the tab that's showing (and its "show only when" rule allows it). */
	private boolean shown(SettingRow row) {
		if (!row.isVisible()) {
			return false;
		}
		if (this.tabs.size() <= 1) {
			return true;
		}
		if (row instanceof ResetRow) {
			return true; // "Reset to defaults" is on every tab
		}
		return row.setting == null ? this.tab.equals(this.tabs.get(0)) : row.setting.getTab().equals(this.tab);
	}

	/** A row's height plus the description line under it. */
	private float rowHeight(SettingRow row) {
		return row.getHeight() + (row.description.isEmpty() ? 0.0F : DESC_H);
	}

	void close() {
		this.open = false;
		cancelInput();
	}

	/** Stops any drag, key listening or open dropdown. */
	void cancelInput() {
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

	boolean isOpen() {
		return this.open;
	}

	/** True while the panel is open or still sliding away. */
	boolean isShowing() {
		return this.module != null && (this.open || this.slide.get() > 0.0F);
	}

	float getProgress() {
		return this.slide.get();
	}

	Module getModule() {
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

	KeybindRow getListening() {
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

	DropdownRow getOpenDropdown() {
		return this.openDropdown;
	}

	void setOpenDropdown(DropdownRow row) {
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

	void setBounds(float x, float y, float w, float h) {
		this.x = x;
		this.y = y;
		this.w = w;
		this.h = h;
	}

	boolean contains(float mx, float my) {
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

	void draw(FontRenderer font, float mx, float my, float alpha) {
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

		// header: back arrow, name, on/off switch
		boolean interactive = isInteractive();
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
		float divY = dy + this.descLines.size() * 10 + 3;
		RenderUtil.rect(px + 10, divY, px + pw - 10, divY + 1, Widgets.fade(0x1AFFFFFF, a));

		// tabs, when the module has more than one
		this.tabBoxes.clear();
		float tabsBottom = divY;
		if (this.tabs.size() > 1) {
			float tx = px + 10, ty = divY + 5;
			for (String t : this.tabs) {
				float tw = font.getStringWidth(t) + 14;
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
				Widgets.textCentered(font, t, tx + tw / 2.0F, ty + 4, sel ? 0xFFFFFFFF : 0xFFB8C2D0, a);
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
		for (int i = 0; i < this.rows.size(); i++) {
			SettingRow row = this.rows.get(i);
			if (!shown(row)) {
				continue;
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
		for (int i = 0; i < this.rows.size(); i++) {
			SettingRow row = this.rows.get(i);
			if (shown(row)) {
				total += rowHeight(row) + ROW_GAP;
			}
		}
		return total;
	}

	// ---------------- input ----------------

	/**
	 * Clicks that must be handled before anything else: while a dropdown is
	 * open or a key button is waiting for a key. Returns true if the click was used.
	 */
	boolean overlayClicked(float mx, float my) {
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

	void mouseClicked(float mx, float my, int button) {
		if (!this.open) {
			return;
		}
		if (button == 0 && overBack(mx, my)) {
			this.gui.goBack(); // the same as the menu's back arrow
			Widgets.click(1.0F);
			return;
		}
		if (button == 0 && overSwitch(mx, my)) {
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

	void mouseDragged(float mx, float my) {
		if (this.dragging != null) {
			this.dragging.mouseDragged(mx, my);
		}
	}

	void mouseReleased() {
		if (this.dragging != null) {
			this.dragging.mouseReleased();
			this.dragging = null;
		}
	}

	/** Mouse wheel over the panel. Returns true if the panel used it. */
	boolean mouseWheel(float mx, float my, int direction) {
		if (!this.open || !contains(mx, my)) {
			return false;
		}
		if (this.openDropdown == null) {
			this.scrollTarget = Math.max(0.0F, Math.min(this.maxScroll, this.scrollTarget - direction * 28.0F));
		}
		return true;
	}

	/** Typing goes to the text box being edited. Returns true if used. */
	boolean textTyped(char c, int key) {
		if (this.editing != null) {
			this.editing.typed(c, key);
			return true;
		}
		return false;
	}

	/** Keys go to a key button that's waiting for one. Returns true if used. */
	boolean keyTyped(int key) {
		if (this.listening != null) {
			this.listening.keyPressed(key);
			return true;
		}
		return false;
	}
}
