package net.aeroclient.gui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.Ingredient;

/**
 * The item guide: how to make an item (its crafting recipes, or what it's smelted from), what it's used to make, and
 * where to find it if it can't be crafted. Search for any item, or press the Item Guide key over an item in your
 * inventory. Click an item to look at it; Back goes to the one before.
 */
public class AeroItemGuideScreen extends GuiScreen {

	private static final int ID_DONE = 1, ID_BACK = 2, ID_PREV = 3, ID_NEXT = 4, CELL = 18, USED = 14, RESULTS = 40, ROW = 19;

	private final GuiScreen parent;
	private final Animation.Fader appear = new Animation.Fader(250.0F);
	private final List<ItemStack> history = new ArrayList<>();
	private ItemStack item;
	private List<ItemGuide.Recipe> recipes = Collections.emptyList();
	private ItemStack smeltFrom, smeltInto;
	private List<ItemStack> used = Collections.emptyList(), results = Collections.emptyList();
	private String where;
	private int page;
	private GuiTextField search;
	private float panelX, panelY, panelW, panelH;
	/** Item spots drawn this frame, for clicks and tooltips: x, y, stack. */
	private final List<Object[]> spots = new ArrayList<>();
	/** Search result rows drawn this frame: x, y, width, stack. */
	private final List<Object[]> rows = new ArrayList<>();

	public AeroItemGuideScreen(GuiScreen parent, ItemStack item) {
		this.parent = parent;
		if (item != null && !item.func_190926_b()) {
			show(item.copy());
		}
	}

	private void show(ItemStack s) {
		s = plain(s);
		if (this.item != null) {
			this.history.add(this.item);
		}
		this.item = s;
		this.item.func_190920_e(1);
		this.recipes = ItemGuide.recipesFor(s);
		this.smeltFrom = ItemGuide.smeltedFrom(s);
		this.smeltInto = ItemGuide.smeltsInto(s);
		this.used = ItemGuide.usedFor(s, USED);
		this.where = ItemGuide.whereToFind(s);
		this.page = 0;
		if (this.search != null) {
			this.search.setText("");
			this.results = Collections.emptyList();
		}
		if (this.mc != null) {
			initGui();
		}
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	public void initGui() {
		this.buttonList.clear();
		this.panelW = Math.min(300, this.width - 12);
		this.panelH = Math.min(this.height - 8, 228);
		this.panelX = this.width / 2.0F - this.panelW / 2.0F;
		this.panelY = Math.max(4, (this.height - this.panelH) / 2.0F);
		String keep = this.search == null ? "" : this.search.getText();
		this.search = new GuiTextField(0, this.fontRendererObj, (int) this.panelX + 12, (int) this.panelY + 8, (int) this.panelW - 24, 14);
		this.search.setMaxStringLength(40);
		this.search.setText(keep);
		this.search.setFocused(this.item == null);
		int bottom = (int) (this.panelY + this.panelH) - 26, cx = this.width / 2;
		this.buttonList.add(new GuiButton(ID_BACK, cx - 100, bottom, 98, 20, "Back"));
		this.buttonList.add(new GuiButton(ID_DONE, cx + 2, bottom, 98, 20, "Done"));
		this.buttonList.get(0).enabled = !this.history.isEmpty();
		if (this.recipes.size() > 1 && this.search.getText().isEmpty()) {
			int ry = (int) this.panelY + 50;
			this.buttonList.add(new GuiButton(ID_PREV, (int) (this.panelX + this.panelW) - 58, ry, 20, 16, "<"));
			this.buttonList.add(new GuiButton(ID_NEXT, (int) (this.panelX + this.panelW) - 34, ry, 20, 16, ">"));
		}
	}

	@Override
	protected void actionPerformed(GuiButton button) {
		if (button.id == ID_DONE) {
			this.mc.displayGuiScreen(this.parent);
		} else if (button.id == ID_BACK && !this.history.isEmpty()) {
			ItemStack prev = this.history.remove(this.history.size() - 1);
			this.item = null;
			show(prev); // (with item cleared first, show() doesn't add the one we left)
		} else if (button.id == ID_PREV && !this.recipes.isEmpty()) {
			this.page = (this.page + this.recipes.size() - 1) % this.recipes.size();
		} else if (button.id == ID_NEXT && !this.recipes.isEmpty()) {
			this.page = (this.page + 1) % this.recipes.size();
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 1) {
			this.mc.displayGuiScreen(this.parent);
			return;
		}
		if (!this.search.isFocused() && typedChar >= ' ') {
			this.search.setFocused(true); // just start typing to search
		}
		String before = this.search.getText();
		this.search.textboxKeyTyped(typedChar, keyCode);
		if (!before.equals(this.search.getText())) {
			this.results = ItemGuide.search(this.search.getText(), RESULTS);
			initGui();
		}
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		super.mouseClicked(mouseX, mouseY, mouseButton);
		this.search.mouseClicked(mouseX, mouseY, mouseButton);
		for (Object[] r : this.rows) {
			float rx = (Float) r[0], ry = (Float) r[1], rw = (Float) r[2];
			if (mouseX >= rx && mouseX < rx + rw && mouseY >= ry && mouseY < ry + ROW - 1) {
				show(((ItemStack) r[3]).copy());
				return;
			}
		}
		for (Object[] s : this.spots) {
			int x = (Integer) s[0], y = (Integer) s[1];
			if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
				show(((ItemStack) s[2]).copy());
				return;
			}
		}
	}

