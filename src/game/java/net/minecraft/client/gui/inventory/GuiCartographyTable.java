package net.minecraft.client.gui.inventory;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.ContainerCartographyTable;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraft.world.storage.MapData;

/** Aero Client (Minecraft 1.20): the cartography table screen, like 1.20.1's with its map previews. */
public class GuiCartographyTable extends GuiContainer {
	private static final ResourceLocation TEXTURE = new ResourceLocation("textures/gui/container/cartography_table.png");
	private final InventoryPlayer playerInventory;

	public GuiCartographyTable(InventoryPlayer inv, World world) {
		super(new ContainerCartographyTable(inv, world));
		this.playerInventory = inv;
	}

	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		super.drawScreen(mouseX, mouseY, partialTicks);
		this.func_191948_b(mouseX, mouseY);
	}

	protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
		this.fontRendererObj.drawString(I18n.format("container.cartography_table"), 8, 4, 4210752);
		this.fontRendererObj.drawString(this.playerInventory.getDisplayName().getUnformattedText(), 8,
				this.ySize - 94, 4210752);
	}

	protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		this.mc.getTextureManager().bindTexture(TEXTURE);
		int i = this.guiLeft, j = this.guiTop;
		this.drawTexturedModalRect(i, j, 0, 0, this.xSize, this.ySize);
		ItemStack add = this.inventorySlots.getSlot(1).getStack();
		boolean emptyMap = add.getItem() == Items.MAP, paper = add.getItem() == Items.PAPER,
				pane = add.getItem() == Item.getItemFromBlock(Blocks.GLASS_PANE);
		ItemStack map = this.inventorySlots.getSlot(0).getStack();
		boolean cannot = false;
		MapData data = null;

		if (map.getItem() == Items.FILLED_MAP) {
			data = Items.FILLED_MAP.getMapData(map, this.mc.world);

			if (data != null) {
				if (data.locked) {
					cannot = true;

					if (paper || pane) {
						this.drawTexturedModalRect(i + 35, j + 31, this.xSize + 50, 132, 28, 21);
					}
				}

				if (paper && data.scale >= 4) {
					cannot = true;
					this.drawTexturedModalRect(i + 35, j + 31, this.xSize + 50, 132, 28, 21);
				}
			}
		}

		if (paper && !cannot) {
			this.drawTexturedModalRect(i + 67, j + 13, this.xSize, 66, 66, 66);
			this.drawMap(data, i + 85, j + 31, 0.226F);
		} else if (emptyMap) {
			this.bind();
			this.drawTexturedModalRect(i + 67 + 16, j + 13, this.xSize, 132, 50, 66);
			this.drawMap(data, i + 86, j + 16, 0.34F);
			this.bind();
			GlStateManager.pushMatrix();
			GlStateManager.translate(0.0F, 0.0F, 1.0F);
			this.drawTexturedModalRect(i + 67, j + 13 + 16, this.xSize, 132, 50, 66);
			this.drawMap(data, i + 70, j + 32, 0.34F);
			GlStateManager.popMatrix();
		} else if (pane) {
			this.drawTexturedModalRect(i + 67, j + 13, this.xSize, 0, 66, 66);
			this.drawMap(data, i + 71, j + 17, 0.45F);
			this.bind();
			GlStateManager.pushMatrix();
			GlStateManager.translate(0.0F, 0.0F, 1.0F);
			this.drawTexturedModalRect(i + 66, j + 12, 0, this.ySize, 66, 66);
			GlStateManager.popMatrix();
		} else {
			this.drawTexturedModalRect(i + 67, j + 13, this.xSize, 0, 66, 66);
			this.drawMap(data, i + 71, j + 17, 0.45F);
		}

		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
	}

	private void bind() {
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		this.mc.getTextureManager().bindTexture(TEXTURE);
	}

	private void drawMap(MapData data, int x, int y, float scale) {
		if (data == null) {
			return;
		}

		GlStateManager.pushMatrix();
		GlStateManager.translate((float) x + 1, (float) y + 1, 1.0F);
		GlStateManager.scale(scale, scale, 1.0F);
		this.mc.entityRenderer.getMapItemRenderer().renderMap(data, true);
		GlStateManager.popMatrix();
		this.bind();
	}
}
