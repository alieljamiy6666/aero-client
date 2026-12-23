package net.aeroclient.gui.setup;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

import net.aeroclient.account.AeroAccount;
import net.aeroclient.account.AeroHttp;
import net.aeroclient.account.AeroServer;
import net.aeroclient.gui.AeroBranding;
import net.aeroclient.gui.clickgui.PixelIcons;
import net.aeroclient.gui.clickgui.Widgets;
import net.aeroclient.gui.lobby.LobbyScene;
import net.aeroclient.theme.Theme;
import net.aeroclient.toast.Toasts;
import net.aeroclient.util.RenderUtil;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.Keyboard;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.profile.EaglerProfile;
import net.lax1dude.eaglercraft.profile.SkinModel;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;

/**
 * Log in / sign up, the new way: you stand in the 3D lobby on the left (and
 * look at the mouse), and a glass card slides in on the right with Log in |
 * Sign up tabs (the highlight slides between them), boxes with icons, show /
 * hide password, a password strength bar, and a shake when something's wrong.
 * When it works: a burst of confetti, you hop and spin, and (for a new
 * account) your friend code and recovery code.
 */
public class AeroLoginScreen extends GuiScreen {

	private enum Mode {
		LOGIN, SIGNUP, FORGOT, CODE, WELCOME, MANAGE, PASSWORD, DELETE
	}

	private static final int RED = 0xFFF87171, GREEN = 0xFF4ADE80;
	private static final String[] STRENGTH = { "Too short", "Weak", "Okay", "Good", "Strong" };
	private static final int[] STRENGTH_COLOR = { 0xFFEF4444, 0xFFF97316, 0xFFFACC15, 0xFFA3E635, 0xFF22C55E };

	private final GuiScreen parent;
	private Mode mode;
	private final long opened = now();
	private long modeAt = now(), errorAt = 0, successAt = 0;
	private String error = "";
	/** How many lines the error takes (long ones, like "can't reach the relays", wrap instead of being cut off). */
	private int errorRows = 1;
	private boolean busy = false;
	/** Can this computer reach the Aero network's relays? -1 = still checking (built-in network only). */
	private int netReach = -1, netAll = 5;
	private long netSince = 0, netNext = 0;
	private boolean netAsking = false;
	private String recoveryCode = "", friendCode = "", copied = "";
	private long copiedAt = 0;
	private boolean saved = false, useName = true, askedCode = false;

	private Input name, password, confirm, recovery, newPassword, oldPassword, deletePassword;
	private final List<Input> inputs = new ArrayList<>();
	private final List<Object[]> hits = new ArrayList<>(); // { x, y, w, h, Runnable }
	private final List<float[]> confetti = new ArrayList<>(); // x, y, vx, vy, life, color, size
	private long lastFrame = now();

	// animated values
	private float tab = 0.0F; // 0 = Log in, 1 = Sign up (the sliding highlight)
	private float cardH = -1.0F; // follows the target height
	private float signUpRows = 0.0F; // 0..1: the "again" box and strength bar opening
	private float strengthShown = 0.0F;

	private float cardX, cardY, cardW;
	private LobbyScene.Spot you;
	/** Set when the first-start setup opened this: what to do after, as a guest, or going back. */
	private Runnable onDone, onGuest, onBack;

	/** Logged in: your account (change password, log out, delete). Not: log in, or sign up if {@code signUp}. */
	public AeroLoginScreen(GuiScreen parent, boolean signUp) {
		this.parent = parent;
		this.mode = AeroAccount.isLoggedIn() ? Mode.MANAGE : signUp ? Mode.SIGNUP : Mode.LOGIN;
		this.tab = signUp ? 1.0F : 0.0F;
		this.signUpRows = this.tab;
	}

	/** Used by the first-start setup: it carries on after (or as a guest), or goes back to Welcome. */
	public AeroLoginScreen setup(Runnable done, Runnable guest, Runnable back) {
		this.onDone = done;
		this.onGuest = guest;
		this.onBack = back;
		return this;
	}

	private void close() {
		if (this.onBack != null && !AeroAccount.isLoggedIn()) {
			this.onBack.run();
		} else {
			this.mc.displayGuiScreen(this.parent);
		}
	}

