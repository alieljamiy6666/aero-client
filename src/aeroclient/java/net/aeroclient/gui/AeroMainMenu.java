package net.aeroclient.gui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import net.aeroclient.gui.clickgui.PixelIcons;
import net.aeroclient.gui.clickgui.Widgets;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.profile.EaglerProfile;
import net.lax1dude.eaglercraft.profile.GuiScreenEditProfile;
import net.lax1dude.eaglercraft.profile.SkinModel;
import net.lax1dude.eaglercraft.profile.SkinPreviewRenderer;
import net.lax1dude.eaglercraft.sp.gui.GuiScreenIntegratedServerStartup;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiLanguage;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiScreenFirstLoad;
import net.minecraft.client.gui.GuiWinGame;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;

/**
 * Aero Client's main menu, laid out like the photo: the logo in the middle
 * with Singleplayer, Multiplayer, Aero Settings, Options and Mods under it;
 * <b>Quickplay</b> on the left (Youth Center SMP with its live player count,
 * and your recent servers); your player, your account menu, <b>Host
 * World</b>, <b>Social</b> and <b>Cosmetics</b> on the right; and small
 * buttons in the top right corner (light/dark, what's new, credits,
 * fullscreen, back to the launcher).
 *
 * It extends the classic menu so any game code that checks "is this the main
 * menu?" still works. The game swaps it in automatically (see
 * {@link #replace}); "Classic menu" (in the account menu) switches back to
 * the original layout until you choose the Aero menu again.
 */
public class AeroMainMenu extends GuiMainMenu {

	/** True while the player has chosen the classic menu instead. */
	public static boolean classicMode = false;
	/** Step 39: the party lobby main menu (the default); off: the buttons in the middle, like before. */
	/**
	 * The 3D party lobby (Aero Settings > Party Lobby): on, it shows only while
	 * you're in a party with someone (after you accept an invite, or a friend
	 * accepts yours). Otherwise, and when it's off, the normal main menu.
	 */
	public static boolean lobbyMode = true;

	/** True when the main menu should be the party lobby right now (never straight after loading the game). */
	public static boolean wantLobby() {
		return lobbyMode && net.aeroclient.social.Party.lobbyArmed();
	}
	private net.aeroclient.gui.lobby.LobbyMenu lobby;

	private static final int ID_OPTIONS = 0, ID_SINGLEPLAYER = 1, ID_MULTIPLAYER = 2, ID_LANGUAGE = 5,
			ID_AERO_SETTINGS = 301, ID_MODS = 306, ID_HOST = 307, ID_SOCIAL = 308, ID_COSMETICS = 303, ID_QUICKPLAY = 309,
			ID_ACCOUNT = 310, ID_CHALLENGES = 311;
	private static final String[] CORNER_TIPS = { "Light or dark look", "What's new", "Credits", "Fullscreen",
			"Back to the launcher" };

	private final Animation.Fader appear = new Animation.Fader(420.0F);
	private int mojangTextX, mojangTextWidth;
	private String mojangText = "Resources copyright Mojang AB";
	private boolean quickOpen = false, accountOpen = false;
	/** Step 39: the Friends Party bar (bottom left) and the play panel (bottom right), like the photo. */
	private net.aeroclient.social.PartyBar partyBar;
	private PlayPanel playPanel;
	private GuiButton quickButton, accountButton;
	private final List<Object[]> quickRows = new ArrayList<>(); // {label, detail, ServerData or null for the featured server}
	private int previewX, previewY;
	private float previewScale;

	public AeroMainMenu() {
	}

	/**
	 * Called by the game whenever it's about to show a screen: swaps the
	 * classic main menu for the Aero one, unless Classic Menu was picked.
	 */
	public static GuiScreen replace(GuiScreen screen) {
		if (screen != null && screen.getClass() == GuiMainMenu.class && !classicMode) {
			return new AeroMainMenu();
		}
		return screen;
	}

	private int buttonsY() {
		return this.height / 2 - 28;
	}

	private int logoScale() {
		return this.height >= 330 && this.width >= 420 ? 2 : 1;
	}

	private int sideW() {
		return Math.min(112, Math.max(84, (this.width - 200) / 2 - 16));
	}

