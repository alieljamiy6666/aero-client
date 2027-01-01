package net.minecraft.client.gui.inventory;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.ContainerFurnace;
import net.minecraft.inventory.IInventory;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.util.ResourceLocation;

public class GuiFurnace extends GuiContainer {
	private static final ResourceLocation FURNACE_GUI_TEXTURES = new ResourceLocation(
			"textures/gui/container/furnace.png");

	/** The player inventory bound to this GUI. */
	private final InventoryPlayer playerInventory;
	private final IInventory tileFurnace;

	/** Aero Client (Minecraft 1.20 batch 17): 1.13's recipe book, and its button. */
	private final net.minecraft.client.gui.recipebook.GuiAeroFurnaceBook aeroBook;
	private net.minecraft.client.gui.GuiButtonImage aeroBookButton;
	private boolean aeroNarrow;
	private static final ResourceLocation AERO_RECIPE_BUTTON = new ResourceLocation("textures/gui/recipe_button.png");

	public GuiFurnace(InventoryPlayer playerInv, IInventory furnaceInv) {
		super(new ContainerFurnace(playerInv, furnaceInv));
		this.playerInventory = playerInv;
		this.tileFurnace = furnaceInv;
		this.aeroBook = new net.minecraft.client.gui.recipebook.GuiAeroFurnaceBook(aeroKind(furnaceInv));
	}

	/** Which furnace this is: the smoker's and blast furnace's names say. */
	static int aeroKind(IInventory inv) {
		net.minecraft.util.text.ITextComponent name = inv instanceof net.minecraft.client.player.inventory.ContainerLocalMenu
				? ((net.minecraft.client.player.inventory.ContainerLocalMenu) inv).aeroTitle : inv.getDisplayName();
		String key = name instanceof net.minecraft.util.text.TextComponentTranslation
				? ((net.minecraft.util.text.TextComponentTranslation) name).getKey() : "";

		if (inv instanceof net.minecraft.tileentity.TileEntityAeroFurnace) {
			key = inv.getName();
		}

		return "container.smoker".equals(key) ? net.minecraft.client.gui.recipebook.GuiAeroFurnaceBook.SMOKER
				: "container.blast_furnace".equals(key) ? net.minecraft.client.gui.recipebook.GuiAeroFurnaceBook.BLAST_FURNACE
						: net.minecraft.client.gui.recipebook.GuiAeroFurnaceBook.FURNACE;
	}

	/** The book moves items with Aero Client's own server; on another server only its list shows. */
	private boolean aeroBookAllowed() {
		return !net.minecraft.init.AeroClientState.multiplayer;
	}

	public void initGui() {
		super.initGui();
		this.aeroNarrow = this.width < 379;
		this.aeroBook.init(this.mc, this.width, this.height, this.aeroNarrow);

		if (this.aeroBookAllowed()) {
			this.guiLeft = this.aeroBook.guiLeft(this.aeroNarrow, this.width, this.xSize);
			this.aeroBookButton = new net.minecraft.client.gui.GuiButtonImage(10, this.guiLeft + 20, this.height / 2 - 49, 20, 18, 0, 0, 19,
					AERO_RECIPE_BUTTON);
			this.buttonList.add(this.aeroBookButton);
		}
	}

	protected void actionPerformed(net.minecraft.client.gui.GuiButton button) throws java.io.IOException {
		if (button.id == 10 && this.aeroBookButton != null) {
			this.aeroBook.toggle();
			this.guiLeft = this.aeroBook.guiLeft(this.aeroNarrow, this.width, this.xSize);
			this.aeroBookButton.func_191746_c(this.guiLeft + 20, this.height / 2 - 49);
		}
	}

	public void updateScreen() {
		super.updateScreen();

		if (this.aeroBookAllowed()) {
			this.aeroBook.tick();
		}
	}

	public void onGuiClosed() {
		super.onGuiClosed();
		this.aeroBook.close();
	}

	private boolean aeroBookShown() {
		return this.aeroBookAllowed() && this.aeroBook.isOpen();
	}

	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws java.io.IOException {
		if (this.aeroBookShown() && this.aeroBook.mouseClicked(mouseX, mouseY, mouseButton, this.inventorySlots.windowId)) {
			return;
		}

		if (!(this.aeroBookShown() && this.aeroNarrow)) {
			super.mouseClicked(mouseX, mouseY, mouseButton);
		}
	}

