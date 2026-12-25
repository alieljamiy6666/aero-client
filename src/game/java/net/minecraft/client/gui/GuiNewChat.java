package net.minecraft.client.gui;

import com.google.common.collect.Lists;
import java.util.Iterator;
import java.util.List;
import javax.annotation.Nullable;

import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class GuiNewChat extends Gui {
	private static final Logger LOGGER = LogManager.getLogger();
	private final Minecraft mc;
	private final List<String> sentMessages = Lists.<String>newArrayList();
	private final List<ChatLine> chatLines = Lists.<ChatLine>newArrayList();
	private final List<ChatLine> drawnChatLines = Lists.<ChatLine>newArrayList();
	private int scrollPos;
	private boolean isScrolled;

	public GuiNewChat(Minecraft mcIn) {
		this.mc = mcIn;
	}

	public void drawChat(int updateCounter) {
		if (this.mc.gameSettings.chatVisibility != EntityPlayer.EnumChatVisibility.HIDDEN) {
			int i = this.getLineCount();
			List<ChatLine> aeroLines = this.aeroLines(); // Aero Client: Chat Search shows only matching lines
			int j = aeroLines.size();
			float f = this.mc.gameSettings.chatOpacity * 0.9F + 0.1F;

			if (j > 0) {
				boolean flag = false;

				if (this.getChatOpen()) {
					flag = true;
				}

				float f1 = this.getChatScale();
				int k = MathHelper.ceil((float) this.getChatWidth() / f1);
				GlStateManager.pushMatrix();
				GlStateManager.translate(2.0F, 8.0F, 0.0F);
				GlStateManager.scale(f1, f1, 1.0F);
				int l = 0;
				// Aero Client: Better Chat slides new lines in; Chat Copy highlights the message under the mouse
				long aeroNow = Minecraft.getSystemTime();
				if (this.scrollPos == 0) {
					GlStateManager.translate(0.0F, net.aeroclient.chat.ChatHooks.slideOffset(this.drawnChatLines, aeroNow), 0.0F);
				}
				ITextComponent aeroHovered = flag ? net.aeroclient.chat.ChatHooks.hoveredSource(this) : null;

				for (int i1 = 0; i1 + this.scrollPos < aeroLines.size() && i1 < i; ++i1) {
					ChatLine chatline = aeroLines.get(i1 + this.scrollPos);

					if (chatline != null) {
						int j1 = updateCounter - chatline.getUpdatedCounter();

						if (j1 < 200 || flag) {
							double d0 = (double) j1 / 200.0D;
							d0 = 1.0D - d0;
							d0 = d0 * 10.0D;
							d0 = MathHelper.clamp(d0, 0.0D, 1.0D);
							d0 = d0 * d0;
							int l1 = (int) (255.0D * d0);

							if (flag) {
								l1 = 255;
							}

							l1 = (int) ((float) l1 * f);
							l1 = (int) ((float) l1 * net.aeroclient.chat.ChatHooks.fadeIn(chatline, aeroNow)); // Aero Client
							++l;

							if (l1 > 3) {
								int i2 = 0;
								int j2 = -i1 * 9;
								net.aeroclient.module.chat.ChatStyleModule.drawBackground(-2, j2 - 9, 0 + k + 4, j2, l1); // Aero Client: Chat Style
								net.aeroclient.chat.ChatHooks.drawLineExtras(chatline, -2, j2 - 9, k + 4, j2, l1, aeroHovered); // Aero Client
								String s = chatline.getChatComponent().getFormattedText();
								GlStateManager.enableBlend();
								if (chatline.aeroHead != null) { // Aero Client: Chat Heads
									net.aeroclient.module.chat.ChatHeadsModule.drawHead(chatline.aeroHead, 0, j2 - 9, l1);
									GlStateManager.enableBlend();
								}
								net.aeroclient.module.chat.ChatStyleModule.drawText(this.mc.fontRendererObj, s,
										(float) chatline.aeroIndent, (float) (j2 - 8), 16777215 + (l1 << 24)); // Aero Client: Chat Style
								GlStateManager.disableAlpha();
								GlStateManager.disableBlend();
							}
						}
					}
				}

				if (flag) {
					int k2 = this.mc.fontRendererObj.FONT_HEIGHT;
					GlStateManager.translate(-3.0F, 0.0F, 0.0F);
					int l2 = j * k2 + j;
					int i3 = l * k2 + l;
					int j3 = this.scrollPos * i3 / j;
					int k1 = i3 * i3 / l2;

					if (l2 != i3) {
						int k3 = j3 > 0 ? 170 : 96;
						int l3 = this.isScrolled ? 13382451 : 3355562;
						drawRect(0, -j3, 2, -j3 - k1, l3 + (k3 << 24));
						drawRect(2, -j3, 1, -j3 - k1, 13421772 + (k3 << 24));
					}
				}

				GlStateManager.popMatrix();
			}
		}
	}

	/**
	 * Clears the chat.
	 */
	public void clearChatMessages(boolean p_146231_1_) {
		net.aeroclient.chat.ChatHooks.reset(); // Aero Client
		this.drawnChatLines.clear();
		this.chatLines.clear();

		if (p_146231_1_) {
			this.sentMessages.clear();
		}
	}

	public void printChatMessage(ITextComponent chatComponent) {
		this.printChatMessageWithOptionalDeletion(chatComponent, 0);
	}

	/**
	 * prints the ChatComponent to Chat. If the ID is not 0, deletes an existing
	 * Chat Line of that ID from the GUI
	 */
	public void printChatMessageWithOptionalDeletion(ITextComponent chatComponent, int chatLineId) {
		if (net.aeroclient.chat.ChatHooks.print(this, chatComponent, chatLineId)) {
			return; // Aero Client: the chat modules showed it (stacking, timestamps, name mention)
		}
		this.setChatLine(chatComponent, chatLineId, this.mc.ingameGUI.getUpdateCounter(), false);
		LOGGER.info("[CHAT] {}",
				(Object) chatComponent.getUnformattedText().replaceAll("\r", "\\\\r").replaceAll("\n", "\\\\n"));
	}

	private void setChatLine(ITextComponent chatComponent, int chatLineId, int updateCounter, boolean displayOnly) {
		this.aeroSetChatLine(chatComponent, chatLineId, updateCounter, displayOnly, false, chatComponent,
				Minecraft.getSystemTime());
	}

	/**
	 * Aero Client: adds a message, remembering whether Name Mention highlights it
	 * and the message without timestamp or counter (for Chat Copy).
	 */
	public void aeroAddMessage(ITextComponent shown, int chatLineId, boolean mention, ITextComponent source) {
		this.aeroSetChatLine(shown, chatLineId, this.mc.ingameGUI.getUpdateCounter(), false, mention, source,
				Minecraft.getSystemTime());
		LOGGER.info("[CHAT] {}", (Object) shown.getUnformattedText().replace("\r", "\\r").replace("\n", "\\n"));
	}

	private void aeroSetChatLine(ITextComponent chatComponent, int chatLineId, int updateCounter, boolean displayOnly,
			boolean mention, ITextComponent source, long time) {
		if (chatLineId != 0) {
			this.deleteChatLine(chatLineId);
		}

		// Aero Client: Chat Heads; a face before the message, so its lines start a bit to the right
		String aeroHead = net.aeroclient.module.chat.ChatHeadsModule.headFor(source);
		int aeroIndent = aeroHead != null ? net.aeroclient.module.chat.ChatHeadsModule.INDENT : 0;
		int i = MathHelper.floor((float) this.getChatWidth() / this.getChatScale()) - aeroIndent;
		List<ITextComponent> list = GuiUtilRenderComponents.splitText(chatComponent, i, this.mc.fontRendererObj, false,
				false);
		boolean flag = this.getChatOpen();
		boolean aeroFirst = true;

		for (ITextComponent itextcomponent : list) {
			if (flag && this.scrollPos > 0) {
				this.isScrolled = true;
				this.scroll(1);
			}

			ChatLine line = new ChatLine(updateCounter, itextcomponent, chatLineId);
			line.aeroMention = mention; // Aero Client
			line.aeroSource = source;
			line.aeroTime = displayOnly ? 0L : time;
			line.aeroIndent = aeroIndent;
			line.aeroHead = aeroFirst ? aeroHead : null;
			aeroFirst = false;
			this.drawnChatLines.add(0, line);
		}

		int aeroLimit = net.aeroclient.chat.ChatHooks.historyLimit(); // Aero Client: Better Chat keeps more
		while (this.drawnChatLines.size() > aeroLimit) {
			this.drawnChatLines.remove(this.drawnChatLines.size() - 1);
		}

		if (!displayOnly) {
			net.aeroclient.chat.ChatHooks.onMessageAdded(); // Aero Client
			ChatLine line = new ChatLine(updateCounter, chatComponent, chatLineId);
			line.aeroMention = mention; // Aero Client
			line.aeroSource = source;
			this.chatLines.add(0, line);

			while (this.chatLines.size() > aeroLimit) {
				this.chatLines.remove(this.chatLines.size() - 1);
			}
		}
	}

	public void refreshChat() {
		this.drawnChatLines.clear();
		this.resetScroll();

		for (int i = this.chatLines.size() - 1; i >= 0; --i) {
			ChatLine chatline = this.chatLines.get(i);
			this.aeroSetChatLine(chatline.getChatComponent(), chatline.getChatLineID(), chatline.getUpdatedCounter(),
					true, chatline.aeroMention, chatline.aeroSource, 0L); // Aero Client: keep highlight and source
		}
	}

	public List<String> getSentMessages() {
		return this.sentMessages;
	}

	/**
	 * Adds this string to the list of sent messages, for recall using the up/down
	 * arrow keys
	 */
	public void addToSentMessages(String message) {
		if (this.sentMessages.isEmpty()
				|| !((String) this.sentMessages.get(this.sentMessages.size() - 1)).equals(message)) {
			this.sentMessages.add(message);
		}
	}

	/**
	 * Resets the chat scroll (executed when the GUI is closed, among others)
	 */
	public void resetScroll() {
		this.scrollPos = 0;
		this.isScrolled = false;
	}

	/**
	 * Scrolls the chat by the given number of lines.
	 */
	public void scroll(int amount) {
		this.scrollPos += amount;
		int i = this.aeroLines().size(); // Aero Client: Chat Search

		if (this.scrollPos > i - this.getLineCount()) {
			this.scrollPos = i - this.getLineCount();
		}

		if (this.scrollPos <= 0) {
			this.scrollPos = 0;
			this.isScrolled = false;
		}
	}

	@Nullable

	/**
	 * Gets the chat component under the mouse
	 */
	public ITextComponent getChatComponent(int mouseX, int mouseY) {
		if (!this.getChatOpen()) {
			return null;
		} else {
			ScaledResolution scaledresolution = mc.scaledResolution;
			int i = scaledresolution.getScaleFactor();
			float f = this.getChatScale();
			int j = mouseX / i - 2;
			int k = mouseY / i - 40;
			j = MathHelper.floor((float) j / f);
			k = MathHelper.floor((float) k / f);

			if (j >= 0 && k >= 0) {
				List<ChatLine> aeroLines = this.aeroLines(); // Aero Client: Chat Search
				int l = Math.min(this.getLineCount(), aeroLines.size());

				if (j <= MathHelper.floor((float) this.getChatWidth() / this.getChatScale())
						&& k < this.mc.fontRendererObj.FONT_HEIGHT * l + l) {
					int i1 = k / this.mc.fontRendererObj.FONT_HEIGHT + this.scrollPos;

					if (i1 >= 0 && i1 < aeroLines.size()) {
						ChatLine chatline = aeroLines.get(i1);
						int j1 = chatline.aeroIndent; // Aero Client: Chat Heads

						for (ITextComponent itextcomponent : chatline.getChatComponent()) {
							if (itextcomponent instanceof TextComponentString) {
								j1 += this.mc.fontRendererObj
										.getStringWidth(GuiUtilRenderComponents.removeTextColorsIfConfigured(
												((TextComponentString) itextcomponent).getText(), false));

								if (j1 > j) {
									return itextcomponent;
								}
							}
						}
					}

					return null;
				} else {
					return null;
				}
			} else {
				return null;
			}
		}
	}

	/**
	 * Aero Client: the chat line under the mouse (raw mouse position, like
	 * {@link #getChatComponent}), or null. Used by Chat Copy.
	 */
	@Nullable
	public ChatLine aeroLineAt(int mouseX, int mouseY) {
		if (!this.getChatOpen()) {
			return null;
		}
		int i = mc.scaledResolution.getScaleFactor();
		float f = this.getChatScale();
		int j = MathHelper.floor((float) (mouseX / i - 2) / f);
		int k = MathHelper.floor((float) (mouseY / i - 40) / f);
		List<ChatLine> lines = this.aeroLines();
		int l = Math.min(this.getLineCount(), lines.size());
		if (j < -2 || k < 0 || j > MathHelper.floor((float) this.getChatWidth() / f) + 4
				|| k >= this.mc.fontRendererObj.FONT_HEIGHT * l + l) {
			return null;
		}
		int i1 = k / this.mc.fontRendererObj.FONT_HEIGHT + this.scrollPos;
		return i1 >= 0 && i1 < lines.size() ? lines.get(i1) : null;
	}

	/** Aero Client: the lines chat shows; while Chat Search is searching, only the matching ones. */
	private List<ChatLine> aeroLines() {
		return net.aeroclient.module.chat.ChatSearchModule.filter(this.drawnChatLines, this.getChatOpen());
	}

	/**
	 * Returns true if the chat GUI is open
	 */
	public boolean getChatOpen() {
		return this.mc.currentScreen instanceof GuiChat;
	}

	/**
	 * finds and deletes a Chat line by ID
	 */
	public void deleteChatLine(int id) {
		Iterator<ChatLine> iterator = this.drawnChatLines.iterator();

		while (iterator.hasNext()) {
			ChatLine chatline = iterator.next();

			if (chatline.getChatLineID() == id) {
				iterator.remove();
			}
		}

		iterator = this.chatLines.iterator();

		while (iterator.hasNext()) {
			ChatLine chatline1 = iterator.next();

			if (chatline1.getChatLineID() == id) {
				iterator.remove();
				break;
			}
		}
	}

	public int getChatWidth() {
		return net.aeroclient.module.chat.ChatSizeModule.width(calculateChatboxWidth(this.mc.gameSettings.chatWidth)); // Aero Client: Chat Size
	}

	public int getChatHeight() {
		return net.aeroclient.module.chat.ChatSizeModule.height(calculateChatboxHeight( // Aero Client: Chat Size
				this.getChatOpen() ? this.mc.gameSettings.chatHeightFocused : this.mc.gameSettings.chatHeightUnfocused),
				this.getChatOpen());
	}

	/**
	 * Returns the chatscale from mc.gameSettings.chatScale
	 */
	public float getChatScale() {
		return net.aeroclient.access.AccessibilityModule.chatScale( // Aero Client: Bigger Text
				net.aeroclient.module.chat.ChatSizeModule.scale(this.mc.gameSettings.chatScale)); // Aero Client: Chat Size
	}

	public static int calculateChatboxWidth(float scale) {
		int i = 320;
		int j = 40;
		return MathHelper.floor(scale * 280.0F + 40.0F);
	}

	public static int calculateChatboxHeight(float scale) {
		int i = 180;
		int j = 20;
		return MathHelper.floor(scale * 160.0F + 20.0F);
	}

	public int getLineCount() {
		return this.getChatHeight() / 9;
	}
}