	private static long now() {
		return EagRuntime.steadyTimeMillis();
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	// ---------------- set up ----------------

	@Override
	public void initGui() {
		Keyboard.enableRepeatEvents(true);
		if (this.name == null) {
			this.name = new Input(PixelIcons.PROFILE, "Username", 16, false);
			this.password = new Input(PixelIcons.LOCK, "Password", 128, true);
			this.confirm = new Input(PixelIcons.LOCK, "Password again", 128, true);
			this.recovery = new Input(PixelIcons.KEY, "Recovery code", 20, false);
			this.newPassword = new Input(PixelIcons.LOCK, "New password", 128, true);
			this.oldPassword = new Input(PixelIcons.LOCK, "Current password", 128, true);
			this.deletePassword = new Input(PixelIcons.LOCK, "Your password", 128, true);
			String n = AeroAccount.getUsername();
			if (n.isEmpty()) {
				n = EaglerProfile.getName();
			}
			if (n != null && n.matches("[A-Za-z0-9_]{3,16}") && !n.startsWith("Player")) {
				this.name.setText(n);
			}
			this.name.box.setFocused(this.name.text().isEmpty());
			this.password.box.setFocused(!this.name.text().isEmpty());
		}
		if (AeroServer.builtIn() && !AeroAccount.isLoggedIn()) {
			AeroHttp.request("/api/warm", new JSONObject(), "", (status, r) -> {
			});
		}
		this.cardW = Math.max(200, Math.min(250, this.width * 0.42F));
		boolean narrow = this.width < 430;
		this.cardX = narrow ? (this.width - this.cardW) / 2.0F : this.width - this.cardW - Math.max(14, this.width * 0.07F);
		SkinModel model = EaglerProfile.getActiveSkinModel();
		this.you = new LobbyScene.Spot("you", EaglerProfile.getActiveSkinResourceLocation(), model == SkinModel.ALEX,
				EaglerProfile.getActiveCapeResourceLocation(), true);
		this.you.x = narrow ? 0.0F : -1.8F;
		this.you.z = 3.6F;
		if (AeroAccount.isLoggedIn() && this.friendCode.isEmpty() && !this.askedCode) {
			this.askedCode = true;
			AeroHttp.request("/api/me", null, AeroAccount.getToken(), (status, me) -> {
				if (status == 200) {
					this.friendCode = me.optString("code", "");
				}
			});
		}
	}

	@Override
	public void onGuiClosed() {
		Keyboard.enableRepeatEvents(false);
	}

	private void setMode(Mode m) {
		if (m == this.mode) {
			return;
		}
		this.mode = m;
		this.modeAt = now();
		this.error = "";
		for (Input i : this.inputs) {
			i.box.setFocused(false);
		}
		if (m == Mode.PASSWORD || m == Mode.DELETE) {
			this.oldPassword.setText("");
			this.newPassword.setText("");
			this.confirm.setText("");
			this.deletePassword.setText("");
		}
		Input first = m == Mode.FORGOT ? (this.name.text().isEmpty() ? this.name : this.recovery)
				: m == Mode.LOGIN || m == Mode.SIGNUP ? (this.name.text().isEmpty() ? this.name : this.password)
				: m == Mode.PASSWORD ? this.oldPassword : m == Mode.DELETE ? this.deletePassword : null;
		if (first != null) {
			first.box.setFocused(true);
		}
	}

	// ---------------- the boxes ----------------

	private final class Input {
		final PixelIcons.Icon icon;
		final String placeholder;
		final boolean secret;
		final int max;
		GuiTextField box;
		float x, y, w, alpha, focus;
		boolean shown;

		Input(PixelIcons.Icon icon, String placeholder, int max, boolean secret) {
			this.icon = icon;
			this.placeholder = placeholder;
			this.max = max;
			this.secret = secret;
			this.box = make(100, "", false);
		}

		private GuiTextField make(int bw, String text, boolean focused) {
			GuiTextField b = new GuiTextField(0, fontRendererObj, 0, 0, bw, 12);
			b.setEnableBackgroundDrawing(false);
			b.setMaxStringLength(this.max);
			b.aeroMasked = this.secret && !this.shown;
			b.setText(text);
			b.setFocused(focused);
			return b;
		}

		String text() {
			return this.box.getText();
		}

		void setText(String t) {
			this.box.setText(t);
		}

		/** Places it this frame (it moves with the card's animation). */
		void place(float x, float y, float w, float alpha) {
			this.x = x;
			this.y = y;
			this.w = w;
			this.alpha = alpha;
			int bw = (int) (w - 24 - (this.secret ? 16 : 14));
			if (this.box.getWidth() != bw) {
				this.box = make(bw, this.box.getText(), this.box.isFocused());
			}
			this.box.xPosition = Math.round(x + 22);
			this.box.yPosition = Math.round(y + 6);
			inputs.add(this);
		}

		void draw(int mx, int my, boolean good, boolean showGood) {
			float a = this.alpha;
			if (a <= 0.02F) {
				return;
			}
			boolean on = this.box.isFocused();
			this.focus += ((on ? 1.0F : 0.0F) - this.focus) * 0.25F;
			boolean over = Widgets.inside(mx, my, this.x, this.y, this.w, 20);
			if (over) {
				Widgets.textCursor();
			}
			if (this.focus > 0.03F) {
				RenderUtil.glow(this.x, this.y, this.w, 20, 7, 5, Theme.withAlpha(Theme.accent, 0.35F * this.focus * a));
			}
			int edge = Theme.mix(over ? 0xFF3A4658 : 0xFF263142, Theme.accent, this.focus);
			RenderUtil.roundedRect(this.x, this.y, this.w, 20, 7, Theme.withAlpha(edge, a));
			RenderUtil.roundedRect(this.x + 1, this.y + 1, this.w - 2, 18, 6, Theme.withAlpha(0xFF0C1118, 0.92F * a));
			this.icon.drawCentered(this.x + 11, this.y + 10, 1.0F,
					Theme.withAlpha(Theme.mix(0xFF64748B, Theme.accentLight, this.focus), a));
			if (this.text().isEmpty()) { // the hint stays (dimmer) while you type into an empty box
				Widgets.text(fontRendererObj, this.placeholder, this.x + 22 + (on ? 7 : 0), this.y + 6, on ? 0xFF3F4A5A : 0xFF5B6575, a);
			}
			this.box.setTextColor(Theme.withAlpha(0xFFF1F5F9, a));
			this.box.drawTextBox();
			float right = this.x + this.w - 4;
			if (this.secret && this != confirm) {
				// show / hide the password
				float ex = right - 14;
				boolean eo = Widgets.inside(mx, my, ex, this.y + 3, 14, 14);
				if (eo) {
					RenderUtil.roundedRect(ex, this.y + 3, 14, 14, 5, Theme.withAlpha(0xFF1E293B, a));
					Widgets.handCursor();
				}
				(this.shown ? PixelIcons.EYE : PixelIcons.EYE_OFF).drawCentered(ex + 7, this.y + 10, 1.0F,
						Theme.withAlpha(eo ? 0xFFE2E8F0 : 0xFF7C8796, a));
				hits.add(new Object[] { ex, this.y + 3, 14.0F, 14.0F, (Runnable) () -> {
					this.shown = !this.shown;
					this.box.aeroMasked = !this.shown;
					if (this == password) {
						confirm.shown = this.shown;
						confirm.box.aeroMasked = !this.shown;
					}
				} });
				right = ex - 2;
			}
			if (showGood) {
				PixelIcons.Icon ic = good ? PixelIcons.CHECK : PixelIcons.CLOSE;
				ic.drawCentered(right - 6, this.y + 10, 1.0F, Theme.withAlpha(good ? GREEN : RED, a));
			}
		}

		boolean click(int mx, int my) {
			boolean in = this.alpha > 0.5F && Widgets.inside(mx, my, this.x, this.y, this.w, 20);
			this.box.setFocused(in);
			if (in) {
				this.box.mouseClicked(mx, my, 0);
			}
			return in;
		}
	}

	// ---------------- checks ----------------

	private static boolean goodName(String n) {
		return n.matches("[A-Za-z0-9_]{3,16}");
	}

	/** 0 (too short) to 4 (strong). */
	private static int strength(String pw) {
		if (pw.length() < 8) {
			return 0;
		}
		if (pw.matches("(.)\\1+") || pw.toLowerCase().startsWith("password") || pw.startsWith("12345678")
				|| pw.toLowerCase().startsWith("qwerty")) {
			return 1;
		}
		int kinds = 0;
		kinds += pw.matches(".*[a-z].*") ? 1 : 0;
		kinds += pw.matches(".*[A-Z].*") ? 1 : 0;
		kinds += pw.matches(".*[0-9].*") ? 1 : 0;
		kinds += pw.matches(".*[^A-Za-z0-9].*") ? 1 : 0;
		int s = 1 + (pw.length() >= 12 ? 1 : 0) + (kinds >= 2 ? 1 : 0) + (kinds >= 3 || pw.length() >= 16 ? 1 : 0);
		return Math.min(4, s);
	}

	private void fail(String why) {
		this.error = why;
		this.errorAt = now();
		this.busy = false;
	}

	// ---------------- doing it ----------------

	private void submit() {
		if (this.busy) {
			return;
		}
		String n = this.name.text().trim();
		if (this.mode == Mode.LOGIN || this.mode == Mode.SIGNUP || this.mode == Mode.FORGOT) {
			if (!goodName(n)) {
				fail("Usernames are 3-16 letters, numbers or _.");
				this.name.box.setFocused(true);
				return;
			}
		}
		if (!AeroServer.isSetUp()) {
			fail("Aero accounts work in the browser version of Aero Client.");
			return;
		}
		if (this.mode == Mode.SIGNUP) {
			String p = this.password.text();
			if (p.length() < 8) {
				fail("Passwords need at least 8 characters.");
				return;
			}
			if (strength(p) <= 1) {
				fail("That password is too easy to guess. Try another.");
				return;
			}
			if (!p.equals(this.confirm.text())) {
				fail("The two passwords don't match.");
				return;
			}
			this.busy = true;
			this.error = "";
			AeroAccount.signUp(n, p, (ok, msg, json) -> {
				this.busy = false;
				if (!ok) {
					fail(msg);
					return;
				}
				succeed(json, Mode.CODE);
			});
		} else if (this.mode == Mode.LOGIN) {
			if (this.password.text().isEmpty()) {
				fail("Type your password.");
				return;
			}
			this.busy = true;
			this.error = "";
			AeroAccount.logIn(n, this.password.text(), (ok, msg, json) -> {
				this.busy = false;
				if (!ok) {
					fail(msg);
					return;
				}
				succeed(json, Mode.WELCOME);
			});
		} else if (this.mode == Mode.FORGOT) {
			if (this.recovery.text().trim().isEmpty()) {
				fail("Type the recovery code you saved.");
				return;
			}
			if (this.newPassword.text().length() < 8) {
				fail("Passwords need at least 8 characters.");
				return;
			}
			this.busy = true;
			this.error = "";
			AeroAccount.recover(n, this.recovery.text().trim(), this.newPassword.text(), (ok, msg, json) -> {
				this.busy = false;
				if (!ok) {
					fail(msg);
					return;
				}
				succeed(json, Mode.CODE);
			});
		} else if (this.mode == Mode.MANAGE) {
			this.mc.displayGuiScreen(this.parent);
		} else if (this.mode == Mode.PASSWORD) {
			String np = this.newPassword.text();
			if (this.oldPassword.text().isEmpty()) {
				fail("Type your current password.");
				return;
			}
			if (np.length() < 8) {
				fail("Passwords need at least 8 characters.");
				return;
			}
			if (strength(np) <= 1) {
				fail("That password is too easy to guess. Try another.");
				return;
			}
			if (!np.equals(this.confirm.text())) {
				fail("The two new passwords don't match.");
				return;
			}
			this.busy = true;
			this.error = "";
			AeroAccount.changePassword(this.oldPassword.text(), np, (ok, msg, json) -> {
				this.busy = false;
				if (ok) {
					Toasts.success("Password changed", AeroServer.builtIn() ? "Use your new password next time you log in."
							: "Other devices will need to log in again.");
					setMode(Mode.MANAGE);
				} else if (!AeroAccount.isLoggedIn()) {
					this.mc.displayGuiScreen(this.parent);
				} else {
					fail(msg);
				}
			});
		} else if (this.mode == Mode.DELETE) {
			if (this.deletePassword.text().isEmpty()) {
				fail("Type your password first.");
				return;
			}
			this.busy = true;
			this.error = "";
			AeroAccount.deleteAccount(this.deletePassword.text(), (ok, msg, json) -> {
				this.busy = false;
				if (ok) {
					Toasts.info("Account deleted", "Your Aero account is gone.");
					this.mc.displayGuiScreen(this.parent);
				} else {
					fail(msg);
				}
			});
		} else if (this.mode == Mode.CODE) {
			if (!this.saved) {
				fail("Tick \"I saved it\" first: it's the only way back in.");
				return;
			}
			finish();
		} else {
			finish();
		}
	}

	private void succeed(JSONObject json, Mode next) {
		this.password.setText("");
		this.confirm.setText("");
		this.newPassword.setText("");
		this.recovery.setText("");
		this.recoveryCode = json.optString("recoveryCode", "");
		this.friendCode = json.optString("code", "");
		this.useName = !AeroAccount.getUsername().equals(EaglerProfile.getName());
		this.successAt = now();
		setMode(next);
		burst(this.cardX + this.cardW / 2.0F, this.cardY + 34);
		if (this.friendCode.isEmpty()) {
			AeroHttp.request("/api/me", null, AeroAccount.getToken(), (status, me) -> {
				if (status == 200) {
					this.friendCode = me.optString("code", "");
				}
			});
		}
	}

	private void finish() {
		if (this.useName && !AeroAccount.getUsername().isEmpty()) {
			EaglerProfile.setName(AeroAccount.getUsername());
		}
		Toasts.success("Logged in", "Hi " + AeroAccount.getUsername() + "! Friends, chat and the party are on.");
		if (this.onDone != null) {
			this.onDone.run();
		} else {
			this.mc.displayGuiScreen(this.parent);
		}
	}

	private void copy(String what, String text) {
		GuiScreen.setClipboardString(text);
		this.copied = what;
		this.copiedAt = now();
	}

	// ---------------- confetti ----------------

	private void burst(float x, float y) {
		int[] colors = { Theme.accent, Theme.accentLight, 0xFFFFFFFF, 0xFFFACC15, 0xFF4ADE80, 0xFFF472B6 };
		java.util.Random r = new java.util.Random();
		for (int i = 0; i < 70; i++) {
			double ang = r.nextDouble() * Math.PI * 2;
			float sp = 60 + r.nextFloat() * 170;
			this.confetti.add(new float[] { x, y, (float) Math.cos(ang) * sp, (float) Math.sin(ang) * sp - 90, 1.0F,
					colors[r.nextInt(colors.length)], 1.5F + r.nextFloat() * 2.0F });
		}
	}

	private void drawConfetti(float dt) {
		for (int i = this.confetti.size() - 1; i >= 0; i--) {
			float[] p = this.confetti.get(i);
			p[3] += 260 * dt;
			p[2] *= 1.0F - 1.2F * dt;
			p[0] += p[2] * dt;
			p[1] += p[3] * dt;
			p[4] -= dt * 0.7F;
			if (p[4] <= 0 || p[1] > this.height + 10) {
				this.confetti.remove(i);
				continue;
			}
			float s = p[6];
			RenderUtil.rect(p[0], p[1], p[0] + s, p[1] + s, Theme.withAlpha((int) p[5], Math.min(1.0F, p[4] * 1.5F)));
		}
	}

	// ---------------- drawing ----------------

	private static float easeOut(float t) {
		t = Math.max(0, Math.min(1, t));
		return 1 - (1 - t) * (1 - t) * (1 - t);
	}

	private static float easeBack(float t) {
		t = Math.max(0, Math.min(1, t));
		float c = 1.70158F;
		return 1 + (c + 1) * (float) Math.pow(t - 1, 3) + c * (float) Math.pow(t - 1, 2);
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		long t = now();
		float dt = Math.min(0.05F, (t - this.lastFrame) / 1000.0F);
		this.lastFrame = t;
		float intro = (t - this.opened) / 1000.0F;
		this.hits.clear();
		this.inputs.clear();
		FontRenderer f = this.fontRendererObj;

		// ---- the world behind, with you in it ----
		float sinceWin = this.successAt == 0 ? 99 : (t - this.successAt) / 1000.0F;
		this.you.lift = sinceWin < 0.6F ? (float) Math.sin(sinceWin / 0.6F * Math.PI) * 0.55F : 0.0F;
		this.you.spin = sinceWin < 0.9F ? easeOut(sinceWin / 0.9F) * 360.0F : 0.0F;
		boolean world = LobbyScene.get().ready();
		if (world) {
			List<LobbyScene.Spot> one = new ArrayList<>();
			one.add(this.you);
			float lx = (mouseX - this.width * 0.3F) / (this.width * 0.5F), ly = (mouseY - this.height * 0.45F) / this.height;
			LobbyScene.get().draw(this.width, this.height, one, Math.max(-1, Math.min(1, lx)), Math.max(-1, Math.min(1, ly)));
		} else {
			RenderUtil.gradientV(0, 0, this.width, this.height, 0xFF101826, 0xFF070A10);
		}
		Theme.pause();
		// darker on the right, behind the card, and a soft vignette
		RenderUtil.rect(0, 0, this.width, this.height, 0x30060910);
		RenderUtil.gradientH(this.width * 0.35F, 0, this.width, this.height, 0x00060910, 0xB8060910);
		RenderUtil.gradientV(0, this.height * 0.7F, this.width, this.height, 0x00060910, 0x90060910);
		// the logo at the top left
		GlStateManager.pushMatrix();
		GlStateManager.translate(10.0F, 8.0F, 0.0F);
		float k = 16.0F / AeroBranding.LOGO_H;
		GlStateManager.scale(k, k, 1.0F);
		AeroBranding.drawLogo(this.mc, 0, 0, 1, false);
		GlStateManager.popMatrix();
		GlStateManager.enableBlend();

		// your name tag over your head, like in the lobby: it changes as you type
		if (world && this.you.visible) {
			boolean in = AeroAccount.isLoggedIn() && this.mode != Mode.LOGIN && this.mode != Mode.SIGNUP && this.mode != Mode.FORGOT;
			String tag = in ? AeroAccount.getUsername() : this.name.text().trim();
			if (tag.isEmpty()) {
				tag = "You";
			}
			String code = in ? codePart(this.friendCode) : "";
			float tw = f.getStringWidth(tag) + (code.isEmpty() ? 0 : f.getStringWidth(code) + 2) + 10;
			float tx = this.you.tagX - tw / 2.0F, ty = this.you.tagY - 16 - this.you.lift * 20;
			float ta = easeOut(intro / 0.6F);
			RenderUtil.roundedRect(tx, ty, tw, 12, 6, Theme.withAlpha(0xFF0B1018, 0.8F * ta));
			RenderUtil.roundedOutline(tx, ty, tw, 12, 6, 1.0F, Theme.withAlpha(Theme.accent, 0.8F * ta));
			Widgets.text(f, tag, tx + 5, ty + 2, 0xFFFFFFFF, ta);
			if (!code.isEmpty()) {
				Widgets.text(f, code, tx + 5 + f.getStringWidth(tag) + 2, ty + 2, Theme.accentLight, ta);
			}
		}

		// ---- the card ----
		float a = easeOut(intro / 0.45F);
		float slide = (1 - easeBack(intro / 0.6F)) * 60;
		float shake = 0;
		float se = (t - this.errorAt) / 1000.0F;
		if (se < 0.5F) {
			shake = (float) (Math.sin(se * 55) * Math.exp(-se * 7) * 7);
		}
		this.tab += ((this.mode == Mode.SIGNUP ? 1.0F : 0.0F) - this.tab) * Math.min(1, dt * 14);
		this.signUpRows += ((this.mode == Mode.SIGNUP ? 1.0F : 0.0F) - this.signUpRows) * Math.min(1, dt * 12);
		float cx = this.cardX + slide + shake;
		float target = targetHeight();
		if (this.cardH < 0) {
			this.cardH = target;
		}
		this.cardH += (target - this.cardH) * Math.min(1, dt * 12);
		this.cardY = Math.max(6, (this.height - this.cardH) / 2.0F);
		Widgets.panel(cx, this.cardY, this.cardW, this.cardH, 14.0F, 0xFF2B3646, 0xF0151C26, 0xF00C1118, 22.0F,
				Theme.withAlpha(Theme.accent, 0.22F), a);
		// a thin shining line along the top
		float shine = (float) ((t % 3200L) / 3200.0);
		RenderUtil.gradientH(cx + 14, this.cardY + 1, cx + this.cardW - 14, this.cardY + 2, Theme.withAlpha(Theme.accent, 0.0F),
				Theme.withAlpha(Theme.accentLight, 0.9F * a));
		RenderUtil.rect(cx + 14 + (this.cardW - 40) * shine, this.cardY + 1, cx + 26 + (this.cardW - 40) * shine,
				this.cardY + 2, Theme.withAlpha(0xFFFFFFFF, 0.8F * a));

		float modeIn = easeOut((t - this.modeAt) / 350.0F);
		switch (this.mode) {
		case CODE:
		case WELCOME:
			drawDone(f, cx, mouseX, mouseY, a, modeIn, t);
			break;
		case MANAGE:
			drawManage(f, cx, mouseX, mouseY, a, modeIn, t);
			break;
		case PASSWORD:
		case DELETE:
			drawChange(f, cx, mouseX, mouseY, a, modeIn, t);
			break;
		default:
			drawForm(f, cx, mouseX, mouseY, a, t, intro);
			break;
		}
		drawConfetti(dt);

		// in the first-start setup: play as a guest instead
		boolean form = this.mode == Mode.LOGIN || this.mode == Mode.SIGNUP || this.mode == Mode.FORGOT;
		float under = this.cardY + this.cardH + 6;
		if (this.onGuest != null && form) {
			String g = "Play as a guest for now";
			float gw = f.getStringWidth(g) + 16;
			float gx = cx + (this.cardW - gw) / 2.0F;
			boolean go = Widgets.inside(mouseX, mouseY, gx, under, gw, 14);
			RenderUtil.roundedRect(gx, under, gw, 14, 7, Theme.withAlpha(go ? 0xCC1E293B : 0x99111822, a));
			Widgets.textCentered(f, g, gx + gw / 2.0F, under + 3, go ? 0xFFFFFFFF : 0xFFB6C2D1, a);
			if (go) {
				Widgets.handCursor();
			}
			this.hits.add(new Object[] { gx, under, gw, 14.0F, this.onGuest });
			under += 18;
		}
		// can we reach the Aero network? (green: yes, yellow: still trying, red: this network may block it)
		if (form && AeroServer.builtIn() && this.netSince > 0 && under + 10 < this.height) {
			boolean blocked = this.netReach <= 0 && now() - this.netSince > 9000L;
			String ns = this.netReach > 0 ? "Connected to the Aero network (" + this.netReach + " of " + this.netAll + " relays)"
					: blocked ? "Can't reach the Aero network. This network may block it." : "Connecting to the Aero network...";
			int nc = this.netReach > 0 ? 0xFF4ADE80 : blocked ? RED : 0xFFFBBF24;
			float nw = f.getStringWidth(ns) * 0.75F + 10;
			float nx = cx + (this.cardW - nw) / 2.0F;
			float pulse = this.netReach > 0 || blocked ? 1.0F : 0.55F + 0.45F * (float) Math.abs(Math.sin(now() / 300.0));
			RenderUtil.roundedRect(nx, under + 2, 5, 5, 2.5F, Theme.withAlpha(nc, a * pulse));
			GlStateManager.pushMatrix();
			GlStateManager.translate(nx + 9, under + 1, 0);
			GlStateManager.scale(0.75F, 0.75F, 1);
			Widgets.text(f, ns, 0, 0, blocked ? RED : 0xFFB6C2D1, a);
			GlStateManager.popMatrix();
			under += 11;
		}
		// how your password is kept, under the card
		if ((form || this.mode == Mode.PASSWORD) && under + 10 < this.height) {
			String note = AeroServer.builtIn() ? "Your password never leaves this computer." : "Your password is sent safely and never shown.";
			float nw = f.getStringWidth(note) * 0.75F + 12;
			float nx = cx + (this.cardW - nw) / 2.0F, ny = under;
			PixelIcons.LOCK.draw(nx, ny + 1, 0.75F, Theme.withAlpha(0xFF8B949E, a));
			GlStateManager.pushMatrix();
			GlStateManager.translate(nx + 10, ny + 1, 0);
			GlStateManager.scale(0.75F, 0.75F, 1);
			Widgets.text(f, note, 0, 0, 0xFF8B949E, a);
			GlStateManager.popMatrix();
		}
		// close
		float bx = this.width - 22, by = 8;
		boolean bo = Widgets.inside(mouseX, mouseY, bx, by, 14, 14);
		if (bo) {
			RenderUtil.roundedRect(bx, by, 14, 14, 5, 0x66FFFFFF & 0x33FFFFFF);
			Widgets.handCursor();
		}
		PixelIcons.CLOSE.drawCentered(bx + 7, by + 7, 1.0F, bo ? 0xFFFFFFFF : 0xFFB6C2D1);
		this.hits.add(new Object[] { bx, by, 14.0F, 14.0F, (Runnable) this::close });
		// coming in from black
		if (intro < 0.5F) {
			RenderUtil.rect(0, 0, this.width, this.height, Theme.withAlpha(0xFF000000, 1 - easeOut(intro / 0.5F)));
		}
		Theme.resume();
	}

	/** How tall the card wants to be for what's on it. */
	private float targetHeight() {
		switch (this.mode) {
		case CODE:
			return Math.min(this.height - 12, this.recoveryCode.isEmpty() ? 150 : 204);
		case WELCOME:
			return 140;
		case MANAGE:
			return this.friendCode.isEmpty() ? 164 : 206;
		case PASSWORD:
			return 188 + extraErrorHeight();
		case DELETE:
			return 156 + extraErrorHeight();
		case FORGOT:
			return (compact() ? 176 : 196) + extraErrorHeight();
		default:
			return (compact() ? 160 : 178) + this.signUpRows * 38 + extraErrorHeight();
		}
	}

	private float extraErrorHeight() {
		return this.error.isEmpty() ? 0 : (this.errorRows - 1) * 10;
	}

	/** Draws what went wrong, wrapped onto up to 4 lines; returns how far down it went. */
	private float drawError(FontRenderer f, float left, float y, float w, float a, long t) {
		float ea = this.error.isEmpty() ? 0 : easeOut((t - this.errorAt) / 200.0F) * a;
		List<String> lines = this.error.isEmpty() ? new ArrayList<String>()
				: f.listFormattedStringToWidth(this.error, (int) w - 12);
		if (lines.size() > 4) {
			lines = new ArrayList<>(lines.subList(0, 4));
			lines.set(3, net.aeroclient.util.TextUtil.trim(f, lines.get(3) + "...", (int) w - 12));
		}
		this.errorRows = Math.max(1, lines.size());
		if (ea > 0.02F) {
			PixelIcons.INFO.draw(left, y + 1, 1.0F, Theme.withAlpha(RED, ea));
			for (int i = 0; i < lines.size(); i++) {
				Widgets.text(f, lines.get(i), left + 10, y + i * 10, RED, ea);
			}
		}
		return y + 12 + (this.error.isEmpty() ? 0 : (this.errorRows - 1) * 10);
	}

	private boolean compact() {
		return this.height < 250;
	}

	private void drawForm(FontRenderer f, float cx, int mx, int my, float a, long t, float intro) {
		boolean forgot = this.mode == Mode.FORGOT;
		float pad = 14, left = cx + pad, w = this.cardW - pad * 2;
		float y = this.cardY + 12;
		// title
		AeroBranding.drawEmblem(this.mc, (int) left, (int) y, 14, a);
		String title = forgot ? "Forgot your password?" : this.mode == Mode.SIGNUP ? "Join Aero" : "Welcome back";
		GlStateManager.pushMatrix();
		GlStateManager.translate(left + 19, y + 2, 0);
		GlStateManager.scale(1.25F, 1.25F, 1);
		Widgets.text(f, title, 0, 0, 0xFFFFFFFF, a);
		GlStateManager.popMatrix();
		y += 18;
		if (!compact()) {
			String sub = forgot ? "Use the recovery code you saved." : this.mode == Mode.SIGNUP
					? "Chat, call and party with friends. No email." : "Log in to see your friends and party.";
			Widgets.text(f, sub, left, y, Theme.textFaded, a);
			y += 14;
		} else {
			y += 2;
		}
		float row = 0;
		if (!forgot) {
			// Log in | Sign up, with the highlight sliding between them
			float tw = w / 2.0F, ra = fadeRow(intro, row++) * a;
			RenderUtil.roundedRect(left, y, w, 18, 9, Theme.withAlpha(0xFF0B1017, ra));
			float hx = left + 1 + this.tab * tw;
			RenderUtil.glow(hx, y + 1, tw - 2, 16, 8, 4, Theme.withAlpha(Theme.accent, 0.3F * ra));
			RenderUtil.roundedRectGradient(hx, y + 1, tw - 2, 16, 8, Theme.withAlpha(Theme.mix(Theme.accentLight, 0xFF000000, 0.15F), ra),
					Theme.withAlpha(Theme.mix(Theme.accent, 0xFF000000, 0.28F), ra));
			for (int i = 0; i < 2; i++) {
				String label = i == 0 ? "Log in" : "Sign up";
				float on = i == 0 ? 1 - this.tab : this.tab;
				float lx = left + i * tw;
				Widgets.textCentered(f, label, lx + tw / 2.0F, y + 5, Theme.mix(0xFF8B949E, 0xFFFFFFFF, on), ra);
				boolean over = Widgets.inside(mx, my, lx, y, tw, 18);
				if (over && on < 0.5F) {
					Widgets.handCursor();
				}
				final Mode m = i == 0 ? Mode.LOGIN : Mode.SIGNUP;
				this.hits.add(new Object[] { lx, y, tw, 18.0F, (Runnable) () -> setMode(m) });
			}
			y += 26;
		}
		// the boxes
		String n = this.name.text().trim();
		this.name.place(left, y, w, fadeRow(intro, row++) * a);
		this.name.draw(mx, my, goodName(n), !n.isEmpty() && (this.mode == Mode.SIGNUP || !goodName(n)));
		y += 26;
		if (forgot) {
			this.recovery.place(left, y, w, fadeRow(intro, row++) * a);
			this.recovery.draw(mx, my, false, false);
			y += 26;
			this.newPassword.place(left, y, w, fadeRow(intro, row++) * a);
			this.newPassword.draw(mx, my, false, false);
			y += 24;
			y = strengthBar(f, left, y, w, this.newPassword.text(), a);
		} else {
			this.password.place(left, y, w, fadeRow(intro, row++) * a);
			this.password.draw(mx, my, false, false);
			y += 26;
			if (this.signUpRows > 0.02F) {
				float ra = this.signUpRows * a;
				this.confirm.place(left, y, w, ra);
				boolean match = !this.confirm.text().isEmpty() && this.confirm.text().equals(this.password.text());
				this.confirm.draw(mx, my, match, !this.confirm.text().isEmpty());
				y += 24 * this.signUpRows;
				y = strengthBar(f, left, y, w, this.password.text(), ra);
				y += 2 * this.signUpRows;
			} else {
				this.confirm.box.setFocused(false);
			}
		}
		// what went wrong
		y = drawError(f, left, y, w, a, t);
		// the big button
		String label = this.busy ? (this.mode == Mode.SIGNUP ? "Making your account..." : forgot ? "Checking..." : "Logging in...")
				: forgot ? "Set new password" : this.mode == Mode.SIGNUP ? "Make my account" : "Log in";
		bigButton(f, left, y, w, label, mx, my, a * fadeRow(intro, row++), t);
		y += 28;
		// a link under it
		String link = forgot ? "Back to log in" : this.mode == Mode.LOGIN ? "Forgot your password?" : "Have an account? Log in";
		float lw = f.getStringWidth(link);
		float lx = cx + (this.cardW - lw) / 2.0F;
		boolean lo = Widgets.inside(mx, my, lx - 2, y - 2, lw + 4, 12);
		Widgets.text(f, link, lx, y, lo ? Theme.accentLight : 0xFF8B949E, a);
		if (lo) {
			Widgets.handCursor();
			RenderUtil.rect(lx, y + 9, lx + lw, y + 10, Theme.withAlpha(Theme.accentLight, a));
		}
		this.hits.add(new Object[] { lx - 2, y - 2, lw + 4, 12.0F, (Runnable) () -> setMode(forgot ? Mode.LOGIN
				: this.mode == Mode.LOGIN ? Mode.FORGOT : Mode.LOGIN) });
	}

	/** Rows come in one after another when the screen opens. */
	private static float fadeRow(float intro, float row) {
		return easeOut((intro - 0.12F - row * 0.06F) / 0.35F);
	}

	private float strengthBar(FontRenderer f, float left, float y, float w, String pw, float a) {
		int s = strength(pw);
		this.strengthShown += (s - this.strengthShown) * 0.2F;
		float segW = (w - 60 - 9) / 4.0F;
		for (int i = 0; i < 4; i++) {
			float sx = left + i * (segW + 3);
			RenderUtil.roundedRect(sx, y + 1, segW, 4, 2, Theme.withAlpha(0xFF1E2733, a));
			float fill = Math.max(0, Math.min(1, this.strengthShown - i));
			if (fill > 0) {
				RenderUtil.roundedRect(sx, y + 1, segW * fill, 4, 2, Theme.withAlpha(STRENGTH_COLOR[Math.max(1, s)], a));
			}
		}
		String word = pw.isEmpty() ? "" : STRENGTH[s];
		Widgets.textRight(f, word, left + w, y - 1, pw.isEmpty() ? 0xFF5B6575 : STRENGTH_COLOR[s], a);
		return y + 10;
	}

	private void bigButton(FontRenderer f, float x, float y, float w, String label, int mx, int my, float a, long t) {
		boolean enabled = !this.busy;
		boolean over = enabled && Widgets.inside(mx, my, x, y, w, 22);
		float lift = over ? 1 : 0;
		if (over) {
			Widgets.handCursor();
			RenderUtil.glow(x, y - lift, w, 22, 9, 7, Theme.withAlpha(this.mode == Mode.DELETE ? RED : Theme.accent, 0.45F * a));
		}
		boolean danger = this.mode == Mode.DELETE;
		int top = danger ? (over ? 0xFFF87171 : 0xFFEF4444) : Theme.mix(Theme.accentLight, 0xFF000000, over ? 0.08F : 0.18F);
		int bottom = danger ? (over ? 0xFFDC2626 : 0xFFB91C1C) : Theme.mix(Theme.accent, 0xFF000000, over ? 0.18F : 0.3F);
		RenderUtil.roundedRectGradient(x, y - lift, w, 22, 9, Theme.withAlpha(top, a), Theme.withAlpha(bottom, a));
		// a light sweeping across while it works
		if (this.busy) {
			float p = (t % 1100L) / 1100.0F;
			float sx = x + (w + 40) * p - 40;
			RenderUtil.pushClip(x, y, x + w, y + 22);
			RenderUtil.gradientH(sx, y, sx + 20, y + 22, 0x00FFFFFF, Theme.withAlpha(0xFFFFFFFF, 0.25F * a));
			RenderUtil.gradientH(sx + 20, y, sx + 40, y + 22, Theme.withAlpha(0xFFFFFFFF, 0.25F * a), 0x00FFFFFF);
			RenderUtil.popClip();
			// a spinning dot ring
			float scx = x + w / 2.0F - f.getStringWidth(label) / 2.0F - 9, scy = y + 11;
			for (int i = 0; i < 8; i++) {
				double ang = i * Math.PI / 4 + t / 120.0;
				float d = 0.35F + 0.65F * (((i + (int) (t / 90)) % 8) / 7.0F);
				RenderUtil.circle(scx + (float) Math.cos(ang) * 4, scy + (float) Math.sin(ang) * 4, 1.0F, Theme.withAlpha(0xFFFFFFFF, d * a));
			}
		}
		Widgets.textCentered(f, label, x + w / 2.0F + (this.busy ? 6 : 0), y + 7 - lift, 0xFFFFFFFF, a);
		if (enabled) {
			this.hits.add(new Object[] { x, y, w, 22.0F, (Runnable) this::submit });
		}
	}

	private void drawDone(FontRenderer f, float cx, int mx, int my, float a, float modeIn, long t) {
		float pad = 14, left = cx + pad, w = this.cardW - pad * 2;
		float y = this.cardY + 14;
		// a big tick that pops in
		float pop = easeBack((t - this.successAt) / 450.0F);
		float ccx = cx + this.cardW / 2.0F, ccy = y + 13;
		RenderUtil.glow(ccx - 14 * pop, ccy - 14 * pop, 28 * pop, 28 * pop, 14 * pop, 8, Theme.withAlpha(GREEN, 0.35F * a));
		RenderUtil.circle(ccx, ccy, 13 * pop, Theme.withAlpha(0xFF16A34A, a));
		if (pop > 0.3F) {
			PixelIcons.CHECK.drawCentered(ccx, ccy, 2.0F, Theme.withAlpha(0xFFFFFFFF, a * Math.min(1, (pop - 0.3F) * 3)));
		}
		y += 32;
		String who = AeroAccount.getUsername();
		String title = this.mode == Mode.WELCOME ? "Welcome back, " + who + "!" : "You're in, " + who + "!";
		GlStateManager.pushMatrix();
		GlStateManager.translate(ccx, y, 0);
		GlStateManager.scale(1.25F, 1.25F, 1);
		Widgets.textCentered(f, title, 0, 0, 0xFFFFFFFF, a * modeIn);
		GlStateManager.popMatrix();
		y += 16;
		// your friend code: click to copy
		if (!this.friendCode.isEmpty()) {
			String label = "Friend code: " + this.friendCode;
			float cw = f.getStringWidth(label) + 22;
			float chx = ccx - cw / 2.0F;
			boolean co = Widgets.inside(mx, my, chx, y, cw, 14);
			RenderUtil.roundedRect(chx, y, cw, 14, 7, Theme.withAlpha(co ? 0xFF1E293B : 0xFF121A24, a * modeIn));
			RenderUtil.roundedOutline(chx, y, cw, 14, 7, 1.0F, Theme.withAlpha(Theme.accent, 0.6F * a * modeIn));
			PixelIcons.ADD_FRIEND.draw(chx + 5, y + 2, 0.85F, Theme.withAlpha(Theme.accentLight, a * modeIn));
			Widgets.text(f, label, chx + 17, y + 3, 0xFFE2E8F0, a * modeIn);
			if (co) {
				Widgets.handCursor();
			}
			this.hits.add(new Object[] { chx, y, cw, 14.0F, (Runnable) () -> copy("friend", this.friendCode) });
			if ("friend".equals(this.copied) && t - this.copiedAt < 1500) {
				Widgets.textCentered(f, "Copied!", ccx, y + 16, GREEN, a);
			}
			y += 24;
		} else {
			y += 6;
		}
		if (this.mode == Mode.CODE && !this.recoveryCode.isEmpty()) {
			Widgets.text(f, "Your recovery code", left, y, Theme.textFaded, a * modeIn);
			y += 11;
			RenderUtil.roundedRect(left, y, w, 26, 8, Theme.withAlpha(0xFF0A0F16, a * modeIn));
			RenderUtil.roundedOutline(left, y, w, 26, 8, 1.0F, Theme.withAlpha(0xFF334155, a * modeIn));
			PixelIcons.KEY.draw(left + 8, y + 10, 1.0F, Theme.withAlpha(0xFFFACC15, a * modeIn));
			// as big as fits between the key and the Copy button
			float cs = Math.max(0.75F, Math.min(1.35F, (w - 22 - 44) / Math.max(1.0F, f.getStringWidth(this.recoveryCode))));
			GlStateManager.pushMatrix();
			GlStateManager.translate(left + 22, y + 13 - 4.5F * cs, 0);
			GlStateManager.scale(cs, cs, 1);
			Widgets.text(f, this.recoveryCode, 0, 0, 0xFFFFFFFF, a * modeIn);
			GlStateManager.popMatrix();
			float bx = left + w - 38, by = y + 6;
			boolean bo = Widgets.inside(mx, my, bx, by, 32, 14);
			RenderUtil.roundedRect(bx, by, 32, 14, 6, Theme.withAlpha(bo ? 0xFF334155 : 0xFF1E293B, a * modeIn));
			Widgets.textCentered(f, "copied".equals(this.copied) && t - this.copiedAt < 1500 ? "Done" : "Copy", bx + 16, by + 3,
					0xFFE2E8F0, a * modeIn);
			if (bo) {
				Widgets.handCursor();
			}
			this.hits.add(new Object[] { bx, by, 32.0F, 14.0F, (Runnable) () -> copy("copied", this.recoveryCode) });
			y += 30;
			Widgets.text(f, net.aeroclient.util.TextUtil.trim(f, "Keep it safe: it's how you get back in.", (int) w), left, y,
					0xFFFDE68A, a * modeIn);
			y += 13;
			y = tick(f, left, y, "I saved my recovery code", this.saved, () -> this.saved = !this.saved, mx, my, a * modeIn);
		}
		if (!AeroAccount.getUsername().equals(EaglerProfile.getName())) {
			y = tick(f, left, y, "Use " + who + " as my in-game name", this.useName, () -> this.useName = !this.useName, mx, my,
					a * modeIn);
		}
		// errors (like "tick I saved it first")
		if (!this.error.isEmpty()) {
			Widgets.text(f, net.aeroclient.util.TextUtil.trim(f, this.error, (int) w), left, y, RED, a);
		}
		float by = this.cardY + this.cardH - 32;
		bigButton(f, left, by, w, this.mode == Mode.WELCOME ? "Let's go" : "Continue", mx, my, a * modeIn, t);
	}

	/** Logged in: you, your friend code, and what you can do. */
	private void drawManage(FontRenderer f, float cx, int mx, int my, float a, float modeIn, long t) {
		float pad = 14, left = cx + pad, w = this.cardW - pad * 2;
		float y = this.cardY + 12;
		AeroBranding.drawEmblem(this.mc, (int) left, (int) y, 12, a);
		Widgets.text(f, "Aero Account", left + 16, y + 2, Theme.textFaded, a);
		y += 20;
		String who = AeroAccount.getUsername();
		GlStateManager.pushMatrix();
		GlStateManager.translate(left, y, 0);
		GlStateManager.scale(1.5F, 1.5F, 1);
		Widgets.text(f, who, 0, 0, 0xFFFFFFFF, a);
		GlStateManager.popMatrix();
		y += 15;
		RenderUtil.circle(left + 3, y + 4, 2.5F, Theme.withAlpha(GREEN, a));
		String state = AeroServer.builtIn() ? "Logged in  -  no server needed" : "Logged in";
		Widgets.text(f, state, left + 9, y, 0xFF9CA3AF, a);
		y += 14;
		if (!this.friendCode.isEmpty()) {
			String label = this.friendCode;
			float cw = f.getStringWidth(label) + 46;
			boolean co = Widgets.inside(mx, my, left, y, cw, 14);
			RenderUtil.roundedRect(left, y, cw, 14, 7, Theme.withAlpha(co ? 0xFF1E293B : 0xFF121A24, a));
			RenderUtil.roundedOutline(left, y, cw, 14, 7, 1.0F, Theme.withAlpha(Theme.accent, 0.6F * a));
			PixelIcons.ADD_FRIEND.draw(left + 5, y + 2, 0.85F, Theme.withAlpha(Theme.accentLight, a));
			Widgets.text(f, label, left + 17, y + 3, 0xFFE2E8F0, a);
			boolean done = "friend".equals(this.copied) && t - this.copiedAt < 1500;
			Widgets.textRight(f, done ? "Copied" : "Copy", left + cw - 6, y + 3, done ? GREEN : 0xFF8B949E, a);
			if (co) {
				Widgets.handCursor();
			}
			this.hits.add(new Object[] { left, y, cw, 14.0F, (Runnable) () -> copy("friend", this.friendCode) });
			y += 18;
			Widgets.text(f, "Friends add you with this code.", left, y, 0xFF6B7280, a);
			y += 14;
		}
		// your friends, groups and status at a glance
		int online = 0;
		for (net.aeroclient.social.Social.Friend fr : net.aeroclient.social.Social.friends) {
			online += fr.online ? 1 : 0;
		}
		float statsY = Math.min(y + 2, this.cardY + this.cardH - 32 - 24 - 30);
		float sw = (w - 8) / 3.0F;
		String[][] stats = { { String.valueOf(net.aeroclient.social.Social.friends.size()), "Friends" },
				{ String.valueOf(online), "Online" }, { String.valueOf(net.aeroclient.social.Social.groups.size()), "Groups" } };
		for (int i = 0; i < 3; i++) {
			float sx = left + i * (sw + 4);
			RenderUtil.roundedRect(sx, statsY, sw, 24, 7, Theme.withAlpha(0xFF0F151D, a));
			Widgets.textCentered(f, stats[i][0], sx + sw / 2.0F, statsY + 3, i == 1 ? GREEN : 0xFFFFFFFF, a);
			Widgets.textCentered(f, stats[i][1], sx + sw / 2.0F, statsY + 13, 0xFF6B7280, a);
		}
		y = this.cardY + this.cardH - 32 - 24;
		float bw = (w - 8) / 3.0F;
		smallButton(f, left, y, bw, PixelIcons.LOCK, "Password", 0xFFE2E8F0, mx, my, a, () -> setMode(Mode.PASSWORD));
		smallButton(f, left + bw + 4, y, bw, PixelIcons.EXIT, "Log out", 0xFFE2E8F0, mx, my, a, () -> {
			AeroAccount.logOut();
			Toasts.info("Logged out", "Friends and chat are off until you log in again.");
			this.mc.displayGuiScreen(this.parent);
		});
		smallButton(f, left + (bw + 4) * 2, y, bw, PixelIcons.TRASH, "Delete", RED, mx, my, a, () -> setMode(Mode.DELETE));
		bigButton(f, left, this.cardY + this.cardH - 32, w, "Done", mx, my, a, t);
	}

	private void smallButton(FontRenderer f, float x, float y, float w, PixelIcons.Icon icon, String label, int color, int mx,
			int my, float a, Runnable action) {
		boolean over = Widgets.inside(mx, my, x, y, w, 18);
		RenderUtil.roundedRect(x, y, w, 18, 8, Theme.withAlpha(over ? 0xFF3A4658 : 0xFF263142, a));
		RenderUtil.roundedRect(x + 1, y + 1, w - 2, 16, 7, Theme.withAlpha(over ? 0xFF1A2230 : 0xFF0F151D, a));
		float tw = f.getStringWidth(label) + 11;
		float sx = x + (w - tw) / 2.0F;
		icon.draw(sx, y + 5, 1.0F, Theme.withAlpha(color, a));
		Widgets.text(f, label, sx + 11, y + 5, color, a);
		if (over) {
			Widgets.handCursor();
		}
		this.hits.add(new Object[] { x, y, w, 18.0F, action });
	}

	/** Change your password, or delete your account. */
	private void drawChange(FontRenderer f, float cx, int mx, int my, float a, float modeIn, long t) {
		boolean delete = this.mode == Mode.DELETE;
		float pad = 14, left = cx + pad, w = this.cardW - pad * 2;
		float y = this.cardY + 12;
		(delete ? PixelIcons.TRASH : PixelIcons.LOCK).draw(left, y + 2, 1.25F, Theme.withAlpha(delete ? RED : Theme.accentLight, a));
		GlStateManager.pushMatrix();
		GlStateManager.translate(left + 14, y + 2, 0);
		GlStateManager.scale(1.25F, 1.25F, 1);
		Widgets.text(f, delete ? "Delete your account?" : "Change password", 0, 0, 0xFFFFFFFF, a);
		GlStateManager.popMatrix();
		y += 20;
		float fa = a * modeIn;
		if (delete) {
			for (String line : f.listFormattedStringToWidth("Your account, friends and chats are gone for good. This can't be undone.",
					(int) w)) {
				Widgets.text(f, line, left, y, 0xFFFCA5A5, fa);
				y += 10;
			}
			y += 6;
			this.deletePassword.place(left, y, w, fa);
			this.deletePassword.draw(mx, my, false, false);
			y += 26;
		} else {
			this.oldPassword.place(left, y, w, fa);
			this.oldPassword.draw(mx, my, false, false);
			y += 26;
			this.newPassword.place(left, y, w, fa);
			this.newPassword.draw(mx, my, false, false);
			y += 26;
			this.confirm.place(left, y, w, fa);
			boolean match = !this.confirm.text().isEmpty() && this.confirm.text().equals(this.newPassword.text());
			this.confirm.draw(mx, my, match, !this.confirm.text().isEmpty());
			y += 24;
			y = strengthBar(f, left, y, w, this.newPassword.text(), fa);
			y += 2;
		}
		y = drawError(f, left, y, w, a, t);
		String label = this.busy ? (delete ? "Deleting..." : "Changing...") : delete ? "Delete for good" : "Change password";
		bigButton(f, left, y, w, label, mx, my, fa, t);
		y += 28;
		String link = "Back";
		float lw = f.getStringWidth(link), lx = cx + (this.cardW - lw) / 2.0F;
		boolean lo = Widgets.inside(mx, my, lx - 4, y - 2, lw + 8, 12);
		Widgets.text(f, link, lx, y, lo ? Theme.accentLight : 0xFF8B949E, a);
		if (lo) {
			Widgets.handCursor();
		}
		this.hits.add(new Object[] { lx - 4, y - 2, lw + 8, 12.0F, (Runnable) () -> setMode(Mode.MANAGE) });
	}

	private float tick(FontRenderer f, float x, float y, String label, boolean on, Runnable toggle, int mx, int my, float a) {
		boolean over = Widgets.inside(mx, my, x, y - 1, f.getStringWidth(label) + 16, 12);
		RenderUtil.roundedRect(x, y, 10, 10, 3, Theme.withAlpha(on ? Theme.accent : over ? 0xFF3A4658 : 0xFF263142, a));
		if (on) {
			PixelIcons.CHECK.drawCentered(x + 5, y + 5, 1.0F, Theme.withAlpha(0xFFFFFFFF, a));
		} else {
			RenderUtil.roundedRect(x + 1, y + 1, 8, 8, 2, Theme.withAlpha(0xFF0C1118, a));
		}
		Widgets.text(f, label, x + 15, y + 1, 0xFFE2E8F0, a);
		if (over) {
			Widgets.handCursor();
		}
		this.hits.add(new Object[] { x, y - 1, f.getStringWidth(label) + 16.0F, 12.0F, toggle });
		return y + 15;
	}

	// ---------------- input ----------------

	@Override
	protected void mouseClicked(int mx, int my, int button) {
		if (button != 0) {
			return;
		}
		for (int i = this.hits.size() - 1; i >= 0; i--) {
			Object[] h = this.hits.get(i);
			if (Widgets.inside(mx, my, (Float) h[0], (Float) h[1], (Float) h[2], (Float) h[3])) {
				Widgets.click(1.0F);
				((Runnable) h[4]).run();
				return;
			}
		}
		Input hit = null;
		for (Input in : this.inputs) {
			if (in.alpha > 0.5F && Widgets.inside(mx, my, in.x, in.y, in.w, 20)) {
				hit = in;
			}
		}
		if (hit != null) {
			for (Input in : this.inputs) {
				if (in != hit) {
					in.box.setFocused(false);
				}
			}
			hit.click(mx, my);
		} else if (Widgets.inside(mx, my, this.cardX, this.cardY, this.cardW, this.cardH)) {
			for (Input in : this.inputs) {
				in.box.setFocused(false); // a click on the card (not a box): nothing typed into
			}
		} // a click on the world keeps the box you're typing in
	}

	@Override
	protected void keyTyped(char c, int key) {
		if (key == 1) { // Esc
			if (this.mode == Mode.FORGOT) {
				setMode(Mode.LOGIN);
			} else if (this.mode == Mode.PASSWORD || this.mode == Mode.DELETE) {
				setMode(Mode.MANAGE);
			} else if (this.mode == Mode.CODE && !this.saved) {
				fail("Tick \"I saved it\" first: it's the only way back in.");
			} else if (this.mode == Mode.CODE || this.mode == Mode.WELCOME) {
				submit();
			} else {
				close();
			}
			return;
		}
		if (key == 28 || key == 156) { // Enter (deleting needs a click, never just Enter)
			if (this.mode != Mode.DELETE) {
				submit();
			}
			return;
		}
		if (key == 15) { // Tab: the next box
			List<Input> shown = new ArrayList<>();
			for (Input in : this.inputs) {
				if (in.alpha > 0.5F) {
					shown.add(in);
				}
			}
			int at = -1;
			for (int i = 0; i < shown.size(); i++) {
				if (shown.get(i).box.isFocused()) {
					at = i;
				}
			}
			for (Input in : shown) {
				in.box.setFocused(false);
			}
			if (!shown.isEmpty()) {
				shown.get((at + 1) % shown.size()).box.setFocused(true);
			}
			return;
		}
		for (Input in : this.inputs) {
			if (in.box.isFocused()) {
				if (in == this.recovery) {
					c = Character.toUpperCase(c);
				}
				in.box.textboxKeyTyped(c, key);
				if (!this.error.isEmpty() && now() - this.errorAt > 600) {
					this.error = ""; // typing again clears the message
				}
			}
		}
	}

	@Override
	public void updateScreen() {
		for (Input in : this.inputs) {
			in.box.updateCursorCounter();
		}
		// ask now and then whether the relays answer, so a blocked network shows before you press the button
		boolean form = this.mode == Mode.LOGIN || this.mode == Mode.SIGNUP || this.mode == Mode.FORGOT;
		if (form && AeroServer.builtIn() && !this.netAsking && now() >= this.netNext) {
			if (this.netSince == 0) {
				this.netSince = now();
			}
			this.netAsking = true;
			AeroHttp.request("/api/relays?wait=1500", null, "", (status, r) -> {
				this.netAsking = false;
				if (status == 200) {
					this.netReach = r.optInt("reach", 0);
					JSONArray l = r.optJSONArray("relays");
					this.netAll = l != null && l.length() > 0 ? l.length() : 5;
				}
				this.netNext = now() + (this.netReach > 0 ? 6000L : 1500L);
			});
		}
		if (this.mode == Mode.WELCOME && AeroAccount.getUsername().equals(EaglerProfile.getName())
				&& now() - this.successAt > 2600L && this.mc.currentScreen == this) {
			finish();
		}
	}

	/** "_93028" from a friend code like "Ali_93028" (or "#K7Q2M9" from an old one), for the name tag. */
	private static String codePart(String friendCode) {
		int i = friendCode.lastIndexOf('_');
		if (i > 0 && friendCode.length() - i == 6 && friendCode.substring(i + 1).matches("[0-9]{5}")) {
			return friendCode.substring(i);
		}
		i = friendCode.indexOf('#');
		return i > 0 ? friendCode.substring(i) : "";
	}
}