	@Override
	public void updateScreen() {
		this.search.updateCursorCounter();
	}

	/** Recipes say "any kind" with damage 32767, which has no picture: show the first kind instead. */
	private static ItemStack plain(ItemStack s) {
		if (s != null && !s.func_190926_b() && s.getMetadata() == 32767) {
			ItemStack c = s.copy();
			c.setItemDamage(0);
			return c;
		}
		return s;
	}

	private void drawItem(ItemStack s, int x, int y, boolean clickable) {
		s = plain(s);
		if (s == null || s.func_190926_b()) {
			return;
		}
		RenderHelper.enableGUIStandardItemLighting();
		this.itemRender.renderItemAndEffectIntoGUI(s, x, y);
		this.itemRender.renderItemOverlays(this.fontRendererObj, s, x, y);
		RenderHelper.disableStandardItemLighting();
		this.spots.add(new Object[] { x, y, s, clickable });
	}

	private static ItemStack pick(Ingredient in) {
		if (in == null) {
			return null;
		}
		ItemStack[] all = in.func_193365_a();
		return all.length == 0 ? null : all[(int) (System.currentTimeMillis() / 1000L % all.length)];
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		this.spots.clear();
		this.rows.clear();
		float a = this.appear.update(true);
		float x = this.panelX, y = this.panelY, w = this.panelW;
		AeroPanel.draw(x, y, w, this.panelH, a);
		AeroPanel.inset(x + 8, y + 5, w - 16, 19, 5.0F, a);
		this.search.setEnableBackgroundDrawing(false);
		this.search.yPosition = (int) y + 10;
		this.search.drawTextBox();
		if (this.search.getText().isEmpty() && !this.search.isFocused()) {
			this.fontRendererObj.drawString("Search items...", (int) x + 13, (int) y + 10, 0xFF8A93A0);
		}
		if (!this.search.getText().isEmpty() || this.item == null) {
			drawResults(x, y, w, mouseX, mouseY);
		} else {
			drawItemPage(x, y, w, a);
		}
		super.drawScreen(mouseX, mouseY, partialTicks);
		for (Object[] s : this.spots) { // the name of the item under the mouse
			int sx = (Integer) s[0], sy = (Integer) s[1];
			if (mouseX >= sx && mouseX < sx + 16 && mouseY >= sy && mouseY < sy + 16) {
				this.drawHoveringText(Collections.singletonList(((ItemStack) s[2]).getDisplayName()), mouseX, mouseY);
				break;
			}
		}
	}

	private void drawResults(float x, float y, float w, int mouseX, int mouseY) {
		if (this.search.getText().isEmpty()) {
			TextUtil.drawCentered(this.fontRendererObj, "Type the name of any item", this.width / 2.0F, y + 60, Theme.textFaded);
			TextUtil.drawCentered(this.fontRendererObj, "to see how to make it.", this.width / 2.0F, y + 72, Theme.textFaded);
			return;
		}
		if (this.results.isEmpty()) {
			TextUtil.drawCentered(this.fontRendererObj, "No items found", this.width / 2.0F, y + 60, Theme.textFaded);
			return;
		}
		// two columns of items with their names
		float colW = (w - 28) / 2.0F, top = y + 30, bottom = y + this.panelH - 32;
		int rowsFit = Math.max(1, (int) ((bottom - top) / ROW));
		for (int i = 0; i < this.results.size() && i < rowsFit * 2; i++) {
			float rx = x + 12 + (i / rowsFit) * (colW + 4), ry = top + (i % rowsFit) * ROW;
			ItemStack s = this.results.get(i);
			boolean over = mouseX >= rx && mouseX < rx + colW && mouseY >= ry && mouseY < ry + ROW - 1;
			RenderUtil.roundedRect(rx, ry, colW, ROW - 1, 4.0F, over ? 0x553B82F6 : 0x221B2330);
			this.rows.add(new Object[] { rx, ry, colW, s });
			RenderHelper.enableGUIStandardItemLighting();
			this.itemRender.renderItemAndEffectIntoGUI(s, (int) rx + 1, (int) ry + 1);
			RenderHelper.disableStandardItemLighting();
			TextUtil.drawTrimmed(this.fontRendererObj, s.getDisplayName(), rx + 21, ry + 5, (int) colW - 24, Theme.text);
		}
	}

