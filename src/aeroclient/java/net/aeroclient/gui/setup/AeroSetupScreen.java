package net.aeroclient.gui.setup;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;


import net.aeroclient.account.AeroAccount;
import net.aeroclient.account.AeroHttp;
import net.aeroclient.account.AeroServer;
import net.aeroclient.config.ConfigManager;
import net.aeroclient.gui.AeroBranding;
import net.aeroclient.gui.AeroPanel;
import net.aeroclient.gui.clickgui.PixelIcons;
import net.aeroclient.gui.clickgui.Widgets;
import net.aeroclient.module.ModulePacks;
import net.aeroclient.onboarding.Onboarding;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.toast.Toasts;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.profile.EaglerProfile;
import net.minecraft.client.gui.GuiScreen;

/**
 * The first-time setup: Welcome, your Aero account (make one, log in, or play
 * as a guest), what you play (turns on module packs), how Aero Client looks,
 * and done. It also opens from Aero Settings for just the account part.
 *
 * An Aero account is only for Aero Client (friends, chat, calls, world
 * invites). It isn't a Microsoft account, and it never asks for an email.
 */
public class AeroSetupScreen extends GuiScreen {

	private enum Page {
		WELCOME(0), ACCOUNT(1), RECOVERY_CODE(1), FORGOT(1), PLAY(2), LOOK(3), DONE(4);

		final int step;

		Page(int step) {
			this.step = step;
		}
	}

	private static final String[] STEPS = { "Welcome", "Account", "Look", "Mods", "Done" };

	/** "What do you play?" choices, matched to module packs by name. */
	private static final String[] PLAY_NAMES = { "PvP", "Building", "A slow computer", "Videos and streams" };
	private static final String[] PLAY_TEXTS = { "Keys, clicks, armor, combos and hit effects",
			"Coordinates, light levels, chunk borders, waypoints", "The most FPS: Low-end mode and lighter graphics",
			"Hides passwords; shows your keys and FPS" };
	private static final String[] PLAY_PACKS = { "PvP", "Builder", "Low-end", "Recording" };
	private static final PixelIcons.Icon[] PLAY_ICONS = { PixelIcons.PVP, PixelIcons.UTILITY, PixelIcons.PERFORMANCE,
			PixelIcons.PLAY };

	private final GuiScreen parent;
	/** True when opened from Aero Settings: just the account part, then back. */
	private final boolean accountOnly;
	/** True when the Aero Launcher's setup already did the account part. */
	private final boolean accountDone;
	private final Animation.Fader appear = new Animation.Fader(300.0F);

	private Page page;
	private int direction = 1;
	private long pageShownAt = SetupWidgets.now();
	private boolean signUpTab = true;
	private String error = "";
	private String recoveryCode = "";
	private final boolean[] picked = new boolean[PLAY_NAMES.length];

	private float cardX, cardY, cardW, cardH, bodyY, footY;

	private SetupWidgets.Field name, password, confirm, codeField, newPassword;
	private SetupWidgets.Check saved, useName;
	private final List<SetupWidgets.Button> buttons = new ArrayList<>();
	private SetupWidgets.Button primary, secondary, copyButton;