	protected void handleMouseClick(net.minecraft.inventory.Slot slotIn, int slotId, int mouseButton, net.minecraft.inventory.ClickType type) {
		super.handleMouseClick(slotIn, slotId, mouseButton, type);
		this.aeroBook.slotClicked();
	}

	protected void keyTyped(char typedChar, int keyCode) throws java.io.IOException {
		if (this.aeroBookShown() && this.aeroBook.keyTyped(typedChar, keyCode)) {
			return;
		}

		super.keyTyped(typedChar, keyCode);
	}

	protected boolean isPointInRegion(int rectX, int rectY, int rectWidth, int rectHeight, int pointX, int pointY) {
		return (!this.aeroNarrow || !this.aeroBookShown()) && super.isPointInRegion(rectX, rectY, rectWidth, rectHeight, pointX, pointY);
	}

	/** A click outside both the furnace and the book drops what the mouse holds. */
	protected boolean func_193983_c(int mouseX, int mouseY, int guiLeft, int guiTop) {
		boolean outside = mouseX < guiLeft || mouseY < guiTop || mouseX >= guiLeft + this.xSize || mouseY >= guiTop + this.ySize;
		boolean onBook = this.aeroBookShown() && mouseX >= (this.width - 147) / 2 - (this.aeroNarrow ? 0 : 86) - 32
				&& mouseX < (this.width - 147) / 2 - (this.aeroNarrow ? 0 : 86) + 147 && mouseY >= (this.height - 166) / 2
				&& mouseY < (this.height - 166) / 2 + 166;
		return outside && !onBook;
	}

	/** The book (for the tests). */
	public net.minecraft.client.gui.recipebook.GuiAeroFurnaceBook aeroBook() {
		return this.aeroBook;
	}

	/**
	 * Draws the screen and all the components in it.
	 */
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();

		if (this.aeroBookShown() && this.aeroNarrow) {
			this.drawGuiContainerBackgroundLayer(partialTicks, mouseX, mouseY);
			this.aeroBook.render(mouseX, mouseY, partialTicks);
		} else {
			super.drawScreen(mouseX, mouseY, partialTicks);

			if (this.aeroBookShown()) {
				this.aeroBook.render(mouseX, mouseY, partialTicks);
				this.aeroBook.renderGhost(this.guiLeft, this.guiTop);
			}
		}

		this.func_191948_b(mouseX, mouseY);

		if (this.aeroBookShown()) {
			this.aeroBook.renderTooltip(this, mouseX, mouseY);
		}
	}

	/**
	 * Draw the foreground layer for the GuiContainer (everything in front of the
	 * items)
	 */
	protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
		String s = this.tileFurnace.getDisplayName().getUnformattedText();
		this.fontRendererObj.drawString(s, this.xSize / 2 - this.fontRendererObj.getStringWidth(s) / 2, 6, 4210752);
		this.fontRendererObj.drawString(this.playerInventory.getDisplayName().getUnformattedText(), 8,
				this.ySize - 96 + 2, 4210752);
	}

	/**
	 * Draws the background layer of this container (behind the items).
	 */
	protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		this.mc.getTextureManager().bindTexture(FURNACE_GUI_TEXTURES);
		int i = this.guiLeft;
		int j = this.guiTop;
		this.drawTexturedModalRect(i, j, 0, 0, this.xSize, this.ySize);

		if (TileEntityFurnace.isBurning(this.tileFurnace)) {
			int k = this.getBurnLeftScaled(13);
			this.drawTexturedModalRect(i + 56, j + 36 + 12 - k, 176, 12 - k, 14, k + 1);
		}

		int l = this.getCookProgressScaled(24);
		this.drawTexturedModalRect(i + 79, j + 34, 176, 14, l + 1, 16);
	}

	private int getCookProgressScaled(int pixels) {
		int i = this.tileFurnace.getField(2);
		int j = this.tileFurnace.getField(3);
		return j != 0 && i != 0 ? i * pixels / j : 0;
	}

	private int getBurnLeftScaled(int pixels) {
		int i = this.tileFurnace.getField(1);

		if (i == 0) {
			i = 200;
		}

		return this.tileFurnace.getField(0) * pixels / i;
	}
}