	@Override
	public void initGui() {
		if (!this.mc.gameSettings.hasSeenFirstLoad) { // the one-time credits notice
			this.mc.displayGuiScreen(new GuiScreenFirstLoad(this.mc.gameSettings));
			return;
		}
		GuiScreen first = net.aeroclient.onboarding.Onboarding.screenToShow(this); // setup, welcome guide or "what's new"
		if (first != null) {
			this.mc.displayGuiScreen(first);
			return;
		}
		this.buttonList.clear();
		int cx = this.width / 2, y = buttonsY();
		if (wantLobby() && net.aeroclient.gui.lobby.LobbyScene.get().ready()) {
			initLobby();
			return;
		}
		this.lobby = null;
		// the middle buttons: narrower on small screens, so they don't run into the side buttons
		int sw = sideW();
		int hw = Math.max(50, Math.min(95, cx - (8 + sw) - 6));
		this.buttonList.add(new GuiButton(ID_SINGLEPLAYER, cx - hw, y, hw * 2, 20, I18n.format("menu.singleplayer")));
		this.buttonList.add(new GuiButton(ID_MULTIPLAYER, cx - hw, y + 24, hw * 2, 20, I18n.format("menu.multiplayer")));
		this.buttonList.add(new GuiButton(ID_AERO_SETTINGS, cx - hw, y + 48, hw * 2, 20, "Aero Settings"));
		this.buttonList.add(new GuiButton(ID_OPTIONS, cx - hw, y + 72, hw - 2, 20, I18n.format("menu.options").replace("...", "")));
		this.buttonList.add(new GuiButton(ID_MODS, cx + 2, y + 72, hw - 2, 20, "Mods"));

		// the left: Quickplay, Host World, Social, Cosmetics (the Friends Party sits under them)
		int ly = this.height / 2 - 40;
		this.quickButton = new GuiButton(ID_QUICKPLAY, 8, ly, sw, 18, "Quickplay");
		this.buttonList.add(this.quickButton);
		buildQuickRows();
		this.buttonList.add(new GuiButton(ID_HOST, 8, ly + 22, sw, 18, "Host World"));
		this.buttonList.add(new GuiButton(ID_SOCIAL, 8, ly + 42, sw, 18, "Social"));
		this.buttonList.add(new GuiButton(ID_COSMETICS, 8, ly + 62, sw, 18, "Cosmetics"));
		this.buttonList.add(new GuiButton(ID_CHALLENGES, 8, ly + 82, sw, 18, "Challenges")); // 3.7.0

		// the right: your player, your account, and the play panel under them (like the party photo)
		int rx = this.width - 8 - sw;
		int ay = this.height / 2 - 22; // the account button, under your player
		this.previewY = ay - 4;
		this.previewScale = Math.max(0.4F, Math.min(1.0F, (this.previewY - 28) / 104.0F));
		this.previewX = rx + sw / 2;
		// (the name is shortened to leave room for the little arrow on the right, which used to cover its last letter)
		this.accountButton = new GuiButton(ID_ACCOUNT, rx, ay, sw, 18, TextUtil.trim(this.fontRendererObj, EaglerProfile.getName(), sw - 30));
		this.buttonList.add(this.accountButton);

		// the bottom: the Friends Party bar (left) and the play panel (right)
		this.partyBar = new net.aeroclient.social.PartyBar(this);
		if (this.playPanel != null) {
			this.playPanel.close();
		}
		this.playPanel = new PlayPanel(this);

		this.mojangText = "Resources copyright Mojang AB";
		if (this.fontRendererObj.getStringWidth(AeroBranding.CREDIT_LINE) + this.fontRendererObj.getStringWidth(this.mojangText)
				+ 40 > this.width) {
			this.mojangText = "\u00a9 Mojang AB"; // small screens: the short version, so it doesn't run into the credit line
		}
		this.mojangTextWidth = this.fontRendererObj.getStringWidth(this.mojangText);
		this.mojangTextX = this.width - this.mojangTextWidth - 2;

		// the bottom middle: language (moved right of the credit lines when they reach the middle, and left out when
		// there's no room at all: it's in Options too)
		int credits = Math.max(versionTextWidth(), this.fontRendererObj.getStringWidth(AeroBranding.CREDIT_LINE)) + 2;
		int lx = cx - 9 >= credits + 6 ? cx - 9 : credits + 6;
		if (lx + 18 <= this.mojangTextX - 4) {
			this.buttonList.add(new AeroButton(ID_LANGUAGE, lx, this.height - 24, 18, 18, "", AeroButton.ICON_GLOBE));
		}
	}

