package net.aeroclient.replay;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import net.aeroclient.account.AeroAccount;
import net.aeroclient.gui.AeroPanel;
import net.aeroclient.gui.clickgui.Widgets;
import net.aeroclient.social.Media;
import net.aeroclient.social.Social;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.toast.Toasts;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.minecraft.client.gui.GuiScreen;

/**
 * Send a replay to a friend: pick one of your Aero friends (online ones first) and it goes into your chat with them,
 * where they can save it and watch it where it was recorded. Only your friends can get it, like pictures in chats.
 */
public class AeroReplaySendScreen extends GuiScreen {

	private static final float ROW = 18.0F;

	private final GuiScreen parent;
	private final Replays.Info replay;
	private final Animation.Fader appear = new Animation.Fader(220.0F);
	private final List<Social.Friend> friends = new ArrayList<>();
	private float px, py, pw, ph, listTop;
	private int scroll;
	private boolean sending;

	public AeroReplaySendScreen(GuiScreen parent, Replays.Info replay) {
		this.parent = parent;
		this.replay = replay;
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	@Override
	public void initGui() {
		this.friends.clear();
		for (Social.Friend f : Social.friends) {
			if (f.online) {
				this.friends.add(f);
			}
		}
		for (Social.Friend f : Social.friends) {
			if (!f.online) {
				this.friends.add(f);
			}
		}
		this.pw = Math.min(260, this.width - 12);
		this.ph = Math.min(220, this.height - 12);
		this.px = this.width / 2.0F - this.pw / 2.0F;
		this.py = this.height / 2.0F - this.ph / 2.0F;
		this.listTop = this.py + 44;
	}

	private int rows() {
		return Math.max(1, (int) ((this.py + this.ph - 26 - this.listTop) / ROW));
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		float a = this.appear.update(true);
		AeroPanel.draw(this.px, this.py, this.pw, this.ph, a);
		float cx = this.width / 2.0F;
		TextUtil.drawCentered(this.fontRendererObj, "Send this replay to...", cx, this.py + 10, Theme.withAlpha(0xFFFFFFFF, a));
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, this.replay.place + "  -  " + this.replay.seconds + " s  (they watch it there too)",
				cx, this.py + 24, (int) this.pw - 16, Theme.textFaded);
		if (!AeroAccount.isLoggedIn()) {
			TextUtil.drawCentered(this.fontRendererObj, "Log in to Aero first, in Social" + key(), cx, this.listTop + 10, Theme.textFaded);
		} else if (this.friends.isEmpty()) {
			TextUtil.drawCentered(this.fontRendererObj, "No friends yet: add some in Social" + key(), cx, this.listTop + 10, Theme.textFaded);
		}
		this.scroll = Math.max(0, Math.min(this.scroll, this.friends.size() - rows()));
		for (int i = 0; i < rows() && i + this.scroll < this.friends.size(); i++) {
			Social.Friend f = this.friends.get(i + this.scroll);
			float ry = this.listTop + i * ROW;
			boolean hov = mouseX >= this.px + 10 && mouseX < this.px + this.pw - 10 && mouseY >= ry && mouseY < ry + ROW - 2;
			RenderUtil.roundedRect(this.px + 10, ry, this.pw - 20, ROW - 2, 5, hov && !this.sending ? Theme.border : Theme.panelHover);
			RenderUtil.circle(this.px + 20, ry + (ROW - 2) / 2, 3, f.online ? Theme.success : 0xFF4B5563);
			TextUtil.drawTrimmed(this.fontRendererObj, f.name, this.px + 30, ry + 4, (int) this.pw - 90, Theme.text);
			this.fontRendererObj.drawString(hov ? "Send" : f.online ? "online" : "", (int) (this.px + this.pw - 46), (int) ry + 4,
					hov ? Theme.accentLight : Theme.textFaded);
		}
		float by = this.py + this.ph - 22;
		boolean bh = mouseX >= cx - 40 && mouseX < cx + 40 && mouseY >= by && mouseY < by + 16;
		RenderUtil.roundedRect(cx - 40, by, 80, 16, 5, bh ? Theme.border : Theme.panelHover);
		TextUtil.drawCentered(this.fontRendererObj, this.sending ? "Sending..." : "Cancel", cx, by + 4, Theme.text);
		super.drawScreen(mouseX, mouseY, partialTicks);
	}

	/** " (F)" with a keyboard; nothing on touch screens. */
	private static String key() {
		return net.aeroclient.input.TouchInput.touchMode() ? "" : " (" + net.aeroclient.social.SocialModule.keyName() + ")";
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
		float cx = this.width / 2.0F, by = this.py + this.ph - 22;
		if (mouseX >= cx - 40 && mouseX < cx + 40 && mouseY >= by && mouseY < by + 16) {
			Widgets.click(1.0F);
			close();
			return;
		}
		if (this.sending || button != 0) {
			return;
		}
		int i = (int) ((mouseY - this.listTop) / ROW);
		if (mouseY >= this.listTop && mouseX >= this.px + 10 && mouseX < this.px + this.pw - 10 && i >= 0 && i < rows()
				&& i + this.scroll < this.friends.size()) {
			Widgets.click(1.0F);
			send(this.friends.get(i + this.scroll).name);
		}
	}

	/** Packs the replay and sends it into your chat with this friend (also used by the self-test). */
	public void send(String friend) {
		byte[] packed = Replays.pack(this.replay.name);
		if (packed == null) {
			Toasts.error("Couldn't send it", "That replay's file didn't open.");
			return;
		}
		this.sending = true;
		Media.send(Social.dmKey(friend), "replay", "application/x-aero-replay", packed, 0, 0, this.replay.seconds * 1000,
				(ok, message) -> {
					this.sending = false;
					if (ok) {
						Toasts.success("Replay sent", "It's in your chat with " + friend + ".");
						close();
					} else {
						Toasts.error("Couldn't send it", message);
					}
				});
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = net.lax1dude.eaglercraft.Mouse.getEventDWheel();
		if (wheel != 0) {
			this.scroll += wheel > 0 ? -1 : 1;
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 1) {
			close();
		}
	}

	private void close() {
		this.mc.displayGuiScreen(this.parent);
	}
}
