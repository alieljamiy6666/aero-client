package net.minecraft.client.gui.inventory;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.ContainerGrindstone;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

/** Aero Client (Minecraft 1.20): the grindstone screen (red cross when the inputs make nothing). */
public class GuiGrindstone extends GuiContainer {
	private static final ResourceLocation TEXTURE = new ResourceLocation("textures/gui/container/grindstone.png");
	private final ContainerGrindstone grindstone;
	private final InventoryPlayer playerInventory;

	public GuiGrindstone(InventoryPlayer inv, World world) {
		super(new ContainerGrindstone(inv, world));
		this.grindstone = (ContainerGrindstone) this.inventorySlots;
		this.playerInventory = inv;
	}

	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		super.drawScreen(mouseX, mouseY, partialTicks);
		this.func_191948_b(mouseX, mouseY);
	}

	protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
		this.fontRendererObj.drawString(I18n.format("container.grindstone_title"), 8, 6, 4210752);
		this.fontRendererObj.drawString(this.playerInventory.getDisplayName().getUnformattedText(), 8,
				this.ySize - 94, 4210752);
	}

	protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		this.mc.getTextureManager().bindTexture(TEXTURE);
		this.drawTexturedModalRect(this.guiLeft, this.guiTop, 0, 0, this.xSize, this.ySize);

		if (this.grindstone.hasError()) {
			this.drawTexturedModalRect(this.guiLeft + 92, this.guiTop + 31, this.xSize, 0, 28, 21);
		}
	}
}