	/** The party lobby layout: the lobby fills the screen, the top bar, cards on the left, the play card bottom right. */
	private void initLobby() {
		int sw = sideW();
		// these aren't shown in the lobby, but the account list and Quickplay code use their positions
		this.quickButton = new GuiButton(ID_QUICKPLAY, -1000, -1000, sw, 18, "Quickplay");
		String name = EaglerProfile.getName();
		// your account at the top right: name and face, or just your face on narrow screens
		int chipW = this.width < 640 ? 20 : Math.min(110, this.fontRendererObj.getStringWidth(name) + 30);
		this.accountButton = new GuiButton(ID_ACCOUNT, cornerX(0) - 6 - chipW, 5, chipW, 16, name);
		this.partyBar = new net.aeroclient.social.PartyBar(this);
		if (this.playPanel != null) {
			this.playPanel.close();
		}
		this.playPanel = new PlayPanel(this);
		if (this.lobby == null) {
			this.lobby = new net.aeroclient.gui.lobby.LobbyMenu(this, this.partyBar);
		}
		this.lobby = new net.aeroclient.gui.lobby.LobbyMenu(this, this.partyBar);
		this.lobby.init(this.width, this.height);
		// the language button sits with the corner buttons, left of your account
		this.buttonList.add(new AeroButton(ID_LANGUAGE, this.accountButton.xPosition - 20, 5, 16, 16, "", AeroButton.ICON_GLOBE));
		this.lobby.setRightStart(this.accountButton.xPosition - 20);
		this.mojangText = "Resources copyright Mojang AB";
		if (this.fontRendererObj.getStringWidth(AeroBranding.CREDIT_LINE) + this.fontRendererObj.getStringWidth(this.mojangText)
				+ 40 > this.width) {
			this.mojangText = "\u00a9 Mojang AB";
		}
		this.mojangTextWidth = this.fontRendererObj.getStringWidth(this.mojangText);
		this.mojangTextX = this.width - this.mojangTextWidth - 2;
	}

	/** The play card's box in the lobby (bottom right, like the photo). */
	private float[] lobbyPlayBox() {
		float w = Math.max(122, Math.min(160, this.width * 0.25F));
		float h = Math.max(100, Math.min(128, this.height * 0.45F));
		return new float[] { this.width - 8 - w, this.height - 14 - h, w, h };
	}

	private void drawLobby(int mouseX, int mouseY, float partialTicks) {
		this.lobby.draw(mouseX, mouseY);
		float[] pb = lobbyPlayBox();
		this.playPanel.draw(pb[0], pb[1], pb[2], pb[3], mouseX, mouseY);
		// your account, at the top right like the photo (name, then your face)
		GuiButton ab = this.accountButton;
		boolean over = Widgets.inside(mouseX, mouseY, ab.xPosition, ab.yPosition, ab.width, 16);
		RenderUtil.roundedRect(ab.xPosition, ab.yPosition, ab.width, 16, 5.0F, over || this.accountOpen ? 0xE02B3646
				: 0xB0161B22);
		if (ab.width > 24) {
			TextUtil.drawTrimmed(this.fontRendererObj, ab.displayString, ab.xPosition + 6, ab.yPosition + 4, ab.width - 26, 0xFFFFFFFF);
		}
		net.aeroclient.social.Social.drawHead(net.aeroclient.account.AeroAccount.isLoggedIn()
				? net.aeroclient.account.AeroAccount.getUsername() : ab.displayString, ab.xPosition + ab.width - 16, ab.yPosition + 2, 12);
		if (over) {
			Widgets.handCursor();
		}
		for (GuiButton button : this.buttonList) {
			button.func_191745_a(this.mc, mouseX, mouseY, partialTicks);
		}
		drawButtonIcons();
		drawCorner(mouseX, mouseY);
		if (this.accountOpen) {
			drawAccountMenu(mouseX, mouseY);
		}
		AeroBranding.drawVersionText(this.fontRendererObj, this.height);
		if (isOverVersion(mouseX, mouseY)) {
			int w = versionTextWidth();
			Gui.drawRect(2, this.height - 11, 2 + w, this.height - 10, Theme.accentLight);
			Widgets.handCursor();
		}
		this.fontRendererObj.drawStringWithShadow(this.mojangText, this.mojangTextX, this.height - 10, 0xFFE0E4EA);
		this.partyBar.drawPopup(mouseX, mouseY, this.width, this.height);
		this.playPanel.drawOverlay(mouseX, mouseY, this.width, this.height);
		this.lobby.drawOverlay(mouseX, mouseY);
	}

