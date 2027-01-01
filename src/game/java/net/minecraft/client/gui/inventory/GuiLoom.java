package net.minecraft.client.gui.inventory;

import java.io.IOException;
import java.util.List;

import net.lax1dude.eaglercraft.Mouse;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.AeroSounds;
import net.minecraft.inventory.ContainerLoom;
import net.minecraft.inventory.Slot;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemBanner;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.BannerPattern;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): the loom screen, like 1.20.1's LoomScreen: a
 * 4 x 4 grid of patterns (grey banner, white pattern) with a scroll bar, and
 * the finished banner on the right.
 */
public class GuiLoom extends GuiContainer {
	private static final ResourceLocation TEXTURE = new ResourceLocation("textures/gui/container/loom.png");
	private final ContainerLoom loom;
	private final InventoryPlayer playerInventory;
	private float scroll;
	private boolean scrolling;
	private int startRow;

	public GuiLoom(InventoryPlayer inv, World world) {
		super(new ContainerLoom(inv, world));
		this.loom = (ContainerLoom) this.inventorySlots;
		this.playerInventory = inv;
	}

	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		super.drawScreen(mouseX, mouseY, partialTicks);
		this.func_191948_b(mouseX, mouseY);
	}

	protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
		this.fontRendererObj.drawString(I18n.format("container.loom"), 8, 4, 4210752);
		this.fontRendererObj.drawString(this.playerInventory.getDisplayName().getUnformattedText(), 8,
				this.ySize - 94, 4210752);
	}

	private boolean displayPatterns() {
		return this.loom.getSlot(0).getHasStack() && this.loom.getSlot(1).getHasStack()
				&& !this.loom.getSelectable().isEmpty();
	}

	private int totalRows() {
		return (this.loom.getSelectable().size() + 3) / 4;
	}

	protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		this.mc.getTextureManager().bindTexture(TEXTURE);
		int i = this.guiLeft, j = this.guiTop;
		this.drawTexturedModalRect(i, j, 0, 0, this.xSize, this.ySize);
		Slot banner = this.loom.getSlot(0), dye = this.loom.getSlot(1), pattern = this.loom.getSlot(2),
				result = this.loom.getSlot(3);

		if (!banner.getHasStack()) {
			this.drawTexturedModalRect(i + banner.xDisplayPosition, j + banner.yDisplayPosition, this.xSize, 0, 16, 16);
		}

		if (!dye.getHasStack()) {
			this.drawTexturedModalRect(i + dye.xDisplayPosition, j + dye.yDisplayPosition, this.xSize + 16, 0, 16, 16);
		}

		if (!pattern.getHasStack()) {
			this.drawTexturedModalRect(i + pattern.xDisplayPosition, j + pattern.yDisplayPosition, this.xSize + 32, 0,
					16, 16);
		}

		boolean show = this.displayPatterns();
		int k = (int) (41.0F * this.scroll);
		this.drawTexturedModalRect(i + 119, j + 13 + k, 232 + (show && this.totalRows() > 4 ? 0 : 12), 0, 12, 15);

		if (this.loom.hasMaxPatterns()) {
			this.drawTexturedModalRect(i + result.xDisplayPosition - 2, j + result.yDisplayPosition - 2, this.xSize, 17,
					17, 16);
		} else if (!this.loom.getResult().func_190926_b()) {
			this.drawBanner(this.loom.getResult(), i + 141, j + 8, 20, 40);
		}

		if (show) {
			List<BannerPattern> list = this.loom.getSelectable();

			for (int n = 0; n < 4; ++n) {
				for (int o = 0; o < 4; ++o) {
					int q = (n + this.startRow) * 4 + o;

					if (q >= list.size()) {
						break;
					}

					int r = i + 60 + o * 14, s = j + 13 + n * 14;
					boolean over = mouseX >= r && mouseY >= s && mouseX < r + 14 && mouseY < s + 14;
					int v = q == this.loom.getSelected() ? this.ySize + 14 : over ? this.ySize + 28 : this.ySize;
					GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
					this.mc.getTextureManager().bindTexture(TEXTURE);
					this.drawTexturedModalRect(r, s, 0, v, 14, 14);
					this.drawPreview(list.get(q), r + 4, s + 2, 5, 10);
				}
			}
		}

		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
	}

	/** A banner's flag (1.12's own layered banner texture, front of the flag only), drawn flat. */
	private void drawBanner(ItemStack stack, int x, int y, int w, int h) {
		List<BannerPattern> pats = new java.util.ArrayList<BannerPattern>();
		List<EnumDyeColor> cols = new java.util.ArrayList<EnumDyeColor>();
		pats.add(BannerPattern.BASE);
		cols.add(ItemBanner.getBaseColor(stack));
		NBTTagCompound be = stack.getSubCompound("BlockEntityTag");

		if (be != null && be.hasKey("Patterns", 9)) {
			NBTTagList list = be.getTagList("Patterns", 10);

			for (int k = 0; k < list.tagCount() && k < 6; ++k) {
				NBTTagCompound p = list.getCompoundTagAt(k);
				BannerPattern pat = BannerPattern.func_190994_a(p.getString("Pattern"));

				if (pat != null) {
					pats.add(pat);
					cols.add(EnumDyeColor.byDyeDamage(p.getInteger("Color")));
				}
			}
		}

		this.drawFlag(pats, cols, x, y, w, h);
	}

	private void drawPreview(BannerPattern pattern, int x, int y, int w, int h) {
		this.drawFlag(java.util.Arrays.asList(BannerPattern.BASE, pattern),
				java.util.Arrays.asList(EnumDyeColor.GRAY, EnumDyeColor.WHITE), x, y, w, h);
	}

	private void drawFlag(List<BannerPattern> pats, List<EnumDyeColor> cols, int x, int y, int w, int h) {
		StringBuilder id = new StringBuilder();

		for (int k = 0; k < pats.size(); ++k) {
			id.append(pats.get(k).func_190993_b()).append(cols.get(k).getDyeDamage());
		}

		ResourceLocation tex = net.minecraft.client.renderer.BannerTextures.BANNER_DESIGNS
				.getResourceLocation("loom" + id, pats, cols);

		if (tex == null) {
			return;
		}

		this.mc.getTextureManager().bindTexture(tex);
		GlStateManager.enableBlend();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		Gui.drawScaledCustomSizeModalRect(x, y, 1.0F, 1.0F, 20, 40, w, h, 64.0F, 64.0F);
	}

	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		this.scrolling = false;

		if (this.displayPatterns()) {
			int i = this.guiLeft + 60, j = this.guiTop + 13;

			for (int n = 0; n < 4; ++n) {
				for (int o = 0; o < 4; ++o) {
					double dx = mouseX - (i + o * 14);
					double dy = mouseY - (j + n * 14);
					int q = (n + this.startRow) * 4 + o;

					if (dx >= 0.0D && dy >= 0.0D && dx < 14.0D && dy < 14.0D && this.loom.enchantItem(this.mc.player, q)) {
						this.mc.getSoundHandler()
								.playSound(PositionedSoundRecord.getMasterRecord(AeroSounds.LOOM_SELECT_PATTERN, 1.0F));
						this.mc.playerController.sendEnchantPacket(this.loom.windowId, q);
						return;
					}
				}
			}

			int sx = this.guiLeft + 119, sy = this.guiTop + 9;

			if (mouseX >= sx && mouseX < sx + 12 && mouseY >= sy && mouseY < sy + 56) {
				this.scrolling = true;
			}
		}

		super.mouseClicked(mouseX, mouseY, mouseButton);
	}

	protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
		int rows = this.totalRows() - 4;

		if (this.scrolling && this.displayPatterns() && rows > 0) {
			int top = this.guiTop + 13, bottom = top + 56;
			this.scroll = MathHelper.clamp(((float) mouseY - top - 7.5F) / ((bottom - top) - 15.0F), 0.0F, 1.0F);
			this.startRow = Math.max((int) (this.scroll * rows + 0.5D), 0);
			return;
		}

		super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
	}

	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		int rows = this.totalRows() - 4;

		if (wheel != 0 && this.displayPatterns() && rows > 0) {
			this.scroll = MathHelper.clamp(this.scroll - (wheel > 0 ? 1.0F : -1.0F) / rows, 0.0F, 1.0F);
			this.startRow = Math.max((int) (this.scroll * rows + 0.5D), 0);
		}
	}
}
