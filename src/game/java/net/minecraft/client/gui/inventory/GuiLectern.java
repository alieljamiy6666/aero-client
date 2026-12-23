package net.minecraft.client.gui.inventory;

import java.io.IOException;
import java.util.List;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.ContainerLectern;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.World;

/**
 * Aero Client (Minecraft 1.20): reading a book on a lectern (1.20's
 * LecternScreen): the book's pages, page arrows, "Done" and "Take Book".
 * Page turns and taking the book go to the server as menu buttons.
 */
public class GuiLectern extends GuiScreen {
	private static final ResourceLocation BOOK_TEXTURE = new ResourceLocation("textures/gui/book.png");
	private final ContainerLectern container;
	private GuiButton forward, back, take;

	public GuiLectern(InventoryPlayer inv, World world) {
		this.container = new ContainerLectern(inv);
	}

	public void initGui() {
		this.mc.player.openContainer = this.container;
		this.buttonList.clear();
		this.buttonList.add(new GuiButton(0, this.width / 2 - 100, 196, 98, 20, I18n.format("gui.done")));
		this.take = new GuiButton(1, this.width / 2 + 2, 196, 98, 20, I18n.format("lectern.take_book"));
		this.buttonList.add(this.take);
		int i = (this.width - 192) / 2;
		this.forward = new Arrow(2, i + 116, 159, true);
		this.back = new Arrow(3, i + 43, 159, false);
		this.buttonList.add(this.forward);
		this.buttonList.add(this.back);
	}

	public boolean doesGuiPauseGame() {
		return false;
	}

	private List<String> pages() {
		List<String> out = new java.util.ArrayList<String>();
		ItemStack book = this.container.getBook();
		NBTTagCompound tag = book.getTagCompound();

		if (tag != null) {
			NBTTagList list = tag.getTagList("pages", 8);

			for (int k = 0; k < list.tagCount(); ++k) {
				String raw = list.getStringTagAt(k);

				if (book.getItem() == Items.WRITTEN_BOOK) {
					try {
						ITextComponent c = ITextComponent.Serializer.jsonToComponent(raw);
						raw = c == null ? raw : c.getFormattedText();
					} catch (Exception e) {
						// (a plain page)
					}
				}

				out.add(raw);
			}
		}

		return out;
	}

	public void updateScreen() {
		super.updateScreen();
		int n = this.pages().size();
		int page = this.container.getPage();
		this.forward.visible = page < n - 1;
		this.back.visible = page > 0;
		this.take.enabled = this.mc.player.isAllowEdit();

		if (this.container.getBook().func_190926_b()) {
			this.mc.player.closeScreen();
		}
	}

	protected void actionPerformed(GuiButton button) throws IOException {
		if (button.id == 0) {
			this.mc.player.closeScreen();
		} else if (button.id == 1) {
			this.click(3);
		} else if (button.id == 2) {
			this.click(2);
		} else if (button.id == 3) {
			this.click(1);
		}
	}

	private void click(int id) {
		this.mc.playerController.sendEnchantPacket(this.container.windowId, id);
	}

	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 1 || keyCode == this.mc.gameSettings.keyBindInventory.getKeyCode()) {
			this.mc.player.closeScreen();
		}
	}

	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		this.mc.getTextureManager().bindTexture(BOOK_TEXTURE);
		int i = (this.width - 192) / 2;
		this.drawTexturedModalRect(i, 2, 0, 0, 192, 192);
		List<String> pages = this.pages();
		int page = Math.min(this.container.getPage(), Math.max(0, pages.size() - 1));
		String indicator = I18n.format("book.pageIndicator", page + 1, Math.max(pages.size(), 1));
		int w = this.fontRendererObj.getStringWidth(indicator);
		this.fontRendererObj.drawString(indicator, i - w + 192 - 44, 18, 0);

		if (!pages.isEmpty()) {
			List<String> lines = this.fontRendererObj.listFormattedStringToWidth(pages.get(page), 114);

			for (int k = 0; k < lines.size() && k < 14; ++k) {
				this.fontRendererObj.drawString(lines.get(k), i + 36, 32 + k * 9, 0);
			}
		}

		super.drawScreen(mouseX, mouseY, partialTicks);
	}

	/** 1.12's book page arrows. */
	static class Arrow extends GuiButton {
		private final boolean isForward;

		Arrow(int id, int x, int y, boolean forward) {
			super(id, x, y, 23, 13, "");
			this.isForward = forward;
		}

		public void func_191745_a(net.minecraft.client.Minecraft mc, int mouseX, int mouseY, float partialTicks) {
			if (this.visible) {
				boolean over = mouseX >= this.xPosition && mouseY >= this.yPosition
						&& mouseX < this.xPosition + this.width && mouseY < this.yPosition + this.height;
				GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
				mc.getTextureManager().bindTexture(BOOK_TEXTURE);
				this.drawTexturedModalRect(this.xPosition, this.yPosition, over ? 23 : 0, this.isForward ? 192 : 205, 23, 13);
			}
		}
	}
}
