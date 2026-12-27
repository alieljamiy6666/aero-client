package net.minecraft.client.gui.recipebook;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import net.lax1dude.eaglercraft.Keyboard;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.CPacketCustomPayload;
import net.minecraft.tileentity.TileEntityAeroFurnace;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client (Minecraft 1.20 batch 17): 1.13's recipe book in the furnace, smoker and blast furnace: the
 * cooking recipes this kind of furnace takes, in tabs (all, food, blocks, misc), a search box, the "Showing
 * Smeltable" filter and pages. Clicking a recipe puts its ingredient in the input slot (one more, or a full stack
 * with shift); without the ingredient, the recipe shows as a ghost in the slots.
 */
public class GuiAeroFurnaceBook extends Gui {
	public static final String CHANNEL = net.minecraft.inventory.ContainerFurnace.AERO_SMELT_CHANNEL;
	static final ResourceLocation TEXTURE = new ResourceLocation("textures/gui/recipe_book.png");
	public static final int FURNACE = 0, BLAST_FURNACE = 1, SMOKER = 2;
	static final int ALL = 0, FOOD = 1, BLOCKS = 2, MISC = 3;

	/** A cooking recipe: what goes in, what comes out. */
	public static final class Recipe {
		public final ItemStack in, out;
		final int category;

		Recipe(ItemStack in, ItemStack out) {
			this.in = in;
			this.out = out;
			this.category = out.getItem() instanceof ItemFood ? FOOD
					: Block.getBlockFromItem(out.getItem()) != Blocks.AIR ? BLOCKS : MISC;
		}
	}

	private final int kind;
	private final int[] tabs;
	private Minecraft mc;
	private int width, height, xOffset;
	private GuiTextField search;
	private int tab = ALL;
	private int page;
	private final List<Recipe> shown = new ArrayList<Recipe>();
	private Recipe ghost;
	private float time;
	private String lastSearch = "";
	private int lastInventory = -1;

	public GuiAeroFurnaceBook(int kind) {
		this.kind = kind;
		this.tabs = kind == SMOKER ? new int[] { ALL, FOOD } : kind == BLAST_FURNACE ? new int[] { ALL, BLOCKS, MISC } : new int[] { ALL, FOOD, BLOCKS, MISC };
	}

	// ---------------------------------------------------------------- the open and filter settings (kept in options.txt)

	public boolean isOpen() {
		return (Minecraft.getMinecraft().gameSettings.aeroFurnaceBook >> (this.kind * 2) & 1) != 0;
	}

	boolean filtering() {
		return (Minecraft.getMinecraft().gameSettings.aeroFurnaceBook >> (this.kind * 2 + 1) & 1) != 0;
	}

	private void set(int bit, boolean on) {
		net.minecraft.client.settings.GameSettings gs = Minecraft.getMinecraft().gameSettings;
		gs.aeroFurnaceBook = on ? gs.aeroFurnaceBook | 1 << bit : gs.aeroFurnaceBook & ~(1 << bit);
		gs.saveOptions();
	}

	public void toggle() {
		this.set(this.kind * 2, !this.isOpen());
		this.ghost = null;
		this.refresh(true);
	}

	// ---------------------------------------------------------------- layout

	public void init(Minecraft mc, int width, int height, boolean narrow) {
		this.mc = mc;
		this.width = width;
		this.height = height;
		this.xOffset = narrow ? 0 : 86;
		int x = this.left(), y = this.top();
		this.search = new GuiTextField(0, mc.fontRendererObj, x + 25, y + 14, 80, mc.fontRendererObj.FONT_HEIGHT + 5);
		this.search.setMaxStringLength(50);
		this.search.setEnableBackgroundDrawing(false);
		this.search.setVisible(true);
		this.search.setTextColor(16777215);
		this.search.setText(this.lastSearch);
		Keyboard.enableRepeatEvents(true);
		this.refresh(false);
	}

	public void close() {
		Keyboard.enableRepeatEvents(false);
	}

	int left() {
		return (this.width - 147) / 2 - this.xOffset;
	}

	int top() {
		return (this.height - 166) / 2;
	}

	/** The container screen's left edge: moved right while the book is open (as 1.12's crafting book does). */
	public int guiLeft(boolean narrow, int width, int xSize) {
		return this.isOpen() && !narrow ? 177 + (width - xSize - 200) / 2 : (width - xSize) / 2;
	}

