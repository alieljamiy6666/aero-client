package net.aeroclient.module.utility;

import net.aeroclient.AeroClient;
import net.aeroclient.event.KeyEvent;
import net.aeroclient.gui.AeroItemGuideScreen;
import net.aeroclient.module.Category;
import net.aeroclient.module.Module;
import net.aeroclient.module.setting.KeybindSetting;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.Slot;

/**
 * The item guide: press G over an item in your inventory (or a chest) to see how to make it, what it's used for and
 * where to find it; type in its search box (or set a Search Key) to look up any item. Works offline: it reads the game's own recipes.
 */
public class ItemGuideModule extends Module {

	private static ItemGuideModule instance;

	private final KeybindSetting key = add(new KeybindSetting("Guide Key",
			"Press it over an item in your inventory or a chest to see its guide.", 34)); // G (only inside inventories)
	private final KeybindSetting searchKey = add(new KeybindSetting("Search Key",
			"Press it while playing to search for any item. (G is the Screenshots key while playing.)", 0));

	public ItemGuideModule() {
		super("Item Guide", "Press G over an item to see how to craft it or where to find it.", Category.UTILITY, 0);
		instance = this;
		enabledByDefault();
		listen(KeyEvent.class, e -> {
			if (e.isPressed() && !e.isRepeat() && e.getKey() != 0 && e.getKey() == this.searchKey.getKey()
					&& this.mc.currentScreen == null && this.mc.player != null) {
				this.mc.displayGuiScreen(new AeroItemGuideScreen(null, null));
			}
		});
	}

	/** Called by inventory screens for each key: true if it opened the guide for the item under the mouse. */
	public static boolean containerKey(GuiContainer gui, int keyCode, Slot slot) {
		ItemGuideModule m = instance != null ? instance : AeroClient.MODULES.getModule(ItemGuideModule.class);
		if (m == null || !m.isEnabled() || keyCode == 0 || keyCode != m.key.getKey() || slot == null || !slot.getHasStack()) {
			return false;
		}
		if (!m.mc.player.inventory.getItemStack().func_190926_b()) {
			return false; // holding something on the cursor: it would drop
		}
		m.mc.displayGuiScreen(new AeroItemGuideScreen(gui, slot.getStack()));
		return true;
	}
}
