package net.aeroclient.replay;

import net.aeroclient.event.KeyEvent;
import net.aeroclient.event.Render2DEvent;
import net.aeroclient.event.TickEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.KeybindSetting;
import net.aeroclient.toast.Toasts;
import net.aeroclient.util.RenderUtil;
import net.minecraft.client.gui.ScaledResolution;

/**
 * Replays: Instant Replay keeps the last 30 seconds (F7 watches it), F8 starts and stops a longer recording (up to 5
 * minutes). Watch them again in Replays (pause menu), with a camera that follows you or circles around you (a free
 * camera only in your own worlds), and save them as videos in the browser.
 */
public class ReplayModule extends Module {

	private final BooleanSetting instant = add(new BooleanSetting("Instant Replay",
			"Always keep the last 30 seconds, ready to watch and edit (F7).", true));
	private final KeybindSetting watchKey = add(new KeybindSetting("Watch Last 30 s Key", "Watches the last 30 seconds.", 65)); // F7
	private final KeybindSetting recordKey = add(new KeybindSetting("Record Key", "Starts or stops a recording.", 66)); // F8

	public ReplayModule() {
		super("Replays", "F7 opens the last 30 seconds in the Replay Editor, F8 records. Your replays are in the pause menu.",
				Category.MISC, 0);
		enabledByDefault();
		// Replay Editor: the camera path in the world (whether or not this module is on)
		net.aeroclient.AeroClient.EVENTS.subscribe(net.aeroclient.event.Render3DEvent.class,
				e -> net.aeroclient.replay.editor.CameraPathDrawer.draw());
		listen(TickEvent.class, e -> {
			ReplayRecorder.setInstant(this.instant.isOn());
			ReplayRecorder.tick();
		});
		listen(KeyEvent.class, e -> {
			if (!e.isPressed() || e.isRepeat() || e.getKey() == 0 || this.mc.currentScreen != null || this.mc.player == null) {
				return;
			}
			if (e.getKey() == this.watchKey.getKey()) {
				Replay r = ReplayRecorder.instantReplay();
				String no = ReplayViewer.whyNot(r);
				if (no != null) {
					Toasts.info("Nothing to watch yet", this.instant.isOn() ? no : "Instant Replay is off (Replays module).");
				} else {
					this.mc.displayGuiScreen(new AeroReplayScreen(null, r, true));
				}
			} else if (e.getKey() == this.recordKey.getKey()) {
				if (ReplayRecorder.recording()) {
					Replays.saveRecording(ReplayRecorder.stop());
				} else {
					ReplayRecorder.start();
					Toasts.info("Recording", "Up to 5 minutes. Press F8 again to stop and save it.");
				}
			}
		});
		listen(Render2DEvent.class, e -> { // a small red "REC" while recording
			if (ReplayRecorder.recording() && this.mc.currentScreen == null) {
				ScaledResolution sr = this.mc.scaledResolution;
				int s = ReplayRecorder.recordingSeconds();
				String t = "REC " + s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
				float w = this.mc.fontRendererObj.getStringWidth(t) + 16, x = sr.getScaledWidth() / 2.0F - w / 2.0F;
				RenderUtil.roundedRect(x, 4, w, 13, 6.0F, 0x99101318);
				if ((System.currentTimeMillis() / 500L) % 2L == 0L) {
					RenderUtil.circle(x + 7, 10.5F, 2.5F, 0xFFFF4D4D);
				}
				this.mc.fontRendererObj.drawStringWithShadow(t, x + 12, 7, 0xFFFFFFFF);
			}
		});
	}
}