	private void buildQuickRows() {
		this.quickRows.clear();
		this.quickRows.add(new Object[] { net.aeroclient.server.YouthCenter.NAME, "", null });
		net.aeroclient.module.utility.RecentServersModule recent = net.aeroclient.module.utility.RecentServersModule.get();
		if (recent != null) {
			for (net.aeroclient.module.utility.RecentServersModule.Recent r : recent.list()) {
				if (this.quickRows.size() >= 5) {
					break;
				}
				if (r.address == null || r.address.toLowerCase().contains("youthcentersmp")) {
					continue;
				}
				this.quickRows.add(new Object[] { r.name == null || r.name.isEmpty() ? r.address : r.name,
						net.aeroclient.module.utility.RecentServersModule.ago(r.time),
						new net.minecraft.client.multiplayer.ServerData(r.name, r.address, false) });
			}
		}
		this.quickRows.add(new Object[] { "All servers...", "", "list" });
	}

	@Override
	protected void actionPerformed(GuiButton button) throws IOException {
		switch (button.id) {
		case ID_SINGLEPLAYER:
			this.mc.displayGuiScreen(new GuiScreenIntegratedServerStartup(this));
			break;
		case ID_MULTIPLAYER:
			this.mc.displayGuiScreen(new GuiMultiplayer(this));
			break;
		case ID_AERO_SETTINGS:
			this.mc.displayGuiScreen(new AeroSettingsScreen(this));
			break;
		case ID_MODS:
			net.aeroclient.gui.clickgui.ClickGuiScreen.open(this);
			break;
		case ID_QUICKPLAY:
			this.quickOpen = !this.quickOpen;
			this.accountOpen = false;
			break;
		case ID_ACCOUNT:
			this.accountOpen = !this.accountOpen;
			this.quickOpen = false;
			break;
		case ID_HOST:
			if (!net.aeroclient.social.Social.available()) {
				net.aeroclient.toast.Toasts.info("Log in to host a world", "Host World uses your Aero account and friends.");
			} else if (!net.aeroclient.world.HostWorld.supported()) {
				net.aeroclient.toast.Toasts.info("Host World works in the browser", "Play the browser version to host worlds.");
			} else {
				this.mc.displayGuiScreen(new GuiScreenIntegratedServerStartup(this));
				net.aeroclient.world.HostWorld.hostAfterLoad = true;
				net.aeroclient.toast.Toasts.info("Pick a world to host", "Host World opens when it loads.");
			}
			break;
		case ID_SOCIAL:
			this.mc.displayGuiScreen(new net.aeroclient.social.AeroSocialScreen(this));
			break;
		case ID_COSMETICS:
			this.mc.displayGuiScreen(new AeroWardrobeScreen(this));
			break;
		case ID_CHALLENGES:
			this.mc.displayGuiScreen(new net.aeroclient.challenges.AeroChallengesScreen(this));
			break;
		case ID_OPTIONS:
			this.mc.displayGuiScreen(new GuiOptions(this, this.mc.gameSettings));
			break;
		case ID_LANGUAGE:
			this.mc.displayGuiScreen(new GuiLanguage(this, this.mc.gameSettings, this.mc.getLanguageManager()));
			break;
		default:
			break;
		}
	}

	@Override
	public void onGuiClosed() {
		super.onGuiClosed();
		if (this.playPanel != null) {
			this.playPanel.close();
		}
	}

