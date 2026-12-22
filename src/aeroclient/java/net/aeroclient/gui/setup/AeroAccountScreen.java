package net.aeroclient.gui.setup;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import net.aeroclient.account.AeroAccount;
import net.aeroclient.account.AeroHttp;
import net.aeroclient.gui.AeroBranding;
import net.aeroclient.gui.AeroPanel;
import net.aeroclient.gui.clickgui.PixelIcons;
import net.aeroclient.gui.clickgui.Widgets;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.toast.Toasts;
import net.aeroclient.util.RenderUtil;
import net.lax1dude.eaglercraft.Keyboard;
import net.minecraft.client.gui.GuiScreen;

/**
 * Your Aero account, from Aero Settings: who you're logged in as, change your
 * password, log out, or delete the account for good. Not logged in? It opens
 * the account part of the setup screen instead.
 */
public class AeroAccountScreen extends GuiScreen {

	private enum Mode {
		MAIN, PASSWORD, DELETE
	}

	private final GuiScreen parent;
	private final Animation.Fader appear = new Animation.Fader(250.0F);
	private Mode mode = Mode.MAIN;
	private String error = "";
	private float cardX, cardY, cardW, cardH;
	private SetupWidgets.Field oldPw, newPw, confirmPw, deletePw;
	private final List<SetupWidgets.Button> buttons = new ArrayList<>();

	public AeroAccountScreen(GuiScreen parent) {
		this.parent = parent;
	}

	/** The right screen for the account button: manage when logged in, else make one / log in. */
	public static GuiScreen open(GuiScreen parent) {
		return new AeroLoginScreen(parent, AeroAccount.getUsername().isEmpty()); // your account, or log in / sign up
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	public void initGui() {
		Keyboard.enableRepeatEvents(true);
		// the new account screen does it all now (log in, sign up, password, log out, delete)
		this.mc.displayGuiScreen(new AeroLoginScreen(this.parent, AeroAccount.getUsername().isEmpty()));
		if (this.mc.currentScreen != this) {
			return;
		}
		this.cardW = Math.min(320, this.width - 16);
		this.cardH = Math.min(this.mode == Mode.MAIN ? 150 : 196, this.height - 12);
		this.cardX = Math.round((this.width - this.cardW) / 2.0F);
		this.cardY = Math.round((this.height - this.cardH) / 2.0F);
		if (this.oldPw == null) {
			this.oldPw = new SetupWidgets.Field(this.fontRendererObj, "Current password", "", 128, true);
			this.newPw = new SetupWidgets.Field(this.fontRendererObj, "New password", "At least 8 characters", 128, true);
			this.confirmPw = new SetupWidgets.Field(this.fontRendererObj, "New password again", "", 128, true);
			this.deletePw = new SetupWidgets.Field(this.fontRendererObj, "Your password", "To make sure it's you", 128,
					true);
		}
		layout();
	}

	private void layout() {
		this.buttons.clear();
		float left = this.cardX + 16, w = this.cardW - 32, foot = this.cardY + this.cardH - 30;
		if (this.mode == Mode.MAIN) {
			float bw = (w - 8) / 3.0F, by = this.cardY + 82;
			this.buttons.add(new SetupWidgets.Button("Password", false, () -> setMode(Mode.PASSWORD)).at(left, by, bw));
			this.buttons.add(new SetupWidgets.Button("Log out", false, () -> {
				AeroAccount.logOut();
				Toasts.info("Logged out", "Friends and chat are off until you log in again.");
				this.mc.displayGuiScreen(this.parent);
			}).at(left + bw + 4, by, bw));
			SetupWidgets.Button delete = new SetupWidgets.Button("Delete...", false, () -> setMode(Mode.DELETE)).at(left
					+ (bw + 4) * 2, by, bw);
			this.buttons.add(delete);
			this.buttons.add(new SetupWidgets.Button("Done", true, () -> this.mc.displayGuiScreen(this.parent)).at(
					this.cardX + this.cardW - 16 - 90, foot, 90));
		} else if (this.mode == Mode.PASSWORD) {
			this.oldPw.at(left, this.cardY + 40, w);
			this.newPw.at(left, this.cardY + 74, w);
			this.confirmPw.at(left, this.cardY + 108, w);
			this.oldPw.box.setFocused(true);
			this.buttons.add(new SetupWidgets.Button("Back", false, () -> setMode(Mode.MAIN)).at(left, foot, 74));
			this.buttons.add(new SetupWidgets.Button("Change", true, this::changePassword).at(this.cardX + this.cardW - 16
					- 90, foot, 90));
		} else {
			this.deletePw.at(left, this.cardY + 96, w);
			this.deletePw.box.setFocused(true);
			this.buttons.add(new SetupWidgets.Button("Back", false, () -> setMode(Mode.MAIN)).at(left, foot, 74));
			SetupWidgets.Button go = new SetupWidgets.Button("Delete for good", true, this::delete).at(this.cardX
					+ this.cardW - 16 - 120, foot, 120);
			go.danger = true;
			this.buttons.add(go);
		}
	}

	private void setMode(Mode m) {
		this.mode = m;
		this.error = "";
		this.oldPw.box.setText("");
		this.newPw.box.setText("");
		this.confirmPw.box.setText("");
		this.deletePw.box.setText("");
		initGui();
	}

	private void changePassword() {
		if (AeroHttp.busy()) {
			return;
		}
		if (!this.newPw.text().equals(this.confirmPw.text())) {
			this.error = "The two new passwords don't match.";
			return;
		}
		AeroAccount.changePassword(this.oldPw.text(), this.newPw.text(), (ok, message, json) -> {
			if (ok) {
				Toasts.success("Password changed", "Other devices will need to log in again.");
				setMode(Mode.MAIN);
			} else if (!AeroAccount.isLoggedIn()) {
				this.mc.displayGuiScreen(this.parent);
			} else {
				this.error = message;
			}
		});
	}

	private void delete() {
		if (AeroHttp.busy()) {
			return;
		}
		AeroAccount.deleteAccount(this.deletePw.text(), (ok, message, json) -> {
			if (ok) {
				Toasts.info("Account deleted", "Your Aero account and its logins are gone.");
				this.mc.displayGuiScreen(this.parent);
			} else {
				this.error = message;
			}
		});
	}

	private List<SetupWidgets.Field> fields() {
		List<SetupWidgets.Field> list = new ArrayList<>();
		if (this.mode == Mode.PASSWORD) {
			list.add(this.oldPw);
			list.add(this.newPw);
			list.add(this.confirmPw);
		} else if (this.mode == Mode.DELETE) {
			list.add(this.deletePw);
		}
		return list;
	}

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
		for (SetupWidgets.Field f : fields()) {
			f.click(mx, my, button);
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 1) {
			if (this.mode == Mode.MAIN) {
				this.mc.displayGuiScreen(this.parent);
			} else {
				setMode(Mode.MAIN);
			}
			return;
		}
		List<SetupWidgets.Field> list = fields();
		if (keyCode == 15 && !list.isEmpty()) {
			int at = -1;
			for (int i = 0; i < list.size(); i++) {
				if (list.get(i).box.isFocused()) {
					at = i;
				}
				list.get(i).box.setFocused(false);
			}
			list.get((at + 1) % list.size()).box.setFocused(true);
			return;
		}
		if ((keyCode == 28 || keyCode == 156) && this.mode != Mode.MAIN) {
			if (this.mode == Mode.PASSWORD) {
				changePassword();
			}
			return; // deleting needs a click, never just Enter
		}
		for (SetupWidgets.Field f : list) {
			if (f.box.isFocused() && f.box.textboxKeyTyped(typedChar, keyCode)) {
				this.error = "";
			}
		}
	}

