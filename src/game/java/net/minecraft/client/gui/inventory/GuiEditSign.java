package net.minecraft.client.gui.inventory;

import java.io.IOException;

import net.lax1dude.eaglercraft.Keyboard;
import net.lax1dude.eaglercraft.minecraft.GuiScreenVisualViewport;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.block.Block;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.Blocks;
import net.minecraft.network.play.client.CPacketUpdateSign;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.ChatAllowedCharacters;
import net.minecraft.util.text.TextComponentString;

public class GuiEditSign extends GuiScreenVisualViewport {
	/** Reference to the sign object. */
	private final TileEntitySign tileSign;

	/** Counts the number of screen updates. */
	private int updateCounter;

	/** The index of the line that is being edited. */
	private int editLine;

	/** "Done" button for the GUI. */
	private GuiButton doneBtn;

	/**
	 * Aero Client (1.20): the lines being edited. A hanging sign has a front and a
	 * back; the server says which side this screen is for.
	 */
	private final net.minecraft.util.text.ITextComponent[] lines;

	public GuiEditSign(TileEntitySign teSign) {
		this.tileSign = teSign;
		this.lines = teSign.getText(teSign.editingBack);
	}

	/**
	 * Adds the buttons (and other controls) to the screen in question. Called when
	 * the GUI is displayed and when the window resizes, the buttonList is cleared
	 * beforehand.
	 */
	public void initGui() {
		this.buttonList.clear();
		Keyboard.enableRepeatEvents(true);
		this.doneBtn = this
				.addButton(new GuiButton(0, this.width / 2 - 100, this.height / 4 + 120, I18n.format("gui.done")));
		this.tileSign.setEditable(false);
	}

	/**
	 * Called when the screen is unloaded. Used to disable keyboard repeat events
	 */
	public void onGuiClosed() {
		Keyboard.enableRepeatEvents(false);
		NetHandlerPlayClient nethandlerplayclient = this.mc.getConnection();

		if (nethandlerplayclient != null) {
			nethandlerplayclient.sendPacket(new CPacketUpdateSign(this.tileSign.getPos(), this.lines));
		}

		this.tileSign.setEditable(true);
	}

	/**
	 * Called from the main game loop to update the screen.
	 */
	public void updateScreen0() {
		++this.updateCounter;
	}

	/**
	 * Called by the controls from the buttonList when activated. (Mouse pressed for
	 * buttons)
	 */
	protected void actionPerformed(GuiButton button) throws IOException {
		if (button.enabled) {
			if (button.id == 0) {
				this.tileSign.markDirty();
				this.mc.displayGuiScreen((GuiScreen) null);
			}
		}
	}

