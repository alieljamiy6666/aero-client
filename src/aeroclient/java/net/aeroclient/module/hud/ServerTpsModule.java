package net.aeroclient.module.hud;

import net.aeroclient.event.ServerJoinEvent;
import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.TextHudModule;
import net.aeroclient.theme.Theme;
import net.minecraft.client.Minecraft;

/**
 * Guesses how fast the server is running, on any server. A healthy server
 * does 20 ticks a second (20 TPS); a laggy one does fewer, and then mobs,
 * crops and furnaces slow down and blocks can "come back" after you break
 * them. The server tells every player the world's tick count about once a
 * second, so comparing how many ticks passed with how much real time passed
 * gives the TPS. If the server stops talking, it shows how long it's been.
 */
public class ServerTpsModule extends TextHudModule {

	private static final int YELLOW = 0xFFFACC15;
	private static final int SAMPLES = 12; // about 12 seconds
	private static ServerTpsModule instance;

	private final long[] ticks = new long[SAMPLES];
	private final long[] times = new long[SAMPLES];
	private int next = 0, count = 0;
	private float tps = -1.0F;
	private float shownTps = -2.0F;
	private long shownSilence = -1L;
	private String text = "";

	public ServerTpsModule() {
		super("Server TPS", "Shows how fast the server is running (20 TPS is full speed), on any server.", 0,
				Anchor.TOP_RIGHT, 0.008F, 0.15F);
		instance = this;
		listen(ServerJoinEvent.class, e -> reset());
	}

	private void reset() {
		this.next = 0;
		this.count = 0;
		this.tps = -1.0F;
	}

	/** The game got the world's tick count from the server (about once a second). */
	public static void onTimeUpdate(long totalWorldTime) {
		ServerTpsModule m = instance;
		if (m == null || !m.isEnabled()) {
			return;
		}
		long now = Minecraft.getSystemTime();
		if (m.count > 0) {
			int last = (m.next + SAMPLES - 1) % SAMPLES;
			if (totalWorldTime < m.ticks[last] || now - m.times[last] > 30000L) {
				m.reset(); // a new world, or a long gap: start over
			}
		}
		m.ticks[m.next] = totalWorldTime;
		m.times[m.next] = now;
		m.next = (m.next + 1) % SAMPLES;
		m.count = Math.min(SAMPLES, m.count + 1);
		if (m.count >= 3) {
			int oldest = (m.next + SAMPLES - m.count) % SAMPLES, newest = (m.next + SAMPLES - 1) % SAMPLES;
			long dt = m.times[newest] - m.times[oldest];
			if (dt >= 1500L) {
				float t = (m.ticks[newest] - m.ticks[oldest]) * 1000.0F / dt;
				m.tps = Math.max(0.0F, Math.min(20.0F, t));
			}
		}
	}

	@Override
	protected long refreshInterval() {
		return 500L;
	}

	@Override
	protected void refresh() {
		if (isPreview()) {
			setLine(0, "TPS: ", "19.8", Theme.success);
			setLineCount(1);
			return;
		}
		long silence = 0L;
		if (this.count > 0) {
			silence = (Minecraft.getSystemTime() - this.times[(this.next + SAMPLES - 1) % SAMPLES]) / 1000L;
		}
		if (silence >= 4L) {
			// nothing from the server for a while: it's frozen or the connection is
			this.shownTps = -2.0F;
			if (silence != this.shownSilence) {
				this.shownSilence = silence;
				this.text = "no answer for " + silence + " s";
			}
			setLine(0, "TPS: ", this.text, Theme.danger);
		} else if (this.tps < 0.0F) {
			this.shownSilence = -1L;
			this.shownTps = -2.0F;
			setLine(0, "TPS: ", "measuring...", Theme.textFaded);
		} else {
			this.shownSilence = -1L;
			float rounded = Math.round(this.tps * 10.0F) / 10.0F;
			if (rounded != this.shownTps) {
				this.shownTps = rounded;
				this.text = oneDecimal(rounded);
			}
			int color = rounded >= 18.0F ? Theme.success : (rounded >= 13.0F ? YELLOW : Theme.danger);
			setLine(0, "TPS: ", this.text, color);
		}
		setLineCount(1);
	}
}