	@Override
	public void updateScreen() {
		if (this.mc.currentScreen == this) {
			net.aeroclient.world.HostWorld.hostAfterLoad = false; // back on the menu without picking a world
		}
		super.updateScreen();
		// joined or left a party: switch between the party lobby and the normal menu
		if (wantLobby() != (this.lobby != null) && (!wantLobby() || net.aeroclient.gui.lobby.LobbyScene.get().ready())) {
			initGui();
			return;
		}
		net.aeroclient.server.ServerStatus.FEATURED.update(); // live player count for Quickplay
		if (this.playPanel != null) {
			this.playPanel.update();
		}
		if (this.lobby != null) {
			this.lobby.update();
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (this.lobby != null && this.lobby.key(typedChar, keyCode)) {
			return; // typing in the party chat
		}
		if (keyCode == 1 && (this.quickOpen || this.accountOpen)) { // Escape closes an open list first
			this.quickOpen = false;
			this.accountOpen = false;
		} else if (keyCode == 1 && this.partyBar != null && (this.partyBar.popupOpen() || this.playPanel.listOpen())) {
			this.partyBar.closePopup();
			this.playPanel.closeList();
		} else if (keyCode == net.aeroclient.social.SocialModule.openKeyCode()) { // "Press P to open Social"
			this.mc.displayGuiScreen(new net.aeroclient.social.AeroSocialScreen(this));
		} else if (keyCode == 20) { // T opens the theme test screen
			this.mc.displayGuiScreen(new AeroThemeTestScreen(this));
		} else if (keyCode == net.aeroclient.gui.clickgui.ClickGuiScreen.MENU_KEY
				&& !net.lax1dude.eaglercraft.Keyboard.isRepeatEvent()) {
			// Right Shift opens the module menu here too, to set things up before playing
			net.aeroclient.gui.clickgui.ClickGuiScreen.open(this);
		}
	}

	// ---------------- the lists that open (Quickplay, your account) ----------------

	private static final String[] ACCOUNT_ROWS = { "Edit profile", "Aero Account", "Classic menu" };

	private float quickRowY(int i) {
		return this.quickButton.yPosition + 20 + i * 22;
	}

	private float accountRowY(int i) {
		return this.accountButton.yPosition + 20 + i * 16;
	}

	private int cornerX(int i) {
		return this.width - 6 - 16 - (CORNER_TIPS.length - 1 - i) * 19;
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
		if (this.lobby == null && mouseButton == 0 && !this.accountOpen && !this.quickOpen
				&& net.aeroclient.challenges.SeasonalMenu.overBanner(mouseX, mouseY)) {
			click();
			this.mc.displayGuiScreen(new net.aeroclient.challenges.AeroChallengesScreen(this, true));
			return;
		}
		if (this.lobby != null && mouseButton == 0 && !this.accountOpen) {
			if (this.partyBar.click(mouseX, mouseY) || this.playPanel.click(mouseX, mouseY)
					|| this.lobby.click(mouseX, mouseY, mouseButton)) {
				return;
			}
			GuiButton ab = this.accountButton;
			if (Widgets.inside(mouseX, mouseY, ab.xPosition, ab.yPosition, ab.width, 16)) {
				click();
				this.accountOpen = true;
				return;
			}
		}
		if (mouseButton == 0 && !this.quickOpen && !this.accountOpen && this.partyBar != null) {
			if (this.partyBar.click(mouseX, mouseY)) {
				return;
			}
		}
		if (mouseButton == 0 && this.quickOpen) {
			for (int i = 0; i < this.quickRows.size(); i++) {
				if (Widgets.inside(mouseX, mouseY, this.quickButton.xPosition, quickRowY(i), this.quickButton.width, 20)) {
					click();
					this.quickOpen = false;
					Object target = this.quickRows.get(i)[2];
					if (target == null) {
						net.aeroclient.server.YouthCenter.join(this.mc, this);
					} else if ("list".equals(target)) {
						this.mc.displayGuiScreen(new GuiMultiplayer(this));
					} else {
						net.aeroclient.server.Servers.connect(this.mc, (net.minecraft.client.multiplayer.ServerData) target);
					}
					return;
				}
			}
		}
		if (mouseButton == 0 && this.accountOpen) {
			for (int i = 0; i < ACCOUNT_ROWS.length; i++) {
				if (Widgets.inside(mouseX, mouseY, accountMenuX(), accountRowY(i), accountMenuW(), 15)) {
					click();
					this.accountOpen = false;
					if (i == 0) {
						this.mc.displayGuiScreen(new GuiScreenEditProfile(this));
					} else if (i == 1) {
						this.mc.displayGuiScreen(new net.aeroclient.gui.setup.AeroAccountScreen(this));
					} else {
						classicMode = true;
						net.aeroclient.config.ConfigManager.markDirty();
						this.mc.displayGuiScreen(new GuiMainMenu());
					}
					return;
				}
			}
		}
		if (mouseButton == 0) {
			for (int i = 0; i < CORNER_TIPS.length; i++) {
				if (Widgets.inside(mouseX, mouseY, cornerX(i), 6, 16, 16)) {
					click();
					corner(i);
					return;
				}
			}
		}
		boolean wasOpen = this.quickOpen || this.accountOpen;
		super.mouseClicked(mouseX, mouseY, mouseButton); // the buttons
		if (wasOpen && mouseButton == 0 && !Widgets.inside(mouseX, mouseY, this.quickButton.xPosition, this.quickButton.yPosition,
				this.quickButton.width, 18) && !Widgets.inside(mouseX, mouseY, this.accountButton.xPosition,
						this.accountButton.yPosition, this.accountButton.width, 18)) {
			this.quickOpen = false; // a click anywhere else closes the lists
			this.accountOpen = false;
		}
		if (mouseButton == 0 && mouseX > this.mojangTextX && mouseX < this.mojangTextX + this.mojangTextWidth
				&& mouseY > this.height - 10 && mouseY < this.height) { // Mojang credits, like the classic menu
			this.mc.displayGuiScreen(new GuiWinGame(false, null));
			return;
		}
		if (mouseButton == 0 && isOverVersion(mouseX, mouseY)) {
			// the version text opens the credits, like Eaglercraft's first-start notice says (and "What's New" from there)
			click();
			this.mc.displayGuiScreen(new AeroCreditsScreen(this));
		}
	}

	private void click() {
		this.mc.getSoundHandler().playSound(net.minecraft.client.audio.PositionedSoundRecord
				.getMasterRecord(net.minecraft.init.SoundEvents.UI_BUTTON_CLICK, 1.0F));
	}

	private void corner(int i) {
		switch (i) {
			case 0:
				Theme.lightMode = !Theme.lightMode;
				Theme.themeChanged();
				net.aeroclient.config.ConfigManager.markDirty();
				break;
			case 1:
				this.mc.displayGuiScreen(new AeroChangelogScreen(this, false));
				break;
			case 2:
				this.mc.displayGuiScreen(new AeroCreditsScreen(this));
				break;
			case 3:
				this.mc.toggleFullscreen();
				break;
			default:
				net.aeroclient.gui.AeroLeave.toLauncher(this.mc);
				break;
		}
	}

	// ---------------- drawing ----------------

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		float a = this.appear.update(true);
		if (this.lobby != null) {
			Theme.pause(); // the lobby's own colours, even in light mode
			drawLobby(mouseX, mouseY, partialTicks);
			Theme.resume();
			if (a < 1.0F) {
				Gui.drawRect(0, 0, this.width, this.height, Theme.withAlpha(Theme.background, 1.0F - a));
			}
			return;
		}
		AeroMenuBackground.draw(this.mc, this.width, this.height, mouseX, mouseY);
		RenderUtil.gradientV(0, 0, this.width, this.height, 0x30000000, 0x70000000);
		net.aeroclient.challenges.SeasonalMenu.draw(this.width, this.height); // 3.7.0: snow, leaves, petals or sunshine

		// the logo above the buttons
		int scale = logoScale();
		int lw = AeroBranding.LOGO_W * scale, lh = AeroBranding.LOGO_H * scale;
		int ly = Math.max(26, buttonsY() - 14 - lh);
		AeroBranding.drawLogo(this.mc, this.width / 2 - lw / 2, ly, scale, true);

		drawPlayer(mouseX, mouseY);

		// The buttons (drawn by GuiScreen, skipping the classic menu's own drawing).
		for (GuiButton button : this.buttonList) {
			button.func_191745_a(this.mc, mouseX, mouseY, partialTicks);
		}
		drawButtonIcons();
		// bottom left: "Press P to open Social", and the party bar while you're in a call (or invited to a party).
		// (No Singleplayer | Multiplayer card here: the buttons do that. The party lobby has its own.)
		this.partyBar.draw(8, this.height - 24, this.width / 2 - 22, mouseX, mouseY);

		drawCorner(mouseX, mouseY);
		net.aeroclient.challenges.SeasonalMenu.drawBanner(this.fontRendererObj, this.width, mouseX, mouseY); // the event, top left
		if (this.quickOpen) {
			drawQuickplay(mouseX, mouseY);
		}
		if (this.accountOpen) {
			drawAccountMenu(mouseX, mouseY);
		}

		AeroBranding.drawVersionText(this.fontRendererObj, this.height);
		if (isOverVersion(mouseX, mouseY)) { // underline it and say what a click does
			int w = versionTextWidth();
			Gui.drawRect(2, this.height - 11, 2 + w, this.height - 10, Theme.accentLight);
			net.aeroclient.gui.clickgui.Widgets.handCursor();
		}
		this.fontRendererObj.drawStringWithShadow(this.mojangText, this.mojangTextX, this.height - 10, 0xFFB0B0B0);

		this.partyBar.drawPopup(mouseX, mouseY, this.width, this.height);

		if (a < 1.0F) { // gentle fade-in when the menu opens
			Gui.drawRect(0, 0, this.width, this.height, Theme.withAlpha(Theme.background, 1.0F - a));
		}
	}

