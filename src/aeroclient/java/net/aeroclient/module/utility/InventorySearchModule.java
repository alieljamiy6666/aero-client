package net.aeroclient.module.utility;

import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;

import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.init.Items;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemEnchantedBook;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ResourceLocation;

/**
 * A search box above your inventory and chests: type part of an item's name
 * (or an enchantment, like "mending") and everything else dims, so you can
 * find it fast. Click the box or press Ctrl+F to type in it.
 */
public class InventorySearchModule extends Module {

	private static InventorySearchModule instance;

	private static final int BOX_W = 96, BOX_H = 12;

	private static GuiContainer screen;
	private static String query = "";
	private static boolean focused;
	private static int cursorBlink;
	private static final Map<ItemStack, Boolean> cache = new IdentityHashMap<>();
	private static String cacheQuery = "";

	public InventorySearchModule() {
		super("Inventory Search", "A search box in your inventory and chests that highlights matching items.",
				Category.UTILITY, 0);
		instance = this;
		enabledByDefault();
	}

	private static boolean on(GuiContainer gui) {
		if (instance == null || !instance.isEnabled() || gui instanceof GuiContainerCreative) {
			return false; // the creative inventory has its own search
		}
		if (gui != screen) {
			screen = gui; // a new screen starts empty
			query = "";
			focused = false;
			cache.clear();
		}
		return true;
	}

	private static int boxX(int guiLeft, int xSize) {
		return guiLeft + xSize - BOX_W;
	}

	private static int boxY(int guiTop) {
		return guiTop - BOX_H - 3;
	}

	/** True if this stack matches the search (always true with no search). */
	private static boolean matches(ItemStack stack) {
		if (query.isEmpty()) {
			return true;
		}
		if (!query.equals(cacheQuery) || cache.size() > 512) {
			cache.clear();
			cacheQuery = query;
		}
		Boolean hit = cache.get(stack);
		if (hit == null) {
			String q = query.toLowerCase(Locale.ROOT);
			boolean m = stack.getDisplayName().toLowerCase(Locale.ROOT).contains(q);
			if (!m) {
				ResourceLocation id = Item.REGISTRY.getNameForObject(stack.getItem());
				m = id != null && id.getResourcePath().replace('_', ' ').contains(q);
			}
			if (!m) {
				NBTTagList tags = stack.getItem() == Items.ENCHANTED_BOOK ? ItemEnchantedBook.getEnchantments(stack)
						: stack.getEnchantmentTagList();
				for (int i = 0; tags != null && i < tags.tagCount() && !m; i++) {
					Enchantment e = Enchantment.getEnchantmentByID(tags.getCompoundTagAt(i).getShort("id"));
					m = e != null && e.getTranslatedName(1).toLowerCase(Locale.ROOT).contains(q);
				}
			}
			hit = Boolean.valueOf(m);
			cache.put(stack, hit);
		}
		return hit.booleanValue();
	}

	/** Called after each slot is drawn (in the container's own coordinates): dims items that don't match. */
	public static void afterSlot(GuiContainer gui, Slot slot) {
		if (!on(gui) || query.isEmpty() || !slot.getHasStack()) {
			return;
		}
		int x = slot.xDisplayPosition, y = slot.yDisplayPosition;
		if (matches(slot.getStack())) {
			Gui.drawRect(x - 1, y - 1, x + 17, y, Theme.accent);
			Gui.drawRect(x - 1, y + 16, x + 17, y + 17, Theme.accent);
			Gui.drawRect(x - 1, y, x, y + 16, Theme.accent);
			Gui.drawRect(x + 16, y, x + 17, y + 16, Theme.accent);
		} else {
			Gui.drawRect(x, y, x + 16, y + 16, 0xC0101419);
		}
	}

	/** Draws the search box above the container. */
	public static void draw(GuiContainer gui, FontRenderer font, int guiLeft, int guiTop, int xSize, int mouseX, int mouseY) {
		if (!on(gui)) {
			return;
		}
		int x = boxX(guiLeft, xSize), y = boxY(guiTop);
		boolean hover = mouseX >= x && mouseX < x + BOX_W && mouseY >= y && mouseY < y + BOX_H;
		lastBox[0] = x;
		lastBox[1] = y;
		boolean touch = net.aeroclient.input.TouchInput.touchMode();
		if (touch) { // tapping here brings up the phone keyboard
			net.aeroclient.input.TouchInput.addRect(Minecraft.getMinecraft(), x, y, BOX_W, BOX_H);
		}
		int edge = focused ? Theme.accent : hover ? 0xFF4B5563 : 0xFF2E3A4B;
		RenderUtil.roundedRect(x, y, BOX_W, BOX_H, 4.0F, edge);
		RenderUtil.roundedRect(x + 1, y + 1, BOX_W - 2, BOX_H - 2, 3.0F, 0xF00E1218);
		String text = query;
		int maxW = BOX_W - 8;
		while (font.getStringWidth(text) > maxW && text.length() > 0) {
			text = text.substring(1); // show the end of long searches
		}
		if (text.isEmpty() && !focused) {
			font.drawString(touch ? "Tap to search" : "Search (Ctrl+F)", x + 4, y + 2, 0xFF6B7280, false);
		} else {
			font.drawString(text, x + 4, y + 2, 0xFFE5E7EB, false);
			if (focused && (cursorBlink++ / 20) % 2 == 0) {
				int cx = x + 4 + font.getStringWidth(text);
				Gui.drawRect(cx, y + 2, cx + 1, y + 10, 0xFFE5E7EB);
			}
		}
	}

	/** A key in the container screen. Returns true if the search box used it. */
	public static boolean keyTyped(GuiContainer gui, char c, int key) {
		if (!on(gui)) {
			return false;
		}
		if (key == 33 && GuiScreen.isCtrlKeyDown()) { // Ctrl+F
			focused = true;
			return true;
		}
		if (!focused) {
			return false;
		}
		if (key == 1 || key == 28 || key == 156) { // Escape or Enter: stop typing (the search stays)
			focused = false;
			return true;
		}
		if (key == 14) { // Backspace
			if (!query.isEmpty()) {
				query = GuiScreen.isCtrlKeyDown() ? "" : query.substring(0, query.length() - 1);
			}
			return true;
		}
		if (c >= ' ' && c != 127 && c != '§' && query.length() < 40) {
			query += c;
		}
		return true; // while typing, keys don't move items or close the screen
	}

	/** A click in the container screen. Returns true if it was on the search box. */
	public static boolean mouseClicked(GuiContainer gui, int guiLeft, int guiTop, int xSize, int mouseX, int mouseY, int button) {
		if (!on(gui)) {
			return false;
		}
		int x = boxX(guiLeft, xSize), y = boxY(guiTop);
		boolean inside = mouseX >= x && mouseX < x + BOX_W && mouseY >= y && mouseY < y + BOX_H;
		if (inside) {
			focused = true;
			if (button == 1) {
				query = ""; // right-click clears it
			}
			return true;
		}
		focused = false;
		return false;
	}

	private static final int[] lastBox = new int[2];

	/** Self-test: the middle of the search box as last drawn (GUI units). */
	public static int[] testBox() {
		return new int[] { lastBox[0] + BOX_W / 2, lastBox[1] + BOX_H / 2 };
	}

	/** The search text (the Item List follows it). */
	public static String query() {
		return query;
	}

	/** True while typing in the search box on this screen (so phones show their keyboard). */
	public static boolean typing(GuiScreen gui) {
		return focused && screen == gui && gui != null;
	}

	/** The screen closed. */
	public static void closed() {
		screen = null;
		focused = false;
		cache.clear();
	}
}
