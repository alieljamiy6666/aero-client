package net.aeroclient.module.hud;

import net.aeroclient.hud.Anchor;
import net.aeroclient.hud.HudModule;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.NumberSetting;
import net.aeroclient.theme.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;

/**
 * A graph of how long each of the last frames took. A smooth game is a flat,
 * low, green line; a stutter is a tall red spike, even when the FPS number
 * looks fine. The lines mark 60 and 30 FPS.
 */
public class FpsGraphModule extends HudModule {

	private static final float[] GUIDES = { 1000.0F / 60.0F, 1000.0F / 30.0F };
	private static final String[] GUIDE_LABELS = { "60", "30" };
	private static final int YELLOW = 0xFFFACC15;
	private static final float TEXT_H = 10.0F;

	private final NumberSetting width = add(new NumberSetting("Width", "How wide the graph is.", 100, 60, 200, 10));
	private final NumberSetting height = add(new NumberSetting("Height", "How tall the graph is.", 28, 16, 60, 2));
	private final BooleanSetting numbers = add(new BooleanSetting("Show Numbers",
			"Show the FPS and the slowest recent frame above the graph.", true));

	private final HudGraph graph = new HudGraph(120);
	private final HudGraph example = new HudGraph(120);
	private long lastFrame = 0L;
	private int shownFps = -1, shownWorst = -1;
	private String text = "";

	public FpsGraphModule() {
		super("FPS Graph", "A graph of how long each frame takes, so you can see stutters.", 0, Anchor.TOP_RIGHT,
				0.008F, 0.22F);
		for (int i = 0; i < 120; i++) { // a calm line with two hiccups, for the HUD editor
			this.example.add(i == 70 ? 52.0F : (i == 71 ? 30.0F : (i == 100 ? 38.0F : 15.5F + (i * 7 % 5))));
		}
	}

	@Override
	protected void onEnable() {
		super.onEnable();
		this.graph.clear();
		this.lastFrame = 0L;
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

	/** Called once a frame while it's drawn: adds how long this frame took. */
	private void sample() {
		long now = System.nanoTime();
		if (this.lastFrame != 0L) {
			float ms = (now - this.lastFrame) / 1000000.0F;
			if (ms > 0.0F && ms < 1000.0F) { // longer means the HUD was hidden (F1, a menu): not a frame
				this.graph.add(ms);
			}
		}
		this.lastFrame = now;
	}

	private static int colorFor(float ms) {
		return ms <= 20.0F ? Theme.success : (ms <= 40.0F ? YELLOW : Theme.danger);
	}

	@Override
	protected void renderContent(boolean editing) {
		boolean preview = isPreview() || (editing && this.graph.count() < 10);
		if (!isPreview()) {
			sample();
		}
		HudGraph data = preview ? this.example : this.graph;
		FontRenderer font = this.mc.fontRendererObj;
		float w = this.width.get().floatValue();
		float h = this.height.get().floatValue();
		float y = 0.0F;
		float worst = data.max();
		if (this.numbers.isOn()) {
			int fps = preview ? 60 : Minecraft.getDebugFPS();
			int worstMs = Math.round(worst);
			if (fps != this.shownFps || worstMs != this.shownWorst) {
				this.shownFps = fps;
				this.shownWorst = worstMs;
				this.text = fps + " FPS  slowest " + worstMs + " ms";
			}
			font.drawString(this.text, 0.0F, 0.0F, Theme.text, true);
			y = TEXT_H;
		}
		float top = Math.max(1000.0F / 25.0F, Math.min(250.0F, worst * 1.15F)); // 25 FPS fits, spikes stretch it
		data.draw(font, 0.0F, y, w, h, top, FpsGraphModule::colorFor, GUIDES, GUIDE_LABELS);
	}
}
