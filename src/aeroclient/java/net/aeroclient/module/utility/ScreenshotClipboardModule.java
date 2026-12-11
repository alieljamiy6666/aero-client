package net.aeroclient.module.utility;

import net.aeroclient.event.TickEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.toast.Toasts;
import net.lax1dude.eaglercraft.internal.AeroExtras;

/**
 * Every screenshot (F2) is also copied, so you can paste it straight into a
 * chat or a document with Ctrl+V. It's still saved in the screenshot gallery
 * too. Works in browsers that allow copying pictures (Chrome and Edge do).
 */
public class ScreenshotClipboardModule extends Module {

	private static ScreenshotClipboardModule instance;

	private int waiting;

	public ScreenshotClipboardModule() {
		super("Screenshot to Clipboard", "Copies each F2 screenshot so you can paste it anywhere.", Category.UTILITY, 0);
		instance = this;
		listen(TickEvent.class, e -> {
			if (this.waiting <= 0) {
				return;
			}
			int state = AeroExtras.copyImageState();
			if (state == AeroExtras.CLIP_DONE) {
				this.waiting = 0;
				Toasts.success("Screenshot copied", "Paste it anywhere with Ctrl+V.");
			} else if (state == AeroExtras.CLIP_FAILED || --this.waiting == 0) {
				this.waiting = 0;
				Toasts.error("Couldn't copy the screenshot", "Your browser didn't allow it. It's still in the gallery.");
			}
		});
	}

	/** A screenshot finished saving (PNG bytes). */
	public static void onSaved(byte[] png) {
		if (instance == null || !instance.isEnabled() || png == null) {
			return;
		}
		AeroExtras.copyImage(png);
		instance.waiting = 100; // up to 5 seconds for the browser to answer
	}
}
