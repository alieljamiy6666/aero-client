package net.aeroclient.gui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import net.aeroclient.gui.clickgui.ClickGuiScreen;
import net.aeroclient.gui.clickgui.PixelIcons;
import net.aeroclient.gui.clickgui.Widgets;
import net.aeroclient.keybinds.Keybinds;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.Mouse;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/**
 * Every Aero Client key in one place. Keys that clash (two things on the same
 * key, or a key Minecraft also uses) are marked in red with what else uses
 * them. Click a key to change it, Backspace to clear it, right-click to put
 * it back to its default.
 *
 * Opened from the keyboard button in the Aero menu, or from Aero Settings.
 */
public class AeroKeybindsScreen extends GuiScreen {

	private static final int ID_DONE = 0, ID_RESET = 1;
	private static final int KEY_ESCAPE = 1, KEY_BACKSPACE = 14, KEY_DELETE = 211;
	private static final float ROW_H = 20, CLASH_ROW_H = 30, HEADER_H = 16, KEY_W = 74;
	private static final long CONFIRM_MS = 3000L;

	/** A row on screen (positions are inside the scrolling list). */
	private static final class Row {
		Keybinds.Binding binding; // null for a section header
		String header;
		float y, h;
	}

	private final GuiScreen parent;
	private final Animation.Fader appear = new Animation.Fader(260.0F);
	private final ScrollArea scroll = new ScrollArea();
	private final List<Row> rows = new ArrayList<>();
	private List<Keybinds.Binding> bindings = new ArrayList<>();
	private boolean showUnset = false;
	private Object listeningFor; // owner of the binding waiting for a key
	private float panelX, panelY, panelW, panelH, listX, listY, listW, listH;
	private GuiButton resetButton;
	private long resetArmedAt = -1L;
	private String note = "";
	private long noteAt;