	public AeroSetupScreen(GuiScreen parent, boolean accountOnly) {
		this.parent = parent;
		this.accountOnly = accountOnly;
		// the Aero Launcher's setup already did the account: start at "what do you play"
		this.accountDone = !accountOnly && (AeroAccount.isLoggedIn() || AeroAccount.isGuest());
		this.page = accountOnly ? Page.ACCOUNT : (this.accountDone ? Page.PLAY : Page.WELCOME);
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	// ---------------- layout ----------------

	@Override
	public void initGui() {
		net.lax1dude.eaglercraft.Keyboard.enableRepeatEvents(true);
		this.cardW = Math.min(430, this.width - 16);
		this.cardH = Math.min(262, this.height - 12);
		this.cardX = Math.round((this.width - this.cardW) / 2.0F);
		this.cardY = Math.round((this.height - this.cardH) / 2.0F);
		this.bodyY = this.cardY + 38;
		this.footY = this.cardY + this.cardH - 30;
		if (this.name == null) {
			this.name = new SetupWidgets.Field(this.fontRendererObj, "Username", "3-16 letters, numbers or _", 16, false);
			this.password = new SetupWidgets.Field(this.fontRendererObj, "Password", "At least 8 characters", 128, true);
			this.confirm = new SetupWidgets.Field(this.fontRendererObj, "Password again", "Type it once more", 128, true);
			this.codeField = new SetupWidgets.Field(this.fontRendererObj, "Recovery code", "Like K7QM-3XRA-9PZT-WD4H", 24,
					false);
			this.newPassword = new SetupWidgets.Field(this.fontRendererObj, "New password", "At least 8 characters", 128,
					true);
			this.saved = new SetupWidgets.Check("I saved my recovery code somewhere safe", false);
			this.useName = new SetupWidgets.Check("", true);
			layoutPage();
			if (this.page == Page.ACCOUNT) {
				this.name.box.setFocused(true); // ready to type
			}
			return;
		}
		layoutPage();
	}

	private boolean wide() {
		return this.cardW >= 380;
	}

	/** Width of the form column (the rest is a note on the right, on wide windows). */
	private float formW() {
		return wide() ? 196 : this.cardW - 32;
	}

	private void layoutPage() {
		this.buttons.clear();
		float left = this.cardX + 16, right = this.cardX + this.cardW - 16;
		this.primary = new SetupWidgets.Button("Next", true, this::next).at(right - 104, this.footY, 104);
		this.secondary = new SetupWidgets.Button("Back", false, this::back).at(left, this.footY, 74);
		this.buttons.add(this.primary);
		this.buttons.add(this.secondary);
		this.copyButton = null;
		float fy = this.bodyY + 22;
		switch (this.page) {
			case WELCOME:
				this.primary.label = "Get started";
				this.secondary.label = "Skip setup";
				this.secondary.action = this::finish;
				this.secondary.w = 80;
				break;
			case ACCOUNT:
				if (AeroAccount.isLoggedIn()) {
					this.primary.label = this.accountOnly ? "Done" : "Next";
					this.secondary.label = "Log out";
					this.secondary.action = () -> {
						AeroAccount.logOut();
						this.error = "";
						layoutPage();
					};
				} else if (!AeroServer.isSetUp()) {
					this.primary.label = this.accountOnly ? "Done" : "Play as a guest";
					this.primary.w = 120;
					this.primary.x = right - 120;
					this.primary.action = this::guest;
					this.secondary.visible = !this.accountOnly;
				} else {
					this.name.at(left, fy, formW());
					this.password.at(left, fy + 34, formW());
					this.confirm.at(left, fy + 68, formW());
					this.primary.label = this.signUpTab ? "Make account" : "Log in";
					this.primary.action = this::submitAccount;
					this.secondary.label = this.accountOnly ? "Cancel" : "Play as a guest";
					this.secondary.w = this.accountOnly ? 74 : 100;
					this.secondary.action = this.accountOnly ? this::close : this::guest;
				}
				break;
			case RECOVERY_CODE:
				this.copyButton = new SetupWidgets.Button("Copy", false, () -> {
					GuiScreen.setClipboardString(this.recoveryCode);
					Toasts.success("Copied", "Paste it somewhere safe, like a note.");
				});
				this.buttons.add(this.copyButton);
				this.saved.at(left, this.bodyY + 112, this.cardW - 32);
				this.useName.at(left, this.bodyY + 130, this.cardW - 32);
				this.useName.label = "Use " + AeroAccount.getUsername() + " as my in-game name too";
				this.primary.label = this.accountOnly ? "Done" : "Next";
				this.primary.action = this::afterCode;
				this.secondary.visible = false;
				break;
			case FORGOT:
				this.name.at(left, fy - 8, formW());
				this.codeField.at(left, fy + 26, formW());
				this.newPassword.at(left, fy + 60, formW());
				this.primary.label = "Reset password";
				this.primary.w = 116;
				this.primary.x = right - 116;
				this.primary.action = this::submitForgot;
				this.secondary.action = () -> show(Page.ACCOUNT, -1);
				break;
			case PLAY:
				this.primary.label = anyPicked() ? "Next" : "Skip";
				if (this.accountDone) { // nothing to go back to: offer to skip the rest instead
					this.secondary.label = "Skip setup";
					this.secondary.action = this::finish;
					this.secondary.w = 80;
				}
				break;
			case LOOK:
				break;
			case DONE:
				this.primary.label = this.accountOnly ? "Done" : "Start playing";
				this.primary.w = 116;
				this.primary.x = right - 116;
				this.primary.action = this::finish;
				break;
			default:
				break;
		}
		if (this.copyButton != null) {
			float boxW = Math.min(240, this.cardW - 32 - 70);
			this.copyButton.at(this.cardX + this.cardW / 2.0F + boxW / 2.0F - 64, this.bodyY + 74, 60);
		}
	}

	private void show(Page p, int dir) {
		this.direction = dir;
		this.page = p;
		this.pageShownAt = SetupWidgets.now();
		this.error = "";
		layoutPage();
		if (p == Page.ACCOUNT || p == Page.FORGOT) {
			this.name.box.setFocused(this.name.text().isEmpty() || p == Page.FORGOT);
			this.password.box.setFocused(!this.name.box.isFocused() && p == Page.ACCOUNT);
		}
	}

	// ---------------- moving between pages ----------------

	private void next() {
		switch (this.page) {
			case WELCOME:
				if (!this.accountOnly && AeroServer.isSetUp() && !AeroAccount.isLoggedIn()) {
					openLogin(); // the new log in / sign up screen
				} else {
					show(Page.ACCOUNT, 1);
				}
				break;
			case ACCOUNT:
			case RECOVERY_CODE:
				if (this.accountOnly) {
					close();
				} else {
					configure();
				}
				break;
			case PLAY:
				applyPacks();
				show(Page.LOOK, 1);
				break;
			case LOOK:
				show(Page.DONE, 1);
				break;
			default:
				finish();
				break;
		}
	}

	private void back() {
		switch (this.page) {
			case ACCOUNT:
				if (this.accountOnly) {
					close();
				} else {
					show(Page.WELCOME, -1);
				}
				break;
			case FORGOT:
				show(Page.ACCOUNT, -1);
				break;
			case PLAY:
				if (!this.accountDone) {
					show(Page.ACCOUNT, -1);
				}
				break;
			case LOOK:
				show(Page.PLAY, -1);
				break;
			case DONE:
				show(Page.LOOK, -1);
				break;
			default:
				break;
		}
	}

	/** Log in / sign up on the new screen, then carry on with the setup (or as a guest, or back to Welcome). */
	private void openLogin() {
		AeroSetupScreen me = this;
		this.mc.displayGuiScreen(new AeroLoginScreen(this, true).setup(() -> {
			this.mc.displayGuiScreen(me);
			configure();
		}, () -> {
			this.mc.displayGuiScreen(me);
			guest();
		}, () -> {
			this.mc.displayGuiScreen(me);
			show(Page.WELCOME, -1);
		}));
	}

	private void guest() {
		AeroAccount.playAsGuest();
		if (this.accountOnly) {
			close();
		} else {
			configure();
		}
	}

	/** After the account: the rest of the setup (Look & Feel, Mods, Motion Blur, All Done). */
	private void configure() {
		this.mc.displayGuiScreen(new AeroConfigureScreen(this.parent));
	}

	private void close() {
		this.mc.displayGuiScreen(this.parent);
	}

	private void finish() {
		Onboarding.setupDone();
		this.mc.displayGuiScreen(this.parent);
		if (!this.accountOnly) {
			Toasts.info("You're all set!", "Press " + net.aeroclient.gui.clickgui.ClickGuiScreen.menuKeyName() + " in game to open the Aero menu.");
		}
	}

	// ---------------- account requests ----------------

	private void submitAccount() {
		if (AeroHttp.busy()) {
			return;
		}
		String n = this.name.text().trim(), p = this.password.text();
		if (n.isEmpty() || p.isEmpty()) {
			this.error = "Type your username and password.";
			return;
		}
		if (this.signUpTab && !p.equals(this.confirm.text())) {
			this.error = "The two passwords don't match.";
			return;
		}
		this.error = "";
		if (this.signUpTab) {
			AeroAccount.signUp(n, p, (ok, message, json) -> {
				if (ok) {
					this.recoveryCode = json.optString("recoveryCode", "");
					this.saved.on = false;
					this.useName.on = !n.equals(EaglerProfile.getName());
					clearPasswords();
					show(Page.RECOVERY_CODE, 1);
				} else {
					this.error = message;
				}
			});
		} else {
			AeroAccount.logIn(n, p, (ok, message, json) -> {
				if (ok) {
					clearPasswords();
					Toasts.success("Logged in", "Welcome back, " + AeroAccount.getUsername() + "!");
					next();
				} else {
					this.error = message;
				}
			});
		}
	}

	private void submitForgot() {
		if (AeroHttp.busy()) {
			return;
		}
		AeroAccount.recover(this.name.text(), this.codeField.text(), this.newPassword.text(), (ok, message, json) -> {
			if (ok) {
				this.recoveryCode = json.optString("recoveryCode", "");
				this.saved.on = false;
				this.useName.on = false;
				clearPasswords();
				this.codeField.box.setText("");
				show(Page.RECOVERY_CODE, 1);
				Toasts.success("Password changed", "You're logged in. Here's your new recovery code.");
			} else {
				this.error = message;
			}
		});
	}

	private void clearPasswords() {
		this.password.box.setText("");
		this.confirm.box.setText("");
		this.newPassword.box.setText("");
	}

	private void afterCode() {
		if (!this.saved.on) {
			this.error = "Please save your recovery code first. It's the only way back in if you forget your password.";
			return;
		}
		if (this.useName.on && !AeroAccount.getUsername().isEmpty()) {
			EaglerProfile.setName(AeroAccount.getUsername());
			EaglerProfile.save();
		}
		this.recoveryCode = "";
		next();
	}

	// ---------------- what you play / look ----------------

	private boolean anyPicked() {
		for (boolean b : this.picked) {
			if (b) {
				return true;
			}
		}
		return false;
	}

	private void applyPacks() {
		List<String> on = new ArrayList<>();
		for (int i = 0; i < this.picked.length; i++) {
			if (!this.picked[i]) {
				continue;
			}
			for (ModulePacks.Pack pack : ModulePacks.PACKS) {
				if (pack.name.equals(PLAY_PACKS[i])) {
					pack.turnOn();
					on.add(PLAY_NAMES[i]);
				}
			}
		}
		if (!on.isEmpty()) {
			Toasts.success("Modules turned on", "For " + String.join(", ", on) + ".");
		}
	}

	private float tileX(int i) {
		float gap = 8, w = (this.cardW - 32 - gap) / 2.0F;
		return this.cardX + 16 + (i % 2) * (w + gap);
	}

	private float tileY(int i) {
		return this.bodyY + 26 + (i / 2) * 50;
	}

	private float tileW() {
		return (this.cardW - 32 - 8) / 2.0F;
	}

	private float lookX(int i) {
		float w = lookW();
		return this.cardX + this.cardW / 2.0F - w - 4 + i * (w + 8);
	}

	private float lookW() {
		return Math.min(150, (this.cardW - 40) / 2.0F);
	}

	// ---------------- input ----------------

	@Override
	protected void mouseClicked(int mx, int my, int button) throws IOException {
		if (button != 0) {
			return;
		}
		for (SetupWidgets.Button b : new ArrayList<>(this.buttons)) {
			if (b.click(mx, my)) {
				return;
			}
		}
		switch (this.page) {
			case ACCOUNT:
				if (!AeroAccount.isLoggedIn() && AeroServer.isSetUp()) {
					// the two tabs
					float tx = this.cardX + 16, tw = formW() / 2.0F;
					for (int i = 0; i < 2; i++) {
						if (Widgets.inside(mx, my, tx + i * tw, this.bodyY, tw, 16)) {
							boolean up = i == 0;
							if (up != this.signUpTab) {
								this.signUpTab = up;
								this.error = "";
								Widgets.click(1.0F);
								layoutPage();
							}
							return;
						}
					}
					this.name.click(mx, my, button);
					this.password.click(mx, my, button);
					if (this.signUpTab) {
						this.confirm.click(mx, my, button);
					} else if (overForgot(mx, my)) {
						Widgets.click(1.0F);
						show(Page.FORGOT, 1);
					}
				}
				break;
			case FORGOT:
				this.name.click(mx, my, button);
				this.codeField.click(mx, my, button);
				this.newPassword.click(mx, my, button);
				break;
			case RECOVERY_CODE:
				if (this.saved.click(mx, my) || this.useName.click(mx, my)) {
					this.error = "";
				}
				break;
			case PLAY:
				for (int i = 0; i < PLAY_NAMES.length; i++) {
					if (Widgets.inside(mx, my, tileX(i), tileY(i), tileW(), 44)) {
						this.picked[i] = !this.picked[i];
						Widgets.click(this.picked[i] ? 1.1F : 0.9F);
						layoutPage();
						return;
					}
				}
				break;
			case LOOK:
				for (int i = 0; i < 2; i++) {
					if (Widgets.inside(mx, my, lookX(i), this.bodyY + 24, lookW(), 74)) {
						Theme.lightMode = i == 1;
						Theme.themeChanged();
						ConfigManager.markDirty();
						Widgets.click(1.0F);
						return;
					}
				}
				for (int i = 0; i < Theme.ACCENT_COLORS.length; i++) {
					float sx = swatchX(i), sy = this.bodyY + 124;
					if ((mx - sx) * (mx - sx) + (my - sy) * (my - sy) <= 64) {
						Theme.setAccent(Theme.ACCENT_COLORS[i]);
						Theme.themeChanged();
						ConfigManager.markDirty();
						Widgets.click(1.0F);
						return;
					}
				}
				break;
			default:
				break;
		}
	}

	private boolean overForgot(int mx, int my) {
		float y = this.password.y + 32;
		int w = this.fontRendererObj.getStringWidth("Forgot your password?");
		return Widgets.inside(mx, my, this.cardX + 16, y - 2, w + 2, 12);
	}

	private float swatchX(int i) {
		float gap = 22;
		return this.cardX + this.cardW / 2.0F - (Theme.ACCENT_COLORS.length - 1) * gap / 2.0F + i * gap;
	}

	private List<SetupWidgets.Field> fields() {
		List<SetupWidgets.Field> list = new ArrayList<>();
		if (this.page == Page.ACCOUNT && !AeroAccount.isLoggedIn() && AeroServer.isSetUp()) {
			list.add(this.name);
			list.add(this.password);
			if (this.signUpTab) {
				list.add(this.confirm);
			}
		} else if (this.page == Page.FORGOT) {
			list.add(this.name);
			list.add(this.codeField);
			list.add(this.newPassword);
		}
		return list;
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 1) { // Escape: one page back (or close when there's nothing before)
			if (this.page == Page.WELCOME || this.page == Page.RECOVERY_CODE) {
				return;
			}
			if (this.accountOnly && this.page == Page.ACCOUNT) {
				close();
			} else {
				back();
			}
			return;
		}
		List<SetupWidgets.Field> list = fields();
		if (keyCode == 15 && !list.isEmpty()) { // Tab: next box
			int at = -1;
			for (int i = 0; i < list.size(); i++) {
				if (list.get(i).box.isFocused()) {
					at = i;
				}
			}
			for (SetupWidgets.Field f : list) {
				f.box.setFocused(false);
			}
			list.get((at + 1) % list.size()).box.setFocused(true);
			return;
		}
		if (keyCode == 28 || keyCode == 156) { // Enter
			if (this.primary.enabled && this.primary.visible) {
				this.primary.action.run();
			}
			return;
		}
		for (SetupWidgets.Field f : list) {
			if (f.box.isFocused() && f.box.textboxKeyTyped(typedChar, keyCode)) {
				this.error = "";
				return;
			}
		}
	}