	/** Little icons on the buttons, like the photo. */
	private void drawButtonIcons() {
		for (GuiButton b : this.buttonList) {
			PixelIcons.Icon icon = null;
			switch (b.id) {
				case ID_SINGLEPLAYER:
					icon = PixelIcons.PROFILE;
					break;
				case ID_MULTIPLAYER:
					icon = MULTIPLAYER;
					break;
				case ID_AERO_SETTINGS:
					icon = PixelIcons.PALETTE;
					break;
				case ID_OPTIONS:
					icon = PixelIcons.GEAR;
					break;
				case ID_MODS:
					icon = PixelIcons.ALL;
					break;
				case ID_QUICKPLAY:
					icon = PixelIcons.PLAY;
					break;
				case ID_HOST:
					icon = HOST;
					break;
				case ID_SOCIAL:
					icon = PixelIcons.CHAT;
					break;
				case ID_COSMETICS:
					icon = PixelIcons.CAPE;
					break;
				case ID_CHALLENGES:
					icon = TROPHY;
					break;
				default:
					break;
			}
			if (icon == null) {
				continue;
			}
			int tw = this.fontRendererObj.getStringWidth(b.displayString);
			float ix = b.xPosition + b.width / 2.0F - tw / 2.0F - 13;
			if (b.id == ID_QUICKPLAY) {
				ix = b.xPosition + 6;
			}
			int bh = b.id == ID_QUICKPLAY || b.id == ID_HOST || b.id == ID_SOCIAL || b.id == ID_COSMETICS || b.id == ID_CHALLENGES ? 18 : 20;
			icon.draw(Math.round(ix), b.yPosition + (bh - 8) / 2, 1.0F, b.enabled ? 0xFFDDE6F0 : 0xFF7A8494);
		}
		// the small arrows on the lists that open
		PixelIcons.DOWN.draw(this.quickButton.xPosition + this.quickButton.width - 12, this.quickButton.yPosition + 6, 1.0F, 0xFFDDE6F0);
		PixelIcons.DOWN.draw(this.accountButton.xPosition + this.accountButton.width - 12, this.accountButton.yPosition + 6, 1.0F,
				0xFFDDE6F0);
	}

