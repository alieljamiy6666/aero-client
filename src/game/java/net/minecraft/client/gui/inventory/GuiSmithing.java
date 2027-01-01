package net.minecraft.client.gui.inventory;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.ContainerSmithing;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemSmithingTemplate;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the smithing screen, drawn like 1.20.1's
 * SmithingScreen: 1.20's texture, the grey "ghost" icons that cycle through
 * what each empty slot takes, the hints when you hover an empty slot, the red
 * X when the inputs make nothing, and the armor stand that wears the result.
 */
public class GuiSmithing extends GuiContainer {
	private static final ResourceLocation TEXTURE = new ResourceLocation("textures/gui/container/smithing.png");

	private static final List<String> TEMPLATE_ICONS = Arrays.asList("empty_slot_smithing_template_armor_trim",
			"empty_slot_smithing_template_netherite_upgrade");
	private static final List<String> TRIM_BASE_ICONS = Arrays.asList("empty_armor_slot_helmet",
			"empty_armor_slot_chestplate", "empty_armor_slot_leggings", "empty_armor_slot_boots");
	private static final List<String> TRIM_ADDITION_ICONS = Arrays.asList("empty_slot_ingot",
			"empty_slot_redstone_dust", "empty_slot_lapis_lazuli", "empty_slot_quartz", "empty_slot_diamond",
			"empty_slot_emerald", "empty_slot_amethyst_shard");
	private static final List<String> UPGRADE_BASE_ICONS = Arrays.asList("empty_armor_slot_helmet",
			"empty_slot_sword", "empty_armor_slot_chestplate", "empty_slot_pickaxe", "empty_armor_slot_leggings",
			"empty_slot_axe", "empty_armor_slot_boots", "empty_slot_hoe", "empty_slot_shovel");
	private static final List<String> UPGRADE_ADDITION_ICONS = Collections.singletonList("empty_slot_ingot");

	private static final int ICON_CHANGE_TICKS = 30;
	private static final int ICON_FADE_TICKS = 4;

	private final ContainerSmithing smithing;
	private final InventoryPlayer playerInventory;
	private final CyclingIcon[] icons = { new CyclingIcon(8, 48), new CyclingIcon(26, 48), new CyclingIcon(44, 48) };
	private EntityArmorStand armorStand;
	private ItemStack shownResult = ItemStack.field_190927_a;

	public GuiSmithing(InventoryPlayer playerInv, World worldIn) {
		super(new ContainerSmithing(playerInv, worldIn));
		this.smithing = (ContainerSmithing) this.inventorySlots;
		this.playerInventory = playerInv;
		this.armorStand = new EntityArmorStand(worldIn);
		this.armorStand.setNoBasePlate(true);
		this.armorStand.setShowArms(true);
	}

