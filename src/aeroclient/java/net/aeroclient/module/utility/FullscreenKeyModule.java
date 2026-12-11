package net.aeroclient.module.utility;

import net.aeroclient.event.KeyEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.KeybindSetting;
import net.lax1dude.eaglercraft.Display;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.internal.EnumPlatformType;
import net.lax1dude.eaglercraft.internal.PlatformInput;

/**
 * Pick your own key for fullscreen. Handy on Chromebooks and laptops where
 * F11 is hard to reach (or missing). F11 keeps working too.
 */
public class FullscreenKeyModule extends Module {

	private final KeybindSetting key = add(new KeybindSetting("Key", "The key that switches fullscreen on and off.", 184)); // Right Alt

	public FullscreenKeyModule() {
		super("Fullscreen Key", "Pick your own key for fullscreen (F11 still works).", Category.UTILITY, 0);
		this.key.onChange(k -> sync());
		listen(KeyEvent.class, e -> {
			// in a browser the page itself switches fullscreen (see onEnable); on desktop it happens here
			if (EagRuntime.getPlatformType() != EnumPlatformType.JAVASCRIPT && e.isPressed() && !e.isRepeat()
					&& e.getKey() != 0 && e.getKey() == this.key.getKey()) {
				Display.toggleFullscreen();
			}
		});
	}

	private void sync() {
		PlatformInput.aeroFullscreenKey = isEnabled() ? this.key.getKey() : 0;
	}

	@Override
	protected void onEnable() {
		sync();
	}

	@Override
	protected void onDisable() {
		PlatformInput.aeroFullscreenKey = 0;
	}
}