	/**
	 * Fired when a key is typed (except F11 which toggles full screen). This is the
	 * equivalent of KeyListener.keyTyped(KeyEvent e). Args : character (character
	 * on the key), keyCode (lwjgl Keyboard key code)
	 */
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 200) {
			this.editLine = this.editLine - 1 & 3;
		}

		if (keyCode == 208 || keyCode == 28 || keyCode == 156) {
			this.editLine = this.editLine + 1 & 3;
		}

		String s = this.lines[this.editLine].getUnformattedText();

		if (keyCode == 14 && !s.isEmpty()) {
			s = s.substring(0, s.length() - 1);
		}

		if (ChatAllowedCharacters.isAllowedCharacter(typedChar)
				&& this.fontRendererObj.getStringWidth(s + typedChar) <= (this.tileSign instanceof net.minecraft.tileentity.TileEntityHangingSign
						? net.minecraft.tileentity.TileEntityHangingSign.MAX_LINE_WIDTH : 90)) {
			s = s + typedChar;
		}

		this.lines[this.editLine] = new TextComponentString(s);

		if (keyCode == 1) {
			this.actionPerformed(this.doneBtn);
		}
	}

	/**
	 * Draws the screen and all the components in it.
	 */
	/**
	 * Aero Client (Minecraft 1.20): the hanging sign edit screen draws a flat
	 * picture of the sign (textures/gui/hanging_signs/) with the text on it, like
	 * 1.20's HangingSignEditScreen.
	 */
	private void drawHangingSign() {
		String wood = "oak";
		Block block = this.tileSign.getBlockType();

		if (block instanceof net.minecraft.block.BlockHangingSignBase) {
			wood = ((net.minecraft.block.BlockHangingSignBase) block).wood;
		}

		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.pushMatrix();
		GlStateManager.translate((float) (this.width / 2), 125.0F, 50.0F);
		GlStateManager.pushMatrix();
		GlStateManager.translate(0.0F, -13.0F, 0.0F);
		GlStateManager.scale(4.5F, 4.5F, 1.0F);
		this.mc.getTextureManager().bindTexture(
				new net.minecraft.util.ResourceLocation("textures/gui/hanging_signs/" + wood + ".png"));
		GlStateManager.enableBlend();
		drawModalRectWithCustomSizedTexture(-8, -8, 0.0F, 0.0F, 16, 16, 16.0F, 16.0F);
		GlStateManager.popMatrix();
		GlStateManager.translate(0.0F, 0.0F, 4.0F);
		int lineHeight = net.minecraft.tileentity.TileEntityHangingSign.LINE_HEIGHT;
		int half = 4 * lineHeight / 2;
		boolean blink = this.updateCounter / 6 % 2 == 0;

		for (int j = 0; j < this.lines.length; ++j) {
			String s = this.lines[j] == null ? "" : this.lines[j].getUnformattedText();

			if (j == this.editLine && blink) {
				s = "> " + s + " <";
			}

			this.fontRendererObj.drawString(s, -this.fontRendererObj.getStringWidth(s) / 2, j * lineHeight - half,
					TileEntitySign.textColor(this.tileSign.getColor(this.tileSign.editingBack)));
		}

		GlStateManager.popMatrix();
	}

	public void drawScreen0(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		this.drawCenteredString(this.fontRendererObj, I18n.format("sign.edit"), this.width / 2, 40, 16777215);

		if (this.tileSign instanceof net.minecraft.tileentity.TileEntityHangingSign) {
			this.drawHangingSign();
			super.drawScreen0(mouseX, mouseY, partialTicks);
			return;
		}

		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
		GlStateManager.pushMatrix();
		GlStateManager.translate((float) (this.width / 2), 0.0F, 50.0F);
		float f = 93.75F;
		GlStateManager.scale(-93.75F, -93.75F, -93.75F);
		GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
		Block block = this.tileSign.getBlockType();

		if (block instanceof net.minecraft.block.BlockStandingSign) {
			float f1 = (float) (this.tileSign.getBlockMetadata() * 360) / 16.0F;
			GlStateManager.rotate(f1, 0.0F, 1.0F, 0.0F);
			GlStateManager.translate(0.0F, -1.0625F, 0.0F);
		} else {
			int i = this.tileSign.getBlockMetadata();
			float f2 = 0.0F;

			if (i == 2) {
				f2 = 180.0F;
			}

			if (i == 4) {
				f2 = 90.0F;
			}

			if (i == 5) {
				f2 = -90.0F;
			}

			GlStateManager.rotate(f2, 0.0F, 1.0F, 0.0F);
			GlStateManager.translate(0.0F, -1.0625F, 0.0F);
		}

		if (this.updateCounter / 6 % 2 == 0) {
			this.tileSign.lineBeingEdited = this.editLine;
		}

		// Aero Client (1.20): show the side being edited, at its full text color
		if (this.tileSign.editingBack) {
			GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
		}

		net.minecraft.client.renderer.tileentity.AeroSignText.guiPreview = true;
		net.minecraft.client.renderer.tileentity.TileEntitySignRenderer.drawBlockModel = true;
		TileEntityRendererDispatcher.instance.renderTileEntityAt(this.tileSign, -0.5D, -0.75D, -0.5D, 0.0F);
		net.minecraft.client.renderer.tileentity.TileEntitySignRenderer.drawBlockModel = false;
		net.minecraft.client.renderer.tileentity.AeroSignText.guiPreview = false;
		this.tileSign.lineBeingEdited = -1;
		GlStateManager.popMatrix();
		super.drawScreen0(mouseX, mouseY, partialTicks);
	}
}
