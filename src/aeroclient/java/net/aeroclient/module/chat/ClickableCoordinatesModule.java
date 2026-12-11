package net.aeroclient.module.chat;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.aeroclient.chat.ChatText;
import net.aeroclient.event.ChatReceiveEvent;
import net.aeroclient.event.Render3DEvent;
import net.aeroclient.event.WorldLoadEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.theme.Theme;
import net.aeroclient.toast.Toasts;
import net.lax1dude.eaglercraft.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.text.ChatType;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.event.ClickEvent;
import net.minecraft.util.text.event.HoverEvent;

/**
 * Coordinates in chat ("120 64 -340", "x: 120, y: 64, z: -340") become
 * clickable. Click them and a marker shows that spot in the world, with how
 * far away it is, until you get there or click again. It only shows places
 * someone wrote in chat.
 */
public class ClickableCoordinatesModule extends Module {

	private static ClickableCoordinatesModule instance;

	private static final String N = "(-?\\d{1,8})(?:\\.\\d+)?";
	private static final Pattern LABELED = Pattern.compile(
			"[xX]\\s*[:=]?\\s*" + N + "[,;\\s]+[yY]\\s*[:=]?\\s*" + N + "[,;\\s]+[zZ]\\s*[:=]?\\s*" + N);
	private static final Pattern PLAIN = Pattern.compile(
			"(?<![\\w.\\-:])" + N + "(?:\\s*,\\s*|\\s+|\\s*/\\s*)" + N + "(?:\\s*,\\s*|\\s+|\\s*/\\s*)" + N + "(?![\\w.:])");

	private static final long LIFE = 5L * 60L * 1000L;

	private boolean marked;
	private int mx, my, mz;
	private long markedAt;

	public ClickableCoordinatesModule() {
		super("Clickable Coordinates", "Click coordinates in chat to mark that spot in the world.", Category.CHAT, 0);
		instance = this;
		enabledByDefault();
		listen(ChatReceiveEvent.class, e -> {
			if (!e.isCancelled() && e.getType() != ChatType.GAME_INFO) {
				e.setMessage(ChatText.rebuild(e.getMessage(), ClickableCoordinatesModule::link));
			}
		});
		listen(Render3DEvent.class, e -> drawMarker());
		listen(WorldLoadEvent.class, e -> this.marked = false);
	}

	@Override
	protected void onDisable() {
		this.marked = false;
	}