	public AeroKeybindsScreen(GuiScreen parent) {
		this.parent = parent;
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		this.panelW = Math.min(420, this.width - 16);
		this.panelH = Math.min(232, this.height - 40);
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH - 28) / 2.0F);
		this.listX = this.panelX + 10;
		this.listY = this.panelY + 32;
		this.listW = this.panelW - 20;
		this.listH = this.panelH - 32 - 20;
		this.scroll.setBounds(this.listX, this.listY, this.listW, this.listH);
		int by = (int) (this.panelY + this.panelH) + 6;
		this.resetButton = new GuiButton(ID_RESET, this.width / 2 - 104, by, 100, 20, "Reset All Keys");
		this.buttonList.add(this.resetButton);
		this.buttonList.add(new GuiButton(ID_DONE, this.width / 2 + 4, by, 100, 20, "Done"));
		rebuild();
	}

	/** Re-reads every key and lays the rows out again (after any change). */
	private void rebuild() {
		this.bindings = Keybinds.all();
		this.rows.clear();
		List<Keybinds.Binding> set = new ArrayList<>(), unset = new ArrayList<>();
		for (Keybinds.Binding b : this.bindings) {
			(b.key() > 0 ? set : unset).add(b);
		}
		float y = 2;
		y = addHeader("YOUR KEYS  (" + set.size() + ")", y);
		for (Keybinds.Binding b : set) {
			y = addRow(b, y);
		}
		y += 4;
		y = addHeader((this.showUnset ? "- " : "+ ") + "NOT SET YET  (" + unset.size() + ")", y);
		if (this.showUnset) {
			for (Keybinds.Binding b : unset) {
				y = addRow(b, y);
			}
		}
		this.scroll.setContentHeight(y + 2);
	}

	private float addHeader(String text, float y) {
		Row r = new Row();
		r.header = text;
		r.y = y;
		r.h = HEADER_H;
		this.rows.add(r);
		return y + HEADER_H;
	}

	private float addRow(Keybinds.Binding b, float y) {
		Row r = new Row();
		r.binding = b;
		r.y = y;
		boolean extraLine = !Keybinds.clashes(b.key(), b.owner, this.bindings).isEmpty()
				|| !Keybinds.minorOverlaps(b.key()).isEmpty();
		r.h = extraLine ? CLASH_ROW_H : ROW_H;
		this.rows.add(r);
		return y + r.h + 2;
	}

	// ---------------- input ----------------

	@Override
	protected void actionPerformed(GuiButton button) {
		if (button.id == ID_DONE) {
			this.mc.displayGuiScreen(this.parent);
		} else if (button.id == ID_RESET) {
			long now = Minecraft.getSystemTime();
			if (this.resetArmedAt > 0 && now - this.resetArmedAt < CONFIRM_MS) {
				for (Keybinds.Binding b : this.bindings) {
					if (b.editable()) {
						b.set(b.defaultKey());
					}
				}
				this.resetArmedAt = -1L;
				this.listeningFor = null;
				showNote("Every key is back to its default.");
				rebuild();
			} else {
				this.resetArmedAt = now;
			}
		}
	}

	@Override
	public void updateScreen() {
		boolean armed = this.resetArmedAt > 0 && Minecraft.getSystemTime() - this.resetArmedAt < CONFIRM_MS;
		this.resetButton.displayString = armed ? "Click to confirm" : "Reset All Keys";
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (this.listeningFor == null) {
			if (keyCode == KEY_ESCAPE) {
				this.mc.displayGuiScreen(this.parent);
			}
			return;
		}
		Keybinds.Binding b = find(this.listeningFor);
		this.listeningFor = null;
		if (b == null || keyCode == KEY_ESCAPE) {
			return; // cancelled
		}
		if ((keyCode == KEY_BACKSPACE || keyCode == KEY_DELETE) && b.owner == ClickGuiScreen.class) {
			showNote("The Aero menu always needs a key.");
		} else if (keyCode == KEY_BACKSPACE || keyCode == KEY_DELETE) {
			b.set(0);
			showNote(b.name + " has no key now.");
		} else if (keyCode == ClickGuiScreen.MENU_KEY && b.owner != ClickGuiScreen.class) {
			showNote(ClickGuiScreen.menuKeyName() + " is saved for opening the Aero menu.");
		} else if (keyCode > 0) {
			b.set(keyCode);
		}
		rebuild();
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		this.scroll.scroll(Mouse.getEventDWheel());
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		if (mouseButton == 0 && this.scroll.mouseClicked(mouseX, mouseY)) {
			return;
		}
		if (this.scroll.contains(mouseX, mouseY)) {
			Row row = rowAt(mouseY);
			if (row != null && row.header != null && row.header.contains("NOT SET")) {
				this.showUnset = !this.showUnset;
				this.listeningFor = null;
				Widgets.click(1.0F);
				rebuild();
				return;
			}
			if (row != null && row.binding != null && overKeyBox(row, mouseX, mouseY)) {
				Keybinds.Binding b = row.binding;
				if (!b.editable()) {
					showNote("The menu key can't be changed.");
				} else if (mouseButton == 1) {
					b.set(b.defaultKey());
					this.listeningFor = null;
					showNote(b.name + " is back to " + Keybinds.keyName(b.defaultKey()) + ".");
					rebuild();
				} else if (mouseButton == 0) {
					this.listeningFor = this.listeningFor == b.owner ? null : b.owner;
				}
				Widgets.click(1.0F);
				return;
			}
		}
		this.listeningFor = null;
		super.mouseClicked(mouseX, mouseY, mouseButton);
	}

	@Override
	protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
		this.scroll.mouseDragged(mouseY);
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int state) {
		this.scroll.mouseReleased();
		super.mouseReleased(mouseX, mouseY, state);
	}

	private Keybinds.Binding find(Object owner) {
		for (Keybinds.Binding b : this.bindings) {
			if (b.owner == owner) {
				return b;
			}
		}
		return null;
	}

	private Row rowAt(float mouseY) {
		float y = mouseY - this.listY + this.scroll.offset();
		for (Row r : this.rows) {
			if (y >= r.y && y < r.y + r.h) {
				return r;
			}
		}
		return null;
	}

	private float keyBoxX() {
		return this.listX + this.listW - KEY_W - 10;
	}

	private boolean overKeyBox(Row r, int mouseX, int mouseY) {
		float top = this.listY + r.y - this.scroll.offset() + 3;
		return mouseX >= keyBoxX() && mouseX < keyBoxX() + KEY_W && mouseY >= top && mouseY < top + 14;
	}

	private void showNote(String text) {
		this.note = text;
		this.noteAt = Minecraft.getSystemTime();
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	// ---------------- drawing ----------------

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		AeroPanel.draw(this.panelX, this.panelY, this.panelW, this.panelH, a);

		PixelIcons.KEYBOARD.drawCentered(this.panelX + 20, this.panelY + 15, 1.0F, Theme.withAlpha(Theme.accentLight, a));
		this.fontRendererObj.drawStringWithShadow("Keybinds", this.panelX + 30, this.panelY + 11, Theme.withAlpha(0xFFFFFFFF, a));
		int clashing = 0;
		for (Keybinds.Binding b : this.bindings) {
			if (!Keybinds.clashes(b.key(), b.owner, this.bindings).isEmpty()) {
				clashing++;
			}
		}
		String summary = clashing == 0 ? "No clashes" : clashing + (clashing == 1 ? " key clashes" : " keys clash");
		int summaryColor = clashing == 0 ? Theme.success : Theme.danger;
		float sw = this.fontRendererObj.getStringWidth(summary);
		float sx = this.panelX + this.panelW - 14 - sw;
		RenderUtil.circle(sx - 7, this.panelY + 14.5F, 2.5F, Theme.withAlpha(summaryColor, a));
		this.fontRendererObj.drawStringWithShadow(summary, sx, this.panelY + 11, Theme.withAlpha(summaryColor, a));

		this.scroll.begin();
		for (Row r : this.rows) {
			float y = this.listY + r.y - this.scroll.offset();
			if (y + r.h < this.listY || y > this.listY + this.listH) {
				continue; // off screen
			}
			if (r.header != null) {
				boolean toggle = r.header.contains("NOT SET");
				boolean over = toggle && this.scroll.contains(mouseX, mouseY) && mouseY >= y && mouseY < y + r.h;
				if (over) {
					Widgets.handCursor();
				}
				this.fontRendererObj.drawStringWithShadow(r.header, this.listX + 4, y + 5,
						Theme.withAlpha(over ? 0xFFFFFFFF : Theme.accentLight, a));
				if (toggle && !this.showUnset) {
					String hint = "click to show";
					this.fontRendererObj.drawStringWithShadow(hint,
							this.listX + 8 + this.fontRendererObj.getStringWidth(r.header), y + 5,
							Theme.withAlpha(Theme.textFaded, a));
				}
				continue;
			}
			drawRow(r, y, mouseX, mouseY, a);
		}
		this.scroll.end(a, mouseX, mouseY);

		// help line (or the last note) at the bottom of the panel
		long sinceNote = Minecraft.getSystemTime() - this.noteAt;
		String help = this.listeningFor != null ? "Press a key...  Esc cancels, Backspace clears it"
				: sinceNote < 3000L ? this.note : "Click a key to change it. Right-click resets it.";
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, help, this.width / 2.0F, this.panelY + this.panelH - 14,
				(int) this.panelW - 20, Theme.withAlpha(this.listeningFor != null ? Theme.accentLight : Theme.textFaded, a));
		super.drawScreen(mouseX, mouseY, partialTicks);
	}

	private void drawRow(Row r, float y, int mouseX, int mouseY, float a) {
		Keybinds.Binding b = r.binding;
		List<String> clashes = Keybinds.clashes(b.key(), b.owner, this.bindings);
		boolean clash = !clashes.isEmpty();
		boolean hover = this.scroll.contains(mouseX, mouseY) && mouseY >= y && mouseY < y + r.h;
		int bg = clash ? 0xFF2A1A1F : (hover ? 0xFF1D2634 : 0xFF161D28);
		RenderUtil.roundedRect(this.listX + 2, y, this.listW - 12, r.h, 6, Theme.withAlpha(bg, a));
		if (clash) {
			RenderUtil.roundedOutline(this.listX + 2, y, this.listW - 12, r.h, 6, 1.0F,
					Theme.withAlpha(Theme.danger, 0.6F * a));
		}

		float tx = this.listX + 10;
		int nameW = (int) (keyBoxX() - tx - 8);
		String name = b.name;
		boolean isSetting = !b.name.startsWith("Toggle ") && !b.group.equals("Aero Client");
		TextUtil.drawTrimmed(this.fontRendererObj, name, tx, y + 6, nameW, Theme.withAlpha(0xFFFFFFFF, a));
		if (isSetting) { // say which module a setting key belongs to
			int used = this.fontRendererObj.getStringWidth(name) + 6;
			if (used < nameW - 20) {
				TextUtil.drawTrimmed(this.fontRendererObj, b.group, tx + used, y + 6, nameW - used,
						Theme.withAlpha(Theme.textFaded, a));
			}
		}
		if (clash) {
			String text = "Also used by " + joinNames(clashes);
			TextUtil.drawTrimmed(this.fontRendererObj, text, tx, y + 17, nameW, Theme.withAlpha(0xFFFCA5A5, a));
		} else {
			List<String> minor = Keybinds.minorOverlaps(b.key());
			if (!minor.isEmpty()) { // fine to share: just a note
				String text = "Shared with " + joinNames(minor) + " (Creative only)";
				TextUtil.drawTrimmed(this.fontRendererObj, text, tx, y + 17, nameW, Theme.withAlpha(Theme.textFaded, a));
			}
		}

		// the key box on the right
		float kx = keyBoxX(), ky = y + 3;
		boolean listening = this.listeningFor == b.owner;
		boolean overKey = hover && overKeyBox(r, mouseX, mouseY);
		if (overKey && b.editable()) {
			Widgets.handCursor();
		}
		int box = listening ? Theme.accent : (overKey && b.editable() ? 0xFF46556B : 0xFF2B3646);
		RenderUtil.roundedRect(kx, ky, KEY_W, 14, 5, Theme.withAlpha(box, a));
		RenderUtil.roundedRect(kx + 1, ky + 1, KEY_W - 2, 12, 4, Theme.withAlpha(0xFF0E1218, a));
		String label;
		int labelColor;
		if (listening) {
			long blink = (Minecraft.getSystemTime() / 400L) % 2L;
			label = blink == 0L ? "Press a key" : "";
			labelColor = Theme.accentLight;
		} else if (b.key() <= 0) {
			label = "None";
			labelColor = Theme.textFaded;
		} else {
			label = Keybinds.keyName(b.key());
			labelColor = clash ? 0xFFFCA5A5 : 0xFFFFFFFF;
		}
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, label, kx + KEY_W / 2.0F, ky + 3, (int) KEY_W - 6,
				Theme.withAlpha(labelColor, a));
		if (!b.editable()) { // a little lock: this one can't change
			float lx = kx - 9, ly = ky + 7;
			RenderUtil.roundedRect(lx - 3, ly - 1, 7, 5, 1, Theme.withAlpha(Theme.textFaded, a));
			RenderUtil.roundedOutline(lx - 2, ly - 5, 5, 6, 2, 1, Theme.withAlpha(Theme.textFaded, a));
		}
	}

	private static String joinNames(List<String> names) {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < names.size(); i++) {
			if (i > 0) {
				sb.append(i == names.size() - 1 ? " and " : ", ");
			}
			sb.append(names.get(i));
		}
		return sb.toString();
	}
}
