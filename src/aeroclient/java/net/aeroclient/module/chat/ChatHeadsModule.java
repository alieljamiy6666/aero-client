package net.aeroclient.module.chat;

import net.aeroclient.chat.ChatText;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;

/**
 * Shows the sender's face next to their chat messages, like the Chat Heads
 * mod, so it's easy to see who's talking. Works with vanilla chat and with
 * most server chat formats ("[Rank] Name: hi").
 */
public class ChatHeadsModule extends Module {

	private static ChatHeadsModule instance;

	/** How far chat text moves right to make room for the face. */
	public static final int INDENT = 10;

	public ChatHeadsModule() {
		super("Chat Heads", "Shows the sender's face next to their chat messages.", Category.CHAT, 0);
		instance = this;
	}

	@Override
	protected void onEnable() {
		refresh();
	}

	@Override
	protected void onDisable() {
		refresh();
	}

	/** Chat is laid out again, so existing messages get (or lose) faces. */
	private void refresh() {
		if (this.mc.ingameGUI != null) {
			this.mc.ingameGUI.getChatGUI().refreshChat();
		}
	}

	/** The player whose face goes next to this message, or null. */
	public static String headFor(ITextComponent message) {
		if (instance == null || !instance.isEnabled() || message == null) {
			return null;
		}
		return ChatText.sender(message);
	}

	/** Draws a player's face (8x8, with the hat layer) at x, y. */
	public static void drawHead(String name, int x, int y, int alpha) {
		Minecraft mc = Minecraft.getMinecraft();
		NetHandlerPlayClient c = mc.getConnection();
		NetworkPlayerInfo info = c == null ? null : c.getPlayerInfo(name);
		ResourceLocation skin = info != null ? info.getLocationSkin() : DefaultPlayerSkin.getDefaultSkinLegacy();
		mc.getTextureManager().bindTexture(skin);
		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		GlStateManager.color(1.0F, 1.0F, 1.0F, alpha / 255.0F);
		Gui.drawScaledCustomSizeModalRect(x, y, 8.0F, 8.0F, 8, 8, 8, 8, 64.0F, 64.0F);
		Gui.drawScaledCustomSizeModalRect(x, y, 40.0F, 8.0F, 8, 8, 8, 8, 64.0F, 64.0F);
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
	}
}