	/** Splits a piece of text around coordinates and makes them clickable. */
	private static boolean link(String text, Style style, java.util.List<net.minecraft.util.text.ITextComponent> out) {
		if (style.getClickEvent() != null) {
			out.add(ChatText.piece(text, style)); // already clickable (a link or a server command)
			return false;
		}
		Matcher m = LABELED.matcher(text);
		boolean found = m.find();
		if (!found) {
			m = PLAIN.matcher(text);
			found = m.find();
		}
		if (!found) {
			out.add(ChatText.piece(text, style));
			return false;
		}
		int last = 0;
		do {
			int y = Integer.parseInt(m.group(2));
			if (y < -64 || y > 320) {
				continue; // not a real height, probably not coordinates
			}
			if (m.start() > last) {
				out.add(ChatText.piece(text.substring(last, m.start()), style.createDeepCopy()));
			}
			String coords = m.group(1) + " " + m.group(2) + " " + m.group(3);
			Style s = style.createDeepCopy();
			s.setUnderlined(Boolean.TRUE);
			s.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/aero-mark " + coords));
			s.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
					new TextComponentString("Click to mark " + m.group(1) + ", " + m.group(2) + ", " + m.group(3)
							+ " in the world")));
			out.add(ChatText.piece(text.substring(m.start(), m.end()), s));
			last = m.end();
		} while (m.find());
		if (last == 0) {
			out.add(ChatText.piece(text, style));
			return false;
		}
		if (last < text.length()) {
			out.add(ChatText.piece(text.substring(last), style.createDeepCopy()));
		}
		return true;
	}

	/** "/aero-mark x y z" from a click: shows (or hides) the marker. */
	public static boolean markCommand(String[] parts) {
		if (parts.length != 4) {
			return false;
		}
		try {
			int x = Integer.parseInt(parts[1]), y = Integer.parseInt(parts[2]), z = Integer.parseInt(parts[3]);
			ClickableCoordinatesModule m = instance;
			if (m == null || !m.isEnabled()) {
				return true;
			}
			if (m.marked && m.mx == x && m.my == y && m.mz == z) {
				m.marked = false;
				Toasts.info("Marker removed", x + ", " + y + ", " + z);
			} else {
				m.marked = true;
				m.mx = x;
				m.my = y;
				m.mz = z;
				m.markedAt = Minecraft.getSystemTime();
				Toasts.info("Marked " + x + ", " + y + ", " + z, "Look for the blue beam. Click again to remove it.");
			}
			return true;
		} catch (NumberFormatException e) {
			return false;
		}
	}

	private void drawMarker() {
		if (!this.marked || this.mc.player == null) {
			return;
		}
		long age = Minecraft.getSystemTime() - this.markedAt;
		double dx = this.mx + 0.5D - this.mc.player.posX, dz = this.mz + 0.5D - this.mc.player.posZ;
		double dy = this.my - this.mc.player.posY;
		double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (age > LIFE || dist < 3.0D) {
			if (dist < 3.0D) {
				Toasts.success("You made it", this.mx + ", " + this.my + ", " + this.mz);
			}
			this.marked = false;
			return;
		}
		RenderManager rm = this.mc.getRenderManager();
		// far markers are drawn closer, in the same direction, so they're never past the view distance
		double flat = Math.sqrt(dx * dx + dz * dz);
		double k = flat > 48.0D ? 48.0D / flat : 1.0D;
		double bx = this.mc.player.posX + dx * k - rm.viewerPosX, bz = this.mc.player.posZ + dz * k - rm.viewerPosZ;
		int c = Theme.accent;
		float r = ((c >> 16) & 255) / 255.0F, g = ((c >> 8) & 255) / 255.0F, b = (c & 255) / 255.0F;
		float w = 0.15F + 0.012F * (float) Math.min(dist, 48.0D); // a little wider far away, so it stays easy to see

		GlStateManager.disableTexture2D();
		GlStateManager.disableLighting();
		GlStateManager.disableCull();
		GlStateManager.enableBlend();
		GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
		GlStateManager.depthMask(false);
		GlStateManager.disableDepth();
		Tessellator t = Tessellator.getInstance();
		WorldRenderer wr = t.getBuffer();
		wr.begin(7, DefaultVertexFormats.POSITION_COLOR);
		double y0 = -rm.viewerPosY + Math.max(0, this.my - 40), y1 = -rm.viewerPosY + this.my + 200;
		// two crossed quads make a beam that looks the same from every side
		wr.pos(bx - w, y0, bz).color(r, g, b, 0.45F).endVertex();
		wr.pos(bx + w, y0, bz).color(r, g, b, 0.45F).endVertex();
		wr.pos(bx + w, y1, bz).color(r, g, b, 0.0F).endVertex();
		wr.pos(bx - w, y1, bz).color(r, g, b, 0.0F).endVertex();
		wr.pos(bx, y0, bz - w).color(r, g, b, 0.45F).endVertex();
		wr.pos(bx, y0, bz + w).color(r, g, b, 0.45F).endVertex();
		wr.pos(bx, y1, bz + w).color(r, g, b, 0.0F).endVertex();
		wr.pos(bx, y1, bz - w).color(r, g, b, 0.0F).endVertex();
		t.draw();
		GlStateManager.enableTexture2D();

		// the label: coordinates and distance, facing you
		FontRenderer font = this.mc.fontRendererObj;
		String label = this.mx + ", " + this.my + ", " + this.mz + "  " + Math.round(dist) + " m";
		double ly = (this.my + 1.5D) - rm.viewerPosY;
		if (k < 1.0D) {
			ly = this.mc.player.posY + this.mc.player.getEyeHeight() + dy * k * 0.5D + 1.0D - rm.viewerPosY;
		}
		GlStateManager.pushMatrix();
		GlStateManager.translate((float) bx, (float) ly, (float) bz);
		EaglercraftGPU.glNormal3f(0.0F, 1.0F, 0.0F);
		GlStateManager.rotate(-rm.playerViewY, 0.0F, 1.0F, 0.0F);
		GlStateManager.rotate((this.mc.gameSettings.thirdPersonView == 2 ? -1 : 1) * rm.playerViewX, 1.0F, 0.0F, 0.0F);
		float s = 0.025F * (float) Math.max(1.0D, Math.min(dist, 48.0D) / 5.0D); // about the same size on screen
		GlStateManager.scale(-s, -s, s);
		int tw = font.getStringWidth(label);
		GlStateManager.disableTexture2D();
		wr.begin(7, DefaultVertexFormats.POSITION_COLOR);
		wr.pos(-tw / 2.0D - 3, -2, 0).color(0.04F, 0.06F, 0.09F, 0.7F).endVertex();
		wr.pos(-tw / 2.0D - 3, 9, 0).color(0.04F, 0.06F, 0.09F, 0.7F).endVertex();
		wr.pos(tw / 2.0D + 3, 9, 0).color(0.04F, 0.06F, 0.09F, 0.7F).endVertex();
		wr.pos(tw / 2.0D + 3, -2, 0).color(0.04F, 0.06F, 0.09F, 0.7F).endVertex();
		t.draw();
		GlStateManager.enableTexture2D();
		font.drawString(label, -tw / 2.0F, 0.0F, 0xFFFFFFFF, false);
		GlStateManager.popMatrix();

		GlStateManager.enableDepth();
		GlStateManager.depthMask(true);
		GlStateManager.disableBlend();
		GlStateManager.enableCull();
		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
	}
}