	private void drawPlayer(int mouseX, int mouseY) {
		SkinModel model = EaglerProfile.getActiveSkinModel();
		ResourceLocation skin = EaglerProfile.getActiveSkinResourceLocation();
		if (model == null) {
			return;
		}
		Theme.pause();
		GlStateManager.pushMatrix();
		GlStateManager.translate(this.previewX, this.previewY, 0.0F);
		GlStateManager.scale(this.previewScale, this.previewScale, this.previewScale);
		int mx = Math.round((mouseX - this.previewX) / this.previewScale), my = Math.round((mouseY - this.previewY) / this.previewScale);
		try {
			SkinPreviewRenderer.renderPreview(0, 0, mx, my - 60, false, model, skin, EaglerProfile.getActiveCapeResourceLocation());
		} catch (Throwable t) {
			// an odd skin: just no picture
		}
		GlStateManager.popMatrix();
		GlStateManager.disableLighting();
		GlStateManager.enableBlend();
		Theme.resume();
	}

	private void drawCorner(int mouseX, int mouseY) {
		for (int i = 0; i < CORNER_TIPS.length; i++) {
			int x = cornerX(i), y = 6;
			boolean over = Widgets.inside(mouseX, mouseY, x, y, 16, 16);
			boolean quit = i == CORNER_TIPS.length - 1;
			RenderUtil.roundedRect(x, y, 16, 16, 4.0F, over ? (quit ? 0xE0DC2626 : 0xE02B3646) : 0xB0161B22);
			PixelIcons.Icon icon = i == 0 ? (Theme.lightMode ? SUN : MOON) : i == 1 ? BELL : i == 2 ? PixelIcons.INFO
					: i == 3 ? FULLSCREEN : PixelIcons.CLOSE;
			icon.drawCentered(x + 8, y + 8, 1.0F, 0xFFE5E7EB);
			if (over) {
				String tip = quit && net.aeroclient.vr.VR.appMode() ? "Quit Aero Client" : CORNER_TIPS[i]; // (the Quest app)
				int tw = this.fontRendererObj.getStringWidth(tip);
				int tx = Math.min(this.width - tw - 6, x + 8 - tw / 2);
				RenderUtil.roundedRect(tx - 4, y + 20, tw + 8, 13, 3.0F, 0xF0101722);
				this.fontRendererObj.drawString(tip, tx, y + 23, 0xFFE5E7EB, false);
			}
		}
	}

