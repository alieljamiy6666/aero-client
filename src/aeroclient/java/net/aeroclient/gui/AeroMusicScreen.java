package net.aeroclient.gui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import net.aeroclient.gui.clickgui.PixelIcons;
import net.aeroclient.gui.clickgui.Widgets;
import net.aeroclient.module.utility.MusicPlayerModule;
import net.aeroclient.theme.Animation;
import net.aeroclient.theme.Theme;
import net.aeroclient.util.RenderUtil;
import net.aeroclient.util.TextUtil;
import net.lax1dude.eaglercraft.Mouse;
import net.lax1dude.eaglercraft.internal.AeroExtras;
import net.minecraft.client.gui.GuiScreen;

/**
 * The Music Player: the song that's playing with a bar to jump around in it, back / play / next, shuffle, repeat and
 * volume, and your song list (tap one to play it, the bin removes it). Works with a mouse and on touch screens (drag the
 * list to scroll it).
 */
public class AeroMusicScreen extends GuiScreen {

	private static final float ROW = 16.0F;

	private final GuiScreen parent;
	private final Animation.Fader appear = new Animation.Fader(220.0F);
	private float px, py, pw, ph, listTop, listBottom;
	private float scroll;
	// a press: on the song bar, the volume bar, or the list (a tap plays, a drag scrolls)
	private int pressed; // 0 nothing, 1 song bar, 2 volume, 3 list
	private float pressY, pressScroll, seekPreview = -1.0F;
	private boolean dragged;
	private int armedRemove = -1;
	private long armedAt;

	private static final class Zone {
		final float x0, y0, x1, y1;
		final Runnable act;

		Zone(float x0, float y0, float x1, float y1, Runnable act) {
			this.x0 = x0;
			this.y0 = y0;
			this.x1 = x1;
			this.y1 = y1;
			this.act = act;
		}
	}

	private final List<Zone> zones = new ArrayList<>();

	public AeroMusicScreen(GuiScreen parent) {
		this.parent = parent;
	}

	private static MusicPlayerModule player() {
		return MusicPlayerModule.get();
	}

	@Override
	public void initGui() {
		this.pw = Math.min(380, this.width - 12);
		this.ph = Math.min(270, this.height - 12);
		this.px = this.width / 2.0F - this.pw / 2.0F;
		this.py = this.height / 2.0F - this.ph / 2.0F;
		this.listTop = this.py + 112;
		this.listBottom = this.py + this.ph - 8;
	}

	@Override
	public boolean doesGuiPauseGame() {
		return false;
	}

	// ---------------- drawing ----------------

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawDefaultBackground();
		this.zones.clear();
		float a = this.appear.update(true);
		AeroPanel.draw(this.px, this.py, this.pw, this.ph, a);
		MusicPlayerModule m = player();
		List<String> songs = m.songs();
		float cx = this.width / 2.0F;
		// the title and the close button
		this.fontRendererObj.drawString("Music Player", (int) this.px + 12, (int) this.py + 10, Theme.withAlpha(0xFFFFFFFF, a));
		float xx = this.px + this.pw - 24, xy = this.py + 6;
		boolean xh = in(mouseX, mouseY, xx, xy, 18, 16);
		RenderUtil.roundedRect(xx, xy, 18, 16, 5, xh ? Theme.border : Theme.panelHover);
		PixelIcons.CLOSE.drawCentered(xx + 9, xy + 8, 1.0F, Theme.text);
		this.zones.add(new Zone(xx, xy, xx + 18, xy + 16, this::close));

