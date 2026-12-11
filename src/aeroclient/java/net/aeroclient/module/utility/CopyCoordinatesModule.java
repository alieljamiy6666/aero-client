package net.aeroclient.module.utility;

import net.aeroclient.event.KeyEvent;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.BooleanSetting;
import net.aeroclient.module.setting.KeybindSetting;
import net.aeroclient.module.setting.ModeSetting;
import net.aeroclient.toast.Toasts;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.math.MathHelper;

/**
 * Press a key to copy where you're standing, ready to paste into chat or
 * send to a friend.
 */
public class CopyCoordinatesModule extends Module {

	private final KeybindSetting key = add(new KeybindSetting("Key", "Copies your coordinates.", 0));
	private final ModeSetting format = add(new ModeSetting("Format", "How the coordinates are written.", "120 64 -340",
			"120 64 -340", "120, 64, -340", "X: 120 Y: 64 Z: -340"));
	private final BooleanSetting dimension = add(new BooleanSetting("Dimension", "Add \"(Nether)\" or \"(End)\" when you're there.", true));

	public CopyCoordinatesModule() {
		super("Copy Coordinates", "Press a key to copy your coordinates.", Category.UTILITY, 0);
		listen(KeyEvent.class, e -> {
			if (e.isPressed() && !e.isRepeat() && e.getKey() != 0 && e.getKey() == this.key.getKey()
					&& this.mc.currentScreen == null && this.mc.player != null) {
				copy();
			}
		});
	}

	private void copy() {
		int x = MathHelper.floor(this.mc.player.posX), y = MathHelper.floor(this.mc.player.posY),
				z = MathHelper.floor(this.mc.player.posZ);
		String text;
		switch (this.format.get()) {
		case "120, 64, -340":
			text = x + ", " + y + ", " + z;
			break;
		case "X: 120 Y: 64 Z: -340":
			text = "X: " + x + " Y: " + y + " Z: " + z;
			break;
		default:
			text = x + " " + y + " " + z;
			break;
		}
		if (this.dimension.isOn()) {
			if (this.mc.player.dimension == -1) {
				text += " (Nether)";
			} else if (this.mc.player.dimension == 1) {
				text += " (End)";
			}
		}
		GuiScreen.setClipboardString(text);
		Toasts.success("Coordinates copied", text);
	}
}
