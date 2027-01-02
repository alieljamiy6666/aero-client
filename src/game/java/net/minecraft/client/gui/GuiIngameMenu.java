package net.minecraft.client.gui;

import java.io.IOException;

import net.lax1dude.eaglercraft.PauseMenuCustomizeState;
import net.lax1dude.eaglercraft.minecraft.GuiButtonWithStupidIcons;
import net.lax1dude.eaglercraft.notifications.GuiButtonNotifBell;
import net.lax1dude.eaglercraft.notifications.GuiScreenNotifications;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.sp.SingleplayerServerController;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.Mouse;
import net.lax1dude.eaglercraft.webview.GuiScreenPhishingWarning;
import net.lax1dude.eaglercraft.webview.GuiScreenRecieveServerInfo;
import net.lax1dude.eaglercraft.webview.GuiScreenServerInfo;
import net.minecraft.client.gui.achievement.GuiStats;
import net.minecraft.client.gui.advancements.GuiScreenAdvancements;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.resources.I18n;

public class GuiIngameMenu extends GuiScreen {

	boolean hasSentAutoSave = !SingleplayerServerController.isWorldRunning();

	private GuiButtonNotifBell notifBellButton;
	
	/**
	 * Adds the buttons (and other controls) to the screen in question. Called when
	 * the GUI is displayed and when the window resizes, the buttonList is cleared
	 * beforehand.
	 */
	public void initGui() {
		this.buttonList.clear();
		int i = -16;
		int j = 98;
		this.buttonList.add(new GuiButtonWithStupidIcons(1, this.width / 2 - 100, this.height / 4 + 120 + -16, I18n.format("menu.returnToMenu"), PauseMenuCustomizeState.icon_disconnect_L,
				PauseMenuCustomizeState.icon_disconnect_L_aspect, PauseMenuCustomizeState.icon_disconnect_R,
				PauseMenuCustomizeState.icon_disconnect_R_aspect));

		if (!this.mc.isIntegratedServerRunning()) {
			(this.buttonList.get(0)).displayString = I18n.format("menu.disconnect");
			if (this.mc.player != null && this.mc.player.connection.getEaglerMessageProtocol().ver >= 4) {
				this.buttonList.add(notifBellButton = new GuiButtonNotifBell(11, width - 22, height - 22));
				notifBellButton.setUnread(mc.player.connection.getNotifManager().getUnread());
			}
		}

		this.buttonList.add(new GuiButtonWithStupidIcons(4, this.width / 2 - 100, this.height / 4 + 24 + -16, I18n.format("menu.returnToGame"), PauseMenuCustomizeState.icon_backToGame_L,
				PauseMenuCustomizeState.icon_backToGame_L_aspect, PauseMenuCustomizeState.icon_backToGame_R,
				PauseMenuCustomizeState.icon_backToGame_R_aspect));
		
		this.buttonList.add(new GuiButtonWithStupidIcons(0, this.width / 2 - 100, this.height / 4 + 96 + -16, 98, 20,
				I18n.format("menu.options"), PauseMenuCustomizeState.icon_options_L,
				PauseMenuCustomizeState.icon_options_L_aspect, PauseMenuCustomizeState.icon_options_R,
				PauseMenuCustomizeState.icon_options_R_aspect));
		
		GuiButton lanButton = this.addButton(new GuiButtonWithStupidIcons(7, this.width / 2 + 2, this.height / 4 + 96 + -16, 98, 20,
				net.aeroclient.world.HostWorld.isHosting() ? "Hosting (" + net.aeroclient.world.HostWorld.players().size() + ")" : "Host World", // Aero Client: Host World
				PauseMenuCustomizeState.icon_discord_L, PauseMenuCustomizeState.icon_discord_L_aspect,
				PauseMenuCustomizeState.icon_discord_R, PauseMenuCustomizeState.icon_discord_R_aspect));
		lanButton.enabled = this.mc.isIntegratedServerRunning(); // Aero Client: your own world can be hosted
		
		this.buttonList.add(new GuiButtonWithStupidIcons(5, this.width / 2 - 100, this.height / 4 + 48 + -16, 98, 20,
				I18n.format("gui.advancements"), PauseMenuCustomizeState.icon_achievements_L,
				PauseMenuCustomizeState.icon_achievements_L_aspect, PauseMenuCustomizeState.icon_achievements_R,
				PauseMenuCustomizeState.icon_achievements_R_aspect));
		
		this.buttonList.add(
				new GuiButtonWithStupidIcons(6, this.width / 2 + 2, this.height / 4 + 48 + -16, 98, 20, I18n.format("gui.stats"), PauseMenuCustomizeState.icon_statistics_L,
						PauseMenuCustomizeState.icon_statistics_L_aspect, PauseMenuCustomizeState.icon_statistics_R,
						PauseMenuCustomizeState.icon_statistics_R_aspect));
		
		if (PauseMenuCustomizeState.discordButtonMode != PauseMenuCustomizeState.DISCORD_MODE_NONE) {
			lanButton.enabled = true;
			lanButton.id = 8;
			lanButton.displayString = "" + PauseMenuCustomizeState.discordButtonText;
		}
		
		if (PauseMenuCustomizeState.serverInfoMode != PauseMenuCustomizeState.DISCORD_MODE_NONE) {
			this.buttonList.add(new GuiButtonWithStupidIcons(9, this.width / 2 - 100, this.height / 4 + 72 + (byte)-16,
					PauseMenuCustomizeState.serverInfoButtonText, PauseMenuCustomizeState.icon_serverInfo_L,
					PauseMenuCustomizeState.icon_serverInfo_L_aspect, PauseMenuCustomizeState.icon_serverInfo_R,
					PauseMenuCustomizeState.icon_serverInfo_R_aspect));
		}
		
		if (!hasSentAutoSave) {
			hasSentAutoSave = true;
			SingleplayerServerController.autoSave();
		}
		net.aeroclient.module.utility.QuickRejoinModule.addButton(this.mc, this.buttonList, this.width); // Aero Client: Quick Rejoin
		this.buttonList.add(new GuiButton(312, 6, this.height - 26, 86, 20, "Challenges")); // Aero Client: Daily Challenges
		this.buttonList.add(new GuiButton(313, 96, this.height - 26, 70, 20, "Replays")); // Aero Client: Replays
		this.buttonList.add(new GuiButton(314, 170, this.height - 26, 60, 20, "Photo")); // Aero Client: Photo Mode
		if (net.aeroclient.vr.VR.on() || net.aeroclient.vr.VR.supported()) { // Aero Client: VR
			if (!net.aeroclient.vr.VR.appMode()) { // (the Quest app is VR only: press the Meta button to quit it)
				this.buttonList.add(new GuiButton(315, 234, this.height - 26, 60, 20, net.aeroclient.vr.VR.on() ? "Exit VR" : "VR"));
			}
			if (net.aeroclient.vr.VR.on()) { // (in VR: type in chat with the floating keyboard)
				this.buttonList.add(new GuiButton(316, net.aeroclient.vr.VR.appMode() ? 234 : 298, this.height - 26, 50, 20, "Chat"));
			}
		}
	}

