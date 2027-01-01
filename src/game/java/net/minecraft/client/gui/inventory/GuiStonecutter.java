package net.minecraft.client.gui.inventory;

import java.io.IOException;
import java.util.List;

import net.lax1dude.eaglercraft.Mouse;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.inventory.ContainerStonecutter;
import net.minecraft.item.crafting.AeroStonecutting;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the stonecutter screen, like 1.20.1's
 * StonecutterScreen: 4 x 3 recipe buttons with a scroll bar.
 */
public class GuiStonecutter extends GuiContainer {
	private static final ResourceLocation TEXTURE = new ResourceLocation("textures/gui/container/stonecutter.png");
	private final ContainerStonecutter cutter;
	private final InventoryPlayer playerInventory;
	private float scroll;
	private boolean scrolling;
	private int startIndex;
	private boolean displayRecipes;

	public GuiStonecutter(InventoryPlayer inv, World world) {
		super(new ContainerStonecutter(inv, world));
		this.cutter = (ContainerStonecutter) this.inventorySlots;
		this.playerInventory = inv;
		this.cutter.listener = new Runnable() {
			public void run() {
				GuiStonecutter.this.displayRecipes = GuiStonecutter.this.cutter.hasInput();

				if (!GuiStonecutter.this.displayRecipes) {
					GuiStonecutter.this.scroll = 0.0F;
					GuiStonecutter.this.startIndex = 0;
				}
			}
		};
	}

	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.displayRecipes = this.cutter.hasInput();
		this.drawDefaultBackground();
		super.drawScreen(mouseX, mouseY, partialTicks);
		this.drawRecipeTooltips(mouseX, mouseY);
		this.func_191948_b(mouseX, mouseY);
	}

	protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
		this.fontRendererObj.drawString(I18n.format("container.stonecutter"), 8, 4, 4210752);
		this.fontRendererObj.drawString(this.playerInventory.getDisplayName().getUnformattedText(), 8,
				this.ySize - 94, 4210752);
	}

	protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		this.mc.getTextureManager().bindTexture(TEXTURE);
		int x = this.guiLeft, y = this.guiTop;
		this.drawTexturedModalRect(x, y, 0, 0, this.xSize, this.ySize);
		int k = (int) (41.0F * this.scroll);
		this.drawTexturedModalRect(x + 119, y + 15 + k, 176 + (this.isScrollBarActive() ? 0 : 12), 0, 12, 15);
		int lx = x + 52, ly = y + 14;
		int end = this.startIndex + 12;
		this.drawButtons(mouseX, mouseY, lx, ly, end);
		this.drawRecipes(lx, ly, end);
	}

	private void drawButtons(int mouseX, int mouseY, int x, int y, int end) {
		List<AeroStonecutting.Recipe> recipes = this.cutter.getRecipes();

		for (int i = this.startIndex; i < end && i < recipes.size(); ++i) {
			int j = i - this.startIndex;
			int bx = x + j % 4 * 16;
			int by = y + j / 4 * 18 + 2;
			int v = this.ySize;

			if (i == this.cutter.getSelected()) {
				v += 18;
			} else if (mouseX >= bx && mouseY >= by && mouseX < bx + 16 && mouseY < by + 18) {
				v += 36;
			}

			this.drawTexturedModalRect(bx, by - 1, 0, v, 16, 18);
		}
	}

	private void drawRecipes(int x, int y, int end) {
		List<AeroStonecutting.Recipe> recipes = this.cutter.getRecipes();

		if (!this.displayRecipes) {
			return;
		}

		RenderHelper.enableGUIStandardItemLighting();

		for (int i = this.startIndex; i < end && i < recipes.size(); ++i) {
			int j = i - this.startIndex;
			this.itemRender.renderItemAndEffectIntoGUI(recipes.get(i).result, x + j % 4 * 16, y + j / 4 * 18 + 2);
		}

		RenderHelper.disableStandardItemLighting();
	}

	private void drawRecipeTooltips(int mouseX, int mouseY) {
		if (!this.displayRecipes) {
			return;
		}

		List<AeroStonecutting.Recipe> recipes = this.cutter.getRecipes();
		int x = this.guiLeft + 52, y = this.guiTop + 14;

		for (int i = this.startIndex; i < this.startIndex + 12 && i < recipes.size(); ++i) {
			int j = i - this.startIndex;
			int bx = x + j % 4 * 16, by = y + j / 4 * 18 + 2;

			if (mouseX >= bx && mouseX < bx + 16 && mouseY >= by && mouseY < by + 18) {
				this.renderToolTip(recipes.get(i).result, mouseX, mouseY);
			}
		}
	}

	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		this.scrolling = false;

		if (this.displayRecipes) {
			int x = this.guiLeft + 52, y = this.guiTop + 14;
			List<AeroStonecutting.Recipe> recipes = this.cutter.getRecipes();

			for (int i = this.startIndex; i < this.startIndex + 12 && i < recipes.size(); ++i) {
				int j = i - this.startIndex;
				double dx = mouseX - (x + j % 4 * 16);
				double dy = mouseY - (y + j / 4 * 18);

				if (dx >= 0.0D && dy >= 0.0D && dx < 16.0D && dy < 18.0D && this.cutter.enchantItem(this.mc.player, i)) {
					this.mc.getSoundHandler()
							.playSound(PositionedSoundRecord.getMasterRecord(AeroSounds.STONECUTTER_SELECT_RECIPE, 1.0F));
					this.mc.playerController.sendEnchantPacket(this.cutter.windowId, i);
					return;
				}
			}

			int sx = this.guiLeft + 119, sy = this.guiTop + 9;

			if (mouseX >= sx && mouseX < sx + 12 && mouseY >= sy && mouseY < sy + 54) {
				this.scrolling = true;
			}
		}

		super.mouseClicked(mouseX, mouseY, mouseButton);
	}

	protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
		if (this.scrolling && this.isScrollBarActive()) {
			int top = this.guiTop + 14, bottom = top + 54;
			this.scroll = MathHelper.clamp(((float) mouseY - top - 7.5F) / ((bottom - top) - 15.0F), 0.0F, 1.0F);
			this.startIndex = (int) (this.scroll * this.getOffscreenRows() + 0.5D) * 4;
			return;
		}

		super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
	}

	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();

		if (wheel != 0 && this.isScrollBarActive()) {
			int rows = this.getOffscreenRows();
			this.scroll = MathHelper.clamp(this.scroll - (wheel > 0 ? 1.0F : -1.0F) / rows, 0.0F, 1.0F);
			this.startIndex = (int) (this.scroll * rows + 0.5D) * 4;
		}
	}

	private boolean isScrollBarActive() {
		return this.displayRecipes && this.cutter.getRecipes().size() > 12;
	}

	private int getOffscreenRows() {
		return (this.cutter.getRecipes().size() + 4 - 1) / 4 - 3;
	}
}
