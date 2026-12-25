package net.aeroclient.module.misc;

import net.aeroclient.event.KeyEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.KeybindSetting;
import net.aeroclient.photo.AeroPhotoModeScreen;

/**
 * Photo Mode (F6): a camera that circles around you for nice pictures of yourself and your builds, with looks
 * (filters) and frames. The camera stays near you (walls stop it), so it's not a freecam.
 */
public class PhotoModeModule extends Module {

	private final KeybindSetting key = add(new KeybindSetting("Photo Key", "Starts Photo Mode while playing.", 64)); // F6

	public PhotoModeModule() {
		super("Photo Mode", "F6: a camera around you for photos, with looks and frames. Saved to Screenshots.", Category.MISC, 0);
		enabledByDefault();
		listen(KeyEvent.class, e -> {
			if (e.isPressed() && !e.isRepeat() && e.getKey() != 0 && e.getKey() == this.key.getKey()
					&& this.mc.currentScreen == null && this.mc.player != null) {
				this.mc.displayGuiScreen(new AeroPhotoModeScreen());
			}
		});
	}
}