	@Override
	public void updateScreen() {
		for (SetupWidgets.Field f : fields()) {
			f.box.updateCursorCounter();
		}
		boolean busy = AeroHttp.busy();
		if (this.page == Page.ACCOUNT || this.page == Page.FORGOT) {
			this.primary.enabled = !busy;
		}
	}

	@Override
	public void onGuiClosed() {
		net.lax1dude.eaglercraft.Keyboard.enableRepeatEvents(false);
	}

	// ---------------- drawing ----------------

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		float lift = (1.0F - a) * 10.0F;
		GlStateManager.pushMatrix();
		GlStateManager.translate(0.0F, lift, 0.0F);
		AeroPanel.draw(this.cardX, this.cardY, this.cardW, this.cardH, a);
		drawHeader(a);

		long since = SetupWidgets.now() - this.pageShownAt;
		float t = Animation.easeOut(Animation.clamp01(since / 240.0F));
		float slide = (1.0F - t) * 16.0F * this.direction;
		float ca = a * t;
		GlStateManager.pushMatrix();
		GlStateManager.translate(slide, 0.0F, 0.0F);
		switch (this.page) {
			case WELCOME:
				drawWelcome(ca);
				break;
			case ACCOUNT:
				drawAccount(mouseX, mouseY, ca);
				break;
			case RECOVERY_CODE:
				drawRecoveryCode(mouseX, mouseY, ca);
				break;
			case FORGOT:
				drawForgot(mouseX, mouseY, ca);
				break;
			case PLAY:
				drawPlay(mouseX, mouseY, ca);
				break;
			case LOOK:
				drawLook(mouseX, mouseY, ca);
				break;
			default:
				drawDone(ca);
				break;
		}
		GlStateManager.popMatrix();