	// ---------------------------------------------------------------- recipes

	/** The cooking recipes this kind of furnace takes. */
	public static List<Recipe> recipes(int kind) {
		List<Recipe> l = new ArrayList<Recipe>();

		for (Map.Entry<ItemStack, ItemStack> e : FurnaceRecipes.instance().getSmeltingList().entrySet()) {
			ItemStack in = e.getKey(), out = e.getValue();

			if (in.func_190926_b() || out.func_190926_b()) {
				continue;
			}

			if (kind != FURNACE && !TileEntityAeroFurnace.accepts(kind == BLAST_FURNACE, in, out)) {
				continue;
			}

			l.add(new Recipe(in, out));
		}

		return l;
	}

	/** Whether the player has the ingredient. */
	boolean smeltable(Recipe r) {
		for (ItemStack s : this.mc.player.inventory.mainInventory) {
			if (matches(r.in, s)) {
				return true;
			}
		}

		return false;
	}

	static boolean matches(ItemStack want, ItemStack s) {
		return !s.func_190926_b() && s.getItem() == want.getItem() && (want.getMetadata() == 32767 || want.getMetadata() == s.getMetadata());
	}

	void refresh(boolean firstPage) {
		this.shown.clear();
		String q = this.search == null ? "" : this.search.getText().trim().toLowerCase(Locale.ROOT);

		for (Recipe r : recipes(this.kind)) {
			if (this.tab != ALL && r.category != this.tab) {
				continue;
			}

			if (this.filtering() && !this.smeltable(r)) {
				continue;
			}

			if (!q.isEmpty() && !r.out.getDisplayName().toLowerCase(Locale.ROOT).contains(q)) {
				continue;
			}

			this.shown.add(r);
		}

		if (firstPage || this.page >= this.pages()) {
			this.page = 0;
		}
	}

	int pages() {
		return Math.max(1, (this.shown.size() + 19) / 20);
	}

	/** Keeps the smeltable marks right when the inventory changes. */
	public void tick() {
		if (this.isOpen() && this.mc != null) {
			int n = this.mc.player.inventory.func_194015_p();

			if (n != this.lastInventory) {
				this.lastInventory = n;
				this.refresh(false);
			}
		}
	}

	// ---------------------------------------------------------------- drawing

	private static ItemStack icon(int category, int kind, int which) {
		switch (category) {
		case FOOD:
			return new ItemStack(Items.PORKCHOP);
		case BLOCKS:
			return kind == BLAST_FURNACE ? new ItemStack(Blocks.REDSTONE_ORE) : new ItemStack(Blocks.STONE);
		case MISC:
			return kind == BLAST_FURNACE ? (which == 0 ? new ItemStack(Items.IRON_SHOVEL) : new ItemStack(Items.GOLDEN_LEGGINGS))
					: (which == 0 ? new ItemStack(Items.LAVA_BUCKET) : new ItemStack(Items.EMERALD));
		default:
			return new ItemStack(Items.COMPASS);
		}
	}

