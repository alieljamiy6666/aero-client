package net.aeroclient.module.hud;

import net.aeroclient.event.ServerJoinEvent;
import net.aeroclient.event.TickEvent;
import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.HudModule;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.theme.Theme;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;

/**
 * A graph of your ping over the last few minutes, so you can see whether lag
 * is a one-off spike or keeps happening. The server only sends a new ping
 * every few seconds, so the graph moves in small steps. The lines mark 80 ms
 * (good) and 150 ms (laggy).
 */
public class PingGraphModule extends HudModule {

	private static final float[] GUIDES = { PingModule.GOOD, PingModule.OK };
	private static final String[] GUIDE_LABELS = { "80", "150" };
	private static final int YELLOW = 0xFFFACC15;
	private static final float TEXT_H = 10.0F;

	private final NumberSetting width = add(new NumberSetting("Width", "How wide the graph is.", 100, 60, 200, 10));
	private final NumberSetting height = add(new NumberSetting("Height", "How tall the graph is.", 28, 16, 60, 2));
	private final BooleanSetting numbers = add(new BooleanSetting("Show Numbers",
			"Show your ping and the average above the graph.", true));

	private final HudGraph graph = new HudGraph(90); // one point every 2 seconds: 3 minutes
	private final HudGraph example = new HudGraph(90);
	private int ticks = 0;
	private int shownPing = -2, shownAvg = -2;
	private String text = "";

	public PingGraphModule() {
		super("Ping Graph", "A graph of your ping over the last few minutes.", 0, Anchor.TOP_RIGHT, 0.008F, 0.32F);
		for (int i = 0; i < 90; i++) {
			this.example.add(i > 60 && i < 66 ? 170.0F : 45.0F + (i * 13 % 11));
		}
		listen(ServerJoinEvent.class, e -> this.graph.clear());
		listen(TickEvent.class, e -> {
			if (++this.ticks >= 40) { // every 2 seconds
				this.ticks = 0;
				int ping = currentPing();
				if (ping >= 0) {
					this.graph.add(ping);
				}
			}
		});
	}

	private int currentPing() {
		if (this.mc.player == null) {
			return -1;
		}
		NetHandlerPlayClient connection = this.mc.getConnection();
		if (connection == null) {
			return -1;
		}
		NetworkPlayerInfo info = connection.getPlayerInfo(this.mc.player.getUniqueID());
		return info == null ? -1 : info.getResponseTime();
	}

	@Override
	protected float getContentWidth() {
		float w = this.width.get().floatValue();
		if (this.numbers.isOn() && !this.text.isEmpty()) {
			w = Math.max(w, this.mc.fontRendererObj.getStringWidth(this.text) + 1.0F); // the numbers never stick out
		}
		return w;
	}

	@Override
	protected float getContentHeight() {
		return this.height.get().floatValue() + (this.numbers.isOn() ? TEXT_H : 0.0F);
	}

	private static int colorFor(float ping) {
		return ping < PingModule.GOOD ? Theme.success : (ping < PingModule.OK ? YELLOW : Theme.danger);
	}

	@Override
	protected void renderContent(boolean editing) {
		boolean preview = isPreview() || (editing && this.graph.count() < 3);
		HudGraph data = preview ? this.example : this.graph;
		FontRenderer font = this.mc.fontRendererObj;
		float w = this.width.get().floatValue();
		float h = this.height.get().floatValue();
		float y = 0.0F;
		if (this.numbers.isOn()) {
			int ping = preview ? 48 : currentPing();
			int avg = Math.round(data.average());
			if (ping != this.shownPing || avg != this.shownAvg) {
				this.shownPing = ping;
				this.shownAvg = avg;
				this.text = (ping < 0 ? "-" : ping + " ms") + "  avg " + (data.count() == 0 ? "-" : avg + " ms");
			}
			font.drawString(this.text, 0.0F, 0.0F, Theme.text, true);
			y = TEXT_H;
		}
		float top = Math.max(200.0F, Math.min(1000.0F, data.max() * 1.15F));
		data.draw(font, 0.0F, y, w, h, top, PingGraphModule::colorFor, GUIDES, GUIDE_LABELS);
	}
}