	private boolean room(int top, int need, float y) {
		return top + need <= y + this.panelH - 30;
	}

	private void drawItemPage(float x, float y, float w, float a) {
		int left = (int) x + 14;
		GlStateManager.pushMatrix();
		GlStateManager.translate(left, y + 28, 0);
		GlStateManager.scale(1.5F, 1.5F, 1.0F);
		RenderHelper.enableGUIStandardItemLighting();
		this.itemRender.renderItemAndEffectIntoGUI(this.item, 0, 0);
		RenderHelper.disableStandardItemLighting();
		GlStateManager.popMatrix();
		TextUtil.drawTrimmed(this.fontRendererObj, this.item.getDisplayName(), left + 30, y + 33, (int) w - 110, Theme.accentLight);
		int top = (int) y + 54;
		if (this.where != null) { // where to find it in the world
			List<String> lines = this.fontRendererObj.listFormattedStringToWidth("Find it: " + this.where, (int) w - 28);
			for (int i = 0; i < Math.min(2, lines.size()); i++) {
				this.fontRendererObj.drawString(lines.get(i), left, top + i * 10, i == 0 ? Theme.text : Theme.textFaded);
			}
			top += Math.min(2, lines.size()) * 10 + 4;
		}
		if (!this.recipes.isEmpty() && room(top, 12 + 3 * CELL, y)) {
			ItemGuide.Recipe r = this.recipes.get(this.page % this.recipes.size());
			String head = (r.shapeless ? "Crafting (any shape)" : "Crafting") + (this.recipes.size() > 1 ? "  " + (this.page + 1) + "/" + this.recipes.size() : "");
			this.fontRendererObj.drawString(head, left, top, Theme.textFaded);
			for (GuiButton b : this.buttonList) { // the < > buttons sit next to the heading
				if (b.id == ID_PREV || b.id == ID_NEXT) {
					b.yPosition = top - 4;
				}
			}
			int gx = left + 4, gy = top + 12;
			for (int i = 0; i < 9; i++) {
				int cx = gx + (i % 3) * CELL, cy = gy + (i / 3) * CELL;
				RenderUtil.roundedRect(cx - 1, cy - 1, 18, 18, 3.0F, Theme.withAlpha(0xFF1B2330, a));
				drawItem(pick(r.grid[i]), cx, cy, true);
			}
			this.fontRendererObj.drawString("->", gx + 3 * CELL + 8, gy + CELL + 4, Theme.text);
			RenderUtil.roundedRect(gx + 3 * CELL + 22, gy + CELL - 2, 22, 22, 4.0F, Theme.withAlpha(Theme.accent, 0.25F * a));
			drawItem(r.output, gx + 3 * CELL + 25, gy + CELL + 1, false);
			top = gy + 3 * CELL + 4;
		}
		if (this.smeltFrom != null && !this.smeltFrom.func_190926_b() && room(top, 20, y)) {
			this.fontRendererObj.drawString(this.recipes.isEmpty() ? "Smelt" : "Or smelt", left, top + 5, Theme.textFaded);
			int ix = left + this.fontRendererObj.getStringWidth(this.recipes.isEmpty() ? "Smelt" : "Or smelt") + 6;
			drawItem(this.smeltFrom, ix, top + 1, true);
			this.fontRendererObj.drawString("in a furnace", ix + 20, top + 5, Theme.textFaded);
			top += 20;
		}
		if (this.recipes.isEmpty() && (this.smeltFrom == null || this.smeltFrom.func_190926_b())) {
			this.fontRendererObj.drawString(this.where == null ? "Can't be crafted." : "Can't be crafted: find it instead.", left, top + 2,
					Theme.textFaded);
			top += 14;
		}
		if (this.smeltInto != null && !this.smeltInto.func_190926_b() && room(top, 20, y)) {
			this.fontRendererObj.drawString("Smelts into", left, top + 5, Theme.textFaded);
			drawItem(this.smeltInto, left + this.fontRendererObj.getStringWidth("Smelts into") + 6, top + 1, true);
			top += 20;
		}
		if (!this.used.isEmpty() && room(top, 30, y)) {
			this.fontRendererObj.drawString("Used to make:", left, top + 2, Theme.textFaded);
			for (int i = 0; i < this.used.size(); i++) {
				int cx = left + i * CELL;
				if (cx + 16 > x + w - 10) {
					break;
				}
				drawItem(this.used.get(i), cx, top + 13, true);
			}
		}
	}
}
