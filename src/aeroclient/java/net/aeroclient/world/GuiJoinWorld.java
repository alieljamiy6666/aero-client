package net.aeroclient.world;

import java.io.IOException;

import net.aeroclient.gui.AeroMenuBackground;
import net.aeroclient.gui.clickgui.PixelIcons;
import net.aeroclient.gui.clickgui.Widgets;
import net.aeroclient.social.Social;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.EaglercraftVersion;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.lax1dude.eaglercraft.profile.EaglerProfile;
import net.lax1dude.eaglercraft.socket.ConnectionHandshake;
import net.lax1dude.eaglercraft.sp.socket.NetHandlerSingleplayerLogin;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.network.EnumConnectionState;
import net.minecraft.network.login.client.CPacketLoginStart;
import net.minecraft.util.text.TextComponentString;

/**
 * "Joining Ali's world...": connects to a friend's hosted world (through the
 * relay), then logs in like your own singleplayer world does, and the world
 * opens. Cancel goes back.
 */
public class GuiJoinWorld extends GuiScreen {

	private static final long GIVE_UP_MS = 35000L;
	private final GuiScreen parent;
	private final HostWorld.Invite invite;
	private AeroWorldNetworkManager network = null;
	private boolean started = false, failed = false;
	private String status = "Connecting through the relay...";
	private long startedAt;
	private final long openedAt = EagRuntime.steadyTimeMillis();

	public GuiJoinWorld(GuiScreen parent, HostWorld.Invite invite) {
		this.parent = parent;
		this.invite = invite;
	}

	@Override
	public void updateScreen() {
		if (this.failed) {
			return;
		}
		long now = EagRuntime.steadyTimeMillis();
		if (!this.started) {
			this.started = true;
			this.startedAt = now;
			net.aeroclient.AeroClient.singleplayerWorld = null; // per-world things (waypoints) aren't for a friend's world
			HostWorld.beginJoin(this.invite, (ok, msg) -> {
				if (!ok) {
					fail(msg);
				}
			});
			return;
		}
		if (this.network == null) {
			if (AeroExtras.worldIsOpen(this.invite.from)) {
				this.network = new AeroWorldNetworkManager(this.invite.from);
				this.network.setConnectionState(EnumConnectionState.LOGIN);
				this.network.setNetHandler(new NetHandlerSingleplayerLogin(this.network, this.mc, this.parent));
				this.network.sendPacket(new CPacketLoginStart(this.mc.getSession().getProfile(), EaglerProfile.getSkinPacket(3),
						EaglerProfile.getCapePacket(), ConnectionHandshake.getSPHandshakeProtocolData(),
						EaglercraftVersion.clientBrandUUID));
				this.status = "Loading " + this.invite.from + "'s world...";
				net.aeroclient.AeroClient.LOGGER.info("Host World: connected to " + this.invite.from + ", logging in");
			} else if (now - this.startedAt > GIVE_UP_MS) {
				fail("Couldn't reach " + this.invite.from + "'s world. They may have stopped hosting, or the relay is busy.");
			}
			return;
		}
		if (this.network.isChannelOpen()) {
			try {
				this.network.processReceivedPackets();
			} catch (IOException e) {
			}
		} else if (this.network.checkDisconnected() && this.mc.currentScreen == this) {
			fail(this.invite.from + "'s world closed the connection.");
		}
	}

