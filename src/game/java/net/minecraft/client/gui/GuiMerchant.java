package net.minecraft.client.gui;

import io.netty.buffer.Unpooled;
import java.io.IOException;
import net.lax1dude.eaglercraft.Mouse;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.IMerchant;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.ContainerMerchant;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.CPacketCustomPayload;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): 1.20's MerchantScreen. The trades are listed on the left (7 at a time, with
 * a scroll bar); picking one fills the payment slots. The title has the villager's level (Novice to Master)
 * and an XP bar shows how far it is to the next one, with the picked trade's XP. A trade that's out of stock
 * is crossed out, and a discounted price shows the usual price struck through.
 */
public class GuiMerchant extends GuiContainer {
	private static final ResourceLocation VILLAGER_LOCATION = new ResourceLocation("textures/gui/container/villager2.png");
	private static final int TEX_W = 512, TEX_H = 256;
	private static final int NUMBER_OF_OFFER_BUTTONS = 7;

	private final IMerchant merchant;
	private final ITextComponent chatComponent;
	/** The picked trade. */
	private int shopItem;
	private final TradeOfferButton[] tradeOfferButtons = new TradeOfferButton[NUMBER_OF_OFFER_BUTTONS];
	private int scrollOff;
	private boolean isDragging;

	public GuiMerchant(InventoryPlayer playerInventory, IMerchant merchant, World worldIn) {
		super(new ContainerMerchant(playerInventory, merchant, worldIn));
		this.merchant = merchant;
		this.chatComponent = merchant.getDisplayName();
		this.xSize = 276;
		this.ySize = 166;
	}

	public void initGui() {
		super.initGui();
		int i = (this.width - this.xSize) / 2;
		int j = (this.height - this.ySize) / 2;
		int k = j + 16 + 2;

		for (int l = 0; l < NUMBER_OF_OFFER_BUTTONS; ++l) {
			this.tradeOfferButtons[l] = (TradeOfferButton) this.addButton(new TradeOfferButton(100 + l, i + 5, k, l));
			k += 20;
		}
	}

	private MerchantRecipeList offers() {
		return this.merchant.getRecipes(this.mc.player);
	}

	public int aeroSelectedTrade() {
		return this.shopItem;
	}

	public int aeroScroll() {
		return this.scrollOff;
	}

	/** 1.20's postButtonClick: the trade is picked here and on the server (which fills the payment slots). */
	private void postButtonClick() {
		((ContainerMerchant) this.inventorySlots).setCurrentRecipeIndex(this.shopItem);
		PacketBuffer packetbuffer = new PacketBuffer(Unpooled.buffer());
		packetbuffer.writeInt(this.shopItem);
		this.mc.getConnection().sendPacket(new CPacketCustomPayload("MC|TrSel", packetbuffer));
	}

	/** Picks a trade, as a click on it in the list would. */
	public void aeroPick(int index) {
		this.shopItem = index;
		this.postButtonClick();
	}

	protected void actionPerformed(GuiButton button) throws IOException {
		if (button instanceof TradeOfferButton) {
			this.shopItem = ((TradeOfferButton) button).index + this.scrollOff;
			this.postButtonClick();
		}
	}

	protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
		MerchantRecipeList offers = this.offers();
		int level = offers == null || !offers.aeroInfo ? 0 : offers.aeroLevel;
		String title = this.chatComponent.getFormattedText();

		if (level > 0 && level <= 5 && offers.aeroShowProgress) {
			title = title + " - " + I18n.format("merchant.level." + level);
		}