	/**
	 * Called by the controls from the buttonList when activated. (Mouse pressed for
	 * buttons)
	 */
	protected void actionPerformed(GuiButton button) throws IOException {
		if (net.aeroclient.module.utility.QuickRejoinModule.action(this.mc, button)) {
			return; // Aero Client: Quick Rejoin
		}
		if (button.id == 312) { // Aero Client: Daily Challenges
			this.mc.displayGuiScreen(new net.aeroclient.challenges.AeroChallengesScreen(this));
			return;
		}
		if (button.id == 313) { // Aero Client: Replays
			this.mc.displayGuiScreen(new net.aeroclient.replay.AeroReplaysScreen(this));
			return;
		}
		if (button.id == 315) { // Aero Client: VR
			if (net.aeroclient.vr.VR.on()) {
				net.aeroclient.vr.VR.exit();
			} else {
				net.aeroclient.vr.VR.askToEnter();
			}
			return;
		}
		if (button.id == 316) { // Aero Client: VR, chat
			this.mc.displayGuiScreen(new GuiChat());
			return;
		}
		if (button.id == 314) { // Aero Client: Photo Mode (for keyboards without an easy F6, like Chromebooks)
			this.mc.displayGuiScreen(new net.aeroclient.photo.AeroPhotoModeScreen());
			return;
		}
		switch (button.id) {
		case 0:
			this.mc.displayGuiScreen(new GuiOptions(this, this.mc.gameSettings));
			break;

		case 1:
			boolean flag = this.mc.isIntegratedServerRunning();
			boolean friendsWorld = net.aeroclient.world.HostWorld.inFriendsWorld(); // Aero Client: Host World
			if (flag) {
				net.aeroclient.world.HostWorld.stop(); // Aero Client: friends in your world go back to their menu
			}
			button.enabled = false;
			this.mc.world.sendQuittingDisconnectingPacket();
			this.mc.loadWorld((WorldClient) null);

			// Aero Client: the Session Recap card first, then (your own world) the backup reminder or backup
			if (flag) {
				this.mc.shutdownIntegratedServer(net.aeroclient.stats.SessionRecap.afterQuit(
						net.aeroclient.world.WorldBackup.afterQuit(new GuiMainMenu())));
			} else if (friendsWorld) { // Aero Client: leaving a friend's world goes to the main menu
				this.mc.shutdownIntegratedServer(net.aeroclient.stats.SessionRecap.afterQuit(new GuiMainMenu()));
			} else {
				this.mc.shutdownIntegratedServer(net.aeroclient.stats.SessionRecap.afterQuit(new GuiMultiplayer(new GuiMainMenu())));
			}

		case 2:
		case 3:
		default:
			break;

		case 4:
			this.mc.displayGuiScreen((GuiScreen) null);
			this.mc.setIngameFocus();
			break;

		case 5:
			this.mc.displayGuiScreen(new GuiScreenAdvancements(this.mc.player.connection.func_191982_f()));
			break;

		case 6:
			this.mc.displayGuiScreen(new GuiStats(this, this.mc.player.getStatFileWriter()));
			break;
		case 7:
			this.mc.displayGuiScreen(new net.aeroclient.world.HostWorldScreen(this)); // Aero Client: Host World
			break;
		case 8:
			if (PauseMenuCustomizeState.discordButtonMode == PauseMenuCustomizeState.DISCORD_MODE_INVITE_URL
					&& PauseMenuCustomizeState.discordInviteURL != null) {
				EagRuntime.openLink(PauseMenuCustomizeState.discordInviteURL);
			}
			break;
		case 9:
			switch (PauseMenuCustomizeState.serverInfoMode) {
			case PauseMenuCustomizeState.SERVER_INFO_MODE_EXTERNAL_URL:
				if (PauseMenuCustomizeState.serverInfoURL != null) {
					EagRuntime.openLink(PauseMenuCustomizeState.serverInfoURL);
				}
				break;
			case PauseMenuCustomizeState.SERVER_INFO_MODE_SHOW_EMBED_OVER_HTTP:
				if (PauseMenuCustomizeState.serverInfoURL != null) {
					GuiScreen screen = GuiScreenServerInfo.createForCurrentState(this,
							PauseMenuCustomizeState.serverInfoURL);
					if (!this.mc.gameSettings.hasHiddenPhishWarning && !GuiScreenPhishingWarning.hasShownMessage) {
						screen = new GuiScreenPhishingWarning(screen);
					}
					this.mc.displayGuiScreen(screen);
				}
				break;
			case PauseMenuCustomizeState.SERVER_INFO_MODE_SHOW_EMBED_OVER_WS:
				if (PauseMenuCustomizeState.serverInfoHash != null) {
					GuiScreen screen = new GuiScreenRecieveServerInfo(this, PauseMenuCustomizeState.serverInfoHash);
					if (!this.mc.gameSettings.hasHiddenPhishWarning && !GuiScreenPhishingWarning.hasShownMessage) {
						screen = new GuiScreenPhishingWarning(screen);
					}
					this.mc.displayGuiScreen(screen);
				}
				break;
			default:
				break;
			}
			break;
		case 11:
			this.mc.displayGuiScreen(new GuiScreenNotifications(this));
			break;
		}
	}