		if (!this.error.isEmpty()) {
			List<String> lines = this.fontRendererObj.listFormattedStringToWidth(this.error, (int) this.cardW - 150);
			for (int i = 0; i < Math.min(2, lines.size()); i++) {
				Widgets.text(this.fontRendererObj, lines.get(i), this.secondary.visible ? this.secondary.x
						+ this.secondary.w + 8 : this.cardX + 16, this.footY + (lines.size() > 1 ? 1 : 6) + i * 10,
						0xFFF87171, a);
			}
		}
		if (this.primary.enabled && AeroHttp.busy() && (this.page == Page.ACCOUNT || this.page == Page.FORGOT)) {
			this.primary.label = "Please wait...";
		} else if (this.page == Page.ACCOUNT && AeroServer.isSetUp() && !AeroAccount.isLoggedIn()) {
			this.primary.label = this.signUpTab ? "Make account" : "Log in";
		}
		for (SetupWidgets.Button b : this.buttons) {
			b.draw(this.fontRendererObj, mouseX, mouseY, a);
		}
		GlStateManager.popMatrix();
	}

	private void drawHeader(float a) {
		AeroBranding.drawEmblem(this.mc, (int) this.cardX + 14, (int) this.cardY + 11, 14, a);
		Widgets.text(this.fontRendererObj, this.accountOnly ? "Aero Account" : "Aero Client Setup", this.cardX + 33,
				this.cardY + 14, Theme.accentLight, a);
		if (this.accountOnly) {
			return;
		}
		// the steps, on the right
		int step = this.page.step;
		float x = this.cardX + this.cardW - 16;
		for (int i = STEPS.length - 1; i >= 0; i--) {
			boolean done = i < step, now = i == step;
			String label = wide() || now ? STEPS[i] : "";
			float tw = label.isEmpty() ? 0 : this.fontRendererObj.getStringWidth(label) + 4;
			x -= tw;
			if (!label.isEmpty()) {
				Widgets.text(this.fontRendererObj, label, x + 4, this.cardY + 14,
						now ? Theme.text : done ? Theme.accentLight : 0xFF5B6575, a);
			}
			x -= 8;
			RenderUtil.circle(x + 4, this.cardY + 18, now ? 3.5F : 2.5F,
					Widgets.fade(now || done ? Theme.accent : 0xFF2E3948, a));
			x -= 6;
		}
		RenderUtil.rect(this.cardX + 12, this.cardY + 30, this.cardX + this.cardW - 12, this.cardY + 31,
				Widgets.fade(0xFF222B38, a));
	}

	private void title(String text, float y, float a) {
		Widgets.text(this.fontRendererObj, text, this.cardX + 16, y, 0xFFFFFFFF, a);
	}

	private void paragraph(String text, float x, float y, int w, int color, float a) {
		List<String> lines = this.fontRendererObj.listFormattedStringToWidth(text, w);
		for (int i = 0; i < lines.size(); i++) {
			Widgets.text(this.fontRendererObj, lines.get(i), x, y + i * 10, color, a);
		}
	}

	private void drawWelcome(float a) {
		int scale = this.cardW >= 380 && this.cardH >= 230 ? 2 : 1;
		int lw = AeroBranding.LOGO_W * scale, lh = AeroBranding.LOGO_H * scale;
		int lx = (int) (this.cardX + this.cardW / 2.0F - lw / 2.0F), ly = (int) this.bodyY + 10;
		GlStateManager.color(1.0F, 1.0F, 1.0F, a);
		AeroBranding.drawLogo(this.mc, lx, ly, scale, true);
		float y = ly + lh + 16;
		GlStateManager.pushMatrix();
		GlStateManager.translate(this.cardX + this.cardW / 2.0F, y, 0.0F);
		GlStateManager.scale(1.5F, 1.5F, 1.0F);
		TextUtil.drawCentered(this.fontRendererObj, "Welcome to Aero Client", 0, 0, Widgets.fade(0xFFFFFFFF, a));
		GlStateManager.popMatrix();
		String[] lines = { "Let's set up your client. It takes about a minute.",
				"Make your Aero account, then pick your look, mods and motion blur." };
		for (int i = 0; i < lines.length; i++) {
			TextUtil.drawCenteredTrimmed(this.fontRendererObj, lines[i], this.cardX + this.cardW / 2.0F, y + 20 + i * 11,
					(int) this.cardW - 32, Widgets.fade(Theme.textFaded, a));
		}
	}

	private void drawAccount(int mx, int my, float a) {
		float left = this.cardX + 16;
		if (AeroAccount.isLoggedIn()) {
			title("You're logged in", this.bodyY + 4, a);
			RenderUtil.roundedRect(left, this.bodyY + 22, this.cardW - 32, 40, 8.0F, Widgets.fade(0xFF141B25, a));
			PixelIcons.PROFILE.draw(left + 12, this.bodyY + 38, 1.0F, Widgets.fade(Theme.accentLight, a));
			Widgets.text(this.fontRendererObj, AeroAccount.getUsername(), left + 28, this.bodyY + 32, 0xFFFFFFFF, a);
			Widgets.text(this.fontRendererObj, "Aero account", left + 28, this.bodyY + 43, Theme.textFaded, a);
			paragraph("Friends, chat, calls and world invites will use this account.", left, this.bodyY + 72,
					(int) this.cardW - 32, Theme.textFaded, a);
			return;
		}
		if (!AeroServer.isSetUp()) {
			title("Aero accounts", this.bodyY + 4, a);
			RenderUtil.roundedRect(left, this.bodyY + 22, this.cardW - 32, 58, 8.0F, Widgets.fade(0xFF141B25, a));
			PixelIcons.INFO.draw(left + 10, this.bodyY + 31, 1.0F, Widgets.fade(Theme.accentLight, a));
			paragraph("Aero accounts work in the browser version of Aero Client. You can play as a guest now, and "
					+ "log in later in Aero Settings.", left + 26, this.bodyY + 30, (int) this.cardW - 66, Theme.text, a);
			return;
		}
		// tabs
		float tw = formW() / 2.0F;
		RenderUtil.roundedRect(left, this.bodyY, formW(), 16, 8.0F, Widgets.fade(0xFF10161F, a));
		RenderUtil.roundedRect(left + (this.signUpTab ? 0 : tw) + 1, this.bodyY + 1, tw - 2, 14, 7.0F,
				Widgets.fade(Theme.accent, a));
		String[] tabs = { "Make an account", "Log in" };
		for (int i = 0; i < 2; i++) {
			boolean on = (i == 0) == this.signUpTab;
			if (!on && Widgets.inside(mx, my, left + i * tw, this.bodyY, tw, 16)) {
				Widgets.handCursor();
			}
			if (on) {
				SetupWidgets.plainCentered(this.fontRendererObj, tabs[i], left + i * tw + tw / 2.0F, this.bodyY + 4,
						Widgets.fade(0xFF08111C, a));
			} else {
				TextUtil.drawCentered(this.fontRendererObj, tabs[i], left + i * tw + tw / 2.0F, this.bodyY + 4,
						Widgets.fade(Theme.text, a));
			}
		}
		this.name.draw(this.fontRendererObj, mx, my, a);
		this.password.draw(this.fontRendererObj, mx, my, a);
		if (this.signUpTab) {
			this.confirm.draw(this.fontRendererObj, mx, my, a);
		} else {
			boolean over = overForgot(mx, my);
			if (over) {
				Widgets.handCursor();
			}
			Widgets.text(this.fontRendererObj, "Forgot your password?", left, this.password.y + 32,
					over ? 0xFFFFFFFF : Theme.accentLight, a);
		}
		if (wide()) {
			float nx = left + formW() + 14, nw = this.cardX + this.cardW - 16 - nx;
			RenderUtil.roundedRect(nx, this.bodyY, nw, 124, 8.0F, Widgets.fade(0xFF141B25, a));
			PixelIcons.PROFILE.draw(nx + 10, this.bodyY + 10, 1.0F, Widgets.fade(Theme.accentLight, a));
			Widgets.text(this.fontRendererObj, "Your Aero account", nx + 24, this.bodyY + 10, 0xFFFFFFFF, a);
			paragraph("It's just for Aero Client: friends, chat, calls and inviting friends to your world.", nx + 10,
					this.bodyY + 26, (int) nw - 20, Theme.textFaded, a);
			paragraph("It's not a Microsoft account, and we never ask for your email.", nx + 10, this.bodyY + 68,
					(int) nw - 20, Theme.textFaded, a);
			paragraph("Never share your password, not even with staff.", nx + 10, this.bodyY + 100, (int) nw - 20,
					0xFFFBBF24, a);
		}
	}

	private void drawRecoveryCode(int mx, int my, float a) {
		float left = this.cardX + 16;
		title("Save your recovery code", this.bodyY + 4, a);
		paragraph("If you ever forget your password, this code gets you back in. It's shown only once, so write it "
				+ "down or copy it somewhere safe. Don't share it.", left, this.bodyY + 18, (int) this.cardW - 32,
				Theme.textFaded, a);
		float boxW = Math.min(240, this.cardW - 32 - 70), bx = this.cardX + this.cardW / 2.0F - boxW / 2.0F - 34;
		RenderUtil.roundedRect(bx, this.bodyY + 66, boxW, 36, 8.0F, Widgets.fade(Theme.accent, a));
		RenderUtil.roundedRect(bx + 1, this.bodyY + 67, boxW - 2, 34, 7.0F, Widgets.fade(0xFF0E141C, a));
		GlStateManager.pushMatrix();
		GlStateManager.translate(bx + boxW / 2.0F, this.bodyY + 78, 0.0F);
		GlStateManager.scale(1.5F, 1.5F, 1.0F);
		TextUtil.drawCentered(this.fontRendererObj, this.recoveryCode, 0, 0, Widgets.fade(0xFFFFFFFF, a));
		GlStateManager.popMatrix();
		this.copyButton.at(bx + boxW + 8, this.bodyY + 74, 60);
		this.saved.draw(this.fontRendererObj, mx, my, a);
		if (!this.useName.label.isEmpty() && !AeroAccount.getUsername().equals(EaglerProfile.getName())) {
			this.useName.draw(this.fontRendererObj, mx, my, a);
		}
	}

	private void drawForgot(int mx, int my, float a) {
		float left = this.cardX + 16;
		title("Forgot your password?", this.bodyY + 2, a);
		this.name.draw(this.fontRendererObj, mx, my, a);
		this.codeField.draw(this.fontRendererObj, mx, my, a);
		this.newPassword.draw(this.fontRendererObj, mx, my, a);
		if (wide()) {
			float nx = left + formW() + 14, nw = this.cardX + this.cardW - 16 - nx;
			RenderUtil.roundedRect(nx, this.bodyY + 14, nw, 96, 8.0F, Widgets.fade(0xFF141B25, a));
			paragraph("Type the recovery code you saved when you made your account, and pick a new password.", nx + 10,
					this.bodyY + 24, (int) nw - 20, Theme.textFaded, a);
			paragraph("You'll get a new recovery code after.", nx + 10, this.bodyY + 76, (int) nw - 20, Theme.textFaded,
					a);
		}
	}

	private void drawPlay(int mx, int my, float a) {
		title("What do you play?", this.bodyY + 2, a);
		Widgets.text(this.fontRendererObj, TextUtil.trim(this.fontRendererObj,
				"Pick any. They turn on the right modules (change them any time in Packs).", (int) this.cardW - 32),
				this.cardX + 16, this.bodyY + 13, Theme.textFaded, a);
		for (int i = 0; i < PLAY_NAMES.length; i++) {
			float x = tileX(i), y = tileY(i), w = tileW();
			boolean over = Widgets.inside(mx, my, x, y, w, 44), on = this.picked[i];
			if (over) {
				Widgets.handCursor();
			}
			RenderUtil.roundedRect(x, y, w, 44, 8.0F, Widgets.fade(on ? Theme.accent : over ? 0xFF3A4658 : 0xFF29323F, a));
			RenderUtil.roundedRect(x + 1, y + 1, w - 2, 42, 7.0F,
					Widgets.fade(on ? Theme.mix(0xFF141B25, Theme.accent, 0.18F) : 0xFF151C26, a));
			RenderUtil.roundedRect(x + 8, y + 10, 24, 24, 6.0F, Widgets.fade(on ? Theme.accent : 0xFF222B38, a));
			PLAY_ICONS[i].drawCentered(x + 20, y + 22, 1.0F, Widgets.fade(on ? 0xFF08111C : Theme.accentLight, a));
			Widgets.text(this.fontRendererObj, PLAY_NAMES[i], x + 40, y + 10, on ? 0xFFFFFFFF : Theme.text, a);
			List<String> lines = this.fontRendererObj.listFormattedStringToWidth(PLAY_TEXTS[i], (int) w - 48);
			for (int l = 0; l < Math.min(2, lines.size()); l++) {
				Widgets.text(this.fontRendererObj, lines.get(l), x + 40, y + 21 + l * 9, Theme.textFaded, a);
			}
			if (on) {
				PixelIcons.CHECK.drawCentered(x + w - 10, y + 10, 1.0F, Widgets.fade(Theme.accentLight, a));
			}
		}
	}

	private void drawLook(int mx, int my, float a) {
		title("Pick a look", this.bodyY + 2, a);
		Widgets.text(this.fontRendererObj, "Changes right away. More in Aero Settings > Theme Maker.", this.cardX + 16,
				this.bodyY + 13, Theme.textFaded, a);
		String[] names = { "Dark", "Light" };
		for (int i = 0; i < 2; i++) {
			float x = lookX(i), y = this.bodyY + 24, w = lookW();
			boolean on = (i == 1) == Theme.lightMode, over = Widgets.inside(mx, my, x, y, w, 74);
			if (over) {
				Widgets.handCursor();
			}
			RenderUtil.roundedRect(x, y, w, 74, 8.0F, Widgets.fade(on ? Theme.accent : over ? 0xFF3A4658 : 0xFF29323F, a));
			// a tiny picture of a menu, in that look's real colors
			Theme.pause();
			int bg = i == 0 ? 0xFF151B24 : 0xFFE8EDF3, card = i == 0 ? 0xFF1F2733 : 0xFFFFFFFF, line = i == 0 ? 0xFF3A4658
					: 0xFFC9D2DD;
			RenderUtil.roundedRect(x + 2, y + 2, w - 4, 56, 6.0F, Widgets.fade(bg, a));
			RenderUtil.roundedRect(x + 8, y + 8, 22, 44, 4.0F, Widgets.fade(card, a));
			for (int r = 0; r < 4; r++) {
				RenderUtil.roundedRect(x + 11, y + 12 + r * 9, 16, 4, 2.0F, Widgets.fade(r == 0 ? Theme.accent : line, a));
			}
			for (int c = 0; c < 2; c++) {
				for (int r = 0; r < 2; r++) {
					float cx = x + 36 + c * ((w - 46) / 2.0F), cy = y + 8 + r * 23;
					RenderUtil.roundedRect(cx, cy, (w - 50) / 2.0F, 20, 4.0F, Widgets.fade(card, a));
					RenderUtil.roundedRect(cx + 4, cy + 13, 10, 4, 2.0F, Widgets.fade(r + c == 0 ? Theme.accent : line, a));
				}
			}
			Theme.resume();
			TextUtil.drawCentered(this.fontRendererObj, names[i], x + w / 2.0F, y + 62,
					Widgets.fade(on ? 0xFFFFFFFF : Theme.text, a));
		}
		Widgets.text(this.fontRendererObj, "Accent color", this.cardX + this.cardW / 2.0F
				- this.fontRendererObj.getStringWidth("Accent color") / 2.0F, this.bodyY + 104, Theme.textFaded, a);
		for (int i = 0; i < Theme.ACCENT_COLORS.length; i++) {
			float sx = swatchX(i), sy = this.bodyY + 124;
			if (Theme.accent == Theme.ACCENT_COLORS[i]) {
				RenderUtil.circle(sx, sy, 8.0F, Widgets.fade(0xFFFFFFFF, a));
			}
			Theme.pause();
			RenderUtil.circle(sx, sy, 6.0F, Widgets.fade(Theme.ACCENT_COLORS[i], a));
			Theme.resume();
		}
	}

	private void drawDone(float a) {
		float cx = this.cardX + this.cardW / 2.0F;
		AeroBranding.drawEmblem(this.mc, (int) cx - 16, (int) this.bodyY + 6, 32, a);
		GlStateManager.pushMatrix();
		GlStateManager.translate(cx, this.bodyY + 48, 0.0F);
		GlStateManager.scale(1.5F, 1.5F, 1.0F);
		String who = AeroAccount.isLoggedIn() ? ", " + AeroAccount.getUsername() : "";
		TextUtil.drawCentered(this.fontRendererObj, "You're all set" + who + "!", 0, 0, Widgets.fade(0xFFFFFFFF, a));
		GlStateManager.popMatrix();
		List<String> picks = new ArrayList<>();
		for (int i = 0; i < this.picked.length; i++) {
			if (this.picked[i]) {
				picks.add(PLAY_NAMES[i]);
			}
		}
		String[][] rows = {
				{ "Account", AeroAccount.isLoggedIn() ? AeroAccount.getUsername() : "Guest (log in later in Aero Settings)" },
				{ "You play", picks.isEmpty() ? "Nothing picked (that's fine)" : String.join(", ", picks) },
				{ "Look", (Theme.lightMode ? "Light" : "Dark") + ", " + accentName() } };
		float rw = Math.min(300, this.cardW - 40), rx = cx - rw / 2.0F, ry = this.bodyY + 70;
		for (int i = 0; i < rows.length; i++) {
			RenderUtil.roundedRect(rx, ry + i * 20, rw, 17, 6.0F, Widgets.fade(0xFF141B25, a));
			PixelIcons.CHECK.draw(rx + 6, ry + i * 20 + 5, 1.0F, Widgets.fade(Theme.accentLight, a));
			Widgets.text(this.fontRendererObj, rows[i][0], rx + 18, ry + i * 20 + 5, Theme.textFaded, a);
			Widgets.textRight(this.fontRendererObj, TextUtil.trim(this.fontRendererObj, rows[i][1], (int) rw - 90),
					rx + rw - 8, ry + i * 20 + 5, Theme.text, a);
		}
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, "In game, press Right Shift to open the Aero menu.", cx,
				ry + 66, (int) this.cardW - 32, Widgets.fade(Theme.accentLight, a));
	}

	private static String accentName() {
		int i = Theme.accentPresetIndex();
		return i >= 0 && i < Theme.ACCENT_NAMES.length ? Theme.ACCENT_NAMES[i] + " accent" : "your own accent";
	}
}