	private void fail(String why) {
		if (this.failed) {
			return;
		}
		this.failed = true;
		net.aeroclient.AeroClient.LOGGER.warn("Host World: couldn't join: " + why);
		HostWorld.endJoin();
		this.mc.getSession().reset();
		if (this.mc.currentScreen == this) {
			this.mc.displayGuiScreen(new GuiDisconnected(this.parent, "connect.failed", new TextComponentString(why)));
		}
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		AeroMenuBackground.drawForScreen(this.mc, this.width, this.height);
		RenderUtil.gradientV(0, 0, this.width, this.height, 0x99060A10, 0xCC060A10);
		Theme.pause();
		float w = Math.min(260, this.width - 20), h = 112, x = (this.width - w) / 2.0F, y = (this.height - h) / 2.0F;
		float a = Math.min(1.0F, (EagRuntime.steadyTimeMillis() - this.openedAt) / 250.0F);
		Widgets.panel(x, y, w, h, 12.0F, 0xFF2B3646, 0xF0151C26, 0xF00C1118, 18.0F, Theme.withAlpha(Theme.accent, 0.2F), a);
		float cx = x + w / 2.0F;
		// the host's face with a spinning ring around it
		long t = EagRuntime.steadyTimeMillis();
		for (int i = 0; i < 12; i++) {
			double ang = i * Math.PI / 6 + t / 260.0;
			float d = 0.25F + 0.75F * (((i + (int) (t / 70)) % 12) / 11.0F);
			RenderUtil.circle(cx + (float) Math.cos(ang) * 17, y + 28 + (float) Math.sin(ang) * 17, 1.4F,
					Theme.withAlpha(Theme.accentLight, d * a));
		}
		Social.drawHead(this.invite.from, cx - 10, y + 18, 20);
		Widgets.textCentered(this.fontRendererObj, "Joining " + this.invite.from + "'s world", cx, y + 52, 0xFFFFFFFF, a);
		Widgets.textCentered(this.fontRendererObj, "\"" + this.invite.world + "\"", cx, y + 63, Theme.textFaded, a);
		Widgets.textCentered(this.fontRendererObj, this.status, cx, y + 76, 0xFF8B949E, a);
		// cancel
		float bw = 80, bx = cx - bw / 2.0F, by = y + h - 24;
		boolean over = Widgets.inside(mouseX, mouseY, bx, by, bw, 16);
		RenderUtil.roundedRect(bx, by, bw, 16, 8, Theme.withAlpha(over ? 0xFF334155 : 0xFF1E293B, a));
		Widgets.textCentered(this.fontRendererObj, "Cancel", cx, by + 4, 0xFFE2E8F0, a);
		if (over) {
			Widgets.handCursor();
		}
		PixelIcons.LOCK.draw(x + 10, y + h - 12, 0.75F, Theme.withAlpha(0xFF4ADE80, a));
		GlStateManager_scaleText(this.fontRendererObj, "Your IP stays hidden (through a relay)", x + 18, y + h - 12, a);
		Theme.resume();
	}

	private static void GlStateManager_scaleText(net.minecraft.client.gui.FontRenderer f, String s, float x, float y, float a) {
		net.lax1dude.eaglercraft.opengl.GlStateManager.pushMatrix();
		net.lax1dude.eaglercraft.opengl.GlStateManager.translate(x, y, 0);
		net.lax1dude.eaglercraft.opengl.GlStateManager.scale(0.75F, 0.75F, 1);
		Widgets.text(f, s, 0, 0, 0xFF86EFAC, a);
		net.lax1dude.eaglercraft.opengl.GlStateManager.popMatrix();
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int button) {
		float w = Math.min(260, this.width - 20), h = 112, x = (this.width - w) / 2.0F, y = (this.height - h) / 2.0F;
		float bw = 80, bx = x + w / 2.0F - bw / 2.0F, by = y + h - 24;
		if (button == 0 && Widgets.inside(mouseX, mouseY, bx, by, bw, 16)) {
			cancel();
		}
	}

	@Override
	protected void keyTyped(char c, int key) {
		if (key == 1) {
			cancel();
		}
	}

	private void cancel() {
		this.failed = true;
		if (this.network != null) {
			this.network.closeChannel(new TextComponentString("Cancelled"));
		}
		HostWorld.endJoin();
		this.mc.getSession().reset();
		this.mc.displayGuiScreen(this.parent);
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	public boolean shouldHangupIntegratedServer() {
		return false;
	}

	public boolean canCloseGui() {
		return false;
	}
}