	public void render(int mouseX, int mouseY, float partialTicks) {
		if (!this.isOpen()) {
			return;
		}

		if (!GuiScreen.isCtrlKeyDown()) {
			this.time += partialTicks;
		}

		int x = this.left(), y = this.top();
		RenderHelper.enableGUIStandardItemLighting();
		GlStateManager.disableLighting();
		GlStateManager.pushMatrix();
		GlStateManager.translate(0.0F, 0.0F, 100.0F);
		this.mc.getTextureManager().bindTexture(TEXTURE);
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		this.drawTexturedModalRect(x, y, 1, 1, 147, 166);
		this.search.drawTextBox();

		if (this.search.getText().isEmpty() && !this.search.isFocused()) {
			this.mc.fontRendererObj.drawString(I18n.format("gui.recipebook.search_hint"), x + 25, y + 14, 0xFF808080 & 0xFFFFFF);
		}

		RenderHelper.disableStandardItemLighting();
		RenderItem ri = this.mc.getRenderItem();

		// the tabs down the left side
		for (int t = 0; t < this.tabs.length; ++t) {
			int tx = x - 30, ty = y + 3 + 27 * t;
			boolean selected = this.tabs[t] == this.tab;
			this.mc.getTextureManager().bindTexture(TEXTURE);
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
			GlStateManager.disableDepth();
			this.drawTexturedModalRect(selected ? tx - 2 : tx, ty, selected ? 188 : 153, 2, 35, 27);
			GlStateManager.enableDepth();
			RenderHelper.enableGUIStandardItemLighting();
			GlStateManager.disableLighting();

			if (this.tabs[t] == MISC) {
				ri.renderItemAndEffectIntoGUI(icon(MISC, this.kind, 0), tx + 3, ty + 5);
				ri.renderItemAndEffectIntoGUI(icon(MISC, this.kind, 1), tx + 14, ty + 5);
			} else {
				ri.renderItemAndEffectIntoGUI(icon(this.tabs[t], this.kind, 0), tx + 9, ty + 5);
			}

			GlStateManager.enableLighting();
			RenderHelper.disableStandardItemLighting();
		}

		// the "Showing Smeltable" filter
		this.mc.getTextureManager().bindTexture(TEXTURE);
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		boolean overToggle = this.overToggle(mouseX, mouseY);
		this.drawTexturedModalRect(x + 110, y + 12, 152 + (this.filtering() ? 28 : 0), 182 + (overToggle ? 18 : 0), 26, 16);

		// the recipes, 20 to a page
		for (int i = 0; i < 20; ++i) {
			int idx = this.page * 20 + i;

			if (idx >= this.shown.size()) {
				break;
			}

			Recipe r = this.shown.get(idx);
			int bx = x + 11 + 25 * (i % 5), by = y + 31 + 25 * (i / 5);
			this.mc.getTextureManager().bindTexture(TEXTURE);
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
			GlStateManager.disableLighting();
			this.drawTexturedModalRect(bx, by, this.smeltable(r) ? 29 : 54, 206, 25, 25);
			RenderHelper.enableGUIStandardItemLighting();
			ri.renderItemAndEffectIntoGUI(r.out, bx + 4, by + 4);
			RenderHelper.disableStandardItemLighting();
		}

		// the pages
		if (this.pages() > 1) {
			String s = this.page + 1 + "/" + this.pages();
			this.mc.fontRendererObj.drawString(s, x - this.mc.fontRendererObj.getStringWidth(s) / 2 + 73, y + 141, -1);
			this.mc.getTextureManager().bindTexture(TEXTURE);
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

			if (this.page < this.pages() - 1) {
				this.drawTexturedModalRect(x + 93, y + 137, 1, 208 + (inside(mouseX, mouseY, x + 93, y + 137, 12, 17) ? 18 : 0), 12, 17);
			}

			if (this.page > 0) {
				this.drawTexturedModalRect(x + 38, y + 137, 14, 208 + (inside(mouseX, mouseY, x + 38, y + 137, 12, 17) ? 18 : 0), 12, 17);
			}
		}

		GlStateManager.popMatrix();
	}

	/** The ghost of a recipe whose ingredient the player doesn't have, in the furnace's slots. */
	public void renderGhost(int guiLeft, int guiTop) {
		if (this.ghost == null || !this.isOpen()) {
			return;
		}

		RenderItem ri = this.mc.getRenderItem();
		RenderHelper.enableGUIStandardItemLighting();
		GlStateManager.disableLighting();
		int[][] at = { { 116, 35 }, { 56, 17 } };
		ItemStack[] what = { this.ghost.out, this.ghost.in.getMetadata() == 32767 ? new ItemStack(this.ghost.in.getItem()) : this.ghost.in };

		for (int i = 0; i < 2; ++i) {
			int j = guiLeft + at[i][0], k = guiTop + at[i][1];

			if (i == 0) {
				Gui.drawRect(j - 4, k - 4, j + 20, k + 20, 822018048);
			} else {
				Gui.drawRect(j, k, j + 16, k + 16, 822018048);
			}

			GlStateManager.disableLighting();
			ri.renderItemAndEffectIntoGUI(this.mc.player, what[i], j, k);
			GlStateManager.depthFunc(516);
			Gui.drawRect(j, k, j + 16, k + 16, 822083583);
			GlStateManager.depthFunc(515);
			GlStateManager.enableLighting();
		}

		RenderHelper.disableStandardItemLighting();
	}