	@Override
	public void updateScreen() {
		for (SetupWidgets.Field f : fields()) {
			f.box.updateCursorCounter();
		}
	}

	@Override
	public void onGuiClosed() {
		Keyboard.enableRepeatEvents(false);
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		AeroPanel.draw(this.cardX, this.cardY, this.cardW, this.cardH, a);
		AeroBranding.drawEmblem(this.mc, (int) this.cardX + 14, (int) this.cardY + 11, 14, a);
		Widgets.text(this.fontRendererObj, this.mode == Mode.PASSWORD ? "Change password" : this.mode == Mode.DELETE
				? "Delete your account" : "Aero Account", this.cardX + 33, this.cardY + 14, Theme.accentLight, a);
		float left = this.cardX + 16, w = this.cardW - 32;
		if (this.mode == Mode.MAIN) {
			RenderUtil.roundedRect(left, this.cardY + 36, w, 38, 8.0F, Widgets.fade(0xFF141B25, a));
			PixelIcons.PROFILE.draw(left + 12, this.cardY + 51, 1.0F, Widgets.fade(Theme.accentLight, a));
			Widgets.text(this.fontRendererObj, AeroAccount.getUsername(), left + 28, this.cardY + 45, 0xFFFFFFFF, a);
			Widgets.text(this.fontRendererObj, "Logged in", left + 28, this.cardY + 56, Theme.textFaded, a);
		} else if (this.mode == Mode.PASSWORD) {
			for (SetupWidgets.Field f : fields()) {
				f.draw(this.fontRendererObj, mouseX, mouseY, a);
			}
		} else {
			List<String> lines = this.fontRendererObj.listFormattedStringToWidth("This deletes your Aero account for good: "
					+ "your username, friends and chats. It can't be undone. Your game settings stay on this computer.",
					(int) w);
			for (int i = 0; i < lines.size(); i++) {
				Widgets.text(this.fontRendererObj, lines.get(i), left, this.cardY + 40 + i * 10, 0xFFFCA5A5, a);
			}
			this.deletePw.draw(this.fontRendererObj, mouseX, mouseY, a);
		}
		if (!this.error.isEmpty()) {
			List<String> lines = this.fontRendererObj.listFormattedStringToWidth(this.error, (int) w - 110);
			for (int i = 0; i < Math.min(2, lines.size()); i++) {
				Widgets.text(this.fontRendererObj, lines.get(i), left + (this.mode == Mode.MAIN ? 0 : 82), this.cardY
						+ this.cardH - 26 + i * 10, 0xFFF87171, a);
			}
		}
		for (SetupWidgets.Button b : this.buttons) {
			b.draw(this.fontRendererObj, mouseX, mouseY, a);
		}
	}
}
