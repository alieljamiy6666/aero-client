package net.aeroclient.module.misc;

import net.aeroclient.event.KeyEvent;
import net.aeroclient.gui.AeroMenuBackground;
import net.aeroclient.gui.MenuPanorama;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.ButtonSetting;
import net.aeroclient.module.setting.KeybindSetting;

/**
 * Your world behind the menus: stand somewhere you like and take a 360° picture; the title screen and menus then show
 * it, slowly turning. Aero Settings, Menu Background switches between it, the animated sky and the still sky.
 */
public class MenuBackgroundModule extends Module {

	private final ButtonSetting take = add(new ButtonSetting("Take Picture",
			"Takes a 360 picture of where you stand (in a world) and uses it behind the menus.", () -> {
				if (this.mc.currentScreen != null) {
					this.mc.displayGuiScreen(null); // the picture is of the world, not this menu
				}
				MenuPanorama.start();
			}));
	private final KeybindSetting key = add(new KeybindSetting("Picture Key", "A key that takes the picture (none at first).", 0));
	private final ButtonSetting useSky = add(new ButtonSetting("Back to the Sky",
			"Show the night sky behind the menus again (your picture is kept).", () -> AeroMenuBackground.yourWorld = false));

	public MenuBackgroundModule() {
		super("Menu Background", "Your world behind the menus: take a 360 picture of where you stand.", Category.MISC, 0);
		enabledByDefault();
		listen(KeyEvent.class, e -> {
			if (e.isPressed() && !e.isRepeat() && e.getKey() != 0 && e.getKey() == this.key.getKey()
					&& this.mc.currentScreen == null && this.mc.player != null) {
				MenuPanorama.start();
			}
		});
	}
}