		// what's playing
		int cur = m.current();
		String now = cur >= 0 && cur < songs.size() ? MusicPlayerModule.title(songs.get(cur)) : songs.isEmpty() ? "No songs yet" : "Nothing playing";
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, now, cx, this.py + 30, (int) this.pw - 30, cur >= 0 ? Theme.accentLight : Theme.textFaded);
		// the song bar: tap or drag to jump
		float dur = AeroExtras.musicDuration(), pos = this.seekPreview >= 0 ? this.seekPreview : AeroExtras.musicPosition();
		float bx = this.px + 46, bw = this.pw - 92, by = this.py + 46;
		RenderUtil.roundedRect(bx, by, bw, 5, 2.5F, 0xFF1A212B);
		float f = dur > 0 ? Math.max(0, Math.min(1, pos / dur)) : 0;
		RenderUtil.roundedRect(bx, by, Math.max(5, bw * f), 5, 2.5F, Theme.accent);
		RenderUtil.circle(bx + bw * f, by + 2.5F, this.pressed == 1 ? 4.5F : 3.5F, 0xFFFFFFFF);
		this.fontRendererObj.drawString(clock(pos), (int) this.px + 12, (int) by - 1, Theme.textFaded);
		String total = clock(dur);
		this.fontRendererObj.drawString(total, (int) (this.px + this.pw - 12 - this.fontRendererObj.getStringWidth(total)), (int) by - 1,
				Theme.textFaded);

		// the buttons: shuffle, back, play/pause, next, repeat
		float rowY = this.py + 58, big = 26, small = 20;
		boolean playing = m.playing();
		roundButton(cx - big / 2, rowY, big, Theme.accent, mouseX, mouseY, m::playPause, playing ? 1 : 0);
		roundButton(cx - big / 2 - 8 - small, rowY + (big - small) / 2, small, Theme.panelHover, mouseX, mouseY, m::previous, 2);
		roundButton(cx + big / 2 + 8, rowY + (big - small) / 2, small, Theme.panelHover, mouseX, mouseY, m::next, 3);
		textButton(cx - big / 2 - 16 - small - 70, rowY + 6, 62, "Shuffle", m.shuffleOn(), mouseX, mouseY, m::toggleShuffle);
		String rep = m.repeatMode();
		textButton(cx + big / 2 + 16 + small + 8, rowY + 6, 62, MusicPlayerModule.REPEAT_OFF.equals(rep) ? "Repeat"
				: MusicPlayerModule.REPEAT_ONE.equals(rep) ? "Repeat 1" : "Repeat All", !MusicPlayerModule.REPEAT_OFF.equals(rep), mouseX,
				mouseY, m::nextRepeat);
		// volume
		float vy = this.py + 92, vx = this.px + 70, vw = Math.min(140, this.pw - 200);
		this.fontRendererObj.drawString("Volume", (int) this.px + 12, (int) vy - 1, Theme.textFaded);
		RenderUtil.roundedRect(vx, vy + 1, vw, 4, 2, 0xFF1A212B);
		RenderUtil.roundedRect(vx, vy + 1, Math.max(4, vw * m.volume()), 4, 2, Theme.accentLight);
		RenderUtil.circle(vx + vw * m.volume(), vy + 3, 3.5F, 0xFFFFFFFF);
		this.fontRendererObj.drawString(Math.round(m.volume() * 100) + "%", (int) (vx + vw + 8), (int) vy - 1, Theme.text);
		// add a song
		float aw = 86, ax = this.px + this.pw - 12 - aw;
		boolean ah = in(mouseX, mouseY, ax, vy - 4, aw, 14);
		RenderUtil.roundedRect(ax, vy - 4, aw, 14, 5, ah ? Theme.accentLight : Theme.accent);
		TextUtil.drawCentered(this.fontRendererObj, "+ Add a Song", ax + aw / 2, vy - 1, 0xFF0B1220);
		this.zones.add(new Zone(ax, vy - 4, ax + aw, vy + 10, m::chooseFile));

		// the list
		RenderUtil.rect(this.px + 10, this.listTop - 4, this.px + this.pw - 10, this.listTop - 3, Theme.withAlpha(0xFFFFFFFF, 0.08F));
		float maxScroll = Math.max(0, songs.size() * ROW - (this.listBottom - this.listTop));
		this.scroll = Math.max(0, Math.min(maxScroll, this.scroll));
		if (songs.isEmpty()) {
			TextUtil.drawCentered(this.fontRendererObj, "Add mp3, ogg, wav or m4a files: they stay in this browser.", cx, this.listTop + 10,
					Theme.textFaded);
			TextUtil.drawCentered(this.fontRendererObj, "They can go under your replay videos too.", cx, this.listTop + 22, Theme.textFaded);
		}
		RenderUtil.pushClip(this.px + 8, this.listTop, this.px + this.pw - 8, this.listBottom);
		for (int i = 0; i < songs.size(); i++) {
			float ry = this.listTop + i * ROW - this.scroll;
			if (ry + ROW < this.listTop || ry > this.listBottom) {
				continue;
			}
			boolean me = i == cur;
			boolean hov = in(mouseX, mouseY, this.px + 10, ry, this.pw - 20, ROW - 1) && mouseY >= this.listTop && mouseY < this.listBottom;
			if (me || hov) {
				RenderUtil.roundedRect(this.px + 10, ry, this.pw - 20, ROW - 1, 4, me ? Theme.withAlpha(Theme.accent, 0.22F) : Theme.panelHover);
			}
			if (me) {
				PixelIcons.SPEAKER.drawCentered(this.px + 20, ry + ROW / 2, 1.0F, Theme.accentLight);
			}
			TextUtil.drawTrimmed(this.fontRendererObj, MusicPlayerModule.title(songs.get(i)), this.px + 30, ry + 4, (int) this.pw - 76,
					me ? Theme.accentLight : Theme.text);
			// remove: tap twice (the first tap turns it red)
			final int idx = i;
			float tx = this.px + this.pw - 30;
			boolean armed = this.armedRemove == i && System.currentTimeMillis() - this.armedAt < 3000L;
			boolean th = in(mouseX, mouseY, tx, ry + 1, 16, ROW - 3);
			RenderUtil.roundedRect(tx, ry + 1, 16, ROW - 3, 4, armed ? Theme.danger : th ? Theme.border : 0x00000000);
			PixelIcons.TRASH.drawCentered(tx + 8, ry + ROW / 2, 1.0F, armed ? 0xFFFFFFFF : Theme.textFaded);
			if (ry >= this.listTop - 2 && ry + ROW <= this.listBottom + 2) {
				this.zones.add(new Zone(tx, ry + 1, tx + 16, ry + ROW - 2, () -> {
					if (this.armedRemove == idx && System.currentTimeMillis() - this.armedAt < 3000L) {
						this.armedRemove = -1;
						m.remove(idx);
					} else {
						this.armedRemove = idx;
						this.armedAt = System.currentTimeMillis();
					}
				}));
			}
		}
		RenderUtil.popClip();
		if (this.armedRemove >= 0 && System.currentTimeMillis() - this.armedAt < 3000L) {
			TextUtil.drawCentered(this.fontRendererObj, "Tap the red bin again to remove that song", cx, this.listBottom - 10, Theme.danger);
		}
		super.drawScreen(mouseX, mouseY, partialTicks);
	}

	private static boolean in(int mx, int my, float x, float y, float w, float h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	private static String clock(float s) {
		int t = Math.max(0, (int) s);
		return t / 60 + ":" + (t % 60 < 10 ? "0" : "") + t % 60;
	}

	/** A round button with a drawn symbol: 0 play, 1 pause, 2 back, 3 next. */
	private void roundButton(float x, float y, float size, int color, int mouseX, int mouseY, Runnable act, int symbol) {
		boolean hov = in(mouseX, mouseY, x, y, size, size);
		float c = size / 2;
		RenderUtil.circle(x + c, y + c, c + (hov ? 1 : 0), color == Theme.accent ? (hov ? Theme.accentLight : Theme.accent) : hov ? Theme.border : color);
		int ink = color == Theme.accent ? 0xFF0B1220 : Theme.text;
		float s = size * 0.22F, mx = x + c, my = y + c;
		switch (symbol) {
		case 0:
			tri(mx - s * 0.8F, my - s * 1.1F, mx - s * 0.8F, my + s * 1.1F, mx + s * 1.2F, my, ink);
			break;
		case 1:
			RenderUtil.rect(mx - s, my - s * 1.1F, mx - s * 0.3F, my + s * 1.1F, ink);
			RenderUtil.rect(mx + s * 0.3F, my - s * 1.1F, mx + s, my + s * 1.1F, ink);
			break;
		case 2:
			RenderUtil.rect(mx - s * 1.3F, my - s, mx - s * 0.8F, my + s, ink);
			tri(mx + s * 1.1F, my - s, mx - s * 0.8F, my, mx + s * 1.1F, my + s, ink);
			break;
		default:
			RenderUtil.rect(mx + s * 0.8F, my - s, mx + s * 1.3F, my + s, ink);
			tri(mx - s * 1.1F, my - s, mx - s * 1.1F, my + s, mx + s * 0.8F, my, ink);
			break;
		}
		this.zones.add(new Zone(x, y, x + size, y + size, act));
	}

	private static void tri(float ax, float ay, float bx, float by, float cx, float cy, int color) {
		// (the game draws four-cornered shapes; the last corner twice makes a triangle, in both turning orders)
		RenderUtil.beginBatch(false);
		RenderUtil.batchPoly(ax, ay, color, bx, by, color, cx, cy, color, cx, cy, color);
		RenderUtil.batchPoly(cx, cy, color, bx, by, color, ax, ay, color, ax, ay, color);
		RenderUtil.endBatch();
	}

	private void textButton(float x, float y, float w, String label, boolean on, int mouseX, int mouseY, Runnable act) {
		boolean hov = in(mouseX, mouseY, x, y, w, 14);
		RenderUtil.roundedRect(x, y, w, 14, 5, on ? Theme.withAlpha(Theme.accent, 0.3F) : hov ? Theme.border : Theme.panelHover);
		TextUtil.drawCenteredTrimmed(this.fontRendererObj, label, x + w / 2, y + 3, (int) w - 4, on ? Theme.accentLight : Theme.text);
		this.zones.add(new Zone(x, y, x + w, y + 14, act));
	}

	// ---------------- input ----------------

	private float songBarX() {
		return this.px + 46;
	}

	private float songBarW() {
		return this.pw - 92;
	}

	private float volX() {
		return this.px + 70;
	}

	private float volW() {
		return Math.min(140, this.pw - 200);
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
		if (button != 0) {
			return;
		}
		float by = this.py + 46, vy = this.py + 92;
		if (in(mouseX, mouseY, songBarX() - 4, by - 5, songBarW() + 8, 15) && AeroExtras.musicDuration() > 0) {
			this.pressed = 1;
			this.seekPreview = barValue(mouseX, songBarX(), songBarW()) * AeroExtras.musicDuration();
			return;
		}
		if (in(mouseX, mouseY, volX() - 4, vy - 4, volW() + 8, 13)) {
			this.pressed = 2;
			player().setVolume(barValue(mouseX, volX(), volW()));
			return;
		}
		for (Zone z : this.zones) {
			if (mouseX >= z.x0 && mouseX < z.x1 && mouseY >= z.y0 && mouseY < z.y1 && (z.y0 >= this.listTop - 4 ? mouseY >= this.listTop
					&& mouseY < this.listBottom : true)) {
				Widgets.click(1.0F);
				z.act.run();
				return;
			}
		}
		if (mouseY >= this.listTop && mouseY < this.listBottom && in(mouseX, mouseY, this.px + 8, this.listTop, this.pw - 16,
				this.listBottom - this.listTop)) {
			this.pressed = 3;
			this.pressY = mouseY;
			this.pressScroll = this.scroll;
			this.dragged = false;
		}
	}

	private static float barValue(int mouseX, float x, float w) {
		return Math.max(0.0F, Math.min(1.0F, (mouseX - x) / w));
	}

	@Override
	protected void mouseClickMove(int mouseX, int mouseY, int button, long timeSinceLastClick) {
		if (this.pressed == 1) {
			this.seekPreview = barValue(mouseX, songBarX(), songBarW()) * AeroExtras.musicDuration();
		} else if (this.pressed == 2) {
			player().setVolume(barValue(mouseX, volX(), volW()));
		} else if (this.pressed == 3) {
			if (Math.abs(mouseY - this.pressY) > 4) {
				this.dragged = true;
			}
			if (this.dragged) {
				this.scroll = this.pressScroll - (mouseY - this.pressY);
			}
		}
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int state) {
		if (this.pressed == 1 && this.seekPreview >= 0) {
			player().seek(this.seekPreview);
		} else if (this.pressed == 3 && !this.dragged) {
			int i = (int) ((mouseY - this.listTop + this.scroll) / ROW);
			if (i >= 0 && i < player().songs().size()) {
				Widgets.click(1.0F);
				player().play(i);
			}
		}
		this.pressed = 0;
		this.seekPreview = -1.0F;
	}

	@Override
	public void handleMouseInput() throws IOException {
		super.handleMouseInput();
		int wheel = Mouse.getEventDWheel();
		if (wheel != 0) {
			this.scroll -= Math.signum(wheel) * ROW * 2;
		}
	}

	@Override
	protected void keyTyped(char typedChar, int keyCode) throws IOException {
		if (keyCode == 1) {
			close();
		} else if (keyCode == 57) { // Space
			player().playPause();
		}
	}

	private void close() {
		this.mc.displayGuiScreen(this.parent);
	}

	// ---------------- self-test ----------------

	/** Self-test: the middle of a button (0 play, 2 back, 3 next) in GUI units. */
	public float[] testButton(int which) {
		float cx = this.width / 2.0F, rowY = this.py + 58, big = 26, small = 20;
		if (which == 0) {
			return new float[] { cx, rowY + big / 2 };
		}
		return which == 2 ? new float[] { cx - big / 2 - 8 - small / 2, rowY + big / 2 } : new float[] { cx + big / 2 + 8 + small / 2, rowY + big / 2 };
	}

	/** Self-test: the middle of song row i. */
	public float[] testRow(int i) {
		return new float[] { this.px + this.pw / 2, this.listTop + i * ROW - this.scroll + ROW / 2 };
	}

	/** Self-test: a spot on the song bar, at fraction f. */
	public float[] testSongBar(float f) {
		return new float[] { songBarX() + songBarW() * f, this.py + 48 };
	}
}
