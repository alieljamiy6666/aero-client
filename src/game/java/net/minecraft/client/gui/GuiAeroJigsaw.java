package net.minecraft.client.gui;

import java.io.IOException;

import io.netty.buffer.Unpooled;
import net.lax1dude.eaglercraft.Keyboard;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.CPacketCustomPayload;
import net.minecraft.tileentity.TileEntityJigsaw;
import net.minecraft.util.math.MathHelper;

/**
 * Aero Client (Minecraft 1.20 batch 17): 1.20's jigsaw block editor: Target Pool, Name, Target Name, Turns into,
 * Joint Type (blocks facing up or down), Levels, Keep Jigsaws, Generate, Done and Cancel.
 */
public class GuiAeroJigsaw extends GuiScreen {
	public static final String CHANNEL = "AERO|Jigsaw";
	private final TileEntityJigsaw jigsaw;
	private GuiTextField pool, name, target, finalState;
	private GuiButton jointButton, keepButton, generateButton, doneButton;
	private Levels levelsSlider;
	private String joint;
	private static int levels;
	private static boolean keepJigsaws = true;

	/** The levels slider (0 to 7). */
	class Levels extends GuiButton {
		boolean dragging;

		Levels(int id, int x, int y) {
			super(id, x, y, 100, 20, "");
			this.update();
		}

		void update() {
			this.displayString = I18n.format("jigsaw_block.levels", Integer.valueOf(levels));
		}

		protected int getHoverState(boolean mouseOver) {
			return 0;
		}

		void setFrom(int mouseX) {
			float f = MathHelper.clamp((float) (mouseX - (this.xPosition + 4)) / (float) (this.width - 8), 0.0F, 1.0F);
			levels = Math.round(f * 7.0F);
			this.update();
		}

		protected void mouseDragged(Minecraft mc, int mouseX, int mouseY) {
			if (this.visible) {
				if (this.dragging) {
					this.setFrom(mouseX);
				}

				mc.getTextureManager().bindTexture(BUTTON_TEXTURES);
				net.lax1dude.eaglercraft.opengl.GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
				int x = this.xPosition + (int) ((float) levels / 7.0F * (float) (this.width - 8));
				this.drawTexturedModalRect(x, this.yPosition, 0, 66, 4, 20);
				this.drawTexturedModalRect(x + 4, this.yPosition, 196, 66, 4, 20);
			}
		}

		public boolean mousePressed(Minecraft mc, int mouseX, int mouseY) {
			if (super.mousePressed(mc, mouseX, mouseY)) {
				this.setFrom(mouseX);
				this.dragging = true;
				return true;
			}

			return false;
		}

		public void mouseReleased(int mouseX, int mouseY) {
			this.dragging = false;
		}
	}

	public GuiAeroJigsaw(TileEntityJigsaw jigsaw) {
		this.jigsaw = jigsaw;
		this.joint = jigsaw.joint;
	}

	public void updateScreen() {
		this.pool.updateCursorCounter();
		this.name.updateCursorCounter();
		this.target.updateCursorCounter();
		this.finalState.updateCursorCounter();
	}

	private GuiTextField field(int id, int y, String text) {
		GuiTextField f = new GuiTextField(id, this.fontRendererObj, this.width / 2 - 152, y, 300, 20);
		f.setMaxStringLength(128);
		f.setText(text);
		return f;
	}

	public void initGui() {
		Keyboard.enableRepeatEvents(true);
		this.buttonList.clear();
		this.pool = this.field(10, 20, this.jigsaw.pool);
		this.name = this.field(11, 55, this.jigsaw.name);
		this.target = this.field(12, 90, this.jigsaw.target);
		this.finalState = this.field(13, 125, this.jigsaw.finalState);
		this.pool.setFocused(true);
		int jx = this.width / 2 - 152 + this.fontRendererObj.getStringWidth(I18n.format("jigsaw_block.joint_label")) + 10;
		this.jointButton = this.addButton(new GuiButton(1, jx, 150, 300 - (jx - (this.width / 2 - 152)), 20, ""));
		this.jointButton.visible = this.jigsaw.vertical();
		this.levelsSlider = this.addButton(new Levels(2, this.width / 2 - 154, 180));
		this.keepButton = this.addButton(new GuiButton(3, this.width / 2 - 50, 180, 100, 20, ""));
		this.generateButton = this.addButton(new GuiButton(4, this.width / 2 + 54, 180, 100, 20, I18n.format("jigsaw_block.generate")));
		this.doneButton = this.addButton(new GuiButton(0, this.width / 2 - 4 - 150, 210, 150, 20, I18n.format("gui.done")));
		this.addButton(new GuiButton(5, this.width / 2 + 4, 210, 150, 20, I18n.format("gui.cancel")));
		this.updateLabels();
	}