	private void drawQuickplay(int mouseX, int mouseY) {
		int x = this.quickButton.xPosition, w = this.quickButton.width;
		float h = this.quickRows.size() * 22 + 2;
		RenderUtil.roundedRect(x, quickRowY(0) - 2, w, h, 5.0F, 0xF0101722);
		net.aeroclient.server.ServerStatus st = net.aeroclient.server.ServerStatus.FEATURED;
		for (int i = 0; i < this.quickRows.size(); i++) {
			Object[] row = this.quickRows.get(i);
			float y = quickRowY(i);
			boolean over = Widgets.inside(mouseX, mouseY, x, y, w, 20);
			if (over) {
				RenderUtil.roundedRect(x + 2, y, w - 4, 20, 4.0F, 0xFF2B3646);
			}
			String detail = (String) row[1];
			if (row[2] == null) {
				detail = st.state() == net.aeroclient.server.ServerStatus.State.ONLINE ? st.online() + " playing now" : "Tap to join";
			}
			TextUtil.drawTrimmed(this.fontRendererObj, (String) row[0], x + 6, y + (detail.isEmpty() ? 6 : 2), w - 12, 0xFFE5E7EB);
			if (!detail.isEmpty()) {
				TextUtil.drawTrimmed(this.fontRendererObj, detail, x + 6, y + 11, w - 12,
						row[2] == null && st.state() == net.aeroclient.server.ServerStatus.State.ONLINE ? 0xFF4ADE80 : 0xFF8B949E);
			}
		}
	}

	/** The account list's width and left edge (at least wide enough for its rows, kept on the screen). */
	private int accountMenuW() {
		return Math.max(this.accountButton.width, 120);
	}

	private int accountMenuX() {
		return Math.min(this.accountButton.xPosition, this.width - 6 - accountMenuW());
	}

	private void drawAccountMenu(int mouseX, int mouseY) {
		int x = accountMenuX(), w = accountMenuW();
		RenderUtil.roundedRect(x, accountRowY(0) - 2, w, ACCOUNT_ROWS.length * 16 + 2, 5.0F, 0xF0101722);
		for (int i = 0; i < ACCOUNT_ROWS.length; i++) {
			float y = accountRowY(i);
			if (Widgets.inside(mouseX, mouseY, x, y, w, 15)) {
				RenderUtil.roundedRect(x + 2, y, w - 4, 15, 4.0F, 0xFF2B3646);
			}
			TextUtil.drawTrimmed(this.fontRendererObj, ACCOUNT_ROWS[i], x + 6, y + 4, w - 12, 0xFFE5E7EB);
		}
	}

	private static final PixelIcons.Icon MULTIPLAYER = PixelIcons.Icon.of(
			".##..##.",
			"#..##..#",
			"#..##..#",
			".##..##.",
			"........",
			"###..###",
			"#.#..#.#",
			"###..###");
	private static final PixelIcons.Icon HOST = PixelIcons.HOME;
	private static final PixelIcons.Icon TROPHY = PixelIcons.Icon.of(
			"########",
			"########",
			".######.",
			"..####..",
			"...##...",
			"...##...",
			"..####..",
			".######.");
	private static final PixelIcons.Icon BELL = PixelIcons.Icon.of(
			"...##...",
			"..####..",
			".######.",
			".######.",
			".######.",
			"########",
			"........",
			"...##...");
	private static final PixelIcons.Icon FULLSCREEN = PixelIcons.Icon.of(
			"###..###",
			"#......#",
			"#......#",
			"........",
			"........",
			"#......#",
			"#......#",
			"###..###");
	private static final PixelIcons.Icon MOON = PixelIcons.Icon.of(
			"..####..",
			".###....",
			"###.....",
			"###.....",
			"###.....",
			"###.....",
			".###....",
			"..####..");
	private static final PixelIcons.Icon SUN = PixelIcons.Icon.of(
			"#..#..#.",
			".......#",
			"..###...",
			"#.###..#",
			"..###...",
			"#.......",
			"...#..#.",
			"........");

	private int versionTextWidth() {
		return this.fontRendererObj.getStringWidth(net.aeroclient.AeroClient.getDisplayName() + " by "
				+ net.aeroclient.AeroClient.AUTHOR);
	}

	private boolean isOverVersion(int mouseX, int mouseY) {
		return mouseX >= 2 && mouseX < 2 + versionTextWidth() && mouseY >= this.height - 21 && mouseY < this.height - 10;
	}
}