	/**
	 * Called from the main game loop to update the screen.
	 */
	public void updateScreen() {
		super.updateScreen();
		if (Mouse.isActuallyGrabbed()) {
			Mouse.setGrabbed(false);
		}
		if (notifBellButton != null && mc.player != null) {
			notifBellButton.setUnread(mc.player.connection.getNotifManager().getUnread());
		}
	}

	/**
	 * Draws the screen and all the components in it.
	 */
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		String titleStr = I18n.format("menu.game", new Object[0]);
		int titleStrWidth = fontRendererObj.getStringWidth(titleStr);
		this.drawString(this.fontRendererObj, titleStr, (this.width - titleStrWidth) / 2, 40, 16777215);
		super.drawScreen(mouseX, mouseY, partialTicks);
		if (PauseMenuCustomizeState.icon_title_L != null) {
			mc.getTextureManager().bindTexture(PauseMenuCustomizeState.icon_title_L);
			GlStateManager.pushMatrix();
			GlStateManager.translate(
					(this.width - titleStrWidth) / 2 - 6 - 16 * PauseMenuCustomizeState.icon_title_L_aspect, 16, 0.0f);
			float f2 = 16.0f / 256.0f;
			GlStateManager.scale(f2 * PauseMenuCustomizeState.icon_title_L_aspect, f2, f2);
			this.drawTexturedModalRect(0, 0, 0, 0, 256, 256);
			GlStateManager.popMatrix();
		}
		if (PauseMenuCustomizeState.icon_title_R != null) {
			mc.getTextureManager().bindTexture(PauseMenuCustomizeState.icon_title_L);
			GlStateManager.pushMatrix();
			GlStateManager.translate((this.width - titleStrWidth) / 2 + titleStrWidth + 6, 16, 0.0f);
			float f2 = 16.0f / 256.0f;
			GlStateManager.scale(f2 * PauseMenuCustomizeState.icon_title_R_aspect, f2, f2);
			this.drawTexturedModalRect(0, 0, 0, 0, 256, 256);
			GlStateManager.popMatrix();
		}
	}
	
	@Override
	protected boolean isPartOfPauseMenu() {
		return true;
	}
}