	private void updateLabels() {
		this.jointButton.displayString = I18n.format("jigsaw_block.joint." + this.joint);
		this.keepButton.displayString = I18n.format("jigsaw_block.keep_jigsaws") + ": " + I18n.format(keepJigsaws ? "options.on" : "options.off");
		boolean ok = !this.pool.getText().isEmpty() && !this.name.getText().isEmpty() && !this.target.getText().isEmpty()
				&& !this.finalState.getText().isEmpty();
		this.doneButton.enabled = ok;
		this.generateButton.enabled = ok;
	}

	public void onGuiClosed() {
		Keyboard.enableRepeatEvents(false);
	}

	private void send(boolean generate) {
		PacketBuffer b = new PacketBuffer(Unpooled.buffer());
		b.writeBlockPos(this.jigsaw.getPos());
		b.writeString(this.pool.getText());
		b.writeString(this.name.getText());
		b.writeString(this.target.getText());
		b.writeString(this.finalState.getText());
		b.writeString(this.joint);
		b.writeBoolean(generate);
		b.writeVarIntToBuffer(levels);
		b.writeBoolean(keepJigsaws);
		this.mc.getConnection().sendPacket(new CPacketCustomPayload(CHANNEL, b));
	}

	protected void actionPerformed(GuiButton button) throws IOException {
		if (!button.enabled) {
			return;
		}

		switch (button.id) {
		case 0:
			this.send(false);
			this.mc.displayGuiScreen(null);
			break;
		case 1:
			this.joint = "rollable".equals(this.joint) ? "aligned" : "rollable";
			break;
		case 3:
			keepJigsaws = !keepJigsaws;
			break;
		case 4:
			this.send(false);
			this.send(true);
			this.mc.displayGuiScreen(null);
			break;
		case 5:
			this.mc.displayGuiScreen(null);
			break;
		default:
			break;
		}

		this.updateLabels();
	}

	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 1) {
			this.mc.displayGuiScreen(null);
			return;
		}

		this.pool.textboxKeyTyped(typedChar, keyCode);
		this.name.textboxKeyTyped(typedChar, keyCode);
		this.target.textboxKeyTyped(typedChar, keyCode);
		this.finalState.textboxKeyTyped(typedChar, keyCode);
		this.updateLabels();

		if ((keyCode == 28 || keyCode == 156) && this.doneButton.enabled) {
			this.actionPerformed(this.doneButton);
		}
	}

	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		super.mouseClicked(mouseX, mouseY, mouseButton);
		this.pool.mouseClicked(mouseX, mouseY, mouseButton);
		this.name.mouseClicked(mouseX, mouseY, mouseButton);
		this.target.mouseClicked(mouseX, mouseY, mouseButton);
		this.finalState.mouseClicked(mouseX, mouseY, mouseButton);
	}

	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		int x = this.width / 2 - 153;
		this.drawString(this.fontRendererObj, I18n.format("jigsaw_block.pool"), x, 10, 10526880);
		this.pool.drawTextBox();
		this.drawString(this.fontRendererObj, I18n.format("jigsaw_block.name"), x, 45, 10526880);
		this.name.drawTextBox();
		this.drawString(this.fontRendererObj, I18n.format("jigsaw_block.target"), x, 80, 10526880);
		this.target.drawTextBox();
		this.drawString(this.fontRendererObj, I18n.format("jigsaw_block.final_state"), x, 115, 10526880);
		this.finalState.drawTextBox();

		if (this.jigsaw.vertical()) {
			this.drawString(this.fontRendererObj, I18n.format("jigsaw_block.joint_label"), x, 156, 16777215);
		}

		super.drawScreen(mouseX, mouseY, partialTicks);
	}

	/** The fields (for the tests). */
	public void aeroSet(String pool, String name, String target, String finalState) {
		this.pool.setText(pool);
		this.name.setText(name);
		this.target.setText(target);
		this.finalState.setText(finalState);
		this.updateLabels();
	}

	public void aeroDone() throws IOException {
		this.actionPerformed(this.doneButton);
	}

	public void aeroGenerate(int lv) {
		levels = lv;
		this.send(false);
		this.send(true);
	}
}