	/** Tooltips: a recipe's result, the filter's words. */
	public void renderTooltip(GuiScreen screen, int mouseX, int mouseY) {
		if (!this.isOpen()) {
			return;
		}

		int x = this.left(), y = this.top();

		if (this.overToggle(mouseX, mouseY)) {
			String key = this.filtering() ? (this.kind == BLAST_FURNACE ? "gui.recipebook.toggleRecipes.blastable"
					: this.kind == SMOKER ? "gui.recipebook.toggleRecipes.smokable" : "gui.recipebook.toggleRecipes.smeltable")
					: "gui.recipebook.toggleRecipes.all";
			screen.drawCreativeTabHoveringText(I18n.format(key), mouseX, mouseY);
			return;
		}

		Recipe r = this.recipeAt(mouseX, mouseY);

		if (r != null) {
			screen.drawHoveringText(screen.func_191927_a(r.out), mouseX, mouseY);
		}
	}

	private boolean overToggle(int mouseX, int mouseY) {
		return inside(mouseX, mouseY, this.left() + 110, this.top() + 12, 26, 16);
	}

	static boolean inside(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && my >= y && mx < x + w && my < y + h;
	}

	Recipe recipeAt(int mouseX, int mouseY) {
		int x = this.left(), y = this.top();

		for (int i = 0; i < 20; ++i) {
			int idx = this.page * 20 + i;

			if (idx >= this.shown.size()) {
				break;
			}

			if (inside(mouseX, mouseY, x + 11 + 25 * (i % 5), y + 31 + 25 * (i / 5), 25, 25)) {
				return this.shown.get(idx);
			}
		}

		return null;
	}

	// ---------------------------------------------------------------- input

	/** A click; whether the book took it. */
	public boolean mouseClicked(int mouseX, int mouseY, int button, int windowId) {
		if (!this.isOpen()) {
			return false;
		}

		int x = this.left(), y = this.top();
		this.search.mouseClicked(mouseX, mouseY, button);

		if (inside(mouseX, mouseY, x + 25, y + 14, 80, 14)) {
			return true;
		}

		if (this.overToggle(mouseX, mouseY)) {
			this.set(this.kind * 2 + 1, !this.filtering());
			this.refresh(true);
			return true;
		}

		for (int t = 0; t < this.tabs.length; ++t) {
			if (inside(mouseX, mouseY, x - 30, y + 3 + 27 * t, 35, 27)) {
				if (this.tab != this.tabs[t]) {
					this.tab = this.tabs[t];
					this.refresh(true);
				}

				return true;
			}
		}

		if (this.pages() > 1 && this.page < this.pages() - 1 && inside(mouseX, mouseY, x + 93, y + 137, 12, 17)) {
			++this.page;
			return true;
		}

		if (this.pages() > 1 && this.page > 0 && inside(mouseX, mouseY, x + 38, y + 137, 12, 17)) {
			--this.page;
			return true;
		}

		Recipe r = this.recipeAt(mouseX, mouseY);

		if (r != null) {
			this.pick(r, GuiScreen.isShiftKeyDown(), windowId);
			return true;
		}

		return inside(mouseX, mouseY, x, y, 147, 166);
	}

	/** Puts a recipe's ingredient in the input slot (the server moves it), or shows its ghost. */
	public void pick(Recipe r, boolean full, int windowId) {
		if (!this.smeltable(r)) {
			this.ghost = r;
			return;
		}

		this.ghost = null;
		PacketBuffer b = new PacketBuffer(io.netty.buffer.Unpooled.buffer());
		b.writeInt(windowId);
		b.writeVarIntToBuffer(Item.getIdFromItem(r.in.getItem()));
		b.writeInt(r.in.getMetadata());
		b.writeBoolean(full);
		this.mc.player.connection.sendPacket(new CPacketCustomPayload(CHANNEL, b));
	}

	/** A slot was clicked: the ghost goes. */
	public void slotClicked() {
		this.ghost = null;
	}

	public boolean keyTyped(char c, int key) {
		if (!this.isOpen() || !this.search.isFocused()) {
			return false;
		}

		if (key == 1) {
			return false;
		}

		if (this.search.textboxKeyTyped(c, key)) {
			String s = this.search.getText();

			if (!s.equals(this.lastSearch)) {
				this.lastSearch = s;
				this.refresh(true);
			}

			return true;
		}

		return this.mc.gameSettings.keyBindInventory.getKeyCode() != key;
	}

	/** The recipes on the page (for the tests). */
	public List<Recipe> shown() {
		return this.shown;
	}

	public int tabCount() {
		return this.tabs.length;
	}
}