	public void updateScreen() {
		super.updateScreen();
		ItemStack template = this.smithing.inputs.getStackInSlot(ContainerSmithing.TEMPLATE);
		List<String> base = Collections.emptyList();
		List<String> addition = Collections.emptyList();

		if (template.getItem() instanceof ItemSmithingTemplate) {
			boolean upgrade = ((ItemSmithingTemplate) template.getItem()).isNetheriteUpgrade();
			base = upgrade ? UPGRADE_BASE_ICONS : TRIM_BASE_ICONS;
			addition = upgrade ? UPGRADE_ADDITION_ICONS : TRIM_ADDITION_ICONS;
		}

		this.icons[0].tick(TEMPLATE_ICONS);
		this.icons[1].tick(base);
		this.icons[2].tick(addition);
	}

	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		super.drawScreen(mouseX, mouseY, partialTicks);
		this.drawHints(mouseX, mouseY);
		this.func_191948_b(mouseX, mouseY);
	}

	protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
		GlStateManager.disableBlend();
		this.fontRendererObj.drawString(I18n.format("container.upgrade"), 44, 15, 4210752);
		this.fontRendererObj.drawString(this.playerInventory.getDisplayName().getUnformattedText(), 8,
				this.ySize - 96 + 2, 4210752);
	}

	protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		this.mc.getTextureManager().bindTexture(TEXTURE);
		int x = this.guiLeft;
		int y = this.guiTop;
		this.drawTexturedModalRect(x, y, 0, 0, this.xSize, this.ySize);

		for (int i = 0; i < 3; ++i) {
			if (!this.smithing.getSlot(i).getHasStack()) {
				this.icons[i].draw(x, y, partialTicks);
			}
		}

		if (this.smithing.hasRecipeError()) {
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
			this.mc.getTextureManager().bindTexture(TEXTURE);
			this.drawTexturedModalRect(x + 65, y + 46, this.xSize, 0, 28, 21);
		}

		this.drawArmorStand(x + 141, y + 75, 25);
	}

	/** The result, worn by (or held by) the armor stand, like 1.20's preview. */
	private void drawArmorStand(int x, int y, int scale) {
		ItemStack result = this.smithing.getResult();

		if (!ItemStack.areItemStacksEqual(result, this.shownResult)) {
			this.shownResult = result.copy();

			for (EntityEquipmentSlot slot : EntityEquipmentSlot.values()) {
				this.armorStand.setItemStackToSlot(slot, ItemStack.field_190927_a);
			}

			if (!result.func_190926_b()) {
				EntityEquipmentSlot slot = result.getItem() instanceof ItemArmor
						? ((ItemArmor) result.getItem()).armorType
						: EntityEquipmentSlot.OFFHAND;
				this.armorStand.setItemStackToSlot(slot, result.copy());
			}
		}

		EntityArmorStand stand = this.armorStand;
		GlStateManager.enableColorMaterial();
		GlStateManager.pushMatrix();
		GlStateManager.translate((float) x, (float) y, 50.0F);
		GlStateManager.scale((float) (-scale), (float) scale, (float) scale);
		GlStateManager.rotate(180.0F, 0.0F, 0.0F, 1.0F);
		GlStateManager.rotate(135.0F, 0.0F, 1.0F, 0.0F);
		RenderHelper.enableStandardItemLighting();
		GlStateManager.rotate(-135.0F, 0.0F, 1.0F, 0.0F);
		GlStateManager.rotate(-25.0F, 1.0F, 0.0F, 0.0F);
		// 1.20: body turned 210 degrees in its coordinates (= 30 here), head pitched 25 down
		stand.renderYawOffset = 30.0F;
		stand.prevRenderYawOffset = 30.0F;
		stand.rotationYaw = 30.0F;
		stand.prevRotationYaw = 30.0F;
		stand.rotationYawHead = 30.0F;
		stand.prevRotationYawHead = 30.0F;
		stand.rotationPitch = 25.0F;
		stand.prevRotationPitch = 25.0F;
		RenderManager rendermanager = this.mc.getRenderManager();
		rendermanager.setPlayerViewY(180.0F);
		rendermanager.setRenderShadow(false);
		rendermanager.doRenderEntity(stand, 0.0D, 0.0D, 0.0D, 0.0F, 1.0F, false);
		rendermanager.setRenderShadow(true);
		GlStateManager.popMatrix();
		RenderHelper.disableStandardItemLighting();
		GlStateManager.disableRescaleNormal();
		GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
		GlStateManager.disableTexture2D();
		GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
	}

	/** 1.20's onboarding hints: what goes in the empty slot under the mouse. */
	private void drawHints(int mouseX, int mouseY) {
		if (!this.mc.player.inventory.getItemStack().func_190926_b()) {
			return;
		}

		String hint = null;

		if (this.smithing.hasRecipeError() && this.isPointInRegion(65, 46, 28, 21, mouseX, mouseY)) {
			hint = I18n.format("container.upgrade.error_tooltip");
		}

		ItemStack template = this.smithing.inputs.getStackInSlot(ContainerSmithing.TEMPLATE);

		for (int i = 0; i < 3; ++i) {
			if (this.smithing.getSlot(i).getHasStack()
					|| !this.isPointInRegion(this.icons[i].x, this.icons[i].y, 16, 16, mouseX, mouseY)) {
				continue;
			}

			if (template.func_190926_b()) {
				if (i == ContainerSmithing.TEMPLATE) {
					hint = I18n.format("container.upgrade.missing_template_tooltip");
				}
			} else if (template.getItem() instanceof ItemSmithingTemplate) {
				ItemSmithingTemplate t = (ItemSmithingTemplate) template.getItem();

				if (i == ContainerSmithing.BASE) {
					hint = t.baseSlotDescription();
				} else if (i == ContainerSmithing.ADDITION) {
					hint = t.additionSlotDescription();
				}
			}
		}

		if (hint != null) {
			this.drawHoveringText(this.fontRendererObj.listFormattedStringToWidth(hint, 115), mouseX, mouseY);
		}
	}

	/** One slot's ghost icons, faded from one to the next every 1.5 seconds (1.20's CyclingSlotBackground). */
	private class CyclingIcon {
		final int x, y;
		List<String> list = Collections.emptyList();
		int index;
		int ticks;

		CyclingIcon(int x, int y) {
			this.x = x;
			this.y = y;
		}

		void tick(List<String> newList) {
			if (!newList.equals(this.list)) {
				this.list = newList;
				this.index = 0;
			}

			if (!this.list.isEmpty() && ++this.ticks % ICON_CHANGE_TICKS == 0) {
				this.index = (this.index + 1) % this.list.size();
			}
		}

		void draw(int left, int top, float partialTicks) {
			if (this.list.isEmpty()) {
				return;
			}

			float alpha = 1.0F;

			if (this.list.size() > 1 && this.ticks >= ICON_CHANGE_TICKS) {
				alpha = Math.min((float) (this.ticks % ICON_CHANGE_TICKS) + partialTicks, (float) ICON_FADE_TICKS)
						/ (float) ICON_FADE_TICKS;
			}

			GlStateManager.enableBlend();
			GlStateManager.blendFunc(770, 771);
			GuiSmithing.this.mc.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);

			if (alpha < 1.0F) {
				int previous = (this.index - 1 + this.list.size()) % this.list.size();
				this.drawIcon(left, top, this.list.get(previous), 1.0F - alpha);
			}

			this.drawIcon(left, top, this.list.get(this.index), alpha);
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
			GlStateManager.disableBlend();
		}

		private void drawIcon(int left, int top, String name, float alpha) {
			TextureAtlasSprite sprite = GuiSmithing.this.mc.getTextureMapBlocks()
					.getAtlasSprite("minecraft:items/" + name);
			GlStateManager.color(1.0F, 1.0F, 1.0F, alpha);
			GuiSmithing.this.drawTexturedModalRect(left + this.x, top + this.y, sprite, 16, 16);
		}
	}
}
