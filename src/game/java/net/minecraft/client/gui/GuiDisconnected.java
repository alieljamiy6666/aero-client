package net.minecraft.client.gui;

import java.io.IOException;
import java.util.List;

import net.lax1dude.eaglercraft.sp.SingleplayerServerController;
import net.lax1dude.eaglercraft.sp.gui.GuiScreenIntegratedServerBusy;
import net.lax1dude.eaglercraft.sp.ipc.IPCPacket15Crashed;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;

public class GuiDisconnected extends GuiScreen {
	private final String reason;
	private final ITextComponent message;
	private List<String> multilineMessage;
	private final GuiScreen parentScreen;
	private int textHeight;
	private boolean aeroInitDone; // Aero Client: Auto Reconnect
	private int aeroButtonY;

	public GuiDisconnected(GuiScreen screen, String reasonLocalizationKey, ITextComponent chatComp) {
		this.parentScreen = screen;
		this.reason = I18n.format(reasonLocalizationKey);
		this.message = chatComp;
	}

	/**
	 * Fired when a key is typed (except F11 which toggles full screen). This is the
	 * equivalent of KeyListener.keyTyped(KeyEvent e). Args : character (character
	 * on the key), keyCode (lwjgl Keyboard key code)
	 */
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
	}

	/**
	 * Adds the buttons (and other controls) to the screen in question. Called when
	 * the GUI is displayed and when the window resizes, the buttonList is cleared
	 * beforehand.
	 */
	public void initGui() {
		this.buttonList.clear();
		this.multilineMessage = this.fontRendererObj.listFormattedStringToWidth(this.message.getFormattedText(),
				this.width - 50);
		this.textHeight = this.multilineMessage.size() * this.fontRendererObj.FONT_HEIGHT;
		this.aeroButtonY = Math.min(this.height / 2 + this.textHeight / 2 + this.fontRendererObj.FONT_HEIGHT, this.height - 30);
		this.buttonList.add(new GuiButton(0, this.width / 2 - 100, this.aeroButtonY, I18n.format("gui.toMenu")));
		net.aeroclient.module.utility.AutoReconnectModule.init(this.buttonList, this.width, this.aeroButtonY, this.message,
				!this.aeroInitDone); // Aero Client: Auto Reconnect
		this.aeroInitDone = true;
	}

	/**
	 * Called by the controls from the buttonList when activated. (Mouse pressed for
	 * buttons)
	 */
	protected void actionPerformed(GuiButton button) throws IOException {
		if (net.aeroclient.module.utility.AutoReconnectModule.action(button)) {
			return; // Aero Client
		}
		if (button.id == 0) {
			this.mc.displayGuiScreen(this.parentScreen);
		}
	}

	/**
	 * Draws the screen and all the components in it.
	 */
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		this.drawCenteredString(this.fontRendererObj, this.reason, this.width / 2,
				this.height / 2 - this.textHeight / 2 - this.fontRendererObj.FONT_HEIGHT * 2, 11184810);
		int i = this.height / 2 - this.textHeight / 2;

		if (this.multilineMessage != null) {
			for (String s : this.multilineMessage) {
				this.drawCenteredString(this.fontRendererObj, s, this.width / 2, i, 16777215);
				i += this.fontRendererObj.FONT_HEIGHT;
			}
		}

		super.drawScreen(mouseX, mouseY, partialTicks);
		net.aeroclient.module.utility.AutoReconnectModule.draw(this.fontRendererObj, this.width,
				Math.min(this.aeroButtonY + 50, this.height - 10)); // Aero Client: Auto Reconnect
	}

	public void updateScreen() {
		net.aeroclient.module.utility.AutoReconnectModule.update(this.mc); // Aero Client: Auto Reconnect
		IPCPacket15Crashed[] pkt = SingleplayerServerController.worldStatusErrors();
		if (pkt != null && pkt.length > 0) {
			mc.displayGuiScreen(
					GuiScreenIntegratedServerBusy.createException(this, "singleplayer.failed.serverCrash", pkt));
		}
	}

	public static GuiScreen createRateLimitKick(GuiScreen prev) {
		return new GuiDisconnected(prev, "connect.failed", new TextComponentTranslation("disconnect.tooManyRequests"));
	}
}