		this.fontRendererObj.drawString(title, 49 + this.xSize / 2 - this.fontRendererObj.getStringWidth(title) / 2, 6, 4210752);
		this.fontRendererObj.drawString(I18n.format("container.inventory"), 107, this.ySize - 94, 4210752);
		String trades = I18n.format("merchant.trades");
		this.fontRendererObj.drawString(trades, 5 - this.fontRendererObj.getStringWidth(trades) / 2 + 48, 6, 4210752);
	}

	protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		this.mc.getTextureManager().bindTexture(VILLAGER_LOCATION);
		int i = (this.width - this.xSize) / 2;
		int j = (this.height - this.ySize) / 2;
		drawModalRectWithCustomSizedTexture(i, j, 0.0F, 0.0F, this.xSize, this.ySize, TEX_W, TEX_H);
		MerchantRecipeList offers = this.offers();

		if (offers != null && !offers.isEmpty()) {
			int k = this.shopItem;

			if (k < 0 || k >= offers.size()) {
				return;
			}

			if (((MerchantRecipe) offers.get(k)).isRecipeDisabled()) {
				drawModalRectWithCustomSizedTexture(this.guiLeft + 83 + 99, this.guiTop + 35, 311.0F, 0.0F, 28, 21, TEX_W, TEX_H);
			}
		}
	}

	private void renderProgressBar(int x, int y, MerchantRecipe offer, MerchantRecipeList offers) {
		int level = offers.aeroLevel;
		int xp = offers.aeroXp;

		if (level < 5) {
			this.mc.getTextureManager().bindTexture(VILLAGER_LOCATION);
			drawModalRectWithCustomSizedTexture(x + 136, y + 16, 0.0F, 186.0F, 102, 5, TEX_W, TEX_H);
			int min = net.minecraft.entity.passive.AeroTrades.minXp(level);

			if (xp >= min && level >= 1) {
				float f = 100.0F / (float) (net.minecraft.entity.passive.AeroTrades.maxXp(level) - min);
				int done = Math.min(MathHelper.floor(f * (float) (xp - min)), 100);
				drawModalRectWithCustomSizedTexture(x + 136, y + 16, 0.0F, 191.0F, done + 1, 5, TEX_W, TEX_H);
				int future = offer.aeroXp;

				if (future > 0) {
					int w = Math.min(MathHelper.floor((float) future * f), 100 - done);
					drawModalRectWithCustomSizedTexture(x + 136 + done + 1, y + 16 + 1, 2.0F, 182.0F, w, 3, TEX_W, TEX_H);
				}
			}
		}
	}

	private void renderScroller(int x, int y, MerchantRecipeList offers) {
		int i = offers.size() + 1 - NUMBER_OF_OFFER_BUTTONS;
		this.mc.getTextureManager().bindTexture(VILLAGER_LOCATION);

		if (i > 1) {
			int j = 139 - (27 + (i - 1) * 139 / i);
			int k = 1 + j / i + 139 / i;
			int top = Math.min(113, this.scrollOff * k);

			if (this.scrollOff == i - 1) {
				top = 113;
			}

			drawModalRectWithCustomSizedTexture(x + 94, y + 18 + top, 0.0F, 199.0F, 6, 27, TEX_W, TEX_H);
		} else {
			drawModalRectWithCustomSizedTexture(x + 94, y + 18, 6.0F, 199.0F, 6, 27, TEX_W, TEX_H);
		}
	}

	private void renderItem(ItemStack stack, int x, int y, String text) {
		RenderHelper.enableGUIStandardItemLighting();
		GlStateManager.enableDepth();
		this.itemRender.renderItemAndEffectIntoGUI(stack, x, y);
		this.itemRender.renderItemOverlayIntoGUI(this.fontRendererObj, stack, x, y, text);
		RenderHelper.disableStandardItemLighting();
	}

	/** 1.20's renderAndDecorateCostA: a changed price shows the usual one struck through, then the new one. */
	private void renderCostA(ItemStack real, int base, int x, int y) {
		RenderHelper.enableGUIStandardItemLighting();
		GlStateManager.enableDepth();
		this.itemRender.renderItemAndEffectIntoGUI(real, x, y);

		if (base < 0 || base == real.func_190916_E()) {
			this.itemRender.renderItemOverlayIntoGUI(this.fontRendererObj, real, x, y, null);
			RenderHelper.disableStandardItemLighting();
		} else {
			ItemStack shown = real.copy();
			shown.func_190920_e(base);
			this.itemRender.renderItemOverlayIntoGUI(this.fontRendererObj, shown, x, y, base == 1 ? "1" : null);
			this.itemRender.renderItemOverlayIntoGUI(this.fontRendererObj, real, x + 14, y, real.func_190916_E() == 1 ? "1" : null);
			RenderHelper.disableStandardItemLighting();
			GlStateManager.disableDepth();
			GlStateManager.disableLighting();
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
			this.mc.getTextureManager().bindTexture(VILLAGER_LOCATION);
			drawModalRectWithCustomSizedTexture(x + 7, y + 12, 0.0F, 176.0F, 9, 2, TEX_W, TEX_H);
			GlStateManager.enableDepth();
		}
	}

	private void renderButtonArrows(MerchantRecipe offer, int x, int y) {
		GlStateManager.disableDepth();
		GlStateManager.disableLighting();
		GlStateManager.enableBlend();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		this.mc.getTextureManager().bindTexture(VILLAGER_LOCATION);
		drawModalRectWithCustomSizedTexture(x + 5 + 35 + 20, y + 3, offer.isRecipeDisabled() ? 25.0F : 15.0F, 171.0F, 10, 9, TEX_W, TEX_H);
		GlStateManager.enableDepth();
	}

	private boolean canScroll(int size) {
		return size > NUMBER_OF_OFFER_BUTTONS;
	}

	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		MerchantRecipeList offers = this.offers();

		for (TradeOfferButton b : this.tradeOfferButtons) {
			b.visible = offers != null && b.index < offers.size();
		}

		this.drawDefaultBackground();
		super.drawScreen(mouseX, mouseY, partialTicks);

		if (offers != null && !offers.isEmpty()) {
			int i = (this.width - this.xSize) / 2;
			int j = (this.height - this.ySize) / 2;
			int k = j + 16 + 1;
			int l = i + 5 + 5;
			GlStateManager.pushMatrix();
			GlStateManager.disableLighting();
			GlStateManager.disableDepth();
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
			this.renderScroller(i, j, offers);
			this.itemRender.zLevel = 100.0F;
			int index = 0;

			for (MerchantRecipe offer : offers) {
				if (this.canScroll(offers.size()) && (index < this.scrollOff || index >= NUMBER_OF_OFFER_BUTTONS + this.scrollOff)) {
					++index;
				} else {
					int y = k + 2;
					this.renderCostA(offer.getItemToBuy(), offer.aeroShownBase, l, y);
					ItemStack b = offer.getSecondItemToBuy();

					if (!b.func_190926_b()) {
						this.renderItem(b, i + 5 + 35, y, null);
					}

					this.renderButtonArrows(offer, i, y);
					this.renderItem(offer.getItemToSell(), i + 5 + 68, y, null);
					k += 20;
					++index;
				}
			}

			this.itemRender.zLevel = 0.0F;
			GlStateManager.disableLighting();
			GlStateManager.disableDepth();
			MerchantRecipe selected = (MerchantRecipe) offers.get(MathHelper.clamp(this.shopItem, 0, offers.size() - 1));

			if (offers.aeroInfo && offers.aeroShowProgress) {
				GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
				this.renderProgressBar(i, j, selected, offers);
			}

			if (selected.isRecipeDisabled() && this.isPointInRegion(186, 35, 22, 21, mouseX, mouseY) && offers.aeroCanRestock) {
				this.drawCreativeTabHoveringText(I18n.format("merchant.deprecated"), mouseX, mouseY);
			}

			for (TradeOfferButton b : this.tradeOfferButtons) {
				if (b.visible && mouseX >= b.xPosition && mouseY >= b.yPosition && mouseX < b.xPosition + b.width
						&& mouseY < b.yPosition + b.height && offers.size() > b.index + this.scrollOff) {
					MerchantRecipe offer = (MerchantRecipe) offers.get(b.index + this.scrollOff);

					if (mouseX < b.xPosition + 20) {
						this.renderToolTip(offer.getItemToBuy(), mouseX, mouseY);
					} else if (mouseX < b.xPosition + 50 && mouseX > b.xPosition + 30) {
						if (!offer.getSecondItemToBuy().func_190926_b()) {
							this.renderToolTip(offer.getSecondItemToBuy(), mouseX, mouseY);
						}
					} else if (mouseX > b.xPosition + 65) {
						this.renderToolTip(offer.getItemToSell(), mouseX, mouseY);
					}
				}
			}

			GlStateManager.popMatrix();
			GlStateManager.enableDepth();
		}

		this.func_191948_b(mouseX, mouseY);
	}

	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int d = Mouse.getEventDWheel();
		MerchantRecipeList offers = this.offers();

		if (d != 0 && offers != null && this.canScroll(offers.size())) {
			int max = offers.size() - NUMBER_OF_OFFER_BUTTONS;
			this.scrollOff = MathHelper.clamp(this.scrollOff - (d > 0 ? 1 : -1), 0, max);
		}
	}

	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		this.isDragging = false;
		MerchantRecipeList offers = this.offers();
		int i = (this.width - this.xSize) / 2;
		int j = (this.height - this.ySize) / 2;

		if (offers != null && this.canScroll(offers.size()) && mouseX > i + 94 && mouseX < i + 94 + 6 && mouseY > j + 18
				&& mouseY <= j + 18 + 139 + 1) {
			this.isDragging = true;
		}

		super.mouseClicked(mouseX, mouseY, mouseButton);
	}

	protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
		MerchantRecipeList offers = this.offers();

		if (this.isDragging && offers != null) {
			int j = this.guiTop + 18;
			int k = j + 139;
			int l = offers.size() - NUMBER_OF_OFFER_BUTTONS;
			float f = ((float) mouseY - (float) j - 13.5F) / ((float) (k - j) - 27.0F);
			f = f * (float) l + 0.5F;
			this.scrollOff = MathHelper.clamp((int) f, 0, l);
		} else {
			super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
		}
	}

	protected void mouseReleased(int mouseX, int mouseY, int state) {
		this.isDragging = false;
		super.mouseReleased(mouseX, mouseY, state);
	}

	public IMerchant getMerchant() {
		return this.merchant;
	}

	/** A row of the list: the trade's items are drawn over it by the screen. */
	static class TradeOfferButton extends GuiButton {
		final int index;

		TradeOfferButton(int id, int x, int y, int index) {
			super(id, x, y, 88, 20, "");
			this.index = index;
		}
	}
}
