package net.aeroclient.module.utility;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.aeroclient.gui.AeroItemGuideScreen;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;

/**
 * Item List (our own version of the JEI idea): every item, in a grid beside your inventory, chests and crafting table.
 * Click an item to see how to make it and what it's used for (the Item Guide). It follows the Inventory Search box
 * (type there to find items). Only looks things up: it never gives you items.
 */
public class ItemListModule extends Module {

	private static ItemListModule instance;
	private static final int CELL = 18, TOP = 22;
	private static List<ItemStack> all;
	private static List<ItemStack> shown = new ArrayList<>();
	private static String shownFor = null;
	private static int page;
	private static GuiContainer screen;
	// this frame's layout
	private static int x0, y0, cols, rows, pages;
	private static boolean drawn;

	public ItemListModule() {
		super("Item List", "Every item beside your inventory. Click one to see its recipe and uses (like JEI).",
				Category.UTILITY, 0);
		instance = this;
		enabledByDefault();
	}

	private static boolean on(GuiContainer gui) {
		if (instance == null || !instance.isEnabled() || gui instanceof GuiContainerCreative) {
			return false; // (the creative inventory already lists everything)
		}
		if (gui != screen) {
			screen = gui;
			page = 0;
		}
		return true;
	}

	private static List<ItemStack> all() {
		if (all == null) {
			List<ItemStack> out = new ArrayList<>();
			for (Item it : Item.REGISTRY) {
				NonNullList<ItemStack> subs = NonNullList.func_191196_a();
				try {
					it.getSubItems(it.getCreativeTab() == null ? net.minecraft.creativetab.CreativeTabs.SEARCH : it.getCreativeTab(), subs);
				} catch (Throwable t) {
					continue;
				}
				out.addAll(subs);
			}
			all = out;
		}
		return all;
	}

	private static List<ItemStack> filtered() {
		String q = InventorySearchModule.query().trim().toLowerCase(Locale.ROOT);
		if (!q.equals(shownFor)) {
			shownFor = q;
			page = 0;
			shown = new ArrayList<>();
			for (ItemStack s : all()) {
				if (q.isEmpty() || s.getDisplayName().toLowerCase(Locale.ROOT).contains(q)) {
					shown.add(s);
				} else {
					ResourceLocation id = Item.REGISTRY.getNameForObject(s.getItem());
					if (id != null && id.getResourcePath().replace('_', ' ').contains(q)) {
						shown.add(s);
					}
				}
			}
		}
		return shown;
	}

	/** Draws the list to the right of the container (in screen units), if there's room. */
	public static void draw(GuiContainer gui, int guiLeft, int guiTop, int xSize, int mouseX, int mouseY) {
		drawn = false;
		if (!on(gui)) {
			return;
		}
		Minecraft mc = Minecraft.getMinecraft();
		x0 = guiLeft + xSize + 8;
		int x1 = gui.width - 4;
		cols = (x1 - x0) / CELL;
		y0 = TOP;
		rows = (gui.height - 6 - y0) / CELL;
		if (cols < 2 || rows < 2) {
			return; // no room on this screen
		}
		x0 = x1 - cols * CELL; // (right-aligned)
		List<ItemStack> list = filtered();
		int per = cols * rows;
		pages = Math.max(1, (list.size() + per - 1) / per);
		page = Math.max(0, Math.min(page, pages - 1));
		drawn = true;
		FontRenderer font = mc.fontRendererObj;
		// the page bar: <  2/14  >
		int w = cols * CELL;
		RenderUtil.roundedRect(x0, 4, w, 14, 4.0F, 0xE00E1218);
		boolean overPrev = mouseX >= x0 && mouseX < x0 + 14 && mouseY >= 4 && mouseY < 18;
		boolean overNext = mouseX >= x0 + w - 14 && mouseX < x0 + w && mouseY >= 4 && mouseY < 18;
		font.drawString("<", x0 + 5, 7, overPrev ? Theme.accent : 0xFFE5E7EB, false);
		font.drawString(">", x0 + w - 9, 7, overNext ? Theme.accent : 0xFFE5E7EB, false);
		String label = list.isEmpty() ? "Nothing found" : (page + 1) + "/" + pages;
		font.drawString(label, x0 + (w - font.getStringWidth(label)) / 2, 7, 0xFF9CA3AF, false);
		// the items
		ItemStack hover = null;
		int hx = 0, hy = 0;
		RenderHelper.enableGUIStandardItemLighting();
		GlStateManager.enableRescaleNormal();
		GlStateManager.enableDepth();
		for (int i = 0; i < per && page * per + i < list.size(); i++) {
			ItemStack s = list.get(page * per + i);
			int x = x0 + (i % cols) * CELL + 1, y = y0 + (i / cols) * CELL + 1;
			if (mouseX >= x - 1 && mouseX < x + 17 && mouseY >= y - 1 && mouseY < y + 17) {
				hover = s;
				hx = x;
				hy = y;
			}
			mc.getRenderItem().renderItemAndEffectIntoGUI(s, x, y);
		}
		GlStateManager.disableDepth();
		GlStateManager.disableRescaleNormal();
		RenderHelper.disableStandardItemLighting();
		if (hover != null) {
			Gui.drawRect(hx, hy, hx + 16, hy + 16, 0x80FFFFFF);
			gui.aeroToolTip(hover, mouseX, mouseY);
		}
	}

	/** A click on the screen: true if it was on the list (an item opens its guide; the arrows turn pages). */
	public static boolean mouseClicked(GuiContainer gui, int mouseX, int mouseY, int button) {
		if (!on(gui) || !drawn) {
			return false;
		}
		int w = cols * CELL;
		if (mouseY >= 4 && mouseY < 18 && mouseX >= x0 && mouseX < x0 + w) {
			if (mouseX < x0 + 14) {
				page = (page + pages - 1) % pages;
			} else if (mouseX >= x0 + w - 14) {
				page = (page + 1) % pages;
			}
			return true;
		}
		if (mouseX < x0 || mouseX >= x0 + w || mouseY < y0 || mouseY >= y0 + rows * CELL) {
			return false;
		}
		int i = page * cols * rows + ((mouseY - y0) / CELL) * cols + (mouseX - x0) / CELL;
		List<ItemStack> list = filtered();
		Minecraft mc = Minecraft.getMinecraft();
		if (i >= 0 && i < list.size() && mc.player.inventory.getItemStack().func_190926_b()) {
			mc.displayGuiScreen(new AeroItemGuideScreen(gui, list.get(i)));
		}
		return true;
	}

	/** Self-test: how many items are listed right now (with the search), and on how many pages. */
	public static int[] testCounts() {
		return new int[] { shown.size(), pages, drawn ? cols : 0 };
	}
}
